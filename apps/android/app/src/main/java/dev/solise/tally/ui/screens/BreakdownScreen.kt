package dev.solise.tally.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.solise.tally.TallyUiState
import dev.solise.tally.ui.components.BreakdownRow

private enum class BreakdownTab(val label: String) {
    TOOLS("工具"),
    MODELS("模型"),
    PROJECTS("项目"),
}

private enum class SortBy(val label: String) {
    TOKENS("按 Token"),
    COST("按费用"),
}

@Composable
fun BreakdownScreen(
    uiState: TallyUiState,
    onOpenReceipt: () -> Unit,
    modifier: Modifier = Modifier,
) {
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BreakdownTab.entries.forEach { entry ->
                    FilterChip(
                        selected = tab == entry,
                        onClick = { tab = entry },
                        label = { Text(entry.label) },
                    )
                }
            }
            FilledTonalButton(
                onClick = onOpenReceipt,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("小票", style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${snap.range.label} · 共 ${sorted.size} 项",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SortBy.entries.forEach { s ->
                    FilterChip(
                        selected = sortBy == s,
                        onClick = { sortBy = s },
                        label = { Text(s.label, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (sorted.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "当前范围暂无${tab.label}明细",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(sorted, key = { it.key }) { item ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        BreakdownRow(
                            item = item,
                            currency = uiState.settings.currency,
                            cnyPerUsd = uiState.settings.cnyPerUsd,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }
        }
    }
}
