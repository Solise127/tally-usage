package dev.solise.tally.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import kotlin.math.roundToInt

data class SyncOutcome(
    val ok: Boolean,
    val pulledFiles: Int,
    val deviceCount: Int,
    val subscriptionCount: Int,
    val syncedAt: String,
    val error: String? = null,
)

class TallyRepository(
    private val context: Context,
    private val webDavClient: WebDavClient = WebDavClient(),
    private val exchangeRateClient: ExchangeRateClient = ExchangeRateClient(),
) {
    private val prefs = context.getSharedPreferences("tally_prefs", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val pricingEngine: PricingEngine by lazy {
        val raw = context.assets.open("pricing.json").bufferedReader().use { it.readText() }
        PricingEngine.fromJson(raw)
    }

    private val cacheRoot: File
        get() = File(context.filesDir, "webdav").apply { mkdirs() }

    private val devicesDir: File
        get() = File(cacheRoot, "devices").apply { mkdirs() }

    private val stateFile: File
        get() = File(cacheRoot, "state.json")

    private val widgetFile: File
        get() = File(cacheRoot, "widget_snapshot.json")

    fun loadPricingCatalog(): List<PricingCatalogItem> = pricingEngine.catalogItems()

    fun loadSettings(): WebDavSettings {
        val currency = runCatching {
            CurrencyMode.valueOf(prefs.getString("currency", CurrencyMode.USD.name) ?: CurrencyMode.USD.name)
        }.getOrDefault(CurrencyMode.USD)
        val theme = runCatching {
            ThemeMode.valueOf(prefs.getString("theme", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)
        val manualOverride = prefs.getString("manual_rate_override", null)
            ?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
        val remoteRate = prefs.getString("remote_rate", null)
            ?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
        val remoteUpdatedAt = prefs.getString("remote_rate_updated_at", null)?.takeIf { it.isNotBlank() }
        val (effectiveRate, source) = when {
            manualOverride != null -> manualOverride to CurrencyRateSource.MANUAL
            remoteRate != null -> remoteRate to CurrencyRateSource.REMOTE
            else -> ExchangeRateClient.DEFAULT_USD_CNY_RATE to CurrencyRateSource.DEFAULT
        }
        val autoRefresh = prefs.getInt("auto_refresh_sec", 0)
        val hiddenSubs = prefs.getStringSet("hidden_sub_channels", emptySet())?.toSet().orEmpty()
        val hideProjects = prefs.getBoolean("hide_project_names", false)
        return WebDavSettings(
            url = prefs.getString("url", "").orEmpty(),
            remotePath = prefs.getString("remote_path", "tally-usage").orEmpty().ifBlank { "tally-usage" },
            username = prefs.getString("username", "").orEmpty(),
            password = prefs.getString("password", "").orEmpty(),
            currency = currency,
            cnyPerUsd = effectiveRate,
            rateSource = source,
            remoteRate = remoteRate,
            remoteRateUpdatedAt = remoteUpdatedAt,
            manualRateOverride = manualOverride,
            themeMode = theme,
            autoRefreshSeconds = autoRefresh,
            hiddenSubChannels = hiddenSubs,
            hideProjectNames = hideProjects,
        )
    }

    fun saveSettings(settings: WebDavSettings) {
        val editor = prefs.edit()
            .putString("url", settings.url.trim())
            .putString("remote_path", WebDavClient.normalizeRemotePath(settings.remotePath).ifBlank { "tally-usage" })
            .putString("username", settings.username.trim())
            .putString("password", settings.password)
            .putString("currency", settings.currency.name)
            .putString("theme", settings.themeMode.name)
            .putInt("auto_refresh_sec", settings.autoRefreshSeconds)
            .putStringSet("hidden_sub_channels", settings.hiddenSubChannels)
            .putBoolean("hide_project_names", settings.hideProjectNames)
        if (settings.manualRateOverride != null && settings.manualRateOverride > 0.0) {
            editor.putString("manual_rate_override", settings.manualRateOverride.toString())
        } else {
            editor.remove("manual_rate_override")
        }
        if (settings.remoteRate != null && settings.remoteRate > 0.0) {
            editor.putString("remote_rate", settings.remoteRate.toString())
            editor.putString("remote_rate_updated_at", settings.remoteRateUpdatedAt.orEmpty())
        }
        editor.apply()
    }

    /**
     * Refresh USD -> CNY live rate via open.er-api.com (exact Windows currency.ts behavior).
     * Skips network call when manual override is set or cached rate is < 12h old unless forced.
     */
    suspend fun refreshExchangeRate(force: Boolean = false): Result<WebDavSettings> {
        val current = loadSettings()
        if (current.manualRateOverride != null) {
            return Result.success(current)
        }
        if (!force && current.remoteRate != null && ExchangeRateClient.isFresh(current.remoteRateUpdatedAt)) {
            return Result.success(current)
        }
        return exchangeRateClient.fetchUsdToCny().map { fetched ->
            val updated = current.copy(
                cnyPerUsd = fetched.rate,
                rateSource = CurrencyRateSource.REMOTE,
                remoteRate = fetched.rate,
                remoteRateUpdatedAt = fetched.updatedAtIso,
            )
            saveSettings(updated)
            updated
        }
    }

    fun loadSyncState(): LocalSyncState {
        if (!stateFile.exists()) return LocalSyncState()
        return runCatching {
            json.decodeFromString<LocalSyncState>(stateFile.readText())
        }.getOrDefault(LocalSyncState())
    }

    fun loadWidgetSnapshot(): WidgetSnapshot {
        if (!widgetFile.exists()) return WidgetSnapshot()
        return runCatching {
            json.decodeFromString<WidgetSnapshot>(widgetFile.readText())
        }.getOrDefault(WidgetSnapshot())
    }

    private fun saveSyncState(state: LocalSyncState) {
        writeAtomic(stateFile, json.encodeToString(state))
    }

    private fun saveWidgetSnapshot(snapshot: WidgetSnapshot) {
        writeAtomic(widgetFile, json.encodeToString(snapshot))
    }

    suspend fun testConnection(settings: WebDavSettings): WebDavTestResult = withContext(Dispatchers.IO) {
        webDavClient.testConnection(
            baseUrl = settings.url,
            remotePath = settings.remotePath,
            username = settings.username,
            password = settings.password,
        )
    }

    suspend fun syncFromWebDav(settings: WebDavSettings, force: Boolean = false): SyncOutcome =
        withContext(Dispatchers.IO) {
            val nowIso = Instant.now().toString()
            if (!settings.isConfigured) {
                return@withContext SyncOutcome(
                    ok = false,
                    pulledFiles = 0,
                    deviceCount = 0,
                    subscriptionCount = 0,
                    syncedAt = nowIso,
                    error = "请先配置 WebDAV 服务器地址",
                )
            }

            val prevState = loadSyncState()
            val nextPulled = mutableMapOf<String, Map<String, String>>()
            val nextSubHashes = mutableMapOf<String, String>()
            val nextDevices = mutableMapOf<String, RemoteDeviceSummary>()
            var pulledCount = 0

            try {
                val deviceEntries = webDavClient.listDirectory(
                    baseUrl = settings.url,
                    remotePath = settings.remotePath,
                    relativeSegments = listOf("devices"),
                    username = settings.username,
                    password = settings.password,
                )

                val activeIds = mutableSetOf<String>()
                for (entry in deviceEntries) {
                    if (!entry.isCollection) continue
                    val deviceId = entry.name
                    if (!SAFE_DEVICE_ID_RE.matches(deviceId)) continue
                    activeIds.add(deviceId)

                    val prevDevHashes = prevState.pulledHashes[deviceId].orEmpty()
                    val nextDevHashes = mutableMapOf<String, String>()
                    val localDevDir = File(devicesDir, deviceId).apply { mkdirs() }

                    val metaResp = webDavClient.getText(
                        baseUrl = settings.url,
                        remotePath = settings.remotePath,
                        relativeSegments = listOf("devices", deviceId, "meta.json"),
                        username = settings.username,
                        password = settings.password,
                    )
                    val meta = metaResp.text?.let { raw ->
                        runCatching { json.decodeFromString<RemoteDeviceMeta>(raw) }.getOrNull()
                    }

                    val expectedFiles = mutableSetOf<String>()
                    var totalRows = 0

                    if (meta != null && meta.months.isNotEmpty()) {
                        for ((month, info) in meta.months) {
                            if (!MONTH_RE.matches(month) || info.sha256.isBlank()) continue
                            val fileName = "$month.jsonl"
                            expectedFiles.add(fileName)
                            totalRows += info.rows
                            val localFile = File(localDevDir, fileName)
                            if (!force && prevDevHashes[month] == info.sha256 && localFile.exists()) {
                                nextDevHashes[month] = info.sha256
                                continue
                            }
                            val fileResp = webDavClient.getText(
                                baseUrl = settings.url,
                                remotePath = settings.remotePath,
                                relativeSegments = listOf("devices", deviceId, fileName),
                                username = settings.username,
                                password = settings.password,
                            )
                            if (fileResp.text != null) {
                                writeAtomic(localFile, fileResp.text)
                                nextDevHashes[month] = info.sha256
                                pulledCount += 1
                            }
                        }

                        // Pull subscriptions.json incrementally if present on remote
                        val subHash = meta.subscriptionsSha256?.takeIf { it.isNotBlank() }
                        val localSubFile = File(localDevDir, "subscriptions.json")
                        val prevSubHash = prevState.pulledSubscriptionHashes[deviceId]
                        if (subHash != null) {
                            if (!force && prevSubHash == subHash && localSubFile.exists()) {
                                nextSubHashes[deviceId] = subHash
                            } else {
                                val subResp = webDavClient.getText(
                                    baseUrl = settings.url,
                                    remotePath = settings.remotePath,
                                    relativeSegments = listOf("devices", deviceId, "subscriptions.json"),
                                    username = settings.username,
                                    password = settings.password,
                                )
                                if (subResp.text != null) {
                                    writeAtomic(localSubFile, subResp.text)
                                    nextSubHashes[deviceId] = subHash
                                    pulledCount += 1
                                }
                            }
                        } else if (force || !localSubFile.exists()) {
                            // Best-effort probe for older meta.json without subscriptionsSha256
                            val subResp = webDavClient.getText(
                                baseUrl = settings.url,
                                remotePath = settings.remotePath,
                                relativeSegments = listOf("devices", deviceId, "subscriptions.json"),
                                username = settings.username,
                                password = settings.password,
                            )
                            if (subResp.text != null) {
                                writeAtomic(localSubFile, subResp.text)
                                nextSubHashes[deviceId] = sha256(subResp.text)
                                pulledCount += 1
                            }
                        } else if (prevSubHash != null) {
                            nextSubHashes[deviceId] = prevSubHash
                        }

                        nextDevices[deviceId] = RemoteDeviceSummary(
                            deviceId = deviceId,
                            deviceName = meta.deviceName.ifBlank { meta.hostname.ifBlank { deviceId.take(8) } },
                            hostname = meta.hostname,
                            updatedAt = meta.updatedAt.ifBlank { null },
                            monthCount = expectedFiles.size,
                            totalRows = totalRows,
                        )
                    } else {
                        val files = webDavClient.listDirectory(
                            baseUrl = settings.url,
                            remotePath = settings.remotePath,
                            relativeSegments = listOf("devices", deviceId),
                            username = settings.username,
                            password = settings.password,
                        )
                        for (file in files) {
                            if (file.isCollection) continue
                            val m = MONTH_FILE_RE.matchEntire(file.name) ?: continue
                            val month = m.groupValues[1]
                            expectedFiles.add(file.name)
                            val marker = file.etag ?: file.lastModified ?: ""
                            val localFile = File(localDevDir, file.name)
                            if (!force && marker.isNotEmpty() && prevDevHashes[month] == marker && localFile.exists()) {
                                nextDevHashes[month] = marker
                                continue
                            }
                            val fileResp = webDavClient.getText(
                                baseUrl = settings.url,
                                remotePath = settings.remotePath,
                                relativeSegments = listOf("devices", deviceId, file.name),
                                username = settings.username,
                                password = settings.password,
                            )
                            if (fileResp.text != null) {
                                writeAtomic(localFile, fileResp.text)
                                nextDevHashes[month] = marker.ifEmpty { sha256(fileResp.text) }
                                pulledCount += 1
                            }
                        }
                        nextDevices[deviceId] = RemoteDeviceSummary(
                            deviceId = deviceId,
                            deviceName = deviceId.take(8),
                            monthCount = expectedFiles.size,
                        )
                    }

                    localDevDir.listFiles()?.forEach { f ->
                        if (MONTH_FILE_RE.matches(f.name) && f.name !in expectedFiles) {
                            f.delete()
                        }
                    }
                    nextPulled[deviceId] = nextDevHashes
                }

                devicesDir.listFiles()?.forEach { dir ->
                    if (dir.isDirectory && dir.name !in activeIds) {
                        dir.deleteRecursively()
                    }
                }

                saveSyncState(
                    LocalSyncState(
                        lastSyncAt = nowIso,
                        lastError = null,
                        pulledHashes = nextPulled,
                        pulledSubscriptionHashes = nextSubHashes,
                        devices = nextDevices,
                    ),
                )

                val subs = loadCachedSubscriptions()
                val buckets = loadCachedDeviceBuckets()
                updateWidgetSnapshot(buckets, subs, settings, nowIso)

                SyncOutcome(
                    ok = true,
                    pulledFiles = pulledCount,
                    deviceCount = nextDevices.size,
                    subscriptionCount = subs.size,
                    syncedAt = nowIso,
                )
            } catch (e: Exception) {
                val msg = e.message ?: e.javaClass.simpleName
                saveSyncState(prevState.copy(lastError = msg))
                SyncOutcome(
                    ok = false,
                    pulledFiles = pulledCount,
                    deviceCount = prevState.devices.size,
                    subscriptionCount = 0,
                    syncedAt = nowIso,
                    error = msg,
                )
            }
        }

    fun updateWidgetSnapshot(
        deviceBuckets: Map<String, List<QueueBucket>>,
        subscriptions: List<SubscriptionChannel>,
        settings: WebDavSettings,
        updatedAt: String = Instant.now().toString(),
    ) {
        val todaySnap = aggregate(deviceBuckets, null, TimeRange.TODAY)
        val topSub = subscriptions.firstOrNull { it.windows.isNotEmpty() }
            ?: subscriptions.firstOrNull { it.summaryRows.isNotEmpty() }
        val topWin = topSub?.windows?.maxByOrNull { it.usedPercent }
        val topSummary = topSub?.summaryRows?.firstOrNull()
        saveWidgetSnapshot(
            WidgetSnapshot(
                todayTokens = todaySnap.totalTokens,
                todayCostUsd = todaySnap.totalCostUsd,
                todayRequests = todaySnap.requestCount,
                cacheHitPct = todaySnap.cacheHitRate?.let { (it * 100f).roundToInt() },
                currency = settings.currency.code,
                cnyPerUsd = settings.cnyPerUsd,
                topSubLabel = topSub?.label,
                topSubWindowLabel = topWin?.label ?: topSummary?.label,
                topSubUsedPct = topWin?.usedPercent?.roundToInt(),
                topSubValueText = topWin?.valueText ?: topSummary?.value,
                updatedAt = updatedAt,
            ),
        )
    }

    suspend fun loadCachedDeviceBuckets(): Map<String, List<QueueBucket>> = withContext(Dispatchers.IO) {
        val result = LinkedHashMap<String, List<QueueBucket>>()
        val dirs = devicesDir.listFiles()?.filter { it.isDirectory && SAFE_DEVICE_ID_RE.matches(it.name) }
            ?: return@withContext result

        for (dir in dirs.sortedBy { it.name }) {
            val rows = mutableListOf<QueueBucket>()
            val files = dir.listFiles()?.filter { it.isFile && MONTH_FILE_RE.matches(it.name) }
                ?.sortedBy { it.name }
                ?: continue
            for (file in files) {
                file.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        val trimmed = line.trim()
                        if (trimmed.isNotEmpty()) {
                            runCatching { json.decodeFromString<QueueBucket>(trimmed) }
                                .getOrNull()
                                ?.let { rows.add(it) }
                        }
                    }
                }
            }
            result[dir.name] = rows
        }
        result
    }

    /** Load & merge cached subscription snapshots across synced devices (newest fetchedAt wins per channel). */
    suspend fun loadCachedSubscriptions(selectedDeviceId: String? = null): List<SubscriptionChannel> =
        withContext(Dispatchers.IO) {
            val bestByChannel = LinkedHashMap<String, SubscriptionChannel>()
            val dirs = devicesDir.listFiles()?.filter { it.isDirectory && SAFE_DEVICE_ID_RE.matches(it.name) }
                ?: return@withContext emptyList()
            for (dir in dirs.sortedBy { it.name }) {
                if (selectedDeviceId != null && dir.name != selectedDeviceId) continue
                val subFile = File(dir, "subscriptions.json")
                if (!subFile.exists()) continue
                val bundle = runCatching {
                    json.decodeFromString<SubscriptionBundle>(subFile.readText())
                }.getOrNull() ?: continue
                for (ch in bundle.channels) {
                    if (ch.windows.isEmpty() && ch.summaryRows.isEmpty()) continue
                    val prev = bestByChannel[ch.channelId]
                    if (prev == null || ch.fetchedAt >= prev.fetchedAt) {
                        bestByChannel[ch.channelId] = ch
                    }
                }
            }
            bestByChannel.values.sortedWith(
                compareByDescending<SubscriptionChannel> { it.windows.isNotEmpty() }
                    .thenByDescending { ch -> ch.windows.maxOfOrNull { it.usedPercent } ?: 0.0 },
            )
        }

    fun aggregate(
        deviceBuckets: Map<String, List<QueueBucket>>,
        selectedDeviceId: String?,
        range: TimeRange,
        selectedSources: Set<String> = emptySet(),
        selectedDate: LocalDate? = null,
    ): UsageSnapshot = UsageAggregator.aggregate(
        deviceBuckets = deviceBuckets,
        selectedDeviceId = selectedDeviceId,
        range = range,
        pricing = pricingEngine,
        selectedSources = selectedSources,
        selectedDate = selectedDate,
    )

    private fun writeAtomic(file: File, content: String) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(content)
        tmp.renameTo(file)
    }

    private fun sha256(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private val SAFE_DEVICE_ID_RE = Regex("^[a-zA-Z0-9._-]{1,128}$")
        private val MONTH_RE = Regex("^\\d{4}-\\d{2}$")
        private val MONTH_FILE_RE = Regex("^(\\d{4}-\\d{2})\\.jsonl$")
    }
}
