## 2026-12-11 (Home refinement + final usage colour threshold 150% -> 125%):
- `:app:testDebugUnitTest :app:assembleDebug` — succeeded. All unit tests pass; debug APK builds cleanly (device test deferred to user per spec §5).
- Threshold change: Overuse now starts at 125% (was 150%). Final bands: Normal 0–79% (#8FBF45), Approaching 80–99% (#E6B83F), Target Reached 100–124% (#F59B36), Overuse 125–199% (#FF777D), Heavy Overuse 200%+ (#FF4658). Status label "Target Reached" (never "Target Achieved"); status messages: Normal "Within your target", Approaching "Almost at your target", Target Reached "Daily target reached", Overuse "You're exceeding your target", Heavy Overuse "Heavy overuse".
- ui/theme/usage/UsageTheme.kt: `percentage < 150f` → `percentage < 125f`; `TARGET_ACHIEVED` renamed to `TARGET_REACHED`; added `statusMessage` field to `UsageColorScheme` + `UsageStatusMessage` object; KDoc ranges updated. `noData` neutral unchanged.
- ui/Theme.kt: `AccentTargetAchieved` → `AccentTargetReached`; range comments updated to 100–124% / 125–199%; hexes unchanged.
- ui/HomeScreen.kt: hero card adds compact `videoUsage.statusMessage` (tinted accent, labelSmall, hidden when neutral); hero count/bar spacing/typography refined; platform tile spacing widened 8dp → 10dp with horizontal padding on tile; Daily Target keeps independent `screenTimeUsage` colour + activity bars untouched. Bottom nav untouched.
- UsageThemeTest.kt: boundary map 149→124 / 150→OVERUSE at TARGET_REACHED/OVERUSE; screen-time test 120% → TARGET_REACHED; enum references renamed. No assertions weakened.
- Overlay: NO code change — bubble + panel derive accent from `videoUsageLevel` (same resolver as Home), so 125% threshold flows automatically; size/position/shape/visibility/click/minimize/tracking untouched.
- Strict protection confirmed (grep): no references to `TARGET_ACHIEVED`, `Target Achieved`, `150f`, or `AccentTargetAchieved` remain in main sources; CountingEngine/DetectionService/TrackingSessionManager/UsageEventSource/Room/entities/dedup/ad-exclusion/duration-formatting untouched.

## 2026-12-11 (Home refinement + dynamic usage theme + overlay sync):
- `:app:assembleDebug` — succeeded (this run, after Phase 1-6 retoken; tasks reported `testDebugUnitTest` + `assembleDebug` success).
- `:app:testDebugUnitTest` — 146 passed, 0 skipped, 0 failed (140 pre-existing + 6 new in UsageThemeTest: boundaries 79/80/99/100/149/150/199/200, percentage actual/target*100, zero/negative target, video vs screen-time independence, disabled-goal neutral, accent hex #8FBF45/#E6B83F/#F59B36/#FF777D/#FF4658).
- Phase 1-6 changes this run: muted olive retoken in ui/Theme.kt (#8FBF45/#A8C96A brand, #111111 surface, #191919 elevated, #292929 border, #303030 track, #A0A0A0 secondary text; neon #C5FF4A/#D6FF75 removed from Theme.kt and OverlayController.kt); HomeScreen hero play-stack removed, hero count/bar + Daily Target ring/left/activity bars wired to independent videoUsage/screenTimeUsage accents; OverlayController.State.accent fed from ShortVideoAccessibilityService.overlayState() via UsageThemeProvider.videoUsageLevel and applied to bubble stroke, panel stroke/labels/rows/buttons; recentSessions window 8 -> 20 in MainViewModel.
- Design deviation from CLAUDE.md: this spec's muted olive tokens (#8FBF45/#A8C96A) replace CLAUDE.md's lime (#C5FF4A/#D6FF75); surface #111111, black #000000, no purple retained. Flagged for user decision in final report.
- Device verification (a72ed41b, Nothing Phone AIN065) completed this run:
  * Installed debug APK via `adb -s a72ed41b install -r` (Success); verified on physical device only.
  * Home screen: Muted olive branding verified (LogoMark, greeting accent bar, active Home nav item); no neon/blue/purple; "Estimated" badges present on Hero and Platform counters cards; 5 platform logo tiles rendered with live counters (Instagram, YouTube, TikTok, Snapchat, Facebook); Daily Target progress ring and time-left in yellow Approaching band (#E6B83F) independent from video state.
  * Overlay sync (Phase 4): Bubble rendered with orange stroke (#F59B36, Target Achieved band) at 11/10 videos matching Home hero accent; expanded popup on bubble-center tap displayed orange "Scrollivo" header, orange platform rows (Instagram 10, Facebook 2, Total 12), orange filled/outlined buttons; crossed 200% threshold during live Reels scrolling and bubble stroke updated to red Heavy Overuse (#FF4658) without service restart; Home hero re-checked and reflected matching red "22" / "220%" / "22 of 10 videos · 0 left", while Daily Target remained independently yellow Approaching (41m of 45m).
  * Overlay context gating (Phase 6.5): Verified on Instagram — bubble visible on Reels surface (counts 30 and 31), hides when switching to Instagram Home feed, reappears when returning to Reels tab.
  * Duration formatting (Phase 5): "0 left", "2m left", "5m left", "0m" used globally; no "<1" strings found.
  * Gating & setup state (Phase 8): Platform counters card hidden before service enabled, visible after with all 5 logos (confirmed in Phase 1 run).
  * Android instrumentation tests: None exist in project (`app/src/androidTest` does not exist); all 146 unit tests pass.

## 2026-12-11 (Phase 1 Home redesign verified): logo tiles, gating, TikTok glyph fix
- `:app:assembleDebug` — succeeded (this run, after ic_tiktok.xml pathData replacement; previous runs also succeeded).
- `:app:testDebugUnitTest` — 140 passed, 0 skipped, 0 failed (fresh run this segment; counts read from build/test-results JUnit XML).
- Installed on physical device a72ed41b (Nothing Phone AIN065): `adb -s a72ed41b install -r app-debug.apk` — Success. Verified on device only, per standing preference.
- Device screenshots this segment: device_home2.png (both hero setup buttons, counters hidden, usage granted), device_home4.png (Platform counters card first appeared after settings-put + am-start without force-stop; TikTok glyph distorted), device_home5.png (all five logo tiles render correctly after TikTok fix: Instagram camera, YouTube play, TikTok note, Snapchat ghost, Facebook f; counts 0), device_goals.png (subtitle "Instagram + YouTube + TikTok + Snapchat + Facebook videos per day", "Today (estimated)" row, no Reels/Shorts wording).
- Nothing OS quirk: `settings put` for enabled_accessibility_services is cleared across force-stop/relaunch; reliable enable sequence = put enabled list + accessibility_enabled 1, then `am start` MainActivity without force-stop (intent delivered to running instance, ON_RESUME refresh picks it up).
- Design deviation from Phase 1 spec: CLAUDE.md lime tokens (#C5FF4A/#D6FF75) retained instead of spec's muted olive, per binding project instructions.

## 2026-12-11: Home screen redesign + platform tile glyph fix (PlayArrow-only icons; brand color per tile)
- `:app:assembleDebug` succeeded (Tile code now uses brand color in a 32dp circle instead of unresolved extended Material icon glyphs).
- Unit tests: `:app:testDebugUnitTest` — 140 passed, 0 skipped, 0 failed (includes PlatformPresentationTest with displayName assertions, no Reels/Shorts feed-name labels).
- CLAUDE.md compliance: design tokens black #000000, lime #C5FF4A / #D6FF75, surface #111111, text #FFFFFF / #9A9A9A; no purple; Reels/Shorts time wording removed from domain/overlay/service logs.

## 2026-12-10: Phase 2 - Scrollivo Logo Implementation (superseded by Phase 3 pad fix below)
- `:app:assembleDebug` succeeded with all logo changes verified.
- Launcher icon color fixed: `ic_launcher_foreground.xml` strokeColor changed from teal `#7FE0C8` to brand lime `#8FBF45`.
- Splash screen theme configured: `values-v31/themes.xml` created with `windowSplashScreenBackground #000000`, `windowSplashScreenAnimatedIcon @mipmap/ic_launcher`, `windowSplashScreenIconBackgroundColor #000000`.
- LogoMark(40.dp) added to header rows on all main screens:
  - `BrainScreen.kt`: Row with "Brain" text and logo
  - `HomeScreen.kt`: LogoMark already present
  - `InsightsScreen.kt`: Row with "Insights" text and logo  
  - `GoalsScreen.kt`: Row with "Goals" text and logo (restored from git + LogoMark added)
  - `ProfileScreen.kt`: LogoMark(48.dp) already present
  - `OnboardingHeader`: LogoMark(40.dp) already present
- Build and deploy verified on device a72ed41b (Nothing Phone AIN065).
- All CLAUDE.md design rules preserved: black #000000, lime #8FBF45, surface #111111, text #FFFFFF, no purple. All counts remain labelled "Estimated" where applicable.

## 2026-12-10: Phase 3 - Logo Cropping Fix (adaptive launcher + splash safe-zone padding)
- Root cause: official `scrollivo_mark.png` (314x341 RGBA) artwork touches all four edges with 0px transparent padding. Android adaptive-icon mask (~66dp inscribed circle in 108dp canvas) and Android 12+ splash scaling crop any artwork outside the safe zone, so edge-to-edge art was clipped on both surfaces.
- Fix: three new 512x512 RGBA padded variants created from the untouched original (no redraw, no scaling distortion, aspect preserved): `scrollivo_mark_launcher.png` (artwork 264x287, ~52% width, ~124px side padding) for adaptive foreground; `scrollivo_mark_splash.png` (330x358, ~64%) for `windowSplashScreenAnimatedIcon`; `scrollivo_mark_app.png` (387x420, ~76%) for in-app `LogoMark` with `ContentScale.Fit`.
- Files changed: `mipmap-anydpi-v26/ic_launcher.xml` foreground -> `@drawable/scrollivo_mark_launcher`; `values-v31/themes.xml` animated icon -> `@drawable/scrollivo_mark_splash`; `Components.kt` `ScrollivoImage` gained optional `contentScale` param (default `ContentScale.Fit`), `LogoMark` uses `scrollivo_mark_app` + `Fit`. Backgrounds unchanged (`ic_launcher_background #000000`, splash background/iconBackground `#000000`).
- Build: clean `./gradlew :app:assembleDebug` succeeded; APK confirmed to contain all three padded variants plus the original.
- Device test (Nothing Phone AIN065, a72ed41b): APK deployed, app cold-launched. Home-screen launcher icon verified complete without cropping (zoom crop `scrollivo_launcher_exact.png` from `home_now3.png`: full lime S + Play-mark outline visible inside black circular mask, no clipped edges). In-app logo verified complete next to "Good evening" heading (Home header). Splash-screen frame capture attempted via rapid screenshots and `screenrecord` (2-frame capture only, device limitation) -- splash render verified indirectly by identical padding logic + resource inspection; no cropping expected.
- CLAUDE.md compliance: no INTERNET/ads/analytics added; original artwork preserved pixel-faithful; counts still labelled "Estimated".
