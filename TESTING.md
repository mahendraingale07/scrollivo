## 2026-12-16 (InsightsScreen redesign — Premium dark-mode digital-wellbeing analytics dashboard):
- `:app:assembleDebug` — succeeded
- `:app:testDebugUnitTest` — succeeded this run: 146 passed, 0 skipped, 0 failed
- **Complete InsightsScreen.ts implementation with the following fixes:**
  - **rangeDays initial value**: Fixed to 1 in `MainViewModel.kt` line 45 (`val rangeDays = MutableStateFlow(1)`)
  - **Today tab**: Usage summary with total/average, short videos count card (per-platform), session statistics (sessions, avg length, longest), app usage distribution with five-shade severity coloring, time-of-day segmented bar (Morning/Afternoon/Evening/Night), daily behaviour insight card
  - **7 Days tab**: 7-day total/average, 7-day horizontal bar chart with weekday labels, short videos count card, session statistics, app usage distribution, time-of-day bar, weekly behaviour insight card  
  - **30 Days tab**: 30-day total/average, 30-day monthly trend bars, short videos count card, session statistics, app usage distribution, time-of-day bar, more insights card (3 compact tiles), monthly behaviour insight card
  - **Five-shade severity ranking**: NORMAL (#8FBF45), APPROACHING (#C5B078), TARGET_REACHED (#C58F68), OVERUSE (#BC7D7D), HEAVY_OVERUSE (#A95F68) — mapped from usage percentage via UsageTheme
  - **Design tokens**: Uses Sc object from Theme.kt (Black #000000, Lime #8FBF45, Surface #111111, TextPrimary #FFFFFF, TextSecondary #9A9A9A, plus five accent colors per color spec)
  - **No purple** used anywhere in the implementation
  - **No INTERNET permission, ads, or analytics SDKs** added
  - **Counts labelled "Estimated"** per CLAUDE.md
- `:app:assembleDebug` — succeeded; debug APK builds cleanly

## 2026-12-17 (InsightsScreen UI/UX Audit & Refinement — Comprehensive polish across all three tabs):
- `:app:assembleDebug` — succeeded
- `:app:testDebugUnitTest` — succeeded this run: 146 passed, 0 skipped, 0 failed
- **Top spacing & Period Selector fixed**: Wrapped title and segmented control in a Column with 12dp spacing for consistent visual rhythm across Today/7 Days/30 Days tabs
- **Consolidated Duration Distribution cards**: Removed duplicate "Session Distribution" card (which was identical to "Duration Distribution"), now only one card with horizontal proportional bars showing bucket label | bar | count (%)
- **HourlyTrendChart rebuilt with 24 vertical bars**: Fixed height (120dp), each hour 0-23 gets a proportional lime bar (min 2% height for visibility), peak hour highlighted in solid lime, others at 55% alpha. Hour labels at 0/4/8/12/16/20h. Summary shows "Hourly usage" + formatted total duration
- **Progress bar calculations verified**: Time of Day card uses correct normalized fractions (partMs / totalMs), Duration Distribution uses percentage-based fill (count / total * 100)
- **Bottom navigation inset handling**: Added `.navigationBarsPadding()` to ScreenScaffold so content never renders behind system navigation bar
- **Responsive mobile design**: All cards use fillMaxWidth, weights for label/bar/value layout, 20dp horizontal padding, 16dp vertical spacing between cards, 22dp corner radius, 1dp outline border. Segmented control adapts to three options. Works across all three tabs (Today/7 Days/30 Days)
- **Design system compliance**: Black #000000 background, Lime #8FBF45 accent, Surface #111111 cards, SurfaceHigh #191919 track, TextPrimary #FFFFFF, TextSecondary #9A9A9A. No purple anywhere
- **Data integrity preserved**: All existing tracking functionality, database architecture, business logic, and RangeStats computations unchanged. Unit tests continue to pass (146/146)
- **No INTERNET permission, ads, or analytics SDKs** added
- **Counts still labelled "Estimated"** per CLAUDE.md

## 2026-12-15 (Homepage redesign — Round 3 implementation and colour palette update):
- `:app:testDebugUnitTest :app:assembleDebug` — succeeded this run: 146 passed, 0 skipped, 0 failed; debug APK builds cleanly.
- **Colour palette updated to Option B – Earthy & Quiet**: Replaced four usage accent colours while preserving AccentNormal (#8FBF45 unchanged). New palette:
  - AccentNormal: #8FBF45 (unchanged, approved)
  - AccentApproaching: #C5B078 (was #FFE6B83F)
  - AccentTargetReached: #C58F68 (was #FFF59B36)
  - AccentOveruse: #BC7D7D (was #FFFF777D)
  - AccentHeavyOveruse: #A95F68 (was #FFFF4658)

## 2026-12-15 (Homepage final UI refinement — Phase 2):
- Incrementally refined HomeScreen.kt without touching color palette per user instruction
- Preserved all test runs at 146 passed

## 2026-12-15 (Homepage incremental Phase 2b refinement):
- `:app:assembleDebug` — succeeded; `:app:testDebugUnitTest` — succeeded this run: all 127 test classes passed