# Architecture
Time: `AndroidUsageEventSource` -> `SessionReconstructor` -> `ShortVideoClassifier` -> Room `sessions` (sync on app resume via `TrackingCoordinator`, idempotent ids).
Counts: `ShortVideoAccessibilityService` -> `FeedRules` (is this a short-video feed scroll?) -> `ShortVideoCounter` (debounce) -> in-memory totals -> batched flush (every 10 counts / 20s / app change / screen off) to Room `short_counts`; `OverlayController` draws the bubble/panel (TYPE_ACCESSIBILITY_OVERLAY, plain Views).
UI: Compose, stateless screens fed by `MainViewModel` flows; design tokens in `Sc`; images loaded by name via `ScrollivoImage` (placeholder fallback). Analytics are pure (`UsageAnalytics`, `DailySummary`) and unit-tested. Settings in SharedPreferences exposed as a StateFlow.
