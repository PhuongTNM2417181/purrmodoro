package com.purrmodoro.app.feature.pomodoro.domain

import com.purrmodoro.app.domain.model.CatRarity
import com.purrmodoro.app.domain.model.SpriteKey

sealed interface GachaOutcome {
    data class NewCat(
        val catId: Int,
        val name: String,
        val rarity: CatRarity,
        val spriteKey: SpriteKey
    ) : GachaOutcome

    data class DuplicateCat(
        val catId: Int,
        val name: String,
        val rarity: CatRarity,
        val spriteKey: SpriteKey
    ) : GachaOutcome

    data object NoDrop : GachaOutcome
    data object DisabledSoloRecovery : GachaOutcome
}
