package com.purrmodoro.app.feature.pomodoro.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.SpriteMapper
import com.purrmodoro.app.core.ui.components.CatSprite
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.PurrButtonVariant
import com.purrmodoro.app.core.ui.components.PurrCard
import com.purrmodoro.app.core.ui.components.RarityBadge
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatPose
import com.purrmodoro.app.domain.model.CatRarity
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.SpriteKey
import com.purrmodoro.app.feature.pomodoro.domain.GachaOutcome
import com.purrmodoro.app.feature.pomodoro.viewmodel.SessionCompleteState

@Composable
fun SessionCompleteModal(
    state: SessionCompleteState,
    onDismiss: () -> Unit,
    onBackToCafe: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SessionCompleteModalCard(
            state = state,
            onDismiss = onDismiss,
            onBackToCafe = onBackToCafe
        )
    }
}

@Composable
private fun SessionCompleteModalCard(
    state: SessionCompleteState,
    onDismiss: () -> Unit,
    onBackToCafe: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes

    PurrCard(
        emphasized = true,
        containerColor = colors.surface,
        shape = shapes.large,
        ledgeHeight = 4.dp,
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .widthIn(max = 360.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "FOCUS COMPLETE!",
                    style = typography.headlineScreen,
                    color = colors.primary,
                    textAlign = TextAlign.Center
                )
                val subtitle = if (!state.linkedTaskTitle.isNullOrBlank()) {
                    "${state.plannedMinutes} min focused · ${state.linkedTaskTitle}"
                } else {
                    "${state.plannedMinutes} min focused"
                }
                Text(
                    text = subtitle,
                    style = typography.bodyRegular,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }

            CoinRewardBanner(coinsEarned = state.coinsEarned)

            when (val outcome = state.gachaOutcome) {
                is GachaOutcome.NewCat -> NewCatOutcomePanel(outcome = outcome)
                is GachaOutcome.DuplicateCat -> DuplicateCatOutcomePanel(outcome = outcome)
                GachaOutcome.NoDrop -> NoDropOutcomePanel()
                GachaOutcome.DisabledSoloRecovery -> SoloRecoveryOutcomePanel(coinsEarned = state.coinsEarned)
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PurrButton(
                    onClick = onDismiss,
                    variant = PurrButtonVariant.Outline,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    ledgeHeight = 3.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "CLOSE",
                        maxLines = 1
                    )
                }

                PurrButton(
                    onClick = onBackToCafe,
                    variant = PurrButtonVariant.Primary,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    ledgeHeight = 3.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "BACK TO CAFE",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CoinRewardBanner(coinsEarned: Int) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes
    val coinBitmap = SpriteMapper.rememberCachedImageBitmap(
        SpriteMapper.drawableRes(SpriteKey.ICON_COIN_FISH)
    )

    Surface(
        shape = shapes.medium,
        color = colors.surfaceSubtle,
        border = BorderStroke(1.5.dp, colors.inkBorder),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(shapes.small)
                    .background(colors.accentCoin)
                    .border(1.5.dp, colors.inkBorder, shapes.small),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = coinBitmap,
                    contentDescription = "Fish Coins",
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.size(10.dp))
            Text(
                text = "+$coinsEarned FISH COINS",
                style = typography.headlineScreen,
                color = colors.textPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun NewCatOutcomePanel(outcome: GachaOutcome.NewCat) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes
    val animSpec = CatCatalog.animationFor(outcome.catId, CatPose.IDLE_SIT)

    var revealed by remember(outcome.catId) { mutableStateOf(false) }
    val wiggleRotation = remember(outcome.catId) { Animatable(0f) }
    val revealScale = remember(outcome.catId) { Animatable(0.85f) }

    LaunchedEffect(outcome.catId) {
        if (!revealed) {
            repeat(3) {
                wiggleRotation.animateTo(8f, animationSpec = tween(120))
                wiggleRotation.animateTo(-8f, animationSpec = tween(120))
            }
            wiggleRotation.animateTo(0f, animationSpec = tween(80))
            revealed = true
            revealScale.snapTo(0.72f)
            revealScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    Surface(
        shape = shapes.medium,
        color = colors.surfaceSubtle,
        border = BorderStroke(1.5.dp, colors.secondary),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { revealed = true }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = shapes.small,
                color = colors.secondary,
                border = BorderStroke(1.5.dp, colors.inkBorder),
                shadowElevation = 0.dp
            ) {
                Text(
                    text = if (revealed) "NEW!" else "???",
                    style = typography.labelBadge,
                    color = colors.onPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            if (animSpec != null) {
                Box(
                    modifier = Modifier.graphicsLayer {
                        rotationZ = if (revealed) 0f else wiggleRotation.value
                        scaleX = if (revealed) revealScale.value else 0.92f
                        scaleY = if (revealed) revealScale.value else 0.92f
                    },
                    contentAlignment = Alignment.Center
                ) {
                    CatSprite(
                        spec = animSpec,
                        size = 96.dp,
                        isSick = !revealed,
                        showSickOverlay = false
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (revealed) outcome.name else "A new cat approaches...",
                    style = typography.titleCard,
                    color = colors.textPrimary
                )
                if (revealed) {
                    RarityBadge(rarity = outcome.rarity)
                }
            }

            Text(
                text = if (revealed) {
                    "A new friend joined your Catdex! Place them in your Cafe."
                } else {
                    "Tap to reveal!"
                },
                style = typography.bodyRegular,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DuplicateCatOutcomePanel(outcome: GachaOutcome.DuplicateCat) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes
    val animSpec = CatCatalog.animationFor(outcome.catId, CatPose.IDLE_SIT)

    val revealScale = remember(outcome.catId) { Animatable(0.8f) }
    LaunchedEffect(outcome.catId) {
        revealScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    Surface(
        shape = shapes.medium,
        color = colors.surfaceSubtle,
        border = BorderStroke(1.5.dp, colors.border),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (animSpec != null) {
                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = revealScale.value
                        scaleY = revealScale.value
                    },
                    contentAlignment = Alignment.Center
                ) {
                    CatSprite(
                        spec = animSpec,
                        size = 88.dp
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = outcome.name,
                    style = typography.titleCard,
                    color = colors.textPrimary
                )
                RarityBadge(rarity = outcome.rarity)
            }

            Text(
                text = "ALREADY IN CATDEX!",
                style = typography.labelBadge,
                color = colors.textPrimary
            )

            Text(
                text = "${outcome.name} visited your cafe! Spend your Fish Coins on Bait or Cat Food in the Shop for your next focus session.",
                style = typography.bodyRegular,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun NoDropOutcomePanel() {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes

    Surface(
        shape = shapes.medium,
        color = colors.surfaceSubtle,
        border = BorderStroke(1.dp, colors.border),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "NO CAT THIS TIME",
                style = typography.labelBadge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "No wandering cat stopped by, but your Fish Coins are in the bank. Try Bait or build your Streak to boost drop odds!",
                style = typography.bodyRegular,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SoloRecoveryOutcomePanel(coinsEarned: Int) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes

    Surface(
        shape = shapes.medium,
        color = colors.surfaceSubtle,
        border = BorderStroke(1.5.dp, colors.errorSick),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "SOLO RECOVERY SUMMARY",
                style = typography.labelBadge,
                color = colors.errorSick,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Earned +$coinsEarned Fish Coins (${EconomyConfig.FISH_COINS_PER_FOCUS_MINUTE} coin/min). Gacha is disabled (0%) until at least 1 sick cat is cured with Cat Food (${EconomyConfig.PRICE_CAT_FOOD}c).",
                style = typography.bodyRegular,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SessionCompleteNewCatLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        SessionCompleteModalCard(
            state = SessionCompleteState(
                plannedMinutes = 25,
                coinsEarned = 25,
                gachaOutcome = GachaOutcome.NewCat(
                    catId = 2,
                    name = "Matcha",
                    rarity = CatRarity.EPIC,
                    spriteKey = SpriteKey.CAT_GREY_IDLE_SIT
                ),
                isSoloRecoveryMode = false,
                linkedTaskTitle = "Finish Chapter 3"
            ),
            onDismiss = {},
            onBackToCafe = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SessionCompleteDuplicateDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        SessionCompleteModalCard(
            state = SessionCompleteState(
                plannedMinutes = 50,
                coinsEarned = 50,
                gachaOutcome = GachaOutcome.DuplicateCat(
                    catId = 1,
                    name = "Mochi",
                    rarity = CatRarity.BASIC,
                    spriteKey = SpriteKey.CAT_GINGER_IDLE_SIT
                ),
                isSoloRecoveryMode = false
            ),
            onDismiss = {},
            onBackToCafe = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SessionCompleteNoDropLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        SessionCompleteModalCard(
            state = SessionCompleteState(
                plannedMinutes = 25,
                coinsEarned = 25,
                gachaOutcome = GachaOutcome.NoDrop,
                isSoloRecoveryMode = false
            ),
            onDismiss = {},
            onBackToCafe = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SessionCompleteSoloRecoveryDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        SessionCompleteModalCard(
            state = SessionCompleteState(
                plannedMinutes = 30,
                coinsEarned = 30,
                gachaOutcome = GachaOutcome.DisabledSoloRecovery,
                isSoloRecoveryMode = true
            ),
            onDismiss = {},
            onBackToCafe = {}
        )
    }
}
