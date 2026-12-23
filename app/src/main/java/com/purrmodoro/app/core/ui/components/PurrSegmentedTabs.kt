package com.purrmodoro.app.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme

@Composable
fun PurrSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    ledgeHeight: Dp = 3.dp,
    activeContainerColor: Color = PurrmodoroTheme.colors.primary
) {
    if (tabs.isEmpty()) return

    val colors = PurrmodoroTheme.colors
    val shape = PurrmodoroTheme.shapes.medium
    val tabCount = tabs.size

    Row(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val ledgePx = ledgeHeight.toPx().coerceAtLeast(0f)
                val faceHeight = (size.height - ledgePx).coerceAtLeast(0f)
                if (size.width <= 0f || faceHeight <= 0f) return@drawBehind

                val faceSize = Size(size.width, faceHeight)
                val faceOutline = shape.createOutline(faceSize, layoutDirection, this)

                if (ledgePx > 0f) {
                    translate(top = ledgePx) {
                        drawOutline(outline = faceOutline, color = colors.surfaceLedge)
                    }
                }

                val facePath = Path().apply { addOutline(faceOutline) }
                clipPath(facePath) {
                    drawRect(color = colors.surface, topLeft = Offset.Zero, size = faceSize)

                    val segmentWidth = size.width / tabCount.toFloat()
                    if (selectedIndex in 0 until tabCount) {
                        drawRect(
                            color = activeContainerColor,
                            topLeft = Offset(selectedIndex * segmentWidth, 0f),
                            size = Size(segmentWidth, faceHeight)
                        )
                    }

                    val dividerPx = 1.5.dp.toPx()
                    for (i in 1 until tabCount) {
                        val x = i * segmentWidth
                        drawLine(
                            color = colors.inkBorder,
                            start = Offset(x, 0f),
                            end = Offset(x, faceHeight),
                            strokeWidth = dividerPx
                        )
                    }
                }

                val strokePx = 2.dp.toPx()
                val insetWidth = (size.width - strokePx).coerceAtLeast(0f)
                val insetHeight = (faceHeight - strokePx).coerceAtLeast(0f)
                if (insetWidth > 0f && insetHeight > 0f) {
                    val borderOutline = shape.createOutline(
                        size = Size(insetWidth, insetHeight),
                        layoutDirection = layoutDirection,
                        density = this
                    )
                    translate(left = strokePx / 2f, top = strokePx / 2f) {
                        drawOutline(
                            outline = borderOutline,
                            color = colors.inkBorder,
                            style = Stroke(width = strokePx)
                        )
                    }
                }
            }
            .padding(bottom = ledgeHeight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .semantics { selected = isSelected }
                    .clickable(role = Role.Tab) { onSelect(index) }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = PurrmodoroTheme.typography.buttonLabel,
                    color = if (isSelected) colors.onPrimary else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PurrSegmentedTabsLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .background(PurrmodoroTheme.colors.background)
                .padding(16.dp)
        ) {
            PurrSegmentedTabs(
                tabs = listOf("CATDEX", "SHOP", "BAG"),
                selectedIndex = 0,
                onSelect = {}
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PurrSegmentedTabsDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(PurrmodoroTheme.colors.background)
                .padding(16.dp)
        ) {
            PurrSegmentedTabs(
                tabs = listOf("FOCUS", "BREAK"),
                selectedIndex = 1,
                onSelect = {}
            )
        }
    }
}
