package com.purrmodoro.app.feature.cafe.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.SpriteMapper
import com.purrmodoro.app.core.ui.components.CatHpBar
import com.purrmodoro.app.core.ui.components.CatSprite
import com.purrmodoro.app.core.ui.components.CoinBadge
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.PurrButtonVariant
import com.purrmodoro.app.domain.model.CafeSlot
import com.purrmodoro.app.domain.model.CafeSlotStatus
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatHealthStatus
import com.purrmodoro.app.domain.model.CatPose
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.OwnedCat
import com.purrmodoro.app.domain.model.SpriteKey
import com.purrmodoro.app.domain.model.StoreItemType
import com.purrmodoro.app.feature.cafe.viewmodel.CafeActiveTimerPill
import com.purrmodoro.app.feature.cafe.viewmodel.CafeDrawerTab
import com.purrmodoro.app.feature.cafe.viewmodel.CafeUiEvent
import com.purrmodoro.app.feature.cafe.viewmodel.CafeUiState
import com.purrmodoro.app.feature.cafe.viewmodel.PetReactionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val CAFE_FEEDBACK_AUTO_DISMISS_MS = 2_500L
private const val CAT_BASE_SPRITE_PIXELS = 32f

@Composable
fun CafeScreen(
    uiState: CafeUiState,
    onEvent: (CafeUiEvent) -> Unit,
    onNavigateToStats: () -> Unit,
    onStartFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        onEvent(CafeUiEvent.OnEnterCafe)
    }

    LaunchedEffect(uiState.feedbackMessage) {
        if (uiState.feedbackMessage != null) {
            delay(CAFE_FEEDBACK_AUTO_DISMISS_MS)
            onEvent(CafeUiEvent.OnConsumeFeedbackMessage)
        }
    }

    val haptic = LocalHapticFeedback.current
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes

    val displaySlots = remember(uiState.cafeSlots) {
        if (uiState.cafeSlots.isNotEmpty()) {
            uiState.cafeSlots.sortedBy { it.slotNumber }
        } else {
            EconomyConfig.CAFE_SLOT_ANCHORS.values
                .sortedBy { it.slotNumber }
                .map { anchor ->
                    CafeSlot(
                        slotNumber = anchor.slotNumber,
                        ownedCat = null,
                        status = CafeSlotStatus.EMPTY,
                        anchorX = anchor.anchorX,
                        anchorY = anchor.anchorY
                    )
                }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // 1. Full-bleed horizontally pannable Cafe canvas + 3 image-anchored CafeSlots
        CafePannableRoom(
            slots = displaySlots,
            activePetReactions = uiState.activePetReactions,
            onTapCatInSlot = { slotNumber ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onEvent(CafeUiEvent.OnTapCatInSlot(slotNumber))
            },
            onTapEmptySlot = { slotNumber ->
                onEvent(CafeUiEvent.OnTapEmptySlot(slotNumber))
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Fixed Floating Top-Left HUD (Streak, CoinBadge, HP status pill)
        CafeTopLeftHud(
            streakDays = uiState.streakDays,
            walletBalance = uiState.walletBalance,
            ownedCats = uiState.ownedCats,
            healthyCatCount = uiState.healthyCatCount,
            sickCatCount = uiState.sickCatCount,
            onStreakClick = onNavigateToStats,
            onCoinClick = { onEvent(CafeUiEvent.OnOpenShopDrawer) },
            onHealthClick = { onEvent(CafeUiEvent.OnOpenHealthModal) },
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(start = 12.dp, top = 12.dp)
        )

        // 3. Fixed Floating Top-Right HUD (Single MENU button with ErrorSick dot)
        CafeTopRightMenuButton(
            hasSickCats = uiState.sickCatCount > 0,
            onClick = { onEvent(CafeUiEvent.OnOpenMenuDrawer) },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(end = 12.dp, top = 12.dp)
        )

        // 4. Transient feedback pill + Bottom-Center Floating CTA (FOCUS NOW / Active Timer Return Pill)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(
                visible = uiState.feedbackMessage != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val message = uiState.feedbackMessage.orEmpty()
                Surface(
                    shape = shapes.pill,
                    color = colors.surface.copy(alpha = 0.96f),
                    border = BorderStroke(1.5.dp, colors.textPrimary),
                    shadowElevation = 0.dp
                ) {
                    Text(
                        text = message,
                        style = typography.bodyRegular,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            CafeBottomFocusCta(
                activeTimerPill = uiState.activeTimerPill,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onStartFocus()
                }
            )
        }
    }

    // Phase 2 modal/drawer preview hosts (replaced by UnifiedCafeDrawer & CatHealthModal in Issue #11)
    if (uiState.isDrawerOpen) {
        CafeDrawerPreviewHost(
            activeTab = uiState.activeDrawerTab,
            pendingTargetSlotNumber = uiState.pendingTargetSlotNumber,
            walletBalance = uiState.walletBalance,
            onSelectTab = { onEvent(CafeUiEvent.OnSelectDrawerTab(it)) },
            onDismiss = { onEvent(CafeUiEvent.OnDismissDrawer) }
        )
    }

    if (uiState.isHealthModalOpen) {
        CafeHealthModalPreviewHost(
            slots = displaySlots,
            ownedCats = uiState.ownedCats,
            onDismiss = { onEvent(CafeUiEvent.OnDismissHealthModal) }
        )
    }

    val curePromptCat = uiState.promptCureForCatId?.let { targetId ->
        uiState.ownedCats.firstOrNull { it.ownedCatId == targetId }
    }
    if (curePromptCat != null) {
        val catFoodCount = uiState.storeInventory
            .firstOrNull { it.type == StoreItemType.CAT_FOOD }
            ?.ownedQuantity
            ?: 0
        SickCatCurePromptDialog(
            cat = curePromptCat,
            catFoodCount = catFoodCount,
            onCure = { onEvent(CafeUiEvent.OnCureOrHealCat(curePromptCat.ownedCatId)) },
            onOpenShop = { onEvent(CafeUiEvent.OnOpenShopDrawer) },
            onDismiss = { onEvent(CafeUiEvent.OnDismissCurePrompt) }
        )
    }
}

@Composable
private fun CafePannableRoom(
    slots: List<CafeSlot>,
    activePetReactions: Map<Int, PetReactionState>,
    onTapCatInSlot: (Int) -> Unit,
    onTapEmptySlot: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val cafeBgBitmap = ImageBitmap.imageResource(SpriteMapper.drawableRes(SpriteKey.BG_CAFE))
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    var hasCenteredInitially by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier) {
        val viewportWidthPx = constraints.maxWidth.coerceAtLeast(1)
        val viewportHeightPx = constraints.maxHeight.coerceAtLeast(1)

        val imgWidthPx = cafeBgBitmap.width.toFloat().coerceAtLeast(1f)
        val imgHeightPx = cafeBgBitmap.height.toFloat().coerceAtLeast(1f)
        val pixelScale = maxOf(
            viewportWidthPx.toFloat() / imgWidthPx,
            viewportHeightPx.toFloat() / imgHeightPx
        )

        val bgWidthPx = (imgWidthPx * pixelScale).roundToInt().coerceAtLeast(viewportWidthPx)
        val bgHeightPx = (imgHeightPx * pixelScale).roundToInt().coerceAtLeast(viewportHeightPx)
        val bgWidthDp = with(density) { bgWidthPx.toDp() }
        val bgHeightDp = with(density) { bgHeightPx.toDp() }

        val slot1AnchorX = slots.firstOrNull { it.slotNumber == 1 }?.anchorX
            ?: EconomyConfig.CAFE_SLOT_ANCHORS[1]?.anchorX
            ?: 0.50f

        LaunchedEffect(bgWidthPx, viewportWidthPx, hasCenteredInitially) {
            if (!hasCenteredInitially && bgWidthPx > viewportWidthPx) {
                val maxScroll = (bgWidthPx - viewportWidthPx).coerceAtLeast(0)
                val targetScroll = (bgWidthPx * slot1AnchorX - viewportWidthPx / 2f)
                    .roundToInt()
                    .coerceIn(0, maxScroll)
                scrollState.scrollTo(targetScroll)
                hasCenteredInitially = true
            }
        }

        val catSpriteSizeDp = with(density) { (CAT_BASE_SPRITE_PIXELS * pixelScale).toDp() }
            .coerceIn(88.dp, 128.dp)
        val slotColumnWidthDp = (catSpriteSizeDp + 16.dp).coerceAtLeast(120.dp)
        val slotHalfWidthPx = with(density) { (slotColumnWidthDp / 2f).roundToPx() }
        val catSpriteHeightPx = with(density) { catSpriteSizeDp.roundToPx() }
        val emptySlotHeightPx = with(density) { 84.dp.roundToPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(scrollState)
        ) {
            Box(
                modifier = Modifier.size(width = bgWidthDp, height = bgHeightDp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawImage(
                        image = cafeBgBitmap,
                        dstSize = IntSize(
                            width = size.width.roundToInt().coerceAtLeast(1),
                            height = size.height.roundToInt().coerceAtLeast(1)
                        ),
                        filterQuality = FilterQuality.None
                    )
                }

                slots.forEach { slot ->
                    val anchorXPx = (slot.anchorX * bgWidthPx).roundToInt()
                    val anchorYPx = (slot.anchorY * bgHeightPx).roundToInt()
                    val offsetX = (anchorXPx - slotHalfWidthPx)
                        .coerceIn(0, (bgWidthPx - slotHalfWidthPx * 2).coerceAtLeast(0))

                    if (slot.ownedCat != null && slot.status != CafeSlotStatus.EMPTY) {
                        val offsetY = (anchorYPx - catSpriteHeightPx).coerceAtLeast(0)
                        OccupiedCafeSlotNode(
                            slot = slot,
                            cat = slot.ownedCat,
                            petReaction = activePetReactions[slot.slotNumber],
                            spriteSize = catSpriteSizeDp,
                            slotWidth = slotColumnWidthDp,
                            onTap = { onTapCatInSlot(slot.slotNumber) },
                            modifier = Modifier.offset { IntOffset(x = offsetX, y = offsetY) }
                        )
                    } else {
                        val offsetY = (anchorYPx - emptySlotHeightPx).coerceAtLeast(0)
                        EmptyCafeSlotNode(
                            slotNumber = slot.slotNumber,
                            slotWidth = slotColumnWidthDp,
                            onTap = { onTapEmptySlot(slot.slotNumber) },
                            modifier = Modifier.offset { IntOffset(x = offsetX, y = offsetY) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OccupiedCafeSlotNode(
    slot: CafeSlot,
    cat: OwnedCat,
    petReaction: PetReactionState?,
    spriteSize: Dp,
    slotWidth: Dp,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes
    val isSick = slot.status == CafeSlotStatus.SICK || cat.healthStatus == CatHealthStatus.SICK

    val activePose = when {
        petReaction != null -> petReaction.pose
        isSick -> CatPose.IDLE
        slot.status == CafeSlotStatus.SLEEP -> CatPose.SLEEP
        else -> CatPose.IDLE
    }

    val animationSpec = CatCatalog.animationFor(cat.catId, activePose)
        ?: CatCatalog.animationFor(cat.catId, CatPose.IDLE)
        ?: return

    val spriteOverlayKey = when {
        petReaction != null && isSick -> petReaction.overlayKey
        petReaction != null -> null // Floating hearts animate smoothly above healthy cat
        !isSick && slot.status == CafeSlotStatus.SLEEP -> SpriteKey.OVERLAY_SLEEP_ZZZ
        else -> null
    }

    val interactionSource = remember { MutableInteractionSource() }
    val slotAccessibilityLabel = buildString {
        append(cat.species.name)
        append(", ")
        if (isSick) {
            append("Sick, 0 HP")
        } else {
            append("${cat.healthPoint} HP")
        }
    }

    Column(
        modifier = modifier
            .width(slotWidth)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .semantics { contentDescription = slotAccessibilityLabel }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onTap
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            CatSprite(
                spec = animationSpec,
                size = spriteSize,
                isSick = isSick,
                showSickOverlay = isSick,
                overlayKey = spriteOverlayKey,
                contentDescription = cat.species.name
            )

            if (petReaction != null && !isSick && petReaction.overlayKey == SpriteKey.OVERLAY_PET_HEARTS) {
                FloatingReactionOverlay(
                    overlayKey = petReaction.overlayKey,
                    reactionToken = petReaction.triggeredAtToken,
                    size = spriteSize * 0.34f,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Compact cat nameplate + HP bar directly under the sprite (no "Tap to pet!" prompt)
        Surface(
            shape = shapes.small,
            color = colors.surface.copy(alpha = 0.92f),
            border = BorderStroke(
                width = if (isSick) 1.5.dp else 1.dp,
                color = if (isSick) colors.errorSick else colors.textPrimary
            ),
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = cat.species.name,
                        style = typography.bodyRegular,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSick) {
                        Text(
                            text = "SICK",
                            style = typography.labelBadge,
                            color = colors.errorSick,
                            maxLines = 1
                        )
                    } else if (slot.status == CafeSlotStatus.SLEEP) {
                        Text(
                            text = "ZZZ",
                            style = typography.labelBadge,
                            color = colors.textSecondary,
                            maxLines = 1
                        )
                    }
                }
                CatHpBar(
                    healthPoint = cat.healthPoint,
                    maxHealthPoint = EconomyConfig.MAX_CAT_HP,
                    barHeight = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun FloatingReactionOverlay(
    overlayKey: SpriteKey,
    reactionToken: Long,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val bitmap = ImageBitmap.imageResource(SpriteMapper.drawableRes(overlayKey))
    val offsetYDp = remember(reactionToken) { Animatable(0f) }
    val alphaAnim = remember(reactionToken) { Animatable(1f) }

    LaunchedEffect(reactionToken) {
        offsetYDp.snapTo(0f)
        alphaAnim.snapTo(1f)
        launch {
            offsetYDp.animateTo(
                targetValue = -22f,
                animationSpec = tween(durationMillis = 1_100)
            )
        }
        launch {
            delay(500L)
            alphaAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 600)
            )
        }
    }

    Canvas(
        modifier = modifier
            .offset(y = offsetYDp.value.dp)
            .alpha(alphaAnim.value)
            .size(size)
    ) {
        drawImage(
            image = bitmap,
            dstSize = IntSize(
                width = this.size.width.roundToInt().coerceAtLeast(1),
                height = this.size.height.roundToInt().coerceAtLeast(1)
            ),
            filterQuality = FilterQuality.None
        )
    }
}

@Composable
private fun EmptyCafeSlotNode(
    slotNumber: Int,
    slotWidth: Dp,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes
    val borderColor = colors.textSecondary

    Box(
        modifier = modifier
            .width(slotWidth)
            .height(84.dp)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(shapes.medium)
            .background(colors.surface.copy(alpha = 0.80f))
            .clickable(role = Role.Button, onClick = onTap)
            .semantics { contentDescription = "Empty Cafe Slot $slotNumber, tap to place cat" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 1.5.dp.toPx()
            val radiusPx = 12.dp.toPx()
            drawRoundRect(
                color = borderColor,
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(
                    width = strokePx,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                )
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = "+",
                style = typography.headlineScreen,
                color = colors.textPrimary
            )
            Text(
                text = "Place cat",
                style = typography.labelBadge,
                color = colors.textPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CafeTopLeftHud(
    streakDays: Int,
    walletBalance: Int,
    ownedCats: List<OwnedCat>,
    healthyCatCount: Int,
    sickCatCount: Int,
    onStreakClick: () -> Unit,
    onCoinClick: () -> Unit,
    onHealthClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes

    val totalCats = ownedCats.size.coerceAtLeast(healthyCatCount + sickCatCount)
    val aggregateHp = if (ownedCats.isNotEmpty()) {
        ownedCats.sumOf { it.healthPoint } / ownedCats.size
    } else {
        EconomyConfig.MAX_CAT_HP
    }
    val hpSummaryText = when {
        sickCatCount > 0 -> "$sickCatCount Sick!"
        totalCats > 0 -> "$healthyCatCount/$totalCats Healthy"
        else -> "Healthy"
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Row 1: Streak Pill + CoinBadge
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    onClick = onStreakClick,
                    shape = shapes.pill,
                    color = colors.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.5.dp, colors.textPrimary),
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(colors.accentCoin)
                        )
                        Text(
                            text = "${streakDays}d",
                            style = typography.labelBadge,
                            color = colors.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            CoinBadge(
                balance = walletBalance,
                onClick = onCoinClick
            )
        }

        // Row 2: Compact HP Status Pill
        Box(
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Surface(
                onClick = onHealthClick,
                shape = shapes.pill,
                color = colors.surface.copy(alpha = 0.94f),
                border = BorderStroke(
                    width = 1.5.dp,
                    color = if (sickCatCount > 0) colors.errorSick else colors.textPrimary
                ),
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "HP",
                        style = typography.labelBadge,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                    CatHpBar(
                        healthPoint = if (sickCatCount > 0 && healthyCatCount == 0) 0 else aggregateHp,
                        maxHealthPoint = EconomyConfig.MAX_CAT_HP,
                        barHeight = 6.dp,
                        modifier = Modifier.width(36.dp)
                    )
                    Text(
                        text = hpSummaryText,
                        style = typography.labelBadge,
                        color = if (sickCatCount > 0) colors.errorSick else colors.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CafeTopRightMenuButton(
    hasSickCats: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes

    Box(
        modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            shape = shapes.medium,
            color = colors.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.5.dp, colors.textPrimary),
            shadowElevation = 0.dp
        ) {
            Text(
                text = "MENU",
                style = typography.labelBadge,
                color = colors.textPrimary,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }

        if (hasSickCats) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(colors.errorSick)
                    .border(1.5.dp, colors.surface, CircleShape)
            )
        }
    }
}

@Composable
private fun CafeBottomFocusCta(
    activeTimerPill: CafeActiveTimerPill?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes

    val (label, variant) = if (activeTimerPill == null) {
        "FOCUS NOW" to PurrButtonVariant.Primary
    } else {
        val text = when {
            !activeTimerPill.isRunning -> "PAUSED · ${activeTimerPill.formattedRemaining}"
            activeTimerPill.isBreak -> "BREAK · ${activeTimerPill.formattedRemaining}"
            else -> "FOCUSING · ${activeTimerPill.formattedRemaining}"
        }
        val buttonVariant = when {
            !activeTimerPill.isRunning -> PurrButtonVariant.Outline
            activeTimerPill.isBreak -> PurrButtonVariant.Secondary
            else -> PurrButtonVariant.Primary
        }
        text to buttonVariant
    }

    PurrButton(
        onClick = onClick,
        variant = variant,
        shape = shapes.large,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        modifier = modifier.widthIn(min = 224.dp)
    ) {
        Text(
            text = label,
            style = typography.headlineScreen,
            maxLines = 1
        )
    }
}

@Composable
private fun CafeDrawerPreviewHost(
    activeTab: CafeDrawerTab,
    pendingTargetSlotNumber: Int?,
    walletBalance: Int,
    onSelectTab: (CafeDrawerTab) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography

    val title = when (activeTab) {
        CafeDrawerTab.CATDEX -> "CATDEX"
        CafeDrawerTab.SHOP -> "SHOP"
        CafeDrawerTab.BAG -> "BAG"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = title, style = typography.headlineScreen, color = colors.textPrimary)
                CoinBadge(balance = walletBalance)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CafeDrawerTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        Surface(
                            onClick = { onSelectTab(tab) },
                            shape = PurrmodoroTheme.shapes.small,
                            color = if (selected) colors.primary else colors.surfaceSubtle,
                            border = BorderStroke(1.dp, if (selected) colors.primary else colors.border),
                            shadowElevation = 0.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .padding(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = tab.name,
                                    style = typography.labelBadge,
                                    color = if (selected) colors.onPrimary else colors.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                val bodyText = when {
                    activeTab == CafeDrawerTab.CATDEX && pendingTargetSlotNumber != null ->
                        "Selecting a healthy cat for Slot $pendingTargetSlotNumber. Full Unified Cafe Drawer ships in Issue #11."

                    activeTab == CafeDrawerTab.CATDEX ->
                        "Catdex grid (Mochi, Matcha, Yuzu) and 2-way slot actions ship in Issue #11."

                    activeTab == CafeDrawerTab.SHOP ->
                        "Shop items (Cat Food 30c, Normal Bait 75c, Premium Bait 150c) ship in Issue #11."

                    else ->
                        "Bag inventory and Cat Food usage ship in Issue #11."
                }
                Text(text = bodyText, style = typography.bodyRegular, color = colors.textPrimary)
            }
        },
        confirmButton = {
            PurrButton(onClick = onDismiss, variant = PurrButtonVariant.Outline) {
                Text(text = "Close", style = typography.labelBadge)
            }
        }
    )
}

@Composable
private fun CafeHealthModalPreviewHost(
    slots: List<CafeSlot>,
    ownedCats: List<OwnedCat>,
    onDismiss: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textPrimary,
        title = {
            Text(text = "CAT HEALTH", style = typography.headlineScreen, color = colors.textPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                slots.forEach { slot ->
                    val cat = slot.ownedCat
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (cat != null) {
                                "Slot ${slot.slotNumber}: ${cat.species.name} (${cat.healthPoint} HP)"
                            } else {
                                "Slot ${slot.slotNumber}: Empty"
                            },
                            style = typography.bodyRegular,
                            color = if (cat?.healthStatus == CatHealthStatus.SICK) {
                                colors.errorSick
                            } else {
                                colors.textPrimary
                            }
                        )
                        if (cat != null) {
                            CatHpBar(
                                healthPoint = cat.healthPoint,
                                maxHealthPoint = EconomyConfig.MAX_CAT_HP,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                val unassignedSick = ownedCats.filter { cat ->
                    cat.healthStatus == CatHealthStatus.SICK &&
                        slots.none { it.ownedCat?.ownedCatId == cat.ownedCatId }
                }
                if (unassignedSick.isNotEmpty()) {
                    Text(
                        text = "Unassigned sick cats: ${unassignedSick.joinToString { it.species.name }}",
                        style = typography.bodyRegular,
                        color = colors.errorSick
                    )
                }
                Text(
                    text = "Full Cat Health Modal cure/heal actions ship in Issue #11.",
                    style = typography.bodyRegular,
                    color = colors.textSecondary
                )
            }
        },
        confirmButton = {
            PurrButton(onClick = onDismiss, variant = PurrButtonVariant.Outline) {
                Text(text = "Close", style = typography.labelBadge)
            }
        }
    )
}

@Composable
private fun SickCatCurePromptDialog(
    cat: OwnedCat,
    catFoodCount: Int,
    onCure: () -> Unit,
    onOpenShop: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = "${cat.species.name} is SICK!",
                style = typography.titleCard,
                color = colors.errorSick
            )
        },
        text = {
            Text(
                text = "${cat.species.name} is at 0 HP and locked in its Cafe slot. Cure with 1 Cat Food to restore 100 HP.",
                style = typography.bodyRegular,
                color = colors.textPrimary
            )
        },
        confirmButton = {
            if (catFoodCount > 0) {
                PurrButton(onClick = onCure, variant = PurrButtonVariant.Secondary) {
                    Text(text = "Cure (1 Food)", style = typography.labelBadge)
                }
            } else {
                PurrButton(onClick = onOpenShop, variant = PurrButtonVariant.Primary) {
                    Text(
                        text = "Buy Cat Food (${EconomyConfig.PRICE_CAT_FOOD}c)",
                        style = typography.labelBadge
                    )
                }
            }
        },
        dismissButton = {
            PurrButton(onClick = onDismiss, variant = PurrButtonVariant.Outline) {
                Text(text = "Later", style = typography.labelBadge)
            }
        }
    )
}

@Preview(showBackground = true, widthDp = 390, heightDp = 760)
@Composable
private fun CafeScreenLightPreview() {
    val mochi = OwnedCat(
        ownedCatId = 1L,
        catId = 1,
        species = CatCatalog.getById(1)!!,
        healthStatus = CatHealthStatus.HEALTHY,
        healthPoint = 100,
        unlockedTimeEpochMs = 0L
    )
    PurrmodoroTheme(darkTheme = false) {
        CafeScreen(
            uiState = CafeUiState(
                walletBalance = 150,
                streakDays = 3,
                ownedCats = listOf(mochi),
                healthyCatCount = 1,
                sickCatCount = 0,
                cafeSlots = listOf(
                    CafeSlot(1, mochi, CafeSlotStatus.IDLE, 0.50f, 0.72f),
                    CafeSlot(2, null, CafeSlotStatus.EMPTY, 0.24f, 0.72f),
                    CafeSlot(3, null, CafeSlotStatus.EMPTY, 0.76f, 0.72f)
                )
            ),
            onEvent = {},
            onNavigateToStats = {},
            onStartFocus = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 760)
@Composable
private fun CafeScreenDarkSickPreview() {
    val sickMochi = OwnedCat(
        ownedCatId = 1L,
        catId = 1,
        species = CatCatalog.getById(1)!!,
        healthStatus = CatHealthStatus.SICK,
        healthPoint = 0,
        unlockedTimeEpochMs = 0L
    )
    PurrmodoroTheme(darkTheme = true) {
        CafeScreen(
            uiState = CafeUiState(
                walletBalance = 20,
                streakDays = 0,
                ownedCats = listOf(sickMochi),
                healthyCatCount = 0,
                sickCatCount = 1,
                cafeSlots = listOf(
                    CafeSlot(1, sickMochi, CafeSlotStatus.SICK, 0.50f, 0.72f),
                    CafeSlot(2, null, CafeSlotStatus.EMPTY, 0.24f, 0.72f),
                    CafeSlot(3, null, CafeSlotStatus.EMPTY, 0.76f, 0.72f)
                ),
                activeTimerPill = CafeActiveTimerPill(
                    isRunning = true,
                    isBreak = false,
                    formattedRemaining = "18:42"
                )
            ),
            onEvent = {},
            onNavigateToStats = {},
            onStartFocus = {}
        )
    }
}
