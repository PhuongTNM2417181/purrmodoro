package com.purrmodoro.app.feature.pomodoro.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.LifecycleStartEffect
import com.purrmodoro.app.BuildConfig
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import kotlinx.coroutines.launch
import com.purrmodoro.app.core.ui.SpriteMapper
import com.purrmodoro.app.core.ui.TagColorUtils
import com.purrmodoro.app.core.ui.components.CatHpBar
import com.purrmodoro.app.core.ui.components.CatSprite
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.PurrButtonVariant
import com.purrmodoro.app.core.ui.components.PurrCard
import com.purrmodoro.app.core.ui.components.PurrSegmentedTabs
import com.purrmodoro.app.core.ui.components.RarityBadge
import com.purrmodoro.app.domain.model.BaitTier
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatHealthStatus
import com.purrmodoro.app.domain.model.CatPose
import com.purrmodoro.app.domain.model.CatRarity
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.SessionMode
import com.purrmodoro.app.domain.model.SpriteKey
import com.purrmodoro.app.feature.pomodoro.domain.FocusTaskSummary
import com.purrmodoro.app.feature.pomodoro.domain.TimerStatus
import com.purrmodoro.app.feature.pomodoro.viewmodel.BaitChipUi
import com.purrmodoro.app.feature.pomodoro.viewmodel.CompanionCatOption
import com.purrmodoro.app.feature.pomodoro.viewmodel.FocusSessionEvent
import com.purrmodoro.app.feature.pomodoro.viewmodel.FocusSessionUiState

@Composable
fun FocusSessionScreen(
    uiState: FocusSessionUiState,
    onEvent: (FocusSessionEvent) -> Unit,
    onOpenCafeForCure: (openBag: Boolean) -> Unit,
    onBackToCafe: () -> Unit = {},
    onBeforeStartTimer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    LifecycleStartEffect(Unit) {
        onEvent(FocusSessionEvent.OnScreenVisibilityChanged(true))
        onStopOrDispose {
            onEvent(FocusSessionEvent.OnScreenVisibilityChanged(false))
        }
    }

    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val isIdle = uiState.timerStatus == TimerStatus.IDLE

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (uiState.sessionMode == SessionMode.FOCUS) {
                ActiveTaskBannerSection(
                    linkedTask = uiState.linkedTask,
                    canClear = isIdle,
                    onClear = { onEvent(FocusSessionEvent.OnClearLinkedTask) }
                )
            }

            if (uiState.activeSessionNotice != null) {
                NoticeBanner(
                    message = uiState.activeSessionNotice,
                    onDismiss = { onEvent(FocusSessionEvent.OnConsumeNotice) }
                )
            }

            PurrSegmentedTabs(
                tabs = listOf("FOCUS", "BREAK"),
                selectedIndex = if (uiState.sessionMode == SessionMode.FOCUS) 0 else 1,
                activeContainerColor = if (uiState.sessionMode == SessionMode.BREAK) {
                    colors.breakAccent
                } else {
                    colors.primary
                },
                onSelect = { index ->
                    if (isIdle) {
                        val mode = if (index == 0) SessionMode.FOCUS else SessionMode.BREAK
                        onEvent(FocusSessionEvent.OnSelectMode(mode))
                    }
                }
            )

            if (uiState.sessionMode == SessionMode.FOCUS && uiState.isSoloRecoveryMode) {
                SoloRecoveryBanner(
                    canCureImmediately = uiState.canCureImmediately,
                    hasCatFoodInBag = uiState.hasCatFoodInBag,
                    onOpenCafeForCure = onOpenCafeForCure
                )
            }

            CentralTimerCard(
                uiState = uiState,
                onOpenDurationPicker = { onEvent(FocusSessionEvent.OnOpenDurationPicker) },
                onOpenCompanionPicker = { onEvent(FocusSessionEvent.OnOpenCompanionPicker) }
            )

            if (BuildConfig.DEBUG && !isIdle && !uiState.isExpiredPendingClaim) {
                DebugTimerHelperBar(
                    onFastForward = { onEvent(FocusSessionEvent.OnDebugFastForward) }
                )
            }

            if (isIdle) {
                if (uiState.sessionMode == SessionMode.FOCUS) {
                    BaitSelectorSection(
                        baitChips = uiState.baitChips,
                        summary = uiState.baitDropRateSummary,
                        isSoloRecoveryMode = uiState.isSoloRecoveryMode,
                        onSelectBait = { tier -> onEvent(FocusSessionEvent.OnSelectBait(tier)) }
                    )
                } else {
                    Surface(
                        shape = PurrmodoroTheme.shapes.medium,
                        color = colors.surfaceSubtle,
                        border = BorderStroke(1.dp, colors.border),
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Break mode — no Fish Coin, no cat gacha, and no HP penalty if skipped.",
                            style = typography.bodyRegular,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        StickyBottomActionBar(
            uiState = uiState,
            onEvent = onEvent,
            onBeforeStartTimer = onBeforeStartTimer
        )
    }

    if (uiState.isDurationPickerOpen) {
        DurationPickerDialog(
            mode = uiState.sessionMode,
            initialMinutes = uiState.plannedMinutes,
            onDismiss = { onEvent(FocusSessionEvent.OnDismissDurationPicker) },
            onConfirm = { minutes -> onEvent(FocusSessionEvent.OnConfirmDuration(minutes)) }
        )
    }

    if (uiState.isCompanionPickerOpen) {
        CompanionPickerSheet(
            cats = uiState.availableCats,
            selectedCompanionCatId = uiState.selectedCompanion?.ownedCatId,
            isSoloRecoveryMode = uiState.isSoloRecoveryMode,
            canCureImmediately = uiState.canCureImmediately,
            hasCatFoodInBag = uiState.hasCatFoodInBag,
            onSelectCompanion = { id -> onEvent(FocusSessionEvent.OnSelectCompanion(id)) },
            onOpenCafeForCure = onOpenCafeForCure,
            onDismiss = { onEvent(FocusSessionEvent.OnDismissCompanionPicker) }
        )
    }

    if (uiState.isGiveUpDialogOpen) {
        GiveUpWarningDialog(
            companionName = uiState.selectedCompanion?.name,
            isSoloRecoveryMode = uiState.isSoloRecoveryMode,
            willBecomeSick = uiState.giveUpWarningWillBecomeSick,
            hasConsumedBait = !uiState.isSoloRecoveryMode && uiState.baitChips.any { it.isSelected && it.tier != BaitTier.NONE },
            onDismiss = { onEvent(FocusSessionEvent.OnDismissGiveUpDialog) },
            onConfirm = { onEvent(FocusSessionEvent.OnConfirmGiveUp) }
        )
    }

    val completionModal = uiState.completionModal
    if (completionModal != null) {
        SessionCompleteModal(
            state = completionModal,
            onDismiss = { onEvent(FocusSessionEvent.OnDismissCompletionModal) },
            onBackToCafe = {
                onEvent(FocusSessionEvent.OnDismissCompletionModal)
                onBackToCafe()
            }
        )
    }
}

@Composable
private fun ActiveTaskBannerSection(
    linkedTask: FocusTaskSummary?,
    canClear: Boolean,
    onClear: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes

    AnimatedVisibility(
        visible = linkedTask != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        if (linkedTask != null) {
            Surface(
                shape = shapes.pill,
                color = colors.surface,
                border = BorderStroke(1.5.dp, colors.inkBorder),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!linkedTask.tagName.isNullOrBlank()) {
                        val tagBg = linkedTask.tagColorHex
                            ?.let(TagColorUtils::parseTagHexColor)
                            ?.copy(alpha = 0.22f)
                            ?: colors.surfaceSubtle
                        Surface(
                            shape = shapes.small,
                            color = tagBg,
                            border = BorderStroke(1.dp, colors.inkBorder),
                            shadowElevation = 0.dp
                        ) {
                            Text(
                                text = linkedTask.tagName,
                                style = typography.labelBadge,
                                color = colors.textPrimary,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = linkedTask.title,
                        style = typography.titleCard,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Text(
                        text = "${linkedTask.totalFocusedMinutes}m",
                        style = typography.labelBadge,
                        color = colors.textSecondary
                    )

                    if (canClear) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clickable(role = Role.Button, onClick = onClear),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "×",
                                style = typography.headlineScreen,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    if (linkedTask == null) {
        Surface(
            shape = shapes.pill,
            color = colors.surfaceSubtle,
            border = BorderStroke(1.dp, colors.border),
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "No task linked — Free Focus",
                style = typography.bodyRegular,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun NoticeBanner(
    message: String,
    onDismiss: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography

    PurrCard(
        emphasized = true,
        containerColor = colors.surfaceSubtle,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ledgeHeight = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(role = Role.Button, onClick = onDismiss)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = message,
                style = typography.bodyRegular,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "OK",
                style = typography.labelBadge,
                color = colors.primary
            )
        }
    }
}

@Composable
private fun SoloRecoveryBanner(
    canCureImmediately: Boolean,
    hasCatFoodInBag: Boolean,
    onOpenCafeForCure: (openBag: Boolean) -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography

    PurrCard(
        emphasized = true,
        containerColor = colors.surfaceSubtle,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "SOLO RECOVERY FOCUS MODE",
            style = typography.labelBadge,
            color = colors.errorSick
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "All cats are sick (0 HP). Focus solo to earn ${EconomyConfig.FISH_COINS_PER_FOCUS_MINUTE} Fish Coin/min (${EconomyConfig.PRICE_CAT_FOOD}c buys Cat Food). Bait & Gacha unlock once 1 cat is cured.",
            style = typography.bodyRegular,
            color = colors.textPrimary
        )
        if (canCureImmediately) {
            Spacer(modifier = Modifier.height(8.dp))
            PurrButton(
                onClick = { onOpenCafeForCure(hasCatFoodInBag) },
                variant = PurrButtonVariant.Secondary,
                ledgeHeight = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = if (hasCatFoodInBag) "CURE IN CAFE BAG" else "BUY CAT FOOD IN SHOP")
            }
        }
    }
}

@Composable
private fun CentralTimerCard(
    uiState: FocusSessionUiState,
    onOpenDurationPicker: () -> Unit,
    onOpenCompanionPicker: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val isIdle = uiState.timerStatus == TimerStatus.IDLE
    val isBreak = uiState.sessionMode == SessionMode.BREAK
    val companion = uiState.selectedCompanion

    PurrCard(
        emphasized = true,
        active = uiState.timerStatus == TimerStatus.RUNNING,
        modifier = Modifier.fillMaxWidth()
    ) {
        // Companion Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            when {
                isBreak -> {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = companion?.name ?: "Cat Cafe Nap",
                            style = typography.titleCard,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Resting during Break",
                            style = typography.bodyRegular,
                            color = colors.textSecondary
                        )
                    }
                }

                uiState.isSoloRecoveryMode -> {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Solo Recovery",
                            style = typography.titleCard,
                            color = colors.errorSick
                        )
                        Text(
                            text = "No healthy companion attached",
                            style = typography.bodyRegular,
                            color = colors.textSecondary
                        )
                    }
                }

                companion != null -> {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = companion.name,
                                style = typography.titleCard,
                                color = colors.textPrimary
                            )
                            RarityBadge(rarity = companion.rarity)
                        }
                        CatHpBar(
                            healthPoint = companion.healthPoint,
                            maxHealthPoint = EconomyConfig.MAX_CAT_HP,
                            barHeight = 10.dp,
                            modifier = Modifier.fillMaxWidth(0.75f)
                        )
                    }
                }
            }

            if (isIdle && !isBreak && uiState.availableCats.isNotEmpty()) {
                PurrButton(
                    onClick = onOpenCompanionPicker,
                    variant = PurrButtonVariant.Outline,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ledgeHeight = 2.dp
                ) {
                    Text(text = if (uiState.isSoloRecoveryMode) "CATS" else "CHANGE")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Companion Sprite
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            when {
                isBreak && companion != null -> {
                    val sleepSpec = CatCatalog.animationFor(companion.catId, CatPose.SLEEP)
                    if (sleepSpec != null) {
                        CatSprite(
                            spec = sleepSpec,
                            size = 88.dp,
                            isSick = companion.healthStatus == CatHealthStatus.SICK,
                            showSickOverlay = companion.healthStatus == CatHealthStatus.SICK,
                            overlayKey = SpriteKey.OVERLAY_SLEEP_ZZZ
                        )
                    }
                }

                !isBreak && companion != null -> {
                    val idleSpec = CatCatalog.animationFor(companion.catId, CatPose.IDLE_SIT)
                    if (idleSpec != null) {
                        CatSprite(
                            spec = idleSpec,
                            size = 88.dp,
                            isSick = false,
                            showSickOverlay = false
                        )
                    }
                }

                else -> {
                    val fallbackCat = uiState.availableCats.firstOrNull()
                    val spec = fallbackCat?.let { CatCatalog.animationFor(it.catId, CatPose.IDLE_SIT) }
                    if (spec != null) {
                        CatSprite(
                            spec = spec,
                            size = 84.dp,
                            isSick = true,
                            showSickOverlay = true
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Tap-to-Edit Countdown Digits
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .clip(PurrmodoroTheme.shapes.medium)
                .then(
                    if (isIdle) {
                        Modifier.clickable(role = Role.Button, onClick = onOpenDurationPicker)
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = uiState.formattedRemaining,
                    style = typography.displayTimer,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = when {
                        uiState.isExpiredPendingClaim -> "Session Finished"
                        isIdle -> "Tap time to adjust (${uiState.plannedMinutes}m)"
                        uiState.timerStatus == TimerStatus.PAUSED && uiState.isInGracePeriod ->
                            "Paused · ${uiState.graceSecondsLeft}s free cancel"
                        uiState.timerStatus == TimerStatus.PAUSED -> "Paused"
                        isBreak -> "Break in progress"
                        uiState.isInGracePeriod ->
                            "Grace period: ${uiState.graceSecondsLeft}s free cancel"
                        else -> "Stay focused!"
                    },
                    style = typography.bodyRegular,
                    color = if (uiState.isInGracePeriod) colors.secondary else colors.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        TimerProgressBar(
            progressFraction = uiState.progressFraction,
            fillColor = if (isBreak) colors.breakAccent else colors.primary,
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        )
    }
}

@Composable
private fun TimerProgressBar(
    progressFraction: Float,
    modifier: Modifier = Modifier,
    fillColor: Color = PurrmodoroTheme.colors.primary
) {
    val colors = PurrmodoroTheme.colors
    val clamped = progressFraction.coerceIn(0f, 1f)

    Canvas(modifier = modifier) {
        val strokePx = 1.5.dp.toPx()
        val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        drawRoundRect(
            color = colors.surfaceSubtle,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = radius
        )
        val fillWidth = (size.width * clamped).coerceAtLeast(0f)
        if (fillWidth > 0f) {
            drawRoundRect(
                color = fillColor,
                topLeft = Offset.Zero,
                size = Size(fillWidth, size.height),
                cornerRadius = radius
            )
        }
        drawRoundRect(
            color = colors.inkBorder,
            topLeft = Offset(strokePx / 2f, strokePx / 2f),
            size = Size(
                (size.width - strokePx).coerceAtLeast(0f),
                (size.height - strokePx).coerceAtLeast(0f)
            ),
            cornerRadius = radius,
            style = Stroke(width = strokePx)
        )
    }
}

@Composable
private fun BaitSelectorSection(
    baitChips: List<BaitChipUi>,
    summary: String,
    isSoloRecoveryMode: Boolean,
    onSelectBait: (BaitTier) -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes

    val normalBaitBitmap = SpriteMapper.rememberCachedImageBitmap(
        SpriteMapper.drawableRes(SpriteKey.ITEM_NORMAL_BAIT)
    )
    val premiumBaitBitmap = SpriteMapper.rememberCachedImageBitmap(
        SpriteMapper.drawableRes(SpriteKey.ITEM_PREMIUM_BAIT)
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            baitChips.forEach { chip ->
                val containerColor = when {
                    chip.isSelected -> colors.primary
                    chip.isEnabled -> colors.surface
                    else -> colors.surfaceSubtle
                }
                val contentColor = when {
                    chip.isSelected -> colors.onPrimary
                    chip.isEnabled -> colors.textPrimary
                    else -> colors.textSecondary
                }
                val borderColor = if (chip.isSelected) colors.inkBorder else colors.border
                val labelText = when (chip.tier) {
                    BaitTier.NONE -> chip.label
                    else -> "${chip.label} (x${chip.ownedQuantity})"
                }

                Surface(
                    shape = shapes.small,
                    color = containerColor,
                    border = BorderStroke(if (chip.isSelected) 2.dp else 1.5.dp, borderColor),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(
                            enabled = chip.isEnabled && !isSoloRecoveryMode,
                            role = Role.RadioButton
                        ) {
                            onSelectBait(chip.tier)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val iconBitmap = when (chip.tier) {
                            BaitTier.NORMAL_BAIT -> normalBaitBitmap
                            BaitTier.PREMIUM_BAIT -> premiumBaitBitmap
                            BaitTier.NONE -> null
                        }
                        if (iconBitmap != null) {
                            Image(
                                bitmap = iconBitmap,
                                contentDescription = chip.label,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                        }
                        Text(
                            text = labelText,
                            style = typography.labelBadge,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Text(
            text = summary,
            style = typography.bodyRegular,
            color = if (isSoloRecoveryMode) colors.errorSick else colors.textSecondary
        )
    }
}

@Composable
private fun StickyBottomActionBar(
    uiState: FocusSessionUiState,
    onEvent: (FocusSessionEvent) -> Unit,
    onBeforeStartTimer: () -> Unit
) {
    val colors = PurrmodoroTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        when {
            uiState.timerStatus == TimerStatus.IDLE -> {
                PurrButton(
                    onClick = {
                        onBeforeStartTimer()
                        onEvent(FocusSessionEvent.OnStart)
                    },
                    enabled = uiState.canStartSession,
                    variant = if (uiState.sessionMode == SessionMode.BREAK) {
                        PurrButtonVariant.Break
                    } else {
                        PurrButtonVariant.Primary
                    },
                    shape = PurrmodoroTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (uiState.sessionMode == SessionMode.FOCUS) {
                            "START FOCUS"
                        } else {
                            "START BREAK"
                        }
                    )
                }
            }

            uiState.isExpiredPendingClaim -> {
                PurrButton(
                    onClick = { onEvent(FocusSessionEvent.OnClaimExpiredRewards) },
                    variant = PurrButtonVariant.Accent,
                    shape = PurrmodoroTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (uiState.sessionMode == SessionMode.FOCUS) {
                            "CLAIM REWARDS"
                        } else {
                            "FINISH BREAK"
                        }
                    )
                }
            }

            else -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PurrButton(
                        onClick = {
                            if (uiState.timerStatus == TimerStatus.RUNNING) {
                                onEvent(FocusSessionEvent.OnPause)
                            } else {
                                onEvent(FocusSessionEvent.OnResume)
                            }
                        },
                        variant = PurrButtonVariant.Outline,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Text(
                            text = if (uiState.timerStatus == TimerStatus.RUNNING) {
                                "PAUSE"
                            } else {
                                "RESUME"
                            },
                            textAlign = TextAlign.Center
                        )
                    }

                    when {
                        uiState.sessionMode == SessionMode.BREAK -> {
                            PurrButton(
                                onClick = { onEvent(FocusSessionEvent.OnSkipBreak) },
                                variant = PurrButtonVariant.Outline,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                Text(
                                    text = "SKIP BREAK",
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        uiState.isInGracePeriod -> {
                            PurrButton(
                                onClick = { onEvent(FocusSessionEvent.OnCancel) },
                                variant = PurrButtonVariant.Outline,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                Text(
                                    text = "CANCEL (${uiState.graceSecondsLeft}s)",
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        else -> {
                            HoldToGiveUpButton(
                                onHoldComplete = { onEvent(FocusSessionEvent.OnRequestGiveUp) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val HOLD_TO_GIVE_UP_DURATION_MS = 1_350
private const val HOLD_RESET_DURATION_MS = 160

@Composable
private fun DebugTimerHelperBar(
    onFastForward: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography

    PurrCard(
        containerColor = colors.surfaceSubtle,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        ledgeHeight = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DEBUG TIMER",
                    style = typography.labelBadge,
                    color = colors.textPrimary
                )
                Text(
                    text = "Jump remaining time to 00:03",
                    style = typography.bodyRegular,
                    color = colors.textPrimary
                )
            }
            PurrButton(
                onClick = onFastForward,
                variant = PurrButtonVariant.Accent,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ledgeHeight = 2.dp
            ) {
                Text(text = "FF 3s")
            }
        }
    }
}

@Composable
private fun HoldToGiveUpButton(
    onHoldComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shape = PurrmodoroTheme.shapes.medium
    val ledgeHeight = 4.dp
    val borderWidth = 2.dp

    val holdProgress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val currentOnHoldComplete by rememberUpdatedState(onHoldComplete)

    val targetPressPx = with(LocalDensity.current) {
        if (isHolding) (ledgeHeight - 1.dp).coerceAtLeast(0.dp).toPx() else 0f
    }
    val pressOffsetPxState = animateFloatAsState(
        targetValue = targetPressPx,
        animationSpec = tween(durationMillis = 60),
        label = "HoldGiveUpPressOffset"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = "Hold to give up focus session"
                onLongClick(label = "Give up focus session") {
                    currentOnHoldComplete()
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isHolding = true
                    var completed = false
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val holdJob = scope.launch {
                        holdProgress.snapTo(0f)
                        holdProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = HOLD_TO_GIVE_UP_DURATION_MS,
                                easing = LinearEasing
                            )
                        )
                        completed = true
                        isHolding = false
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        currentOnHoldComplete()
                        holdProgress.snapTo(0f)
                    }
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val pos = change.position
                            val isOutside = pos.x < 0f || pos.x > size.width || pos.y < 0f || pos.y > size.height
                            if (change.changedToUp() || !change.pressed || isOutside) {
                                break
                            }
                        }
                    } finally {
                        isHolding = false
                        if (!completed) {
                            holdJob.cancel()
                            scope.launch {
                                holdProgress.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = HOLD_RESET_DURATION_MS)
                                )
                            }
                        }
                    }
                }
            }
            .drawBehind {
                val ledgePx = ledgeHeight.toPx().coerceAtLeast(0f)
                val cardHeight = (size.height - ledgePx).coerceAtLeast(0f)
                if (size.width <= 0f || cardHeight <= 0f) return@drawBehind

                val faceSize = Size(size.width, cardHeight)
                val faceOutline = shape.createOutline(faceSize, layoutDirection, this)
                val facePath = Path().apply { addOutline(faceOutline) }

                translate(top = ledgePx) {
                    drawOutline(outline = faceOutline, color = colors.surfaceLedge)
                }

                val pressPx = pressOffsetPxState.value.coerceIn(0f, ledgePx)
                translate(top = pressPx) {
                    drawOutline(outline = faceOutline, color = colors.surface)
                    drawOutline(outline = faceOutline, color = colors.errorSick.copy(alpha = 0.12f))

                    val fillFraction = holdProgress.value.coerceIn(0f, 1f)
                    if (fillFraction > 0f) {
                        clipPath(path = facePath) {
                            drawRect(
                                color = colors.errorSick,
                                topLeft = Offset.Zero,
                                size = Size(size.width * fillFraction, cardHeight)
                            )
                        }
                    }

                    val strokePx = borderWidth.toPx()
                    if (strokePx > 0f) {
                        val insetWidth = (size.width - strokePx).coerceAtLeast(0f)
                        val insetHeight = (cardHeight - strokePx).coerceAtLeast(0f)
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
                }
            }
            .padding(bottom = ledgeHeight),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationY = pressOffsetPxState.value },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "HOLD GIVE UP",
                style = typography.buttonLabel,
                color = colors.errorSick,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .drawWithContent {
                        val splitX = size.width * holdProgress.value.coerceIn(0f, 1f)
                        clipRect(left = splitX) {
                            this@drawWithContent.drawContent()
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            )
            Text(
                text = "HOLD GIVE UP",
                style = typography.buttonLabel,
                color = colors.onPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .matchParentSize()
                    .drawWithContent {
                        val splitX = size.width * holdProgress.value.coerceIn(0f, 1f)
                        if (splitX > 0f) {
                            clipRect(right = splitX) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun GiveUpWarningDialog(
    companionName: String?,
    isSoloRecoveryMode: Boolean,
    willBecomeSick: Boolean,
    hasConsumedBait: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography

    Dialog(onDismissRequest = onDismiss) {
        PurrCard(
            emphasized = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "GIVE UP FOCUS?",
                    style = typography.headlineScreen,
                    color = colors.errorSick
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (isSoloRecoveryMode || companionName == null) {
                        "You are in Solo Recovery Mode (0 HP penalty), but this session will be recorded as GIVEN UP with 0 Fish Coins."
                    } else {
                        "Giving up now will deduct -${EconomyConfig.GIVE_UP_HP_PENALTY} HP from $companionName and award 0 Fish Coins."
                    },
                    style = typography.bodyRegular,
                    color = colors.textPrimary
                )
                if (willBecomeSick && companionName != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Warning: $companionName will drop to 0 HP (SICK) and be locked until cured with Cat Food!",
                        style = typography.bodyRegular,
                        color = colors.errorSick
                    )
                }
                if (hasConsumedBait) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Any bait used at start will NOT be refunded.",
                        style = typography.bodyRegular,
                        color = colors.textSecondary
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PurrButton(
                        onClick = onDismiss,
                        variant = PurrButtonVariant.Outline,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Text(
                            text = "KEEP GOING",
                            textAlign = TextAlign.Center
                        )
                    }
                    PurrButton(
                        onClick = onConfirm,
                        variant = PurrButtonVariant.Danger,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Text(
                            text = "GIVE UP",
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FocusSessionIdleLightPreview() {
    val sampleCat = CompanionCatOption(
        ownedCatId = 1L,
        catId = 1,
        name = "Mochi",
        rarity = CatRarity.BASIC,
        healthPoint = 100,
        healthStatus = CatHealthStatus.HEALTHY,
        isSelectable = true
    )
    PurrmodoroTheme(darkTheme = false) {
        FocusSessionScreen(
            uiState = FocusSessionUiState(
                timerStatus = TimerStatus.IDLE,
                sessionMode = SessionMode.FOCUS,
                plannedMinutes = 25,
                formattedRemaining = "25:00",
                linkedTask = FocusTaskSummary(
                    taskId = 1L,
                    title = "Review Kotlin Coroutines",
                    totalFocusedMinutes = 25,
                    tagName = "Study"
                ),
                availableCats = listOf(sampleCat),
                selectedCompanion = sampleCat,
                baitChips = listOf(
                    BaitChipUi(BaitTier.NONE, "None", null, 0, isSelected = true, isEnabled = true),
                    BaitChipUi(BaitTier.NORMAL_BAIT, "Normal", 2L, 2, isSelected = false, isEnabled = true),
                    BaitChipUi(BaitTier.PREMIUM_BAIT, "Premium", 3L, 1, isSelected = false, isEnabled = true)
                ),
                baitDropRateSummary = "Base cat drop: 20% (+streak bonus)"
            ),
            onEvent = {},
            onOpenCafeForCure = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FocusSessionRunningDarkPreview() {
    val sampleCat = CompanionCatOption(
        ownedCatId = 2L,
        catId = 2,
        name = "Matcha",
        rarity = CatRarity.EPIC,
        healthPoint = 20,
        healthStatus = CatHealthStatus.HEALTHY,
        isSelectable = true
    )
    PurrmodoroTheme(darkTheme = true) {
        FocusSessionScreen(
            uiState = FocusSessionUiState(
                timerStatus = TimerStatus.RUNNING,
                sessionMode = SessionMode.FOCUS,
                plannedMinutes = 25,
                progressFraction = 0.72f,
                formattedRemaining = "18:04",
                isInGracePeriod = false,
                availableCats = listOf(sampleCat),
                selectedCompanion = sampleCat,
                isSoloRecoveryMode = false
            ),
            onEvent = {},
            onOpenCafeForCure = {}
        )
    }
}
