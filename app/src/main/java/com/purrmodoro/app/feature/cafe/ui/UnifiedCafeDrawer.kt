package com.purrmodoro.app.feature.cafe.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.components.CoinBadge
import com.purrmodoro.app.core.ui.components.PurrSegmentedTabs
import com.purrmodoro.app.core.ui.components.retroLedgeSurface
import com.purrmodoro.app.domain.model.CafeSlot
import com.purrmodoro.app.domain.model.CafeSlotStatus
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatHealthStatus
import com.purrmodoro.app.domain.model.OwnedCat
import com.purrmodoro.app.domain.model.StoreItemType
import com.purrmodoro.app.domain.model.StoreItemWithInventory
import com.purrmodoro.app.feature.cafe.viewmodel.CafeDrawerTab
import com.purrmodoro.app.feature.cafe.viewmodel.CafeUiEvent
import com.purrmodoro.app.feature.cafe.viewmodel.CafeUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedCafeDrawer(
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
        UnifiedCafeDrawerContent(
            uiState = uiState,
            onEvent = onEvent,
            onDismiss = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .navigationBarsPadding()
        )
    }
}

@Composable
internal fun UnifiedCafeDrawerContent(
    uiState: CafeUiState,
    onEvent: (CafeUiEvent) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    UnifiedCafeDrawerBody(
        walletBalance = uiState.walletBalance,
        activeDrawerTab = uiState.activeDrawerTab,
        ownedCats = uiState.ownedCats,
        cafeSlots = uiState.cafeSlots,
        storeInventory = uiState.storeInventory,
        pendingTargetSlotNumber = uiState.pendingTargetSlotNumber,
        feedbackMessage = uiState.feedbackMessage,
        forcedGachaLabel = uiState.forcedGachaLabel,
        onEvent = onEvent,
        onDismiss = onDismiss,
        modifier = modifier
    )
}

@Composable
private fun UnifiedCafeDrawerBody(
    walletBalance: Int,
    activeDrawerTab: CafeDrawerTab,
    ownedCats: List<OwnedCat>,
    cafeSlots: List<CafeSlot>,
    storeInventory: List<StoreItemWithInventory>,
    pendingTargetSlotNumber: Int?,
    feedbackMessage: String?,
    forcedGachaLabel: String = "Auto",
    onEvent: (CafeUiEvent) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes

    var lastFeedback by remember { mutableStateOf("") }
    if (feedbackMessage != null) {
        lastFeedback = feedbackMessage
    }

    val catdexScrollState = rememberScrollState()
    val shopScrollState = rememberScrollState()
    val bagScrollState = rememberScrollState()
    val activeScrollState = when (activeDrawerTab) {
        CafeDrawerTab.CATDEX -> catdexScrollState
        CafeDrawerTab.SHOP -> shopScrollState
        CafeDrawerTab.BAG -> bagScrollState
    }

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row: title + live CoinBadge + accessible 48.dp close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CAFE DRAWER",
                    style = typography.headlineScreen,
                    color = colors.textPrimary
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoinBadge(balance = walletBalance)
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

            // Segmented Catdex / Shop / Bag tabs (rounded 2D bottom-ledge)
            PurrSegmentedTabs(
                tabs = listOf("CATDEX", "SHOP", "BAG"),
                selectedIndex = CafeDrawerTab.entries.indexOf(activeDrawerTab).coerceAtLeast(0),
                onSelect = { index ->
                    val tab = CafeDrawerTab.entries.getOrNull(index) ?: return@PurrSegmentedTabs
                    onEvent(CafeUiEvent.OnSelectDrawerTab(tab))
                },
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(thickness = 1.dp, color = colors.border)

            // Scrollable sub-tab body with independent scroll state per tab
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(activeScrollState)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeDrawerTab) {
                    CafeDrawerTab.CATDEX -> CatdexTabContent(
                        ownedCats = ownedCats,
                        cafeSlots = cafeSlots,
                        storeInventory = storeInventory,
                        pendingTargetSlotNumber = pendingTargetSlotNumber,
                        onEvent = onEvent
                    )

                    CafeDrawerTab.SHOP -> ShopTabContent(
                        walletBalance = walletBalance,
                        storeInventory = storeInventory,
                        onBuyItem = { storeItemId ->
                            onEvent(CafeUiEvent.OnBuyStoreItem(storeItemId))
                        },
                        forcedGachaLabel = forcedGachaLabel,
                        onDebugGrantCoins = { onEvent(CafeUiEvent.OnDebugGrantCoins) },
                        onDebugSetForcedGacha = { override, label ->
                            onEvent(CafeUiEvent.OnDebugSetForcedGacha(override, label))
                        },
                        onDebugSeedDemoData = { onEvent(CafeUiEvent.OnDebugSeedDemoData) },
                        onDebugResetDemoData = { onEvent(CafeUiEvent.OnDebugResetDemoData) }
                    )

                    CafeDrawerTab.BAG -> BagTabContent(
                        storeInventory = storeInventory,
                        onUseCatFood = { onEvent(CafeUiEvent.OnUseCatFoodFromBag) },
                        onOpenShop = { onEvent(CafeUiEvent.OnSelectDrawerTab(CafeDrawerTab.SHOP)) }
                    )
                }
            }
        }

        // Floating toast popup overlay (single-pass retro ledge, no layout shift)
        AnimatedVisibility(
            visible = feedbackMessage != null,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Box(
                modifier = Modifier
                    .retroLedgeSurface(
                        shape = shapes.pill,
                        containerColor = colors.surface,
                        borderColor = colors.inkBorder,
                        ledgeColor = colors.surfaceLedge,
                        borderWidth = 2.dp,
                        ledgeHeight = 3.dp
                    )
                    .padding(bottom = 3.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = lastFeedback,
                    style = typography.bodyRegular,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 640)
@Composable
private fun UnifiedCafeDrawerCatdexLightPreview() {
    val mochi = OwnedCat(
        ownedCatId = 1L,
        catId = 1,
        species = CatCatalog.getById(1)!!,
        healthStatus = CatHealthStatus.HEALTHY,
        healthPoint = 100,
        unlockedTimeEpochMs = 0L
    )
    PurrmodoroTheme(darkTheme = false) {
        UnifiedCafeDrawerContent(
            uiState = CafeUiState(
                walletBalance = 150,
                ownedCats = listOf(mochi),
                cafeSlots = listOf(
                    CafeSlot(1, mochi, CafeSlotStatus.IDLE, 0.50f, 0.72f),
                    CafeSlot(2, null, CafeSlotStatus.EMPTY, 0.24f, 0.72f),
                    CafeSlot(3, null, CafeSlotStatus.EMPTY, 0.76f, 0.72f)
                ),
                storeInventory = sampleStoreInventory(),
                activeDrawerTab = CafeDrawerTab.CATDEX
            ),
            onEvent = {},
            onDismiss = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 640)
@Composable
private fun UnifiedCafeDrawerShopDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        UnifiedCafeDrawerContent(
            uiState = CafeUiState(
                walletBalance = 60,
                storeInventory = sampleStoreInventory(),
                activeDrawerTab = CafeDrawerTab.SHOP
            ),
            onEvent = {},
            onDismiss = {}
        )
    }
}

private fun sampleStoreInventory(): List<StoreItemWithInventory> = listOf(
    StoreItemWithInventory(1, 1L, "Cat Food", StoreItemType.CAT_FOOD, 30, "Cures SICK cat or heals to 100 HP.", 1),
    StoreItemWithInventory(2, 2L, "Normal Bait", StoreItemType.NORMAL_BAIT, 75, "Boosts Focus Gacha cat drop rate.", 0),
    StoreItemWithInventory(3, 3L, "Premium Bait", StoreItemType.PREMIUM_BAIT, 150, "Highest Gacha drop & rare boost.", 0)
)
