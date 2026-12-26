package dev.solise.tally.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.time.Instant

data class SyncOutcome(
    val ok: Boolean,
    val pulledFiles: Int,
    val deviceCount: Int,
    val syncedAt: String,
    val error: String? = null,
)

class TallyRepository(
    private val context: Context,
    private val webDavClient: WebDavClient = WebDavClient(),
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

    fun loadSettings(): WebDavSettings {
        val currency = runCatching {
            CurrencyMode.valueOf(prefs.getString("currency", CurrencyMode.USD.name) ?: CurrencyMode.USD.name)
        }.getOrDefault(CurrencyMode.USD)
        val theme = runCatching {
            ThemeMode.valueOf(prefs.getString("theme", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)
        val rate = prefs.getString("cny_per_usd", "7.2")?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 7.2
        return WebDavSettings(
            url = prefs.getString("url", "").orEmpty(),
            remotePath = prefs.getString("remote_path", "tally-usage").orEmpty().ifBlank { "tally-usage" },
            username = prefs.getString("username", "").orEmpty(),
            password = prefs.getString("password", "").orEmpty(),
            currency = currency,
            cnyPerUsd = rate,
            themeMode = theme,
        )
    }

    fun saveSettings(settings: WebDavSettings) {
        prefs.edit()
            .putString("url", settings.url.trim())
            .putString("remote_path", WebDavClient.normalizeRemotePath(settings.remotePath).ifBlank { "tally-usage" })
            .putString("username", settings.username.trim())
            .putString("password", settings.password)
            .putString("currency", settings.currency.name)
            .putString("cny_per_usd", settings.cnyPerUsd.toString())
            .putString("theme", settings.themeMode.name)
            .apply()
    }

    fun loadSyncState(): LocalSyncState {
        if (!stateFile.exists()) return LocalSyncState()
        return runCatching {
            json.decodeFromString<LocalSyncState>(stateFile.readText())
        }.getOrDefault(LocalSyncState())
    }

    private fun saveSyncState(state: LocalSyncState) {
        val tmp = File(cacheRoot, "state.json.tmp")
        tmp.writeText(json.encodeToString(state))
        tmp.renameTo(stateFile)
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
                    syncedAt = nowIso,
                    error = "请先配置 WebDAV 服务器地址",
                )
            }

            val prevState = loadSyncState()
            val nextPulled = mutableMapOf<String, Map<String, String>>()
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

                    // Remove stale month files for this device
                    localDevDir.listFiles()?.forEach { f ->
                        if (MONTH_FILE_RE.matches(f.name) && f.name !in expectedFiles) {
                            f.delete()
                        }
                    }
                    nextPulled[deviceId] = nextDevHashes
                }

                // Prune removed devices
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
                        devices = nextDevices,
                    ),
                )

                SyncOutcome(
                    ok = true,
                    pulledFiles = pulledCount,
                    deviceCount = nextDevices.size,
                    syncedAt = nowIso,
                )
            } catch (e: Exception) {
                val msg = e.message ?: e.javaClass.simpleName
                saveSyncState(prevState.copy(lastError = msg))
                SyncOutcome(
                    ok = false,
                    pulledFiles = pulledCount,
                    deviceCount = prevState.devices.size,
                    syncedAt = nowIso,
                    error = msg,
                )
            }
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

    fun aggregate(
        deviceBuckets: Map<String, List<QueueBucket>>,
        selectedDeviceId: String?,
        range: TimeRange,
    ): UsageSnapshot = UsageAggregator.aggregate(
        deviceBuckets = deviceBuckets,
        selectedDeviceId = selectedDeviceId,
        range = range,
        pricing = pricingEngine,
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
