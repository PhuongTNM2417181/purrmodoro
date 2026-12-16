# Validation & Quickstart Guide (`003-cafe-catdex-economy`)

**Feature**: [`spec.md`](./spec.md) | **Plan**: [`plan.md`](./plan.md) | **Contracts**: [`contracts/economy-cafe-contracts.md`](./contracts/economy-cafe-contracts.md)

Use this guide after implementing Issues `#8`, `#10`, `#11`, and `#18` (debug economy helpers) to verify build health, pure-Kotlin unit tests, and manual QA scenarios on an emulator or device.

---

## 1. Automated Build & Unit Test Verification

Run from the repository root (`e:\Project\AndroidProject\purrmodoro`):

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

Expected results:
- `assembleDebug` builds cleanly with zero errors.
- `testDebugUnitTest` passes `CatCatalogTest`, `CoinRewardCalculatorTest`, and `GachaEngineTest`:
  - `CoinRewardCalculatorTest`: verifies `1` coin/min for `COMPLETED` `FOCUS` (`25`, `30`, `50`, `120`, `300` min) and `0` coins for `CANCEL`, `GIVEN_UP`, and `BREAK`.
  - `GachaEngineTest`: verifies `streakStep = (streakDays - 1) % 4` (`+0%`, `+5%`, `+10%`, `+15%`, reset `+0%` on Day 5), deterministic boundary rolls, `10,000`-trial statistical distributions within `±1.5%` for `NONE` (`20%` → `35%`), `NORMAL_BAIT` (`45%` → `60%`), and `PREMIUM_BAIT` (`70%` → `85%`), duplicate rolls (`DUPLICATE`), and Solo Recovery lockdown (`0%`, `NONE`).

---

## 2. KMP / Constitution Static Guardrail Check

Verify zero forbidden imports exist inside `domain/` and `viewmodel/` packages:

```powershell
Select-String -Path "app\src\main\java\com\purrmodoro\app\domain\**\*.kt","app\src\main\java\com\purrmodoro\app\feature\cafe\viewmodel\*.kt" -Pattern "android\.|java\.time\.|java\.util\.Date|R\.drawable\."
```

Expected result: **0 matches**.

---

## 3. Manual End-to-End QA Scenarios (Emulator / Device)

1. **Fresh Launch & Organic Cafe Exploration (`User Story 2`)**:
   - Uninstall & reinstall debug build offline.
   - Verify app opens directly on **Cafe** tab (`TopAppBar` hidden, full-bleed `cafe_bg.png`).
   - Verify Slot 1 shows `Mochi` (`100 HP`, `IDLE`) with **no** `"Tap to pet!"` prompt; Slots 2–3 show `+ Place cat`; `CoinBadge` shows `150` Fish Coins.
   - Drag left/right across the cafe background: room pans smoothly clamped to image edges, slots stay aligned with rugs, floating HUD (`Streak`, `CoinBadge`, `HP`, `MENU`, `FOCUS NOW`) and Bottom Nav remain fixed, and dragging does not trigger cat taps.
   - Tap `Mochi`: plays random `LICK_PAW` / `YAWN` / `MEOW` with floating hearts + light haptic, then returns to base pose.

2. **Shop, Bag, 2-Way Slot Placement & `50% IDLE / 50% SLEEP` (`User Story 2 & 3`)**:
   - Tap `CoinBadge` → opens Unified Cafe Drawer directly on `Shop` (`Cat Food 30`, `Normal Bait 75`, `Premium Bait 150`).
   - Buy `1` `Cat Food` (`30` coins) → Wallet drops `150 -> 120`, `Cat Food` stock becomes `1`.
   - Use debug helper `+500 Fish Coins` → buy `Normal Bait` (`75`) and `Premium Bait` (`150`); verify `Buy` disables when balance `< price`.
   - Force or roll a new cat (`Matcha` / `Yuzu`), verify it unlocks as `Available` at `100 HP`.
   - Tap empty Slot 2 (`+ Place cat`) → opens `Catdex` targeted to Slot 2 → place `Matcha`; switch tabs and return to Cafe Home to verify occupied `HEALTHY` slots randomize across `IDLE` (`50%`) and `SLEEP` (`50%` + `Zzz`).

3. **`SICK` (`0 HP`) Slot Lock & Curing (`User Story 3`)**:
   - Trigger 5 post-grace `Give Up` sessions (`-20 HP` each) with slotted `Mochi` until HP hits `0` (`SICK`).
   - Verify `Mochi` stays in Slot 1 with blue-violet tint + thermometer + `SICK` badge, and `MENU` shows an `ErrorSick` dot.
   - Attempt to swap or remove `Mochi` in `Catdex` → rejected with `"Cure before swapping"`.
   - Tap `Mochi` in Cafe (`FERAL` reaction + cure prompt) or open `HP` pill → `Cat Health Modal` → tap `Cure (1 Food)` → `Mochi` returns to `100 HP`, slot unlocks and restores healthy `IDLE` / `SLEEP` pose.

4. **All-Cats-Sick Soft-Lock Recovery (`User Story 4`)**:
   - Ensure all owned cats are `SICK` (`0 HP`), `Cat Food` quantity is `0`, and Wallet `< 30` coins.
   - Verify Solo Recovery Mode activates (`isSoloRecoveryMode = true`), Bait locks to `NONE`, and completing a `30`-minute Focus session grants `30` Fish Coins with `0%` Gacha drop.
   - Buy `1` `Cat Food` (`30` coins) in `Shop`, cure `1` cat, and confirm normal companion + Bait + Gacha eligibility return.

5. **Release Build Hygiene (`User Story 5`)**:
   - Build or inspect release configuration (`.\gradlew.bat assembleRelease` if signing configured, or verify `BuildConfig.DEBUG` guard) and confirm `+500 Fish Coins` and `Force Next Gacha Roll` controls are absent.
