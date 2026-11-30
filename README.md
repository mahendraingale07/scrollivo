# Scrollivo

Dark, lime-accented Android app (Kotlin + Jetpack Compose) that measures time in Instagram, YouTube and TikTok and, optionally, **estimates how many Reels / Shorts / TikTok videos you scroll**, with a draggable floating counter and tap-for-details panel.

## Status: V0.2, written but never compiled or run
The authoring environment had no Kotlin compiler, Gradle or Android SDK, so **nothing has been built, unit-tested, or tried on a device.** Expect to fix some compile errors on first build. See TESTING.md.

## Setup
1. Copy design assets: `powershell -ExecutionPolicy Bypass -File .\tools\Import-ScrollivoAssets.ps1` (defaults to `E:\Projects\Documents\Scrollivo\Scrollivo_Assets_V1`). Without it the app still builds and shows placeholders.
2. Open in Android Studio, sync, run `:app:testDebugUnitTest`, then run on a real phone.
3. In the app: Profile → grant **Usage Access**; optionally enable the **Scrollivo short-video counter** in Accessibility settings.

## How counting works (experimental)
An Accessibility service listens for scroll events inside the three apps, checks whether the scrolled view belongs to a short-video feed (by view-id / class name only), and a debounce rule turns swipe bursts into counts. Feed view-ids are **unverified** best guesses and change between app versions: use Profile → Detection lab to confirm them. Details and limits: DETECTION_LIMITATIONS.md.

## Implemented
Onboarding (6 steps), 5-tab navigation (Home, Insights, Brain, Goals, Profile), Home dashboard, Insights (Today/7/30 days, sessions, time of day, descriptive pattern), editable goals (time + count), Brain screen (level 1 only), permissions, per-app tracking toggles, delete-all-data, Room v2 with tested-on-paper migration, floating counter + panel, Detection lab.

## Not implemented
Brain XP/achievements, notifications, backup/restore, cloud sync, subscriptions, other floating-counter styles (pill/ring/glass), splash screen, app-icon from supplied marks, warning thresholds, Play Store listing.
