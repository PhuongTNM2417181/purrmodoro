package com.purrmodoro.app.feature.cafe.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.BuildConfig
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.SpriteMapper
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.PurrButtonVariant
import com.purrmodoro.app.core.ui.components.PurrCard
import com.purrmodoro.app.domain.economy.ForcedGachaOverride
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.SpriteKey
import com.purrmodoro.app.domain.model.StoreItemType
import com.purrmodoro.app.domain.model.StoreItemWithInventory

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShopTabContent(
    walletBalance: Int,
    storeInventory: List<StoreItemWithInventory>,
    onBuyItem: (Int) -> Unit,
    forcedGachaLabel: String = "Auto",
    onDebugGrantCoins: () -> Unit = {},
    onDebugSetForcedGacha: (ForcedGachaOverride?, String) -> Unit = { _, _ -> },
    onDebugSeedDemoData: () -> Unit = {},
    onDebugResetDemoData: () -> Unit = {}
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography

    storeInventory.forEach { item ->
        val canAfford = walletBalance >= item.price
        val itemSpriteKey = item.type.toSpriteKey()
        val itemBitmap = SpriteMapper.rememberCachedImageBitmap(
            SpriteMapper.drawableRes(itemSpriteKey)
        )

        PurrCard(
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(PurrmodoroTheme.shapes.small)
                        .background(colors.surfaceSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = itemBitmap,
                        contentDescription = item.name,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.name,
                            style = typography.titleCard,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "x${item.ownedQuantity}",
                            style = typography.labelBadge,
                            color = colors.textSecondary
                        )
                    }
                    Text(
                        text = item.description,
                        style = typography.bodyRegular,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            PurrButton(
                onClick = { onBuyItem(item.storeItemId) },
                enabled = canAfford,
                variant = PurrButtonVariant.Primary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (canAfford) {
                        "Buy · ${item.price} Coin"
                    } else {
                        "Need ${item.price} Coin"
                    },
                    style = typography.labelBadge
                )
            }
        }
    }

    if (BuildConfig.DEBUG) {
        Spacer(modifier = Modifier.height(6.dp))
        PurrCard(
            emphasized = true,
            containerColor = colors.surfaceSubtle,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "DEBUG DEMO CONTROLS",
                style = typography.labelBadge,
                color = colors.errorSick
            )
            Spacer(modifier = Modifier.height(6.dp))
            PurrButton(
                onClick = onDebugGrantCoins,
                variant = PurrButtonVariant.Accent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "+${EconomyConfig.DEBUG_GRANT_COINS_AMOUNT} FISH COINS",
                    style = typography.labelBadge
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PurrButton(
                    onClick = onDebugSeedDemoData,
                    variant = PurrButtonVariant.Secondary,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "SEED DEMO",
                        style = typography.labelBadge
                    )
                }
                PurrButton(
                    onClick = onDebugResetDemoData,
                    variant = PurrButtonVariant.Danger,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "RESET FRESH",
                        style = typography.labelBadge
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Force next Gacha: $forcedGachaLabel",
                style = typography.bodySmallBold,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            val debugOptions = buildList {
                add("Auto" to null)
                CatCatalog.species.forEach { species ->
                    add(species.name to ForcedGachaOverride(rollCat = true, forcedCatId = species.catId))
                }
                add("No Cat" to ForcedGachaOverride(rollCat = false, forcedCatId = null))
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                debugOptions.forEach { (label, override) ->
                    PurrButton(
                        onClick = { onDebugSetForcedGacha(override, label) },
                        variant = if (forcedGachaLabel == label) {
                            PurrButtonVariant.Primary
                        } else {
                            PurrButtonVariant.Outline
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(text = label, style = typography.labelBadge)
                    }
                }
            }
        }
    }
}

@Composable
internal fun BagTabContent(
    storeInventory: List<StoreItemWithInventory>,
    onUseCatFood: () -> Unit,
    onOpenShop: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography

    val ownedItems = storeInventory.filter { it.ownedQuantity > 0 }
    if (ownedItems.isEmpty()) {
        PurrCard(
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Your Bag is empty",
                style = typography.titleCard,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Buy Cat Food or Bait in the Shop to stock up.",
                style = typography.bodyRegular,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))
            PurrButton(
                onClick = onOpenShop,
                variant = PurrButtonVariant.Outline,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Open Shop", style = typography.labelBadge)
            }
        }
        return
    }

    ownedItems.forEach { item ->
        val itemBitmap = SpriteMapper.rememberCachedImageBitmap(
            SpriteMapper.drawableRes(item.type.toSpriteKey())
        )

        PurrCard(
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(PurrmodoroTheme.shapes.small)
                        .background(colors.surfaceSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = itemBitmap,
                        contentDescription = item.name,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.name,
                            style = typography.titleCard,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Owned: ${item.ownedQuantity}",
                            style = typography.labelBadge,
                            color = colors.secondary
                        )
                    }
                    Text(
                        text = item.description,
                        style = typography.bodyRegular,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (item.type) {
                StoreItemType.CAT_FOOD -> {
                    PurrButton(
                        onClick = onUseCatFood,
                        variant = PurrButtonVariant.Secondary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Use Cat Food", style = typography.labelBadge)
                    }
                }

                StoreItemType.NORMAL_BAIT,
                StoreItemType.PREMIUM_BAIT -> {
                    Text(
                        text = "Ready to select on Focus Session screen.",
                        style = typography.bodyRegular,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

private fun StoreItemType.toSpriteKey(): SpriteKey = when (this) {
    StoreItemType.CAT_FOOD -> SpriteKey.ITEM_CAT_FOOD
    StoreItemType.NORMAL_BAIT -> SpriteKey.ITEM_NORMAL_BAIT
    StoreItemType.PREMIUM_BAIT -> SpriteKey.ITEM_PREMIUM_BAIT
}
