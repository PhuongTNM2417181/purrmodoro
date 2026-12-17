package com.purrmodoro.app.domain.model

enum class CatRarity {
    BASIC,
    EPIC,
    LEGENDARY
}

enum class CatPose {
    IDLE_SIT,
    IDLE_LIE,
    SLEEP,
    WASH_SIT,
    WASH_LIE,
    SCRATCH,
    MEOW_SIT,
    MEOW_LIE,
    YAWN,
    HISS
}

enum class SpriteKey {
    CAT_GINGER_IDLE_SIT,
    CAT_GINGER_IDLE_LIE,
    CAT_GINGER_SLEEP,
    CAT_GINGER_WASH_SIT,
    CAT_GINGER_WASH_LIE,
    CAT_GINGER_SCRATCH,
    CAT_GINGER_MEOW_SIT,
    CAT_GINGER_MEOW_LIE,
    CAT_GINGER_YAWN,
    CAT_GINGER_HISS,

    CAT_GREY_IDLE_SIT,
    CAT_GREY_IDLE_LIE,
    CAT_GREY_SLEEP,
    CAT_GREY_WASH_SIT,
    CAT_GREY_WASH_LIE,
    CAT_GREY_SCRATCH,
    CAT_GREY_MEOW_SIT,
    CAT_GREY_MEOW_LIE,
    CAT_GREY_YAWN,
    CAT_GREY_HISS,

    CAT_WHITE_IDLE_SIT,
    CAT_WHITE_IDLE_LIE,
    CAT_WHITE_SLEEP,
    CAT_WHITE_WASH_SIT,
    CAT_WHITE_WASH_LIE,
    CAT_WHITE_SCRATCH,
    CAT_WHITE_MEOW_SIT,
    CAT_WHITE_MEOW_LIE,
    CAT_WHITE_YAWN,
    CAT_WHITE_HISS,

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
    val fps: Int,
    val totalFramesInSheet: Int = frameCount
)

data class CatSpecies(
    val catId: Int,
    val name: String,
    val breed: String,
    val rarity: CatRarity,
    val anchorOffsetX: Float = 0f,
    val anchorOffsetY: Float = 0f,
    val animations: Map<CatPose, SpriteAnimationSpec>
)

object CatCatalog {

    val sitTapReactions: List<CatPose> = listOf(
        CatPose.WASH_SIT,
        CatPose.SCRATCH,
        CatPose.MEOW_SIT,
        CatPose.YAWN
    )

    val lieTapReactions: List<CatPose> = listOf(
        CatPose.WASH_LIE,
        CatPose.MEOW_LIE,
        CatPose.YAWN
    )

    val healthyTapReactions: List<CatPose> = (sitTapReactions + lieTapReactions).distinct()

    private fun buildBreedAnimations(
        idleSit: SpriteKey,
        idleLie: SpriteKey,
        sleep: SpriteKey,
        washSit: SpriteKey,
        washLie: SpriteKey,
        scratch: SpriteKey,
        meowSit: SpriteKey,
        meowLie: SpriteKey,
        yawn: SpriteKey,
        hiss: SpriteKey
    ): Map<CatPose, SpriteAnimationSpec> = mapOf(
        CatPose.IDLE_SIT to SpriteAnimationSpec(idleSit, frameCount = 7, fps = 4),
        CatPose.IDLE_LIE to SpriteAnimationSpec(idleLie, frameCount = 7, fps = 4),
        CatPose.SLEEP to SpriteAnimationSpec(sleep, frameCount = 2, fps = 2),
        CatPose.WASH_SIT to SpriteAnimationSpec(washSit, frameCount = 9, fps = 6),
        CatPose.WASH_LIE to SpriteAnimationSpec(washLie, frameCount = 7, fps = 6),
        CatPose.SCRATCH to SpriteAnimationSpec(scratch, frameCount = 11, fps = 8),
        CatPose.MEOW_SIT to SpriteAnimationSpec(meowSit, frameCount = 3, fps = 4),
        CatPose.MEOW_LIE to SpriteAnimationSpec(meowLie, frameCount = 3, fps = 4),
        CatPose.YAWN to SpriteAnimationSpec(yawn, frameCount = 8, fps = 6),
        CatPose.HISS to SpriteAnimationSpec(hiss, frameCount = 2, fps = 4)
    )

    val species: List<CatSpecies> = listOf(
        CatSpecies(
            catId = 1,
            name = "Mochi",
            breed = "ginger",
            rarity = CatRarity.BASIC,
            animations = buildBreedAnimations(
                idleSit = SpriteKey.CAT_GINGER_IDLE_SIT,
                idleLie = SpriteKey.CAT_GINGER_IDLE_LIE,
                sleep = SpriteKey.CAT_GINGER_SLEEP,
                washSit = SpriteKey.CAT_GINGER_WASH_SIT,
                washLie = SpriteKey.CAT_GINGER_WASH_LIE,
                scratch = SpriteKey.CAT_GINGER_SCRATCH,
                meowSit = SpriteKey.CAT_GINGER_MEOW_SIT,
                meowLie = SpriteKey.CAT_GINGER_MEOW_LIE,
                yawn = SpriteKey.CAT_GINGER_YAWN,
                hiss = SpriteKey.CAT_GINGER_HISS
            )
        ),
        CatSpecies(
            catId = 2,
            name = "Matcha",
            breed = "grey",
            rarity = CatRarity.EPIC,
            animations = buildBreedAnimations(
                idleSit = SpriteKey.CAT_GREY_IDLE_SIT,
                idleLie = SpriteKey.CAT_GREY_IDLE_LIE,
                sleep = SpriteKey.CAT_GREY_SLEEP,
                washSit = SpriteKey.CAT_GREY_WASH_SIT,
                washLie = SpriteKey.CAT_GREY_WASH_LIE,
                scratch = SpriteKey.CAT_GREY_SCRATCH,
                meowSit = SpriteKey.CAT_GREY_MEOW_SIT,
                meowLie = SpriteKey.CAT_GREY_MEOW_LIE,
                yawn = SpriteKey.CAT_GREY_YAWN,
                hiss = SpriteKey.CAT_GREY_HISS
            )
        ),
        CatSpecies(
            catId = 3,
            name = "Yuzu",
            breed = "white",
            rarity = CatRarity.LEGENDARY,
            animations = buildBreedAnimations(
                idleSit = SpriteKey.CAT_WHITE_IDLE_SIT,
                idleLie = SpriteKey.CAT_WHITE_IDLE_LIE,
                sleep = SpriteKey.CAT_WHITE_SLEEP,
                washSit = SpriteKey.CAT_WHITE_WASH_SIT,
                washLie = SpriteKey.CAT_WHITE_WASH_LIE,
                scratch = SpriteKey.CAT_WHITE_SCRATCH,
                meowSit = SpriteKey.CAT_WHITE_MEOW_SIT,
                meowLie = SpriteKey.CAT_WHITE_MEOW_LIE,
                yawn = SpriteKey.CAT_WHITE_YAWN,
                hiss = SpriteKey.CAT_WHITE_HISS
            )
        )
    )

    private val overlayAnimations: Map<SpriteKey, SpriteAnimationSpec> = mapOf(
        SpriteKey.OVERLAY_SICK_THERMOMETER to SpriteAnimationSpec(SpriteKey.OVERLAY_SICK_THERMOMETER, frameCount = 2, fps = 3),
        SpriteKey.OVERLAY_SLEEP_ZZZ to SpriteAnimationSpec(SpriteKey.OVERLAY_SLEEP_ZZZ, frameCount = 4, fps = 3),
        SpriteKey.OVERLAY_PET_HEARTS to SpriteAnimationSpec(SpriteKey.OVERLAY_PET_HEARTS, frameCount = 10, fps = 8),
        SpriteKey.OVERLAY_SICK_PET_REACTION to SpriteAnimationSpec(SpriteKey.OVERLAY_SICK_PET_REACTION, frameCount = 2, fps = 4)
    )

    private val byId: Map<Int, CatSpecies> = species.associateBy { it.catId }

    fun getById(catId: Int): CatSpecies? = byId[catId]

    fun animationFor(catId: Int, pose: CatPose): SpriteAnimationSpec? =
        byId[catId]?.animations?.get(pose)

    fun overlayAnimationFor(key: SpriteKey): SpriteAnimationSpec =
        overlayAnimations[key] ?: SpriteAnimationSpec(key, frameCount = 1, fps = 1)
}
