package com.purrmodoro.app.feature.cafe.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.SpriteMapper
import com.purrmodoro.app.core.ui.components.CatHpBar
import com.purrmodoro.app.core.ui.components.CatSprite
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.PurrButtonVariant
import com.purrmodoro.app.core.ui.components.PurrCard
import com.purrmodoro.app.domain.model.CafeSlot
import com.purrmodoro.app.domain.model.CafeSlotStatus
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatHealthStatus
import com.purrmodoro.app.domain.model.CatPose
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.OwnedCat
import com.purrmodoro.app.domain.model.SpriteKey
import com.purrmodoro.app.domain.model.StoreItemType
import com.purrmodoro.app.domain.model.StoreItemWithInventory
import com.purrmodoro.app.feature.cafe.viewmodel.CafeUiEvent
import com.purrmodoro.app.feature.cafe.viewmodel.CafeUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatHealthModal(
    uiState: CafeUiState,
    onEvent: (CafeUiEvent) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = PurrmodoroTheme.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        scrimColor = colors.scrim,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        modifier = modifier
    ) {
        CatHealthModalContent(
            uiState = uiState,
            onEvent = onEvent,
            onDismiss = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        )
    }
}

@Composable
internal fun CatHealthModalContent(
    uiState: CafeUiState,
    onEvent: (CafeUiEvent) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes

    val catFoodQty = remember(uiState.storeInventory) {
        uiState.storeInventory
            .firstOrNull { it.type == StoreItemType.CAT_FOOD }
            ?.ownedQuantity
            ?: 0
    }
    val catFoodBitmap = SpriteMapper.rememberCachedImageBitmap(
        SpriteMapper.drawableRes(SpriteKey.ITEM_CAT_FOOD)
    )

    val displaySlots = remember(uiState.cafeSlots) {
        if (uiState.cafeSlots.isNotEmpty()) {
            uiState.cafeSlots.sortedBy { it.slotNumber }
        } else {
            EconomyConfig.CAFE_SLOT_ANCHORS.values
                .sortedBy { it.slotNumber }
                .map { anchor ->
                    CafeSlot(anchor.slotNumber, null, CafeSlotStatus.EMPTY, anchor.anchorX, anchor.anchorY)
                }
        }
    }

    val unassignedNeedingCare = remember(uiState.ownedCats, displaySlots) {
        val slottedCatIds = displaySlots.mapNotNull { it.ownedCat?.ownedCatId }.toSet()
        uiState.ownedCats.filter { cat ->
            cat.ownedCatId !in slottedCatIds &&
                (cat.healthStatus == CatHealthStatus.SICK || cat.healthPoint < EconomyConfig.MAX_CAT_HP)
        }
    }

    Column(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header: title + Cat Food stock pill + 48.dp close button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CAT HEALTH",
                style = typography.headlineScreen,
                color = colors.textPrimary
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = shapes.pill,
                    color = colors.surfaceSubtle,
                    border = BorderStroke(1.dp, colors.border),
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            bitmap = catFoodBitmap,
                            contentDescription = "Cat Food",
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "x$catFoodQty",
                            style = typography.labelBadge,
                            color = colors.textPrimary
                        )
                    }
                }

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

        uiState.feedbackMessage?.let { feedback ->
            Surface(
                shape = shapes.small,
                color = colors.surfaceSubtle,
                border = BorderStroke(1.dp, colors.textPrimary),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = feedback,
                    style = typography.bodyRegular,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = colors.border)

        Text(
            text = "CAFE SLOTS",
            style = typography.labelBadge,
            color = colors.textSecondary
        )

        displaySlots.forEach { slot ->
            val cat = slot.ownedCat
            if (cat != null) {
                CatHealthRowCard(
                    cat = cat,
                    locationLabel = "Slot ${slot.slotNumber}",
                    isLockedSickSlot = slot.status == CafeSlotStatus.SICK ||
                        cat.healthStatus == CatHealthStatus.SICK,
                    catFoodQty = catFoodQty,
                    onCureOrHeal = { onEvent(CafeUiEvent.OnCureOrHealCat(cat.ownedCatId)) },
                    onOpenShop = { onEvent(CafeUiEvent.OnOpenShopDrawer) }
                )
            } else {
                PurrCard(
                    containerColor = colors.surfaceSubtle,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Slot ${slot.slotNumber} · Empty",
                        style = typography.bodyRegular,
                        color = colors.textSecondary
                    )
                }
            }
        }

        if (unassignedNeedingCare.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "UNASSIGNED CATS NEEDING CARE",
                style = typography.labelBadge,
                color = colors.errorSick
            )

            unassignedNeedingCare.forEach { cat ->
                CatHealthRowCard(
                    cat = cat,
                    locationLabel = "Unassigned",
                    isLockedSickSlot = false,
                    catFoodQty = catFoodQty,
                    onCureOrHeal = { onEvent(CafeUiEvent.OnCureOrHealCat(cat.ownedCatId)) },
                    onOpenShop = { onEvent(CafeUiEvent.OnOpenShopDrawer) }
                )
            }
        }
    }
}

@Composable
private fun CatHealthRowCard(
    cat: OwnedCat,
    locationLabel: String,
    isLockedSickSlot: Boolean,
    catFoodQty: Int,
    onCureOrHeal: () -> Unit,
    onOpenShop: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val isSick = cat.healthStatus == CatHealthStatus.SICK
    val needsCare = cat.healthPoint < EconomyConfig.MAX_CAT_HP

    PurrCard(
        emphasized = isSick,
        contentPadding = PaddingValues(12.dp),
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
                    size = 56.dp,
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
                    Text(
                        text = "${cat.species.name} · $locationLabel",
                        style = typography.titleCard,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "${cat.healthPoint}/${EconomyConfig.MAX_CAT_HP} HP",
                        style = typography.labelBadge,
                        color = if (isSick) colors.errorSick else colors.textSecondary
                    )
                }

                CatHpBar(
                    healthPoint = cat.healthPoint,
                    maxHealthPoint = EconomyConfig.MAX_CAT_HP,
                    modifier = Modifier.fillMaxWidth()
                )

                if (isLockedSickSlot) {
                    Text(
                        text = "Cure before swapping",
                        style = typography.labelBadge,
                        color = colors.errorSick
                    )
                } else if (isSick) {
                    Text(
                        text = "Cure before placing in Cafe",
                        style = typography.labelBadge,
                        color = colors.errorSick
                    )
                }
            }
        }

        if (needsCare) {
            Spacer(modifier = Modifier.height(10.dp))
            if (catFoodQty > 0) {
                PurrButton(
                    onClick = onCureOrHeal,
                    variant = PurrButtonVariant.Secondary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isSick) "Cure (1 Food)" else "Heal (1 Food)",
                        style = typography.labelBadge
                    )
                }
            } else {
                PurrButton(
                    onClick = onOpenShop,
                    variant = PurrButtonVariant.Primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Buy Cat Food (${EconomyConfig.PRICE_CAT_FOOD}c)",
                        style = typography.labelBadge
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 640)
@Composable
private fun CatHealthModalLightPreview() {
    val sickMochi = OwnedCat(
        ownedCatId = 1L,
        catId = 1,
        species = CatCatalog.getById(1)!!,
        healthStatus = CatHealthStatus.SICK,
        healthPoint = 0,
        unlockedTimeEpochMs = 0L
    )
    val injuredMatcha = OwnedCat(
        ownedCatId = 2L,
        catId = 2,
        species = CatCatalog.getById(2)!!,
        healthStatus = CatHealthStatus.HEALTHY,
        healthPoint = 60,
        unlockedTimeEpochMs = 0L
    )
    PurrmodoroTheme(darkTheme = false) {
        CatHealthModalContent(
            uiState = CafeUiState(
                ownedCats = listOf(sickMochi, injuredMatcha),
                cafeSlots = listOf(
                    CafeSlot(1, sickMochi, CafeSlotStatus.SICK, 0.50f, 0.72f),
                    CafeSlot(2, null, CafeSlotStatus.EMPTY, 0.24f, 0.72f),
                    CafeSlot(3, null, CafeSlotStatus.EMPTY, 0.76f, 0.72f)
                ),
                storeInventory = listOf(
                    StoreItemWithInventory(1, 1L, "Cat Food", StoreItemType.CAT_FOOD, 30, "Cures sick cat", 1)
                )
            ),
            onEvent = {},
            onDismiss = {}
        )
    }
}
