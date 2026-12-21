package com.purrmodoro.app.feature.stats.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.SpriteMapper
import com.purrmodoro.app.core.ui.components.CatSprite
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.PurrCard
import com.purrmodoro.app.core.ui.components.PurrSegmentedTabs
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatPose
import com.purrmodoro.app.domain.model.SpriteKey
import com.purrmodoro.app.feature.stats.domain.ChartData
import com.purrmodoro.app.feature.stats.domain.DailyFocusBucket
import com.purrmodoro.app.feature.stats.domain.RecentSessionItem
import com.purrmodoro.app.feature.stats.domain.StatsCalculator
import com.purrmodoro.app.feature.stats.domain.StatsRange
import com.purrmodoro.app.feature.stats.domain.StatsSummary
import com.purrmodoro.app.feature.stats.viewmodel.StatsEvent
import com.purrmodoro.app.feature.stats.viewmodel.StatsUiState
import com.purrmodoro.app.feature.stats.viewmodel.StatsViewModel
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    onStartFocus: () -> Unit,
    hasActiveMiniTimer: Boolean = false,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onEvent(StatsEvent.OnRefreshDate)
    }

    StatsScreenContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onStartFocus = onStartFocus,
        hasActiveMiniTimer = hasActiveMiniTimer,
        modifier = modifier
    )
}

@Composable
fun StatsScreenContent(
    uiState: StatsUiState,
    onEvent: (StatsEvent) -> Unit,
    onStartFocus: () -> Unit,
    hasActiveMiniTimer: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val bottomPadding = if (hasActiveMiniTimer) 84.dp else 20.dp

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = 12.dp,
            end = 16.dp,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. KPI Summary Row (All-Time)
        item(key = "kpi_row") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KpiStatCard(
                    label = "STREAK",
                    labelColor = colors.hudStreak,
                    value = StatsCalculator.formatStreakText(uiState.summary.streakDays),
                    subtitle = "≥1 Focus/day",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                KpiStatCard(
                    label = "FOCUS",
                    labelColor = colors.primary,
                    value = StatsCalculator.formatDurationText(uiState.summary.totalFocusMinutes),
                    subtitle = "All-time focus",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                KpiStatCard(
                    label = "DONE",
                    labelColor = colors.secondary,
                    value = StatsCalculator.formatCompletedCountText(uiState.summary.completedSessionsCount),
                    subtitle = "Focus sessions",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        // 2. Period Switcher
        item(key = "period_tabs") {
            PurrSegmentedTabs(
                tabs = listOf("Week (7d)", "Month (30d)"),
                selectedIndex = if (uiState.selectedRange == StatsRange.WEEK_7D) 0 else 1,
                onSelect = { index ->
                    val range = if (index == 0) StatsRange.WEEK_7D else StatsRange.MONTH_30D
                    onEvent(StatsEvent.OnSelectRange(range))
                }
            )
        }

        // 3. Focus Trend Chart Card (Pure Compose Canvas)
        item(key = "focus_chart_card") {
            PurrCard(
                emphasized = true,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "FOCUS TREND",
                        style = typography.labelBadge,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                    if (!uiState.isEmptyDayOne && uiState.tooltipText.isNotBlank()) {
                        Spacer(modifier = Modifier.size(8.dp))
                        Surface(
                            shape = PurrmodoroTheme.shapes.pill,
                            color = colors.surfaceSubtle,
                            border = BorderStroke(1.dp, colors.border),
                            shadowElevation = 0.dp
                        ) {
                            Text(
                                text = uiState.tooltipText,
                                style = typography.bodySmallBold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                FocusAreaLineChart(
                    chartData = uiState.chartData,
                    selectedPointIndex = uiState.selectedPointIndex,
                    onSelectPoint = { index -> onEvent(StatsEvent.OnSelectChartPoint(index)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                )
            }
        }

        // 4. Day 1 Empty State vs Recent Sessions
        if (uiState.isEmptyDayOne) {
            item(key = "empty_state") {
                EmptyStatsCard(onStartFocus = onStartFocus)
            }
        } else {
            item(key = "recent_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RECENT SESSIONS",
                        style = typography.labelBadge,
                        color = colors.textSecondary
                    )
                    Text(
                        text = "${uiState.recentSessions.size}",
                        style = typography.labelMicro,
                        color = colors.textSecondary
                    )
                }
            }

            items(
                items = uiState.recentSessions,
                key = { it.sessionId }
            ) { item ->
                RecentSessionRow(item = item)
            }
        }
    }
}

@Composable
private fun KpiStatCard(
    label: String,
    labelColor: Color,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography

    PurrCard(
        emphasized = true,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        ledgeHeight = 2.dp,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = typography.labelMicro,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = typography.titleCard,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = typography.bodySmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyStatsCard(
    onStartFocus: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val idleSpec = CatCatalog.animationFor(catId = 1, pose = CatPose.IDLE_SIT)

    PurrCard(
        emphasized = true,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (idleSpec != null) {
                CatSprite(
                    spec = idleSpec,
                    size = 64.dp,
                    isSick = false,
                    showSickOverlay = false
                )
            }
            Text(
                text = "No Focus Sessions Yet",
                style = typography.titleCard,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Complete your first Focus session to see your progress!",
                style = typography.bodyRegular,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            PurrButton(onClick = onStartFocus) {
                Text(text = "START FOCUS")
            }
        }
    }
}

@Composable
private fun RecentSessionRow(
    item: RecentSessionItem
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val coinBitmap = SpriteMapper.rememberCachedImageBitmap(
        SpriteMapper.drawableRes(SpriteKey.ICON_COIN_FISH)
    )

    PurrCard(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        ledgeHeight = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.taskTitle,
                    style = typography.titleCard,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.timestampLabel,
                    style = typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = PurrmodoroTheme.shapes.small,
                color = colors.surfaceSubtle,
                border = BorderStroke(1.dp, colors.border),
                shadowElevation = 0.dp
            ) {
                Text(
                    text = item.durationLabel,
                    style = typography.labelBadge,
                    color = colors.textPrimary,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Image(
                    bitmap = coinBitmap,
                    contentDescription = "Fish Coins earned",
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "+${item.fishCoinsEarned}",
                    style = typography.labelBadge,
                    color = colors.accentCoin,
                    maxLines = 1
                )
            }
        }
    }
}

private fun samplePopulatedUiState(): StatsUiState {
    val today = LocalDate.parse("2026-12-17")
    val minutes = listOf(25, 0, 50, 75, 25, 100, 60)
    val counts = listOf(1, 0, 2, 2, 1, 3, 2)
    val days = listOf("Fri", "Sat", "Sun", "Mon", "Tue", "Wed", "Thu")
    val buckets = minutes.mapIndexed { idx, min ->
        DailyFocusBucket(
            date = today.minus(6 - idx, DateTimeUnit.DAY),
            totalMinutes = min,
            sessionCount = counts[idx],
            isToday = idx == 6
        )
    }
    return StatsUiState(
        summary = StatsSummary(
            streakDays = 5,
            totalFocusMinutes = 335,
            completedSessionsCount = 11
        ),
        selectedRange = StatsRange.WEEK_7D,
        chartData = ChartData(
            range = StatsRange.WEEK_7D,
            buckets = buckets,
            yAxisMaxMinutes = 120,
            yAxisMidMinutes = 60,
            xAxisTicks = days.mapIndexed { idx, label -> idx to label }
        ),
        selectedPointIndex = 5,
        tooltipText = "Wed: 100m (3 sessions)",
        recentSessions = listOf(
            RecentSessionItem(1L, "Finish Purrmodoro Stats", "Today · 14:20", "25m", 25),
            RecentSessionItem(2L, "Free Focus", "Yesterday · 23:50", "50m", 50),
            RecentSessionItem(3L, "Read Chapter 5", "Dec 15 · 09:05", "1h 30m", 90)
        ),
        isEmptyDayOne = false
    )
}

private fun sampleEmptyUiState(): StatsUiState {
    val today = LocalDate.parse("2026-12-17")
    val days = listOf("Fri", "Sat", "Sun", "Mon", "Tue", "Wed", "Thu")
    val buckets = List(7) { idx ->
        DailyFocusBucket(
            date = today.minus(6 - idx, DateTimeUnit.DAY),
            totalMinutes = 0,
            sessionCount = 0,
            isToday = idx == 6
        )
    }
    return StatsUiState(
        chartData = ChartData(
            range = StatsRange.WEEK_7D,
            buckets = buckets,
            yAxisMaxMinutes = 60,
            yAxisMidMinutes = 30,
            xAxisTicks = days.mapIndexed { idx, label -> idx to label }
        ),
        selectedPointIndex = 6,
        isEmptyDayOne = true
    )
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun StatsScreenPopulatedLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        StatsScreenContent(
            uiState = samplePopulatedUiState(),
            onEvent = {},
            onStartFocus = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun StatsScreenPopulatedDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        StatsScreenContent(
            uiState = samplePopulatedUiState(),
            onEvent = {},
            onStartFocus = {},
            hasActiveMiniTimer = true
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun StatsScreenEmptyDayOnePreview() {
    PurrmodoroTheme(darkTheme = false) {
        StatsScreenContent(
            uiState = sampleEmptyUiState(),
            onEvent = {},
            onStartFocus = {}
        )
    }
}
