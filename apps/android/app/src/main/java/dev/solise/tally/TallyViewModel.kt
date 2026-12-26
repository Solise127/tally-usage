package dev.solise.tally

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.solise.tally.data.CurrencyMode
import dev.solise.tally.data.LocalSyncState
import dev.solise.tally.data.QueueBucket
import dev.solise.tally.data.SyncOutcome
import dev.solise.tally.data.TallyRepository
import dev.solise.tally.data.ThemeMode
import dev.solise.tally.data.TimeRange
import dev.solise.tally.data.UsageSnapshot
import dev.solise.tally.data.WebDavSettings
import dev.solise.tally.data.WebDavTestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TallyUiState(
    val settings: WebDavSettings = WebDavSettings(),
    val syncState: LocalSyncState = LocalSyncState(),
    val selectedRange: TimeRange = TimeRange.DAYS_7,
    val selectedDeviceId: String? = null,
    val snapshot: UsageSnapshot = UsageSnapshot.empty(),
    val syncing: Boolean = false,
    val testing: Boolean = false,
    val testResult: WebDavTestResult? = null,
    val lastOutcome: SyncOutcome? = null,
    val toastMessage: String? = null,
    val showReceipt: Boolean = false,
    val cacheReady: Boolean = false,
)

class TallyViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = TallyRepository(application.applicationContext)
    private var cachedBuckets: Map<String, List<QueueBucket>> = emptyMap()

    private val _uiState = MutableStateFlow(TallyUiState())
    val uiState: StateFlow<TallyUiState> = _uiState.asStateFlow()

    init {
        val settings = repo.loadSettings()
        val syncState = repo.loadSyncState()
        _uiState.update { it.copy(settings = settings, syncState = syncState) }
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
        val snap = withContext(Dispatchers.Default) {
            repo.aggregate(cachedBuckets, validDevice, state.selectedRange)
        }
        _uiState.update {
            it.copy(
                selectedDeviceId = validDevice,
                snapshot = snap,
                syncState = repo.loadSyncState(),
                cacheReady = true,
            )
        }
    }

    fun selectRange(range: TimeRange) {
        if (_uiState.value.selectedRange == range) return
        _uiState.update { it.copy(selectedRange = range) }
        recomputeSnapshot()
    }

    fun selectDevice(deviceId: String?) {
        if (_uiState.value.selectedDeviceId == deviceId) return
        _uiState.update { it.copy(selectedDeviceId = deviceId) }
        recomputeSnapshot()
    }

    fun toggleCurrency() {
        val current = _uiState.value.settings
        val next = current.copy(
            currency = if (current.currency == CurrencyMode.USD) CurrencyMode.CNY else CurrencyMode.USD,
        )
        repo.saveSettings(next)
        _uiState.update { it.copy(settings = next) }
    }

    fun updateAppearance(themeMode: ThemeMode, currency: CurrencyMode, cnyPerUsd: Double) {
        val next = _uiState.value.settings.copy(
            themeMode = themeMode,
            currency = currency,
            cnyPerUsd = cnyPerUsd.coerceIn(1.0, 100.0),
        )
        repo.saveSettings(next)
        _uiState.update { it.copy(settings = next) }
    }

    fun setShowReceipt(show: Boolean) {
        _uiState.update { it.copy(showReceipt = show) }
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

    fun saveOnly(draft: WebDavSettings) {
        repo.saveSettings(draft)
        _uiState.update { it.copy(settings = draft, toastMessage = "配置已保存") }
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

        viewModelScope.launch {
            _uiState.update { it.copy(syncing = true) }
            val outcome = repo.syncFromWebDav(settings, force = force)
            reloadFromCache()
            val message = when {
                !outcome.ok -> "同步失败：${outcome.error ?: "未知错误"}"
                silent -> null
                outcome.deviceCount == 0 -> "已连接，但远端暂无设备数据（请先在电脑端同步）"
                else -> "同步完成：共 ${outcome.deviceCount} 台设备，更新 ${outcome.pulledFiles} 个分片"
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
                repo.aggregate(cachedBuckets, state.selectedDeviceId, state.selectedRange)
            }
            _uiState.update { it.copy(snapshot = snap) }
        }
    }
}
