package com.purrmodoro.app.feature.pomodoro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.components.CatHpBar
import com.purrmodoro.app.core.ui.components.CatSprite
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.PurrButtonVariant
import com.purrmodoro.app.core.ui.components.PurrCard
import com.purrmodoro.app.core.ui.components.RarityBadge
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatHealthStatus
import com.purrmodoro.app.domain.model.CatPose
import com.purrmodoro.app.domain.model.CatRarity
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.feature.pomodoro.viewmodel.CompanionCatOption

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanionPickerSheet(
    cats: List<CompanionCatOption>,
    selectedCompanionCatId: Long?,
    isSoloRecoveryMode: Boolean,
    canCureImmediately: Boolean,
    hasCatFoodInBag: Boolean,
    onSelectCompanion: (Long) -> Unit,
    onOpenCafeForCure: (openBag: Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = PurrmodoroTheme.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        scrimColor = colors.scrim,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        modifier = modifier
    ) {
        CompanionPickerSheetContent(
            cats = cats,
            selectedCompanionCatId = selectedCompanionCatId,
            isSoloRecoveryMode = isSoloRecoveryMode,
            canCureImmediately = canCureImmediately,
            hasCatFoodInBag = hasCatFoodInBag,
            onSelectCompanion = onSelectCompanion,
            onOpenCafeForCure = onOpenCafeForCure,
            onDismiss = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        )
    }
}

@Composable
internal fun CompanionPickerSheetContent(
    cats: List<CompanionCatOption>,
    selectedCompanionCatId: Long?,
    isSoloRecoveryMode: Boolean,
    canCureImmediately: Boolean,
    hasCatFoodInBag: Boolean,
    onSelectCompanion: (Long) -> Unit,
    onOpenCafeForCure: (openBag: Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes

    Column(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "COMPANION CAT",
                    style = typography.headlineScreen,
                    color = colors.textPrimary
                )
                Text(
                    text = "Pick any healthy unlocked cat from Catdex.",
                    style = typography.bodyRegular,
                    color = colors.textSecondary
                )
            }
            PurrButton(
                onClick = onDismiss,
                variant = PurrButtonVariant.Outline,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ledgeHeight = 2.dp
            ) {
                Text(text = "CLOSE")
            }
        }

        if (isSoloRecoveryMode) {
            PurrCard(
                emphasized = true,
                containerColor = colors.surfaceSubtle,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "SOLO RECOVERY MODE",
                    style = typography.labelBadge,
                    color = colors.errorSick
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "All owned cats are sick (0 HP). You can still start Focus alone to earn ${EconomyConfig.FISH_COINS_PER_FOCUS_MINUTE} Fish Coin/min, with Bait & Gacha locked.",
                    style = typography.bodyRegular,
                    color = colors.textPrimary
                )
                if (canCureImmediately) {
                    Spacer(modifier = Modifier.height(10.dp))
                    PurrButton(
                        onClick = {
                            onDismiss()
                            onOpenCafeForCure(hasCatFoodInBag)
                        },
                        variant = PurrButtonVariant.Secondary,
                        modifier = Modifier.fillMaxWidth(),
                        ledgeHeight = 3.dp
                    ) {
                        Text(text = if (hasCatFoodInBag) "CURE IN BAG" else "BUY FOOD IN SHOP")
                    }
                }
            }
        }

        cats.forEach { cat ->
            val isSelected = selectedCompanionCatId == cat.ownedCatId && cat.isSelectable
            val isSick = cat.healthStatus == CatHealthStatus.SICK
            val spriteSpec = CatCatalog.animationFor(
                catId = cat.catId,
                pose = CatPose.IDLE_SIT
            )

            PurrCard(
                active = isSelected,
                emphasized = isSelected,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (spriteSpec != null) {
                        CatSprite(
                            spec = spriteSpec,
                            size = 64.dp,
                            isSick = isSick,
                            showSickOverlay = isSick
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = cat.name,
                                style = typography.titleCard,
                                color = colors.textPrimary
                            )
                            RarityBadge(rarity = cat.rarity)
                            if (isSick) {
                                Surface(
                                    shape = shapes.small,
                                    color = colors.errorSick,
                                    border = BorderStroke(1.5.dp, colors.inkBorder),
                                    shadowElevation = 0.dp
                                ) {
                                    Text(
                                        text = "SICK",
                                        style = typography.labelBadge,
                                        color = colors.onPrimary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        CatHpBar(
                            healthPoint = cat.healthPoint,
                            maxHealthPoint = EconomyConfig.MAX_CAT_HP,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = if (isSick) {
                                "0/${EconomyConfig.MAX_CAT_HP} HP · Cure in Cafe before selecting"
                            } else {
                                "${cat.healthPoint}/${EconomyConfig.MAX_CAT_HP} HP"
                            },
                            style = typography.bodyRegular,
                            color = if (isSick) colors.errorSick else colors.textSecondary
                        )
                    }

                    PurrButton(
                        onClick = { onSelectCompanion(cat.ownedCatId) },
                        enabled = cat.isSelectable && !isSelected,
                        variant = if (isSelected) PurrButtonVariant.Secondary else PurrButtonVariant.Primary,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ledgeHeight = 3.dp
                    ) {
                        Text(
                            text = when {
                                isSick -> "SICK"
                                isSelected -> "ACTIVE"
                                else -> "PICK"
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Preview(showBackground = true)
@Composable
private fun CompanionPickerSheetLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        CompanionPickerSheetContent(
            cats = listOf(
                CompanionCatOption(
                    ownedCatId = 1L,
                    catId = 1,
                    name = "Mochi",
                    rarity = CatRarity.BASIC,
                    healthPoint = 80,
                    healthStatus = CatHealthStatus.HEALTHY,
                    isSelectable = true
                ),
                CompanionCatOption(
                    ownedCatId = 2L,
                    catId = 2,
                    name = "Matcha",
                    rarity = CatRarity.EPIC,
                    healthPoint = 0,
                    healthStatus = CatHealthStatus.SICK,
                    isSelectable = false
                )
            ),
            selectedCompanionCatId = 1L,
            isSoloRecoveryMode = false,
            canCureImmediately = true,
            hasCatFoodInBag = true,
            onSelectCompanion = {},
            onOpenCafeForCure = {},
            onDismiss = {}
        )
    }
}
