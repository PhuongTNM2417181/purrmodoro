package com.purrmodoro.app.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.semantics.contentDescription as semanticsContentDescription
import androidx.compose.ui.semantics.semantics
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
    contentDescription: String? = null,
    animationRestartKey: Any? = Unit
) {
    val colors = PurrmodoroTheme.colors
    val spriteSheet = SpriteMapper.rememberCachedImageBitmap(SpriteMapper.drawableRes(spec.spriteKey))
    val safeFrameCount = spec.frameCount.coerceAtLeast(1)
    val frameDelayMs = (1000L / spec.fps.coerceAtLeast(1)).coerceAtLeast(16L)

    var frameIndex by remember(spec.spriteKey, safeFrameCount, animationRestartKey) { mutableIntStateOf(0) }
    LaunchedEffect(spec.spriteKey, safeFrameCount, frameDelayMs, animationRestartKey) {
        frameIndex = 0
        if (safeFrameCount > 1) {
            while (true) {
                delay(frameDelayMs)
                frameIndex = (frameIndex + 1) % safeFrameCount
            }
        }
    }

    val sickTintFilter = remember(isSick, colors.sickCatTint) {
        if (isSick) {
            ColorFilter.tint(
                color = colors.sickCatTint.copy(alpha = 0.40f),
                blendMode = BlendMode.SrcAtop
            )
        } else {
            null
        }
    }

    val boxModifier = if (contentDescription != null) {
        modifier
            .size(size)
            .semantics { this.semanticsContentDescription = contentDescription }
    } else {
        modifier.size(size)
    }

    Box(
        modifier = boxModifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sheetFrames = spec.totalFramesInSheet.coerceAtLeast(safeFrameCount)
            val frameWidth = (spriteSheet.width / sheetFrames).coerceAtLeast(1)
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

        if (showSickOverlay) {
            AnimatedOverlaySprite(
                overlayKey = SpriteKey.OVERLAY_SICK_THERMOMETER,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (overlayKey != null) {
            AnimatedOverlaySprite(
                overlayKey = overlayKey,
                loop = overlayKey != SpriteKey.OVERLAY_PET_HEARTS,
                restartKey = animationRestartKey,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun AnimatedOverlaySprite(
    overlayKey: SpriteKey,
    modifier: Modifier = Modifier,
    loop: Boolean = true,
    restartKey: Any? = Unit
) {
    val spec = CatCatalog.overlayAnimationFor(overlayKey)
    val bitmap = SpriteMapper.rememberCachedImageBitmap(SpriteMapper.drawableRes(overlayKey))
    val safeFrameCount = spec.frameCount.coerceAtLeast(1)
    val frameDelayMs = (1000L / spec.fps.coerceAtLeast(1)).coerceAtLeast(16L)

    var frameIndex by remember(overlayKey, safeFrameCount, loop, restartKey) { mutableIntStateOf(0) }
    LaunchedEffect(overlayKey, safeFrameCount, frameDelayMs, loop, restartKey) {
        frameIndex = 0
        if (safeFrameCount > 1) {
            if (loop) {
                while (true) {
                    delay(frameDelayMs)
                    frameIndex = (frameIndex + 1) % safeFrameCount
                }
            } else {
                for (next in 1 until safeFrameCount) {
                    delay(frameDelayMs)
                    frameIndex = next
                }
            }
        }
    }

    Canvas(modifier = modifier) {
        val frameWidth = (bitmap.width / safeFrameCount).coerceAtLeast(1)
        drawImage(
            image = bitmap,
            srcOffset = IntOffset(x = frameIndex * frameWidth, y = 0),
            srcSize = IntSize(width = frameWidth, height = bitmap.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(
                width = this.size.width.toInt().coerceAtLeast(1),
                height = this.size.height.toInt().coerceAtLeast(1)
            ),
            filterQuality = FilterQuality.None
        )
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
            CatCatalog.animationFor(1, CatPose.IDLE_SIT)?.let {
                CatSprite(spec = it, overlayKey = SpriteKey.OVERLAY_PET_HEARTS)
            }
            CatCatalog.animationFor(2, CatPose.SLEEP)?.let {
                CatSprite(spec = it, overlayKey = SpriteKey.OVERLAY_SLEEP_ZZZ)
            }
            CatCatalog.animationFor(3, CatPose.HISS)?.let {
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
            CatCatalog.animationFor(1, CatPose.IDLE_SIT)?.let {
                CatSprite(spec = it, isSick = true)
            }
            CatCatalog.animationFor(3, CatPose.IDLE_LIE)?.let {
                CatSprite(spec = it)
            }
        }
    }
}
