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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.solise.tally.TallyUiState
import dev.solise.tally.data.Formatters
import dev.solise.tally.data.PricingCatalogItem
import dev.solise.tally.ui.components.HeroCard
import dev.solise.tally.ui.components.ProviderBrandIcon
import dev.solise.tally.ui.theme.LocalTallyPalette

private enum class PricingSort(val label: String) {
    INPUT_DESC("输入 高→低"),
    INPUT_ASC("输入 低→高"),
    CACHE_DESC("缓存 高→低"),
    NAME_ASC("名称 A→Z"),
}

/**
 * Windows PricingPage 1:1 mobile parity:
 * Fuzzy search + Provider filter with brand icons + Sort selector + per-million Token pricing cards.
 */
@Composable
fun PricingScreen(
    uiState: TallyUiState,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    var query by remember { mutableStateOf("") }
    var selectedProvider by remember { mutableStateOf<String?>(null) }
    var sort by remember { mutableStateOf(PricingSort.INPUT_DESC) }

    val catalog = uiState.pricingCatalog
    val currency = uiState.settings.currency
    val rate = uiState.settings.cnyPerUsd

    val providers = remember(catalog) {
        catalog
            .distinctBy { it.providerKey }
            .map { it.providerKey to it.providerLabel }
            .sortedBy { it.second }
    }

    val filtered = remember(catalog, query, selectedProvider, sort) {
        val q = query.trim().lowercase()
        val base = catalog.filter { item ->
            val matchProv = selectedProvider == null || item.providerKey == selectedProvider
            val matchQuery = q.isEmpty() ||
                item.model.lowercase().contains(q) ||
                item.displayName.lowercase().contains(q) ||
                item.providerLabel.lowercase().contains(q)
            matchProv && matchQuery
        }
        when (sort) {
            PricingSort.INPUT_DESC -> base.sortedByDescending { it.input }
            PricingSort.INPUT_ASC -> base.sortedBy { it.input }
            PricingSort.CACHE_DESC -> base.sortedByDescending { it.cacheRead }
            PricingSort.NAME_ASC -> base.sortedBy { it.displayName.lowercase() }
        }
    }

    val fieldShape = RoundedCornerShape(14.dp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.border,
        focusedContainerColor = palette.surface,
        unfocusedContainerColor = palette.surface,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("模糊查询模型或供应商", color = palette.textMuted, fontSize = 13.sp) },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "清除", tint = palette.textMuted, modifier = Modifier.size(16.dp))
                    }
                }
            } else {
                null
            },
            singleLine = true,
            shape = fieldShape,
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))

        // Provider filter strip with official brand icons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            PricingFilterPill(
                label = "全部供应商",
                providerKey = null,
                selected = selectedProvider == null,
                onClick = { selectedProvider = null },
            )
            providers.forEach { (key, label) ->
                PricingFilterPill(
                    label = label,
                    providerKey = key,
                    selected = selectedProvider == key,
                    onClick = { selectedProvider = if (selectedProvider == key) null else key },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Count & Sort row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "共 ${filtered.size} 个模型 · 单价 / 1M Tokens",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
            )
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.surfaceSecondary)
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                PricingSort.entries.forEach { s ->
                    val on = s == sort
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (on) palette.surface else Color.Transparent)
                            .clickable { sort = s }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = s.label,
                            fontSize = 10.5.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (on) palette.textPrimary else palette.textMuted,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 108.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "没有匹配的模型，请尝试其他关键词",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(9.dp),
                contentPadding = PaddingValues(bottom = 108.dp),
            ) {
                items(filtered, key = { it.model }) { item ->
                    PricingModelCard(item = item, currency = currency, cnyPerUsd = rate)
                }
            }
        }
    }
}

@Composable
private fun PricingModelCard(
    item: PricingCatalogItem,
    currency: dev.solise.tally.data.CurrencyMode,
    cnyPerUsd: Double,
) {
    val palette = LocalTallyPalette.current
    HeroCard(cornerRadius = 16.dp, contentPadding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceSecondary)
                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                ProviderBrandIcon(provider = item.providerKey, size = 18.dp)
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.model.contains('/')) {
                    Text(
                        text = item.model,
                        fontSize = 11.sp,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        HorizontalDivider(color = palette.borderSubtle)
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RateCell("输入", Formatters.formatRatePerMillion(item.input, currency, cnyPerUsd), Modifier.weight(1f))
                RateCell("输出", Formatters.formatRatePerMillion(item.output, currency, cnyPerUsd), Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RateCell("缓存读", Formatters.formatRatePerMillion(item.cacheRead, currency, cnyPerUsd), Modifier.weight(1f))
                RateCell("缓存写", Formatters.formatRatePerMillion(item.cacheWrite, currency, cnyPerUsd), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RateCell(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalTallyPalette.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, fontSize = 11.5.sp, color = palette.textMuted)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                color = palette.textPrimary,
            )
            if (value != "-") {
                Text(text = "/M", fontSize = 10.sp, color = palette.textMuted)
            }
        }
    }
}

@Composable
private fun PricingFilterPill(
    label: String,
    providerKey: String?,
    selected: Boolean,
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
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (providerKey != null) {
            ProviderBrandIcon(provider = providerKey, size = 14.dp)
        }
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) palette.accentSoft else palette.textSecondary,
        )
    }
}
