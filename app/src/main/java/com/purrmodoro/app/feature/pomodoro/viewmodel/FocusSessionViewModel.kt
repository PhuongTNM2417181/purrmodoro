package com.purrmodoro.app.feature.pomodoro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.data.local.datastore.TimerPreferences
import com.purrmodoro.app.domain.common.StreakCalculator
import com.purrmodoro.app.domain.common.TimerFormatter
import com.purrmodoro.app.domain.economy.CoinRewardCalculator
import com.purrmodoro.app.domain.economy.CompanionEligibilityPolicy
import com.purrmodoro.app.domain.economy.DebugGachaOverrideHolder
import com.purrmodoro.app.domain.economy.GachaEngine
import com.purrmodoro.app.domain.model.BaitTier
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatHealthStatus
import com.purrmodoro.app.domain.model.CatPose
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.GachaOutcomeType
import com.purrmodoro.app.domain.model.OwnedCat
import com.purrmodoro.app.domain.model.SessionMode
import com.purrmodoro.app.domain.model.SessionOutcomeStatus
import com.purrmodoro.app.domain.model.SpriteKey
import com.purrmodoro.app.domain.model.StoreItemType
import com.purrmodoro.app.domain.model.StoreItemWithInventory
import com.purrmodoro.app.domain.repository.CafeRepository
import com.purrmodoro.app.domain.repository.EconomyMutationResult
import com.purrmodoro.app.domain.repository.EconomyRepository
import com.purrmodoro.app.feature.pomodoro.domain.AbortOutcome
import com.purrmodoro.app.feature.pomodoro.domain.FocusSessionRecord
import com.purrmodoro.app.feature.pomodoro.domain.FocusTaskSummary
import com.purrmodoro.app.feature.pomodoro.domain.GachaOutcome
import com.purrmodoro.app.feature.pomodoro.domain.PomodoroRepository
import com.purrmodoro.app.feature.pomodoro.domain.TimerSessionManager
import com.purrmodoro.app.feature.pomodoro.domain.TimerSnapshot
import com.purrmodoro.app.feature.pomodoro.domain.TimerStateMachine
import com.purrmodoro.app.feature.pomodoro.domain.TimerStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private data class FocusSessionDraftState(
    val draftMode: SessionMode = SessionMode.FOCUS,
    val draftFocusMinutes: Int? = null,
    val draftBreakMinutes: Int? = null,
    val draftLinkedTaskId: Long? = null,
    val draftCompanionCatId: Long? = null,
    val draftBaitTier: BaitTier = BaitTier.NONE,
    val isDurationPickerOpen: Boolean = false,
    val isCompanionPickerOpen: Boolean = false,
    val isGiveUpDialogOpen: Boolean = false,
    val activeSessionNotice: String? = null,
    val completionModal: SessionCompleteState? = null
)

private data class TimerTickSample(
    val snapshot: TimerSnapshot,
    val remainingMs: Long,
    val activeElapsedMs: Long,
    val isInGracePeriod: Boolean,
    val isExpiredPendingClaim: Boolean,
    val shouldAutoComplete: Boolean = false
)

private data class EconomyAndCatsData(
    val ownedCats: List<OwnedCat>,
    val walletBalance: Int,
    val storeInventory: List<StoreItemWithInventory>,
    val timerPrefs: TimerPreferences
)

@OptIn(ExperimentalCoroutinesApi::class)
class FocusSessionViewModel(
    private val timerSessionManager: TimerSessionManager,
    private val timerStateMachine: TimerStateMachine,
    private val cafeRepository: CafeRepository,
    private val economyRepository: EconomyRepository,
    private val pomodoroRepository: PomodoroRepository,
    private val companionEligibilityPolicy: CompanionEligibilityPolicy,
    private val coinRewardCalculator: CoinRewardCalculator,
    private val gachaEngine: GachaEngine,
    private val debugGachaOverrideHolder: DebugGachaOverrideHolder,
    private val clockProvider: ClockProvider,
    private val localDateProvider: (Long) -> String,
    private val isDebugMode: Boolean = false
) : ViewModel() {

    private val draftState = MutableStateFlow(FocusSessionDraftState())
    private val isFocusScreenVisible = MutableStateFlow(false)
    private val actionMutex = Mutex()
    private var lastConsumedNavTaskId: Long? = null
    private var hasHandledNavTaskEntry: Boolean = false

    init {
        viewModelScope.launch {
            timerSessionManager.recoverOnAppOpen { taskId ->
                pomodoroRepository.getTaskSummary(taskId)?.title
            }
        }
    }

    private val liveTickFlow: Flow<TimerTickSample> = timerSessionManager.snapshotFlow.flatMapLatest { snapshot ->
        when (snapshot.status) {
            TimerStatus.RUNNING -> flow {
                var sawUnexpiredTick = false
                while (true) {
                    val now = clockProvider.nowEpochMs()
                    val remaining = snapshot.remainingMs(now)
                    val elapsed = snapshot.activeElapsedMs(now)
                    val inGrace = snapshot.isInGracePeriod(now)
                    val expired = snapshot.isExpiredPendingClaim(now)
                    val shouldAutoComplete = expired && sawUnexpiredTick && isFocusScreenVisible.value
                    emit(TimerTickSample(snapshot, remaining, elapsed, inGrace, expired, shouldAutoComplete))
                    if (expired) {
                        break
                    }
                    sawUnexpiredTick = true
                    delay(TIMER_TICK_MS)
                }
            }

            TimerStatus.PAUSED, TimerStatus.IDLE -> {
                val now = clockProvider.nowEpochMs()
                flowOf(
                    TimerTickSample(
                        snapshot = snapshot,
                        remainingMs = snapshot.remainingMs(now),
                        activeElapsedMs = snapshot.activeElapsedMs(now),
                        isInGracePeriod = snapshot.isInGracePeriod(now),
                        isExpiredPendingClaim = false
                    )
                )
            }
        }
    }.onEach { sample ->
        if (sample.shouldAutoComplete) {
            viewModelScope.launch { completeActiveSession() }
        }
    }

    private val linkedTaskFlow: Flow<FocusTaskSummary?> = combine(
        timerSessionManager.snapshotFlow,
        draftState
    ) { snapshot, draft ->
        if (snapshot.status != TimerStatus.IDLE) {
            snapshot.linkedTaskId
        } else {
            draft.draftLinkedTaskId
        }
    }
        .distinctUntilChanged()
        .flatMapLatest { taskId ->
            if (taskId != null) {
                pomodoroRepository.observeTaskSummary(taskId)
            } else {
                flowOf(null)
            }
        }

    private val economyAndCatsFlow: Flow<EconomyAndCatsData> = combine(
        cafeRepository.observeOwnedCats(),
        economyRepository.observeWalletBalance(),
        economyRepository.observeStoreInventory(),
        timerSessionManager.timerPreferencesFlow
    ) { ownedCats, walletBalance, storeInventory, prefs ->
        EconomyAndCatsData(
            ownedCats = ownedCats,
            walletBalance = walletBalance,
            storeInventory = storeInventory,
            timerPrefs = prefs
        )
    }

    val uiState: StateFlow<FocusSessionUiState> = combine(
        liveTickFlow,
        draftState,
        linkedTaskFlow,
        economyAndCatsFlow
    ) { tick, draft, linkedTask, econ ->
        buildUiState(tick, draft, linkedTask, econ)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FocusSessionUiState()
    )

    fun onEvent(event: FocusSessionEvent) {
        when (event) {
            is FocusSessionEvent.OnEnterScreen -> handleEnterScreen(event.requestedTaskId)
            FocusSessionEvent.OnClearLinkedTask -> handleClearLinkedTask()
            is FocusSessionEvent.OnSelectMode -> handleSelectMode(event.mode)
            FocusSessionEvent.OnOpenDurationPicker -> handleOpenDurationPicker()
            FocusSessionEvent.OnDismissDurationPicker -> {
                draftState.update { it.copy(isDurationPickerOpen = false) }
            }
            is FocusSessionEvent.OnConfirmDuration -> handleConfirmDuration(event.minutes)
            FocusSessionEvent.OnOpenCompanionPicker -> handleOpenCompanionPicker()
            FocusSessionEvent.OnDismissCompanionPicker -> {
                draftState.update { it.copy(isCompanionPickerOpen = false) }
            }
            is FocusSessionEvent.OnSelectCompanion -> handleSelectCompanion(event.ownedCatId)
            is FocusSessionEvent.OnSelectBait -> handleSelectBait(event.tier)
            FocusSessionEvent.OnStart -> handleStart()
            FocusSessionEvent.OnPause -> handlePause()
            FocusSessionEvent.OnResume -> handleResume()
            FocusSessionEvent.OnCancel -> handleCancel()
            FocusSessionEvent.OnRequestGiveUp -> handleRequestGiveUp()
            FocusSessionEvent.OnDismissGiveUpDialog -> {
                draftState.update { it.copy(isGiveUpDialogOpen = false) }
            }
            FocusSessionEvent.OnConfirmGiveUp -> handleConfirmGiveUp()
            FocusSessionEvent.OnSkipBreak -> handleSkipBreak()
            FocusSessionEvent.OnClaimExpiredRewards -> handleClaimExpiredRewards()
            FocusSessionEvent.OnDismissCompletionModal -> {
                draftState.update { it.copy(completionModal = null) }
            }
            is FocusSessionEvent.OnScreenVisibilityChanged -> {
                isFocusScreenVisible.value = event.isVisible
            }
            FocusSessionEvent.OnConsumeNotice -> {
                draftState.update { it.copy(activeSessionNotice = null) }
            }
            FocusSessionEvent.OnDebugFastForward -> handleDebugFastForward()
        }
    }

    private fun handleEnterScreen(requestedTaskId: Long?) {
        isFocusScreenVisible.value = true
        viewModelScope.launch {
            val snapshot = timerSessionManager.restoreSnapshot()
            if (snapshot.status != TimerStatus.IDLE) {
                if (requestedTaskId != null && requestedTaskId != snapshot.linkedTaskId) {
                    draftState.update {
                        it.copy(
                            isDurationPickerOpen = false,
                            isCompanionPickerOpen = false,
                            activeSessionNotice = ACTIVE_SESSION_GUARD_NOTICE
                        )
                    }
                }
            } else if (!hasHandledNavTaskEntry || requestedTaskId != lastConsumedNavTaskId) {
                hasHandledNavTaskEntry = true
                lastConsumedNavTaskId = requestedTaskId
                draftState.update { current ->
                    current.copy(
                        draftMode = if (requestedTaskId != null) SessionMode.FOCUS else current.draftMode,
                        draftLinkedTaskId = requestedTaskId
                    )
                }
            }
        }
    }

    private fun handleClearLinkedTask() {
        if (uiState.value.timerStatus != TimerStatus.IDLE) return
        draftState.update { it.copy(draftLinkedTaskId = null) }
    }

    private fun handleSelectMode(mode: SessionMode) {
        if (uiState.value.timerStatus != TimerStatus.IDLE) return
        draftState.update { it.copy(draftMode = mode) }
    }

    private fun handleOpenDurationPicker() {
        if (uiState.value.timerStatus != TimerStatus.IDLE) return
        draftState.update { it.copy(isDurationPickerOpen = true) }
    }

    private fun handleConfirmDuration(minutes: Int) {
        val currentState = uiState.value
        if (currentState.timerStatus != TimerStatus.IDLE) return

        val clamped = clampDurationForMode(currentState.sessionMode, minutes)
        draftState.update {
            when (currentState.sessionMode) {
                SessionMode.FOCUS -> it.copy(draftFocusMinutes = clamped, isDurationPickerOpen = false)
                SessionMode.BREAK -> it.copy(draftBreakMinutes = clamped, isDurationPickerOpen = false)
            }
        }
        viewModelScope.launch {
            when (currentState.sessionMode) {
                SessionMode.FOCUS -> timerSessionManager.setDefaultFocusMinutes(clamped)
                SessionMode.BREAK -> timerSessionManager.setDefaultBreakMinutes(clamped)
            }
        }
    }

    private fun handleOpenCompanionPicker() {
        if (uiState.value.timerStatus != TimerStatus.IDLE) return
        draftState.update { it.copy(isCompanionPickerOpen = true) }
    }

    private fun handleSelectCompanion(ownedCatId: Long) {
        val currentState = uiState.value
        if (currentState.timerStatus != TimerStatus.IDLE) return
        val target = currentState.availableCats.firstOrNull { it.ownedCatId == ownedCatId } ?: return
        if (!target.isSelectable) {
            draftState.update { it.copy(activeSessionNotice = SICK_COMPANION_NOTICE) }
            return
        }
        draftState.update {
            it.copy(
                draftCompanionCatId = ownedCatId,
                isCompanionPickerOpen = false
            )
        }
    }

    private fun handleSelectBait(tier: BaitTier) {
        val currentState = uiState.value
        if (currentState.timerStatus != TimerStatus.IDLE || currentState.sessionMode != SessionMode.FOCUS) {
            return
        }
        if (currentState.isSoloRecoveryMode && tier != BaitTier.NONE) {
            draftState.update {
                it.copy(
                    draftBaitTier = BaitTier.NONE,
                    activeSessionNotice = SOLO_RECOVERY_BAIT_LOCKED_NOTICE
                )
            }
            return
        }
        val chip = currentState.baitChips.firstOrNull { it.tier == tier } ?: return
        if (!chip.isEnabled) return
        draftState.update { it.copy(draftBaitTier = tier) }
    }

    private fun handleStart() {
        viewModelScope.launch {
            actionMutex.withLock {
                val currentSnapshot = timerSessionManager.restoreSnapshot()
                if (currentSnapshot.status != TimerStatus.IDLE) {
                    draftState.update { it.copy(activeSessionNotice = ACTIVE_SESSION_GUARD_NOTICE) }
                    return@withLock
                }

                val draft = draftState.value
                val prefs = timerSessionManager.timerPreferencesFlow.first()
                val mode = draft.draftMode
                val durationMinutes = resolveIdleMinutes(mode, draft, prefs)

                if (mode == SessionMode.BREAK) {
                    timerSessionManager.startSession(
                        mode = SessionMode.BREAK,
                        durationMinutes = durationMinutes
                    )
                    draftState.update {
                        it.copy(
                            isDurationPickerOpen = false,
                            isCompanionPickerOpen = false
                        )
                    }
                    return@withLock
                }

                val ownedCats = cafeRepository.observeOwnedCats().first()
                val walletBalance = economyRepository.getWalletBalance()
                val storeInventory = economyRepository.observeStoreInventory().first()
                val catFoodQty = storeInventory
                    .firstOrNull { it.type == StoreItemType.CAT_FOOD }
                    ?.ownedQuantity
                    ?: 0
                val eligibility = companionEligibilityPolicy.evaluate(
                    ownedCats = ownedCats,
                    walletBalance = walletBalance,
                    catFoodQuantity = catFoodQty
                )

                val companionCatId: Long?
                val reservedBaitItemId: Long?

                if (eligibility.isSoloRecoveryMode) {
                    companionCatId = null
                    reservedBaitItemId = null
                } else {
                    val healthyCats = eligibility.selectableHealthyCats
                    companionCatId = draft.draftCompanionCatId
                        ?.takeIf { id -> healthyCats.any { it.ownedCatId == id } }
                        ?: currentSnapshot.selectedCompanionCatId
                            ?.takeIf { id -> healthyCats.any { it.ownedCatId == id } }
                        ?: healthyCats.firstOrNull()?.ownedCatId

                    val requestedBait = if (companionCatId == null) {
                        BaitTier.NONE
                    } else {
                        draft.draftBaitTier
                            .takeIf { it in eligibility.allowedBaitTiers }
                            ?: BaitTier.NONE
                    }

                    if (requestedBait != BaitTier.NONE) {
                        val baitInventoryItem = storeInventory.firstOrNull {
                            it.type.toBaitTierOrNull() == requestedBait
                        }
                        if (baitInventoryItem == null || baitInventoryItem.ownedQuantity < 1) {
                            draftState.update {
                                it.copy(
                                    draftBaitTier = BaitTier.NONE,
                                    activeSessionNotice = "Selected bait is out of stock."
                                )
                            }
                            return@withLock
                        }
                        when (val reserveResult = economyRepository.reserveBait(baitInventoryItem.inventoryItemId)) {
                            is EconomyMutationResult.Rejected -> {
                                draftState.update {
                                    it.copy(
                                        draftBaitTier = BaitTier.NONE,
                                        activeSessionNotice = reserveResult.reason
                                    )
                                }
                                return@withLock
                            }

                            EconomyMutationResult.Success -> {
                                reservedBaitItemId = baitInventoryItem.inventoryItemId
                            }
                        }
                    } else {
                        reservedBaitItemId = null
                    }
                }

                val taskTitle = draft.draftLinkedTaskId?.let { pomodoroRepository.getTaskSummary(it)?.title }
                try {
                    timerSessionManager.startSession(
                        mode = SessionMode.FOCUS,
                        durationMinutes = durationMinutes,
                        linkedTaskId = draft.draftLinkedTaskId,
                        selectedCompanionCatId = companionCatId,
                        consumedBaitItemId = reservedBaitItemId,
                        taskTitle = taskTitle
                    )
                    draftState.update {
                        it.copy(
                            isDurationPickerOpen = false,
                            isCompanionPickerOpen = false
                        )
                    }
                } catch (error: Throwable) {
                    if (reservedBaitItemId != null) {
                        economyRepository.refundBait(reservedBaitItemId)
                    }
                    throw error
                }
            }
        }
    }

    private fun handlePause() {
        viewModelScope.launch {
            actionMutex.withLock {
                val current = timerSessionManager.restoreSnapshot()
                if (current.status != TimerStatus.RUNNING || timerStateMachine.isExpiredPendingClaim(current)) {
                    return@withLock
                }
                val taskTitle = current.linkedTaskId?.let { pomodoroRepository.getTaskSummary(it)?.title }
                timerSessionManager.pauseSession(taskTitle = taskTitle)
            }
        }
    }

    private fun handleResume() {
        viewModelScope.launch {
            actionMutex.withLock {
                val current = timerSessionManager.restoreSnapshot()
                if (current.status != TimerStatus.PAUSED) return@withLock
                val taskTitle = current.linkedTaskId?.let { pomodoroRepository.getTaskSummary(it)?.title }
                timerSessionManager.resumeSession(taskTitle = taskTitle)
            }
        }
    }

    private fun handleCancel() {
        viewModelScope.launch {
            actionMutex.withLock {
                val current = timerSessionManager.restoreSnapshot()
                if (current.status == TimerStatus.IDLE) return@withLock
                if (timerStateMachine.isExpiredPendingClaim(current)) return@withLock

                if (current.mode == SessionMode.BREAK) {
                    val outcome = timerSessionManager.cancelOrGiveUpSession()
                    recordBreakSkipIfNeeded(outcome)
                    return@withLock
                }

                val cancelled = timerSessionManager.cancelIfInGracePeriod()
                if (cancelled == null) {
                    draftState.update { it.copy(isGiveUpDialogOpen = true) }
                    return@withLock
                }
                if (cancelled.refundedBaitItemId != null) {
                    economyRepository.refundBait(cancelled.refundedBaitItemId)
                }
            }
        }
    }

    private fun handleRequestGiveUp() {
        val currentState = uiState.value
        if (currentState.timerStatus == TimerStatus.IDLE ||
            currentState.sessionMode != SessionMode.FOCUS ||
            currentState.isExpiredPendingClaim
        ) {
            return
        }
        draftState.update { it.copy(isGiveUpDialogOpen = true) }
    }

    private fun handleConfirmGiveUp() {
        viewModelScope.launch {
            actionMutex.withLock {
                draftState.update { it.copy(isGiveUpDialogOpen = false) }
                val current = timerSessionManager.restoreSnapshot()
                if (current.status == TimerStatus.IDLE || timerStateMachine.isExpiredPendingClaim(current)) {
                    return@withLock
                }

                val outcome = timerSessionManager.cancelOrGiveUpSession()
                when (outcome) {
                    is AbortOutcome.GiveUpWithPenalty -> {
                        if (outcome.companionCatId != null && outcome.hpPenalty > 0) {
                            cafeRepository.applyGiveUpPenalty(outcome.companionCatId)
                        }
                        val taskTitleSnapshot = outcome.linkedTaskId?.let { pomodoroRepository.getTaskSummary(it)?.title }
                        pomodoroRepository.recordSession(
                            FocusSessionRecord(
                                taskId = outcome.linkedTaskId,
                                itemId = outcome.consumedBaitItemId,
                                catId = null,
                                mode = SessionMode.FOCUS,
                                outcomeStatus = SessionOutcomeStatus.GIVEN_UP,
                                plannedDurationSec = outcome.plannedDurationSec,
                                actualDurationSec = outcome.actualDurationSec,
                                startTimeEpochMs = outcome.startedEpochMs,
                                endTimeEpochMs = outcome.endedEpochMs,
                                localDate = localDateProvider(outcome.endedEpochMs),
                                fishCoinsEarned = 0,
                                taskTitleSnapshot = taskTitleSnapshot
                            )
                        )
                    }

                    is AbortOutcome.CancelWithRefund -> {
                        if (outcome.refundedBaitItemId != null) {
                            economyRepository.refundBait(outcome.refundedBaitItemId)
                        }
                    }

                    is AbortOutcome.SkipBreak -> recordBreakSkipIfNeeded(outcome)
                }
            }
        }
    }

    private fun handleSkipBreak() {
        viewModelScope.launch {
            actionMutex.withLock {
                val current = timerSessionManager.restoreSnapshot()
                if (current.status == TimerStatus.IDLE || current.mode != SessionMode.BREAK) return@withLock
                val outcome = timerSessionManager.cancelOrGiveUpSession()
                recordBreakSkipIfNeeded(outcome)
            }
        }
    }

    private fun handleClaimExpiredRewards() {
        viewModelScope.launch {
            completeActiveSession()
        }
    }

    private fun handleDebugFastForward() {
        if (!isDebugMode) return
        viewModelScope.launch {
            actionMutex.withLock {
                val current = timerSessionManager.restoreSnapshot()
                if (current.status == TimerStatus.IDLE || timerStateMachine.isExpiredPendingClaim(current)) {
                    return@withLock
                }
                val taskTitle = current.linkedTaskId?.let { pomodoroRepository.getTaskSummary(it)?.title }
                timerSessionManager.fastForwardSession(
                    targetRemainingMs = TimerStateMachine.DEBUG_FAST_FORWARD_REMAINING_MS,
                    taskTitle = taskTitle
                )
            }
        }
    }

    private suspend fun completeActiveSession() {
        actionMutex.withLock {
            val current = timerSessionManager.restoreSnapshot()
            if (current.status != TimerStatus.RUNNING || !timerStateMachine.isExpiredPendingClaim(current)) {
                return@withLock
            }

            val now = clockProvider.nowEpochMs()
            val startTime = current.startedEpochMs ?: current.endEpochMs ?: now
            val endTime = maxOf(startTime, current.endEpochMs ?: now)
            val localDate = localDateProvider(endTime)
            val plannedMinutes = (current.plannedDurationSec / 60).coerceAtLeast(1)

            // Idempotency guard: prevent double coins/gacha/records if process died before clearing DataStore.
            if (pomodoroRepository.hasCompletedSessionForStartTime(current.mode, startTime)) {
                timerSessionManager.completeSession()
                draftState.update { it.copy(isGiveUpDialogOpen = false) }
                return@withLock
            }

            if (current.mode == SessionMode.BREAK) {
                val settled = pomodoroRepository.settleCompletedBreakSession(
                    FocusSessionRecord(
                        taskId = null,
                        itemId = null,
                        catId = null,
                        mode = SessionMode.BREAK,
                        outcomeStatus = SessionOutcomeStatus.COMPLETED,
                        plannedDurationSec = current.plannedDurationSec,
                        actualDurationSec = current.plannedDurationSec,
                        startTimeEpochMs = startTime,
                        endTimeEpochMs = endTime,
                        localDate = localDate,
                        fishCoinsEarned = 0
                    )
                )
                timerSessionManager.completeSession()
                draftState.update {
                    it.copy(
                        isGiveUpDialogOpen = false,
                        activeSessionNotice = if (settled) BREAK_FINISHED_NOTICE else it.activeSessionNotice
                    )
                }
                return@withLock
            }

            val isSoloRecoveryMode = current.selectedCompanionCatId == null
            val consumedBaitTier = if (isSoloRecoveryMode || current.consumedBaitItemId == null) {
                BaitTier.NONE
            } else {
                val inventory = economyRepository.observeStoreInventory().first()
                inventory.firstOrNull { it.inventoryItemId == current.consumedBaitItemId }
                    ?.type
                    ?.toBaitTierOrNull()
                    ?: BaitTier.NONE
            }

            val coinsEarned = coinRewardCalculator.calculateFocusCoins(
                mode = SessionMode.FOCUS,
                outcome = SessionOutcomeStatus.COMPLETED,
                actualDurationSeconds = current.plannedDurationSec
            )

            val completedDates = pomodoroRepository.getCompletedFocusDates()
            val streakDays = StreakCalculator.calculateLocalDateStreak(completedDates + localDate, localDate)

            val ownedCatIds = cafeRepository.getOwnedCats().map { it.catId }.toSet()
            val debugOverride = if (!isDebugMode || isSoloRecoveryMode) {
                null
            } else {
                debugGachaOverrideHolder.consumeOverride()
            }
            val gachaResult = gachaEngine.roll(
                baitTier = consumedBaitTier,
                streakDays = streakDays,
                ownedCatIds = ownedCatIds,
                isSoloRecoveryMode = isSoloRecoveryMode,
                debugOverride = debugOverride
            )

            val catIdToUnlock = if (!isSoloRecoveryMode && gachaResult.outcome == GachaOutcomeType.NEW) {
                gachaResult.rolledSpecies?.catId
            } else {
                null
            }

            val linkedTaskTitle = current.linkedTaskId?.let { pomodoroRepository.getTaskSummary(it)?.title }

            // Atomically record FocusSession, unlock rolled cat, credit Fish Coins, and add task focus minutes.
            val settlement = pomodoroRepository.settleCompletedFocusSession(
                record = FocusSessionRecord(
                    taskId = current.linkedTaskId,
                    itemId = current.consumedBaitItemId,
                    catId = gachaResult.rolledSpecies?.catId,
                    mode = SessionMode.FOCUS,
                    outcomeStatus = SessionOutcomeStatus.COMPLETED,
                    plannedDurationSec = current.plannedDurationSec,
                    actualDurationSec = current.plannedDurationSec,
                    startTimeEpochMs = startTime,
                    endTimeEpochMs = endTime,
                    localDate = localDate,
                    fishCoinsEarned = coinsEarned,
                    taskTitleSnapshot = linkedTaskTitle
                ),
                unlockCatId = catIdToUnlock,
                unlockedTimeEpochMs = endTime,
                coinsToCredit = coinsEarned,
                linkedTaskId = current.linkedTaskId,
                focusedMinutesToAdd = plannedMinutes
            )

            if (settlement.alreadySettled) {
                timerSessionManager.completeSession()
                draftState.update { it.copy(isGiveUpDialogOpen = false) }
                return@withLock
            }

            val gachaOutcome = if (isSoloRecoveryMode) {
                GachaOutcome.DisabledSoloRecovery
            } else {
                when (gachaResult.outcome) {
                    GachaOutcomeType.NEW -> {
                        val species = checkNotNull(gachaResult.rolledSpecies)
                        val spriteKey = CatCatalog.animationFor(species.catId, CatPose.IDLE_SIT)?.spriteKey
                            ?: SpriteKey.CAT_GINGER_IDLE_SIT
                        if (settlement.unlockedNewCat) {
                            GachaOutcome.NewCat(
                                catId = species.catId,
                                name = species.name,
                                rarity = species.rarity,
                                spriteKey = spriteKey
                            )
                        } else {
                            GachaOutcome.DuplicateCat(
                                catId = species.catId,
                                name = species.name,
                                rarity = species.rarity,
                                spriteKey = spriteKey
                            )
                        }
                    }

                    GachaOutcomeType.DUPLICATE -> {
                        val species = checkNotNull(gachaResult.rolledSpecies)
                        val spriteKey = CatCatalog.animationFor(species.catId, CatPose.IDLE_SIT)?.spriteKey
                            ?: SpriteKey.CAT_GINGER_IDLE_SIT
                        GachaOutcome.DuplicateCat(
                            catId = species.catId,
                            name = species.name,
                            rarity = species.rarity,
                            spriteKey = spriteKey
                        )
                    }

                    GachaOutcomeType.NONE -> GachaOutcome.NoDrop
                }
            }

            timerSessionManager.completeSession()

            draftState.update {
                it.copy(
                    isGiveUpDialogOpen = false,
                    completionModal = SessionCompleteState(
                        plannedMinutes = plannedMinutes,
                        coinsEarned = coinsEarned,
                        gachaOutcome = gachaOutcome,
                        isSoloRecoveryMode = isSoloRecoveryMode,
                        linkedTaskTitle = linkedTaskTitle
                    )
                )
            }
        }
    }

    private suspend fun recordBreakSkipIfNeeded(outcome: AbortOutcome) {
        if (outcome is AbortOutcome.SkipBreak) {
            pomodoroRepository.recordSession(
                FocusSessionRecord(
                    taskId = null,
                    itemId = null,
                    catId = null,
                    mode = SessionMode.BREAK,
                    outcomeStatus = SessionOutcomeStatus.SKIPPED,
                    plannedDurationSec = outcome.plannedDurationSec,
                    actualDurationSec = outcome.actualDurationSec,
                    startTimeEpochMs = outcome.startedEpochMs,
                    endTimeEpochMs = outcome.endedEpochMs,
                    localDate = localDateProvider(outcome.endedEpochMs),
                    fishCoinsEarned = 0
                )
            )
        }
    }

    private fun buildUiState(
        tick: TimerTickSample,
        draft: FocusSessionDraftState,
        linkedTask: FocusTaskSummary?,
        econ: EconomyAndCatsData
    ): FocusSessionUiState {
        val snapshot = tick.snapshot
        val isIdle = snapshot.status == TimerStatus.IDLE
        val mode = if (isIdle) draft.draftMode else snapshot.mode

        val plannedMinutes = if (isIdle) {
            resolveIdleMinutes(mode, draft, econ.timerPrefs)
        } else {
            (snapshot.plannedDurationSec / 60).coerceAtLeast(1)
        }

        val totalMs = plannedMinutes * 60_000L
        val remainingMs = if (isIdle) totalMs else tick.remainingMs
        val progressFraction = if (totalMs > 0L) {
            (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        val catFoodQty = econ.storeInventory
            .firstOrNull { it.type == StoreItemType.CAT_FOOD }
            ?.ownedQuantity
            ?: 0

        val eligibility = companionEligibilityPolicy.evaluate(
            ownedCats = econ.ownedCats,
            walletBalance = econ.walletBalance,
            catFoodQuantity = catFoodQty
        )

        val availableCats = econ.ownedCats
            .sortedWith(
                compareByDescending<OwnedCat> { it.healthStatus == CatHealthStatus.HEALTHY }
                    .thenBy { it.catId }
            )
            .map { cat ->
                CompanionCatOption(
                    ownedCatId = cat.ownedCatId,
                    catId = cat.catId,
                    name = cat.species.name,
                    rarity = cat.species.rarity,
                    healthPoint = cat.healthPoint,
                    healthStatus = cat.healthStatus,
                    isSelectable = cat.healthStatus == CatHealthStatus.HEALTHY
                )
            }

        val selectedCompanion: CompanionCatOption? = when {
            mode == SessionMode.BREAK -> {
                val activeCatId = draft.draftCompanionCatId ?: snapshot.selectedCompanionCatId
                availableCats.firstOrNull { it.ownedCatId == activeCatId }
                    ?: availableCats.firstOrNull()
            }

            !isIdle -> {
                snapshot.selectedCompanionCatId?.let { id ->
                    availableCats.firstOrNull { it.ownedCatId == id }
                }
            }

            eligibility.isSoloRecoveryMode -> null

            else -> {
                val healthyOptions = availableCats.filter { it.isSelectable }
                val preferredId = draft.draftCompanionCatId ?: snapshot.selectedCompanionCatId
                healthyOptions.firstOrNull { it.ownedCatId == preferredId }
                    ?: healthyOptions.firstOrNull()
            }
        }

        val isSoloRecoveryMode = if (isIdle) {
            eligibility.isSoloRecoveryMode
        } else {
            mode == SessionMode.FOCUS && snapshot.selectedCompanionCatId == null
        }

        val normalBaitItem = econ.storeInventory.firstOrNull { it.type == StoreItemType.NORMAL_BAIT }
        val premiumBaitItem = econ.storeInventory.firstOrNull { it.type == StoreItemType.PREMIUM_BAIT }

        val effectiveBaitTier = when {
            isSoloRecoveryMode -> BaitTier.NONE
            draft.draftBaitTier == BaitTier.NORMAL_BAIT && (normalBaitItem?.ownedQuantity ?: 0) > 0 ->
                BaitTier.NORMAL_BAIT
            draft.draftBaitTier == BaitTier.PREMIUM_BAIT && (premiumBaitItem?.ownedQuantity ?: 0) > 0 ->
                BaitTier.PREMIUM_BAIT
            else -> BaitTier.NONE
        }

        val baitChips = listOf(
            BaitChipUi(
                tier = BaitTier.NONE,
                label = "None",
                inventoryItemId = null,
                ownedQuantity = 0,
                isSelected = effectiveBaitTier == BaitTier.NONE,
                isEnabled = true
            ),
            BaitChipUi(
                tier = BaitTier.NORMAL_BAIT,
                label = "Normal",
                inventoryItemId = normalBaitItem?.inventoryItemId,
                ownedQuantity = normalBaitItem?.ownedQuantity ?: 0,
                isSelected = effectiveBaitTier == BaitTier.NORMAL_BAIT,
                isEnabled = !isSoloRecoveryMode && (normalBaitItem?.ownedQuantity ?: 0) > 0
            ),
            BaitChipUi(
                tier = BaitTier.PREMIUM_BAIT,
                label = "Premium",
                inventoryItemId = premiumBaitItem?.inventoryItemId,
                ownedQuantity = premiumBaitItem?.ownedQuantity ?: 0,
                isSelected = effectiveBaitTier == BaitTier.PREMIUM_BAIT,
                isEnabled = !isSoloRecoveryMode && (premiumBaitItem?.ownedQuantity ?: 0) > 0
            )
        )

        val baitSummary = when {
            isSoloRecoveryMode ->
                "Solo Recovery: ${EconomyConfig.FISH_COINS_PER_FOCUS_MINUTE} Coin/min · Bait & Gacha locked (0%) until 1 cat is cured"
            effectiveBaitTier == BaitTier.NONE ->
                "Base cat drop: ${(EconomyConfig.GACHA_DROP_NONE * 100).toInt()}% (+streak bonus)"
            effectiveBaitTier == BaitTier.NORMAL_BAIT ->
                "Base cat drop: ${(EconomyConfig.GACHA_DROP_NORMAL_BAIT * 100).toInt()}% · Epic boost"
            else ->
                "Base cat drop: ${(EconomyConfig.GACHA_DROP_PREMIUM_BAIT * 100).toInt()}% · Epic & Legendary boost"
        }

        val graceSecondsLeft = if (tick.isInGracePeriod) {
            val remainingGraceMs = (TimerStateMachine.GRACE_PERIOD_MS - tick.activeElapsedMs).coerceAtLeast(0L)
            ((remainingGraceMs + 999L) / 1_000L).toInt()
        } else {
            0
        }

        val willBecomeSickOnGiveUp = !isSoloRecoveryMode &&
            selectedCompanion != null &&
            (selectedCompanion.healthPoint - EconomyConfig.GIVE_UP_HP_PENALTY) <= EconomyConfig.MIN_CAT_HP

        return FocusSessionUiState(
            timerStatus = snapshot.status,
            sessionMode = mode,
            plannedMinutes = plannedMinutes,
            remainingMs = remainingMs,
            progressFraction = progressFraction,
            formattedRemaining = TimerFormatter.formatMillis(remainingMs),
            isInGracePeriod = tick.isInGracePeriod,
            graceSecondsLeft = graceSecondsLeft,
            isExpiredPendingClaim = tick.isExpiredPendingClaim,
            linkedTaskId = if (isIdle) draft.draftLinkedTaskId else snapshot.linkedTaskId,
            linkedTask = linkedTask,
            activeSessionNotice = draft.activeSessionNotice,
            availableCats = availableCats,
            selectedCompanion = selectedCompanion,
            isSoloRecoveryMode = isSoloRecoveryMode,
            canCureImmediately = eligibility.canCureImmediately,
            hasCatFoodInBag = catFoodQty >= 1,
            selectedBaitTier = effectiveBaitTier,
            baitChips = baitChips,
            baitDropRateSummary = baitSummary,
            isDurationPickerOpen = draft.isDurationPickerOpen && isIdle,
            isCompanionPickerOpen = draft.isCompanionPickerOpen && isIdle,
            isGiveUpDialogOpen = draft.isGiveUpDialogOpen && !isIdle,
            giveUpWarningWillBecomeSick = willBecomeSickOnGiveUp,
            completionModal = draft.completionModal,
            canStartSession = isIdle
        )
    }

    private fun resolveIdleMinutes(
        mode: SessionMode,
        draft: FocusSessionDraftState,
        prefs: TimerPreferences
    ): Int {
        val raw = when (mode) {
            SessionMode.FOCUS -> draft.draftFocusMinutes ?: prefs.defaultFocusMinutes
            SessionMode.BREAK -> draft.draftBreakMinutes ?: prefs.defaultBreakMinutes
        }
        return clampDurationForMode(mode, raw)
    }

    private fun clampDurationForMode(mode: SessionMode, minutes: Int): Int {
        return when (mode) {
            SessionMode.FOCUS -> minutes.coerceIn(
                EconomyConfig.MIN_FOCUS_MINUTES,
                EconomyConfig.MAX_FOCUS_MINUTES
            )

            SessionMode.BREAK -> minutes.coerceIn(
                EconomyConfig.MIN_BREAK_MINUTES,
                EconomyConfig.MAX_BREAK_MINUTES
            )
        }
    }

    companion object {
        private const val TIMER_TICK_MS = 500L
        internal const val ACTIVE_SESSION_GUARD_NOTICE =
            "A timer session is already in progress. Finish or stop it before switching tasks."
        internal const val SICK_COMPANION_NOTICE =
            "This cat is sick (0 HP). Cure it in the Cafe before selecting."
        internal const val SOLO_RECOVERY_BAIT_LOCKED_NOTICE =
            "Bait is locked to None in Solo Recovery Mode until at least one cat is cured."
        internal const val BREAK_FINISHED_NOTICE =
            "Break finished! Ready for your next focus session."
    }
}
