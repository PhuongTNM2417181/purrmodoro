package com.purrmodoro.app.domain.model

enum class CatRarity {
    BASIC,
    EPIC,
    LEGENDARY
}

enum class CatPose {
    IDLE,
    SLEEP,
    LICK_PAW,
    YAWN,
    MEOW,
    FERAL
}

enum class SpriteKey {
    CAT_MOCHI_IDLE,
    CAT_MOCHI_SLEEP,
    CAT_MOCHI_LICK_PAW,
    CAT_MOCHI_YAWN,
    CAT_MOCHI_MEOW,
    CAT_MOCHI_FERAL,

    CAT_MATCHA_IDLE,
    CAT_MATCHA_SLEEP,
    CAT_MATCHA_LICK_PAW,
    CAT_MATCHA_YAWN,
    CAT_MATCHA_MEOW,
    CAT_MATCHA_FERAL,

    CAT_YUZU_IDLE,
    CAT_YUZU_SLEEP,
    CAT_YUZU_LICK_PAW,
    CAT_YUZU_YAWN,
    CAT_YUZU_MEOW,
    CAT_YUZU_FERAL,

    OVERLAY_SICK_THERMOMETER,
    OVERLAY_SLEEP_ZZZ,
    OVERLAY_PET_HEARTS,
    OVERLAY_SICK_PET_REACTION,

    BG_CAFE,
    ICON_COIN_FISH,
    ITEM_CAT_FOOD,
    ITEM_NORMAL_BAIT,
    ITEM_PREMIUM_BAIT
}

data class SpriteAnimationSpec(
    val spriteKey: SpriteKey,
    val frameCount: Int,
    val fps: Int
)

data class CatSpecies(
    val catId: Int,
    val name: String,
    val rarity: CatRarity,
    val anchorOffsetX: Float = 0f,
    val anchorOffsetY: Float = 0f,
    val animations: Map<CatPose, SpriteAnimationSpec>
)

object CatCatalog {

    val healthyTapReactions: List<CatPose> = listOf(
        CatPose.LICK_PAW,
        CatPose.YAWN,
        CatPose.MEOW
    )

    val species: List<CatSpecies> = listOf(
        CatSpecies(
            catId = 1,
            name = "Mochi",
            rarity = CatRarity.BASIC,
            animations = mapOf(
                CatPose.IDLE to SpriteAnimationSpec(SpriteKey.CAT_MOCHI_IDLE, frameCount = 2, fps = 2),
                CatPose.SLEEP to SpriteAnimationSpec(SpriteKey.CAT_MOCHI_SLEEP, frameCount = 2, fps = 2),
                CatPose.LICK_PAW to SpriteAnimationSpec(SpriteKey.CAT_MOCHI_LICK_PAW, frameCount = 2, fps = 4),
                CatPose.YAWN to SpriteAnimationSpec(SpriteKey.CAT_MOCHI_YAWN, frameCount = 2, fps = 4),
                CatPose.MEOW to SpriteAnimationSpec(SpriteKey.CAT_MOCHI_MEOW, frameCount = 2, fps = 4),
                CatPose.FERAL to SpriteAnimationSpec(SpriteKey.CAT_MOCHI_FERAL, frameCount = 2, fps = 4)
            )
        ),
        CatSpecies(
            catId = 2,
            name = "Matcha",
            rarity = CatRarity.EPIC,
            animations = mapOf(
                CatPose.IDLE to SpriteAnimationSpec(SpriteKey.CAT_MATCHA_IDLE, frameCount = 2, fps = 2),
                CatPose.SLEEP to SpriteAnimationSpec(SpriteKey.CAT_MATCHA_SLEEP, frameCount = 2, fps = 2),
                CatPose.LICK_PAW to SpriteAnimationSpec(SpriteKey.CAT_MATCHA_LICK_PAW, frameCount = 2, fps = 4),
                CatPose.YAWN to SpriteAnimationSpec(SpriteKey.CAT_MATCHA_YAWN, frameCount = 2, fps = 4),
                CatPose.MEOW to SpriteAnimationSpec(SpriteKey.CAT_MATCHA_MEOW, frameCount = 2, fps = 4),
                CatPose.FERAL to SpriteAnimationSpec(SpriteKey.CAT_MATCHA_FERAL, frameCount = 2, fps = 4)
            )
        ),
        CatSpecies(
            catId = 3,
            name = "Yuzu",
            rarity = CatRarity.LEGENDARY,
            animations = mapOf(
                CatPose.IDLE to SpriteAnimationSpec(SpriteKey.CAT_YUZU_IDLE, frameCount = 2, fps = 2),
                CatPose.SLEEP to SpriteAnimationSpec(SpriteKey.CAT_YUZU_SLEEP, frameCount = 2, fps = 2),
                CatPose.LICK_PAW to SpriteAnimationSpec(SpriteKey.CAT_YUZU_LICK_PAW, frameCount = 2, fps = 4),
                CatPose.YAWN to SpriteAnimationSpec(SpriteKey.CAT_YUZU_YAWN, frameCount = 2, fps = 4),
                CatPose.MEOW to SpriteAnimationSpec(SpriteKey.CAT_YUZU_MEOW, frameCount = 2, fps = 4),
                CatPose.FERAL to SpriteAnimationSpec(SpriteKey.CAT_YUZU_FERAL, frameCount = 2, fps = 4)
            )
        )
    )

    private val byId: Map<Int, CatSpecies> = species.associateBy { it.catId }

    fun getById(catId: Int): CatSpecies? = byId[catId]

    fun animationFor(catId: Int, pose: CatPose): SpriteAnimationSpec? =
        byId[catId]?.animations?.get(pose)
}
