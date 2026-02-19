# 90-Second Bakery Blitz - Technical Plan

## Architecture
- `MainActivity`: hosts `BakeryBlitzView`.
- `BakeryBlitzView`: custom Canvas renderer, touch input router, fixed tick loop.
- `BakeryBlitzEngine`: pure Kotlin deterministic game engine for queue generation, station actions, scoring, fairness, fail/clear states, and 3-menu progression.
- `BakeryBlitzProgressManager`: SharedPreferences persistence for best score, best stars per menu, and streak.

## Engine model
- `Phase`: `RUNNING`, `MENU_COMPLETE`, `FAILED`, `DAY_COMPLETE`
- `TickResult`: `TICKED`, `BURN_SAVED`, `MENU_COMPLETE`, `FAILED`, `LOCKED`, `DAY_COMPLETE`
- `StationResult`:
  - `PREPPED`, `SERVED`, `INVALID_NO_ORDER`, `INVALID_NOT_PREPPED`, `LOCKED`
- `MenuSpec`: `id`, `title`, `baseSeed`, `durationSeconds`
- `OrderTicket`: deterministic order template (`ticketId`, `item`, `spawnSecond`, `patienceSeconds`)
- Snapshot fields:
  - Menu/run phase + timer state
  - Active order queue (prepped + urgency)
  - Score, combo, best combo, served/burned counters
  - Save-tray availability/consumed state
  - Menu stars, total stars, progression status
  - Station availability flags for UI binding

## Deterministic order generation
- Engine uses deterministic LCG seeded by menu seed.
- Generator emits ordered `spawnSecond` and bounded `patienceSeconds` values over a 90-second window.
- Same menu seed and duration always produce the same queue.

## Runtime flow
1. Menu loads with deterministic order queue and `timeRemaining = 90`.
2. Tick loop advances one second:
   - Spawn due tickets.
   - Evaluate burn deadlines.
   - Consume save tray on first burn; fail on next burn.
3. Player taps `Prep` to mark first unprepped active order ready.
4. Player taps `Serve` to fulfill first active prepped order and gain combo score.
5. At 0 seconds without failure, menu completes and stars are calculated.
6. Player retries current menu or advances through 3 menus; final menu completion marks day complete.

## Fairness mechanic
- One save tray per run.
- First burn event auto-recovers (ticket removed, run continues).
- Second burn event in the same run immediately fails the menu.

## Scoring and stars
- `SERVED`: base points + combo scaling + quick-serve bonus.
- Invalid station taps apply small penalties and combo reset.
- Burns reset combo; save tray introduces penalty but avoids immediate failure once.
- Stars per menu are deterministic from score/performance thresholds.

## Persistence
- `recordMenuResult(menuId, score, stars, epochDay)` updates:
  - Global best score
  - Best stars for menu
  - Daily streak + last clear day
- Read APIs:
  - `bestScore()`
  - `bestStars(menuId)`
  - `streakDays()`

## Validation
- Unit tests verify determinism, prep/serve flow, scoring, fairness, fail behavior, progression/reset.
- Build verification:
  - `./gradlew test assembleDebug`
