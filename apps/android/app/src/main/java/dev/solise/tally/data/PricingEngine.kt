package dev.solise.tally.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class ModelPricingRates(
    val input: Double = 0.0,
    val output: Double = 0.0,
    @SerialName("cache_read") val cacheRead: Double = 0.0,
    @SerialName("cache_write") val cacheWrite: Double = 0.0,
)

@Serializable
data class FuzzyPricingRule(
    val match: String = "",
    val ref: String = "",
)

@Serializable
data class PricingTable(
    val exact: Map<String, ModelPricingRates> = emptyMap(),
    val alias: Map<String, String> = emptyMap(),
    val fuzzy: List<FuzzyPricingRule> = emptyList(),
    val sourceAlias: Map<String, Map<String, String>> = emptyMap(),
    val default: ModelPricingRates? = null,
)

/**
 * Exact Kotlin port of `packages/core/src/pricing/matcher.ts` + `computeRowCost`,
 * reading the repo's `pricing.json` copied into APK assets at build time.
 */
class PricingEngine(private val table: PricingTable) {
    private val exactLowerMap: Map<String, ModelPricingRates> =
        table.exact.entries.associate { (k, v) -> k.lowercase(Locale.ROOT) to v }

    private val exactSortedKeys: List<String> =
        table.exact.keys.sortedByDescending { it.length }

    private val cache = ConcurrentHashMap<String, ModelPricingRates>()

    /** Export direct model pricing catalog matching Windows PricingPage.tsx. */
    fun catalogItems(): List<PricingCatalogItem> {
        return table.exact.entries
            .asSequence()
            .filter { (key, rates) ->
                key.isNotBlank() &&
                    !key.startsWith("_") &&
                    (rates.input > 0.0 || rates.output > 0.0 || rates.cacheRead > 0.0 || rates.cacheWrite > 0.0)
            }
            .map { (model, rates) ->
                val (provKey, provLabel) = inferModelProvider(model)
                val displayName = if ('/' in model) model.substringAfterLast('/') else model
                PricingCatalogItem(
                    model = model,
                    displayName = displayName,
                    providerKey = provKey,
                    providerLabel = provLabel,
                    input = rates.input,
                    output = rates.output,
                    cacheRead = rates.cacheRead,
                    cacheWrite = rates.cacheWrite,
                )
            }
            .sortedByDescending { it.input }
            .toList()
    }

    private fun inferModelProvider(model: String): Pair<String, String> {
        val m = model.lowercase(Locale.ROOT)
        return when {
            m.startsWith("anthropic/") || "claude" in m -> "claude" to "Anthropic"
            m.startsWith("openai/") || m.startsWith("gpt") || m.startsWith("o1") || m.startsWith("o3") || m.startsWith("o4") || "codex" in m -> "codex" to "OpenAI"
            m.startsWith("google/") || "gemini" in m -> "gemini" to "Google"
            m.startsWith("deepseek/") || "deepseek" in m -> "deepseek" to "DeepSeek"
            m.startsWith("qwen/") || "qwen" in m -> "qwen" to "Qwen"
            m.startsWith("minimax/") || "minimax" in m -> "minimax" to "MiniMax"
            m.startsWith("moonshot/") || "kimi" in m || "moonshot" in m -> "kimi" to "Moonshot / Kimi"
            m.startsWith("zhipu/") || m.startsWith("z-ai/") || "glm" in m -> "zcode" to "Zhipu / GLM"
            m.startsWith("x-ai/") || "grok" in m -> "grok" to "xAI"
            m.startsWith("xiaomi/") || "mimo" in m -> "mimo" to "Xiaomi Mimo"
            m.startsWith("bytedance/") || "doubao" in m || "volcengine" in m -> "volcengine" to "Volcengine"
            else -> {
                val prefix = if ('/' in model) model.substringBefore('/') else "other"
                prefix.lowercase(Locale.ROOT) to prefix.replaceFirstChar { it.titlecase(Locale.ROOT) }
            }
        }
    }

    fun lookup(model: String, source: String? = null): ModelPricingRates {
        if (model.isBlank()) return ZERO
        val cacheKey = "${source.orEmpty().lowercase(Locale.ROOT)}|$model"
        return cache.computeIfAbsent(cacheKey) { resolve(model, source) }
    }

    fun computeRowCost(row: QueueBucket): Double {
        val reported = row.reportedCostUsd
        if (
            (row.source == "cursor" || row.collector == "trae-global-api") &&
            reported != null &&
            reported.isFinite() &&
            (if (row.collector == "trae-global-api") reported >= 0.0 else reported > 0.0)
        ) {
            return reported
        }

        val rates = lookup(row.model, row.source)
        val reasoningCost = row.reasoningOutputTokens.toDouble() * rates.output
        return (
            row.inputTokens.toDouble() * rates.input +
                row.outputTokens.toDouble() * rates.output +
                row.cachedInputTokens.toDouble() * rates.cacheRead +
                row.cacheCreationInputTokens.toDouble() * rates.cacheWrite +
                reasoningCost
            ) / 1_000_000.0
    }

    private fun resolve(rawModel: String, source: String?): ModelPricingRates {
        val srcLower = source?.lowercase(Locale.ROOT)
        val lookupModel = if (srcLower == "claude") normalizeClaudeModel(rawModel) else rawModel
        val lower = lookupModel.lowercase(Locale.ROOT)
        val dotForm = buildDotRestoredModel(lookupModel)

        // 1. exact / dot-restored / contained exact
        table.exact[lookupModel]?.let { return it }
        if (dotForm.isNotEmpty()) {
            exactLowerMap[dotForm]?.let { return it }
            lookupContainedExact(dotForm)?.let { return it }
        }

        // 2. sourceAlias
        if (srcLower != null) {
            table.sourceAlias[srcLower]?.get(lookupModel)?.let { ref ->
                table.exact[ref]?.let { return it }
            }
        }

        // 3. global alias
        table.alias[lookupModel]?.let { ref ->
            table.exact[ref]?.let { return it }
        }

        // 4. tier-priced variants (-fast / -flex)
        if (TIER_SUFFIX_RE.containsMatchIn(lookupModel)) {
            exactLowerMap[lower]?.let { return it }
            findProviderPrefixedKey(lower)?.let { key -> table.exact[key]?.let { return it } }
        }

        // 5. reasoning suffix strip
        val stripped = stripReasoningSuffix(lookupModel)
        if (stripped != lookupModel) {
            table.exact[stripped]?.let { return it }
            findProviderPrefixedKey(stripped.lowercase(Locale.ROOT))?.let { key ->
                table.exact[key]?.let { return it }
            }
        }

        // 6. provider-prefix strip (e.g. `claude-sonnet-4` -> `anthropic/claude-sonnet-4`)
        findProviderPrefixedKey(lower)?.let { key ->
            table.exact[key]?.let { return it }
        }

        // 7. fuzzy rules
        for (rule in table.fuzzy) {
            if (rule.match.isBlank() || rule.ref.isBlank()) continue
            val rate = table.exact[rule.ref] ?: continue
            if (lower.contains(rule.match.lowercase(Locale.ROOT))) {
                return rate
            }
        }

        // 8. case-insensitive exact / contained fallback
        exactLowerMap[lower]?.let { return it }
        lookupContainedExact(lower)?.let { return it }

        // 9. default fallback
        return table.default ?: ZERO
    }

    private fun lookupContainedExact(lowerModel: String): ModelPricingRates? {
        if (lowerModel.isBlank()) return null
        for (key in exactSortedKeys) {
            if (lowerModel.contains(key.lowercase(Locale.ROOT))) {
                return table.exact[key]
            }
        }
        return null
    }

    private fun findProviderPrefixedKey(lower: String): String? {
        val suffix = "/$lower"
        var best: String? = null
        var bestSegments = Int.MAX_VALUE
        for (key in table.exact.keys) {
            if (key.length > suffix.length && key.lowercase(Locale.ROOT).endsWith(suffix)) {
                val segments = key.count { it == '/' } + 1
                if (segments < bestSegments || (segments == bestSegments && (best == null || key < best))) {
                    best = key
                    bestSegments = segments
                }
            }
        }
        return best
    }

    companion object {
        val ZERO = ModelPricingRates()

        private val json = Json { ignoreUnknownKeys = true }

        private val TIER_SUFFIX_RE = Regex("-(?:fast|flex)$", RegexOption.IGNORE_CASE)

        private val SUFFIX_STRIP_PATTERNS = listOf(
            Regex("-xhigh-fast$"),
            Regex("-high-fast$"),
            Regex("-medium-fast$"),
            Regex("-low-fast$"),
            Regex("-xhigh$"),
            Regex("-high$"),
            Regex("-medium$"),
            Regex("-low$"),
            Regex("-fast$"),
        )

        fun fromJson(rawJson: String): PricingEngine {
            val table = json.decodeFromString<PricingTable>(rawJson)
            return PricingEngine(table)
        }

        private fun stripReasoningSuffix(model: String): String {
            for (re in SUFFIX_STRIP_PATTERNS) {
                if (re.containsMatchIn(model)) return model.replace(re, "")
            }
            return model
        }

        private fun buildDotRestoredModel(model: String): String {
            val lower = model.lowercase(Locale.ROOT)
            val restored = lower.replace(Regex("(\\d+)-(\\d+)"), "$1.$2")
            return if (restored == lower) "" else restored
        }

        private fun normalizeClaudeModel(model: String): String {
            val base = if ('/' in model) model.substringAfterLast('/') else model
            val m = base
                .trim()
                .replace(Regex("\\([^)]*\\)"), " ")
                .lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9.]+"), "-")
                .trim('-')
                .replace(Regex("-{2,}"), "-")

            val p1 = Regex("^(claude-(?:sonnet|opus|haiku)-\\d+)\\.(\\d+)")
            if (p1.containsMatchIn(m)) {
                return m.replace(p1, "$1-$2")
            }
            val p2 = Regex("^(sonnet|opus|haiku)-\\d+[.-]\\d+")
            if (p2.containsMatchIn(m)) {
                return m
                    .replace(Regex("^(sonnet|opus|haiku)-"), "claude-$1-")
                    .replace(p1, "$1-$2")
            }
            val p3 = Regex("^claude-(\\d+)[.-](\\d+)-(sonnet|opus|haiku)")
            if (p3.containsMatchIn(m)) {
                return m.replace(p3, "claude-$3-$1-$2")
            }
            return m
        }
    }
}
