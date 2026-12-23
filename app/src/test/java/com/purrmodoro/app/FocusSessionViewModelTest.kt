package com.purrmodoro.app

import com.purrmodoro.app.core.platform.BackgroundTimerDriver
import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.data.local.datastore.TimerPersistedState
import com.purrmodoro.app.data.local.datastore.TimerPreferences
import com.purrmodoro.app.domain.economy.CoinRewardCalculator
import com.purrmodoro.app.domain.economy.CompanionEligibilityPolicy
import com.purrmodoro.app.domain.economy.DebugGachaOverrideHolder
import com.purrmodoro.app.domain.economy.ForcedGachaOverride
import com.purrmodoro.app.domain.economy.GachaEngine
import com.purrmodoro.app.domain.model.BaitTier
import com.purrmodoro.app.domain.model.CafeSlot
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatHealthStatus
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.OwnedCat
import com.purrmodoro.app.domain.model.SessionMode
import com.purrmodoro.app.domain.model.SessionOutcomeStatus
import com.purrmodoro.app.domain.model.StoreItemType
import com.purrmodoro.app.domain.model.StoreItemWithInventory
import com.purrmodoro.app.domain.repository.CafeMutationResult
import com.purrmodoro.app.domain.repository.CafeRepository
import com.purrmodoro.app.domain.repository.EconomyMutationResult
import com.purrmodoro.app.domain.repository.EconomyRepository
import com.purrmodoro.app.feature.pomodoro.domain.CompletedFocusSettlementResult
import com.purrmodoro.app.feature.pomodoro.domain.FocusSessionRecord
import com.purrmodoro.app.feature.pomodoro.domain.FocusTaskSummary
import com.purrmodoro.app.feature.pomodoro.domain.GachaOutcome
import com.purrmodoro.app.feature.pomodoro.domain.PomodoroRepository
import com.purrmodoro.app.feature.pomodoro.domain.TimerSessionManager
import com.purrmodoro.app.feature.pomodoro.domain.TimerStateMachine
import com.purrmodoro.app.feature.pomodoro.domain.TimerStateStore
import com.purrmodoro.app.feature.pomodoro.domain.TimerStatus
import com.purrmodoro.app.feature.pomodoro.viewmodel.FocusSessionEvent
import com.purrmodoro.app.feature.pomodoro.viewmodel.FocusSessionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.random.Random
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FocusSessionViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeClock(var now: Long = 1_000_000L) : ClockProvider {
        override fun nowEpochMs(): Long = now
    }

    private class FakeTimerStateStore(
        initialState: TimerPersistedState = TimerPersistedState()
    ) : TimerStateStore {
        private val stateFlow = MutableStateFlow(initialState)
        private val prefsFlow = MutableStateFlow(TimerPreferences())

        override val timerState: Flow<TimerPersistedState> = stateFlow
        override val timerPreferences: Flow<TimerPreferences> = prefsFlow

        override suspend fun saveTimerState(state: TimerPersistedState) {
            stateFlow.value = state
        }

        override suspend fun clearTimerState() {
            stateFlow.value = stateFlow.value.copy(
                timerStatus = TimerStatus.IDLE.name,
                pausedRemainingMs = 0L,
                endEpochMs = null,
                startedEpochMs = null,
                linkedTaskId = null,
                consumedBaitItemId = null
            )
        }

        override suspend fun setDefaultFocusMinutes(minutes: Int) {
            prefsFlow.value = prefsFlow.value.copy(defaultFocusMinutes = minutes)
        }

        override suspend fun setDefaultBreakMinutes(minutes: Int) {
            prefsFlow.value = prefsFlow.value.copy(defaultBreakMinutes = minutes)
        }
    }

    private class FakeBackgroundDriver : BackgroundTimerDriver {
        override fun start(endEpochMs: Long, sessionMode: String, taskTitle: String?) = Unit
        override fun pause(remainingMs: Long, sessionMode: String, taskTitle: String?) = Unit
        override fun resume(endEpochMs: Long, sessionMode: String, taskTitle: String?) = Unit
        override fun stop() = Unit
    }

    private class FakeCafeRepo(initialCats: List<OwnedCat>) : CafeRepository {
        val catsFlow = MutableStateFlow(initialCats)
        val penaltyCalls = mutableListOf<Long>()

        override fun observeCafeSlots(): Flow<List<CafeSlot>> = MutableStateFlow(emptyList())
        override fun observeOwnedCats(): Flow<List<OwnedCat>> = catsFlow
        override suspend fun getOwnedCats(): List<OwnedCat> = catsFlow.value
        override suspend fun randomizeHealthySlotPoses() = Unit
        override suspend fun placeOrSwapCat(slotNumber: Int, ownedCatId: Long) = CafeMutationResult.Success
        override suspend fun removeCatFromSlot(slotNumber: Int) = CafeMutationResult.Success
        override suspend fun cureOrHealCat(ownedCatId: Long) = CafeMutationResult.Success

        override suspend fun applyGiveUpPenalty(ownedCatId: Long): OwnedCat? {
            penaltyCalls.add(ownedCatId)
            val updated = catsFlow.value.map { cat ->
                if (cat.ownedCatId == ownedCatId) {
                    val nextHp = (cat.healthPoint - EconomyConfig.GIVE_UP_HP_PENALTY)
                        .coerceAtLeast(EconomyConfig.MIN_CAT_HP)
                    val nextStatus = if (nextHp == 0) CatHealthStatus.SICK else CatHealthStatus.HEALTHY
                    cat.copy(healthPoint = nextHp, healthStatus = nextStatus)
                } else {
                    cat
                }
            }
            catsFlow.value = updated
            return updated.firstOrNull { it.ownedCatId == ownedCatId }
        }

        override suspend fun unlockCatIfAbsent(catId: Int, unlockedTimeEpochMs: Long): Boolean {
            if (catsFlow.value.any { it.catId == catId }) return false
            val species = CatCatalog.getById(catId) ?: return false
            val nextId = (catsFlow.value.maxOfOrNull { it.ownedCatId } ?: 0L) + 1L
            catsFlow.value = catsFlow.value + OwnedCat(
                ownedCatId = nextId,
                catId = catId,
                species = species,
                healthStatus = CatHealthStatus.HEALTHY,
                healthPoint = EconomyConfig.MAX_CAT_HP,
                unlockedTimeEpochMs = unlockedTimeEpochMs
            )
            return true
        }
    }

    private class FakeEconomyRepo(
        initialWallet: Int = EconomyConfig.STARTER_FISH_COINS,
        catFoodQty: Int = 0,
        normalBaitQty: Int = 2,
        premiumBaitQty: Int = 1
    ) : EconomyRepository {
        val walletFlow = MutableStateFlow(initialWallet)
        val inventoryFlow = MutableStateFlow(
            listOf(
                StoreItemWithInventory(1, 1L, "Cat Food", StoreItemType.CAT_FOOD, EconomyConfig.PRICE_CAT_FOOD, "Heal", catFoodQty),
                StoreItemWithInventory(2, 2L, "Normal Bait", StoreItemType.NORMAL_BAIT, EconomyConfig.PRICE_NORMAL_BAIT, "Normal", normalBaitQty),
                StoreItemWithInventory(3, 3L, "Premium Bait", StoreItemType.PREMIUM_BAIT, EconomyConfig.PRICE_PREMIUM_BAIT, "Premium", premiumBaitQty)
            )
        )

        override fun observeWalletBalance(): Flow<Int> = walletFlow
        override fun observeStoreInventory(): Flow<List<StoreItemWithInventory>> = inventoryFlow
        override suspend fun getWalletBalance(): Int = walletFlow.value
        override suspend fun buyItem(storeItemId: Int) = EconomyMutationResult.Success
        override suspend fun creditFocusCoins(amount: Int): EconomyMutationResult {
            walletFlow.value += amount
            return EconomyMutationResult.Success
        }
        override suspend fun debugGrantCoins(amount: Int) = Unit

        override suspend fun reserveBait(inventoryItemId: Long): EconomyMutationResult {
            val target = inventoryFlow.value.firstOrNull { it.inventoryItemId == inventoryItemId }
                ?: return EconomyMutationResult.Rejected("Missing item")
            if (target.ownedQuantity <= 0) return EconomyMutationResult.Rejected("Out of stock")
            inventoryFlow.value = inventoryFlow.value.map {
                if (it.inventoryItemId == inventoryItemId) it.copy(ownedQuantity = it.ownedQuantity - 1) else it
            }
            return EconomyMutationResult.Success
        }

        override suspend fun refundBait(inventoryItemId: Long): EconomyMutationResult {
            inventoryFlow.value = inventoryFlow.value.map {
                if (it.inventoryItemId == inventoryItemId) it.copy(ownedQuantity = it.ownedQuantity + 1) else it
            }
            return EconomyMutationResult.Success
        }

        fun quantityOf(type: StoreItemType): Int =
            inventoryFlow.value.first { it.type == type }.ownedQuantity
    }

    private class FakePomodoroRepo(
        tasks: List<FocusTaskSummary> = emptyList()
    ) : PomodoroRepository {
        private val tasksFlow = MutableStateFlow(tasks.associateBy { it.taskId })
        val recordedSessions = mutableListOf<FocusSessionRecord>()
        var economyRepoRef: FakeEconomyRepo? = null
        var cafeRepoRef: FakeCafeRepo? = null

        override fun observeTaskSummary(taskId: Long): Flow<FocusTaskSummary?> =
            tasksFlow.map { it[taskId] }

        override suspend fun getTaskSummary(taskId: Long): FocusTaskSummary? =
            tasksFlow.value[taskId]

        override suspend fun recordSession(record: FocusSessionRecord): Long {
            recordedSessions.add(record)
            return recordedSessions.size.toLong()
        }

        override suspend fun hasCompletedSessionForStartTime(
            mode: SessionMode,
            startTimeEpochMs: Long
        ): Boolean {
            return recordedSessions.any {
                it.mode == mode &&
                    it.outcomeStatus == SessionOutcomeStatus.COMPLETED &&
                    it.startTimeEpochMs == startTimeEpochMs
            }
        }

        val focusedMinuteAdditions = mutableListOf<Pair<Long, Int>>()

        override suspend fun addTaskFocusedMinutes(taskId: Long, minutes: Int) {
            focusedMinuteAdditions.add(taskId to minutes)
            val existing = tasksFlow.value[taskId] ?: return
            tasksFlow.value = tasksFlow.value + (
                taskId to existing.copy(totalFocusedMinutes = existing.totalFocusedMinutes + minutes)
            )
        }

        override suspend fun getCompletedFocusDates(): List<String> {
            return recordedSessions
                .filter { it.mode == SessionMode.FOCUS && it.outcomeStatus == SessionOutcomeStatus.COMPLETED }
                .map { it.localDate }
        }

        override suspend fun settleCompletedFocusSession(
            record: FocusSessionRecord,
            unlockCatId: Int?,
            unlockedTimeEpochMs: Long,
            coinsToCredit: Int,
            linkedTaskId: Long?,
            focusedMinutesToAdd: Int
        ): CompletedFocusSettlementResult {
            if (hasCompletedSessionForStartTime(record.mode, record.startTimeEpochMs)) {
                return CompletedFocusSettlementResult(alreadySettled = true, unlockedNewCat = false)
            }
            recordSession(record)
            val unlocked = if (unlockCatId != null) {
                cafeRepoRef?.unlockCatIfAbsent(unlockCatId, unlockedTimeEpochMs) ?: false
            } else {
                false
            }
            if (coinsToCredit > 0) {
                economyRepoRef?.creditFocusCoins(coinsToCredit)
            }
            if (linkedTaskId != null && focusedMinutesToAdd > 0) {
                addTaskFocusedMinutes(linkedTaskId, focusedMinutesToAdd)
            }
            return CompletedFocusSettlementResult(alreadySettled = false, unlockedNewCat = unlocked)
        }

        override suspend fun settleCompletedBreakSession(record: FocusSessionRecord): Boolean {
            if (hasCompletedSessionForStartTime(record.mode, record.startTimeEpochMs)) {
                return false
            }
            recordSession(record)
            return true
        }
    }

    private fun healthyCat(id: Long = 1L, hp: Int = 100): OwnedCat = OwnedCat(
        ownedCatId = id,
        catId = 1,
        species = CatCatalog.getById(1)!!,
        healthStatus = CatHealthStatus.HEALTHY,
        healthPoint = hp,
        unlockedTimeEpochMs = 1_000L
    )

    private fun sickCat(id: Long = 1L): OwnedCat = OwnedCat(
        ownedCatId = id,
        catId = 1,
        species = CatCatalog.getById(1)!!,
        healthStatus = CatHealthStatus.SICK,
        healthPoint = 0,
        unlockedTimeEpochMs = 1_000L
    )

    private fun createViewModel(
        clock: FakeClock = FakeClock(),
        store: FakeTimerStateStore = FakeTimerStateStore(),
        cafeRepo: FakeCafeRepo = FakeCafeRepo(listOf(healthyCat())),
        economyRepo: FakeEconomyRepo = FakeEconomyRepo(),
        pomodoroRepo: FakePomodoroRepo = FakePomodoroRepo(
            listOf(
                FocusTaskSummary(10L, "Task A", 25, "Study"),
                FocusTaskSummary(20L, "Task B", 0, "Work")
            )
        ),
        gachaEngine: GachaEngine = GachaEngine(Random(0)),
        debugGachaOverrideHolder: DebugGachaOverrideHolder = DebugGachaOverrideHolder(),
        isDebugMode: Boolean = false
    ): FocusSessionViewModel {
        val stateMachine = TimerStateMachine(clock)
        pomodoroRepo.economyRepoRef = economyRepo
        pomodoroRepo.cafeRepoRef = cafeRepo
        val manager = TimerSessionManager(stateMachine, store, FakeBackgroundDriver())
        return FocusSessionViewModel(
            timerSessionManager = manager,
            timerStateMachine = stateMachine,
            cafeRepository = cafeRepo,
            economyRepository = economyRepo,
            pomodoroRepository = pomodoroRepo,
            companionEligibilityPolicy = CompanionEligibilityPolicy(),
            coinRewardCalculator = CoinRewardCalculator(),
            gachaEngine = gachaEngine,
            debugGachaOverrideHolder = debugGachaOverrideHolder,
            clockProvider = clock,
            localDateProvider = { "2026-12-18" },
            isDebugMode = isDebugMode
        )
    }

    @Test
    fun activeSessionTaskSwitchGuardPreservesOriginalTaskAndShowsNotice() = runTest(testDispatcher) {
        val vm = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        assertNull(vm.uiState.value.linkedTaskId)

        vm.onEvent(FocusSessionEvent.OnEnterScreen(10L))
        runCurrent()
        assertEquals(10L, vm.uiState.value.linkedTaskId)
        assertEquals(10L, vm.uiState.value.linkedTask?.taskId)

        vm.onEvent(FocusSessionEvent.OnStart)
        runCurrent()
        assertEquals(TimerStatus.RUNNING, vm.uiState.value.timerStatus)
        assertEquals(10L, vm.uiState.value.linkedTaskId)

        // Attempting to open FocusSession for Task B while Task A is active preserves Task A
        vm.onEvent(FocusSessionEvent.OnEnterScreen(20L))
        runCurrent()
        assertEquals(10L, vm.uiState.value.linkedTaskId)
        assertEquals(10L, vm.uiState.value.linkedTask?.taskId)
        assertNotNull(vm.uiState.value.activeSessionNotice)
    }

    @Test
    fun soloRecoveryModeLocksBaitToNoneAndClearsCompanion() = runTest(testDispatcher) {
        val cafeRepo = FakeCafeRepo(listOf(sickCat()))
        val economyRepo = FakeEconomyRepo(initialWallet = 50, catFoodQty = 0, normalBaitQty = 3)
        val vm = createViewModel(cafeRepo = cafeRepo, economyRepo = economyRepo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        assertTrue(vm.uiState.value.isSoloRecoveryMode)
        assertTrue(vm.uiState.value.canCureImmediately)
        assertNull(vm.uiState.value.selectedCompanion)
        assertEquals(BaitTier.NONE, vm.uiState.value.selectedBaitTier)
        assertFalse(vm.uiState.value.baitChips.first { it.tier == BaitTier.NORMAL_BAIT }.isEnabled)

        vm.onEvent(FocusSessionEvent.OnSelectBait(BaitTier.NORMAL_BAIT))
        runCurrent()
        assertEquals(BaitTier.NONE, vm.uiState.value.selectedBaitTier)
        assertNotNull(vm.uiState.value.activeSessionNotice)
    }

    @Test
    fun startReservesBaitAndCancelWithinGraceRefundsWithoutRecordingSession() = runTest(testDispatcher) {
        val clock = FakeClock(now = 100_000L)
        val cafeRepo = FakeCafeRepo(listOf(healthyCat(hp = 100)))
        val economyRepo = FakeEconomyRepo(normalBaitQty = 2)
        val pomodoroRepo = FakePomodoroRepo()
        val vm = createViewModel(
            clock = clock,
            cafeRepo = cafeRepo,
            economyRepo = economyRepo,
            pomodoroRepo = pomodoroRepo
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(FocusSessionEvent.OnSelectBait(BaitTier.NORMAL_BAIT))
        runCurrent()
        vm.onEvent(FocusSessionEvent.OnStart)
        runCurrent()

        assertEquals(TimerStatus.RUNNING, vm.uiState.value.timerStatus)
        assertEquals(1, economyRepo.quantityOf(StoreItemType.NORMAL_BAIT))

        clock.now += 10_000L // 10s <= 15s Grace Period
        vm.onEvent(FocusSessionEvent.OnCancel)
        runCurrent()

        assertEquals(TimerStatus.IDLE, vm.uiState.value.timerStatus)
        assertEquals(2, economyRepo.quantityOf(StoreItemType.NORMAL_BAIT))
        assertTrue(cafeRepo.penaltyCalls.isEmpty())
        assertTrue(pomodoroRepo.recordedSessions.isEmpty())
    }

    @Test
    fun postGraceGiveUpDeducts20HpDoesNotRefundBaitAndRecordsGivenUp() = runTest(testDispatcher) {
        val clock = FakeClock(now = 100_000L)
        val cafeRepo = FakeCafeRepo(listOf(healthyCat(id = 7L, hp = 20)))
        val economyRepo = FakeEconomyRepo(normalBaitQty = 2)
        val pomodoroRepo = FakePomodoroRepo()
        val vm = createViewModel(
            clock = clock,
            cafeRepo = cafeRepo,
            economyRepo = economyRepo,
            pomodoroRepo = pomodoroRepo
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(FocusSessionEvent.OnSelectBait(BaitTier.NORMAL_BAIT))
        runCurrent()
        vm.onEvent(FocusSessionEvent.OnStart)
        runCurrent()

        clock.now += 16_000L // > 15s Grace Period
        vm.onEvent(FocusSessionEvent.OnRequestGiveUp)
        runCurrent()
        assertTrue(vm.uiState.value.isGiveUpDialogOpen)
        assertTrue(vm.uiState.value.giveUpWarningWillBecomeSick)

        vm.onEvent(FocusSessionEvent.OnConfirmGiveUp)
        runCurrent()

        assertEquals(TimerStatus.IDLE, vm.uiState.value.timerStatus)
        assertEquals(1, economyRepo.quantityOf(StoreItemType.NORMAL_BAIT)) // not refunded
        assertEquals(listOf(7L), cafeRepo.penaltyCalls)
        assertEquals(1, pomodoroRepo.recordedSessions.size)
        assertEquals(SessionOutcomeStatus.GIVEN_UP, pomodoroRepo.recordedSessions.first().outcomeStatus)
        assertEquals(0, pomodoroRepo.recordedSessions.first().fishCoinsEarned)
        assertNull(pomodoroRepo.recordedSessions.first().catId)
    }

    @Test
    fun breakSkipRecordsSkippedWithZeroPenaltyAndZeroCoins() = runTest(testDispatcher) {
        val clock = FakeClock(now = 50_000L)
        val cafeRepo = FakeCafeRepo(listOf(healthyCat()))
        val pomodoroRepo = FakePomodoroRepo()
        val vm = createViewModel(clock = clock, cafeRepo = cafeRepo, pomodoroRepo = pomodoroRepo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(FocusSessionEvent.OnSelectMode(SessionMode.BREAK))
        runCurrent()
        vm.onEvent(FocusSessionEvent.OnStart)
        runCurrent()
        assertEquals(TimerStatus.RUNNING, vm.uiState.value.timerStatus)

        clock.now += 5_000L
        vm.onEvent(FocusSessionEvent.OnSkipBreak)
        runCurrent()

        assertEquals(TimerStatus.IDLE, vm.uiState.value.timerStatus)
        assertTrue(cafeRepo.penaltyCalls.isEmpty())
        assertEquals(1, pomodoroRepo.recordedSessions.size)
        assertEquals(SessionMode.BREAK, pomodoroRepo.recordedSessions.first().mode)
        assertEquals(SessionOutcomeStatus.SKIPPED, pomodoroRepo.recordedSessions.first().outcomeStatus)
        assertEquals(0, pomodoroRepo.recordedSessions.first().fishCoinsEarned)
    }

    @Test
    fun reopenExpiredSessionShowsPendingClaimUntilClaimTapped() = runTest(testDispatcher) {
        val clock = FakeClock(now = 2_000_000L)
        val store = FakeTimerStateStore(
            TimerPersistedState(
                timerStatus = TimerStatus.RUNNING.name,
                sessionMode = SessionMode.FOCUS.name,
                endEpochMs = 1_900_000L, // already expired before reopen
                pausedRemainingMs = 0L,
                plannedDurationSec = 25 * 60,
                startedEpochMs = 400_000L,
                selectedCompanionCatId = 1L
            )
        )
        val pomodoroRepo = FakePomodoroRepo()
        val vm = createViewModel(clock = clock, store = store, pomodoroRepo = pomodoroRepo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        assertEquals(TimerStatus.RUNNING, vm.uiState.value.timerStatus)
        assertTrue(vm.uiState.value.isExpiredPendingClaim)
        assertEquals("00:00", vm.uiState.value.formattedRemaining)
        assertTrue(pomodoroRepo.recordedSessions.isEmpty())

        vm.onEvent(FocusSessionEvent.OnClaimExpiredRewards)
        runCurrent()

        assertEquals(TimerStatus.IDLE, vm.uiState.value.timerStatus)
        assertFalse(vm.uiState.value.isExpiredPendingClaim)
        assertEquals(1, pomodoroRepo.recordedSessions.size)
        assertEquals(SessionOutcomeStatus.COMPLETED, pomodoroRepo.recordedSessions.first().outcomeStatus)
        assertEquals(25, pomodoroRepo.recordedSessions.first().fishCoinsEarned)
        assertNotNull(vm.uiState.value.completionModal)
        assertEquals(25, vm.uiState.value.completionModal?.coinsEarned)
    }

    @Test
    fun liveZeroFocusCompletionWithNewCatCreditsCoinsUpdatesTaskAndOpensModal() = runTest(testDispatcher) {
        val clock = FakeClock(now = 1_000_000L)
        val cafeRepo = FakeCafeRepo(listOf(healthyCat(id = 1L)))
        val economyRepo = FakeEconomyRepo(initialWallet = 100)
        val pomodoroRepo = FakePomodoroRepo(listOf(FocusTaskSummary(10L, "Study Kotlin", 10, "Study")))
        val overrideHolder = DebugGachaOverrideHolder().apply {
            setOverride(ForcedGachaOverride(rollCat = true, forcedCatId = 2))
        }
        val vm = createViewModel(
            clock = clock,
            cafeRepo = cafeRepo,
            economyRepo = economyRepo,
            pomodoroRepo = pomodoroRepo,
            debugGachaOverrideHolder = overrideHolder,
            isDebugMode = true
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(FocusSessionEvent.OnEnterScreen(10L))
        runCurrent()
        vm.onEvent(FocusSessionEvent.OnStart)
        runCurrent()
        assertEquals(TimerStatus.RUNNING, vm.uiState.value.timerStatus)

        clock.now += 25 * 60_000L
        advanceTimeBy(500L)
        runCurrent()

        assertEquals(TimerStatus.IDLE, vm.uiState.value.timerStatus)
        assertEquals(125, economyRepo.walletFlow.value)
        assertEquals(listOf(10L to 25), pomodoroRepo.focusedMinuteAdditions)
        assertEquals(35, pomodoroRepo.getTaskSummary(10L)?.totalFocusedMinutes)
        assertEquals(2, cafeRepo.catsFlow.value.size)

        val recorded = pomodoroRepo.recordedSessions.single()
        assertEquals(SessionOutcomeStatus.COMPLETED, recorded.outcomeStatus)
        assertEquals(25, recorded.fishCoinsEarned)
        assertEquals(2, recorded.catId)
        assertEquals(10L, recorded.taskId)
        assertEquals("Study Kotlin", recorded.taskTitleSnapshot)

        val modal = vm.uiState.value.completionModal
        assertNotNull(modal)
        assertEquals(25, modal?.coinsEarned)
        assertEquals("Study Kotlin", modal?.linkedTaskTitle)
        assertTrue(modal?.gachaOutcome is GachaOutcome.NewCat)
        assertEquals(2, (modal?.gachaOutcome as GachaOutcome.NewCat).catId)
    }

    @Test
    fun duplicateCatOutcomeGivesZeroExtraRefundAndDoesNotAddDuplicate() = runTest(testDispatcher) {
        val clock = FakeClock(now = 2_000_000L)
        val cafeRepo = FakeCafeRepo(listOf(healthyCat(id = 1L)))
        val economyRepo = FakeEconomyRepo(initialWallet = 50)
        val pomodoroRepo = FakePomodoroRepo()
        val overrideHolder = DebugGachaOverrideHolder().apply {
            setOverride(ForcedGachaOverride(rollCat = true, forcedCatId = 1))
        }
        val store = FakeTimerStateStore(
            TimerPersistedState(
                timerStatus = TimerStatus.RUNNING.name,
                sessionMode = SessionMode.FOCUS.name,
                endEpochMs = 1_900_000L,
                plannedDurationSec = 25 * 60,
                startedEpochMs = 400_000L,
                selectedCompanionCatId = 1L
            )
        )
        val vm = createViewModel(
            clock = clock,
            store = store,
            cafeRepo = cafeRepo,
            economyRepo = economyRepo,
            pomodoroRepo = pomodoroRepo,
            debugGachaOverrideHolder = overrideHolder,
            isDebugMode = true
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(FocusSessionEvent.OnClaimExpiredRewards)
        runCurrent()

        assertEquals(75, economyRepo.walletFlow.value)
        assertEquals(1, cafeRepo.catsFlow.value.size)
        val modal = vm.uiState.value.completionModal
        assertTrue(modal?.gachaOutcome is GachaOutcome.DuplicateCat)
        assertEquals(1, pomodoroRepo.recordedSessions.single().catId)
    }

    @Test
    fun noDropOutcomeAwardsCoinsAndRecordsNullCatId() = runTest(testDispatcher) {
        val clock = FakeClock(now = 2_000_000L)
        val cafeRepo = FakeCafeRepo(listOf(healthyCat(id = 1L)))
        val economyRepo = FakeEconomyRepo(initialWallet = 50)
        val pomodoroRepo = FakePomodoroRepo()
        val overrideHolder = DebugGachaOverrideHolder().apply {
            setOverride(ForcedGachaOverride(rollCat = false))
        }
        val store = FakeTimerStateStore(
            TimerPersistedState(
                timerStatus = TimerStatus.RUNNING.name,
                sessionMode = SessionMode.FOCUS.name,
                endEpochMs = 1_900_000L,
                plannedDurationSec = 25 * 60,
                startedEpochMs = 400_000L,
                selectedCompanionCatId = 1L
            )
        )
        val vm = createViewModel(
            clock = clock,
            store = store,
            cafeRepo = cafeRepo,
            economyRepo = economyRepo,
            pomodoroRepo = pomodoroRepo,
            debugGachaOverrideHolder = overrideHolder,
            isDebugMode = true
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(FocusSessionEvent.OnClaimExpiredRewards)
        runCurrent()

        assertEquals(75, economyRepo.walletFlow.value)
        assertEquals(GachaOutcome.NoDrop, vm.uiState.value.completionModal?.gachaOutcome)
        assertNull(pomodoroRepo.recordedSessions.single().catId)
    }

    @Test
    fun soloRecoveryFocusCompletionAwardsCoinsPerMinuteDisablesGachaAndPreservesOverride() =
        runTest(testDispatcher) {
            val clock = FakeClock(now = 2_000_000L)
            val cafeRepo = FakeCafeRepo(listOf(sickCat(id = 1L)))
            val economyRepo = FakeEconomyRepo(initialWallet = 0)
            val pomodoroRepo = FakePomodoroRepo()
            val forced = ForcedGachaOverride(rollCat = true, forcedCatId = 2)
            val overrideHolder = DebugGachaOverrideHolder().apply { setOverride(forced) }
            val store = FakeTimerStateStore(
                TimerPersistedState(
                    timerStatus = TimerStatus.RUNNING.name,
                    sessionMode = SessionMode.FOCUS.name,
                    endEpochMs = 1_900_000L,
                    plannedDurationSec = 30 * 60,
                    startedEpochMs = 100_000L,
                    selectedCompanionCatId = null
                )
            )
            val vm = createViewModel(
                clock = clock,
                store = store,
                cafeRepo = cafeRepo,
                economyRepo = economyRepo,
                pomodoroRepo = pomodoroRepo,
                debugGachaOverrideHolder = overrideHolder
            )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
            runCurrent()

            vm.onEvent(FocusSessionEvent.OnClaimExpiredRewards)
            runCurrent()

            assertEquals(30, economyRepo.walletFlow.value)
            assertEquals(1, cafeRepo.catsFlow.value.size)
            assertEquals(forced, overrideHolder.peekOverride())
            val recorded = pomodoroRepo.recordedSessions.single()
            assertNull(recorded.catId)
            assertEquals(30, recorded.fishCoinsEarned)
            val modal = vm.uiState.value.completionModal
            assertEquals(GachaOutcome.DisabledSoloRecovery, modal?.gachaOutcome)
            assertTrue(modal?.isSoloRecoveryMode == true)
        }

    @Test
    fun reopenExpiredBreakCompletionRecordsZeroCoinsAndNoModal() = runTest(testDispatcher) {
        val clock = FakeClock(now = 2_000_000L)
        val economyRepo = FakeEconomyRepo(initialWallet = 80)
        val pomodoroRepo = FakePomodoroRepo()
        val store = FakeTimerStateStore(
            TimerPersistedState(
                timerStatus = TimerStatus.RUNNING.name,
                sessionMode = SessionMode.BREAK.name,
                endEpochMs = 1_900_000L,
                plannedDurationSec = 5 * 60,
                startedEpochMs = 1_600_000L,
                selectedCompanionCatId = null
            )
        )
        val vm = createViewModel(
            clock = clock,
            store = store,
            economyRepo = economyRepo,
            pomodoroRepo = pomodoroRepo
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(FocusSessionEvent.OnClaimExpiredRewards)
        runCurrent()

        assertEquals(TimerStatus.IDLE, vm.uiState.value.timerStatus)
        assertEquals(80, economyRepo.walletFlow.value)
        assertNull(vm.uiState.value.completionModal)
        assertNotNull(vm.uiState.value.activeSessionNotice)
        val recorded = pomodoroRepo.recordedSessions.single()
        assertEquals(SessionMode.BREAK, recorded.mode)
        assertEquals(SessionOutcomeStatus.COMPLETED, recorded.outcomeStatus)
        assertEquals(0, recorded.fishCoinsEarned)
        assertNull(recorded.catId)
    }

    @Test
    fun dismissCompletionModalClearsState() = runTest(testDispatcher) {
        val clock = FakeClock(now = 2_000_000L)
        val store = FakeTimerStateStore(
            TimerPersistedState(
                timerStatus = TimerStatus.RUNNING.name,
                sessionMode = SessionMode.FOCUS.name,
                endEpochMs = 1_900_000L,
                plannedDurationSec = 25 * 60,
                startedEpochMs = 400_000L,
                selectedCompanionCatId = 1L
            )
        )
        val vm = createViewModel(clock = clock, store = store)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(FocusSessionEvent.OnClaimExpiredRewards)
        runCurrent()
        assertNotNull(vm.uiState.value.completionModal)

        vm.onEvent(FocusSessionEvent.OnDismissCompletionModal)
        runCurrent()
        assertNull(vm.uiState.value.completionModal)
    }

    @Test
    fun claimExpiredRewardsIsIdempotentWhenSessionAlreadyRecorded() = runTest(testDispatcher) {
        val clock = FakeClock(now = 2_000_000L)
        val startedAt = 400_000L
        val economyRepo = FakeEconomyRepo(initialWallet = 100)
        val pomodoroRepo = FakePomodoroRepo().apply {
            recordedSessions.add(
                FocusSessionRecord(
                    taskId = null,
                    itemId = null,
                    catId = null,
                    mode = SessionMode.FOCUS,
                    outcomeStatus = SessionOutcomeStatus.COMPLETED,
                    plannedDurationSec = 25 * 60,
                    actualDurationSec = 25 * 60,
                    startTimeEpochMs = startedAt,
                    endTimeEpochMs = 1_900_000L,
                    localDate = "2026-12-20",
                    fishCoinsEarned = 25
                )
            )
        }
        val store = FakeTimerStateStore(
            TimerPersistedState(
                timerStatus = TimerStatus.RUNNING.name,
                sessionMode = SessionMode.FOCUS.name,
                endEpochMs = 1_900_000L,
                plannedDurationSec = 25 * 60,
                startedEpochMs = startedAt,
                selectedCompanionCatId = 1L
            )
        )
        val vm = createViewModel(
            clock = clock,
            store = store,
            economyRepo = economyRepo,
            pomodoroRepo = pomodoroRepo
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(FocusSessionEvent.OnClaimExpiredRewards)
        runCurrent()

        assertEquals(TimerStatus.IDLE, vm.uiState.value.timerStatus)
        assertEquals(100, economyRepo.walletFlow.value)
        assertEquals(1, pomodoroRepo.recordedSessions.size)
        assertNull(vm.uiState.value.completionModal)
    }

    @Test
    fun debugFastForwardJumpsTo3sAndCompletesWhenEnabled() = runTest(testDispatcher) {
        val clock = FakeClock(now = 1_000_000L)
        val economyRepo = FakeEconomyRepo(initialWallet = 50)
        val pomodoroRepo = FakePomodoroRepo()
        val overrideHolder = DebugGachaOverrideHolder().apply {
            setOverride(ForcedGachaOverride(rollCat = false))
        }
        val vm = createViewModel(
            clock = clock,
            economyRepo = economyRepo,
            pomodoroRepo = pomodoroRepo,
            debugGachaOverrideHolder = overrideHolder,
            isDebugMode = true
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(FocusSessionEvent.OnEnterScreen(null))
        runCurrent()
        vm.onEvent(FocusSessionEvent.OnStart)
        runCurrent()
        assertTrue(vm.uiState.value.isInGracePeriod)

        vm.onEvent(FocusSessionEvent.OnDebugFastForward)
        runCurrent()
        assertEquals(TimerStatus.RUNNING, vm.uiState.value.timerStatus)
        assertEquals(3_000L, vm.uiState.value.remainingMs)
        assertEquals("00:03", vm.uiState.value.formattedRemaining)
        assertFalse(vm.uiState.value.isInGracePeriod)

        clock.now += 3_000L
        advanceTimeBy(500L)
        runCurrent()

        assertEquals(TimerStatus.IDLE, vm.uiState.value.timerStatus)
        assertEquals(75, economyRepo.walletFlow.value)
        assertNotNull(vm.uiState.value.completionModal)
    }

    @Test
    fun debugFastForwardIsNoOpInReleaseMode() = runTest(testDispatcher) {
        val clock = FakeClock(now = 1_000_000L)
        val vm = createViewModel(clock = clock, isDebugMode = false)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(FocusSessionEvent.OnStart)
        runCurrent()
        val remainingBefore = vm.uiState.value.remainingMs

        vm.onEvent(FocusSessionEvent.OnDebugFastForward)
        runCurrent()
        assertEquals(remainingBefore, vm.uiState.value.remainingMs)
        assertTrue(vm.uiState.value.isInGracePeriod)
    }

    @Test
    fun debugFastForwardIsNoOpWhenAlreadyExpiredPendingClaim() = runTest(testDispatcher) {
        val clock = FakeClock(now = 2_000_000L)
        val store = FakeTimerStateStore(
            TimerPersistedState(
                timerStatus = TimerStatus.RUNNING.name,
                sessionMode = SessionMode.FOCUS.name,
                endEpochMs = 1_900_000L,
                plannedDurationSec = 25 * 60,
                startedEpochMs = 400_000L,
                selectedCompanionCatId = 1L
            )
        )
        val vm = createViewModel(clock = clock, store = store, isDebugMode = true)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        assertTrue(vm.uiState.value.isExpiredPendingClaim)
        vm.onEvent(FocusSessionEvent.OnDebugFastForward)
        runCurrent()

        assertTrue(vm.uiState.value.isExpiredPendingClaim)
        assertEquals(0L, vm.uiState.value.remainingMs)
        assertEquals("00:00", vm.uiState.value.formattedRemaining)
    }

    @Test
    fun pauseAndGiveUpAreBlockedWhenSessionIsExpiredPendingClaim() = runTest(testDispatcher) {
        val clock = FakeClock(now = 2_000_000L)
        val store = FakeTimerStateStore(
            TimerPersistedState(
                timerStatus = TimerStatus.RUNNING.name,
                sessionMode = SessionMode.FOCUS.name,
                endEpochMs = 1_900_000L,
                plannedDurationSec = 25 * 60,
                startedEpochMs = 400_000L,
                selectedCompanionCatId = 1L
            )
        )
        val cafeRepo = FakeCafeRepo(listOf(healthyCat(hp = 100)))
        val vm = createViewModel(clock = clock, store = store, cafeRepo = cafeRepo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(FocusSessionEvent.OnPause)
        runCurrent()
        assertEquals(TimerStatus.RUNNING, vm.uiState.value.timerStatus)
        assertTrue(vm.uiState.value.isExpiredPendingClaim)

        vm.onEvent(FocusSessionEvent.OnConfirmGiveUp)
        runCurrent()
        assertEquals(100, cafeRepo.catsFlow.value.first().healthPoint)
        assertTrue(vm.uiState.value.isExpiredPendingClaim)
    }

    @Test
    fun debugGachaOverrideIsIgnoredInReleaseMode() = runTest(testDispatcher) {
        val clock = FakeClock(now = 1_000_000L)
        val overrideHolder = DebugGachaOverrideHolder().apply {
            setOverride(ForcedGachaOverride(rollCat = true, forcedCatId = 3))
        }
        val cafeRepo = FakeCafeRepo(listOf(healthyCat()))
        val vm = createViewModel(
            clock = clock,
            cafeRepo = cafeRepo,
            gachaEngine = GachaEngine(random = Random(42)),
            debugGachaOverrideHolder = overrideHolder,
            isDebugMode = false
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(FocusSessionEvent.OnStart)
        runCurrent()
        clock.now += 25 * 60_000L
        advanceTimeBy(600L)
        runCurrent()

        // Release mode must not consume the debug override.
        assertNotNull(overrideHolder.peekOverride())
    }
}
