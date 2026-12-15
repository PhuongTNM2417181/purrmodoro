package com.purrmodoro.app.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.SpriteMapper
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatPose
import com.purrmodoro.app.domain.model.SpriteAnimationSpec
import com.purrmodoro.app.domain.model.SpriteKey
import kotlinx.coroutines.delay

@Composable
fun CatSprite(
    spec: SpriteAnimationSpec,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    isSick: Boolean = false,
    showSickOverlay: Boolean = isSick,
    overlayKey: SpriteKey? = null,
    contentDescription: String? = null
) {
    val colors = PurrmodoroTheme.colors
    val spriteSheet = ImageBitmap.imageResource(SpriteMapper.drawableRes(spec.spriteKey))
    val safeFrameCount = spec.frameCount.coerceAtLeast(1)
    val frameDelayMs = (1000L / spec.fps.coerceAtLeast(1)).coerceAtLeast(16L)

    var frameIndex by remember(spec.spriteKey, safeFrameCount) { mutableIntStateOf(0) }
    LaunchedEffect(spec.spriteKey, safeFrameCount, frameDelayMs) {
        frameIndex = 0
        if (safeFrameCount > 1) {
            while (true) {
                delay(frameDelayMs)
                frameIndex = (frameIndex + 1) % safeFrameCount
            }
        }
    }

    val sickTintFilter = if (isSick) {
        ColorFilter.tint(
            color = colors.sickCatTint.copy(alpha = 0.40f),
            blendMode = BlendMode.SrcAtop
        )
    } else {
        null
    }

    val sickThermometerBitmap = if (showSickOverlay) {
        ImageBitmap.imageResource(SpriteMapper.drawableRes(SpriteKey.OVERLAY_SICK_THERMOMETER))
    } else {
        null
    }
    val extraOverlayBitmap = overlayKey?.let { key ->
        ImageBitmap.imageResource(SpriteMapper.drawableRes(key))
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val frameWidth = (spriteSheet.width / safeFrameCount).coerceAtLeast(1)
            val srcOffset = IntOffset(x = frameIndex * frameWidth, y = 0)
            val srcSize = IntSize(width = frameWidth, height = spriteSheet.height)
            val dstSize = IntSize(
                width = this.size.width.toInt().coerceAtLeast(1),
                height = this.size.height.toInt().coerceAtLeast(1)
            )
            drawImage(
                image = spriteSheet,
                srcOffset = srcOffset,
                srcSize = srcSize,
                dstOffset = IntOffset.Zero,
                dstSize = dstSize,
                filterQuality = FilterQuality.None,
                colorFilter = sickTintFilter
            )
        }

        if (sickThermometerBitmap != null) {
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-size * 0.08f), y = size * 0.14f)
                    .size(size * 0.30f)
            ) {
                drawImage(
                    image = sickThermometerBitmap,
                    dstSize = IntSize(
                        width = this.size.width.toInt().coerceAtLeast(1),
                        height = this.size.height.toInt().coerceAtLeast(1)
                    ),
                    filterQuality = FilterQuality.None
                )
            }
        }

        if (extraOverlayBitmap != null) {
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-size * 0.08f))
                    .size(size * 0.32f)
            ) {
                drawImage(
                    image = extraOverlayBitmap,
                    dstSize = IntSize(
                        width = this.size.width.toInt().coerceAtLeast(1),
                        height = this.size.height.toInt().coerceAtLeast(1)
                    ),
                    filterQuality = FilterQuality.None
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CatSpriteLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CatCatalog.animationFor(1, CatPose.IDLE)?.let {
                CatSprite(spec = it, overlayKey = SpriteKey.OVERLAY_PET_HEARTS)
            }
            CatCatalog.animationFor(2, CatPose.SLEEP)?.let {
                CatSprite(spec = it, overlayKey = SpriteKey.OVERLAY_SLEEP_ZZZ)
            }
            CatCatalog.animationFor(3, CatPose.FERAL)?.let {
                CatSprite(spec = it, isSick = true, overlayKey = SpriteKey.OVERLAY_SICK_PET_REACTION)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CatSpriteDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CatCatalog.animationFor(1, CatPose.IDLE)?.let {
                CatSprite(spec = it, isSick = true)
            }
            CatCatalog.animationFor(3, CatPose.IDLE)?.let {
                CatSprite(spec = it)
            }
        }
    }
}
