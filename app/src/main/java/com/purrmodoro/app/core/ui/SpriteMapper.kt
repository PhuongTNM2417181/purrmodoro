package com.purrmodoro.app.core.ui

import android.content.res.Resources
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import com.purrmodoro.app.R
import com.purrmodoro.app.domain.model.SpriteKey
import java.util.concurrent.ConcurrentHashMap

object SpriteMapper {

    private val bitmapCache = ConcurrentHashMap<Int, ImageBitmap>()

    @Composable
    fun rememberCachedImageBitmap(@DrawableRes resId: Int): ImageBitmap {
        val resources = LocalContext.current.resources
        return remember(resId, resources) {
            loadCached(resources, resId)
        }
    }

    private fun loadCached(resources: Resources, @DrawableRes resId: Int): ImageBitmap {
        return bitmapCache.getOrPut(resId) {
            ImageBitmap.imageResource(resources, resId)
        }
    }

    @DrawableRes
    fun drawableRes(key: SpriteKey): Int = when (key) {
        SpriteKey.CAT_GINGER_IDLE_SIT -> R.drawable.cat_ginger_idle_sit
        SpriteKey.CAT_GINGER_IDLE_LIE -> R.drawable.cat_ginger_idle_lie
        SpriteKey.CAT_GINGER_SLEEP -> R.drawable.cat_ginger_sleep
        SpriteKey.CAT_GINGER_WASH_SIT -> R.drawable.cat_ginger_wash_sit
        SpriteKey.CAT_GINGER_WASH_LIE -> R.drawable.cat_ginger_wash_lie
        SpriteKey.CAT_GINGER_SCRATCH -> R.drawable.cat_ginger_scratch
        SpriteKey.CAT_GINGER_MEOW_SIT -> R.drawable.cat_ginger_meow_sit
        SpriteKey.CAT_GINGER_MEOW_LIE -> R.drawable.cat_ginger_meow_lie
        SpriteKey.CAT_GINGER_YAWN -> R.drawable.cat_ginger_yawn
        SpriteKey.CAT_GINGER_HISS -> R.drawable.cat_ginger_hiss

        SpriteKey.CAT_GREY_IDLE_SIT -> R.drawable.cat_grey_idle_sit
        SpriteKey.CAT_GREY_IDLE_LIE -> R.drawable.cat_grey_idle_lie
        SpriteKey.CAT_GREY_SLEEP -> R.drawable.cat_grey_sleep
        SpriteKey.CAT_GREY_WASH_SIT -> R.drawable.cat_grey_wash_sit
        SpriteKey.CAT_GREY_WASH_LIE -> R.drawable.cat_grey_wash_lie
        SpriteKey.CAT_GREY_SCRATCH -> R.drawable.cat_grey_scratch
        SpriteKey.CAT_GREY_MEOW_SIT -> R.drawable.cat_grey_meow_sit
        SpriteKey.CAT_GREY_MEOW_LIE -> R.drawable.cat_grey_meow_lie
        SpriteKey.CAT_GREY_YAWN -> R.drawable.cat_grey_yawn
        SpriteKey.CAT_GREY_HISS -> R.drawable.cat_grey_hiss

        SpriteKey.CAT_WHITE_IDLE_SIT -> R.drawable.cat_white_idle_sit
        SpriteKey.CAT_WHITE_IDLE_LIE -> R.drawable.cat_white_idle_lie
        SpriteKey.CAT_WHITE_SLEEP -> R.drawable.cat_white_sleep
        SpriteKey.CAT_WHITE_WASH_SIT -> R.drawable.cat_white_wash_sit
        SpriteKey.CAT_WHITE_WASH_LIE -> R.drawable.cat_white_wash_lie
        SpriteKey.CAT_WHITE_SCRATCH -> R.drawable.cat_white_scratch
        SpriteKey.CAT_WHITE_MEOW_SIT -> R.drawable.cat_white_meow_sit
        SpriteKey.CAT_WHITE_MEOW_LIE -> R.drawable.cat_white_meow_lie
        SpriteKey.CAT_WHITE_YAWN -> R.drawable.cat_white_yawn
        SpriteKey.CAT_WHITE_HISS -> R.drawable.cat_white_hiss

        SpriteKey.OVERLAY_SICK_THERMOMETER -> R.drawable.overlay_sick_thermometer
        SpriteKey.OVERLAY_SLEEP_ZZZ -> R.drawable.overlay_sleep_zzz
        SpriteKey.OVERLAY_PET_HEARTS -> R.drawable.overlay_pet_hearts
        SpriteKey.OVERLAY_SICK_PET_REACTION -> R.drawable.overlay_sick_pet_reaction

        SpriteKey.BG_CAFE -> R.drawable.cafe_bg
        SpriteKey.ICON_COIN_FISH -> R.drawable.coin_fish
        SpriteKey.ITEM_CAT_FOOD -> R.drawable.item_cat_food
        SpriteKey.ITEM_NORMAL_BAIT -> R.drawable.item_normal_bait
        SpriteKey.ITEM_PREMIUM_BAIT -> R.drawable.item_premium_bait
    }
}
