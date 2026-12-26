package dev.solise.tally.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.solise.tally.TallyUiState
import dev.solise.tally.ui.components.BreakdownRow
import dev.solise.tally.ui.components.HeroCard
import dev.solise.tally.ui.components.HeroChromeIconButton
import dev.solise.tally.ui.components.HeroSegmentedControl
import dev.solise.tally.ui.theme.LocalTallyPalette

private enum class BreakdownTab(val label: String) {
    TOOLS("工具"),
    MODELS("模型"),
    PROJECTS("项目"),
}

private enum class SortBy(val label: String) {
    TOKENS("按 Token"),
    COST("按费用"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BreakdownScreen(
    uiState: TallyUiState,
    onRefresh: () -> Unit,
    onOpenReceipt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    var tab by remember { mutableStateOf(BreakdownTab.TOOLS) }
    var sortBy by remember { mutableStateOf(SortBy.TOKENS) }
    val snap = uiState.snapshot

    val rawList = when (tab) {
        BreakdownTab.TOOLS -> snap.bySource
        BreakdownTab.MODELS -> snap.byModel
        BreakdownTab.PROJECTS -> snap.byProject
    }
    val sorted = remember(rawList, sortBy) {
        when (sortBy) {
            SortBy.TOKENS -> rawList.sortedByDescending { it.tokens }
            SortBy.COST -> rawList.sortedByDescending { it.costUsd }
        }
    }
    val periodLabel = snap.selectedDate?.toString() ?: snap.range.label

    PullToRefreshBox(
        isRefreshing = uiState.syncing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeroSegmentedControl(
                    items = BreakdownTab.entries,
                    selected = tab,
                    labelOf = { it.label },
                    onSelect = { tab = it },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                HeroChromeIconButton(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    contentDescription = "打开 Tally 小票",
                    onClick = onOpenReceipt,
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$periodLabel · 共 ${sorted.size} 项",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.surfaceSecondary)
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    SortBy.entries.forEach { s ->
                        val on = s == sortBy
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (on) palette.surface else Color.Transparent)
                                .clickable { sortBy = s }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = s.label,
                                fontSize = 11.sp,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (on) palette.textPrimary else palette.textMuted,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (sorted.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 108.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "当前范围暂无${tab.label}明细",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 108.dp),
                ) {
                    items(sorted, key = { it.key }) { item ->
                        HeroCard(
                            cornerRadius = 16.dp,
                            contentPadding = 14.dp,
                        ) {
                            BreakdownRow(
                                item = item,
                                currency = uiState.settings.currency,
                                cnyPerUsd = uiState.settings.cnyPerUsd,
                            )
                        }
                    }
                }
            }
        }
    }
}
