package dev.solise.tally.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

@Serializable
data class LocalMetricEvidence(
    val version: Int = 1,
    val requestCount: Long = 0L,
    val requestCountComplete: Boolean = false,
    val cacheReadComplete: Boolean = false,
    val cacheWriteComplete: Boolean = false,
)

@Serializable
data class QueueBucket(
    @SerialName("local_metrics") val localMetrics: LocalMetricEvidence? = null,
    @SerialName("hour_start") val hourStart: String = "",
    val source: String = "",
    val model: String = "",
    val project: String = "",
    val collector: String? = null,
    @SerialName("input_tokens") val inputTokens: Long = 0L,
    @SerialName("output_tokens") val outputTokens: Long = 0L,
    @SerialName("cached_input_tokens") val cachedInputTokens: Long = 0L,
    @SerialName("cache_creation_input_tokens") val cacheCreationInputTokens: Long = 0L,
    @SerialName("reasoning_output_tokens") val reasoningOutputTokens: Long = 0L,
    @SerialName("total_tokens") val totalTokens: Long = 0L,
    @SerialName("conversation_count") val conversationCount: Long = 0L,
    @SerialName("reported_cost_usd") val reportedCostUsd: Double? = null,
) {
    fun bucketKey(): String {
        val c = collector?.trim().orEmpty()
        return "$source|$c|$model|$project|$hourStart"
    }

    fun computedTokens(): Long =
        inputTokens + outputTokens + cachedInputTokens + cacheCreationInputTokens + reasoningOutputTokens
}

@Serializable
data class SubscriptionWindow(
    val id: String = "",
    val label: String = "",
    val usedPercent: Double = 0.0,
    val resetsAt: Long? = null,
    val detail: String? = null,
    val valueText: String? = null,
    val hideProgress: Boolean = false,
    val resetDisplay: String? = null,
)

@Serializable
data class SubscriptionSummaryRow(
    val label: String = "",
    val value: String = "",
)

@Serializable
data class SubscriptionChannel(
    val channelId: String = "",
    val label: String = "",
    val planLabel: String? = null,
    val fetchedAt: Long = 0L,
    val windows: List<SubscriptionWindow> = emptyList(),
    val summaryRows: List<SubscriptionSummaryRow> = emptyList(),
)

@Serializable
data class SubscriptionBundle(
    val schemaVersion: Int = 1,
    val deviceId: String = "",
    val deviceName: String = "",
    val updatedAt: String = "",
    val channels: List<SubscriptionChannel> = emptyList(),
)

@Serializable
data class RemoteMonthMeta(
    val sha256: String = "",
    val rows: Int = 0,
    val bytes: Long = 0L,
    val updatedAt: String = "",
)

@Serializable
data class RemoteDeviceMeta(
    val schemaVersion: Int = 1,
    val deviceId: String = "",
    val deviceName: String = "",
    val hostname: String = "",
    val updatedAt: String = "",
    val months: Map<String, RemoteMonthMeta> = emptyMap(),
    val subscriptionsSha256: String? = null,
)

@Serializable
data class RemoteDeviceSummary(
    val deviceId: String,
    val deviceName: String,
    val hostname: String = "",
    val updatedAt: String? = null,
    val monthCount: Int = 0,
    val totalRows: Int = 0,
)

@Serializable
data class LocalSyncState(
    val schemaVersion: Int = 1,
    val lastSyncAt: String? = null,
    val lastError: String? = null,
    val pulledHashes: Map<String, Map<String, String>> = emptyMap(),
    val pulledSubscriptionHashes: Map<String, String> = emptyMap(),
    val devices: Map<String, RemoteDeviceSummary> = emptyMap(),
)

@Serializable
data class WidgetSnapshot(
    val todayTokens: Long = 0L,
    val todayCostUsd: Double = 0.0,
    val todayRequests: Long = 0L,
    val cacheHitPct: Int? = null,
    val currency: String = "USD",
    val cnyPerUsd: Double = 7.0,
    val topSubLabel: String? = null,
    val topSubWindowLabel: String? = null,
    val topSubUsedPct: Int? = null,
    val topSubValueText: String? = null,
    val updatedAt: String? = null,
)

enum class TimeRange(val label: String, val days: Int?) {
    TODAY("今天", 1),
    DAYS_7("7天", 7),
    DAYS_30("30天", 30),
    DAYS_90("90天", 90),
    ALL("全部", null),
}

enum class CurrencyMode(val symbol: String, val code: String, val label: String) {
    USD("$", "USD", "美元"),
    CNY("¥", "CNY", "人民币"),
    BOTH("$≈¥", "BOTH", "同时显示"),
}

enum class CurrencyRateSource(val label: String) {
    DEFAULT("内置默认汇率"),
    REMOTE("自动更新"),
    MANUAL("手动填写"),
}

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

enum class ReceiptTheme(val label: String) {
    CLASSIC("经典热敏"),
    DARK("暗夜碳黑"),
    AURORA("极光蓝"),
}

data class WebDavSettings(
    val url: String = "",
    val remotePath: String = "tally-usage",
    val username: String = "",
    val password: String = "",
    val currency: CurrencyMode = CurrencyMode.USD,
    /** Effective CNY per 1 USD (manual override > remote live rate > default 7.0). */
    val cnyPerUsd: Double = ExchangeRateClient.DEFAULT_USD_CNY_RATE,
    val rateSource: CurrencyRateSource = CurrencyRateSource.DEFAULT,
    val remoteRate: Double? = null,
    val remoteRateUpdatedAt: String? = null,
    val manualRateOverride: Double? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val autoRefreshSeconds: Int = 0,
    val hiddenSubChannels: Set<String> = emptySet(),
    val hideProjectNames: Boolean = false,
) {
    val isConfigured: Boolean
        get() = url.trim().startsWith("http://", ignoreCase = true) ||
            url.trim().startsWith("https://", ignoreCase = true)
}

data class HeatmapDayModelEntry(
    val model: String,
    val source: String,
    val tokens: Long,
    val costUsd: Double,
)

data class DailyPoint(
    val date: LocalDate,
    val tokens: Long,
    val costUsd: Double,
    val topModels: List<HeatmapDayModelEntry> = emptyList(),
)

data class TrendPoint(
    val label: String,
    val tokens: Long,
    val costUsd: Double,
    val inputTokens: Long = 0L,
    val cachedInputTokens: Long = 0L,
    val outputTokens: Long = 0L,
    val otherTokens: Long = 0L,
    val requestCount: Long = 0L,
)

data class BreakdownItem(
    val key: String,
    val label: String,
    val subtitle: String? = null,
    val providerKey: String? = null,
    val tokens: Long,
    val costUsd: Double,
    val pct: Float,
    val accentHex: Long,
)

data class ProjectModelSlice(
    val model: String,
    val source: String,
    val tokens: Long,
    val costUsd: Double,
    val accentHex: Long,
)

data class ProjectUsageItem(
    val project: String,
    val label: String,
    val isUnknown: Boolean,
    val tokens: Long,
    val costUsd: Double,
    val pct: Float,
    val modelCount: Int,
    val topModels: List<ProjectModelSlice>,
    val bySource: List<BreakdownItem>,
    val byModel: List<BreakdownItem>,
)

data class PricingCatalogItem(
    val model: String,
    val displayName: String,
    val providerKey: String,
    val providerLabel: String,
    val input: Double,
    val output: Double,
    val cacheRead: Double,
    val cacheWrite: Double,
)

data class UsageSnapshot(
    val range: TimeRange,
    val selectedDate: LocalDate? = null,
    val isHourly: Boolean = false,
    val totalTokens: Long,
    val totalCostUsd: Double,
    val tokensChangePct: Float? = null,
    val costChangePct: Float? = null,
    val inputChangeTokens: Long? = null,
    val outputChangeTokens: Long? = null,
    val requestCount: Long = 0L,
    val conversationCount: Long = 0L,
    val inputTokens: Long,
    val outputTokens: Long,
    val cachedInputTokens: Long,
    val cacheCreationInputTokens: Long,
    val reasoningOutputTokens: Long,
    val cacheHitRate: Float?,
    val trendPoints: List<TrendPoint>,
    val dailyPoints: List<DailyPoint>,
    val heatmapPoints: List<DailyPoint>,
    val availableSources: List<String> = emptyList(),
    val bySource: List<BreakdownItem>,
    val byModel: List<BreakdownItem>,
    val byProject: List<BreakdownItem>,
    val projectItems: List<ProjectUsageItem> = emptyList(),
    val activeDays: Int,
) {
    companion object {
        fun empty(range: TimeRange = TimeRange.DAYS_7): UsageSnapshot = UsageSnapshot(
            range = range,
            totalTokens = 0L,
            totalCostUsd = 0.0,
            inputTokens = 0L,
            outputTokens = 0L,
            cachedInputTokens = 0L,
            cacheCreationInputTokens = 0L,
            reasoningOutputTokens = 0L,
            cacheHitRate = null,
            trendPoints = emptyList(),
            dailyPoints = emptyList(),
            heatmapPoints = emptyList(),
            bySource = emptyList(),
            byModel = emptyList(),
            byProject = emptyList(),
            projectItems = emptyList(),
            activeDays = 0,
        )
    }
}

object ToolCatalog {
    val subscriptionChannels: List<Pair<String, String>> = listOf(
        "trae-cn" to "Trae 国内版",
        "trae-global" to "Trae 国际版",
        "codex" to "Codex",
        "claude" to "Claude",
        "cursor" to "Cursor",
        "copilot" to "GitHub Copilot",
        "grok" to "Grok",
        "grokbot" to "Grok Bot",
        "kimi" to "Kimi",
        "zcode" to "ZCode",
        "antigravity" to "Antigravity",
        "qoder" to "Qoder",
        "minimax" to "MiniMax",
        "opencode" to "OpenCode",
        "deepseek" to "DeepSeek",
    )

    private val labels = mapOf(
        "claude" to "Claude",
        "codex" to "Codex",
        "cursor" to "Cursor",
        "antigravity" to "Antigravity",
        "trae" to "Trae",
        "trae-cn" to "Trae 国内版",
        "trae-global" to "Trae 国际版",
        "qoder" to "Qoder",
        "gemini" to "Gemini",
        "opencode" to "OpenCode",
        "copilot" to "Copilot",
        "dsh" to "DeepSeek Harness",
        "deepseek" to "DeepSeek",
        "workbuddy" to "WorkBuddy",
        "codebuddy" to "CodeBuddy",
        "mimo" to "Mimo",
        "minimax" to "MiniMax",
        "pi" to "pi",
        "pi-desktop" to "PI-Desktop",
        "kimi" to "Kimi",
        "roocode" to "Roo Code",
        "cline" to "Cline",
        "kiro" to "Kiro",
        "droid" to "Droid",
        "amp" to "Amp",
        "qwen" to "Qwen Code",
        "grok" to "Grok",
        "grokbot" to "Grok Bot",
        "zcode" to "ZCode",
        "deveco" to "DevEco Code",
        "openclaw" to "OpenClaw",
        "autoclaw" to "AutoClaw",
        "hermes" to "Hermes",
        "kinetaios" to "KinetAios",
        "every-code" to "Every Code",
        "omp" to "OMP",
        "kilo-cli" to "Kilo CLI",
        "kilocode" to "Kilo Code",
        "goose" to "Goose",
        "zed" to "Zed",
        "warp" to "Warp",
        "wps-comate" to "WPS Comate",
        "codearts-agent" to "CodeArts Agent",
    )

    private val palette = listOf(
        0xFF0485F7L,
        0xFF4FBD91L,
        0xFFF0A12BL,
        0xFF8B6EE8L,
        0xFFE45B55L,
        0xFFD65791L,
        0xFF20A5A5L,
        0xFF7E8797L,
    )

    private val sourceColors = mapOf(
        "claude" to 0xFFF0A12BL,
        "codex" to 0xFF4FBD91L,
        "cursor" to 0xFF0485F7L,
        "antigravity" to 0xFF1A73E8L,
        "dsh" to 0xFF4D6BFEL,
        "deepseek" to 0xFF4D6BFEL,
        "workbuddy" to 0xFF0EA5E9L,
        "codebuddy" to 0xFF0052D9L,
        "copilot" to 0xFF6E40C9L,
        "gemini" to 0xFF4285F4L,
        "trae" to 0xFF0D9488L,
        "trae-cn" to 0xFF0D9488L,
        "trae-global" to 0xFF0D9488L,
        "qoder" to 0xFFE85D04L,
        "mimo" to 0xFFFF6900L,
        "minimax" to 0xFFEF4444L,
        "pi" to 0xFFF59E0BL,
        "opencode" to 0xFFFF5C00L,
        "kimi" to 0xFF6366F1L,
        "roocode" to 0xFF14B8A6L,
        "cline" to 0xFFF97316L,
        "zed" to 0xFF084CCFL,
        "warp" to 0xFF01A4FFL,
    )

    fun displayName(source: String): String =
        labels[source.lowercase(Locale.ROOT)] ?: source.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
        }

    fun colorFor(key: String): Long {
        val base = key.lowercase(Locale.ROOT).substringBefore('-')
        sourceColors[key.lowercase(Locale.ROOT)]?.let { return it }
        sourceColors[base]?.let { return it }
        val idx = abs(key.hashCode()) % palette.size
        return palette[idx]
    }
}

object Formatters {
    fun formatTokens(tokens: Long): String {
        val absVal = abs(tokens)
        return when {
            absVal >= 1_000_000_000L -> String.format(Locale.US, "%.2fB", tokens / 1_000_000_000.0)
                .replace(Regex("\\.?0+B$"), "B")
            absVal >= 1_000_000L -> String.format(Locale.US, "%.1fM", tokens / 1_000_000.0)
                .replace(Regex("\\.0M$"), "M")
            absVal >= 1_000L -> String.format(Locale.US, "%.1fK", tokens / 1_000.0)
                .replace(Regex("\\.0K$"), "K")
            else -> tokens.toString()
        }
    }

    fun formatExactNumber(value: Long): String = String.format(Locale.US, "%,d", value)

    fun formatUsd(costUsd: Double): String = when {
        !costUsd.isFinite() || costUsd == 0.0 -> "$0.00"
        costUsd < 0.01 -> String.format(Locale.US, "$%.4f", costUsd)
        costUsd >= 1000.0 -> String.format(Locale.US, "$%,.2f", costUsd)
        else -> String.format(Locale.US, "$%.2f", costUsd)
    }

    fun formatCny(costUsd: Double, cnyPerUsd: Double): String {
        val amount = if (costUsd.isFinite()) costUsd * cnyPerUsd else 0.0
        return when {
            amount == 0.0 -> "¥0.00"
            amount < 0.01 -> String.format(Locale.US, "¥%.4f", amount)
            amount >= 1000.0 -> String.format(Locale.US, "¥%,.2f", amount)
            else -> String.format(Locale.US, "¥%.2f", amount)
        }
    }

    /** Primary metric amount: CNY when mode==CNY, USD when mode==USD or BOTH (matches Windows displayCostAmount). */
    fun formatCostPrimary(costUsd: Double, currency: CurrencyMode, cnyPerUsd: Double): String =
        when (currency) {
            CurrencyMode.CNY -> formatCny(costUsd, cnyPerUsd)
            CurrencyMode.USD, CurrencyMode.BOTH -> formatUsd(costUsd)
        }

    /** Secondary caption line: only shown for BOTH (`≈ ¥...`), or fallback opposite currency for receipts. */
    fun formatCostCaption(costUsd: Double, currency: CurrencyMode, cnyPerUsd: Double): String? =
        when (currency) {
            CurrencyMode.BOTH -> "≈ ${formatCny(costUsd, cnyPerUsd)}"
            CurrencyMode.USD -> null
            CurrencyMode.CNY -> null
        }

    /** Inline cost display (tables, tooltips, rows): matches Windows `formatCost(usd)`. */
    fun formatCost(costUsd: Double, currency: CurrencyMode, cnyPerUsd: Double): String =
        when (currency) {
            CurrencyMode.USD -> formatUsd(costUsd)
            CurrencyMode.CNY -> formatCny(costUsd, cnyPerUsd)
            CurrencyMode.BOTH -> "${formatUsd(costUsd)} ≈ ${formatCny(costUsd, cnyPerUsd)}"
        }

    /** Compact cost for narrow table cells / chart Y-axis / receipts. */
    fun formatCostCompact(costUsd: Double, currency: CurrencyMode, cnyPerUsd: Double): String =
        when (currency) {
            CurrencyMode.CNY -> formatCny(costUsd, cnyPerUsd)
            CurrencyMode.USD, CurrencyMode.BOTH -> formatUsd(costUsd)
        }

    fun formatRatePerMillion(usdPerM: Double, currency: CurrencyMode, cnyPerUsd: Double): String {
        if (!usdPerM.isFinite() || usdPerM <= 0.0) return "-"
        val value = if (currency == CurrencyMode.CNY) usdPerM * cnyPerUsd else usdPerM
        val sym = if (currency == CurrencyMode.CNY) "¥" else "$"
        val formatted = when {
            value >= 10.0 -> String.format(Locale.US, "%.2f", value)
            value >= 1.0 -> String.format(Locale.US, "%.3f", value).trimEnd('0').trimEnd('.')
            else -> String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        }
        return "$sym$formatted"
    }

    fun formatResetCountdown(resetsAtSec: Long?, nowSec: Long = Instant.now().epochSecond): String? {
        if (resetsAtSec == null || resetsAtSec <= 0L) return null
        val diff = resetsAtSec - nowSec
        if (diff <= 0L) return "即将重置"
        val days = diff / 86_400
        val hours = (diff % 86_400) / 3_600
        val mins = (diff % 3_600) / 60
        return when {
            days > 0 -> "${days}天${hours}小时后重置"
            hours > 0 -> "${hours}h ${mins}m 后重置"
            else -> "${mins.coerceAtLeast(1)} 分钟后重置"
        }
    }
}
