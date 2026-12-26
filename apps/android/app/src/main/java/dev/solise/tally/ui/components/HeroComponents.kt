package dev.solise.tally.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.solise.tally.ui.theme.LocalTallyPalette

/** HeroUI-style elevated card with crisp 1dp hairline border and soft light-mode elevation. */
@Composable
fun HeroCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalTallyPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier.then(
            if (!palette.isDark) {
                Modifier.shadow(
                    elevation = 8.dp,
                    shape = shape,
                    ambientColor = Color(0x120F172A),
                    spotColor = Color(0x140F172A),
                )
            } else {
                Modifier
            },
        ),
        shape = shape,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

/** HeroUI-style segmented pill bar with a spring-animated sliding active indicator. */
@Composable
fun <T> HeroSegmentedControl(
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 38.dp,
) {
    val palette = LocalTallyPalette.current
    val selectedIndex = items.indexOf(selected).coerceAtLeast(0)
    val trackShape = RoundedCornerShape(999.dp)
    val pillShape = RoundedCornerShape(999.dp)
    val pad = 3.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(trackShape)
            .background(palette.surfaceSecondary)
            .border(1.dp, palette.borderSubtle, trackShape)
            .padding(pad),
    ) {
        val count = items.size.coerceAtLeast(1)
        val segWidth = maxWidth / count
        val indicatorOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "segmentOffset",
        )

        // Sliding active pill
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segWidth)
                .fillMaxHeight()
                .then(
                    if (!palette.isDark) {
                        Modifier.shadow(
                            elevation = 3.dp,
                            shape = pillShape,
                            ambientColor = Color(0x180F172A),
                            spotColor = Color(0x1A0F172A),
                        )
                    } else {
                        Modifier
                    },
                )
                .clip(pillShape)
                .background(if (palette.isDark) Color(0xFF283042) else Color.White)
                .border(
                    width = 0.75.dp,
                    color = if (palette.isDark) Color(0x26FFFFFF) else palette.border,
                    shape = pillShape,
                ),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            items.forEach { item ->
                val isSelected = item == selected
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) palette.textPrimary else palette.textMuted,
                    label = "segmentTextColor",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(pillShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelect(item) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = labelOf(item),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Compact circular/pill chrome action button matching Windows FilterChromeActions. */
@Composable
fun HeroChromeIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalTallyPalette.current
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(palette.surface)
            .border(1.dp, palette.border, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) palette.textSecondary else palette.textMuted.copy(alpha = 0.4f),
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
fun HeroChromePill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
        )
    }
}

data class FloatingNavTab(
    val id: Int,
    val label: String,
    val icon: ImageVector,
)

/**
 * Floating frosted-glass capsule bottom navigation bar powered by Chris Banes' Haze.
 * Content scrolls underneath via `hazeSource(hazeState)` for live GPU backdrop blur.
 */
@Composable
fun FloatingGlassNavBar(
    tabs: List<FloatingNavTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    val dockShape = RoundedCornerShape(32.dp)
    val pillShape = RoundedCornerShape(26.dp)

    val hazeStyle = remember(palette.isDark) {
        HazeStyle(
            backgroundColor = palette.canvas,
            tint = HazeTint(
                color = if (palette.isDark) {
                    Color(0xB8141923)
                } else {
                    Color(0xC4FFFFFF)
                },
            ),
            blurRadius = 26.dp,
            noiseFactor = if (palette.isDark) 0.04f else 0.02f,
        )
    }

    val rimBrush = remember(palette.isDark) {
        Brush.verticalGradient(
            colors = listOf(palette.glassRimTop, palette.glassRimBottom),
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .shadow(
                    elevation = if (palette.isDark) 18.dp else 14.dp,
                    shape = dockShape,
                    ambientColor = Color(0x38000000),
                    spotColor = Color(0x40000000),
                )
                .clip(dockShape)
                .hazeEffect(state = hazeState, style = hazeStyle)
                .border(width = 1.dp, brush = rimBrush, shape = dockShape)
                .padding(5.dp),
        ) {
            val count = tabs.size.coerceAtLeast(1)
            val tabWidth = maxWidth / count
            val pillOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex.coerceIn(0, count - 1),
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = 420f,
                ),
                label = "dockPillOffset",
            )

            // Active luminous sliding capsule
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .then(
                        if (!palette.isDark) {
                            Modifier.shadow(
                                elevation = 4.dp,
                                shape = pillShape,
                                ambientColor = Color(0x1A0F172A),
                                spotColor = Color(0x200F172A),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .clip(pillShape)
                    .background(palette.glassPillActive)
                    .border(0.75.dp, palette.glassPillBorder, pillShape),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEachIndexed { idx, tab ->
                    val active = idx == selectedIndex
                    val fgColor by animateColorAsState(
                        targetValue = when {
                            active && palette.isDark -> Color.White
                            active && !palette.isDark -> palette.accent
                            else -> palette.textMuted
                        },
                        label = "dockTabColor",
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(pillShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onSelect(idx) },
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = fgColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = fgColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
