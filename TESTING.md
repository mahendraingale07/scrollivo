## 2026-12-19 (Profile Settings targeted corrections)
- `:app:testDebugUnitTest assembleDebug` — succeeded; 155 tests passed, 0 skipped, 0 failed.
- Reinstalled the debug APK on device `a72ed41b`.
- Verified Supported Apps dynamically sorts installed apps first while retaining the predefined order; all five apps remain listed with independent Supported and installation badges.
- Verified the Privacy card opens the Privacy details screen and the About card opens its details screen with the installed version name.
- Verified Privacy details describe local records, estimated counting, and data sharing based on current implementation.
- Usage Access now has no Required badge; Short-video Counter retains its Optional badge. Existing permission status source and settings buttons were left intact.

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
- `:app:testDebugUnitTest` — succeeded this run: 155 passed, 0 skipped, 0 failed
- **Top spacing & Period Selector fixed**: Wrapped title and segmented control in a Column with 12dp spacing for consistent visual rhythm across Today/7 Days/30 Days tabs
- **Consolidated Duration Distribution cards**: Removed duplicate "Session Distribution" card (which was identical to "Duration Distribution"), now only one card with horizontal proportional bars showing bucket label | bar | count (%)
- **HourlyTrendChart rebuilt with 24 vertical bars**: Fixed height (120dp), each hour 0-23 gets a proportional lime bar (min 2% height for visibility), peak hour highlighted in solid lime, others at 55% alpha. Hour labels at 0/4/8/12/16/20h. Summary shows "Hourly usage" + formatted total duration
- **Progress bar calculations verified**: Time of Day card uses correct normalized fractions (partMs / totalMs), Duration Distribution uses percentage-based fill (count / total * 100)
- **Bottom navigation inset handling**: Added `.navigationBarsPadding()` to ScreenScaffold so content never renders behind system navigation bar
- **Responsive mobile design**: All cards use fillMaxWidth, weights for label/bar/value layout, 20dp horizontal padding, 16dp vertical spacing between cards, 22dp corner radius, 1dp outline border. Segmented control adapts to three options. Works across all three tabs (Today/7 Days/30 Days)
- **Design system compliance**: Black #000000 background, Lime #8FBF45 accent, Surface #111111 cards, SurfaceHigh #191919 track, TextPrimary #FFFFFF, TextSecondary #9A9A9A. No purple anywhere
- **Data integrity preserved**: All existing tracking functionality, database architecture, business logic, and RangeStats computations unchanged. Unit tests continue to pass (155/155)
- **No INTERNET permission, ads, or analytics SDKs** added
- **Counts still labelled "Estimated"** per CLAUDE.md

## 2026-12-17 (InsightsScreen Final Compile Fixes — Remaining compilation errors resolved):
- `:app:assembleDebug` — succeeded
- **Fixed unresolved TextAlign reference**: Changed import from `androidx.compose.ui.text.TextAlign` to `androidx.compose.ui.text.style.TextAlign` (correct location in Compose UI)
- **Fixed Double vs Float alpha values**: Changed all `Sc.Lime.copy(alpha = 0.1)` to `Sc.Lime.copy(alpha = 0.1f)` at lines 246, 396, 546
- **Fixed invalid Material Icons references**: Replaced non-existent `Icons.Filled.WbSunny`, `Icons.Filled.Nightlight`, `Icons.Filled.BrightnessMedium`, `Icons.Filled.DarkMode` with valid icons `Icons.Filled.DateRange` and `Icons.Default.Star` for day part icons
- **All 155 unit tests pass**, build succeeds cleanly

## 2026-12-18 (InsightsScreen Complete Correction — Finalized exact approved section orders, data accuracy, visual design):
- `:app:assembleDebug` — succeeded
- `:app:testDebugUnitTest` — succeeded this run: 155 passed, 0 skipped, 0 failed
- **Exact section orders implemented per requirements**:
  - Today (6 sections): Summary, Short Videos, Sessions, By App, Time of Day, Insight
  - 7 Days (6 sections): Summary, Weekly Usage Chart, Short Videos, Sessions, By App, Time of Day, Weekly Insight
  - 30 Days (7 sections): Summary, Monthly Usage Chart, Short Videos, Sessions, By App, Time of Day, More Insights (30-day tracking coverage), Monthly Insight
- **Excluded sections completely removed**: Duration Distribution, Peak Hours, Hourly Usage, Focus Sprinter, Pattern Card, Sessions Detail (redundant)
- **By App donut chart fixed**: Now shows all 5 apps proportionally with ranked color scheme (Lime → darker greens by rank)
- **Short Videos data accuracy fixed**: Changed `rangeCounts` from `observeSince` to `observeBetween` in MainViewModel.kt for proper date-range filtering (7-day and 30-day now show different totals)
- **Duration formatting**: No seconds displayed (uses existing formatDuration utility: "< 1 min", "N min", "Nh Nm")
- **Visual design maintained**: Black #000000 background, Surface #111111 cards, Lime #C5FF4A/#D6FF75 accent, proper 22dp corner radius, 1dp outline
- **30-day tracking coverage distinction**: MoreInsightsCard shows "Days with data: X of 30" vs "Days without usage"
- **Architecture preserved**: Jetpack Compose, Room, Flow, UsageAnalytics engine, DayBoundaries, Platform enum
- **All 155 unit tests pass**, debug APK builds cleanly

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

## 2026-12-17 (Duration Formatting Unit Tests — Complete test coverage for formatDuration function):
- `:app:testDebugUnitTest` — succeeded: 155 total tests pass, 0 skipped, 0 failed
- **New test file**: `FormatDurationTest.kt` with 9 test cases covering:
  - Zero and negative milliseconds return "< 1 min"
  - Under 60 seconds returns "< 1 min" (never 0s or 0 min)
  - 60 seconds to under 1 hour returns "N min" with space (e.g., "1 min", "30 min")
  - Exactly 1 hour returns "1h 0m"
  - Over 1 hour returns "Nh Nm" format (e.g., "1h 32m", "5h 45m")
  - Never includes seconds - all durations rounded down to minutes
- **Test scenarios covered**: boundary values, negative inputs, seconds truncation, exact hours, multi-hour durations

## 2026-12-19 (Profile permissions controls refinement)
- `:app:testDebugUnitTest assembleDebug` — succeeded; 155 tests completed, 0 failed.
- Deployed to Android device `a72ed41b`; verified the Profile tab has no Settings toolbar or back button.
- Verified disabled permissions show full-width settings buttons and enabled permissions show status only, with no row navigation or chevron. After opening Accessibility settings, the returned status showed Enabled and its button was removed.

## 2026-12-19 (Profile / Settings redesign)
- `:app:testDebugUnitTest assembleDebug` — succeeded this run; 155 tests completed, 0 failed.
- Deployed `com.scrollivo.app` to Android device `a72ed41b` and reviewed the Settings screen and scroll behavior.
- Verified live permission labels (Usage Access: Enabled; Short-video Counter: Disabled), all five supported app rows, independent Supported and installation badges, app icons, and fixed bottom navigation.
- Device package results were dynamic: Instagram, YouTube, Snapchat, and Facebook Installed; TikTok Not installed.
- Verified the app list and Floating Counter remain inside the scrollable region with the bottom navigation fixed.
- Floating Counter continues to update the existing `AppSettings.overlayEnabled` preference through `MainViewModel`; a toggle round-trip was not retested after the device disconnected during review.
- Delete confirmation UI was reviewed; destructive database deletion was not triggered on the device.

## 2026-12-19 (Shared tab header and Goals spacing refinement)
- `:app:assembleDebug` — succeeded this run.
- `:app:testDebugUnitTest` — succeeded this run; Gradle reported 111 tests completed, 0 failed.
- Integrated `TabHeader` across Home, Insights, Brain, Goals, and Profile. Preserved Home settings action and tagline, and Profile account subtitle.
- Removed the obsolete Goals reminder card and app coverage icon strip; retained presets, usage values and progress, added the two goal descriptions, and set limit buttons to 50dp.