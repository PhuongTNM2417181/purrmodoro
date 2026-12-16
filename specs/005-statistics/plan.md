# Implementation Plan: Statistics & Streak (`005-statistics`)

**Branch**: `spec/002-005-timer-stats` | **Code Branch**: `feat/16-stats-and-qa` (`#16`, `#17`)  
**Spec**: [`spec.md`](./spec.md)

---

## 1. Technical Context

- **Architecture**: Single-module MVVM + UDF (`StateFlow<StatsUiState>`, `collectAsStateWithLifecycle()`), Manual DI via `AppContainer`.
- **KMP / iOS-Ready**: `StatsCalculator` and `StatsViewModel` MUST NOT import `android.*`, `java.time.*`, or `java.util.Date`. Use `kotlinx-datetime` (`LocalDate`, `TimeZone.currentSystemDefault()`) and epoch millis `Long`.
- **Charts**: Pure Compose `Canvas` Area Line Chart (no third-party Android View chart libraries).

---

## 2. Package & File Structure

```text
app/src/main/java/com/purrmodoro/app/
├── domain/
│   └── repository/
│       └── StatsRepository.kt                # Repository interface (#16)
├── data/
│   └── repository/
│       └── RoomStatsRepository.kt            # Room-backed implementation (#16)
├── feature/
│   └── stats/
│       ├── domain/
│       │   └── StatsCalculator.kt            # Pure Kotlin Streak, KPIs, 7d/30d series (#16)
│       ├── viewmodel/
│       │   ├── StatsUiState.kt               # Immutable UI state + range toggle (#17)
│       │   └── StatsViewModel.kt             # Observes StatsRepository & StatsCalculator (#17)
│       └── ui/
│           ├── StatsScreen.kt                # 3 KPI cards, toggle, Recent Sessions, Empty State (#17)
│           └── FocusAreaLineChart.kt         # Pure Compose Canvas Area Line Chart + tooltip (#17)
└── app/src/test/java/com/purrmodoro/app/
    └── StatsCalculatorTest.kt                # Mandatory unit tests (#16)
```
