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
