package dev.solise.tally.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.solise.tally.data.BreakdownItem
import dev.solise.tally.data.CurrencyMode
import dev.solise.tally.data.DailyPoint
import dev.solise.tally.data.Formatters
import dev.solise.tally.data.ReceiptTheme
import dev.solise.tally.data.SubscriptionChannel
import dev.solise.tally.data.ToolCatalog
import dev.solise.tally.data.TrendPoint
import dev.solise.tally.data.UsageSnapshot
import dev.solise.tally.ui.theme.LocalTallyPalette
import dev.solise.tally.ui.theme.TallyCyan
import dev.solise.tally.ui.theme.TallyIndigo
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToInt

// Windows dashboard chart palette tokens (aligned with index.css & TokenUsageTrendCard.tsx)
private val ChartInputColor = Color(0xFF0485F7)
private val ChartOutputColor = Color(0xFF4FBD91)
private val ChartCacheReadColor = Color(0xFFF0A12B)
private val ChartCacheWriteColor = Color(0xFF8B6EE8)
private val ChartCostColor = Color(0xFFE45B55)

// TokenUsageTrendCard exact curve colors from Windows TokenUsageTrendCard.tsx
private val CurveTotalColor = Color(0xFF1F6FE5)
private val CurveInputColor = Color(0xFF71BD99)
private val CurveOutputColor = Color(0xFF397FEC)
private val CurveCacheColor = Color(0xFFE9A846)
private val CurveOtherColor = Color(0xFF8C7AE6)

private val QuotaSuccessColor = Color(0xFF17C964)
private val QuotaWarningColor = Color(0xFFF5A524)
private val QuotaDangerColor = Color(0xFFF31260)

/** Concept A stepped-T pulse + 4-point spark brand icon drawn natively in Canvas. */
@Composable
fun TallyBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    withBackground: Boolean = true,
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension
        if (withBackground) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF0B1020), Color(0xFF17203A)),
                ),
                cornerRadius = CornerRadius(s * 0.25f, s * 0.25f),
            )
        }
        val accent = Brush.linearGradient(
            colors = listOf(TallyCyan, TallyIndigo),
        )
        val barPath = Path().apply {
            val left = s * 0.19f
            val right = s * 0.78f
            val bottom = s * 0.48f
            val h1 = s * 0.34f
            val h2 = s * 0.30f
            val h3 = s * 0.25f
            moveTo(left, bottom - s * 0.06f)
            lineTo(left, h1)
            lineTo(s * 0.40f, h1)
            lineTo(s * 0.44f, h2)
            lineTo(s * 0.58f, h2)
            lineTo(s * 0.62f, h3)
            lineTo(right, h3)
            lineTo(right, bottom)
            lineTo(left, bottom)
            close()
        }
        drawPath(barPath, brush = accent)
        drawRoundRect(
            brush = accent,
            topLeft = Offset(s * 0.42f, s * 0.53f),
            size = Size(s * 0.16f, s * 0.30f),
            cornerRadius = CornerRadius(s * 0.08f, s * 0.08f),
        )
        val cx = s * 0.80f
        val cy = s * 0.21f
        val r = s * 0.085f
        val inner = r * 0.32f
        val spark = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + r, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + r)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - r, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        drawPath(spark, color = Color(0xFFBAE6FD))
    }
}

/** Mini smooth Bezier sparkline matching Windows MetricSparkline inside DashboardOverviewCard. */
@Composable
fun MetricSparkline(
    values: List<Double>,
    strokeColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minVal = values.minOrNull() ?: 0.0
        val maxVal = values.maxOrNull() ?: 0.0
        val padY = 2.dp.toPx()
        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)

        val coords = values.mapIndexed { idx, v ->
            val norm = if (maxVal <= minVal) {
                if (maxVal > 0.0) 0.5f else 0.05f
            } else {
                ((v - minVal) / (maxVal - minVal)).toFloat().coerceIn(0f, 1f)
            }
            Offset(idx * stepX, padY + usableH * (1f - norm))
        }

        val path = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 0 until coords.lastIndex) {
                val p0 = coords[i]
                val p1 = coords[i + 1]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }
        drawPath(
            path = path,
            color = strokeColor,
            style = Stroke(
                width = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

/** Windows TokenBreakdownPanel parity: 5-segment composition bar + cache hit rate + request count. */
@Composable
fun TokenCompositionPanel(
    snapshot: UsageSnapshot,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    val total = snapshot.totalTokens.coerceAtLeast(1L)
    val segments = remember(snapshot) {
        listOf(
            Triple("缓存读取", snapshot.cachedInputTokens, ChartCacheReadColor),
            Triple("非缓存输入", snapshot.inputTokens, ChartInputColor),
            Triple("缓存写入", snapshot.cacheCreationInputTokens, ChartCacheWriteColor),
            Triple("常规输出", snapshot.outputTokens, ChartOutputColor),
            Triple("推理输出", snapshot.reasoningOutputTokens, ChartCostColor),
        ).filter { it.second > 0L }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Token 构成与缓存命中",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
            )
            if (snapshot.cacheHitRate != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.accentContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "缓存命中 ${String.format("%.1f%%", snapshot.cacheHitRate * 100f)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        color = palette.accentSoft,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(palette.surfaceSecondary),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            segments.forEach { (_, count, color) ->
                val weight = (count.toFloat() / total.toFloat()).coerceAtLeast(0.015f)
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .height(8.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(color),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        val allRows = listOf(
            Triple("缓存读取", snapshot.cachedInputTokens, ChartCacheReadColor),
            Triple("非缓存输入", snapshot.inputTokens, ChartInputColor),
            Triple("缓存写入", snapshot.cacheCreationInputTokens, ChartCacheWriteColor),
            Triple("常规输出", snapshot.outputTokens, ChartOutputColor),
            Triple("推理输出", snapshot.reasoningOutputTokens, ChartCostColor),
        ).filter { it.second > 0L || it.first == "非缓存输入" || it.first == "常规输出" }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            allRows.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEach { (label, count, color) ->
                        val pct = if (snapshot.totalTokens > 0L) (count.toFloat() / total.toFloat()) * 100f else 0f
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(color),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                            )
                            Text(
                                text = Formatters.formatTokens(count),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                                color = palette.textPrimary,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = String.format("%.0f%%", pct),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = palette.textMuted,
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private const val QUOTA_SEGMENT_COUNT = 16
private const val COLLAPSED_WINDOW_LIMIT = 2
private val RESET_HM_FMT = DateTimeFormatter.ofPattern("HH:mm")
private val RESET_MD_HM_FMT = DateTimeFormatter.ofPattern("M/d HH:mm")
private val RESET_ABS_FMT = DateTimeFormatter.ofPattern("M月d日 HH:mm")

private fun compactQuotaLabel(label: String): String =
    label
        .replace(Regex("^5\\s*小时(?:窗口|限额)?\\s*[·•-]\\s*", RegexOption.IGNORE_CASE), "5h · ")
        .replace(Regex("^5\\s*小时(?:窗口|限额)?$", RegexOption.IGNORE_CASE), "5h")
        .replace(Regex("^(?:本周|每周|7\\s*天)(?:窗口|限额)?\\s*[·•-]\\s*", RegexOption.IGNORE_CASE), "7d · ")
        .replace(Regex("^(?:本周|每周|7\\s*天)(?:窗口|限额)?$", RegexOption.IGNORE_CASE), "7d")
        .replace(Regex("Claude\\s+and\\s+GPT", RegexOption.IGNORE_CASE), "Claude/GPT")
        .replace("月度额度", "月度")
        .replace("快速请求", "快速")
        .trim()

private fun formatResetShort(resetsAtSec: Long?, label: String, resetDisplay: String?): String? {
    if (resetsAtSec == null || resetsAtSec <= 0L) return null
    val zone = ZoneId.systemDefault()
    val resetZdt = Instant.ofEpochSecond(resetsAtSec).atZone(zone)
    val today = LocalDate.now(zone)
    val daysUntil = ChronoUnit.DAYS.between(today, resetZdt.toLocalDate())
    if (resetDisplay == "days-only") {
        return when {
            daysUntil <= 0L -> resetZdt.format(RESET_HM_FMT)
            daysUntil == 1L -> "明日"
            else -> "${daysUntil}d"
        }
    }
    val timeOnly = label == "5h" || label == "1d" || label.startsWith("5h ")
    if (timeOnly && daysUntil == 0L) {
        return resetZdt.format(RESET_HM_FMT)
    }
    return when {
        daysUntil == 0L -> resetZdt.format(RESET_HM_FMT)
        daysUntil == 1L -> "明日 ${resetZdt.format(RESET_HM_FMT)}"
        daysUntil > 1L -> "${daysUntil}d ${resetZdt.format(RESET_HM_FMT)}"
        else -> resetZdt.format(RESET_MD_HM_FMT)
    }
}

private fun formatResetAbsolute(resetsAtSec: Long?): String? {
    if (resetsAtSec == null || resetsAtSec <= 0L) return null
    return Instant.ofEpochSecond(resetsAtSec).atZone(ZoneId.systemDefault()).format(RESET_ABS_FMT)
}

/**
 * Windows SubscriptionUsageCard 1:1 parity:
 * - Official LobeHub brand icons
 * - Soft accent Plan chips
 * - 16-segment progress bars color-coded by remaining percentage
 * - Collapsible details chevron (shows hidden pools > 2 + exact reset timestamps)
 * - Key-value summaryRows (DeepSeek 赠送余额 / 充值余额, Codex credits, etc.)
 */
@Composable
fun SubscriptionQuotaSection(
    channels: List<SubscriptionChannel>,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    if (channels.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "订阅额度 (${channels.size})",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
            )
            Text(
                text = "点击箭头展开详细重置时间",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
            )
        }

        channels.chunked(2).forEach { pair ->
            if (pair.size == 1) {
                SubscriptionChannelCard(channel = pair[0], modifier = Modifier.fillMaxWidth())
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SubscriptionChannelCard(channel = pair[0], modifier = Modifier.weight(1f))
                    SubscriptionChannelCard(channel = pair[1], modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SubscriptionChannelCard(
    channel: SubscriptionChannel,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    var expanded by remember(channel.channelId) { mutableStateOf(false) }

    val resetDetailRows = remember(channel.windows) {
        channel.windows.mapNotNull { w ->
            val abs = formatResetAbsolute(w.resetsAt) ?: return@mapNotNull null
            val kind = if (w.resetDisplay == "days-only") "到期" else "重置"
            "${compactQuotaLabel(w.label)} $kind" to abs
        }
    }
    val hasMoreWindows = channel.windows.size > COLLAPSED_WINDOW_LIMIT
    val hasExpandable = hasMoreWindows || resetDetailRows.isNotEmpty()
    val displayedWindows = if (expanded || !hasMoreWindows) {
        channel.windows
    } else {
        channel.windows.take(COLLAPSED_WINDOW_LIMIT)
    }

    HeroCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        contentPadding = 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                ProviderBrandIcon(provider = channel.channelId, size = 18.dp)
                Text(
                    text = channel.label.ifBlank { ToolCatalog.displayName(channel.channelId) },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!channel.planLabel.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.accentContainer)
                            .padding(horizontal = 6.dp, vertical = 1.5.dp),
                    ) {
                        Text(
                            text = channel.planLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.accentSoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (hasExpandable) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable { expanded = !expanded },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "折叠详情" else "展开详情",
                        tint = palette.textMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        if (displayedWindows.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                displayedWindows.forEach { win ->
                    val usedPct = win.usedPercent.coerceIn(0.0, 100.0).toFloat()
                    val remainingPct = (100f - usedPct).coerceIn(0f, 100f)
                    val toneColor = when {
                        remainingPct <= 20f -> QuotaDangerColor
                        remainingPct <= 50f -> QuotaWarningColor
                        else -> QuotaSuccessColor
                    }
                    val compactLabel = compactQuotaLabel(win.label)
                    val pctText = win.valueText ?: "${remainingPct.roundToInt()}%"
                    val resetLabel = formatResetShort(win.resetsAt, compactLabel, win.resetDisplay)

                    if (win.hideProgress) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = compactLabel,
                                fontSize = 12.sp,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = pctText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                                color = palette.textPrimary,
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = compactLabel,
                                        fontSize = 12.sp,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = pctText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = FontFamily.Monospace,
                                        color = toneColor,
                                        maxLines = 1,
                                    )
                                }
                                if (resetLabel != null) {
                                    Text(
                                        text = resetLabel,
                                        fontSize = 10.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = palette.textMuted,
                                        maxLines = 1,
                                    )
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                for (seg in 0 until QUOTA_SEGMENT_COUNT) {
                                    val fillFrac = ((remainingPct * QUOTA_SEGMENT_COUNT - seg * 100f) / 100f)
                                        .coerceIn(0f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(palette.surfaceSecondary),
                                    ) {
                                        if (fillFrac > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(fillFrac)
                                                    .fillMaxHeight()
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(toneColor),
                                            )
                                        }
                                    }
                                }
                            }
                            if (!win.detail.isNullOrBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = win.detail,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (channel.summaryRows.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                channel.summaryRows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = row.label,
                            fontSize = 12.sp,
                            color = palette.textMuted,
                            maxLines = 1,
                        )
                        Text(
                            text = row.value,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Collapsible exact reset-time details (Windows SubscriptionUsageCard expanded panel)
        AnimatedVisibility(visible = expanded && resetDetailRows.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HorizontalDivider(color = palette.borderSubtle)
                Spacer(Modifier.height(4.dp))
                resetDetailRows.forEach { (lbl, absTime) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(lbl, fontSize = 11.sp, color = palette.textMuted, maxLines = 1)
                        Text(absTime, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = palette.textSecondary)
                    }
                }
            }
        }
    }
}

private enum class TokenCurveView(val label: String) {
    ALL("全部"),
    DETAIL("详细"),
}

/**
 * Windows TokenUsageTrendCard 1:1 parity:
 * - "全部" mode: smooth gradient Bezier area + line curve for total Tokens
 * - "详细" mode: 4 simultaneous smooth Bezier curves (输入 / 输出 / 缓存 / 其他)
 * - Y-axis ticks + tap/drag crosshair + live TokenDayTooltip breakdown box
 */
@Composable
fun TokenUsageTrendCard(
    title: String,
    points: List<TrendPoint>,
    currency: CurrencyMode,
    cnyPerUsd: Double,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    var viewMode by remember { mutableStateOf(TokenCurveView.ALL) }
    val defaultIdx = remember(points) {
        points.indices.maxByOrNull { points[it].tokens }?.takeIf { points[it].tokens > 0L }
            ?: points.lastIndex.takeIf { it >= 0 }
    }
    var selectedIndex by remember(points) { mutableStateOf(defaultIdx) }
    val activePoint = selectedIndex?.let { points.getOrNull(it) }

    val maxVal = remember(points, viewMode) {
        if (viewMode == TokenCurveView.ALL) {
            points.maxOfOrNull { it.tokens }?.coerceAtLeast(1L) ?: 1L
        } else {
            points.maxOfOrNull { pt ->
                maxOf(pt.inputTokens, pt.outputTokens, pt.cachedInputTokens, pt.otherTokens)
            }?.coerceAtLeast(1L) ?: 1L
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                )
                Text(
                    text = if (viewMode == TokenCurveView.ALL) "总 Token 用量趋势" else "输入、输出、缓存与其他趋势",
                    fontSize = 11.sp,
                    color = palette.textMuted,
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.surfaceSecondary)
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                TokenCurveView.entries.forEach { mode ->
                    val on = mode == viewMode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (on) palette.surface else Color.Transparent)
                            .clickable { viewMode = mode }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = mode.label,
                            fontSize = 11.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (on) palette.textPrimary else palette.textMuted,
                        )
                    }
                }
            }
        }

        if (viewMode == TokenCurveView.DETAIL) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LegendDot("输入", CurveInputColor)
                LegendDot("输出", CurveOutputColor)
                LegendDot("缓存", CurveCacheColor)
                LegendDot("其他", CurveOtherColor)
            }
        }

        if (activePoint != null) {
            Spacer(Modifier.height(10.dp))
            TrendPointDetailBox(
                point = activePoint,
                metricTab = TrendMetricTab.TOKENS,
                currency = currency,
                cnyPerUsd = cnyPerUsd,
            )
        }

        Spacer(Modifier.height(12.dp))

        if (points.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("暂无数据", style = MaterialTheme.typography.bodyMedium, color = palette.textMuted)
            }
            return
        }

        val gridColor = palette.borderSubtle
        val surfaceColor = palette.surface

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .width(44.dp)
                    .fillMaxHeight()
                    .padding(top = 6.dp, bottom = 6.dp, end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(Formatters.formatTokens(maxVal), fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, color = palette.textMuted, maxLines = 1)
                Text(Formatters.formatTokens(maxVal / 2L), fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, color = palette.textMuted, maxLines = 1)
                Text("0", fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, color = palette.textMuted, maxLines = 1)
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty()) {
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val idx = if (points.size == 1) 0 else ((offset.x / w) * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                                selectedIndex = idx
                            }
                        }
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            if (points.isNotEmpty()) {
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val idx = if (points.size == 1) 0 else ((change.position.x / w) * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                                selectedIndex = idx
                            }
                        }
                    },
            ) {
                val topPad = 12.dp.toPx()
                val bottomPad = 8.dp.toPx()
                val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

                for (step in 0..2) {
                    val y = topPad + usableH * (step / 2f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                }

                val stepX = if (points.size <= 1) 0f else size.width / (points.size - 1)
                val seriesList: List<Pair<Color, List<Long>>> = if (viewMode == TokenCurveView.ALL) {
                    listOf(CurveTotalColor to points.map { it.tokens })
                } else {
                    listOf(
                        CurveCacheColor to points.map { it.cachedInputTokens },
                        CurveInputColor to points.map { it.inputTokens },
                        CurveOutputColor to points.map { it.outputTokens },
                        CurveOtherColor to points.map { it.otherTokens },
                    )
                }

                val selIdx = selectedIndex?.coerceIn(0, points.lastIndex)
                if (selIdx != null) {
                    val cx = if (points.size == 1) size.width / 2f else selIdx * stepX
                    drawLine(
                        color = gridColor.copy(alpha = 0.9f),
                        start = Offset(cx, topPad),
                        end = Offset(cx, topPad + usableH),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                }

                seriesList.forEach { (color, values) ->
                    val coords = values.mapIndexed { idx, v ->
                        val ratio = (v.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                        val x = if (points.size == 1) size.width / 2f else idx * stepX
                        Offset(x, topPad + usableH * (1f - ratio))
                    }
                    if (coords.size >= 2) {
                        val strokePath = Path().apply {
                            moveTo(coords.first().x, coords.first().y)
                            for (i in 0 until coords.lastIndex) {
                                val p0 = coords[i]
                                val p1 = coords[i + 1]
                                val ctrlX = (p0.x + p1.x) / 2f
                                cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
                            }
                        }
                        val fillPath = Path().apply {
                            addPath(strokePath)
                            lineTo(coords.last().x, topPad + usableH)
                            lineTo(coords.first().x, topPad + usableH)
                            close()
                        }
                        val topAlpha = if (viewMode == TokenCurveView.ALL) {
                            if (palette.isDark) 0.32f else 0.24f
                        } else {
                            if (palette.isDark) 0.16f else 0.12f
                        }
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(color.copy(alpha = topAlpha), Color.Transparent),
                                startY = topPad,
                                endY = topPad + usableH,
                            ),
                        )
                        drawPath(
                            path = strokePath,
                            color = color,
                            style = Stroke(
                                width = 2.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                    if (selIdx != null) {
                        val pt = coords[selIdx]
                        drawCircle(color = color.copy(alpha = 0.22f), radius = 7.5.dp.toPx(), center = pt)
                        drawCircle(color = surfaceColor, radius = 4.2.dp.toPx(), center = pt)
                        drawCircle(color = color, radius = 2.8.dp.toPx(), center = pt)
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 44.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(points.first().label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, fontFamily = FontFamily.Monospace)
            if (points.size > 2) {
                Text(points[points.size / 2].label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, fontFamily = FontFamily.Monospace)
            }
            Text(points.last().label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    val palette = LocalTallyPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(text = label, fontSize = 11.sp, color = palette.textMuted)
    }
}

private enum class TrendMetricTab(val label: String) {
    TOKENS("Token"),
    COST("费用"),
}

/**
 * Windows DailyUsageTrendCard 1:1 parity:
 * - Token tab: 4-color stacked bars (输入 / 缓存输入 / 输出 / 其他)
 * - Cost tab: smooth gradient Bezier area + line curve
 * - Y-axis ticks + accurate tap/drag hit-testing + live DailyTrendTooltip card
 */
@Composable
fun DailyTrendChart(
    title: String,
    points: List<TrendPoint>,
    currency: CurrencyMode,
    cnyPerUsd: Double,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    var metricTab by remember { mutableStateOf(TrendMetricTab.TOKENS) }
    val defaultIndex = remember(points, metricTab) {
        if (metricTab == TrendMetricTab.TOKENS) {
            points.indices.maxByOrNull { points[it].tokens }?.takeIf { points[it].tokens > 0L }
                ?: points.lastIndex.takeIf { it >= 0 }
        } else {
            points.indices.maxByOrNull { points[it].costUsd }?.takeIf { points[it].costUsd > 0.0 }
                ?: points.lastIndex.takeIf { it >= 0 }
        }
    }
    var selectedIndex by remember(points) { mutableStateOf(defaultIndex) }
    val activePoint = selectedIndex?.let { points.getOrNull(it) }
    val maxTokens = remember(points) { points.maxOfOrNull { it.tokens }?.coerceAtLeast(1L) ?: 1L }
    val maxCost = remember(points) { points.maxOfOrNull { it.costUsd }?.coerceAtLeast(0.0001) ?: 1.0 }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                )
                Text(
                    text = "点击或左右滑动柱体查看构成明细",
                    fontSize = 11.sp,
                    color = palette.textMuted,
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.surfaceSecondary)
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                TrendMetricTab.entries.forEach { tab ->
                    val on = tab == metricTab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (on) palette.surface else Color.Transparent)
                            .clickable { metricTab = tab }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (on) palette.textPrimary else palette.textMuted,
                        )
                    }
                }
            }
        }

        if (activePoint != null) {
            Spacer(Modifier.height(10.dp))
            TrendPointDetailBox(
                point = activePoint,
                metricTab = metricTab,
                currency = currency,
                cnyPerUsd = cnyPerUsd,
            )
        }

        Spacer(Modifier.height(12.dp))

        if (points.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("暂无趋势数据", style = MaterialTheme.typography.bodyMedium, color = palette.textMuted)
            }
            return
        }

        val yTopLabel = if (metricTab == TrendMetricTab.TOKENS) {
            Formatters.formatTokens(maxTokens)
        } else {
            Formatters.formatCostCompact(maxCost, currency, cnyPerUsd)
        }
        val yMidLabel = if (metricTab == TrendMetricTab.TOKENS) {
            Formatters.formatTokens(maxTokens / 2L)
        } else {
            Formatters.formatCostCompact(maxCost / 2.0, currency, cnyPerUsd)
        }

        val gridColor = palette.borderSubtle
        val selectionColColor = palette.surfaceSecondary
        val surfaceColor = palette.surface

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .width(44.dp)
                    .fillMaxHeight()
                    .padding(top = 6.dp, bottom = 6.dp, end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(yTopLabel, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, color = palette.textMuted, maxLines = 1)
                Text(yMidLabel, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, color = palette.textMuted, maxLines = 1)
                Text("0", fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, color = palette.textMuted, maxLines = 1)
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(points, metricTab) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty()) {
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val idx = if (metricTab == TrendMetricTab.TOKENS || points.size == 1) {
                                    ((offset.x / w) * points.size).toInt().coerceIn(0, points.lastIndex)
                                } else {
                                    ((offset.x / w) * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                                }
                                selectedIndex = idx
                            }
                        }
                    }
                    .pointerInput(points, metricTab) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            if (points.isNotEmpty()) {
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val idx = if (metricTab == TrendMetricTab.TOKENS || points.size == 1) {
                                    ((change.position.x / w) * points.size).toInt().coerceIn(0, points.lastIndex)
                                } else {
                                    ((change.position.x / w) * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                                }
                                selectedIndex = idx
                            }
                        }
                    },
            ) {
                val topPad = 12.dp.toPx()
                val bottomPad = 8.dp.toPx()
                val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

                for (step in 0..2) {
                    val y = topPad + usableH * (step / 2f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                }

                if (metricTab == TrendMetricTab.TOKENS || points.size == 1) {
                    val slotW = size.width / points.size.coerceAtLeast(1)
                    val gap = (slotW * 0.24f).coerceIn(1.5.dp.toPx(), 6.dp.toPx())
                    val barW = (slotW - gap).coerceAtLeast(2.dp.toPx())

                    points.forEachIndexed { idx, pt ->
                        val slotX = idx * slotW
                        val x = slotX + (slotW - barW) / 2f
                        val isSel = selectedIndex == idx

                        if (isSel) {
                            drawRoundRect(
                                color = selectionColColor,
                                topLeft = Offset(slotX, topPad - 4.dp.toPx()),
                                size = Size(slotW, usableH + 8.dp.toPx()),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            )
                        }

                        if (pt.tokens <= 0L) {
                            drawRoundRect(
                                color = gridColor,
                                topLeft = Offset(x, topPad + usableH - 2.dp.toPx()),
                                size = Size(barW, 2.dp.toPx()),
                                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
                            )
                        } else {
                            val totalH = max(5.dp.toPx(), (pt.tokens.toFloat() / maxTokens.toFloat()) * usableH)
                            val alpha = if (selectedIndex == null || isSel) 1f else 0.45f
                            val segments = listOf(
                                pt.inputTokens to ChartInputColor,
                                pt.cachedInputTokens to ChartCacheReadColor,
                                pt.outputTokens to ChartOutputColor,
                                pt.otherTokens to ChartCacheWriteColor,
                            ).filter { it.first > 0L }
                            val segSum = segments.sumOf { it.first }.coerceAtLeast(1L)

                            var curBottom = topPad + usableH
                            segments.forEachIndexed { sIdx, (cnt, color) ->
                                val segH = if (sIdx == segments.lastIndex) {
                                    (curBottom - (topPad + usableH - totalH)).coerceAtLeast(1.5f)
                                } else {
                                    (cnt.toFloat() / segSum.toFloat()) * totalH
                                }
                                val segTop = curBottom - segH
                                val cr = if (sIdx == segments.lastIndex) 3.dp.toPx() else 0.5.dp.toPx()
                                drawRoundRect(
                                    color = color.copy(alpha = alpha),
                                    topLeft = Offset(x, segTop),
                                    size = Size(barW, segH.coerceAtLeast(1f)),
                                    cornerRadius = CornerRadius(cr, cr),
                                )
                                curBottom = segTop
                            }

                            if (isSel) {
                                val topY = topPad + usableH - totalH
                                drawCircle(
                                    color = palette.accent,
                                    radius = 3.2.dp.toPx(),
                                    center = Offset(x + barW / 2f, (topY - 5.dp.toPx()).coerceAtLeast(4.dp.toPx())),
                                )
                            }
                        }
                    }
                } else {
                    val stepX = size.width / (points.size - 1).coerceAtLeast(1)
                    val coords = points.mapIndexed { idx, pt ->
                        val ratio = (pt.costUsd / maxCost).toFloat().coerceIn(0f, 1f)
                        Offset(idx * stepX, topPad + usableH * (1f - ratio))
                    }

                    val strokePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 0 until coords.lastIndex) {
                            val p0 = coords[i]
                            val p1 = coords[i + 1]
                            val ctrlX = (p0.x + p1.x) / 2f
                            cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(strokePath)
                        lineTo(coords.last().x, topPad + usableH)
                        lineTo(coords.first().x, topPad + usableH)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                ChartCostColor.copy(alpha = if (palette.isDark) 0.34f else 0.24f),
                                ChartCostColor.copy(alpha = 0.0f),
                            ),
                            startY = topPad,
                            endY = topPad + usableH,
                        ),
                    )

                    drawPath(
                        path = strokePath,
                        color = ChartCostColor,
                        style = Stroke(
                            width = 2.3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )

                    val selIdx = selectedIndex?.coerceIn(0, coords.lastIndex)
                    if (selIdx != null) {
                        val pt = coords[selIdx]
                        drawLine(
                            color = ChartCostColor.copy(alpha = 0.45f),
                            start = Offset(pt.x, topPad),
                            end = Offset(pt.x, topPad + usableH),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect,
                        )
                        drawCircle(color = ChartCostColor.copy(alpha = 0.22f), radius = 9.dp.toPx(), center = pt)
                        drawCircle(color = surfaceColor, radius = 5.dp.toPx(), center = pt)
                        drawCircle(color = ChartCostColor, radius = 3.2.dp.toPx(), center = pt)
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 44.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(points.first().label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, fontFamily = FontFamily.Monospace)
            if (points.size > 2) {
                Text(points[points.size / 2].label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, fontFamily = FontFamily.Monospace)
            }
            Text(points.last().label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun TrendPointDetailBox(
    point: TrendPoint,
    metricTab: TrendMetricTab,
    currency: CurrencyMode,
    cnyPerUsd: Double,
) {
    val palette = LocalTallyPalette.current
    val total = point.tokens.coerceAtLeast(1L)
    val rows = listOf(
        Triple("输入", point.inputTokens, ChartInputColor),
        Triple("缓存输入", point.cachedInputTokens, ChartCacheReadColor),
        Triple("输出", point.outputTokens, ChartOutputColor),
        Triple("其他", point.otherTokens, ChartCacheWriteColor),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceSecondary)
            .border(0.75.dp, palette.border, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (metricTab == TrendMetricTab.TOKENS) ChartInputColor else ChartCostColor),
                )
                Text(
                    text = point.label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textPrimary,
                )
                if (point.requestCount > 0L) {
                    Text(
                        text = "· ${Formatters.formatExactNumber(point.requestCount)} 次请求",
                        fontSize = 10.5.sp,
                        color = palette.textMuted,
                    )
                }
            }
            Text(
                text = if (metricTab == TrendMetricTab.TOKENS) {
                    Formatters.formatCost(point.costUsd, currency, cnyPerUsd)
                } else {
                    "${Formatters.formatTokens(point.tokens)} Token"
                },
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                color = palette.accentSoft,
            )
        }

        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (metricTab == TrendMetricTab.TOKENS) {
                    Formatters.formatTokens(point.tokens)
                } else {
                    Formatters.formatCostPrimary(point.costUsd, currency, cnyPerUsd)
                },
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = palette.textPrimary,
            )
            Text(
                text = if (metricTab == TrendMetricTab.TOKENS) "总 Token" else "预估费用",
                fontSize = 11.sp,
                color = palette.textMuted,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }

        if (point.tokens > 0L) {
            Spacer(Modifier.height(7.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(palette.surface),
                horizontalArrangement = Arrangement.spacedBy(1.5.dp),
            ) {
                rows.filter { it.second > 0L }.forEach { (_, cnt, color) ->
                    Box(
                        modifier = Modifier
                            .weight((cnt.toFloat() / total.toFloat()).coerceAtLeast(0.02f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(color),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                rows.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { (lbl, cnt, color) ->
                            val pct = (cnt.toFloat() / total.toFloat()) * 100f
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(color),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = lbl,
                                    fontSize = 11.sp,
                                    color = palette.textMuted,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = Formatters.formatTokens(cnt),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.textPrimary,
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = String.format("%.0f%%", pct),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.textMuted,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Windows UsageDistributionCard 1:1 parity:
 * - Header with Token / 费用 toggle
 * - Proportional multi-segment horizontal composition bar
 * - 3-column table with real ProviderBrandIcon, Value, and Share %
 */
@Composable
fun UsageDistributionCard(
    title: String,
    categoryLabel: String,
    items: List<BreakdownItem>,
    currency: CurrencyMode,
    cnyPerUsd: Double,
    showBrandIcons: Boolean = true,
    maxVisible: Int = 6,
    onViewAll: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    var metricTab by remember { mutableStateOf(TrendMetricTab.TOKENS) }

    val ordered = remember(items, metricTab) {
        val active = items
            .filter { if (metricTab == TrendMetricTab.TOKENS) it.tokens > 0L else it.costUsd > 0.0 }
            .sortedByDescending { if (metricTab == TrendMetricTab.TOKENS) it.tokens.toDouble() else it.costUsd }
        if (active.size <= maxVisible) {
            active
        } else {
            val head = active.take(maxVisible)
            val tail = active.drop(maxVisible)
            head + BreakdownItem(
                key = "__other__",
                label = "其他 (${tail.size})",
                providerKey = null,
                tokens = tail.sumOf { it.tokens },
                costUsd = tail.sumOf { it.costUsd },
                pct = tail.sumOf { it.pct.toDouble() }.toFloat(),
                accentHex = 0xFF7E8797L,
            )
        }
    }
    val totalVal = remember(ordered, metricTab) {
        ordered.sumOf { if (metricTab == TrendMetricTab.TOKENS) it.tokens.toDouble() else it.costUsd }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                )
                if (onViewAll != null && items.isNotEmpty()) {
                    Text(
                        text = "全部 →",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accentSoft,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onViewAll)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.surfaceSecondary)
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                TrendMetricTab.entries.forEach { tab ->
                    val on = tab == metricTab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (on) palette.surface else Color.Transparent)
                            .clickable { metricTab = tab }
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (on) palette.textPrimary else palette.textMuted,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (ordered.isEmpty() || totalVal <= 0.0) {
            Text(
                text = "当前周期暂无${categoryLabel}用量",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted,
                modifier = Modifier.padding(vertical = 12.dp),
            )
            return
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(palette.surfaceSecondary),
            horizontalArrangement = Arrangement.spacedBy(1.5.dp),
        ) {
            ordered.forEach { row ->
                val v = if (metricTab == TrendMetricTab.TOKENS) row.tokens.toDouble() else row.costUsd
                val w = (v / totalVal).toFloat().coerceAtLeast(0.02f)
                Box(
                    modifier = Modifier
                        .weight(w)
                        .fillMaxHeight()
                        .background(Color(row.accentHex)),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            Text(categoryLabel, fontSize = 11.5.sp, color = palette.textMuted, modifier = Modifier.weight(1f))
            Text(
                text = if (metricTab == TrendMetricTab.TOKENS) "Token" else "费用",
                fontSize = 11.5.sp,
                color = palette.textMuted,
                textAlign = TextAlign.End,
                modifier = Modifier.width(if (metricTab == TrendMetricTab.COST && currency == CurrencyMode.BOTH) 110.dp else 76.dp),
            )
            Text(
                text = "占比",
                fontSize = 11.5.sp,
                color = palette.textMuted,
                textAlign = TextAlign.End,
                modifier = Modifier.width(48.dp),
            )
        }

        Spacer(Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ordered.forEach { row ->
                val v = if (metricTab == TrendMetricTab.TOKENS) row.tokens.toDouble() else row.costUsd
                val sharePct = ((v / totalVal) * 100.0).toFloat()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        if (showBrandIcons && row.providerKey != null) {
                            ProviderBrandIcon(provider = row.providerKey, size = 16.dp)
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(row.accentHex)),
                            )
                        }
                        Text(
                            text = row.label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = if (metricTab == TrendMetricTab.TOKENS) {
                            Formatters.formatTokens(row.tokens)
                        } else {
                            Formatters.formatCost(row.costUsd, currency, cnyPerUsd)
                        },
                        fontSize = if (metricTab == TrendMetricTab.COST && currency == CurrencyMode.BOTH) 11.sp else 12.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textSecondary,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.width(if (metricTab == TrendMetricTab.COST && currency == CurrencyMode.BOTH) 110.dp else 76.dp),
                    )
                    Text(
                        text = String.format("%.1f%%", sharePct),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textPrimary,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.width(48.dp),
                    )
                }
            }
        }
    }
}

/**
 * Full-year (52 weeks / 364 days) horizontally scrollable blue activity heatmap
 * aligned 1:1 with Windows ActivityHeatmap.tsx:
 * - Auto-scrolls to latest week on the right; swipe right to browse full past year
 * - Month labels along top + weekday labels on left
 * - Tap any day to view inline HeatmapTooltip (Date, Total, Cost, per-day model breakdown with brand icons) + drill down!
 */
@Composable
fun ActivityHeatmap(
    points: List<DailyPoint>,
    selectedDate: LocalDate?,
    currency: CurrencyMode,
    cnyPerUsd: Double,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    val maxTokens = remember(points) { points.maxOfOrNull { it.tokens }?.coerceAtLeast(1L) ?: 1L }
    val activeDays = remember(points) { points.count { it.tokens > 0L } }
    val selectedPoint = remember(points, selectedDate) {
        selectedDate?.let { d -> points.firstOrNull { it.date == d } }
    }
    val today = remember { LocalDate.now() }

    val rows = 7
    val cols = (points.size / rows).coerceAtLeast(1)
    val cellDp = 12.dp
    val gapDp = 3.dp
    val stepDp = cellDp + gapDp
    val gridWidthDp = stepDp * cols - gapDp
    val gridHeightDp = stepDp * rows - gapDp

    // Compute month label column indices
    val monthMarkers = remember(points, cols) {
        val markers = mutableListOf<Pair<Int, String>>()
        var lastMonth = -1
        for (col in 0 until cols) {
            val firstDay = points.getOrNull(col * rows)?.date ?: continue
            if (firstDay.monthValue != lastMonth) {
                if (markers.isEmpty() || col - markers.last().first >= 3) {
                    markers.add(col to "${firstDay.monthValue}月")
                    lastMonth = firstDay.monthValue
                }
            }
        }
        markers
    }

    val scrollState = rememberScrollState()
    LaunchedEffect(cols) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Token 活跃度贡献（近一年）",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "$activeDays 天活跃",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                )
                Spacer(Modifier.width(4.dp))
                palette.heatmap.forEach { levelColor ->
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(levelColor),
                    )
                }
            }
        }

        // Rich inline Windows HeatmapTooltip card when a day cell is tapped
        if (selectedPoint != null) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceSecondary)
                    .border(0.75.dp, palette.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedPoint.date.toString(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "${Formatters.formatTokens(selectedPoint.tokens)} Token · ${Formatters.formatCost(selectedPoint.costUsd, currency, cnyPerUsd)}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        color = palette.accentSoft,
                    )
                }
                if (selectedPoint.topModels.isNotEmpty() && selectedPoint.tokens > 0L) {
                    HorizontalDivider(color = palette.borderSubtle)
                    selectedPoint.topModels.take(4).forEach { entry ->
                        val pct = ((entry.tokens.toFloat() / selectedPoint.tokens.toFloat()) * 100f).roundToInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ProviderBrandIcon(provider = entry.source, size = 13.dp)
                            Text(
                                text = "${ToolCatalog.displayName(entry.source)} · ${entry.model}",
                                fontSize = 11.sp,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${Formatters.formatTokens(entry.tokens)} · $pct%",
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = palette.textMuted,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        val levels = palette.heatmap
        val highlightStroke = if (palette.isDark) Color.White else Color(0xFF0F172A)

        Row(modifier = Modifier.fillMaxWidth()) {
            // Fixed weekday axis on left (一, 三, 五)
            Column(
                modifier = Modifier
                    .padding(top = 18.dp, end = 6.dp)
                    .height(gridHeightDp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("", fontSize = 9.sp)
                Text("一", fontSize = 9.sp, color = palette.textMuted)
                Text("", fontSize = 9.sp)
                Text("三", fontSize = 9.sp, color = palette.textMuted)
                Text("", fontSize = 9.sp)
                Text("五", fontSize = 9.sp, color = palette.textMuted)
                Text("", fontSize = 9.sp)
            }

            // Horizontally scrollable full-year 52-week heatmap
            Column(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(scrollState),
            ) {
                // Month markers row
                Box(
                    modifier = Modifier
                        .width(gridWidthDp)
                        .height(16.dp),
                ) {
                    monthMarkers.forEach { (colIdx, label) ->
                        Text(
                            text = label,
                            fontSize = 9.5.sp,
                            color = palette.textMuted,
                            modifier = Modifier.padding(start = stepDp * colIdx),
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))

                Canvas(
                    modifier = Modifier
                        .width(gridWidthDp)
                        .height(gridHeightDp)
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                val stepPx = stepDp.toPx()
                                val col = (offset.x / stepPx).toInt()
                                val row = (offset.y / stepPx).toInt()
                                if (col in 0 until cols && row in 0 until rows) {
                                    val idx = col * rows + row
                                    val dp = points.getOrNull(idx)
                                    if (dp != null && !dp.date.isAfter(today)) {
                                        onSelectDate(dp.date)
                                    }
                                }
                            }
                        },
                ) {
                    val cellPx = cellDp.toPx()
                    val stepPx = stepDp.toPx()
                    val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())

                    for (i in points.indices.take(cols * rows)) {
                        val dp = points[i]
                        if (dp.date.isAfter(today)) continue
                        val col = i / rows
                        val row = i % rows
                        val tokens = dp.tokens
                        val ratio = if (tokens <= 0L) 0f else (tokens.toFloat() / maxTokens.toFloat())
                        val color = when {
                            tokens <= 0L -> levels[0]
                            ratio < 0.25f -> levels[1]
                            ratio < 0.52f -> levels[2]
                            ratio < 0.78f -> levels[3]
                            else -> levels[4]
                        }
                        val topLeft = Offset(col * stepPx, row * stepPx)
                        drawRoundRect(
                            color = color,
                            topLeft = topLeft,
                            size = Size(cellPx, cellPx),
                            cornerRadius = radius,
                        )
                        if (selectedDate == dp.date) {
                            drawRoundRect(
                                color = highlightStroke,
                                topLeft = topLeft,
                                size = Size(cellPx, cellPx),
                                cornerRadius = radius,
                                style = Stroke(width = 1.6.dp.toPx()),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "可左右滑动浏览近一年 · 点击任意日期查看当日模型明细并下钻",
            fontSize = 10.sp,
            color = palette.textMuted,
        )
    }
}

@Composable
fun BreakdownRow(
    item: BreakdownItem,
    currency: CurrencyMode,
    cnyPerUsd: Double,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    val dotColor = Color(item.accentHex)
    val pctText = String.format("%.1f%%", item.pct * 100f)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (item.providerKey != null) {
                ProviderBrandIcon(provider = item.providerKey, size = 18.dp)
            } else {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!item.subtitle.isNullOrBlank()) {
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatters.formatTokens(item.tokens),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textPrimary,
                )
                Text(
                    text = "${Formatters.formatCost(item.costUsd, currency, cnyPerUsd)} · $pctText",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted,
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(palette.surfaceSecondary),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(item.pct.coerceIn(0.02f, 1f))
                    .height(4.5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(dotColor),
            )
        }
    }
}

/** Multi-theme thermal receipt dialog with real brand icons, working PNG Save to Gallery + System Share & inline feedback. */
@Composable
fun TallyReceiptDialog(
    snapshot: UsageSnapshot,
    deviceLabel: String,
    currency: CurrencyMode,
    cnyPerUsd: Double,
    theme: ReceiptTheme,
    busy: Boolean,
    feedbackMessage: String?,
    feedbackIsError: Boolean,
    onSelectTheme: (ReceiptTheme) -> Unit,
    onSavePng: () -> Unit,
    onSharePng: () -> Unit,
    onDismiss: () -> Unit,
) {
    val printedAt = remember {
        LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
    }
    val paperBg = when (theme) {
        ReceiptTheme.CLASSIC -> Color(0xFFFAF9F6)
        ReceiptTheme.DARK -> Color(0xFF161A23)
        ReceiptTheme.AURORA -> Color(0xFFF5F9FF)
    }
    val inkPrimary = when (theme) {
        ReceiptTheme.CLASSIC -> Color(0xFF14171F)
        ReceiptTheme.DARK -> Color(0xFFF2F4F7)
        ReceiptTheme.AURORA -> Color(0xFF0E2954)
    }
    val inkMuted = when (theme) {
        ReceiptTheme.CLASSIC -> Color(0xFF6B7280)
        ReceiptTheme.DARK -> Color(0xFF9CA3AF)
        ReceiptTheme.AURORA -> Color(0xFF5D7CA8)
    }
    val accent = when (theme) {
        ReceiptTheme.CLASSIC -> Color(0xFF14171F)
        ReceiptTheme.DARK -> Color(0xFF48A7FF)
        ReceiptTheme.AURORA -> Color(0xFF007FFF)
    }
    val divider = when (theme) {
        ReceiptTheme.CLASSIC -> Color(0xFFD9D6CF)
        ReceiptTheme.DARK -> Color(0xFF2A3142)
        ReceiptTheme.AURORA -> Color(0xFFC2DAFC)
    }
    val periodLabel = snapshot.selectedDate?.toString() ?: snapshot.range.label
    val receiptColCode = if (currency == CurrencyMode.CNY) "CNY" else "USD"

    Dialog(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HeroSegmentedControl(
                items = ReceiptTheme.entries,
                selected = theme,
                labelOf = { it.label },
                onSelect = onSelectTheme,
                height = 34.dp,
            )
            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(20.dp, RoundedCornerShape(4.dp)),
            ) {
                ScallopedEdge(color = paperBg, top = true)
                Surface(color = paperBg, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            TallyBrandMark(size = 24.dp, withBackground = true)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Tally",
                                color = accent,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                fontStyle = FontStyle.Italic,
                                fontFamily = FontFamily.Serif,
                            )
                        }
                        Text(
                            text = "TOKEN USAGE RECEIPT · $periodLabel · $deviceLabel",
                            color = inkMuted,
                            fontSize = 9.5.sp,
                            letterSpacing = 1.1.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(top = 4.dp),
                        )

                        Spacer(Modifier.height(10.dp))
                        ReceiptMetaRow("出单时间", printedAt, inkMuted, inkMuted)
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = divider)
                        Spacer(Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("工具", color = inkMuted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                            Text("Token", color = inkMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            Spacer(Modifier.width(16.dp))
                            Text(receiptColCode, color = inkMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(Modifier.height(6.dp))

                        snapshot.bySource.take(8).forEach { src ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ProviderBrandIcon(
                                    provider = src.providerKey ?: src.key,
                                    size = 15.dp,
                                    monoTint = inkPrimary,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = src.label,
                                    color = inkPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = Formatters.formatTokens(src.tokens),
                                    color = inkPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = Formatters.formatCostCompact(src.costUsd, currency, cnyPerUsd),
                                    color = inkMuted,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = divider)
                        Spacer(Modifier.height(8.dp))

                        ReceiptMetaRow("输入 Token", Formatters.formatTokens(snapshot.inputTokens), inkMuted, inkPrimary)
                        ReceiptMetaRow("输出 Token", Formatters.formatTokens(snapshot.outputTokens + snapshot.reasoningOutputTokens), inkMuted, inkPrimary)
                        ReceiptMetaRow("缓存读取", Formatters.formatTokens(snapshot.cachedInputTokens), inkMuted, inkPrimary)
                        ReceiptMetaRow("缓存写入", Formatters.formatTokens(snapshot.cacheCreationInputTokens), inkMuted, inkPrimary)
                        snapshot.cacheHitRate?.let {
                            ReceiptMetaRow("缓存命中率", String.format("%.1f%%", it * 100f), inkMuted, accent)
                        }

                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = inkPrimary, thickness = 1.2.dp)
                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Text("合计 / TOTAL", color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = Formatters.formatTokens(snapshot.totalTokens),
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 19.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = Formatters.formatCostPrimary(snapshot.totalCostUsd, currency, cnyPerUsd),
                                    color = inkPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 19.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                        val secondaryCost = if (currency == CurrencyMode.CNY) {
                            Formatters.formatUsd(snapshot.totalCostUsd)
                        } else {
                            Formatters.formatCny(snapshot.totalCostUsd, cnyPerUsd)
                        }
                        Text(
                            text = "${Formatters.formatExactNumber(snapshot.totalTokens)} Token · ≈ $secondaryCost",
                            color = inkMuted,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .align(Alignment.End)
                                .padding(top = 2.dp),
                        )

                        Spacer(Modifier.height(14.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp),
                        ) {
                            val bars = listOf(2, 1, 3, 1, 2, 1, 3, 2, 1, 2, 3, 1, 2, 1, 3, 1, 2, 2, 1, 3, 1, 2, 1, 3, 2, 1, 2, 1)
                            val totalUnits = bars.sum() + bars.size * 1.15f
                            val unit = minOf(size.width / totalUnits, 3.8.dp.toPx())
                            var x = (size.width - totalUnits * unit) / 2f
                            for (w in bars) {
                                drawRect(
                                    color = inkPrimary.copy(alpha = 0.88f),
                                    topLeft = Offset(x, 0f),
                                    size = Size(w * unit, size.height),
                                )
                                x += (w + 1.15f) * unit
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "TALLY · LOCAL FIRST",
                            color = inkMuted,
                            fontSize = 9.sp,
                            letterSpacing = 1.8.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )

                        if (!feedbackMessage.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            val bannerBg = if (feedbackIsError) Color(0x1FF31260) else Color(0x1F17C964)
                            val bannerFg = if (feedbackIsError) Color(0xFFF31260) else Color(0xFF12A150)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bannerBg)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (feedbackIsError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = bannerFg,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = feedbackMessage,
                                    color = bannerFg,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onSavePng,
                                enabled = !busy,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, divider),
                                modifier = Modifier.weight(1f),
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 1.8.dp,
                                        color = inkPrimary,
                                    )
                                } else {
                                    Icon(Icons.Rounded.Download, contentDescription = null, tint = inkPrimary, modifier = Modifier.size(15.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text("存相册", color = inkPrimary, fontSize = 12.sp)
                            }
                            Button(
                                onClick = onSharePng,
                                enabled = !busy,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007FFF)),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("分享", color = Color.White, fontSize = 12.sp)
                            }
                        }
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.align(Alignment.End),
                        ) {
                            Text("关闭", color = inkMuted, fontSize = 12.sp)
                        }
                    }
                }
                ScallopedEdge(color = paperBg, top = false)
            }
        }
    }
}

@Composable
private fun ScallopedEdge(color: Color, top: Boolean) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp),
    ) {
        val teeth = 26
        val toothW = size.width / teeth
        val path = Path().apply {
            if (top) {
                moveTo(0f, size.height)
                for (i in 0 until teeth) {
                    val x0 = i * toothW
                    lineTo(x0 + toothW * 0.5f, 0f)
                    lineTo(x0 + toothW, size.height)
                }
                close()
            } else {
                moveTo(0f, 0f)
                for (i in 0 until teeth) {
                    val x0 = i * toothW
                    lineTo(x0 + toothW * 0.5f, size.height)
                    lineTo(x0 + toothW, 0f)
                }
                close()
            }
        }
        drawPath(path, color = color)
    }
}

@Composable
private fun ReceiptMetaRow(label: String, value: String, labelColor: Color, valueColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = labelColor, fontSize = 11.5.sp)
        Text(value, color = valueColor, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
    }
}
