package com.purrmodoro.app.feature.cafe.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.domain.common.StreakCalculator
import com.purrmodoro.app.domain.common.TimerFormatter
import com.purrmodoro.app.domain.economy.DebugDemoSeeder
import com.purrmodoro.app.domain.economy.DebugGachaOverrideHolder
import com.purrmodoro.app.domain.model.CafeSlotStatus
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatHealthStatus
import com.purrmodoro.app.domain.model.CatPose
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.SpriteKey
import com.purrmodoro.app.domain.model.StoreItemType
import com.purrmodoro.app.domain.repository.CafeMutationResult
import com.purrmodoro.app.domain.repository.CafeRepository
import com.purrmodoro.app.domain.repository.EconomyMutationResult
import com.purrmodoro.app.domain.repository.EconomyRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

private data class CafeTransientState(
    val isDrawerOpen: Boolean = false,
    val activeDrawerTab: CafeDrawerTab = CafeDrawerTab.CATDEX,
    val pendingTargetSlotNumber: Int? = null,
    val isHealthModalOpen: Boolean = false,
    val promptCureForCatId: Long? = null,
    val activePetReactions: Map<Int, PetReactionState> = emptyMap(),
    val feedbackMessage: String? = null,
    val forcedGachaLabel: String = "Auto"
)

private data class CafeCoreData(
    val walletBalance: Int,
    val streakDays: Int,
    val cafeSlots: List<com.purrmodoro.app.domain.model.CafeSlot>,
    val ownedCats: List<com.purrmodoro.app.domain.model.OwnedCat>,
    val storeInventory: List<com.purrmodoro.app.domain.model.StoreItemWithInventory>
)

@OptIn(ExperimentalCoroutinesApi::class)
class CafeViewModel(
    private val cafeRepository: CafeRepository,
    private val economyRepository: EconomyRepository,
    private val debugGachaOverrideHolder: DebugGachaOverrideHolder,
    private val debugDemoSeeder: DebugDemoSeeder? = null,
    completedFocusDatesFlow: Flow<List<String>>,
    private val clockProvider: ClockProvider,
    private val todayLocalDateProvider: () -> String,
    timerSnapshotFlow: Flow<CafeTimerSnapshot> = flowOf(CafeTimerSnapshot()),
    private val random: Random = Random.Default,
    private val randomizeOnFirstEnter: Boolean = false,
    private val isDebugMode: Boolean = false
) : ViewModel() {

    private val transientState = MutableStateFlow(CafeTransientState())
    private val todayLocalDateState = MutableStateFlow(todayLocalDateProvider())

    private val petReactionJobs = mutableMapOf<Int, Job>()
    private var reactionSequenceCounter: Long = 0L
    private var hasEnteredCafeOnce: Boolean = false

    private val streakDaysFlow: Flow<Int> = combine(
        completedFocusDatesFlow,
        todayLocalDateState
    ) { completedDates, todayDate ->
        calculateLocalDateStreak(completedDates = completedDates, todayIsoDate = todayDate)
    }

    private val activeTimerPillFlow: Flow<CafeActiveTimerPill?> = timerSnapshotFlow.flatMapLatest { snapshot ->
        when {
            snapshot.timerStatus == TIMER_STATUS_RUNNING && snapshot.endEpochMs != null -> flow {
                while (true) {
                    val remainingMs = (snapshot.endEpochMs - clockProvider.nowEpochMs()).coerceAtLeast(0L)
                    val isExpired = remainingMs == 0L
                    emit(
                        CafeActiveTimerPill(
                            isRunning = true,
                            isBreak = snapshot.sessionMode == SESSION_MODE_BREAK,
                            formattedRemaining = TimerFormatter.formatMillis(remainingMs),
                            isExpiredPendingClaim = isExpired
                        )
                    )
                    if (isExpired) {
                        break
                    }
                    delay(TIMER_TICK_MS)
                }
            }

            snapshot.timerStatus == TIMER_STATUS_PAUSED -> flowOf(
                CafeActiveTimerPill(
                    isRunning = false,
                    isBreak = snapshot.sessionMode == SESSION_MODE_BREAK,
                    formattedRemaining = TimerFormatter.formatMillis(snapshot.pausedRemainingMs.coerceAtLeast(0L)),
                    isExpiredPendingClaim = false
                )
            )

            else -> flowOf(null)
        }
    }.distinctUntilChanged()

    private val coreDataFlow: Flow<CafeCoreData> = combine(
        economyRepository.observeWalletBalance(),
        streakDaysFlow,
        cafeRepository.observeCafeSlots(),
        cafeRepository.observeOwnedCats(),
        economyRepository.observeStoreInventory()
    ) { walletBalance, streakDays, cafeSlots, ownedCats, storeInventory ->
        CafeCoreData(
            walletBalance = walletBalance,
            streakDays = streakDays,
            cafeSlots = cafeSlots.sortedBy { it.slotNumber },
            ownedCats = ownedCats,
            storeInventory = storeInventory
        )
    }

    val uiState: StateFlow<CafeUiState> = combine(
        coreDataFlow,
        transientState,
        activeTimerPillFlow,
        debugGachaOverrideHolder.overrideFlow
    ) { core, transient, activeTimerPill, forcedOverride ->
        val sickCatCount = core.ownedCats.count { it.healthStatus == CatHealthStatus.SICK }
        val healthyCatCount = core.ownedCats.count { it.healthStatus == CatHealthStatus.HEALTHY }
        val forcedLabel = when {
            !isDebugMode || forcedOverride == null -> "Auto"
            !forcedOverride.rollCat -> "No Cat"
            else -> forcedOverride.forcedCatId?.let { CatCatalog.getById(it)?.name } ?: "Auto"
        }
        CafeUiState(
            walletBalance = core.walletBalance,
            streakDays = core.streakDays,
            cafeSlots = core.cafeSlots,
            ownedCats = core.ownedCats,
            storeInventory = core.storeInventory,
            sickCatCount = sickCatCount,
            healthyCatCount = healthyCatCount,
            isDrawerOpen = transient.isDrawerOpen,
            activeDrawerTab = transient.activeDrawerTab,
            pendingTargetSlotNumber = transient.pendingTargetSlotNumber,
            isHealthModalOpen = transient.isHealthModalOpen,
            promptCureForCatId = transient.promptCureForCatId,
            activePetReactions = transient.activePetReactions,
            feedbackMessage = transient.feedbackMessage,
            forcedGachaLabel = forcedLabel,
            activeTimerPill = activeTimerPill
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CafeUiState()
    )

    fun onEvent(event: CafeUiEvent) {
        when (event) {
            CafeUiEvent.OnEnterCafe -> handleEnterCafe()
            CafeUiEvent.OnRefreshClock -> todayLocalDateState.value = todayLocalDateProvider()
            is CafeUiEvent.OnTapCatInSlot -> handleTapCatInSlot(event.slotNumber)
            is CafeUiEvent.OnTapEmptySlot -> handleTapEmptySlot(event.slotNumber)
            CafeUiEvent.OnOpenMenuDrawer -> transientState.update {
                it.copy(
                    isDrawerOpen = true,
                    activeDrawerTab = CafeDrawerTab.CATDEX,
                    pendingTargetSlotNumber = null,
                    isHealthModalOpen = false,
                    promptCureForCatId = null
                )
            }

            CafeUiEvent.OnOpenShopDrawer -> transientState.update {
                it.copy(
                    isDrawerOpen = true,
                    activeDrawerTab = CafeDrawerTab.SHOP,
                    pendingTargetSlotNumber = null,
                    isHealthModalOpen = false,
                    promptCureForCatId = null
                )
            }

            CafeUiEvent.OnDismissDrawer -> transientState.update {
                it.copy(isDrawerOpen = false, pendingTargetSlotNumber = null)
            }

            is CafeUiEvent.OnSelectDrawerTab -> transientState.update {
                it.copy(
                    activeDrawerTab = event.tab,
                    pendingTargetSlotNumber = if (event.tab == CafeDrawerTab.CATDEX) {
                        it.pendingTargetSlotNumber
                    } else {
                        null
                    }
                )
            }

            CafeUiEvent.OnOpenHealthModal -> transientState.update {
                it.copy(
                    isHealthModalOpen = true,
                    isDrawerOpen = false,
                    pendingTargetSlotNumber = null,
                    promptCureForCatId = null
                )
            }

            CafeUiEvent.OnDismissHealthModal -> transientState.update {
                it.copy(isHealthModalOpen = false)
            }

            is CafeUiEvent.OnPlaceOrSwapCat -> handlePlaceOrSwapCat(event.ownedCatId, event.targetSlotNumber)
            is CafeUiEvent.OnRemoveCatFromSlot -> handleRemoveCatFromSlot(event.slotNumber)
            is CafeUiEvent.OnCureOrHealCat -> handleCureOrHealCat(event.ownedCatId)
            is CafeUiEvent.OnBuyStoreItem -> handleBuyStoreItem(event.storeItemId)
            CafeUiEvent.OnUseCatFoodFromBag -> handleUseCatFoodFromBag()
            CafeUiEvent.OnDismissCurePrompt -> transientState.update {
                it.copy(promptCureForCatId = null)
            }

            CafeUiEvent.OnConsumeFeedbackMessage -> transientState.update {
                it.copy(feedbackMessage = null)
            }

            CafeUiEvent.OnDebugGrantCoins -> {
                if (isDebugMode) handleDebugGrantCoins()
            }
            is CafeUiEvent.OnDebugSetForcedGacha -> {
                if (isDebugMode) {
                    debugGachaOverrideHolder.setOverride(event.override)
                    transientState.update { it.copy(forcedGachaLabel = event.label) }
                }
            }
            CafeUiEvent.OnDebugSeedDemoData -> {
                if (isDebugMode) handleDebugSeedDemoData()
            }
            CafeUiEvent.OnDebugResetDemoData -> {
                if (isDebugMode) handleDebugResetDemoData()
            }
        }
    }

    private fun handleEnterCafe() {
        todayLocalDateState.value = todayLocalDateProvider()
        val shouldRandomize = hasEnteredCafeOnce || randomizeOnFirstEnter
        hasEnteredCafeOnce = true
        if (shouldRandomize) {
            viewModelScope.launch {
                cafeRepository.randomizeHealthySlotPoses()
            }
        }
    }

    private fun handleTapCatInSlot(slotNumber: Int) {
        val slot = uiState.value.cafeSlots.firstOrNull { it.slotNumber == slotNumber } ?: return
        val cat = slot.ownedCat ?: return

        val isSick = slot.status == CafeSlotStatus.SICK || cat.healthStatus == CatHealthStatus.SICK
        if (!isSick && slot.status == CafeSlotStatus.SLEEP) {
            return
        }
        val reactionPose = if (isSick) {
            CatPose.HISS
        } else {
            val isLyingSlot = slot.slotNumber % 2 == 0
            val reactions = if (isLyingSlot) {
                CatCatalog.lieTapReactions
            } else {
                CatCatalog.sitTapReactions
            }
            reactions[random.nextInt(reactions.size)]
        }
        val overlayKey = if (isSick) {
            SpriteKey.OVERLAY_SICK_PET_REACTION
        } else {
            SpriteKey.OVERLAY_PET_HEARTS
        }

        reactionSequenceCounter += 1L
        val token = clockProvider.nowEpochMs() * 1_000L + reactionSequenceCounter
        val reactionState = PetReactionState(
            pose = reactionPose,
            overlayKey = overlayKey,
            triggeredAtToken = token
        )

        transientState.update { current ->
            current.copy(
                activePetReactions = current.activePetReactions + (slotNumber to reactionState)
            )
        }

        petReactionJobs[slotNumber]?.cancel()
        petReactionJobs[slotNumber] = viewModelScope.launch {
            delay(PET_REACTION_DURATION_MS)
            transientState.update { current ->
                val active = current.activePetReactions[slotNumber]
                if (active?.triggeredAtToken == token) {
                    current.copy(activePetReactions = current.activePetReactions - slotNumber)
                } else {
                    current
                }
            }
        }
    }

    private fun handleTapEmptySlot(slotNumber: Int) {
        if (slotNumber !in 1..3) return
        transientState.update {
            it.copy(
                isDrawerOpen = true,
                activeDrawerTab = CafeDrawerTab.CATDEX,
                pendingTargetSlotNumber = slotNumber,
                isHealthModalOpen = false,
                promptCureForCatId = null
            )
        }
    }

    private fun handlePlaceOrSwapCat(ownedCatId: Long, targetSlotNumber: Int) {
        val wasTargetingEmptySlot = transientState.value.pendingTargetSlotNumber == targetSlotNumber
        viewModelScope.launch {
            when (val result = cafeRepository.placeOrSwapCat(targetSlotNumber, ownedCatId)) {
                CafeMutationResult.Success -> {
                    val catName = uiState.value.ownedCats
                        .firstOrNull { it.ownedCatId == ownedCatId }
                        ?.species
                        ?.name
                        ?: "Cat"
                    transientState.update {
                        it.copy(
                            isDrawerOpen = if (wasTargetingEmptySlot) false else it.isDrawerOpen,
                            pendingTargetSlotNumber = null,
                            feedbackMessage = "$catName placed in Slot $targetSlotNumber."
                        )
                    }
                }

                is CafeMutationResult.Rejected -> {
                    transientState.update { it.copy(feedbackMessage = result.reason) }
                }
            }
        }
    }

    private fun handleRemoveCatFromSlot(slotNumber: Int) {
        viewModelScope.launch {
            when (val result = cafeRepository.removeCatFromSlot(slotNumber)) {
                CafeMutationResult.Success -> {
                    transientState.update {
                        it.copy(feedbackMessage = "Slot $slotNumber is now empty.")
                    }
                }

                is CafeMutationResult.Rejected -> {
                    transientState.update { it.copy(feedbackMessage = result.reason) }
                }
            }
        }
    }

    private fun handleCureOrHealCat(ownedCatId: Long) {
        viewModelScope.launch {
            when (val result = cafeRepository.cureOrHealCat(ownedCatId)) {
                CafeMutationResult.Success -> {
                    val catName = uiState.value.ownedCats
                        .firstOrNull { it.ownedCatId == ownedCatId }
                        ?.species
                        ?.name
                        ?: "Cat"
                    transientState.update { current ->
                        current.copy(
                            promptCureForCatId = if (current.promptCureForCatId == ownedCatId) {
                                null
                            } else {
                                current.promptCureForCatId
                            },
                            feedbackMessage = "$catName restored to ${EconomyConfig.MAX_CAT_HP} HP!"
                        )
                    }
                }

                is CafeMutationResult.Rejected -> {
                    transientState.update { it.copy(feedbackMessage = result.reason) }
                }
            }
        }
    }

    private fun handleBuyStoreItem(storeItemId: Int) {
        viewModelScope.launch {
            when (val result = economyRepository.buyItem(storeItemId)) {
                EconomyMutationResult.Success -> {
                    val itemName = uiState.value.storeInventory
                        .firstOrNull { it.storeItemId == storeItemId }
                        ?.name
                        ?: "Item"
                    transientState.update {
                        it.copy(feedbackMessage = "Bought 1 $itemName!")
                    }
                }

                is EconomyMutationResult.Rejected -> {
                    transientState.update { it.copy(feedbackMessage = result.reason) }
                }
            }
        }
    }

    private fun handleUseCatFoodFromBag() {
        val state = uiState.value
        val catFoodQty = state.storeInventory
            .firstOrNull { it.type == StoreItemType.CAT_FOOD }
            ?.ownedQuantity
            ?: 0

        when {
            catFoodQty <= 0 -> {
                transientState.update {
                    it.copy(
                        feedbackMessage = "Need Cat Food (${EconomyConfig.PRICE_CAT_FOOD} coins)."
                    )
                }
            }

            state.ownedCats.none { it.healthPoint < EconomyConfig.MAX_CAT_HP } -> {
                transientState.update {
                    it.copy(feedbackMessage = "All cats are already at full HP!")
                }
            }

            else -> {
                transientState.update {
                    it.copy(
                        isDrawerOpen = false,
                        pendingTargetSlotNumber = null,
                        isHealthModalOpen = true
                    )
                }
            }
        }
    }

    private fun handleDebugGrantCoins() {
        viewModelScope.launch {
            economyRepository.debugGrantCoins(EconomyConfig.DEBUG_GRANT_COINS_AMOUNT)
            transientState.update {
                it.copy(feedbackMessage = "+${EconomyConfig.DEBUG_GRANT_COINS_AMOUNT} Fish Coins granted.")
            }
        }
    }

    private fun handleDebugSeedDemoData() {
        val seeder = debugDemoSeeder ?: return
        viewModelScope.launch {
            seeder.seedDemoData()
            todayLocalDateState.value = todayLocalDateProvider()
            transientState.update {
                it.copy(
                    activePetReactions = emptyMap(),
                    feedbackMessage = "Demo data seeded (Cafe, Tasks & 30d Stats)."
                )
            }
        }
    }

    private fun handleDebugResetDemoData() {
        val seeder = debugDemoSeeder ?: return
        viewModelScope.launch {
            seeder.resetToFreshState()
            todayLocalDateState.value = todayLocalDateProvider()
            transientState.update {
                it.copy(
                    activePetReactions = emptyMap(),
                    feedbackMessage = "Reset to clean starter state."
                )
            }
        }
    }

    companion object {
        const val PET_REACTION_DURATION_MS = 1_200L
        private const val TIMER_TICK_MS = 1_000L
        private const val TIMER_STATUS_RUNNING = "RUNNING"
        private const val TIMER_STATUS_PAUSED = "PAUSED"
        private const val SESSION_MODE_BREAK = "BREAK"

        internal fun calculateLocalDateStreak(
            completedDates: List<String>,
            todayIsoDate: String
        ): Int = StreakCalculator.calculateLocalDateStreak(completedDates, todayIsoDate)
    }
}
