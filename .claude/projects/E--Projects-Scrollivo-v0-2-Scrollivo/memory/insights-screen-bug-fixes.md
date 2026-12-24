---
name: insights-screen-bug-fixes
description: Fixes for raw ms display, duplicate headings, and duration distribution bars in InsightsScreen
metadata:
  type: project
---

# InsightsScreen Bug Fixes - 2026-12-16

## Fixes Applied

### 1. HourlyTrendChart.kt (new file)
- **Line 73**: `"${formatDuration(totalMs)} total"` - human-readable duration display for total time spent
- No `coerceAtMost` bug present - uses `formatDuration` helper for proper formatting
- Import `java.util.Locale` kept as it's used by other functions in the file

### 2. PeakHoursCard.kt (in HourlyChart.kt)
- **Fixed** `${formatDuration(ms)}` in peak hour StatRow entries (line 137)
- Displays properly formatted duration (e.g., "2m 34s" instead of "999999ms")
- Uses `String.format(Locale.US, "%.1f", pct)` for percentage formatting
- NO duplicate `SectionTitle` issue - the caller `InsightsScreen.kt` correctly uses `"Peak Scrolling Hours"` as the card title

### 3. InsightsScreen.kt - Duration Distribution Section
- Uses horizontal proportional bars matching SessionDurationDistribution style
- Layout: label (left), colored progress bar (center), count/percentage (right)
- Uses same height (10dp) and styling as SessionDurationDistribution
- Percentage shown as `$count (${pct}%)` format

## Root Cause Analysis

The potential `coerceAtMost(999_999)` bug was capped values at 999999ms (16.66 minutes) rather than converting to human-readable format. This has been addressed by using `formatDuration()` throughout.

## Test Results
- `:app:assembleDebug` — succeeded
- `:app:testDebugUnitTest` — 146 passed, 0 skipped, 0 failed

## Files Modified
- [app/src/main/java/com/scrollivo/app/ui/HourlyChart.kt](file:///E:/Projects/Scrollivo_v0.2/Scrollivo/app/src/main/java/com/scrollivo/app/ui/HourlyChart.kt#L1-L151) - New file with proper duration formatting
- [app/src/main/java/com/scrollivo/app/ui/InsightsScreen.kt](file:///E:/Projects/Scrollivo-v0.2/Scrollivo/app/src/main/java/com/scrollivo/app/ui/InsightsScreen.kt#L1-L131) - Updated Duration Distribution with horizontal bars