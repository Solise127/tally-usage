package dev.solise.tally.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object UsageAggregator {
    private const val HEATMAP_DAYS = 84

    fun mergeDeviceBuckets(
        deviceBuckets: Map<String, List<QueueBucket>>,
        selectedDeviceId: String? = null,
    ): List<QueueBucket> {
        val merged = LinkedHashMap<String, QueueBucket>()
        for ((deviceId, rows) in deviceBuckets) {
            if (selectedDeviceId != null && deviceId != selectedDeviceId) continue
            // Last-wins dedupe within a single device (matching desktop append-only queue)
            val perDevice = LinkedHashMap<String, QueueBucket>()
            for (row in rows) {
                perDevice[row.bucketKey()] = row
            }
            // Sum across distinct devices so concurrent work never overwrites
            for ((key, row) in perDevice) {
                val existing = merged[key]
                merged[key] = if (existing == null) row else sumBuckets(existing, row)
            }
        }
        return merged.values.toList()
    }

    private fun sumBuckets(a: QueueBucket, b: QueueBucket): QueueBucket {
        val reported = if (a.reportedCostUsd != null || b.reportedCostUsd != null) {
            (a.reportedCostUsd ?: 0.0) + (b.reportedCostUsd ?: 0.0)
        } else {
            null
        }
        return a.copy(
            collector = a.collector ?: b.collector,
            inputTokens = a.inputTokens + b.inputTokens,
            outputTokens = a.outputTokens + b.outputTokens,
            cachedInputTokens = a.cachedInputTokens + b.cachedInputTokens,
            cacheCreationInputTokens = a.cacheCreationInputTokens + b.cacheCreationInputTokens,
            reasoningOutputTokens = a.reasoningOutputTokens + b.reasoningOutputTokens,
            totalTokens = a.totalTokens + b.totalTokens,
            conversationCount = a.conversationCount + b.conversationCount,
            reportedCostUsd = reported,
        )
    }

    fun aggregate(
        deviceBuckets: Map<String, List<QueueBucket>>,
        selectedDeviceId: String?,
        range: TimeRange,
        pricing: PricingEngine,
        zone: ZoneId = ZoneId.systemDefault(),
        now: Instant = Instant.now(),
    ): UsageSnapshot {
        val allRows = mergeDeviceBuckets(deviceBuckets, selectedDeviceId)
        val today = now.atZone(zone).toLocalDate()
        val rangeStartDate: LocalDate? = range.days?.let { today.minusDays((it - 1).toLong()) }
        val heatmapStart = today.minusDays((HEATMAP_DAYS - 1).toLong())

        var totalTokens = 0L
        var totalCost = 0.0
        var inputTokens = 0L
        var outputTokens = 0L
        var cachedInput = 0L
        var cacheCreation = 0L
        var reasoning = 0L

        val dailyMap = HashMap<LocalDate, Pair<Long, Double>>()
        val heatmapMap = HashMap<LocalDate, Pair<Long, Double>>()
        val sourceMap = HashMap<String, Pair<Long, Double>>()
        val modelMap = HashMap<Pair<String, String>, Pair<Long, Double>>()
        val projectMap = HashMap<String, Pair<Long, Double>>()

        for (row in allRows) {
            val instant = runCatching { Instant.parse(row.hourStart) }.getOrNull() ?: continue
            val localDate = instant.atZone(zone).toLocalDate()
            val tokens = row.computedTokens()
            val cost = pricing.computeRowCost(row)
            if (tokens <= 0L && cost <= 0.0) continue

            if (!localDate.isBefore(heatmapStart) && !localDate.isAfter(today)) {
                val prev = heatmapMap[localDate] ?: (0L to 0.0)
                heatmapMap[localDate] = (prev.first + tokens) to (prev.second + cost)
            }

            if (rangeStartDate != null && localDate.isBefore(rangeStartDate)) continue

            totalTokens += tokens
            totalCost += cost
            inputTokens += row.inputTokens
            outputTokens += row.outputTokens
            cachedInput += row.cachedInputTokens
            cacheCreation += row.cacheCreationInputTokens
            reasoning += row.reasoningOutputTokens

            val prevDay = dailyMap[localDate] ?: (0L to 0.0)
            dailyMap[localDate] = (prevDay.first + tokens) to (prevDay.second + cost)

            val srcKey = row.source.ifBlank { "unknown" }
            val prevSrc = sourceMap[srcKey] ?: (0L to 0.0)
            sourceMap[srcKey] = (prevSrc.first + tokens) to (prevSrc.second + cost)

            val modelKey = (row.model.ifBlank { "unknown" }) to srcKey
            val prevModel = modelMap[modelKey] ?: (0L to 0.0)
            modelMap[modelKey] = (prevModel.first + tokens) to (prevModel.second + cost)

            val projKey = row.project.trim().ifEmpty { "(未分类项目)" }
            val prevProj = projectMap[projKey] ?: (0L to 0.0)
            projectMap[projKey] = (prevProj.first + tokens) to (prevProj.second + cost)
        }

        // Build continuous daily series for trend chart
        val chartStart = when {
            rangeStartDate != null -> rangeStartDate
            dailyMap.isNotEmpty() -> {
                val minDate = dailyMap.keys.min()
                val daysBetween = ChronoUnit.DAYS.between(minDate, today)
                if (daysBetween > 90) today.minusDays(89) else minDate
            }
            else -> today.minusDays(6)
        }
        val dailyPoints = buildList {
            var cursor = chartStart
            while (!cursor.isAfter(today)) {
                val entry = dailyMap[cursor] ?: (0L to 0.0)
                add(DailyPoint(cursor, entry.first, entry.second))
                cursor = cursor.plusDays(1)
            }
        }

        val heatmapPoints = buildList {
            var cursor = heatmapStart
            while (!cursor.isAfter(today)) {
                val entry = heatmapMap[cursor] ?: (0L to 0.0)
                add(DailyPoint(cursor, entry.first, entry.second))
                cursor = cursor.plusDays(1)
            }
        }

        val denominator = inputTokens + cachedInput + cacheCreation
        val cacheHitRate = if (denominator > 0L) {
            (cachedInput.toFloat() / denominator.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }

        val bySource = sourceMap.entries
            .sortedByDescending { it.value.first }
            .map { (src, pair) ->
                BreakdownItem(
                    key = src,
                    label = ToolCatalog.displayName(src),
                    tokens = pair.first,
                    costUsd = pair.second,
                    pct = if (totalTokens > 0L) pair.first.toFloat() / totalTokens.toFloat() else 0f,
                    accentHex = ToolCatalog.colorFor(src),
                )
            }

        val byModel = modelMap.entries
            .sortedByDescending { it.value.first }
            .map { (pairKey, pair) ->
                val (modelName, src) = pairKey
                BreakdownItem(
                    key = "$src|$modelName",
                    label = modelName,
                    subtitle = ToolCatalog.displayName(src),
                    tokens = pair.first,
                    costUsd = pair.second,
                    pct = if (totalTokens > 0L) pair.first.toFloat() / totalTokens.toFloat() else 0f,
                    accentHex = ToolCatalog.colorFor(src),
                )
            }

        val byProject = projectMap.entries
            .sortedByDescending { it.value.first }
            .map { (project, pair) ->
                BreakdownItem(
                    key = project,
                    label = project,
                    tokens = pair.first,
                    costUsd = pair.second,
                    pct = if (totalTokens > 0L) pair.first.toFloat() / totalTokens.toFloat() else 0f,
                    accentHex = ToolCatalog.colorFor(project),
                )
            }

        return UsageSnapshot(
            range = range,
            totalTokens = totalTokens,
            totalCostUsd = totalCost,
            inputTokens = inputTokens,
            outputTokens = outputTokens,
            cachedInputTokens = cachedInput,
            cacheCreationInputTokens = cacheCreation,
            reasoningOutputTokens = reasoning,
            cacheHitRate = cacheHitRate,
            dailyPoints = dailyPoints,
            heatmapPoints = heatmapPoints,
            bySource = bySource,
            byModel = byModel,
            byProject = byProject,
            activeDays = dailyMap.count { it.value.first > 0L },
        )
    }
}
