# AI Progress Tracker — PrimeOTT / Reyzo TV (Hybrid Jetpack Compose + CineMax Design System)

## [DONE ✅]
- **Phase 1 — Hybrid Jetpack Compose Foundation (`com.primeott.app.design.cinemax`)**
  - Enabled Jetpack Compose (`BOM 2024.04.01`, Compiler `1.5.10`, `activity-compose:1.9.0`), excluded `CineMaxDesignSystem.zip` from APK, added IBM Plex Arabic fonts, and built `CineMaxTheme.kt`, `CineMaxVectorIcons.kt`, `CineMaxControls.kt`, and `FloatingGlassBottomBar.kt`.
- **Phase 2 — FloatingGlassBottomBar (Style #2) in `MainActivity`, Library Slider & Home Pull-to-Refresh**
  - Verified zero Liquid Glass remnants, wired `FloatingGlassBottomBar` (5 tabs: Home, Library, Live, Watch, Account) as Style #2 of 19 via `ComposeView`, added `LibraryFragment` sliding Focus bar (أفلام / مسلسلات), and added non-intrusive Reyzo Pull-to-Refresh loader to `HomeFragment`.
- **Phase 3 — Full-Screen Compose Screens (`ComposeView`) & Popups Library**
  - Built full-screen `CineMaxAppearanceActivity`, `CineMaxDownloadsActivity`, `CineMaxNotificationsActivity`, and `CineMaxAccountScreen` (wired in `ProfileFragment` & `ProfileSettingsActivity` with `ReyzoPullToRefreshBox`), plus `CineMaxPopups.kt`.
- **Phase 4 — Compose Popups Integration**
  - Upgraded `MainActivity.showIncomingRoomInvitePopup` to `CineMaxPopups.showConfirmDialog`.
  - Upgraded `ContentDetailActivity.handleDirectMovieDownload` to `CineMaxPopups.showQualityPickerSheet` linked with `DownloadsPrefsManager`.
  - Upgraded `MovieInlinePlayerController` popups (Servers, Quality, Audio Tracks, Playback Speed) to `CineMaxPopups` Compose Bottom Sheets with opaque `#141418` surface and sticky white glossy "تم" footer.
  - Verified clean build via `./gradlew :app:compileDebugKotlin`.

## [IN PROGRESS 🔄]
- **Phase 5 — Full Arabic & RTL + TMDB `ar-SA` (with `en-US` fallback) + Final Debug/Release Build**
  - Update `OttRepository.fetchMovieOrSeriesFullDetails` to fetch TMDB details in `ar-SA` (when Arabic is active) with automatic `en-US` fallback for empty titles, overviews, or genres.
  - Localize all `ContentDetailActivity` labels (`المخرج`, `تأليف`, `طاقم العمل`, `موصى به لك`, `قد يعجبك أيضاً`, `مسلسل`, `فيلم`, `مواسم`, `شاهد الآن`, `مشاهدة جماعية`, `إعلان`) with IBM Plex Arabic font & RTL right-alignment WITHOUT altering layout structure.
  - Ensure `LocaleHelper.applyLayoutDirection(this)` across Activities.
  - Run `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin` and push final update.

## [NEXT STEP ➡️]
- Complete Phase 5 verification and final GitHub push.
