package dev.solise.tally.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.solise.tally.TallyUiState
import dev.solise.tally.data.Formatters
import dev.solise.tally.data.TimeRange
import dev.solise.tally.data.ToolCatalog
import dev.solise.tally.ui.components.ActivityHeatmap
import dev.solise.tally.ui.components.DailyTrendChart
import dev.solise.tally.ui.components.HeroCard
import dev.solise.tally.ui.components.HeroSegmentedControl
import dev.solise.tally.ui.components.MetricSparkline
import dev.solise.tally.ui.components.ProjectUsagePanel
import dev.solise.tally.ui.components.ProviderBrandIcon
import dev.solise.tally.ui.components.SubscriptionQuotaSection
import dev.solise.tally.ui.components.TokenCompositionPanel
import dev.solise.tally.ui.components.TokenUsageTrendCard
import dev.solise.tally.ui.components.UsageDistributionCard
import dev.solise.tally.ui.theme.LocalTallyPalette
import java.time.LocalDate
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    uiState: TallyUiState,
    onSelectRange: (TimeRange) -> Unit,
    onSelectDate: (LocalDate?) -> Unit,
    onSelectDevice: (String?) -> Unit,
    onToggleSource: (String) -> Unit,
    onClearSources: () -> Unit,
    onSelectProject: (String?) -> Unit,
    onToggleHideProjectNames: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onGoSettings: () -> Unit,
    onGoBreakdown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    val snap = uiState.snapshot
    val currency = uiState.settings.currency
    val rate = uiState.settings.cnyPerUsd
    val devices = uiState.syncState.devices.values.sortedByDescending { it.updatedAt.orEmpty() }
    val visibleSubscriptions = remember(uiState.subscriptions, uiState.settings.hiddenSubChannels) {
        val hidden = uiState.settings.hiddenSubChannels
        uiState.subscriptions.filterNot { ch ->
            val baseId = ch.channelId.substringBefore("-#").lowercase()
            baseId in hidden || ch.channelId.lowercase() in hidden
        }
    }

    // Cross-filter tool & model distribution when a project is selected (exact Windows DashboardPage behavior!)
    val selectedProjectObj = remember(uiState.selectedProject, snap.projectItems) {
        uiState.selectedProject?.let { key -> snap.projectItems.firstOrNull { it.project == key } }
    }
    val distributionTools = selectedProjectObj?.bySource ?: snap.bySource
    val distributionModels = selectedProjectObj?.byModel ?: snap.byModel

    if (!uiState.settings.isConfigured && snap.totalTokens == 0L) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .padding(bottom = 100.dp),
            contentAlignment = Alignment.Center,
        ) {
            HeroCard(contentPadding = 24.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(palette.accentContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "尚未配置 WebDAV 同步",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "填写你在电脑端 Tally 使用的同一个 WebDAV 服务器与账号，即可随时在手机查看多机用量、缓存命中、订阅剩余额度与小票。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = onGoSettings,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    ) {
                        Text("去配置 WebDAV", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        return
    }

    val sparkCost = remember(snap.trendPoints) { snap.trendPoints.map { it.costUsd } }
    val sparkTokens = remember(snap.trendPoints) { snap.trendPoints.map { it.tokens.toDouble() } }
    val sparkInput = remember(snap.trendPoints) {
        snap.trendPoints.map { (it.inputTokens + it.cachedInputTokens + it.otherTokens).toDouble() }
    }
    val sparkOutput = remember(snap.trendPoints) { snap.trendPoints.map { it.outputTokens.toDouble() } }

    PullToRefreshBox(
        isRefreshing = uiState.syncing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // HeroUI Segmented Pill Time Selector
            item {
                HeroSegmentedControl(
                    items = TimeRange.entries,
                    selected = uiState.selectedRange,
                    labelOf = { it.label },
                    onSelect = onSelectRange,
                )
            }

            // Single-day drill-down banner when a heatmap day is selected
            if (uiState.selectedDate != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.accentContainer)
                            .border(1.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "单日下钻：${uiState.selectedDate}（24 小时分时）",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accentSoft,
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onSelectDate(null) }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "清除单日筛选",
                                tint = palette.accentSoft,
                                modifier = Modifier.size(14.dp),
                            )
                            Text("返回", style = MaterialTheme.typography.labelSmall, color = palette.accentSoft)
                        }
                    }
                }
            }

            // Device + Multi-Select Tool Filter Strip (with real ProviderBrandIcon!)
            if (devices.size > 1 || snap.availableSources.size > 1) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (devices.size > 1) {
                            FilterPillChip(
                                label = "全部设备 (${devices.size})",
                                selected = uiState.selectedDeviceId == null,
                                providerKey = null,
                                dotColor = null,
                                onClick = { onSelectDevice(null) },
                            )
                            devices.forEach { dev ->
                                FilterPillChip(
                                    label = dev.deviceName,
                                    selected = uiState.selectedDeviceId == dev.deviceId,
                                    providerKey = null,
                                    dotColor = palette.positive,
                                    onClick = { onSelectDevice(dev.deviceId) },
                                )
                            }
                        }
                        if (snap.availableSources.size > 1) {
                            val selectedCount = uiState.selectedSources.size
                            FilterPillChip(
                                label = if (selectedCount > 0) "全部工具 (已选$selectedCount)" else "全部工具",
                                selected = selectedCount == 0,
                                providerKey = null,
                                dotColor = null,
                                onClick = onClearSources,
                            )
                            snap.availableSources.forEach { src ->
                                FilterPillChip(
                                    label = ToolCatalog.displayName(src),
                                    selected = src in uiState.selectedSources,
                                    providerKey = src,
                                    dotColor = null,
                                    onClick = { onToggleSource(src) },
                                )
                            }
                        }
                    }
                }
            }

            // 2x2 HeroUI Metric Cards with live Mini Sparklines & delta pills (exact Windows DashboardOverviewCard parity)
            item {
                val totalInput = snap.inputTokens + snap.cachedInputTokens + snap.cacheCreationInputTokens
                val totalOutput = snap.outputTokens + snap.reasoningOutputTokens
                val costCaption = Formatters.formatCostCaption(snap.totalCostUsd, currency, rate)
                val requestCaption = when {
                    snap.requestCount > 0L -> "共 ${Formatters.formatExactNumber(snap.requestCount)} 次请求"
                    snap.conversationCount > 0L -> "${Formatters.formatExactNumber(snap.conversationCount)} 次会话"
                    else -> "${snap.activeDays} 天活跃"
                }
                val cacheCaption = snap.cacheHitRate?.let {
                    "缓存命中率 ${String.format("%.1f%%", it * 100f)}"
                } ?: "缓存读 ${Formatters.formatTokens(snap.cachedInputTokens)}"
                val outputCaption = if (snap.reasoningOutputTokens > 0L) {
                    "含推理 ${Formatters.formatTokens(snap.reasoningOutputTokens)}"
                } else {
                    "缓存写 ${Formatters.formatTokens(snap.cacheCreationInputTokens)}"
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricGridCard(
                            label = "预估费用",
                            value = Formatters.formatCostPrimary(snap.totalCostUsd, currency, rate),
                            subText = costCaption,
                            deltaLabel = snap.costChangePct?.takeIf { it.isFinite() }?.let {
                                String.format("%s%.1f%%", if (it >= 0f) "↑" else "↓", abs(it))
                            },
                            deltaPositive = (snap.costChangePct ?: 0f) >= 0f,
                            sparkValues = sparkCost,
                            sparkColor = if ((snap.costChangePct ?: 0f) >= 0f) Color(0xFF4FBD91) else Color(0xFFE45B55),
                            modifier = Modifier.weight(1f),
                        )
                        MetricGridCard(
                            label = "总 Token",
                            value = Formatters.formatTokens(snap.totalTokens),
                            subText = requestCaption,
                            deltaLabel = snap.tokensChangePct?.takeIf { it.isFinite() }?.let {
                                String.format("%s%.1f%%", if (it >= 0f) "↑" else "↓", abs(it))
                            },
                            deltaPositive = (snap.tokensChangePct ?: 0f) >= 0f,
                            sparkValues = sparkTokens,
                            sparkColor = if ((snap.tokensChangePct ?: 0f) >= 0f) Color(0xFF4FBD91) else Color(0xFFE45B55),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricGridCard(
                            label = "输入 Token",
                            value = Formatters.formatTokens(totalInput),
                            subText = cacheCaption,
                            deltaLabel = snap.inputChangeTokens?.let {
                                "${if (it >= 0L) "↑" else "↓"}${Formatters.formatTokens(abs(it))}"
                            },
                            deltaPositive = (snap.inputChangeTokens ?: 0L) >= 0L,
                            sparkValues = sparkInput,
                            sparkColor = if ((snap.inputChangeTokens ?: 0L) >= 0L) Color(0xFF4FBD91) else Color(0xFFE45B55),
                            modifier = Modifier.weight(1f),
                        )
                        MetricGridCard(
                            label = "输出 Token",
                            value = Formatters.formatTokens(totalOutput),
                            subText = outputCaption,
                            deltaLabel = snap.outputChangeTokens?.let {
                                "${if (it >= 0L) "↑" else "↓"}${Formatters.formatTokens(abs(it))}"
                            },
                            deltaPositive = (snap.outputChangeTokens ?: 0L) >= 0L,
                            sparkValues = sparkOutput,
                            sparkColor = if ((snap.outputChangeTokens ?: 0L) >= 0L) Color(0xFF4FBD91) else Color(0xFFE45B55),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Synced Desktop Subscription Quota & Balance Cards (right below 4 metrics, exact Windows order!)
            if (visibleSubscriptions.isNotEmpty()) {
                item {
                    SubscriptionQuotaSection(channels = visibleSubscriptions)
                }
            }

            // Full-Year 52-Week Activity Heatmap Card (exact Windows order!)
            item {
                HeroCard {
                    ActivityHeatmap(
                        points = snap.heatmapPoints,
                        selectedDate = uiState.selectedDate,
                        currency = currency,
                        cnyPerUsd = rate,
                        onSelectDate = { date -> onSelectDate(date) },
                    )
                }
            }

            // Chart #1: Token Usage Curve Area Chart ("全部" single curve / "详细" 4 curves — exact Windows TokenUsageTrendCard!)
            item {
                HeroCard {
                    TokenUsageTrendCard(
                        title = if (snap.isHourly) {
                            if (snap.selectedDate != null) "当日 Token 用量" else "今日 Token 用量"
                        } else {
                            "Token 用量"
                        },
                        points = snap.trendPoints,
                        currency = currency,
                        cnyPerUsd = rate,
                    )
                }
            }

            // Chart #2: Daily Usage Stacked Bar (Token) & Smooth Area (Cost) Chart (exact Windows DailyUsageTrendCard!)
            item {
                HeroCard {
                    DailyTrendChart(
                        title = if (snap.isHourly) {
                            if (snap.selectedDate != null) "当日趋势" else "今日趋势"
                        } else {
                            "每日趋势"
                        },
                        points = snap.trendPoints,
                        currency = currency,
                        cnyPerUsd = rate,
                    )
                }
            }

            // Token Composition & Cache Hit Rate Panel
            item {
                HeroCard {
                    TokenCompositionPanel(snapshot = snap)
                }
            }

            // Interactive Project Distribution Panel (exact Windows ProjectUsagePanel with click cross-filtering!)
            if (snap.projectItems.isNotEmpty()) {
                item {
                    HeroCard {
                        ProjectUsagePanel(
                            projects = snap.projectItems,
                            selectedProject = uiState.selectedProject,
                            hideNames = uiState.settings.hideProjectNames,
                            currency = currency,
                            cnyPerUsd = rate,
                            onSelectProject = onSelectProject,
                            onToggleHideNames = onToggleHideProjectNames,
                        )
                    }
                }
            }

            // Tool Distribution Card (cross-filtered by selectedProject when active!)
            item {
                HeroCard {
                    UsageDistributionCard(
                        title = "工具分布",
                        categoryLabel = "工具",
                        items = distributionTools,
                        currency = currency,
                        cnyPerUsd = rate,
                        showBrandIcons = true,
                        onViewAll = onGoBreakdown,
                    )
                }
            }

            // Model Distribution Card (cross-filtered by selectedProject when active!)
            if (distributionModels.isNotEmpty()) {
                item {
                    HeroCard {
                        UsageDistributionCard(
                            title = "模型分布",
                            categoryLabel = "模型",
                            items = distributionModels,
                            currency = currency,
                            cnyPerUsd = rate,
                            showBrandIcons = false,
                            onViewAll = onGoBreakdown,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricGridCard(
    label: String,
    value: String,
    subText: String?,
    deltaLabel: String?,
    deltaPositive: Boolean,
    sparkValues: List<Double>,
    sparkColor: Color,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    HeroCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        contentPadding = 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted,
                maxLines = 1,
            )
            if (!deltaLabel.isNullOrBlank()) {
                val bg = if (deltaPositive) palette.positiveBg else palette.negativeBg
                val fg = if (deltaPositive) palette.positive else palette.negative
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(bg)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = deltaLabel,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        color = fg,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    fontSize = 19.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = (-0.5).sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                )
                if (!subText.isNullOrBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = subText,
                        fontSize = 10.5.sp,
                        color = palette.textMuted,
                        maxLines = 1,
                    )
                }
            }
            if (sparkValues.size >= 2) {
                Spacer(Modifier.width(6.dp))
                MetricSparkline(
                    values = sparkValues,
                    strokeColor = sparkColor,
                    modifier = Modifier
                        .width(42.dp)
                        .height(24.dp),
                )
            }
        }
    }
}

@Composable
private fun FilterPillChip(
    label: String,
    selected: Boolean,
    providerKey: String?,
    dotColor: Color?,
    onClick: () -> Unit,
) {
    val palette = LocalTallyPalette.current
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) palette.accentContainer else palette.surface)
            .border(
                width = 1.dp,
                color = if (selected) palette.accent.copy(alpha = 0.55f) else palette.border,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (providerKey != null) {
            ProviderBrandIcon(provider = providerKey, size = 14.dp)
        } else if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) palette.accentSoft else palette.textSecondary,
        )
    }
}
