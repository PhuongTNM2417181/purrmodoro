package com.purrmodoro.app

import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.domain.economy.DebugGachaOverrideHolder
import com.purrmodoro.app.domain.economy.ForcedGachaOverride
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
import com.purrmodoro.app.domain.repository.CafeMutationResult
import com.purrmodoro.app.domain.repository.CafeRepository
import com.purrmodoro.app.domain.repository.EconomyMutationResult
import com.purrmodoro.app.domain.repository.EconomyRepository
import com.purrmodoro.app.feature.cafe.viewmodel.CafeDrawerTab
import com.purrmodoro.app.feature.cafe.viewmodel.CafeTimerSnapshot
import com.purrmodoro.app.feature.cafe.viewmodel.CafeUiEvent
import com.purrmodoro.app.feature.cafe.viewmodel.CafeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class CafeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `calculateLocalDateStreak handles mid-day grace, leap year, and future clock rollback`() {
        val leapYearDates = listOf("2024-03-01", "2024-02-29", "2024-02-28", "2024-02-28", "2024-03-05")
        assertEquals(
            3,
            CafeViewModel.calculateLocalDateStreak(
                completedDates = leapYearDates,
                todayIsoDate = "2024-03-02" // Mid-day grace from yesterday (2024-03-01)
            )
        )

        assertEquals(
            0,
            CafeViewModel.calculateLocalDateStreak(
                completedDates = listOf("2026-12-14"),
                todayIsoDate = "2026-12-17"
            )
        )

        assertEquals(
            2,
            CafeViewModel.calculateLocalDateStreak(
                completedDates = listOf("2026-01-01", "2025-12-31"),
                todayIsoDate = "2026-01-01"
            )
        )
    }

    @Test
    fun `first OnEnterCafe preserves seeded IDLE pose and re-entry randomizes healthy poses`() = runTest {
        val fakeCafeRepo = FakeCafeRepository(initialHealthyMochiSlots())
        val fakeEconomyRepo = FakeEconomyRepository()
        val vm = createViewModel(fakeCafeRepo, fakeEconomyRepo)

        val collectJob = launch { vm.uiState.collect { } }
        runCurrent()

        vm.onEvent(CafeUiEvent.OnEnterCafe)
        runCurrent()
        assertEquals(0, fakeCafeRepo.randomizeCallCount)

        vm.onEvent(CafeUiEvent.OnEnterCafe)
        runCurrent()
        assertEquals(1, fakeCafeRepo.randomizeCallCount)

        collectJob.cancel()
    }

    @Test
    fun `tapping healthy cat triggers transient reaction and survives rapid taps`() = runTest {
        val fakeCafeRepo = FakeCafeRepository(initialHealthyMochiSlots())
        val fakeEconomyRepo = FakeEconomyRepository()
        val vm = createViewModel(fakeCafeRepo, fakeEconomyRepo, random = Random(42))

        val collectJob = launch { vm.uiState.collect { } }
        runCurrent()

        vm.onEvent(CafeUiEvent.OnTapCatInSlot(slotNumber = 1))
        runCurrent()
        val firstReaction = vm.uiState.value.activePetReactions[1]
        assertNotNull(firstReaction)
        assertTrue(firstReaction!!.pose in CatCatalog.healthyTapReactions)
        assertEquals(SpriteKey.OVERLAY_PET_HEARTS, firstReaction.overlayKey)
        assertNull(vm.uiState.value.promptCureForCatId)

        // Rapid second tap after 600ms cancels the first timer and keeps a reaction active past 1200ms
        advanceTimeBy(600L)
        vm.onEvent(CafeUiEvent.OnTapCatInSlot(slotNumber = 1))
        runCurrent()
        val secondReaction = vm.uiState.value.activePetReactions[1]
        assertNotNull(secondReaction)
        assertTrue(secondReaction!!.triggeredAtToken != firstReaction.triggeredAtToken)

        advanceTimeBy(700L) // 1300ms after first tap, 700ms after second tap
        runCurrent()
        assertNotNull(vm.uiState.value.activePetReactions[1])

        advanceTimeBy(600L) // 1300ms after second tap -> cleared
        runCurrent()
        assertNull(vm.uiState.value.activePetReactions[1])

        collectJob.cancel()
    }

    @Test
    fun `tapping sick cat triggers HISS reaction without opening cure prompt`() = runTest {
        val sickMochi = OwnedCat(
            ownedCatId = 1L,
            catId = 1,
            species = CatCatalog.getById(1)!!,
            healthStatus = CatHealthStatus.SICK,
            healthPoint = 0,
            unlockedTimeEpochMs = 1_000L
        )
        val sickSlots = listOf(
            CafeSlot(1, sickMochi, CafeSlotStatus.SICK, 0.50f, 0.72f),
            CafeSlot(2, null, CafeSlotStatus.EMPTY, 0.24f, 0.72f),
            CafeSlot(3, null, CafeSlotStatus.EMPTY, 0.76f, 0.72f)
        )
        val fakeCafeRepo = FakeCafeRepository(sickSlots, listOf(sickMochi))
        val fakeEconomyRepo = FakeEconomyRepository()
        val vm = createViewModel(fakeCafeRepo, fakeEconomyRepo)

        val collectJob = launch { vm.uiState.collect { } }
        runCurrent()

        assertEquals(1, vm.uiState.value.sickCatCount)
        assertEquals(0, vm.uiState.value.healthyCatCount)

        vm.onEvent(CafeUiEvent.OnTapCatInSlot(slotNumber = 1))
        runCurrent()

        val reaction = vm.uiState.value.activePetReactions[1]
        assertNotNull(reaction)
        assertEquals(CatPose.HISS, reaction!!.pose)
        assertEquals(SpriteKey.OVERLAY_SICK_PET_REACTION, reaction.overlayKey)
        assertNull(vm.uiState.value.promptCureForCatId)

        collectJob.cancel()
    }

    @Test
    fun `HUD shortcuts and empty slot tap update drawer and modal targets`() = runTest {
        val fakeCafeRepo = FakeCafeRepository(initialHealthyMochiSlots())
        val fakeEconomyRepo = FakeEconomyRepository()
        val vm = createViewModel(fakeCafeRepo, fakeEconomyRepo)

        val collectJob = launch { vm.uiState.collect { } }
        runCurrent()

        vm.onEvent(CafeUiEvent.OnTapEmptySlot(2))
        runCurrent()
        assertTrue(vm.uiState.value.isDrawerOpen)
        assertEquals(CafeDrawerTab.CATDEX, vm.uiState.value.activeDrawerTab)
        assertEquals(2, vm.uiState.value.pendingTargetSlotNumber)

        vm.onEvent(CafeUiEvent.OnOpenShopDrawer)
        runCurrent()
        assertTrue(vm.uiState.value.isDrawerOpen)
        assertEquals(CafeDrawerTab.SHOP, vm.uiState.value.activeDrawerTab)
        assertNull(vm.uiState.value.pendingTargetSlotNumber)

        vm.onEvent(CafeUiEvent.OnOpenHealthModal)
        runCurrent()
        assertFalse(vm.uiState.value.isDrawerOpen)
        assertTrue(vm.uiState.value.isHealthModalOpen)

        collectJob.cancel()
    }

    @Test
    fun `active timer snapshot computes live remaining time from endEpochMs`() = runTest {
        val fakeCafeRepo = FakeCafeRepository(initialHealthyMochiSlots())
        val fakeEconomyRepo = FakeEconomyRepository()
        val timerFlow = MutableStateFlow(
            CafeTimerSnapshot(
                timerStatus = "RUNNING",
                sessionMode = "FOCUS",
                endEpochMs = 100_000L + 18 * 60_000L + 42_000L
            )
        )
        val vm = createViewModel(
            fakeCafeRepo = fakeCafeRepo,
            fakeEconomyRepo = fakeEconomyRepo,
            nowEpochMs = 100_000L,
            timerFlow = timerFlow
        )

        val collectJob = launch { vm.uiState.collect { } }
        runCurrent()

        val pill = vm.uiState.value.activeTimerPill
        assertNotNull(pill)
        assertTrue(pill!!.isRunning)
        assertFalse(pill.isBreak)
        assertEquals("18:42", pill.formattedRemaining)

        timerFlow.value = CafeTimerSnapshot(
            timerStatus = "PAUSED",
            sessionMode = "BREAK",
            pausedRemainingMs = 4 * 60_000L + 15_000L
        )
        runCurrent()
        val pausedPill = vm.uiState.value.activeTimerPill
        assertNotNull(pausedPill)
        assertFalse(pausedPill!!.isRunning)
        assertTrue(pausedPill.isBreak)
        assertEquals("04:15", pausedPill.formattedRemaining)

        collectJob.cancel()
    }

    @Test
    fun `tapping sleeping healthy cat does not trigger reaction`() = runTest {
        val mochi = OwnedCat(
            ownedCatId = 1L,
            catId = 1,
            species = CatCatalog.getById(1)!!,
            healthStatus = CatHealthStatus.HEALTHY,
            healthPoint = 100,
            unlockedTimeEpochMs = 1_000L
        )
        val sleepingSlots = listOf(
            CafeSlot(1, mochi, CafeSlotStatus.SLEEP, 0.50f, 0.72f),
            CafeSlot(2, null, CafeSlotStatus.EMPTY, 0.24f, 0.72f),
            CafeSlot(3, null, CafeSlotStatus.EMPTY, 0.76f, 0.72f)
        )
        val vm = createViewModel(FakeCafeRepository(sleepingSlots, listOf(mochi)), FakeEconomyRepository())
        val collectJob = launch { vm.uiState.collect { } }
        runCurrent()

        vm.onEvent(CafeUiEvent.OnTapCatInSlot(slotNumber = 1))
        runCurrent()

        assertNull(vm.uiState.value.activePetReactions[1])
        collectJob.cancel()
    }

    @Test
    fun `sit and lie slots strictly use matching reaction poses`() = runTest {
        val mochi = OwnedCat(
            ownedCatId = 1L,
            catId = 1,
            species = CatCatalog.getById(1)!!,
            healthStatus = CatHealthStatus.HEALTHY,
            healthPoint = 100,
            unlockedTimeEpochMs = 1_000L
        )
        val matcha = OwnedCat(
            ownedCatId = 2L,
            catId = 2,
            species = CatCatalog.getById(2)!!,
            healthStatus = CatHealthStatus.HEALTHY,
            healthPoint = 100,
            unlockedTimeEpochMs = 1_000L
        )
        val slots = listOf(
            CafeSlot(1, mochi, CafeSlotStatus.IDLE, 0.50f, 0.72f),
            CafeSlot(2, matcha, CafeSlotStatus.IDLE, 0.24f, 0.72f),
            CafeSlot(3, null, CafeSlotStatus.EMPTY, 0.76f, 0.72f)
        )
        val vm = createViewModel(FakeCafeRepository(slots, listOf(mochi, matcha)), FakeEconomyRepository())
        val collectJob = launch { vm.uiState.collect { } }
        runCurrent()

        assertEquals(listOf(CatPose.WASH_LIE, CatPose.MEOW_LIE), CatCatalog.lieTapReactions)
        repeat(20) {
            vm.onEvent(CafeUiEvent.OnTapCatInSlot(slotNumber = 1))
            vm.onEvent(CafeUiEvent.OnTapCatInSlot(slotNumber = 2))
            runCurrent()
            val sitReaction = vm.uiState.value.activePetReactions[1]
            val lieReaction = vm.uiState.value.activePetReactions[2]
            assertNotNull(sitReaction)
            assertNotNull(lieReaction)
            assertTrue(sitReaction!!.pose in CatCatalog.sitTapReactions)
            assertTrue(lieReaction!!.pose in CatCatalog.lieTapReactions)
        }
        collectJob.cancel()
    }

    @Test
    fun `expired active timer pill sets expired flag and stops at 00 00`() = runTest {
        val timerFlow = MutableStateFlow(
            CafeTimerSnapshot(
                timerStatus = "RUNNING",
                sessionMode = "FOCUS",
                endEpochMs = 90_000L
            )
        )
        val vm = createViewModel(
            fakeCafeRepo = FakeCafeRepository(initialHealthyMochiSlots()),
            fakeEconomyRepo = FakeEconomyRepository(),
            nowEpochMs = 100_000L,
            timerFlow = timerFlow
        )
        val collectJob = launch { vm.uiState.collect { } }
        runCurrent()

        val pill = vm.uiState.value.activeTimerPill
        assertNotNull(pill)
        assertTrue(pill!!.isExpiredPendingClaim)
        assertEquals("00:00", pill.formattedRemaining)
        collectJob.cancel()
    }

    @Test
    fun `debug economy controls are gated by isDebugMode and label resets on consume`() = runTest {
        val holder = DebugGachaOverrideHolder()
        val economyRepo = FakeEconomyRepository(initialBalance = 150)

        val releaseVm = CafeViewModel(
            cafeRepository = FakeCafeRepository(initialHealthyMochiSlots()),
            economyRepository = economyRepo,
            debugGachaOverrideHolder = holder,
            completedFocusDatesFlow = MutableStateFlow(emptyList()),
            clockProvider = object : ClockProvider { override fun nowEpochMs(): Long = 100_000L },
            todayLocalDateProvider = { "2026-12-17" },
            isDebugMode = false
        )
        val releaseJob = launch { releaseVm.uiState.collect { } }
        runCurrent()

        releaseVm.onEvent(CafeUiEvent.OnDebugGrantCoins)
        releaseVm.onEvent(
            CafeUiEvent.OnDebugSetForcedGacha(
                override = ForcedGachaOverride(rollCat = true, forcedCatId = 3),
                label = "Yuzu"
            )
        )
        runCurrent()
        assertEquals(150, releaseVm.uiState.value.walletBalance)
        assertNull(holder.peekOverride())
        assertEquals("Auto", releaseVm.uiState.value.forcedGachaLabel)
        releaseJob.cancel()

        val debugVm = CafeViewModel(
            cafeRepository = FakeCafeRepository(initialHealthyMochiSlots()),
            economyRepository = economyRepo,
            debugGachaOverrideHolder = holder,
            completedFocusDatesFlow = MutableStateFlow(emptyList()),
            clockProvider = object : ClockProvider { override fun nowEpochMs(): Long = 100_000L },
            todayLocalDateProvider = { "2026-12-17" },
            isDebugMode = true
        )
        val debugJob = launch { debugVm.uiState.collect { } }
        runCurrent()

        debugVm.onEvent(CafeUiEvent.OnDebugGrantCoins)
        debugVm.onEvent(
            CafeUiEvent.OnDebugSetForcedGacha(
                override = ForcedGachaOverride(rollCat = true, forcedCatId = 3),
                label = "Yuzu"
            )
        )
        runCurrent()
        assertEquals(650, debugVm.uiState.value.walletBalance)
        assertEquals("Yuzu", debugVm.uiState.value.forcedGachaLabel)

        holder.consumeOverride()
        runCurrent()
        assertEquals("Auto", debugVm.uiState.value.forcedGachaLabel)
        debugJob.cancel()
    }

    @Test
    fun `mutation handlers surface success and rejection feedback messages`() = runTest {
        val fakeCafeRepo = FakeCafeRepository(initialHealthyMochiSlots())
        val fakeEconomyRepo = FakeEconomyRepository()
        val vm = createViewModel(fakeCafeRepo, fakeEconomyRepo)

        val collectJob = launch { vm.uiState.collect { } }
        runCurrent()

        // Empty slot tap -> targeted placement closes drawer and shows placement message
        vm.onEvent(CafeUiEvent.OnTapEmptySlot(2))
        runCurrent()
        assertTrue(vm.uiState.value.isDrawerOpen)
        vm.onEvent(CafeUiEvent.OnPlaceOrSwapCat(ownedCatId = 1L, targetSlotNumber = 2))
        runCurrent()
        assertFalse(vm.uiState.value.isDrawerOpen)
        assertNull(vm.uiState.value.pendingTargetSlotNumber)
        assertEquals("Mochi placed in Slot 2.", vm.uiState.value.feedbackMessage)

        // Rejected remove on SICK slot surfaces "Cure before swapping"
        fakeCafeRepo.nextRemoveResult = CafeMutationResult.Rejected("Cure before swapping")
        vm.onEvent(CafeUiEvent.OnRemoveCatFromSlot(1))
        runCurrent()
        assertEquals("Cure before swapping", vm.uiState.value.feedbackMessage)

        // Shop buy success & insufficient balance rejection
        vm.onEvent(CafeUiEvent.OnBuyStoreItem(1))
        runCurrent()
        assertEquals("Bought 1 Cat Food!", vm.uiState.value.feedbackMessage)

        fakeEconomyRepo.nextBuyResult = EconomyMutationResult.Rejected("Not enough Fish Coins.")
        vm.onEvent(CafeUiEvent.OnBuyStoreItem(3))
        runCurrent()
        assertEquals("Not enough Fish Coins.", vm.uiState.value.feedbackMessage)

        // Bag -> Use Cat Food when all cats are 100 HP rejects without opening CatHealthModal
        fakeEconomyRepo.setCatFoodQuantity(1)
        runCurrent()
        vm.onEvent(CafeUiEvent.OnUseCatFoodFromBag)
        runCurrent()
        assertFalse(vm.uiState.value.isHealthModalOpen)
        assertEquals("All cats are already at full HP!", vm.uiState.value.feedbackMessage)

        // Cure success clears promptCureForCatId and confirms 100 HP restore
        vm.onEvent(CafeUiEvent.OnCureOrHealCat(1L))
        runCurrent()
        assertEquals("Mochi restored to 100 HP!", vm.uiState.value.feedbackMessage)

        collectJob.cancel()
    }

    @Test
    fun `Bag Use Cat Food opens CatHealthModal when a cat is injured or sick`() = runTest {
        val injuredMochi = OwnedCat(
            ownedCatId = 1L,
            catId = 1,
            species = CatCatalog.getById(1)!!,
            healthStatus = CatHealthStatus.HEALTHY,
            healthPoint = 80,
            unlockedTimeEpochMs = 1_000L
        )
        val fakeCafeRepo = FakeCafeRepository(
            initialSlots = listOf(
                CafeSlot(1, injuredMochi, CafeSlotStatus.IDLE, 0.50f, 0.72f),
                CafeSlot(2, null, CafeSlotStatus.EMPTY, 0.24f, 0.72f),
                CafeSlot(3, null, CafeSlotStatus.EMPTY, 0.76f, 0.72f)
            ),
            initialCats = listOf(injuredMochi)
        )
        val fakeEconomyRepo = FakeEconomyRepository()
        fakeEconomyRepo.setCatFoodQuantity(1)
        val vm = createViewModel(fakeCafeRepo, fakeEconomyRepo)

        val collectJob = launch { vm.uiState.collect { } }
        runCurrent()

        vm.onEvent(CafeUiEvent.OnOpenMenuDrawer)
        runCurrent()
        assertTrue(vm.uiState.value.isDrawerOpen)

        vm.onEvent(CafeUiEvent.OnUseCatFoodFromBag)
        runCurrent()
        assertFalse(vm.uiState.value.isDrawerOpen)
        assertTrue(vm.uiState.value.isHealthModalOpen)

        collectJob.cancel()
    }

    private fun createViewModel(
        fakeCafeRepo: FakeCafeRepository,
        fakeEconomyRepo: FakeEconomyRepository,
        nowEpochMs: Long = 1_000L,
        completedDates: List<String> = emptyList(),
        todayIsoDate: String = "2026-12-17",
        timerFlow: Flow<CafeTimerSnapshot> = MutableStateFlow(CafeTimerSnapshot()),
        random: Random = Random(0)
    ): CafeViewModel {
        return CafeViewModel(
            cafeRepository = fakeCafeRepo,
            economyRepository = fakeEconomyRepo,
            debugGachaOverrideHolder = DebugGachaOverrideHolder(),
            completedFocusDatesFlow = MutableStateFlow(completedDates),
            clockProvider = object : ClockProvider {
                override fun nowEpochMs(): Long = nowEpochMs
            },
            todayLocalDateProvider = { todayIsoDate },
            timerSnapshotFlow = timerFlow,
            random = random
        )
    }

    private fun initialHealthyMochiSlots(): List<CafeSlot> {
        val mochi = OwnedCat(
            ownedCatId = 1L,
            catId = 1,
            species = CatCatalog.getById(1)!!,
            healthStatus = CatHealthStatus.HEALTHY,
            healthPoint = 100,
            unlockedTimeEpochMs = 1_000L
        )
        return listOf(
            CafeSlot(1, mochi, CafeSlotStatus.IDLE, 0.50f, 0.72f),
            CafeSlot(2, null, CafeSlotStatus.EMPTY, 0.24f, 0.72f),
            CafeSlot(3, null, CafeSlotStatus.EMPTY, 0.76f, 0.72f)
        )
    }

    private class FakeCafeRepository(
        initialSlots: List<CafeSlot>,
        initialCats: List<OwnedCat> = initialSlots.mapNotNull { it.ownedCat }
    ) : CafeRepository {
        private val slotsFlow = MutableStateFlow(initialSlots)
        private val catsFlow = MutableStateFlow(initialCats)
        var randomizeCallCount = 0
        var nextRemoveResult: CafeMutationResult = CafeMutationResult.Success

        override fun observeCafeSlots(): Flow<List<CafeSlot>> = slotsFlow
        override fun observeOwnedCats(): Flow<List<OwnedCat>> = catsFlow
        override suspend fun getOwnedCats(): List<OwnedCat> = catsFlow.value
        override suspend fun randomizeHealthySlotPoses() {
            randomizeCallCount += 1
        }

        override suspend fun placeOrSwapCat(slotNumber: Int, ownedCatId: Long): CafeMutationResult =
            CafeMutationResult.Success

        override suspend fun removeCatFromSlot(slotNumber: Int): CafeMutationResult = nextRemoveResult

        override suspend fun cureOrHealCat(ownedCatId: Long): CafeMutationResult =
            CafeMutationResult.Success

        override suspend fun applyGiveUpPenalty(ownedCatId: Long): OwnedCat? = null
        override suspend fun unlockCatIfAbsent(catId: Int, unlockedTimeEpochMs: Long): Boolean = false
    }

    private class FakeEconomyRepository(
        initialBalance: Int = EconomyConfig.STARTER_FISH_COINS
    ) : EconomyRepository {
        private val walletFlow = MutableStateFlow(initialBalance)
        private val inventoryFlow = MutableStateFlow(
            listOf(
                StoreItemWithInventory(1, 1L, "Cat Food", StoreItemType.CAT_FOOD, 30, "Cures sick cat", 0),
                StoreItemWithInventory(2, 2L, "Normal Bait", StoreItemType.NORMAL_BAIT, 75, "Boosts drop", 0),
                StoreItemWithInventory(3, 3L, "Premium Bait", StoreItemType.PREMIUM_BAIT, 150, "Best boost", 0)
            )
        )

        var nextBuyResult: EconomyMutationResult = EconomyMutationResult.Success

        fun setCatFoodQuantity(qty: Int) {
            inventoryFlow.value = inventoryFlow.value.map { item ->
                if (item.type == StoreItemType.CAT_FOOD) item.copy(ownedQuantity = qty) else item
            }
        }

        override fun observeWalletBalance(): Flow<Int> = walletFlow
        override fun observeStoreInventory(): Flow<List<StoreItemWithInventory>> = inventoryFlow
        override suspend fun getWalletBalance(): Int = walletFlow.value
        override suspend fun buyItem(storeItemId: Int): EconomyMutationResult = nextBuyResult
        override suspend fun reserveBait(inventoryItemId: Long): EconomyMutationResult = EconomyMutationResult.Success
        override suspend fun refundBait(inventoryItemId: Long): EconomyMutationResult = EconomyMutationResult.Success
        override suspend fun creditFocusCoins(amount: Int): EconomyMutationResult = EconomyMutationResult.Success
        override suspend fun debugGrantCoins(amount: Int) {
            walletFlow.value += amount
        }
    }
}
