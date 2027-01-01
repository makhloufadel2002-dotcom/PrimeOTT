# AI Progress Tracker — PrimeOTT / Reyzo TV (Hybrid Jetpack Compose + CineMax Design System)

## [DONE ✅]
- **Phase 1 — Hybrid Jetpack Compose Foundation (`com.primeott.app.design.cinemax`)**
  - Enabled Jetpack Compose in `app/build.gradle.kts` (`compose = true`, Compiler `1.5.10`, BOM `2024.04.01`, `activity-compose:1.9.0`, compatible with Kotlin `1.9.22` & `compileSdk 34`).
  - Excluded `CineMaxDesignSystem.zip` from APK packaging (`packaging.resources.excludes`).
  - Added IBM Plex Arabic fonts (`ibm_plex_arabic_regular.ttf`, `ibm_plex_arabic_bold.ttf`) to `app/src/main/res/font/`.
  - Created `CineMaxTheme.kt` (`CineMaxColors` with 6 reactive theme presets + Dark/OLED + Halo/Clean, `cmx_look` SharedPreferences persistence, XML listeners, glass modifiers, IBM Plex Arabic typography, and automatic `LayoutDirection.Rtl` for Arabic).
  - Created `CineMaxVectorIcons.kt` (complete 24×24 SVG `ImageVector` library — zero emojis).
  - Created `CineMaxControls.kt` (`CineMaxIosSwitch` #22C55E green iOS switches, `CineMaxPillChip`, `CineMaxGlossyCtaButton`, `CineMaxBottomSheetFrame` with opaque `#141418` surface + sticky white glossy "تم" footer outside scroll, `ReyzoComposePullToRefreshIndicator`, and `CineMaxComposeHost`).
  - Created `FloatingGlassBottomBar.kt` (exact CineMax frosted glass capsule + bounce sliding pill with 5 PrimeOTT tabs: Home, Library, Live, Watch, Account, plus 19 bottom bar style presets with Style #2 = CineMax FloatingGlassBottomBar).
  - Initialized `CineMaxColors.loadFromPrefs(this)` in `PrimeOttApp.onCreate()`.
  - Verified clean build via `./gradlew :app:compileDebugKotlin`.

## [IN PROGRESS 🔄]
- **Phase 2 — FloatingGlassBottomBar (Style #2) in `MainActivity` & Custom Reyzo Pull-to-Refresh in Home**
  - Add `ComposeView` container in `activity_main.xml` and wire `FloatingGlassBottomBar` as Style #2 among the 19 styles in `MainActivity.kt` (with 5 tabs: Home, Library, Live, Watch, Account).
  - Add custom Reyzo Pull-to-Refresh loader (glowing theme ring + orbiting dot around `R` logo + "جارٍ التحديث..." → "تم التحديث") to `HomeFragment` WITHOUT touching Home's layout or background.
  - Ensure zero Liquid Glass remnants remain.

## [NEXT STEP ➡️]
- **Phase 3 — Full-Screen Compose Screens (`ComposeView`)**
  - `ProfileFragment` & `ProfileSettingsActivity`: Full-screen Account & Settings (Guest card + Profile header + 3 quick shortcuts + Watching/App/Advanced groups merging all existing PrimeOTT settings + Reyzo Pull-to-Refresh).
  - `AppearanceActivity` (Full Screen): Style (هالة/صافي), Mode (داكن/OLED), 6-Theme Swatches grid, and 19 Bottom Bar Style selector with instant live reactivity.
  - `DownloadsActivity` (Full Screen): Phone Storage card (`StatFs`), Smart Downloads card, downloads list/empty state, and Downloads Settings Bottom Sheet (sticky white "تم" footer, iOS green switches).
  - `NotificationsActivity` (Full Screen): Header, real system notification status banner, Check Now row, notifications list/empty state, and Notification settings.
- **Phase 4 — Library Sliding Focus Bar & All Compose Popups**
  - `LibraryFragment` (Full Screen) with animated sliding Focus pill between **أفلام / مسلسلات** + Lists/Favorites/History support.
  - `CineMaxAuthSheet` + Movie Details Popups + Player Popups (Speed, Audio, Subtitles, Quality) + Language & Cache Sheet + Updates/Notices/Confirm Dialogs.
- **Phase 5 — Full Arabic & RTL + TMDB `ar-SA` (with English fallback) + Final Debug/Release Verification**
