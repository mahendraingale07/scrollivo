# Testing

## Unit test coverage
JUnit coverage includes session reconstruction, feed classification, short-video session stabilization, counter analytics, day summaries, and context gating.

## Executed so far
- 2026-12-01: `:app:testDebugUnitTest :app:assembleDebug` passed with 80 tests, 0 skipped, and 0 failed on the transition-tracker implementation before it was reverted. This result does not validate the restored detector; tests were not rerun during this rollback.

## Manual device checklist (pending)
1. Install the debug build; confirm onboarding and accessibility permission flow.
2. Open Instagram Home, then Reels; confirm the bubble stays hidden on Home and visible in Reels. Swipe to another Reel and confirm the Estimated count rises once.
3. Open YouTube Home and a regular video; confirm the bubble stays hidden. Enter Shorts and swipe between Shorts. Compare the dashboard's Estimated YouTube count and inspect Logcat tag `SCROLLIVO_VIDEO_DETECTOR` for `candidate_detected`, `short_confirmed`, `duplicate_ignored`, and `counter_increment`.
4. Leave the app or lock the screen: the bubble disappears. Confirm behavior with the keyboard open in a tracked app.
5. Check midnight rollover, reboot, accessibility revocation, and delete-all-data behavior.
6. Measure battery behavior with Android battery stats before making any claims.
7. Upgrade install from 0.1.0 and verify Room migration 1->2 keeps sessions.
