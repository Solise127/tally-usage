package dev.solise.tally.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

@Serializable
data class QueueBucket(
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
    val devices: Map<String, RemoteDeviceSummary> = emptyMap(),
)

enum class TimeRange(val label: String, val days: Int?) {
    TODAY("今天", 1),
    DAYS_7("7天", 7),
    DAYS_30("30天", 30),
    DAYS_90("90天", 90),
    ALL("全部", null),
}

enum class CurrencyMode(val symbol: String, val code: String) {
    USD("$", "USD"),
    CNY("¥", "CNY"),
}

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

data class WebDavSettings(
    val url: String = "",
    val remotePath: String = "tally-usage",
    val username: String = "",
    val password: String = "",
    val currency: CurrencyMode = CurrencyMode.USD,
    val cnyPerUsd: Double = 7.2,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
) {
    val isConfigured: Boolean
        get() = url.trim().startsWith("http://", ignoreCase = true) ||
            url.trim().startsWith("https://", ignoreCase = true)
}

data class DailyPoint(
    val date: LocalDate,
    val tokens: Long,
    val costUsd: Double,
)

data class BreakdownItem(
    val key: String,
    val label: String,
    val subtitle: String? = null,
    val tokens: Long,
    val costUsd: Double,
    val pct: Float,
    val accentHex: Long,
)

data class UsageSnapshot(
    val range: TimeRange,
    val totalTokens: Long,
    val totalCostUsd: Double,
    val inputTokens: Long,
    val outputTokens: Long,
    val cachedInputTokens: Long,
    val cacheCreationInputTokens: Long,
    val reasoningOutputTokens: Long,
    val cacheHitRate: Float?,
    val dailyPoints: List<DailyPoint>,
    val heatmapPoints: List<DailyPoint>,
    val bySource: List<BreakdownItem>,
    val byModel: List<BreakdownItem>,
    val byProject: List<BreakdownItem>,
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
            dailyPoints = emptyList(),
            heatmapPoints = emptyList(),
            bySource = emptyList(),
            byModel = emptyList(),
            byProject = emptyList(),
            activeDays = 0,
        )
    }
}

object ToolCatalog {
    private val labels = mapOf(
        "claude" to "Claude",
        "codex" to "Codex",
        "cursor" to "Cursor",
        "antigravity" to "Antigravity",
        "trae" to "Trae",
        "qoder" to "Qoder",
        "gemini" to "Gemini",
        "opencode" to "OpenCode",
        "copilot" to "Copilot",
        "dsh" to "DeepSeek Harness",
        "workbuddy" to "WorkBuddy",
        "codebuddy" to "CodeBuddy",
        "mimo" to "Mimo",
        "pi" to "pi",
        "pi-desktop" to "PI-Desktop",
        "kimi" to "Kimi",
        "roocode" to "Roo Code",
        "cline" to "Cline",
        "kiro" to "Kiro",
        "droid" to "Droid",
        "amp" to "Amp",
        "qwen" to "Qwen Code",
        "grok" to "Grok Build",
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
        0xFF38BDF8L, // sky
        0xFF818CF8L, // indigo
        0xFF34D399L, // emerald
        0xFFF59E0BL, // amber
        0xFFFB7185L, // rose
        0xFFA78BFAL, // violet
        0xFF2DD4BFL, // teal
        0xFFF97316L, // orange
    )

    private val sourceColors = mapOf(
        "claude" to 0xFFD97757L,
        "codex" to 0xFF10B981L,
        "antigravity" to 0xFF38BDF8L,
        "cursor" to 0xFF818CF8L,
        "dsh" to 0xFF4D6BFEL,
        "workbuddy" to 0xFF22C55EL,
        "codebuddy" to 0xFF14B8A6L,
        "copilot" to 0xFF6366F1L,
        "gemini" to 0xFF4285F4L,
        "trae" to 0xFF10B981L,
        "qoder" to 0xFFF59E0BL,
        "mimo" to 0xFFFF6900L,
        "pi" to 0xFFA78BFAL,
    )

    fun displayName(source: String): String =
        labels[source.lowercase(Locale.ROOT)] ?: source.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
        }

    fun colorFor(key: String): Long {
        sourceColors[key.lowercase(Locale.ROOT)]?.let { return it }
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

    fun formatCost(costUsd: Double, currency: CurrencyMode, cnyPerUsd: Double): String {
        val amount = if (currency == CurrencyMode.CNY) costUsd * cnyPerUsd else costUsd
        return when {
            amount == 0.0 -> "${currency.symbol}0.00"
            amount < 0.01 -> String.format(Locale.US, "%s%.4f", currency.symbol, amount)
            amount >= 1000.0 -> String.format(Locale.US, "%s%,.2f", currency.symbol, amount)
            else -> String.format(Locale.US, "%s%.2f", currency.symbol, amount)
        }
    }
}
