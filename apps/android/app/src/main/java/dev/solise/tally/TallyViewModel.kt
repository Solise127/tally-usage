package dev.solise.tally

import android.app.Application
import android.content.Context
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.solise.tally.data.CurrencyMode
import dev.solise.tally.data.CurrencyRateSource
import dev.solise.tally.data.ExchangeRateClient
import dev.solise.tally.data.LocalSyncState
import dev.solise.tally.data.PricingCatalogItem
import dev.solise.tally.data.QueueBucket
import dev.solise.tally.data.ReceiptExporter
import dev.solise.tally.data.ReceiptTheme
import dev.solise.tally.data.SubscriptionChannel
import dev.solise.tally.data.SyncOutcome
import dev.solise.tally.data.TallyRepository
import dev.solise.tally.data.ThemeMode
import dev.solise.tally.data.TimeRange
import dev.solise.tally.data.UsageSnapshot
import dev.solise.tally.data.WebDavSettings
import dev.solise.tally.data.WebDavTestResult
import dev.solise.tally.widget.TallyWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class TallyUiState(
    val settings: WebDavSettings = WebDavSettings(),
    val syncState: LocalSyncState = LocalSyncState(),
    val subscriptions: List<SubscriptionChannel> = emptyList(),
    val pricingCatalog: List<PricingCatalogItem> = emptyList(),
    val selectedRange: TimeRange = TimeRange.DAYS_7,
    val selectedDeviceId: String? = null,
    val selectedSources: Set<String> = emptySet(),
    val selectedProject: String? = null,
    val selectedDate: LocalDate? = null,
    val snapshot: UsageSnapshot = UsageSnapshot.empty(),
    val syncing: Boolean = false,
    val testing: Boolean = false,
    val refreshingRate: Boolean = false,
    val rateStatusMessage: String? = null,
    val testResult: WebDavTestResult? = null,
    val lastOutcome: SyncOutcome? = null,
    val toastMessage: String? = null,
    val showReceipt: Boolean = false,
    val receiptTheme: ReceiptTheme = ReceiptTheme.CLASSIC,
    val receiptBusy: Boolean = false,
    val receiptFeedback: String? = null,
    val receiptFeedbackError: Boolean = false,
    val cacheReady: Boolean = false,
)

class TallyViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = TallyRepository(application.applicationContext)
    private var cachedBuckets: Map<String, List<QueueBucket>> = emptyMap()
    private var lastSyncAttemptMs: Long = 0L
    private var autoRefreshJob: Job? = null

    private val _uiState = MutableStateFlow(TallyUiState())
    val uiState: StateFlow<TallyUiState> = _uiState.asStateFlow()

    init {
        val settings = repo.loadSettings()
        val syncState = repo.loadSyncState()
        _uiState.update { it.copy(settings = settings, syncState = syncState) }
        restartAutoRefreshLoop(settings.autoRefreshSeconds)
        viewModelScope.launch {
            val catalog = withContext(Dispatchers.IO) { repo.loadPricingCatalog() }
            _uiState.update { it.copy(pricingCatalog = catalog) }
        }
        viewModelScope.launch {
            // Auto-calibrate live USD/CNY exchange rate on startup (12h cache, matches Windows currency.ts)
            refreshExchangeRate(force = false, silent = true)
        }
        viewModelScope.launch {
            reloadFromCache()
            if (settings.isConfigured) {
                syncNow(silent = true)
            }
        }
    }

    private suspend fun reloadFromCache() {
        cachedBuckets = repo.loadCachedDeviceBuckets()
        val state = _uiState.value
        val validDevice = state.selectedDeviceId?.takeIf { it in cachedBuckets.keys }
        val subs = repo.loadCachedSubscriptions(validDevice)
        val snap = withContext(Dispatchers.Default) {
            repo.aggregate(
                deviceBuckets = cachedBuckets,
                selectedDeviceId = validDevice,
                range = state.selectedRange,
                selectedSources = state.selectedSources,
                selectedDate = state.selectedDate,
            )
        }
        val validProject = state.selectedProject?.takeIf { p ->
            snap.projectItems.any { it.project == p }
        }
        repo.updateWidgetSnapshot(cachedBuckets, subs, state.settings)
        TallyWidgetProvider.requestUpdate(getApplication())
        _uiState.update {
            it.copy(
                selectedDeviceId = validDevice,
                selectedProject = validProject,
                subscriptions = subs,
                snapshot = snap,
                syncState = repo.loadSyncState(),
                cacheReady = true,
            )
        }
    }

    fun onAppResumed() {
        val settings = _uiState.value.settings
        if (!settings.isConfigured || _uiState.value.syncing) return
        val now = System.currentTimeMillis()
        if (now - lastSyncAttemptMs >= 15_000L) {
            syncNow(force = false, silent = true)
        }
    }

    fun selectRange(range: TimeRange) {
        if (_uiState.value.selectedRange == range && _uiState.value.selectedDate == null) return
        _uiState.update { it.copy(selectedRange = range, selectedDate = null, selectedProject = null) }
        recomputeSnapshot()
    }

    fun selectDate(date: LocalDate?) {
        val next = if (_uiState.value.selectedDate == date) null else date
        _uiState.update { it.copy(selectedDate = next) }
        recomputeSnapshot()
    }

    fun selectDevice(deviceId: String?) {
        if (_uiState.value.selectedDeviceId == deviceId) return
        _uiState.update { it.copy(selectedDeviceId = deviceId, selectedProject = null) }
        viewModelScope.launch {
            val subs = repo.loadCachedSubscriptions(deviceId)
            _uiState.update { it.copy(subscriptions = subs) }
            recomputeSnapshot()
        }
    }

    /** Multi-select tool filter matching Windows DashboardFilter `selectedTools: string[]`. */
    fun toggleSource(source: String) {
        val cur = _uiState.value.selectedSources
        val next = if (source in cur) cur - source else cur + source
        _uiState.update { it.copy(selectedSources = next) }
        recomputeSnapshot()
    }

    fun clearSources() {
        if (_uiState.value.selectedSources.isEmpty()) return
        _uiState.update { it.copy(selectedSources = emptySet()) }
        recomputeSnapshot()
    }

    fun selectProject(project: String?) {
        val next = if (_uiState.value.selectedProject == project) null else project
        _uiState.update { it.copy(selectedProject = next) }
    }

    fun setHideProjectNames(hide: Boolean) {
        val next = _uiState.value.settings.copy(hideProjectNames = hide)
        repo.saveSettings(next)
        _uiState.update { it.copy(settings = next) }
    }

    fun toggleSubChannelVisibility(channelId: String) {
        val cur = _uiState.value.settings.hiddenSubChannels
        val nextSet = if (channelId in cur) cur - channelId else cur + channelId
        val next = _uiState.value.settings.copy(hiddenSubChannels = nextSet)
        repo.saveSettings(next)
        _uiState.update { it.copy(settings = next) }
    }

    /** Cycle USD -> CNY -> BOTH from the top bar pill. */
    fun toggleCurrency() {
        val current = _uiState.value.settings
        val nextMode = when (current.currency) {
            CurrencyMode.USD -> CurrencyMode.CNY
            CurrencyMode.CNY -> CurrencyMode.BOTH
            CurrencyMode.BOTH -> CurrencyMode.USD
        }
        setCurrencyMode(nextMode)
    }

    fun setCurrencyMode(mode: CurrencyMode) {
        val next = _uiState.value.settings.copy(currency = mode)
        repo.saveSettings(next)
        _uiState.update { it.copy(settings = next) }
        viewModelScope.launch(Dispatchers.IO) {
            repo.updateWidgetSnapshot(cachedBuckets, _uiState.value.subscriptions, next)
            TallyWidgetProvider.requestUpdate(getApplication())
        }
    }

    fun setManualExchangeRate(overrideRate: Double?) {
        val current = _uiState.value.settings
        val valid = overrideRate?.takeIf { it.isFinite() && it > 0.0 }
        val (effective, source) = when {
            valid != null -> valid to CurrencyRateSource.MANUAL
            current.remoteRate != null -> current.remoteRate to CurrencyRateSource.REMOTE
            else -> ExchangeRateClient.DEFAULT_USD_CNY_RATE to CurrencyRateSource.DEFAULT
        }
        val next = current.copy(
            manualRateOverride = valid,
            cnyPerUsd = effective,
            rateSource = source,
        )
        repo.saveSettings(next)
        val status = if (valid != null) {
            "已使用手动汇率 1 USD = $valid CNY"
        } else {
            "已改回自动汇率（1 USD = $effective CNY）"
        }
        _uiState.update { it.copy(settings = next, rateStatusMessage = status) }
        if (valid == null) {
            refreshExchangeRate(force = false, silent = true)
        }
        viewModelScope.launch(Dispatchers.IO) {
            repo.updateWidgetSnapshot(cachedBuckets, _uiState.value.subscriptions, next)
            TallyWidgetProvider.requestUpdate(getApplication())
        }
    }

    fun refreshExchangeRate(force: Boolean = true, silent: Boolean = false) {
        if (_uiState.value.refreshingRate) return
        viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(refreshingRate = true, rateStatusMessage = null) }
            }
            val result = repo.refreshExchangeRate(force = force)
            result.fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            settings = updated,
                            refreshingRate = false,
                            rateStatusMessage = if (!silent) {
                                "已更新为 1 USD = ${String.format("%.4f", updated.cnyPerUsd).trimEnd('0').trimEnd('.')} CNY"
                            } else {
                                it.rateStatusMessage
                            },
                        )
                    }
                    withContext(Dispatchers.IO) {
                        repo.updateWidgetSnapshot(cachedBuckets, _uiState.value.subscriptions, updated)
                        TallyWidgetProvider.requestUpdate(getApplication())
                    }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            refreshingRate = false,
                            rateStatusMessage = if (!silent) "汇率更新失败，继续使用当前汇率" else it.rateStatusMessage,
                        )
                    }
                },
            )
        }
    }

    fun updateThemeAndRefresh(themeMode: ThemeMode, autoRefreshSeconds: Int) {
        val next = _uiState.value.settings.copy(
            themeMode = themeMode,
            autoRefreshSeconds = autoRefreshSeconds,
        )
        repo.saveSettings(next)
        _uiState.update { it.copy(settings = next) }
        restartAutoRefreshLoop(autoRefreshSeconds)
    }

    private fun restartAutoRefreshLoop(intervalSec: Int) {
        autoRefreshJob?.cancel()
        autoRefreshJob = null
        if (intervalSec <= 0) return
        autoRefreshJob = viewModelScope.launch {
            while (isActive) {
                delay(intervalSec * 1000L)
                if (_uiState.value.settings.isConfigured && !_uiState.value.syncing) {
                    syncNow(force = false, silent = true)
                }
            }
        }
    }

    fun setShowReceipt(show: Boolean) {
        _uiState.update {
            it.copy(
                showReceipt = show,
                receiptFeedback = if (show) null else it.receiptFeedback,
                receiptFeedbackError = false,
            )
        }
    }

    fun setReceiptTheme(theme: ReceiptTheme) {
        _uiState.update { it.copy(receiptTheme = theme, receiptFeedback = null, receiptFeedbackError = false) }
    }

    fun saveReceiptToGallery(context: Context, deviceLabel: String) {
        val state = _uiState.value
        if (state.receiptBusy) return
        _uiState.update { it.copy(receiptBusy = true, receiptFeedback = null, receiptFeedbackError = false) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val bmp = ReceiptExporter.renderReceiptBitmap(
                    context = context.applicationContext,
                    snapshot = state.snapshot,
                    deviceLabel = deviceLabel,
                    currency = state.settings.currency,
                    cnyPerUsd = state.settings.cnyPerUsd,
                    theme = state.receiptTheme,
                )
                try {
                    ReceiptExporter.saveToGallery(context.applicationContext, bmp)
                } finally {
                    bmp.recycle()
                }
            }
            val (msg, isErr) = result.fold(
                onSuccess = { name -> "已保存到相册 Pictures/Tally/$name" to false },
                onFailure = { err -> "保存失败：${err.message ?: err.javaClass.simpleName}" to true },
            )
            Toast.makeText(context.applicationContext, msg, Toast.LENGTH_SHORT).show()
            _uiState.update {
                it.copy(
                    receiptBusy = false,
                    receiptFeedback = msg,
                    receiptFeedbackError = isErr,
                )
            }
        }
    }

    fun shareReceiptImage(activityContext: Context, deviceLabel: String) {
        val state = _uiState.value
        if (state.receiptBusy) return
        _uiState.update { it.copy(receiptBusy = true, receiptFeedback = null, receiptFeedbackError = false) }
        viewModelScope.launch {
            val bmpResult = withContext(Dispatchers.IO) {
                runCatching {
                    ReceiptExporter.renderReceiptBitmap(
                        context = activityContext.applicationContext,
                        snapshot = state.snapshot,
                        deviceLabel = deviceLabel,
                        currency = state.settings.currency,
                        cnyPerUsd = state.settings.cnyPerUsd,
                        theme = state.receiptTheme,
                    )
                }
            }
            val result = bmpResult.fold(
                onSuccess = { bmp ->
                    try {
                        ReceiptExporter.shareReceipt(activityContext, bmp)
                    } finally {
                        bmp.recycle()
                    }
                },
                onFailure = { Result.failure(it) },
            )
            if (result.isFailure) {
                val msg = "分享失败：${result.exceptionOrNull()?.message ?: "无法拉起系统分享"}"
                Toast.makeText(activityContext.applicationContext, msg, Toast.LENGTH_SHORT).show()
                _uiState.update {
                    it.copy(
                        receiptBusy = false,
                        receiptFeedback = msg,
                        receiptFeedbackError = true,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        receiptBusy = false,
                        receiptFeedback = "已拉起系统分享面板",
                        receiptFeedbackError = false,
                    )
                }
            }
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun testConnection(draft: WebDavSettings) {
        if (_uiState.value.testing) return
        viewModelScope.launch {
            _uiState.update { it.copy(testing = true, testResult = null) }
            val result = repo.testConnection(draft)
            _uiState.update { it.copy(testing = false, testResult = result) }
        }
    }

    fun saveAndSync(draft: WebDavSettings) {
        repo.saveSettings(draft)
        _uiState.update { it.copy(settings = draft, testResult = null) }
        syncNow(force = true, silent = false)
    }

    fun syncNow(force: Boolean = false, silent: Boolean = false) {
        val settings = _uiState.value.settings
        if (!settings.isConfigured) {
            if (!silent) {
                _uiState.update { it.copy(toastMessage = "请先在设置页配置 WebDAV 地址") }
            }
            return
        }
        if (_uiState.value.syncing) return

        lastSyncAttemptMs = System.currentTimeMillis()
        viewModelScope.launch {
            _uiState.update { it.copy(syncing = true) }
            val outcome = repo.syncFromWebDav(settings, force = force)
            reloadFromCache()
            val message = when {
                !outcome.ok -> "同步失败：${outcome.error ?: "未知错误"}"
                silent -> null
                outcome.deviceCount == 0 -> "已连接，但远端暂无设备数据（请先在电脑端同步）"
                else -> {
                    val subNote = if (outcome.subscriptionCount > 0) "，${outcome.subscriptionCount} 个订阅渠道" else ""
                    "同步完成：${outcome.deviceCount} 台设备$subNote"
                }
            }
            _uiState.update {
                it.copy(
                    syncing = false,
                    lastOutcome = outcome,
                    toastMessage = message,
                )
            }
        }
    }

    private fun recomputeSnapshot() {
        val state = _uiState.value
        viewModelScope.launch {
            val snap = withContext(Dispatchers.Default) {
                repo.aggregate(
                    deviceBuckets = cachedBuckets,
                    selectedDeviceId = state.selectedDeviceId,
                    range = state.selectedRange,
                    selectedSources = state.selectedSources,
                    selectedDate = state.selectedDate,
                )
            }
            val validProject = state.selectedProject?.takeIf { p ->
                snap.projectItems.any { it.project == p }
            }
            _uiState.update { it.copy(snapshot = snap, selectedProject = validProject) }
        }
    }
}
