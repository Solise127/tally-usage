package dev.solise.tally.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.solise.tally.data.BreakdownItem
import dev.solise.tally.data.CurrencyMode
import dev.solise.tally.data.DailyPoint
import dev.solise.tally.data.Formatters
import dev.solise.tally.data.UsageSnapshot
import dev.solise.tally.ui.theme.TallyCyan
import dev.solise.tally.ui.theme.TallyIndigo
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.max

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
                cornerRadius = CornerRadius(s * 0.24f, s * 0.24f),
            )
        }
        val accent = Brush.linearGradient(
            colors = listOf(TallyCyan, TallyIndigo),
        )
        // Stepped top bar (3 ascending tiers like Concept A)
        val barPath = Path().apply {
            val left = s * 0.20f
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
        // Vertical stem
        drawRoundRect(
            brush = accent,
            topLeft = Offset(s * 0.42f, s * 0.53f),
            size = Size(s * 0.16f, s * 0.30f),
            cornerRadius = CornerRadius(s * 0.08f, s * 0.08f),
        )
        // 4-point AI spark top-right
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

@Composable
fun DailyTrendChart(
    points: List<DailyPoint>,
    currency: CurrencyMode,
    cnyPerUsd: Double,
    modifier: Modifier = Modifier,
) {
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    val maxTokens = remember(points) { points.maxOfOrNull { it.tokens }?.coerceAtLeast(1L) ?: 1L }
    val dateFmt = remember { DateTimeFormatter.ofPattern("MM-dd") }
    val selected = selectedIndex?.let { points.getOrNull(it) }
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "每日用量趋势",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (selected != null) {
                Text(
                    text = "${selected.date.format(dateFmt)} · ${Formatters.formatTokens(selected.tokens)} · ${Formatters.formatCost(selected.costUsd, currency, cnyPerUsd)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontFamily = FontFamily.Monospace,
                )
            } else {
                Text(
                    text = "点击柱条查看单日",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (points.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "暂无趋势数据",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return
        }

        // Interactive bar strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp),
            horizontalArrangement = Arrangement.spacedBy(if (points.size > 31) 1.5.dp else 4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            points.forEachIndexed { idx, pt ->
                val ratio = (pt.tokens.toFloat() / maxTokens.toFloat()).coerceIn(0f, 1f)
                val isSelected = selectedIndex == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(132.dp)
                        .clickable { selectedIndex = if (isSelected) null else idx },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val barHeight = max(if (pt.tokens > 0L) 6f else 2f, ratio * 124f).dp
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(barHeight)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(
                                brush = when {
                                    pt.tokens == 0L -> SolidColor(gridColor.copy(alpha = 0.45f))
                                    isSelected -> Brush.verticalGradient(listOf(Color(0xFF7DD3FC), TallyIndigo))
                                    else -> Brush.verticalGradient(listOf(TallyCyan, TallyIndigo.copy(alpha = 0.85f)))
                                },
                            ),
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = points.first().date.format(dateFmt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.Monospace,
            )
            if (points.size > 2) {
                Text(
                    text = points[points.size / 2].date.format(dateFmt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Text(
                text = points.last().date.format(dateFmt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
fun ActivityHeatmap(
    points: List<DailyPoint>,
    modifier: Modifier = Modifier,
) {
    val maxTokens = remember(points) { points.maxOfOrNull { it.tokens }?.coerceAtLeast(1L) ?: 1L }
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    val activeDays = remember(points) { points.count { it.tokens > 0L } }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "近 12 周活跃热力图",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "活跃 $activeDays 天",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))

        val cols = 12
        val rows = 7
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp),
        ) {
            val gap = 4.dp.toPx()
            val cellW = (size.width - gap * (cols - 1)) / cols
            val cellH = (size.height - gap * (rows - 1)) / rows
            val cell = minOf(cellW, cellH)
            val totalW = cell * cols + gap * (cols - 1)
            val startX = (size.width - totalW) / 2f

            for (i in points.indices.take(cols * rows)) {
                val col = i / rows
                val row = i % rows
                val tokens = points[i].tokens
                val ratio = if (tokens <= 0L) 0f else (tokens.toFloat() / maxTokens.toFloat())
                val color = when {
                    tokens <= 0L -> emptyColor
                    ratio < 0.25f -> TallyCyan.copy(alpha = 0.30f)
                    ratio < 0.55f -> TallyCyan.copy(alpha = 0.58f)
                    ratio < 0.80f -> TallyCyan.copy(alpha = 0.85f)
                    else -> TallyIndigo
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(startX + col * (cell + gap), row * (cell + gap)),
                    size = Size(cell, cell),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                )
            }
        }
    }
}

@Composable
fun BreakdownRow(
    item: BreakdownItem,
    currency: CurrencyMode,
    cnyPerUsd: Double,
    modifier: Modifier = Modifier,
) {
    val dotColor = Color(item.accentHex)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val pctText = String.format("%.1f%%", item.pct * 100f)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!item.subtitle.isNullOrBlank()) {
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatters.formatTokens(item.tokens),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${Formatters.formatCost(item.costUsd, currency, cnyPerUsd)} · $pctText",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(trackColor),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(item.pct.coerceIn(0.02f, 1f))
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(dotColor),
            )
        }
    }
}

@Composable
fun TallyReceiptDialog(
    snapshot: UsageSnapshot,
    deviceLabel: String,
    currency: CurrencyMode,
    cnyPerUsd: Double,
    onDismiss: () -> Unit,
) {
    val printedAt = remember {
        LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
    }
    val paperBg = Color(0xFFFAF9F6)
    val inkPrimary = Color(0xFF14171F)
    val inkMuted = Color(0xFF6B7280)
    val divider = Color(0xFFD6D3CD)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = paperBg,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TallyBrandMark(size = 26.dp, withBackground = true)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Tally",
                            color = inkPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            fontFamily = FontFamily.Serif,
                        )
                    }
                    Text(
                        text = "USAGE RECEIPT",
                        color = inkMuted,
                        fontSize = 10.sp,
                        letterSpacing = 1.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }

                Spacer(Modifier.height(14.dp))
                ReceiptMetaRow("统计周期", snapshot.range.label, inkMuted, inkPrimary)
                ReceiptMetaRow("统计设备", deviceLabel, inkMuted, inkPrimary)
                ReceiptMetaRow("出单时间", printedAt, inkMuted, inkMuted)

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = divider)
                Spacer(Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    Text("工具", color = inkMuted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    Text("Token", color = inkMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.width(16.dp))
                    Text(currency.code, color = inkMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
                Spacer(Modifier.height(6.dp))

                snapshot.bySource.take(10).forEach { src ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = src.label,
                            color = inkPrimary,
                            fontSize = 13.sp,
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
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = Formatters.formatCost(src.costUsd, currency, cnyPerUsd),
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
                ReceiptMetaRow("输出 Token", Formatters.formatTokens(snapshot.outputTokens), inkMuted, inkPrimary)
                ReceiptMetaRow("缓存读取", Formatters.formatTokens(snapshot.cachedInputTokens), inkMuted, inkPrimary)
                ReceiptMetaRow("缓存写入", Formatters.formatTokens(snapshot.cacheCreationInputTokens), inkMuted, inkPrimary)

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = inkPrimary, thickness = 1.2.dp)
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text("总用量", color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = Formatters.formatTokens(snapshot.totalTokens),
                            color = inkPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                        Text(
                            text = "${Formatters.formatExactNumber(snapshot.totalTokens)} Token",
                            color = inkMuted,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text("预估费用", color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = Formatters.formatCost(snapshot.totalCostUsd, currency, cnyPerUsd),
                            color = inkPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                        val otherCurrency = if (currency == CurrencyMode.USD) CurrencyMode.CNY else CurrencyMode.USD
                        Text(
                            text = "≈ ${Formatters.formatCost(snapshot.totalCostUsd, otherCurrency, cnyPerUsd)}",
                            color = inkMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = divider)
                Spacer(Modifier.height(12.dp))

                // Decorative thermal receipt barcode
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp),
                ) {
                    val bars = listOf(2, 1, 3, 1, 2, 1, 3, 2, 1, 2, 3, 1, 2, 1, 3, 1, 2, 2, 1, 3, 1, 2, 1, 3, 2, 1)
                    val totalUnits = bars.sum() + bars.size
                    val unit = minOf(size.width / totalUnits, 4.dp.toPx())
                    var x = (size.width - totalUnits * unit) / 2f
                    for (w in bars) {
                        drawRect(
                            color = inkPrimary.copy(alpha = 0.85f),
                            topLeft = Offset(x, 0f),
                            size = Size(w * unit, size.height),
                        )
                        x += (w + 1.2f) * unit
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "TALLY · LOCAL FIRST",
                    color = inkMuted,
                    fontSize = 9.sp,
                    letterSpacing = 2.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )

                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("关闭", color = inkPrimary)
                }
            }
        }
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
        Text(label, color = labelColor, fontSize = 12.sp)
        Text(value, color = valueColor, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}
