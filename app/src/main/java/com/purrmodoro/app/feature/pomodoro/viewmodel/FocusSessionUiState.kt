package com.purrmodoro.app.feature.pomodoro.viewmodel

import com.purrmodoro.app.domain.model.BaitTier
import com.purrmodoro.app.domain.model.CatHealthStatus
import com.purrmodoro.app.domain.model.CatRarity
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.SessionMode
import com.purrmodoro.app.feature.pomodoro.domain.FocusTaskSummary
import com.purrmodoro.app.feature.pomodoro.domain.GachaOutcome
import com.purrmodoro.app.feature.pomodoro.domain.TimerStatus

data class CompanionCatOption(
    val ownedCatId: Long,
    val catId: Int,
    val name: String,
    val rarity: CatRarity,
    val healthPoint: Int,
    val healthStatus: CatHealthStatus,
    val isSelectable: Boolean
)

data class BaitChipUi(
    val tier: BaitTier,
    val label: String,
    val inventoryItemId: Long?,
    val ownedQuantity: Int,
    val isSelected: Boolean,
    val isEnabled: Boolean
)

data class SessionCompleteState(
    val plannedMinutes: Int,
    val coinsEarned: Int,
    val gachaOutcome: GachaOutcome,
    val isSoloRecoveryMode: Boolean,
    val linkedTaskTitle: String? = null
)

data class FocusSessionUiState(
    val timerStatus: TimerStatus = TimerStatus.IDLE,
    val sessionMode: SessionMode = SessionMode.FOCUS,
    val plannedMinutes: Int = EconomyConfig.MIN_FOCUS_MINUTES,
    val remainingMs: Long = EconomyConfig.MIN_FOCUS_MINUTES * 60_000L,
    val progressFraction: Float = 1f,
    val formattedRemaining: String = "25:00",
    val isInGracePeriod: Boolean = false,
    val graceSecondsLeft: Int = 0,
    val isExpiredPendingClaim: Boolean = false,
    val linkedTaskId: Long? = null,
    val linkedTask: FocusTaskSummary? = null,
    val activeSessionNotice: String? = null,
    val availableCats: List<CompanionCatOption> = emptyList(),
    val selectedCompanion: CompanionCatOption? = null,
    val isSoloRecoveryMode: Boolean = false,
    val canCureImmediately: Boolean = false,
    val hasCatFoodInBag: Boolean = false,
    val selectedBaitTier: BaitTier = BaitTier.NONE,
    val baitChips: List<BaitChipUi> = emptyList(),
    val baitDropRateSummary: String = "",
    val isDurationPickerOpen: Boolean = false,
    val isCompanionPickerOpen: Boolean = false,
    val isGiveUpDialogOpen: Boolean = false,
    val giveUpWarningWillBecomeSick: Boolean = false,
    val completionModal: SessionCompleteState? = null,
    val canStartSession: Boolean = true
)

sealed interface FocusSessionEvent {
    data class OnEnterScreen(val requestedTaskId: Long?) : FocusSessionEvent
    data object OnClearLinkedTask : FocusSessionEvent
    data class OnSelectMode(val mode: SessionMode) : FocusSessionEvent
    data object OnOpenDurationPicker : FocusSessionEvent
    data object OnDismissDurationPicker : FocusSessionEvent
    data class OnConfirmDuration(val minutes: Int) : FocusSessionEvent
    data object OnOpenCompanionPicker : FocusSessionEvent
    data object OnDismissCompanionPicker : FocusSessionEvent
    data class OnSelectCompanion(val ownedCatId: Long) : FocusSessionEvent
    data class OnSelectBait(val tier: BaitTier) : FocusSessionEvent
    data object OnStart : FocusSessionEvent
    data object OnPause : FocusSessionEvent
    data object OnResume : FocusSessionEvent
    data object OnCancel : FocusSessionEvent
    data object OnRequestGiveUp : FocusSessionEvent
    data object OnDismissGiveUpDialog : FocusSessionEvent
    data object OnConfirmGiveUp : FocusSessionEvent
    data object OnSkipBreak : FocusSessionEvent
    data object OnClaimExpiredRewards : FocusSessionEvent
    data object OnDismissCompletionModal : FocusSessionEvent
    data class OnScreenVisibilityChanged(val isVisible: Boolean) : FocusSessionEvent
    data object OnConsumeNotice : FocusSessionEvent
    data object OnDebugFastForward : FocusSessionEvent
}
