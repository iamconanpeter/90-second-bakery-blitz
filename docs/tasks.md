# 90-Second Bakery Blitz - Tasks

## P0 MVP
- [x] Plan-mode docs updated (`docs/spec.md`, `docs/technical-plan.md`, `docs/tasks.md`)
- [x] Replace prior gameplay with 90-second bakery micro-loop
- [x] Implement pure Kotlin `BakeryBlitzEngine.kt` with deterministic queue generation
- [x] Add prep/serve station cycle with combo + burn/fail states
- [x] Add one `save tray` fairness recovery per run
- [x] Implement progression across 3 daily menus with snapshot state
- [x] Add `BakeryBlitzProgressManager.kt` for best score, best stars, streak
- [x] Implement `BakeryBlitzView.kt` Canvas UI (queue, stations, timer, HUD, controls)
- [x] Rename package/app to `com.iamconanpeter.bakeryblitz` and label `90-Second Bakery Blitz`
- [x] Replace unit tests for determinism, prep/serve, scoring, fairness, fail, progression/reset
- [x] Update README and verify with `./gradlew test assembleDebug`

## Post-MVP
- [ ] Audio/haptics pass
- [ ] Additional pastry/item archetypes
- [ ] Daily challenge variants and seasonal menus
