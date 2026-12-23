package com.purrmodoro.app.feature.cafe.viewmodel

import com.purrmodoro.app.domain.economy.ForcedGachaOverride

sealed interface CafeUiEvent {
    data object OnEnterCafe : CafeUiEvent
    data object OnRefreshClock : CafeUiEvent
    data class OnTapCatInSlot(val slotNumber: Int) : CafeUiEvent
    data class OnTapEmptySlot(val slotNumber: Int) : CafeUiEvent
    data object OnOpenMenuDrawer : CafeUiEvent
    data object OnOpenShopDrawer : CafeUiEvent
    data object OnDismissDrawer : CafeUiEvent
    data class OnSelectDrawerTab(val tab: CafeDrawerTab) : CafeUiEvent
    data object OnOpenHealthModal : CafeUiEvent
    data object OnDismissHealthModal : CafeUiEvent
    data class OnPlaceOrSwapCat(val ownedCatId: Long, val targetSlotNumber: Int) : CafeUiEvent
    data class OnRemoveCatFromSlot(val slotNumber: Int) : CafeUiEvent
    data class OnCureOrHealCat(val ownedCatId: Long) : CafeUiEvent
    data class OnBuyStoreItem(val storeItemId: Int) : CafeUiEvent
    data object OnUseCatFoodFromBag : CafeUiEvent
    data object OnDismissCurePrompt : CafeUiEvent
    data object OnConsumeFeedbackMessage : CafeUiEvent
    data object OnDebugGrantCoins : CafeUiEvent
    data class OnDebugSetForcedGacha(val override: ForcedGachaOverride?, val label: String) : CafeUiEvent
    data object OnDebugSeedDemoData : CafeUiEvent
    data object OnDebugResetDemoData : CafeUiEvent
}
