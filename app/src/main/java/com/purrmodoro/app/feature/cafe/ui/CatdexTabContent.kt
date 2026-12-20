package com.purrmodoro.app.feature.cafe.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.components.CatHpBar
import com.purrmodoro.app.core.ui.components.CatSprite
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.PurrButtonVariant
import com.purrmodoro.app.core.ui.components.PurrCard
import com.purrmodoro.app.core.ui.components.RarityBadge
import com.purrmodoro.app.core.ui.components.retroLedgeSurface
import com.purrmodoro.app.domain.model.CafeSlot
import com.purrmodoro.app.domain.model.CafeSlotStatus
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatHealthStatus
import com.purrmodoro.app.domain.model.CatPose
import com.purrmodoro.app.domain.model.CatSpecies
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.OwnedCat
import com.purrmodoro.app.domain.model.StoreItemType
import com.purrmodoro.app.domain.model.StoreItemWithInventory
import com.purrmodoro.app.feature.cafe.viewmodel.CafeDrawerTab
import com.purrmodoro.app.feature.cafe.viewmodel.CafeUiEvent

@Composable
internal fun CatdexTabContent(
    ownedCats: List<OwnedCat>,
    cafeSlots: List<CafeSlot>,
    storeInventory: List<StoreItemWithInventory>,
    pendingTargetSlotNumber: Int?,
    onEvent: (CafeUiEvent) -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes

    val ownedByCatId = remember(ownedCats) {
        ownedCats.associateBy { it.catId }
    }
    val slotByOwnedCatId = remember(cafeSlots) {
        cafeSlots
            .mapNotNull { slot -> slot.ownedCat?.let { cat -> cat.ownedCatId to slot } }
            .toMap()
    }
    val catFoodQuantity = remember(storeInventory) {
        storeInventory
            .firstOrNull { it.type == StoreItemType.CAT_FOOD }
            ?.ownedQuantity
            ?: 0
    }

    var detailCatId by remember { mutableStateOf<Int?>(null) }

    // Banner when opened from an empty CafeSlot ("+ Place cat")
    val pendingSlot = pendingTargetSlotNumber
    if (pendingSlot != null) {
        Surface(
            shape = shapes.medium,
            color = colors.surfaceSubtle,
            border = BorderStroke(1.5.dp, colors.primary),
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Select a healthy cat for Slot $pendingSlot",
                    style = typography.bodyRegular,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${ownedCats.size}/${CatCatalog.species.size}",
                    style = typography.labelBadge,
                    color = colors.primary
                )
            }
        }
    }

    // 3-column Catdex Grid (Mochi, Matcha, Yuzu) — equal height cells
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CatCatalog.species.forEach { species ->
            val ownedCat = ownedByCatId[species.catId]
            val occupiedSlot = ownedCat?.let { slotByOwnedCatId[it.ownedCatId] }
            val isSelected = detailCatId == species.catId

            CatdexGridCell(
                species = species,
                ownedCat = ownedCat,
                occupiedSlotNumber = occupiedSlot?.slotNumber,
                isSelected = isSelected,
                onClick = {
                    if (pendingSlot != null && ownedCat != null && ownedCat.healthStatus != CatHealthStatus.SICK) {
                        onEvent(CafeUiEvent.OnPlaceOrSwapCat(ownedCat.ownedCatId, pendingSlot))
                    } else {
                        detailCatId = species.catId
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }

    // Modal Dialog for inspecting/managing the tapped cat (scales cleanly as more cats are added)
    val activeDetailId = detailCatId
    if (activeDetailId != null) {
        val selectedOwnedCat = ownedByCatId[activeDetailId]
        val lockedSpecies = CatCatalog.getById(activeDetailId)

        Dialog(onDismissRequest = { detailCatId = null }) {
            if (selectedOwnedCat != null) {
                SelectedCatActionCard(
                    cat = selectedOwnedCat,
                    occupiedSlot = slotByOwnedCatId[selectedOwnedCat.ownedCatId],
                    allSlots = cafeSlots,
                    catFoodQuantity = catFoodQuantity,
                    onEvent = { event ->
                        onEvent(event)
                        if (event is CafeUiEvent.OnSelectDrawerTab) {
                            detailCatId = null
                        }
                    },
                    onDismiss = { detailCatId = null }
                )
            } else if (lockedSpecies != null) {
                PurrCard(
                    emphasized = true,
                    containerColor = colors.surface,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "???",
                                style = typography.titleCard,
                                color = colors.textPrimary
                            )
                            RarityBadge(rarity = lockedSpecies.rarity)
                        }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(shapes.small)
                                .clickable(role = Role.Button, onClick = { detailCatId = null }),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "×",
                                style = typography.headlineScreen,
                                color = colors.textPrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Complete Focus sessions with a healthy companion (and optional Bait) to discover this cat!",
                        style = typography.bodyRegular,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun CatdexGridCell(
    species: CatSpecies,
    ownedCat: OwnedCat?,
    occupiedSlotNumber: Int?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes
    val isSick = ownedCat?.healthStatus == CatHealthStatus.SICK
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val ledgeHeight = 3.dp
    val targetPressPx = with(LocalDensity.current) { if (isPressed) 2.dp.toPx() else 0f }
    val pressOffsetPxState = animateFloatAsState(
        targetValue = targetPressPx,
        animationSpec = tween(durationMillis = 60),
        label = "CatdexCellPressOffset"
    )

    val isActive = isSelected && ownedCat != null
    val isEmphasized = isSelected && ownedCat == null
    val borderColor = when {
        isActive -> colors.primary
        isEmphasized -> colors.inkBorder
        else -> colors.border
    }
    val ledgeColor = when {
        isActive -> colors.primary
        isEmphasized -> colors.surfaceLedge
        else -> colors.border
    }
    val borderWidth = if (isActive || isEmphasized) 2.dp else 1.5.dp
    val containerColor = if (ownedCat != null) colors.surface else colors.surfaceSubtle

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 160.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .retroLedgeSurface(
                shape = shapes.medium,
                containerColor = containerColor,
                borderColor = borderColor,
                ledgeColor = ledgeColor,
                borderWidth = borderWidth,
                ledgeHeight = ledgeHeight,
                pressOffsetPx = { pressOffsetPxState.value }
            )
            .padding(bottom = ledgeHeight)
    ) {
        // Tactile card face content that depresses smoothly via GPU graphicsLayer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .graphicsLayer { translationY = pressOffsetPxState.value }
                .padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (ownedCat != null) {
                val spec = CatCatalog.animationFor(species.catId, CatPose.IDLE_SIT)
                if (spec != null) {
                    CatSprite(
                        spec = spec,
                        size = 56.dp,
                        isSick = isSick,
                        showSickOverlay = isSick,
                        contentDescription = species.name
                    )
                }
                Text(
                    text = species.name,
                    style = typography.bodyRegular,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                RarityBadge(rarity = species.rarity)
                CatHpBar(
                    healthPoint = ownedCat.healthPoint,
                    maxHealthPoint = EconomyConfig.MAX_CAT_HP,
                    barHeight = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                val (statusLabel, statusColor) = when {
                    isSick -> "SICK" to colors.errorSick
                    occupiedSlotNumber != null -> "Slot $occupiedSlotNumber" to colors.primary
                    else -> "Available" to colors.secondary
                }
                Text(
                    text = statusLabel,
                    style = typography.labelBadge,
                    color = statusColor,
                    maxLines = 1
                )
            } else {
                // Locked silhouette
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(shapes.small)
                        .background(colors.border.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "?",
                        style = typography.headlineScreen,
                        color = colors.textSecondary
                    )
                }
                Text(
                    text = "???",
                    style = typography.bodyRegular,
                    color = colors.textSecondary,
                    maxLines = 1
                )
                RarityBadge(rarity = species.rarity)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Locked",
                    style = typography.labelBadge,
                    color = colors.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SelectedCatActionCard(
    cat: OwnedCat,
    occupiedSlot: CafeSlot?,
    allSlots: List<CafeSlot>,
    catFoodQuantity: Int,
    onEvent: (CafeUiEvent) -> Unit,
    onDismiss: (() -> Unit)? = null
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes
    val isSick = cat.healthStatus == CatHealthStatus.SICK
    val isInjured = !isSick && cat.healthPoint < EconomyConfig.MAX_CAT_HP

    PurrCard(
        emphasized = true,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CatCatalog.animationFor(cat.catId, CatPose.IDLE_SIT)?.let { spec ->
                CatSprite(
                    spec = spec,
                    size = 64.dp,
                    isSick = isSick,
                    showSickOverlay = isSick,
                    contentDescription = cat.species.name
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = cat.species.name,
                            style = typography.titleCard,
                            color = colors.textPrimary
                        )
                        RarityBadge(rarity = cat.species.rarity)
                    }
                    if (onDismiss != null) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(shapes.small)
                                .clickable(role = Role.Button, onClick = onDismiss),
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

                val statusText = when {
                    isSick && occupiedSlot != null -> "Slot ${occupiedSlot.slotNumber} · SICK (0 HP)"
                    isSick -> "Unassigned · SICK (0 HP)"
                    occupiedSlot != null -> "Placed in Slot ${occupiedSlot.slotNumber} · ${cat.healthPoint} HP"
                    else -> "Available · ${cat.healthPoint} HP"
                }
                Text(
                    text = statusText,
                    style = typography.bodyRegular,
                    color = if (isSick) colors.errorSick else colors.textSecondary
                )

                CatHpBar(
                    healthPoint = cat.healthPoint,
                    maxHealthPoint = EconomyConfig.MAX_CAT_HP,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (isSick) {
            Text(
                text = if (occupiedSlot != null) {
                    "Locked in Slot ${occupiedSlot.slotNumber} — Cure before swapping"
                } else {
                    "Cure before placing in Cafe."
                },
                style = typography.labelBadge,
                color = colors.errorSick
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Primary cure or Shop shortcut
            if (catFoodQuantity > 0) {
                PurrButton(
                    onClick = { onEvent(CafeUiEvent.OnCureOrHealCat(cat.ownedCatId)) },
                    variant = PurrButtonVariant.Secondary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Cure (1 Food)", style = typography.labelBadge)
                }
            } else {
                PurrButton(
                    onClick = { onEvent(CafeUiEvent.OnSelectDrawerTab(CafeDrawerTab.SHOP)) },
                    variant = PurrButtonVariant.Primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Buy Cat Food (${EconomyConfig.PRICE_CAT_FOOD}c)",
                        style = typography.labelBadge
                    )
                }
            }

            if (occupiedSlot != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PurrButton(
                        onClick = {},
                        enabled = false,
                        variant = PurrButtonVariant.Outline,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = "Swap", style = typography.labelBadge)
                    }
                    PurrButton(
                        onClick = {},
                        enabled = false,
                        variant = PurrButtonVariant.Outline,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = "Remove", style = typography.labelBadge)
                    }
                }
            }
        } else {
            // Healthy cat: optional heal if injured (1..99 HP)
            if (isInjured) {
                if (catFoodQuantity > 0) {
                    PurrButton(
                        onClick = { onEvent(CafeUiEvent.OnCureOrHealCat(cat.ownedCatId)) },
                        variant = PurrButtonVariant.Secondary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Heal (1 Food)", style = typography.labelBadge)
                    }
                } else {
                    PurrButton(
                        onClick = { onEvent(CafeUiEvent.OnSelectDrawerTab(CafeDrawerTab.SHOP)) },
                        variant = PurrButtonVariant.Outline,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Buy Cat Food (${EconomyConfig.PRICE_CAT_FOOD}c)",
                            style = typography.labelBadge
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Two-way Place / Swap / Remove across Slots 1..3
            Text(
                text = "Place or Swap in Cafe",
                style = typography.labelBadge,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))

            val orderedSlots = if (allSlots.isNotEmpty()) {
                allSlots.sortedBy { it.slotNumber }
            } else {
                EconomyConfig.CAFE_SLOT_ANCHORS.values
                    .sortedBy { it.slotNumber }
                    .map { anchor ->
                        CafeSlot(anchor.slotNumber, null, CafeSlotStatus.EMPTY, anchor.anchorX, anchor.anchorY)
                    }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                orderedSlots.forEach { slot ->
                    val isCurrentSlot = occupiedSlot?.slotNumber == slot.slotNumber
                    val isTargetSickLocked = slot.status == CafeSlotStatus.SICK ||
                        slot.ownedCat?.healthStatus == CatHealthStatus.SICK

                    val buttonLabel = when {
                        isCurrentSlot -> "Slot ${slot.slotNumber}"
                        isTargetSickLocked -> "S${slot.slotNumber} Sick"
                        slot.ownedCat == null -> "Place S${slot.slotNumber}"
                        else -> "Swap S${slot.slotNumber}"
                    }

                    PurrButton(
                        onClick = {
                            onEvent(CafeUiEvent.OnPlaceOrSwapCat(cat.ownedCatId, slot.slotNumber))
                        },
                        enabled = !isCurrentSlot && !isTargetSickLocked,
                        variant = if (isCurrentSlot) PurrButtonVariant.Secondary else PurrButtonVariant.Primary,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = buttonLabel,
                            style = typography.labelBadge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (orderedSlots.any { it.status == CafeSlotStatus.SICK }) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Sick slots are locked — Cure before swapping.",
                    style = typography.bodyRegular,
                    color = colors.errorSick
                )
            }

            if (occupiedSlot != null) {
                Spacer(modifier = Modifier.height(8.dp))
                PurrButton(
                    onClick = { onEvent(CafeUiEvent.OnRemoveCatFromSlot(occupiedSlot.slotNumber)) },
                    variant = PurrButtonVariant.Outline,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Remove from Slot ${occupiedSlot.slotNumber}",
                        style = typography.labelBadge
                    )
                }
            }
        }
    }
}
