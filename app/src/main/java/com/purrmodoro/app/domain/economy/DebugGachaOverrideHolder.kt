package com.purrmodoro.app.domain.economy

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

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

    private val overrideState = MutableStateFlow<ForcedGachaOverride?>(null)
    val overrideFlow: StateFlow<ForcedGachaOverride?> = overrideState.asStateFlow()

    fun setOverride(override: ForcedGachaOverride?) {
        overrideState.value = override
    }

    fun consumeOverride(): ForcedGachaOverride? = overrideState.getAndUpdate { null }

    fun peekOverride(): ForcedGachaOverride? = overrideState.value
}
