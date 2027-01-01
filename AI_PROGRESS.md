# REYZO TV — Hybrid Jetpack Compose (CineMaxDesignSystem) Progress

**Build Status:** ✅ `compileDebugKotlin` — **BUILD SUCCESSFUL** (0 errors, Jetpack Compose BOM `2024.04.01` + Compiler `1.5.10` verified).

---

## 1. [DONE ✅]
- **Jetpack Compose Enabled (`app/build.gradle.kts`)**:
  - Enabled `buildFeatures.compose = true`, `composeOptions.kotlinCompilerExtensionVersion = "1.5.10"`, Compose BOM `2024.04.01` (`ui`, `ui-graphics`, `foundation`, `material3`, `animation`, `activity-compose:1.9.0`, `lifecycle-runtime-compose:2.8.4`).
- **Core Compose CineMax Design System (`app/src/main/java/com/primeott/app/design/cinemax/`)**:
  - `CineMaxTheme.kt`: `CineMaxComposeColors` (6 accents + Dark/OLED + Halo/Clean) synced bidirectionally with XML `CineMaxColors` & `SharedPreferences("cmx_look")`, `CineMaxGlassTokens` & solid sheet modifiers (`#0B0B0D` / `#141418`), `IBM Plex Arabic` typography, and `ReyzoCineMaxTheme` enforcing `LayoutDirection.Rtl` automatically for Arabic.
  - `CineMaxVectorIcons.kt`: 100% pure 24×24 SVG `ImageVector` icon library (`rememberSvgIcon`), ZERO emojis.
  - `CineMaxControls.kt`: Large iOS green switch (`ReyzoIosSwitch`, `#22C55E`), pill-shaped chips (`ReyzoPillChip`), glossy white CTA (`ReyzoGlossyWhiteButton`), `CineMaxSubPageTopBar`, `CineMaxBottomSheetFrame` (solid dark card + **Sticky White `تم / Done` Footer always at bottom outside scroll**), `ReyzoComposePullToRefresh` (glowing theme ring + orbiting dot around Reyzo `R` + `"جارٍ التحديث..."` → `"تم التحديث"`), and `showCineMaxComposeBottomSheet` / `showCineMaxComposeDialog`.
  - `FloatingGlassBottomBar.kt`: Literal Compose `FloatingGlassBottomBar` for Reyzo's 5 tabs (`Home`, `Library`, `Live`, `Watch`, `Account`) with clean SVG vector icons and `550ms` bounce sliding capsule pill.
- **Bottom Bar Style #2 (`MainActivity.kt`, `activity_main.xml`, `UserPreferencesManager.kt`)**:
  - Added `<androidx.compose.ui.platform.ComposeView android:id="@+id/composeFloatingBottomBar">` in `activity_main.xml` and wired it in `MainActivity.kt` as Style #2 (`STYLE_CINEMAX_GLASS`) with live selected-tab sync and IME auto-hiding.
  - Migrated legacy `liquid_glass` / `liquid_glass_pro` preference to `cinemax_glass` in `UserPreferencesManager.kt`.
  - Confirmed Home Pull-to-Refresh (`ReyzoPullToRefreshLayout`) is wired in `fragment_home.xml` and `HomeFragment` without touching Home's visual design or background.

---

## 2. [IN PROGRESS 🔄]
- **Phase 3 — Full-Screen Compose Screens (`Account & Settings`, `Appearance`, `Downloads`, `Notifications`)**:
  - Next immediately building `AccountAndSettingsCompose.kt` (full-screen Account & Settings with Guest Mode, Logged-in Profile Card, 3 Quick Shortcut Cards, Grouped Settings Cards, Full-Screen Appearance subpage, Full-Screen Notifications subpage, Full-Screen Player Settings subpage) and `DownloadsCompose.kt` (full-screen Downloads with Phone Storage Card, Smart Downloads Card, Active/Completed downloads, and Compose `DownloadsSettingsBottomSheet` with Sticky White `تم` Footer & iOS green switches).

---

## 3. [TODO ⏳]
1. **Phase 3**: Integrate Compose `AccountAndSettingsCompose.kt` into `ProfileFragment.kt` + `ProfileSettingsActivity.kt` (Full-Screen subpages for Appearance, Notifications, Player Settings — NEVER Popups!) and `DownloadsCompose.kt` into `DownloadsActivity.kt` (Full-Screen Downloads + Compose Settings Bottom Sheet).
2. **Phase 4**:
   - Upgrade `LibraryFragment.kt` segmented switcher (`أفلام` / `مسلسلات`) to Compose `ComposeView` with smooth animated sliding focus pill + Compose Sort/Filter Bottom Sheet (`Sticky White Done`).
   - Add Compose `AuthSheetCompose.kt` (`CineMaxAuthSheet`) and `CineMaxPopupsCompose.kt` (`QualityPickerBottomSheet`, `PlaybackSpeedSheet`, `MovieQuickActionsSheet`, `SourcePickerSheet`, `CineMaxNoticeDialog`, `CineMaxPermissionDialog`, `CineMaxConfirmDialog`, `Language & Cache Sheets`) wired into `ContentDetailActivity.kt`, `MovieInlinePlayerController.kt`, `ReyzoPremiumPopups.kt`, and `InAppUpdater.kt`.
3. **Phase 5**:
   - Enforce Arabic RTL (`LayoutDirection.Rtl`) across all screens & TMDB `language=ar-SA` (with `en-US` fallback) for Movie/Series title, overview, episodes, and translated labels (`المخرج`, `تأليف`, `طاقم العمل`, `قد يعجبك أيضاً`, `مسلسل`...) with right-alignment inside `ContentDetailActivity.kt` WITHOUT touching Movie Details layout structure.
   - Final full release build verification (`compileReleaseKotlin` / `assembleRelease`) and final `AI_PROGRESS.md` update.

---

## 4. [NEXT STEP ➡️]
- Create `app/src/main/java/com/primeott/app/design/cinemax/AccountAndSettingsCompose.kt` and `DownloadsCompose.kt`, wire them into `ProfileFragment.kt`, `ProfileSettingsActivity.kt`, and `DownloadsActivity.kt`, compile, update `AI_PROGRESS.md`, and push.
