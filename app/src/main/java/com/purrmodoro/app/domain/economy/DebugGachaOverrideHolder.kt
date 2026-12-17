package com.purrmodoro.app.domain.economy

import kotlin.concurrent.Volatile

/**
 * Debug-only forced outcome for the next eligible Gacha roll.
 *
 * @property rollCat true to force a cat drop ([forcedCatId] selects the specific species),
 *                   false to force a No Cat ([com.purrmodoro.app.domain.model.GachaOutcomeType.NONE]) outcome.
 * @property forcedCatId optional species ID from [com.purrmodoro.app.domain.model.CatCatalog] when [rollCat] is true.
 */
data class ForcedGachaOverride(
    val rollCat: Boolean,
    val forcedCatId: Int? = null
)

/**
 * In-memory holder for non-production debug Gacha overrides.
 * Never mutates [com.purrmodoro.app.domain.model.EconomyConfig].
 */
class DebugGachaOverrideHolder {

    @Volatile
    private var nextOverride: ForcedGachaOverride? = null

    fun setOverride(override: ForcedGachaOverride?) {
        nextOverride = override
    }

    fun consumeOverride(): ForcedGachaOverride? {
        val current = nextOverride
        nextOverride = null
        return current
    }

    fun peekOverride(): ForcedGachaOverride? = nextOverride
}
