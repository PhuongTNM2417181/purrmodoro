package com.purrmodoro.app.core.ui.components

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.SpriteMapper
import com.purrmodoro.app.domain.model.SpriteKey

@Composable
fun CoinBadge(
    balance: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val colors = PurrmodoroTheme.colors
    val shape = PurrmodoroTheme.shapes.pill
    val animatedBalance by animateIntAsState(
        targetValue = balance,
        label = "CoinBalanceAnimation"
    )
    val coinBitmap = ImageBitmap.imageResource(SpriteMapper.drawableRes(SpriteKey.ICON_COIN_FISH))

    val pillContent: @Composable () -> Unit = {
        Box(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = 2.dp)
                    .clip(shape)
                    .background(colors.surfaceLedge)
            )
            Row(
                modifier = Modifier
                    .padding(bottom = 2.dp)
                    .clip(shape)
                    .background(colors.surface)
                    .border(1.5.dp, colors.inkBorder, shape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Image(
                    bitmap = coinBitmap,
                    contentDescription = "Fish Coins",
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = animatedBalance.toString(),
                    style = PurrmodoroTheme.typography.labelBadge,
                    color = colors.textPrimary,
                    maxLines = 1
                )
            }
        }
    }

    if (onClick != null) {
        Box(
            modifier = modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            pillContent()
        }
    } else {
        Box(modifier = modifier) {
            pillContent()
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CoinBadgeLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        Box(modifier = Modifier.background(PurrmodoroTheme.colors.background)) {
            CoinBadge(balance = 12500, modifier = Modifier.padding(12.dp), onClick = {})
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CoinBadgeDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        Box(modifier = Modifier.background(PurrmodoroTheme.colors.background)) {
            CoinBadge(balance = 240, modifier = Modifier.padding(12.dp))
        }
    }
}
