package dev.solise.tally.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.solise.tally.data.CurrencyMode
import dev.solise.tally.data.Formatters
import dev.solise.tally.data.ProjectUsageItem
import dev.solise.tally.ui.theme.LocalTallyPalette

private const val MAX_PREVIEW_PROJECTS = 6

/**
 * Windows ProjectUsagePanel 1:1 parity:
 * - Folder cards with stacked model composition bar
 * - Unknown project toggle + Hide project names privacy toggle
 * - Click any project card to cross-filter Tool & Model distribution below
 * - Expandable "查看全部 (N)" button when > 6 projects
 */
@Composable
fun ProjectUsagePanel(
    projects: List<ProjectUsageItem>,
    selectedProject: String?,
    hideNames: Boolean,
    currency: CurrencyMode,
    cnyPerUsd: Double,
    onSelectProject: (String?) -> Unit,
    onToggleHideNames: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    var showUnknown by remember { mutableStateOf(false) }
    var showAll by remember { mutableStateOf(false) }

    val hasUnknown = remember(projects) { projects.any { it.isUnknown } }
    val filtered = remember(projects, showUnknown) {
        if (showUnknown) projects else projects.filterNot { it.isUnknown }
    }
    val viewTotal = remember(filtered) { filtered.sumOf { it.tokens }.coerceAtLeast(1L) }
    val visibleProjects = remember(filtered, showAll) {
        if (showAll || filtered.size <= MAX_PREVIEW_PROJECTS) filtered else filtered.take(MAX_PREVIEW_PROJECTS)
    }

    val selectedLabel = remember(selectedProject, filtered, hideNames) {
        if (selectedProject == null) {
            null
        } else {
            val idx = filtered.indexOfFirst { it.project == selectedProject }
            if (idx < 0) null else displayProjectLabel(filtered[idx], idx, hideNames)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "项目分布",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasUnknown) {
                    CompactToggleChip(
                        label = "未知项目",
                        checked = showUnknown,
                        onToggle = { showUnknown = !showUnknown },
                    )
                }
                CompactToggleChip(
                    label = "隐藏项目名",
                    checked = hideNames,
                    onToggle = { onToggleHideNames(!hideNames) },
                )
            }
        }

        if (selectedLabel != null) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.accentContainer)
                    .border(0.75.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .clickable { onSelectProject(null) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "当前项目：$selectedLabel（已联动下方工具与模型分布）",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.accentSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "清除项目筛选",
                    tint = palette.accentSoft,
                    modifier = Modifier.size(13.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (projects.isEmpty()) {
            Text(
                text = "暂无项目用量",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted,
                modifier = Modifier.padding(vertical = 10.dp),
            )
            return
        }

        if (filtered.isEmpty()) {
            Text(
                text = "当前仅有未知项目，可开启右上角「未知项目」查看",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted,
                modifier = Modifier.padding(vertical = 10.dp),
            )
            return
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            visibleProjects.forEachIndexed { idx, item ->
                val isSelected = selectedProject == item.project
                val label = displayProjectLabel(item, idx, hideNames)
                val pct = (item.tokens.toFloat() / viewTotal.toFloat()) * 100f

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) palette.accentContainer.copy(alpha = 0.7f)
                            else palette.surfaceSecondary.copy(alpha = 0.65f),
                        )
                        .border(
                            width = if (isSelected) 1.2.dp else 0.75.dp,
                            color = if (isSelected) palette.accent else palette.borderSubtle,
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable { onSelectProject(item.project) }
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BlueFolderMark(modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = String.format("%.1f%%", pct),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                                color = if (isSelected) palette.accentSoft else palette.textPrimary,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${Formatters.formatTokens(item.tokens)} · ${Formatters.formatCostCompact(item.costUsd, currency, cnyPerUsd)} · ${item.modelCount} 模型",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.topModels.isNotEmpty() && item.tokens > 0L) {
                            Spacer(Modifier.height(6.dp))
                            val mTotal = item.topModels.sumOf { it.tokens }.coerceAtLeast(1L)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(palette.surface),
                                horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                            ) {
                                item.topModels.forEach { slice ->
                                    val w = (slice.tokens.toFloat() / mTotal.toFloat()).coerceAtLeast(0.03f)
                                    Box(
                                        modifier = Modifier
                                            .weight(w)
                                            .fillMaxHeight()
                                            .background(Color(slice.accentHex)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (filtered.size > MAX_PREVIEW_PROJECTS) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceSecondary)
                    .clickable { showAll = !showAll }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (showAll) "收起项目列表" else "查看全部（${filtered.size}）",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.accentSoft,
                )
            }
        }
    }
}

private fun displayProjectLabel(item: ProjectUsageItem, index: Int, hideNames: Boolean): String {
    if (!hideNames || item.isUnknown) return item.label
    return "项目 ${index + 1}"
}

@Composable
private fun CompactToggleChip(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val palette = LocalTallyPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (checked) palette.accentContainer else palette.surfaceSecondary)
            .border(
                width = 0.75.dp,
                color = if (checked) palette.accent.copy(alpha = 0.55f) else palette.border,
                shape = RoundedCornerShape(999.dp),
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
            color = if (checked) palette.accentSoft else palette.textMuted,
        )
    }
}

/** Matches Windows ProjectUsagePanel FolderMark (#00A1FF back + #3CC7FF front). */
@Composable
private fun BlueFolderMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Back tab
        drawRoundRect(
            color = Color(0xFF00A1FF),
            topLeft = Offset(w * 0.12f, h * 0.14f),
            size = Size(w * 0.36f, h * 0.22f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
        )
        drawRoundRect(
            color = Color(0xFF00A1FF),
            topLeft = Offset(w * 0.12f, h * 0.24f),
            size = Size(w * 0.76f, h * 0.30f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
        )
        // Front cover
        drawRoundRect(
            color = Color(0xFF3CC7FF),
            topLeft = Offset(w * 0.08f, h * 0.36f),
            size = Size(w * 0.84f, h * 0.50f),
            cornerRadius = CornerRadius(w * 0.13f, w * 0.13f),
        )
    }
}
