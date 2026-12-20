package com.purrmodoro.app.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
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
    val ledgeHeight = 3.dp
    val animatedBalance by animateIntAsState(
        targetValue = balance,
        label = "CoinBalanceAnimation"
    )
    val coinBitmap = SpriteMapper.rememberCachedImageBitmap(
        SpriteMapper.drawableRes(SpriteKey.ICON_COIN_FISH)
    )
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetPressPx = with(LocalDensity.current) {
        if (isPressed && onClick != null) (ledgeHeight - 1.dp).toPx() else 0f
    }
    val pressOffsetPxState = animateFloatAsState(
        targetValue = targetPressPx,
        animationSpec = tween(durationMillis = 60),
        label = "CoinBadgePressOffset"
    )

    val pillContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .retroLedgeSurface(
                    shape = shape,
                    containerColor = colors.surface,
                    borderColor = colors.inkBorder,
                    ledgeColor = colors.surfaceLedge,
                    borderWidth = 1.5.dp,
                    ledgeHeight = ledgeHeight,
                    pressOffsetPx = { pressOffsetPxState.value }
                )
                .padding(bottom = ledgeHeight),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .graphicsLayer { translationY = pressOffsetPxState.value }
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
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                ),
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
