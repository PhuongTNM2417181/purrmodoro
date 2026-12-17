package com.purrmodoro.app.domain.model

/**
 * Conditional rarity weights given that a Gacha cat drop occurs.
 * Values must be non-negative and sum to 1.0.
 */
data class RarityWeights(
    val basic: Double,
    val epic: Double,
    val legendary: Double
) {
    init {
        require(basic >= 0.0 && epic >= 0.0 && legendary >= 0.0) {
            "Rarity weights must be non-negative."
        }
        val total = basic + epic + legendary
        require(total in 0.999999..1.000001) {
            "Rarity weights must sum to 1.0, was $total."
        }
    }
}

/**
 * Centralized MVP economy, pricing, health, Grace Period, and Gacha probability constants.
 * No magic economy numbers should be scattered outside this object.
 */
object EconomyConfig {
    // Wallet & Store Prices (synced with PurrmodoroDatabase seed)
    const val STARTER_FISH_COINS = 150
    const val PRICE_CAT_FOOD = 30
    const val PRICE_NORMAL_BAIT = 75
    const val PRICE_PREMIUM_BAIT = 150

    // Focus & Break Duration Bounds (minutes)
    const val MIN_FOCUS_MINUTES = 25
    const val MAX_FOCUS_MINUTES = 300
    const val MIN_BREAK_MINUTES = 5
    const val MAX_BREAK_MINUTES = 60

    // Reward, Penalty & Grace Period Constants
    const val FISH_COINS_PER_FOCUS_MINUTE = 1
    const val TASK_COMPLETION_BONUS_COINS = 20
    const val TASK_BONUS_MIN_FOCUS_MINUTES = 25
    const val TASK_DAILY_BONUS_CAP = 3
    const val FOCUS_GRACE_PERIOD_SECONDS = 15
    const val GIVE_UP_HP_PENALTY = 20
    const val MAX_CAT_HP = 100
    const val MIN_CAT_HP = 0

    // Gacha Base Drop Rates (Day 1 / Day 5 reset)
    const val GACHA_DROP_NONE = 0.20
    const val GACHA_DROP_NORMAL_BAIT = 0.45
    const val GACHA_DROP_PREMIUM_BAIT = 0.70

    // 4-Day Repeating Streak Bonus (+5% per step, resets on Day 5)
    const val STREAK_GACHA_CYCLE_DAYS = 4
    const val STREAK_GACHA_BONUS_PER_STEP = 0.05

    // Conditional Rarity Weights Given a Cat Drop (BASIC, EPIC, LEGENDARY; sum = 1.0)
    val RARITY_WEIGHTS_NONE = RarityWeights(basic = 0.70, epic = 0.20, legendary = 0.10)
    val RARITY_WEIGHTS_NORMAL_BAIT = RarityWeights(basic = 0.60, epic = 0.30, legendary = 0.10)
    val RARITY_WEIGHTS_PREMIUM_BAIT = RarityWeights(basic = 0.35, epic = 0.40, legendary = 0.25)

    // Static normalized image-relative anchors for CafeSlot 1..3 on BG_CAFE
    // Slot 1: Left sofa armchair, Slot 2: Bottom-left bean bag, Slot 3: Right sofa armchair
    val CAFE_SLOT_ANCHORS: Map<Int, CafeSlotAnchor> = mapOf(
        1 to CafeSlotAnchor(slotNumber = 1, anchorX = 0.48f, anchorY = 0.59f),
        2 to CafeSlotAnchor(slotNumber = 2, anchorX = 0.14f, anchorY = 0.84f),
        3 to CafeSlotAnchor(slotNumber = 3, anchorX = 0.75f, anchorY = 0.59f)
    )

    // Debug-Only Demo Constant
    const val DEBUG_GRANT_COINS_AMOUNT = 500
}
