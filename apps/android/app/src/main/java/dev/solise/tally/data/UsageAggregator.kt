package dev.solise.tally.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

object UsageAggregator {
    private const val HEATMAP_WEEKS = 52
    private val DAY_LABEL_FMT = DateTimeFormatter.ofPattern("MM-dd")

    fun mergeDeviceBuckets(
        deviceBuckets: Map<String, List<QueueBucket>>,
        selectedDeviceId: String? = null,
    ): List<QueueBucket> {
        val merged = LinkedHashMap<String, QueueBucket>()
        for ((deviceId, rows) in deviceBuckets) {
            if (selectedDeviceId != null && deviceId != selectedDeviceId) continue
            val perDevice = LinkedHashMap<String, QueueBucket>()
            for (row in rows) {
                perDevice[row.bucketKey()] = row
            }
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
        val mergedMetrics = if (a.localMetrics != null || b.localMetrics != null) {
            LocalMetricEvidence(
                version = 1,
                requestCount = (a.localMetrics?.requestCount ?: 0L) + (b.localMetrics?.requestCount ?: 0L),
                requestCountComplete = (a.localMetrics?.requestCountComplete == true) &&
                    (b.localMetrics?.requestCountComplete == true),
                cacheReadComplete = (a.localMetrics?.cacheReadComplete == true) &&
                    (b.localMetrics?.cacheReadComplete == true),
                cacheWriteComplete = (a.localMetrics?.cacheWriteComplete == true) &&
                    (b.localMetrics?.cacheWriteComplete == true),
            )
        } else {
            null
        }
        return a.copy(
            localMetrics = mergedMetrics,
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
        selectedSources: Set<String> = emptySet(),
        selectedDate: LocalDate? = null,
        zone: ZoneId = ZoneId.systemDefault(),
        now: Instant = Instant.now(),
    ): UsageSnapshot {
        val allRows = mergeDeviceBuckets(deviceBuckets, selectedDeviceId)
        val today = now.atZone(zone).toLocalDate()
        val effectiveRangeStart: LocalDate? = when {
            selectedDate != null -> selectedDate
            range.days != null -> today.minusDays((range.days - 1).toLong())
            else -> null
        }
        val effectiveRangeEnd: LocalDate = selectedDate ?: today
        val prevRangeStart: LocalDate? = when {
            selectedDate != null -> selectedDate.minusDays(1)
            range.days != null -> effectiveRangeStart!!.minusDays(range.days.toLong())
            else -> null
        }
        val prevRangeEnd: LocalDate? = effectiveRangeStart?.minusDays(1)

        // Align heatmap start to Sunday so all 52 weeks sit cleanly in a Sun..Sat grid (Windows ActivityHeatmap parity)
        val endOfCurrentWeek = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
        val heatmapStart = endOfCurrentWeek.minusDays((HEATMAP_WEEKS * 7 - 1).toLong())
        val isHourly = selectedDate != null || range == TimeRange.TODAY

        val normalizedSelectedSources = selectedSources.map { it.lowercase() }.toSet()
        val sourceTotalsAll = HashMap<String, Long>()

        var totalTokens = 0L
        var totalCost = 0.0
        var prevTokens = 0L
        var prevCost = 0.0
        var prevInputTotal = 0L
        var prevOutputTotal = 0L
        var requestCount = 0L
        var conversationCount = 0L
        var inputTokens = 0L
        var outputTokens = 0L
        var cachedInput = 0L
        var cacheCreation = 0L
        var reasoning = 0L

        val dailyMap = HashMap<LocalDate, DayAcc>()
        val hourlyMap = HashMap<Int, DayAcc>()
        val heatmapMap = HashMap<LocalDate, HeatmapDayAcc>()
        val sourceMap = HashMap<String, Pair<Long, Double>>()
        val modelMap = HashMap<Pair<String, String>, Pair<Long, Double>>()
        val projectAccMap = HashMap<String, ProjectAcc>()

        for (row in allRows) {
            val instant = runCatching { Instant.parse(row.hourStart) }.getOrNull() ?: continue
            val zoned = instant.atZone(zone)
            val localDate = zoned.toLocalDate()
            val tokens = row.computedTokens()
            val cost = pricing.computeRowCost(row)
            if (tokens <= 0L && cost <= 0.0) continue

            val srcKey = row.source.ifBlank { "unknown" }
            sourceTotalsAll[srcKey] = (sourceTotalsAll[srcKey] ?: 0L) + tokens

            if (normalizedSelectedSources.isNotEmpty() && srcKey.lowercase() !in normalizedSelectedSources) {
                continue
            }

            val modelName = row.model.ifBlank { "unknown" }
            if (!localDate.isBefore(heatmapStart) && !localDate.isAfter(today)) {
                val hDay = heatmapMap.getOrPut(localDate) { HeatmapDayAcc() }
                hDay.tokens += tokens
                hDay.cost += cost
                val mKey = modelName to srcKey
                val prevM = hDay.models[mKey] ?: (0L to 0.0)
                hDay.models[mKey] = (prevM.first + tokens) to (prevM.second + cost)
            }

            if (prevRangeStart != null && prevRangeEnd != null &&
                !localDate.isBefore(prevRangeStart) && !localDate.isAfter(prevRangeEnd)
            ) {
                prevTokens += tokens
                prevCost += cost
                prevInputTotal += row.inputTokens + row.cachedInputTokens + row.cacheCreationInputTokens
                prevOutputTotal += row.outputTokens + row.reasoningOutputTokens
            }

            if (effectiveRangeStart != null && localDate.isBefore(effectiveRangeStart)) continue
            if (localDate.isAfter(effectiveRangeEnd)) continue

            totalTokens += tokens
            totalCost += cost
            requestCount += row.localMetrics?.requestCount ?: 0L
            conversationCount += row.conversationCount
            inputTokens += row.inputTokens
            outputTokens += row.outputTokens
            cachedInput += row.cachedInputTokens
            cacheCreation += row.cacheCreationInputTokens
            reasoning += row.reasoningOutputTokens

            val outTotal = row.outputTokens + row.reasoningOutputTokens
            val req = row.localMetrics?.requestCount ?: 0L

            val dAcc = dailyMap.getOrPut(localDate) { DayAcc() }
            dAcc.tokens += tokens
            dAcc.cost += cost
            dAcc.input += row.inputTokens
            dAcc.cachedInput += row.cachedInputTokens
            dAcc.output += outTotal
            dAcc.other += row.cacheCreationInputTokens
            dAcc.requests += req

            if (isHourly) {
                val hAcc = hourlyMap.getOrPut(zoned.hour) { DayAcc() }
                hAcc.tokens += tokens
                hAcc.cost += cost
                hAcc.input += row.inputTokens
                hAcc.cachedInput += row.cachedInputTokens
                hAcc.output += outTotal
                hAcc.other += row.cacheCreationInputTokens
                hAcc.requests += req
            }

            val prevSrc = sourceMap[srcKey] ?: (0L to 0.0)
            sourceMap[srcKey] = (prevSrc.first + tokens) to (prevSrc.second + cost)

            val modelKey = modelName to srcKey
            val prevModel = modelMap[modelKey] ?: (0L to 0.0)
            modelMap[modelKey] = (prevModel.first + tokens) to (prevModel.second + cost)

            val rawProj = row.project.trim()
            val projKey = if (rawProj.isEmpty() || rawProj.equals("unknown", ignoreCase = true)) "unknown" else rawProj
            val pAcc = projectAccMap.getOrPut(projKey) { ProjectAcc() }
            pAcc.tokens += tokens
            pAcc.cost += cost
            val pSrc = pAcc.bySource[srcKey] ?: (0L to 0.0)
            pAcc.bySource[srcKey] = (pSrc.first + tokens) to (pSrc.second + cost)
            val pMod = pAcc.byModel[modelKey] ?: (0L to 0.0)
            pAcc.byModel[modelKey] = (pMod.first + tokens) to (pMod.second + cost)
        }

        val chartStart = when {
            effectiveRangeStart != null -> effectiveRangeStart
            dailyMap.isNotEmpty() -> {
                val minDate = dailyMap.keys.min()
                val daysBetween = ChronoUnit.DAYS.between(minDate, today)
                if (daysBetween > 90) today.minusDays(89) else minDate
            }
            else -> today.minusDays(6)
        }
        val dailyPoints = buildList {
            var cursor = chartStart
            while (!cursor.isAfter(effectiveRangeEnd)) {
                val acc = dailyMap[cursor]
                add(DailyPoint(cursor, acc?.tokens ?: 0L, acc?.cost ?: 0.0))
                cursor = cursor.plusDays(1)
            }
        }

        val trendPoints: List<TrendPoint> = if (isHourly) {
            val maxHour = if (effectiveRangeEnd == today) {
                now.atZone(zone).hour.coerceAtLeast(1)
            } else {
                23
            }
            (0..maxHour).map { h ->
                val acc = hourlyMap[h]
                TrendPoint(
                    label = String.format("%02d:00", h),
                    tokens = acc?.tokens ?: 0L,
                    costUsd = acc?.cost ?: 0.0,
                    inputTokens = acc?.input ?: 0L,
                    cachedInputTokens = acc?.cachedInput ?: 0L,
                    outputTokens = acc?.output ?: 0L,
                    otherTokens = acc?.other ?: 0L,
                    requestCount = acc?.requests ?: 0L,
                )
            }
        } else {
            dailyPoints.map { dp ->
                val acc = dailyMap[dp.date]
                TrendPoint(
                    label = dp.date.format(DAY_LABEL_FMT),
                    tokens = dp.tokens,
                    costUsd = dp.costUsd,
                    inputTokens = acc?.input ?: 0L,
                    cachedInputTokens = acc?.cachedInput ?: 0L,
                    outputTokens = acc?.output ?: 0L,
                    otherTokens = acc?.other ?: 0L,
                    requestCount = acc?.requests ?: 0L,
                )
            }
        }

        val heatmapPoints = buildList {
            var cursor = heatmapStart
            while (!cursor.isAfter(endOfCurrentWeek)) {
                val hAcc = if (cursor.isAfter(today)) null else heatmapMap[cursor]
                val topModels = hAcc?.models?.entries
                    ?.sortedByDescending { it.value.first }
                    ?.take(6)
                    ?.map { (k, v) -> HeatmapDayModelEntry(k.first, k.second, v.first, v.second) }
                    .orEmpty()
                add(DailyPoint(cursor, hAcc?.tokens ?: 0L, hAcc?.cost ?: 0.0, topModels))
                cursor = cursor.plusDays(1)
            }
        }

        val denominator = inputTokens + cachedInput + cacheCreation
        val cacheHitRate = if (denominator > 0L) {
            (cachedInput.toFloat() / denominator.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }

        val tokensChangePct = if (prevRangeStart != null && prevTokens > 0L) {
            ((totalTokens - prevTokens).toFloat() / prevTokens.toFloat()) * 100f
        } else {
            null
        }
        val costChangePct = if (prevRangeStart != null && prevCost > 0.0001) {
            (((totalCost - prevCost) / prevCost) * 100.0).toFloat()
        } else {
            null
        }
        val curInputTotal = inputTokens + cachedInput + cacheCreation
        val curOutputTotal = outputTokens + reasoning
        val inputChangeTokens = if (prevRangeStart != null && prevInputTotal > 0L) {
            curInputTotal - prevInputTotal
        } else {
            null
        }
        val outputChangeTokens = if (prevRangeStart != null && prevOutputTotal > 0L) {
            curOutputTotal - prevOutputTotal
        } else {
            null
        }

        val bySource = sourceMap.entries
            .sortedByDescending { it.value.first }
            .map { (src, pair) ->
                BreakdownItem(
                    key = src,
                    label = ToolCatalog.displayName(src),
                    providerKey = src,
                    tokens = pair.first,
                    costUsd = pair.second,
                    pct = if (totalTokens > 0L) pair.first.toFloat() / totalTokens.toFloat() else 0f,
                    accentHex = ToolCatalog.colorFor(src),
                )
            }

        val byModel = modelMap.entries
            .sortedByDescending { it.value.first }
            .map { (pairKey, pair) ->
                val (mName, src) = pairKey
                BreakdownItem(
                    key = "$src|$mName",
                    label = mName,
                    subtitle = ToolCatalog.displayName(src),
                    providerKey = src,
                    tokens = pair.first,
                    costUsd = pair.second,
                    pct = if (totalTokens > 0L) pair.first.toFloat() / totalTokens.toFloat() else 0f,
                    accentHex = ToolCatalog.colorFor(src),
                )
            }

        val projectItems = projectAccMap.entries
            .sortedByDescending { it.value.tokens }
            .map { (projKey, acc) ->
                val isUnknown = projKey == "unknown"
                val displayLabel = if (isUnknown) "未知项目" else projKey
                val pTotal = acc.tokens.coerceAtLeast(1L)
                val pModelsSorted = acc.byModel.entries.sortedByDescending { it.value.first }
                val slices = pModelsSorted.take(6).map { (mk, mv) ->
                    ProjectModelSlice(
                        model = mk.first,
                        source = mk.second,
                        tokens = mv.first,
                        costUsd = mv.second,
                        accentHex = ToolCatalog.colorFor(mk.first),
                    )
                }
                val pBySource = acc.bySource.entries
                    .sortedByDescending { it.value.first }
                    .map { (s, sv) ->
                        BreakdownItem(
                            key = s,
                            label = ToolCatalog.displayName(s),
                            providerKey = s,
                            tokens = sv.first,
                            costUsd = sv.second,
                            pct = sv.first.toFloat() / pTotal.toFloat(),
                            accentHex = ToolCatalog.colorFor(s),
                        )
                    }
                val pByModel = pModelsSorted.map { (mk, mv) ->
                    BreakdownItem(
                        key = "${mk.second}|${mk.first}",
                        label = mk.first,
                        subtitle = ToolCatalog.displayName(mk.second),
                        providerKey = mk.second,
                        tokens = mv.first,
                        costUsd = mv.second,
                        pct = mv.first.toFloat() / pTotal.toFloat(),
                        accentHex = ToolCatalog.colorFor(mk.second),
                    )
                }
                ProjectUsageItem(
                    project = projKey,
                    label = displayLabel,
                    isUnknown = isUnknown,
                    tokens = acc.tokens,
                    costUsd = acc.cost,
                    pct = if (totalTokens > 0L) acc.tokens.toFloat() / totalTokens.toFloat() else 0f,
                    modelCount = acc.byModel.keys.map { it.first }.distinct().size,
                    topModels = slices,
                    bySource = pBySource,
                    byModel = pByModel,
                )
            }

        val byProject = projectItems.map { p ->
            BreakdownItem(
                key = p.project,
                label = p.label,
                subtitle = "${p.modelCount} 个模型",
                tokens = p.tokens,
                costUsd = p.costUsd,
                pct = p.pct,
                accentHex = ToolCatalog.colorFor(p.project),
            )
        }

        val availableSources = sourceTotalsAll.entries
            .sortedByDescending { it.value }
            .map { it.key }

        return UsageSnapshot(
            range = range,
            selectedDate = selectedDate,
            isHourly = isHourly,
            totalTokens = totalTokens,
            totalCostUsd = totalCost,
            tokensChangePct = tokensChangePct,
            costChangePct = costChangePct,
            inputChangeTokens = inputChangeTokens,
            outputChangeTokens = outputChangeTokens,
            requestCount = requestCount,
            conversationCount = conversationCount,
            inputTokens = inputTokens,
            outputTokens = outputTokens,
            cachedInputTokens = cachedInput,
            cacheCreationInputTokens = cacheCreation,
            reasoningOutputTokens = reasoning,
            cacheHitRate = cacheHitRate,
            trendPoints = trendPoints,
            dailyPoints = dailyPoints,
            heatmapPoints = heatmapPoints,
            availableSources = availableSources,
            bySource = bySource,
            byModel = byModel,
            byProject = byProject,
            projectItems = projectItems,
            activeDays = dailyMap.count { it.value.tokens > 0L },
        )
    }

    private class DayAcc {
        var tokens: Long = 0L
        var cost: Double = 0.0
        var input: Long = 0L
        var cachedInput: Long = 0L
        var output: Long = 0L
        var other: Long = 0L
        var requests: Long = 0L
    }

    private class HeatmapDayAcc {
        var tokens: Long = 0L
        var cost: Double = 0.0
        val models = HashMap<Pair<String, String>, Pair<Long, Double>>()
    }

    private class ProjectAcc {
        var tokens: Long = 0L
        var cost: Double = 0.0
        val bySource = HashMap<String, Pair<Long, Double>>()
        val byModel = HashMap<Pair<String, String>, Pair<Long, Double>>()
    }
}
