# Testing

## Written, NOT yet executed
`app/src/test` (JUnit): SessionReconstructorTest (13), ShortVideoClassifierTest (6), DayAndSummaryTest (3), CounterAndAnalyticsTest (10: counter debounce/reset, feed rules, midnight split, day parts, avg/longest, pattern).

## Executed so far
Only a bracket-balance check on the Kotlin sources. No compile, no tests, no emulator, no device.

## Manual device checklist (all pending)
1. Install; onboarding; deny then grant Usage Access (verify UI updates on return).
2. Enable accessibility service; open Instagram Reels / YouTube Shorts / TikTok; bubble appears; drag it; tap for panel; Open Scrollivo; Minimize; Hide for this visit.
3. Swipe exactly 20 videos per app; record counts shown vs actual (Detection lab on).
4. Leave app / lock screen: bubble disappears. Keyboard open in a tracked app: bubble stays.
5. Midnight rollover; reboot; revoke accessibility; delete all data (counter resets too).
6. Battery: 24h idle, 1h scrolling with/without overlay (use Android battery stats; claim nothing before measuring).
7. Upgrade install from 0.1.0 (Room migration 1->2 keeps sessions).
