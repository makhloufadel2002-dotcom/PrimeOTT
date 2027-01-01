# AI Progress Tracker — PrimeOTT / Reyzo TV (Hybrid Jetpack Compose + CineMax Design System)

## [DONE ✅]
- **Phase 1 — Hybrid Jetpack Compose Foundation (`com.primeott.app.design.cinemax`)**
  - Enabled Jetpack Compose in `app/build.gradle.kts` (`compose = true`, Compiler `1.5.10`, BOM `2024.04.01`, `activity-compose:1.9.0`, compatible with Kotlin `1.9.22` & `compileSdk 34`).
  - Excluded `CineMaxDesignSystem.zip` from APK packaging (`packaging.resources.excludes`).
  - Added IBM Plex Arabic fonts (`ibm_plex_arabic_regular.ttf`, `ibm_plex_arabic_bold.ttf`) to `app/src/main/res/font/`.
  - Created `CineMaxTheme.kt`, `CineMaxVectorIcons.kt` (zero emojis), `CineMaxControls.kt` (iOS `#22C55E` green switches, pill chips, opaque `#141418` bottom sheet with sticky white glossy "تم" footer outside scroll, custom Reyzo Pull-to-Refresh indicator, `CineMaxComposeHost`), and `FloatingGlassBottomBar.kt` (Style #2 of 19).
- **Phase 2 — FloatingGlassBottomBar (Style #2) in `MainActivity`, Library Slider & Home Pull-to-Refresh**
  - Verified zero Liquid Glass remnants exist in the project.
  - Added `composeFloatingBottomBar` (`ComposeView`) to `activity_main.xml` and wired `FloatingGlassBottomBar` (5 tabs: Home, Library, Live, Watch, Account) as Style #2 among the 19 styles in `MainActivity.kt`.
  - Created `ReyzoPullToRefresh.kt` and wired it into `HomeFragment` without modifying Home's layout or background.
  - Created `LibraryFragment.kt` (Full Screen) with animated Compose sliding Focus pill between **أفلام / مسلسلات**.
- **Phase 3 — Full-Screen Compose Screens (`ComposeView`) & Popups Library**
  - Created `CineMaxAppearanceActivity.kt` (Full Screen): هالة/صافي preview cards, داكن/OLED pills, 6-Theme Swatches grid, and 19 Bottom Bar Styles selector with instant reactive updates.
  - Created `CineMaxDownloadsActivity.kt` (Full Screen): real `StatFs` `PhoneStorageCard`, `SmartDownloadsCard`, downloads list/empty state, and `DownloadsSettingsBottomSheet` (iOS green switches, pill chips, sticky white "تم" footer).
  - Created `CineMaxNotificationsActivity.kt` (Full Screen): system notification banner check, Check Now refresh, clean vector empty state, and Notification Settings sheet.
  - Created `CineMaxAccountScreen.kt` wrapped in `ReyzoPullToRefreshBox` and wired it via `ComposeView` into `ProfileFragment.kt` and `ProfileSettingsActivity.kt` (Guest card, Profile card, 3 shortcut cards, Watching/App/Advanced groups merging all PrimeOTT settings).
  - Created `CineMaxPopups.kt` (AuthSheet, Language & Cache, Player Settings, Subtitles Style, Lock & Privacy, Server & Speed Test, About & Updates, Confirm/Notice Dialogs, Player Speed/Quality/Audio/Subtitles Sheets, Movie Quick Actions).
  - Registered `CineMaxAppearanceActivity`, `CineMaxDownloadsActivity`, and `CineMaxNotificationsActivity` in `AndroidManifest.xml`.
  - Verified clean build via `./gradlew :app:compileDebugKotlin`.

## [IN PROGRESS 🔄]
- **Phase 4 — Wire Compose Popups into Movie Details, Inline Player, and MainActivity**
  - Upgrade `MainActivity.showIncomingRoomInvitePopup` to `CineMaxPopups.showConfirmDialog`.
  - Upgrade `ContentDetailActivity` download button & popups to `CineMaxPopups.showQualityPickerSheet` (wired to `DownloadsPrefsManager`) + `CineMaxPopups.showMovieQuickActionsSheet` WITHOUT changing Movie Details' layout.
  - Upgrade `MovieInlinePlayerController` player popups (Playback Speed, Audio Tracks, Subtitles) to `CineMaxPopups` Compose sheets with sticky white "تم" footer, `#141418` opaque surface, and zero emojis.

## [NEXT STEP ➡️]
- **Phase 5 — Full Arabic & RTL + TMDB `ar-SA` (with English fallback) + Final Debug/Release Verification**
  - Update `OttRepository.fetchMovieOrSeriesFullDetails(vod)` to fetch TMDB details in `ar-SA` (when app language is Arabic) with automatic fallback to `en-US` for blank titles/overviews.
  - Localize all `ContentDetailActivity` labels (`المخرج`, `تأليف`, `طاقم العمل`, `قد يعجبك أيضاً`, `موصى به لك`, `مسلسل`, `فيلم`, `مواسم`, `شاهد الآن`, etc.) with IBM Plex Arabic font & RTL right-alignment WITHOUT altering layout structure.
  - Enforce `LocaleHelper.applyLayoutDirection(this)` across Activities.
  - Run final verification build (`./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin`) and push final update to GitHub.
