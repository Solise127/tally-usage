package dev.solise.tally.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.solise.tally.TallyUiState
import dev.solise.tally.data.CurrencyMode
import dev.solise.tally.data.Formatters
import dev.solise.tally.data.TimeRange
import dev.solise.tally.ui.components.ActivityHeatmap
import dev.solise.tally.ui.components.BreakdownRow
import dev.solise.tally.ui.components.DailyTrendChart
import dev.solise.tally.ui.theme.TallyCyan
import dev.solise.tally.ui.theme.TallyEmerald

@Composable
fun OverviewScreen(
    uiState: TallyUiState,
    onSelectRange: (TimeRange) -> Unit,
    onSelectDevice: (String?) -> Unit,
    onGoSettings: () -> Unit,
    onGoBreakdown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snap = uiState.snapshot
    val currency = uiState.settings.currency
    val rate = uiState.settings.cnyPerUsd
    val devices = uiState.syncState.devices.values.sortedByDescending { it.updatedAt.orEmpty() }

    if (!uiState.settings.isConfigured && snap.totalTokens == 0L) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "尚未配置 WebDAV 同步",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "填写你在电脑端 Tally 使用的同一个 WebDAV 服务器地址与账号，即可随时在手机上查看多机 AI Token 用量与费用明细。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = onGoSettings) {
                        Text("去配置 WebDAV")
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Time range filter row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TimeRange.entries.forEach { range ->
                    FilterChip(
                        selected = uiState.selectedRange == range,
                        onClick = { onSelectRange(range) },
                        label = { Text(range.label) },
                    )
                }
            }
        }

        // Device filter row (only when >= 1 synced devices exist)
        if (devices.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = uiState.selectedDeviceId == null,
                        onClick = { onSelectDevice(null) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Computer, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("全部设备 (${devices.size})") },
                    )
                    devices.forEach { dev ->
                        FilterChip(
                            selected = uiState.selectedDeviceId == dev.deviceId,
                            onClick = { onSelectDevice(dev.deviceId) },
                            label = { Text(dev.deviceName) },
                        )
                    }
                }
            }
        }

        // Hero metric cards (Tokens + Cost)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricHeroCard(
                    title = "总 Token",
                    value = Formatters.formatTokens(snap.totalTokens),
                    subtitle = "${snap.activeDays} 天活跃",
                    accent = TallyCyan,
                    modifier = Modifier.weight(1f),
                )
                val otherCurrency = if (currency == CurrencyMode.USD) CurrencyMode.CNY else CurrencyMode.USD
                MetricHeroCard(
                    title = "预估费用",
                    value = Formatters.formatCost(snap.totalCostUsd, currency, rate),
                    subtitle = "≈ ${Formatters.formatCost(snap.totalCostUsd, otherCurrency, rate)}",
                    accent = TallyEmerald,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Token composition strip + cache hit rate
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MiniStat("输入", Formatters.formatTokens(snap.inputTokens))
                        MiniStat("输出", Formatters.formatTokens(snap.outputTokens + snap.reasoningOutputTokens))
                        MiniStat("缓存读", Formatters.formatTokens(snap.cachedInputTokens))
                        MiniStat("缓存写", Formatters.formatTokens(snap.cacheCreationInputTokens))
                    }
                    if (snap.cacheHitRate != null) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "缓存命中率",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = String.format("%.1f%%", snap.cacheHitRate * 100f),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(snap.cacheHitRate.coerceIn(0.02f, 1f))
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(TallyCyan),
                            )
                        }
                    }
                }
            }
        }

        // Daily trend bar chart
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                DailyTrendChart(
                    points = snap.dailyPoints,
                    currency = currency,
                    cnyPerUsd = rate,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        // 12-week heatmap
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                ActivityHeatmap(
                    points = snap.heatmapPoints,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        // Top tools preview
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("工具分布", style = MaterialTheme.typography.titleSmall)
                        if (snap.bySource.isNotEmpty()) {
                            TextButton(onClick = onGoBreakdown) {
                                Text("查看全部")
                            }
                        }
                    }
                    if (snap.bySource.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "当前时间范围内暂无用量记录",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            snap.bySource.take(5).forEach { item ->
                                BreakdownRow(item = item, currency = currency, cnyPerUsd = rate)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun MetricHeroCard(
    title: String,
    value: String,
    subtitle: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
