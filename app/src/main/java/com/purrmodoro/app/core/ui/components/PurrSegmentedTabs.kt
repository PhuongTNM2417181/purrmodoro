package com.purrmodoro.app.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    ledgeHeight: Dp = 3.dp
) {
    if (tabs.isEmpty()) return

    val colors = PurrmodoroTheme.colors
    val shape = PurrmodoroTheme.shapes.medium

    Box(modifier = modifier.height(IntrinsicSize.Min)) {
        // Solid rounded 2D bottom ledge
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = ledgeHeight)
                .clip(shape)
                .background(colors.surfaceLedge)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = ledgeHeight)
                .height(IntrinsicSize.Min)
                .clip(shape)
                .background(colors.surface)
                .border(width = 2.dp, color = colors.inkBorder, shape = shape),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, label ->
                val isSelected = index == selectedIndex
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.5.dp)
                            .background(colors.inkBorder)
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .background(if (isSelected) colors.primary else colors.surface)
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
