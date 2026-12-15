package com.purrmodoro.app.core.ui

import androidx.annotation.DrawableRes
import com.purrmodoro.app.R
import com.purrmodoro.app.domain.model.SpriteKey

object SpriteMapper {

    @DrawableRes
    fun drawableRes(key: SpriteKey): Int = when (key) {
        SpriteKey.CAT_MOCHI_IDLE -> R.drawable.cat_mochi_idle
        SpriteKey.CAT_MOCHI_SLEEP -> R.drawable.cat_mochi_sleep
        SpriteKey.CAT_MOCHI_LICK_PAW -> R.drawable.cat_mochi_lick_paw
        SpriteKey.CAT_MOCHI_YAWN -> R.drawable.cat_mochi_yawn
        SpriteKey.CAT_MOCHI_MEOW -> R.drawable.cat_mochi_meow
        SpriteKey.CAT_MOCHI_FERAL -> R.drawable.cat_mochi_feral

        SpriteKey.CAT_MATCHA_IDLE -> R.drawable.cat_matcha_idle
        SpriteKey.CAT_MATCHA_SLEEP -> R.drawable.cat_matcha_sleep
        SpriteKey.CAT_MATCHA_LICK_PAW -> R.drawable.cat_matcha_lick_paw
        SpriteKey.CAT_MATCHA_YAWN -> R.drawable.cat_matcha_yawn
        SpriteKey.CAT_MATCHA_MEOW -> R.drawable.cat_matcha_meow
        SpriteKey.CAT_MATCHA_FERAL -> R.drawable.cat_matcha_feral

        SpriteKey.CAT_YUZU_IDLE -> R.drawable.cat_yuzu_idle
        SpriteKey.CAT_YUZU_SLEEP -> R.drawable.cat_yuzu_sleep
        SpriteKey.CAT_YUZU_LICK_PAW -> R.drawable.cat_yuzu_lick_paw
        SpriteKey.CAT_YUZU_YAWN -> R.drawable.cat_yuzu_yawn
        SpriteKey.CAT_YUZU_MEOW -> R.drawable.cat_yuzu_meow
        SpriteKey.CAT_YUZU_FERAL -> R.drawable.cat_yuzu_feral

        SpriteKey.OVERLAY_SICK_THERMOMETER -> R.drawable.sick_thermometer
        SpriteKey.OVERLAY_SLEEP_ZZZ -> R.drawable.sleep_zzz
        SpriteKey.OVERLAY_PET_HEARTS -> R.drawable.pet_hearts
        SpriteKey.OVERLAY_SICK_PET_REACTION -> R.drawable.sick_pet_reaction

        SpriteKey.BG_CAFE -> R.drawable.cafe_bg
        SpriteKey.ICON_COIN_FISH -> R.drawable.coin_fish
        SpriteKey.ITEM_CAT_FOOD -> R.drawable.item_cat_food
        SpriteKey.ITEM_NORMAL_BAIT -> R.drawable.item_normal_bait
        SpriteKey.ITEM_PREMIUM_BAIT -> R.drawable.item_premium_bait
    }
}
