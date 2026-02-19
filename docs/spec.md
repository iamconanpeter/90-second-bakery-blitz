# 90-Second Bakery Blitz - Product Spec (Plan Mode)

## Product framing
- Genre: Micro time-management bakery sprint
- Platform: Android phones, portrait, minSdk 24
- Core loop: In a 90-second run, tap `Prep` then `Serve` to fulfill a deterministic order queue before pastries burn

## Structured discovery Q&A
1. Question: What is the immediate 10-second hook?
Answer: "I can clear real bakery tickets right now with two taps and watch my combo climb."
2. Question: What player skill is tested?
Answer: Queue triage under pressure: deciding when to prep, when to serve, and how to protect combo timing.
3. Question: What is target session length?
Answer: Exactly 90 seconds per menu run, plus short retry/next-menu transitions.
4. Question: What creates replay value?
Answer: Deterministic queues let players learn patterns and optimize score, stars, and streak.
5. Question: How is frustration reduced?
Answer: One fairness recovery (`save tray`) auto-recovers the first burn event per run.
6. Question: How does risk/reward work?
Answer: Fast serves and long serve streaks boost points, but missed pacing causes burns that can end the run.
7. Question: What is technically safest for MVP?
Answer: Pure Kotlin deterministic engine + custom Canvas UI + SharedPreferences progression persistence.
8. Question: What is intentionally out of scope?
Answer: Audio pipeline, skin system, cloud save, online boards, monetization.

## Explicit assumptions
- A two-station loop (`Prep`, `Serve`) is enough depth for a 90-second mobile session.
- Deterministic order generation improves fairness and testability for MVP.
- One save-tray recovery keeps tension while reducing one-error run loss frustration.
- Three daily menus provide enough early progression without needing content tooling.
- Local persistence (best score, best stars, streak) is sufficient for first release.

## USP
90-Second Bakery Blitz is a deterministic, two-tap bakery sprint where queue mastery and combo rhythm decide whether you survive the oven rush.

## Differentiators (3)
1. Deterministic bakery ticket generation for mastery runs and reproducible balancing.
2. Explicit burn system with one visible save-tray recovery per run.
3. Fast prep-then-serve interaction loop tuned for one-thumb portrait play.

## Retention hooks (3)
1. Persistent best-score chase.
2. Best stars per menu (1-3) with clear mastery targets.
3. Daily clear streak that rewards short repeat sessions.

## Quality bars (3)
1. Readability: queue urgency, station states, timer, and fairness state are always visible.
2. Responsiveness: station taps resolve immediately with deterministic outcomes.
3. Fairness: burns, save-tray usage, scoring, and menu progression are reproducible.

## MVP scope
- Included:
  - 90-second deterministic bakery loop per menu
  - Tap-based `Prep` / `Serve` cycle
  - Combo scoring and burn/fail states
  - One save-tray fairness recovery per run
  - Progression across 3 daily menus
  - Pure Kotlin snapshot-based engine
  - SharedPreferences persistence (best score, best stars, streak)
  - Canvas UI for queue, stations, timer, HUD, retry, next-menu controls
- Excluded:
  - Audio/haptics polish
  - Cosmetics/themes
  - Remote leaderboards/cloud save
  - Economy/monetization systems

## Test strategy
- Unit tests cover:
  - Deterministic queue generation and bounds
  - Prep/serve validation flow
  - Scoring and combo behavior
  - Save-tray fairness (single burn recovery)
  - Burn/fail conditions
  - 3-menu progression and reset behavior
- Verification command:
  - `./gradlew test assembleDebug`
