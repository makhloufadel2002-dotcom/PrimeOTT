# REYZO v4.2.0 — Hybrid Jetpack Compose (CineMaxDesignSystem) Official Release (versionCode 80)

- **Jetpack Compose + `ComposeView` Hybrid Architecture**: Full Compose integration (`CineMaxTheme.kt`, `CineMaxVectorIcons.kt` with 100% pure SVG vectors / zero emojis, `CineMaxControls.kt` with iOS green toggles `#22C55E`, sticky white `تم / Done` sheet footers, and `ReyzoComposePullToRefresh` orbiting `R` ring).
- **Floating Glass Bottom Bar Style #2 (`FloatingGlassBottomBar.kt`)**: Native 60/120 FPS Compose floating glass bottom bar with `550ms` bouncing sliding capsule across all 5 tabs (`Home`, `Library`, `Live`, `Watch`, `Account`).
- **Full-Screen Compose Account, Settings, Subpages & Downloads (`AccountAndSettingsCompose.kt`, `DownloadsCompose.kt`)**: Full-screen Account & Settings hub + in-place full-screen subpages for Appearance (`هالة/صافي`, `داكن/OLED`, 6 accents), Notifications, Player Settings, and Privacy & Lock (`PrivacyLockFullScreen` with `بلا قفل / البصمة أو الوجه / رمز PIN`, `ما الذي يُقفل`, and `FLAG_SECURE`), plus full-screen Compose Downloads (`PhoneStorageCard`, `SmartDownloadsCard`, `showDownloadsSettingsComposeSheet`).
- **Global Compose Popups, Library Sliding Focus & Full Arabic RTL (`CineMaxPopupsCompose.kt`, `LibraryFragment.kt`, `OttRepository.kt`)**: Unified Compose option pickers, filter sheets, player server/quality/audio/speed/season sheets, update/notice/permission dialogs, animated Library Movies/Series segmented pill, automatic `LayoutDirection.Rtl`, and TMDB `ar-SA` primary details with English fallback — while preserving `Home` and `Movie Details` layouts untouched.

---

# REYZO v4.1.5 — 100% Literal CineMax Design System, Pull-to-Refresh, Guest Mode, Zero-Emoji Vectors & Full Arabic RTL (versionCode 79)

- **0. Complete Liquid Glass Removal**: Deleted `LiquidGlassDrawable.kt` and removed all remaining imports/usages across `AppSectionsFragments.kt`, `StreamingPlatformHub.kt`, `TrailersReelsActivity.kt`, `OnboardingActivity.kt`, `WelcomeMagicActivity.kt`, and `WatchPartyMatchSheet.kt` (0 references left).
- **1. FloatingGlassBottomBar as Style #2 (`BottomBarStyleManager.kt`, `MainActivity.kt`)**: Added `STYLE_CINEMAX_GLASS` (`cinemax_glass`) at Index 1 (Style #2 of 20 styles) with exact CineMax `64dp` height / `32dp` radius / `8dp` inner padding / `52dp` pill height / `24dp` elevation, `550ms` bouncing sliding pill (`PathInterpolator(0.28f, 1.35f, 0.42f, 1.0f)`), `220ms` Crossfade tab switching, Halo-filled vs Clean-outline icons, live `CineMaxColors` theme reactivity, and replaced Account nav icon (`ic_nav_profile_filled.xml` / `ic_nav_profile_outline.xml`) with clean CineMax Vector.
- **2. Custom Reyzo Pull-to-Refresh Loader (`ReyzoPullToRefreshLayout.kt`)**: Built custom Canvas glowing theme-colored ring + luminous orbiting dot around Reyzo `R` (`ic_reyzo_r_wordmark`) + `"جارٍ التحديث..."` → completed `360°` green ring + `"تم التحديث"` → smooth collapse. Integrated on **Home** (`fragment_home.xml`, `AppSectionsFragments.kt`) and **Settings/Account** (`fragment_profile_settings.xml`, `ProfileSettingsActivity.kt`). Zero default Android spinners.
- **3. Strict Zero-Emoji Rule + 16 Clean Vector Drawables**: Created 16 crisp `24dp` Vector drawables (`ic_cm_stats`, `ic_cm_play_box`, `ic_cm_subtitles`, `ic_cm_download`, `ic_cm_history`, `ic_cm_bookmark`, `ic_cm_bell`, `ic_cm_bolt`, `ic_cm_bulb`, `ic_cm_palette`, `ic_cm_lock`, `ic_cm_storage`, `ic_cm_info`, `ic_cm_gesture`, `ic_cm_rooms`, `ic_cm_trophy`) and eliminated UI emoji icons across `CineMaxDesignSystem.kt`, `MatchCenterManager.kt`, `MatchPredictionsUi.kt`, `RegisterActivity.kt`, `LoginActivity.kt`, `WatchRoomActivity.kt`, and `ReyzoWrappedAndReferralSheet.kt`.
- **4. Account, Guest Mode, Profile & Settings (`fragment_profile_settings.xml`, `ProfileSettingsActivity.kt`, `CineMaxDesignSystem.kt`)**: Added 1:1 CineMax Guest Mode card (`لم تسجّل الدخول` + glossy `"إنشاء حساب"` & dark `"تسجيل الدخول"` buttons), 3 Quick Shortcut Cards (`السجل` | `قوائمي` | `التحميلات`), solid vibrant `36dp`/`10dp` rounded-square white-vector badges across `المشاهدة` / `التطبيق` / `متقدم`, full Player + Gestures sheet (`showPlayerSettingsBottomSheet`), Downloads Settings sheet (`showDownloadsSettingsBottomSheet`), Privacy & Lock sheet (`showPrivacyLockBottomSheet`), iOS green toggles (`#22C55E`), capsule chips, and instant live `CineMaxColors` theme reactivity (Dark / OLED / Halo / Clean / 6 accents).
- **5. Library Sliding Focus Pill & Unified CineMax Popups**: Upgraded `CineMaxUiKit.makeSegmentedTabBar` to an animated RTL-aware sliding focus capsule (powering `LibraryFragment` Movies ↔ Series), added pinned glossy `"تم"` CTA support to `createCineMaxBottomSheet`, and upgraded all remaining download popups in `ContentDetailActivity.kt` to CineMax bottom sheets.
- **6. Full Arabic RTL & Movie Details Arabic TMDB (`OttRepository.kt`, `ContentDetailActivity.kt`, XML layouts)**: Fixed hardcoded `android:layoutDirection="ltr"` across `activity_main.xml`, `activity_content_detail.xml`, `fragment_live_tv.xml`, `activity_streaming_platform.xml`, `dialog_subtitles_sheet.xml`, `item_channel.xml`, `item_category.xml`, and `ReyzoPlayerSideSheet.kt`. Updated `OttRepository.fetchMovieOrSeriesFullDetails` (`ar-SA` primary with `en-US` fallback only when overview/title is empty) and `ContentDetailActivity.kt` to display Arabic TMDB titles prominently and localize `المخرج`, `تأليف`, `طاقم العمل`, `مقترحات لك`, `قد يعجبك أيضاً`, `مسلسل`, `فيلم`, `مواسم`, `المفضلة` with RTL alignment.
- **7. Verified Build & Strict Protections**: `./gradlew assembleDebug` succeeded (all 41 tasks green), Home layout/background and Movie Details layout untouched, and `app/design_ref/` confirmed absent from both workspace and built APKs.

---

# REYZO v4.1.4 — Pixel-Accurate 1:1 CineMax Glass, Scrim & Option Sheet Match (versionCode 78)

- **Obsidian Glass Surface Calibration (`CineMaxDesignSystem.kt`)**: Removed double-stacked `baseDarkPaint` muddying `FrostedGlassDrawable` and calibrated `GlassBarGradient` (`0xF01C1C1F` → `0xF5151518`) + subtle `haze_noise.webp` (`alpha = 9`) + `1dp 0x21FFFFFF` hairline border to match CineMax's real rendered Haze `#0B0B0D` dark charcoal surface (`#1A1A1D` → `#151517`) pixel-for-pixel.
- **Exact CineMax Translucent Scrim & Close Button**: Calibrated `applyDialogWindowScrim` (`dimAmount = 0.50f`, transparent nav bar, removed heavy full-screen `FLAG_BLUR_BEHIND` blackout) so the underlying UI stays softly visible behind floating `34dp` sheets, and refined `GlassLightGradient` (`0x1BFFFFFF` / `0x0EFFFFFF` / `0x14FFFFFF` + `0x20FFFFFF` border) so `✕` close buttons render as sleek dark-frosted `#242428` circles.
- **Literal `SourceSheetSpecs` Option Rows & Radio Indicators**: Updated `makeOptionRow` (plus shared `makeOptionCardDrawable` & `makeRadioIndicator`) across every picker in the app (`ProfileSettingsActivity`, `BottomBarStyleManager`, `PublicProfileSheet`, `ReyzoPlayerSideSheet`, `ContentDetailActivity` download sheet, `MovieInlinePlayerController` Servers & Quality popups, `PlayerActivity`, `WatchRoomPlayerUI`, `DownloadsActivity`, `StreamingProFilters`) to `20dp` corners, `10dp` spacing, neutral `0x14FFFFFF` / `0x1FFFFFFF` selected cards (no red boxes), `0x0DFFFFFF` / `0x12FFFFFF` unselected cards, and always-visible `22dp` radio indicators (accent `✓` circle vs hollow `1.5dp #52525B` ring `○`).
- **Strict Protections Preserved**: Zero changes to Home (`fragment_home.xml`, `HomeShowcaseSections.kt`) or Movie Details layout (`activity_content_detail.xml`).

---

# REYZO v4.1.3 — 100% Literal CineMaxDesignSystem Redesign & Liquid Glass Removal (versionCode 77)

- **Liquid Glass Complete Removal**: Deleted `LiquidGlassKit.kt`, removed `UI_MODE_LIQUID_GLASS`, `isLiquidGlassMode`, `STYLE_LIQUID_GLASS_PRO`, `STYLE_LIQUID_GLASS`, `LiquidGlassCrystalBarDrawable`, and `LiquidGlassCrystalBubbleDrawable` across the entire app (0 remaining references).
- **CineMaxDesignSystem Core (`CineMaxDesignSystem.kt` + `res/font/ibm_plex_arabic_*.ttf` + `res/drawable-nodpi/haze_noise.webp`)**: Literal `CineMaxColors` (6 built-in accents, Dark `#0B0B0D`/`#121215` vs OLED `#000000`/`#0B0B0C`, Halo vs Clean style, persisted in `cmx_look`), `CineMaxGlass` (`glassBarDrawable` with tiled `haze_noise.webp`, `glassLight`, `glassStrong`, `haloChip`, `accentSurface`, `screenBackgroundDrawable`, blur-behind dialog scrim), `CineMaxTypography` (`IBM Plex Arabic` via `AppFontManager`), and `CineMaxUiKit`.
- **Account & Settings + All Sub-Pages (`ProfileSettingsActivity.kt`, `fragment_profile_settings.xml`)**: 100% CineMax styling with Appearance & Theme selector (`هالة/صافي`, `داكن/OLED`, 6-accent 3×2 grid), Personalization, Video Quality, Audio & Voice Chat, Notifications (with system-off warning banner + Permission dialog), Language & Cache, Account & Security, Support & About, and Sign Out (`ConfirmDialog`).
- **Downloads & Library / My List / Saved (`DownloadsActivity.kt`, `LibraryFragment.kt`, `ContinueWatchingAndMyListPages.kt`, `StreamingProFilters.kt`)**: Literal `PhoneStorageCard`, `SmartDownloadsCard`, `DownloadsSettingsBottomSheet` (`cmx_dl` synced with `prime_ott_prefs`), `14dp` filter chips, `20dp` surface cards, `4dp` progress bars, item options sheet, Clear All confirm dialog, segmented Library pill bar, and CineMax Continue Watching / My List / Filter sheets.
- **All Popups, Dialogs & Bottom Sheets App-Wide**: Zero legacy `AlertDialog.Builder` / `PopupWindow` / old-styled dialogs left — Auth sheets (`AuthUiHelper`, `LoginActivity`, `RegisterActivity`), Core Popups (`ReyzoPremiumPopups`, `InAppUpdater`), Social (`FriendsBottomSheet`, `PublicProfileSheet`, `ReyzoWrappedAndReferralSheet`), Movie Details Popups (`ContentDetailActivity` popups ONLY), Player (`ReyzoPlayerSideSheet`, `MovieInlinePlayerController`, `PlayerActivity`, `ReyzoCastManager`), Watch Together (`WatchRoomDialogs`, `RoomPollAndCelebrationHelper`, `WatchPartyMatchSheet`, `WatchRoomPlayerUI`, `WatchRoomSubtitleManager`), Live TV (`LiveTvFragment`, `MatchPredictionsUi`), and `MainActivity` / `AppSectionsFragments` popups.
- **Strict Protections Verified**: Zero modifications to `fragment_home.xml`, `HomeShowcaseSections.kt`, or `activity_content_detail.xml` (Home screen & Movie Details page structures untouched).

---

# REYZO v4.0.5 — Advanced UI/UX Redesign, 5 Bottom Bars, Player/PiP Fixes & Series Overhaul (versionCode 69)

- **Splash & Global Animations**: Genuine Product Sans fonts extracted from user assets, Splash red bottom loader synced to real Home preload stages + one-time subtle cinema startup chime (`reyzo_splash_chime.wav`), unified right-to-left / left-to-right slide transitions (`NavTransitions`), distinct Top Bar entrance choreography, and premium obsidian Exit Confirmation Popup.
- **Movie & Series Details Overhaul**: Choreographed pure-black canvas loading with smooth backdrop + official TMDB title logo fade-in, TMDB `original_title`/`original_name` with localized subtitle, smooth `More/Less` overview animation, Continue Watching progress bar + remaining time, persistent per-account **Mark as Watched** (movies, series, episodes) + subtle watched indicator, sleek Bookmark My List icon, redesigned Top Cover actions (`Back`, `Cast`, `My List`, `AI`, `Settings`, `Search`), white pill `Play/Continue` & `Trailer` buttons that smoothly hide `Trailer` and expand `Download` during playback mode.
- **Deterministic TMDB Badges & Home Cards**: `New Movie`, `New Series`, `New Season Available`, and `New Episode` badges strictly computed from real TMDB dates, TV Show mini icon indicator on series cards, redesigned dark-obsidian Year badge, pure-white `Watch` pill, and removed `View All` from `Top 10 Today` only.
- **Player, Audio, Subtitles & PiP Fixes**: Eliminated stale/cached SD quality info with real-time live ExoPlayer resolution/server display and live-refreshing `ReyzoPlayerSideSheet`, live Audio Track discovery (including single-track fallback), and fixed PiP/Mini Player `RESIZE_MODE_FIT` + true clamped video aspect ratio (`Rational`) with zero cropping/zooming.
- **Library & Series Redesign**: Cleaned Library by moving Popular/Trending/Top Rated/Latest/Genre/Year/Language into a unified obsidian `Filters` modal next to `Search`; redesigned Series with a sleek Season Selector bottom sheet and vertical Netflix/HBO episode cards strictly hiding Play & blocking playback for unreleased/TBA episodes.
- **5 Distinct Bottom Bar Designs + Settings & Onboarding**: Built `BottomBarStyleManager` with 5 genuinely distinct bars (`Obsidian Floating Dock`, `Liquid Glass Blur`, `Crimson Edge Dock`, `Minimal Icon Island`, `Royal Neon Halo`) + real live preview picker in Settings, organized Appearance & Personalization card, compact zero-scroll Onboarding cards, and obsidian luxury `Welcome to Magic` reveal.

---

# REYZO v4.0.3 — Cinema HUD, Panel VOD Servers, Full-Screen Search/SeeAll, Home Spotlight & Onboarding Pro (versionCode 67)

- **Admin Panel + API (`reyzo-api` & `reyzo-admin`)**: Global VOD Servers Manager (add/edit/delete/toggle/reorder/set Default #1) synced live via `/api/app/config` and `/api/v2/vod-stream`.
- **Smart Instant Playback + Silent Background Probe**: Starts immediately on admin Default #1 server, silently tests remaining enabled servers for the current movie, prunes unsupported servers, and announces verified server count.
- **Movie/Series Player Redesign**: Minimalist cinema HUD (live speed & buffer pill, remaining time `-2:21:20`, clean `-10s`/Play/`+10s`, borderless bottom Speed/Audio & Subtitles/Quality/Servers bar) + 5-Tab Right Side Drawer (`Subtitles` with Auto/Manual Sync & flags, `Style`, `Audio`, `Picture`, `Playback`).
- **Unified Atmospheric Backgrounds (`wt_bg_screen`)**: Replaced all grey/slate backgrounds in My List, Continue Watching, Search, and See All pages.
- **Full-Screen Search & See All Redesign**: Search with genre filter pills + Popular on REYZO 3-column grid; See All with title count + `Default | Top Rated | Newest` segmented switcher.
- **Home Upgrades**: Exclusive `Syncopate-Bold` display font for Home & Splash `REYZO TV` wordmarks, sleek matte obsidian floating bottom bar, genuine distinct TMDB lists with cross-row deduplication, Award Winners & Nominees row, and "We think you'll love this!" vertical featured spotlight cards with TMDB title logos.
- **Onboarding & Account Cards**: Refined Onboarding card proportions + expanded with real app controls (Default Start Screen, Streaming Quality, Auto-Play Next Episode, Home Backdrop, Floating AI Orb toggle, Smart Alerts); restyled Account & Settings cards to match Onboarding dark smoked obsidian surface.

---

# REYZO v4.0.2 — Full Redesign (versionCode 66)

- Roboto fonts + new nav/Reels/Live Favorites icons
- Splash preloads Home (banners/sections) for instant bind
- Premium obsidian popups (Update/Announcement/Notifications), full-screen Maintenance
- REYZO Multi server first + 8.5s first-frame watchdog
- Obsidian Quality/Server/Audio dialogs + quality switching HUD with safe rollback (Live/VOD/Watch Together)
- Upcoming movies/series showcase (release date, countdown, Remind Me)
- Continue Watching & My List full pages
- Obsidian Search (scopes, recent, trending)
- Pro filters (sort/genre/year/language) on Streaming platforms and VOD

---

# REYZO v2.7.0 — Handoff & Progress Tracker

- **Branch:** `cleanup/restructure`
- **Previous Version:** `v2.6.0` (`af14dd4`)
- **Current Version:** `v2.7.0` (`versionCode = 17`)
- **APK Size:** `9.7 MB` (`isMinifyEnabled = false`)
- **APK SHA-256:** `8c382864c81eba34753b8af5718ae5bab693d6dbc34982d8e1d8a87b5a23dc1c`
- **Direct APK Link:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/raw/v2.7.0/REYZO-v2.7.0.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v2.7.0
- **Last Updated:** 2026-12-24

## Checklist (REYZO v2.7.0) — ALL COMPLETED ✅
- [x] **Task 1:** مؤشرات الدردشة والصوت داخل الغرفة (من يكتب الآن عبر `USER_TYPING`، اسم وصورة كاتب الرسالة على كل الفقاعات، ومن يتكلم صوتياً داخل الدردشة وعلى حلقات المشاركين).
- [x] **Task 2:** وضع ملء الشاشة الكامل عند قلب الهاتف داخل الغرفة (إخفاء كامل للرأس والمشاركين والدردشة وشريط النظام والهوامش مع دعم الشاشات ذات النوتش) + تنبيه دردشة صغير عائم غير مزعج يختفي تلقائياً عند وصول رسالة جديدة.
- [x] **Task 3:** عند فتح غرفة من داخل فيلم/مسلسل أو قناة مباشرة تُسمّى باسم المستخدم (`غرفة <الاسم>`) مع تمرير `userHandle` الحقيقي بدلاً من اسم الفيلم/القناة.
- [x] **Task 4:** إصلاح واجهة الأصدقاء (`FriendsBottomSheet`) لتفتح بكامل ارتفاعها (`84%`، `STATE_EXPANDED` + `skipCollapsed = true`) من المرة الأولى بدلاً من نصف الشاشة.
- [x] **Task 5:** قفل واجهة المشاهدة الجماعية للزوار (Guest) مع شاشة قفل زجاجية أنيقة وزر «تسجيل الدخول / إنشاء حساب» وحماية كل نقاط الدخول (التبويب، الروابط المباشرة، الأفلام، والقنوات).
- [x] **Task 6:** توسيع وتحسين واجهة تسجيل الخروج (`Logout Sheet`) وجميع نوافذ الإعدادات السفلية بعرض الشاشة الكامل وتصميم متوازن ومترجم (AR/FR/EN).
- [x] **Task 7:** إعادة تصميم شاشة استعادة كلمة السر (`showForgotPasswordBottomSheet`) وإصلاح ثغرة كشف كلمة السر الفادحة نهائياً، مع تدفق آمن من خطوتين (إرسال رمز تحقق من 6 أرقام + رابط إلى البريد عبر `/auth/forgot-password` و`/auth/reset-password` في Worker مع صلاحية 10 دقائق وحد محاولات).
- [x] **Task 8:** استبدال منتقي حساب Google القديم (`AccountPicker` / `AccountManager`) بـ **Android Credential Manager** الحديث (`androidx.credentials` + `googleid` عبر `GoogleCredentialAuthHelper`) لكل من تسجيل الدخول وإنشاء الحساب، مع `GOOGLE_WEB_CLIENT_ID` من `secrets.properties` (بدون اختراع أي ID) ومعالجة حالات الإلغاء/عدم وجود حساب/الأخطاء.
- [x] **Task 9:** رفع الإصدار إلى `v2.7.0` (`versionCode = 17`)، بناء الـ APK بنجاح (`BUILD SUCCESSFUL`)، ورفعه على GitHub Releases (`v2.7.0`).

## Next Steps (External Configuration Required)
1. **Google Cloud / Firebase (لتفعيل نافذة Google Sign-In الحديثة فعلياً):**
   - إضافة `GOOGLE_WEB_CLIENT_ID=<your_web_client_id>` في `secrets.properties` (من OAuth 2.0 Web Client ID في Google Cloud / Firebase) ثم إعادة البناء.
   - تسجيل `package name` (`com.primeott.app`) وبصمات **SHA-1** (Debug + Release + Play App Signing) في Google Cloud / Firebase.
2. **Cloudflare Worker (لتفعيل إرسال بريد رمز التحقق لاستعادة كلمة السر):**
   - نشر التحديث الجديد لـ `prime_social_worker.js` (و/أو `cloudflare_worker.js`) عبر Wrangler وإضافة سر `RESEND_API_KEY` (أو `BREVO_API_KEY`) و`EMAIL_FROM`.

---

## Architecture Audit & Unified Cloud Plan (بانتظار موافقة المالك قبل التنفيذ)

### 1. الوضع الحالي للتخزين والخدمات (فحص v2.7.0)
- **لا يوجد Supabase ولا Firebase في المشروع حالياً.**
- **خادم 1 (`prime-ott-panel.prime-ott-stream.workers.dev` — `cloudflare_worker.js` + `wrangler.toml`):**
  - يستخدم `ROYAL_KV` لتخزين `user:<email>` و`user:<username>` (كلمات السر كنص صريح بدون Hashing) و`reset_otp:<email>`، إضافة لمسارات قديمة مكررة للأصدقاء والغرف (`social:*`, `presence:*`, `/rooms/*`, `/voice/*`).
  - **تحذير:** النسخة المنشورة فعلياً على `prime-ott-panel` تحوي أيضاً `/api/app/config`, `/api/app/activate`, `/api/v2/catalog`, `/api/v2/subtitles`, `/api/v2/vod-stream` وغير موجودة داخل `cloudflare_worker.js` في المستودع.
- **خادم 2 (`prime-ott-friends.adilougm.workers.dev` — `prime_social_worker.js` بدون `wrangler.toml`):**
  - `PRIME_SOCIAL_KV`: يخزن `social:<user>`, `presence:<user>` (TTL 180s), `email_map:<email>`, `avatar:<user>` (Base64 حتى 45KB), `reset_otp:<email>`.
  - Durable Object `ROOM_HUB` (`RoomHubDO`): سجل الغرف العالمي `__ROOMS_REGISTRY__` (`room:<CODE>` + المشاركون + آخر 60 رسالة) + WebSocket لحظي لكل غرفة (صوت 8kHz u-law + مزامنة + دردشة + كتابة).
- **التخزين المحلي على الأندرويد:**
  - 6 ملفات `SharedPreferences` متفرقة (`royal_auth_prefs`, `prime_ott_secure_prefs`, `prime_ott_prefs`, `watch_together_prefs`, `reyzo_friends_cache`, `prime_sub_style_prefs`) + ملفات `reyzo_avatar_<key>.jpg` في `filesDir`.
- **APIs خارجية:** TMDB (قراءة الكتالوج)، Xtream/Panel (القنوات)، مزوّدو VOD والترجمة (`sub.wyzie.ru`, `opensubtitles-v3.strem.io`)، وResend/Brevo (مجهّز في الكود للبريد ولم يُربط بعد).

### 2. المخاطر والتشتت الحقيقي في الوضع الحالي
- **استنزاف حد Cloudflare KV المجاني (`1,000 كتابة/يوم`):** `/friends/heartbeat` يكتب مرتين في KV (`presence:*` + `email_map:*`) كل 20 ثانية في `MainActivity` وكل 8 ثوانٍ داخل `WatchRoomActivity` (~900 كتابة/ساعة لمستخدم واحد داخل غرفة -> 2-3 مستخدمين ينهون الحصة اليومية كاملة في أقل من 30 دقيقة!).
- **انقسام وتكرار على حسابين Cloudflare مختلفين:** `prime-ott-panel` مقابل `prime-ott-friends` مع تداخل مسارات واضطرار `prime_social_worker.js` لمخاطبة `prime-ott-panel` عبر HTTP.
- **مخاطر أمنية:** كلمات سر نص صريح في KV و`royal_auth_prefs`، وغياب JWT لحماية `/user/profile` و`/friends/*` و`/user/avatar`.

### 3. الخطة الموصى بها (بنية موحدة ونظيفة على حساب Cloudflare واحد)
- **نُبقي ونوحّد على:**
  1. **Cloudflare Worker واحد موحد** بملف `wrangler.toml` نظيف (يضم Auth + Friends + Watch Rooms + App Config/Catalog).
  2. **Cloudflare D1 (SQLite — مجاني: 100,000 كتابة/يوم، 5 مليون قراءة/يوم، 5GB):** للمستخدمين (بكلمات سر مشفّرة PBKDF2/SHA-256 + جلسات JWT)، الأصدقاء والطلبات والدعوات، رموز OTP، وإعدادات التطبيق/الكتالوج.
  3. **Cloudflare Durable Object (`RoomHubDO`):** للغرف النشطة، **حالة الأونلاين (Presence) في الذاكرة بدلاً من KV (0 كتابات KV)**، وبث WebSocket للصوت والدردشة والمزامنة.
  4. **Cloudflare R2 (مجاني 10GB بدون رسوم نقل) — أو D1 مؤقتاً:** لصور البروفايل (`avatars/<userId>.jpg`) برابط مباشر بدلاً من Base64 داخل KV.
  5. **Google Cloud OAuth (Web + Android Client)** لـ Credential Manager + **Resend أو Brevo** لإيميل رمز التحقق فقط.
- **نستغني عن:** KV للـ Presence والمستخدمين، ازدواجية الـ 2 Workers، إضافة Supabase أو Firebase، وتخزين كلمات السر محلياً في `registered_users`.

### 4. قائمة المفاتيح والمتغيرات عند الانتقال لحسابات نظيفة
- **داخل Android (`secrets.properties` — غير مرفوع على Git):**
  - `API_BASE_URL`, `SOCIAL_API_URL` (رابط الـ Worker الموحد الجديد)
  - `GOOGLE_WEB_CLIENT_ID` (من Google Cloud OAuth Web Client)
  - `TMDB_API_KEY`, `TMDB_API_KEY_ALT`
  - (اختياري للنشر) `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`
- **على Cloudflare Worker (`wrangler secret put` / Dashboard Secrets):**
  - `JWT_SECRET`, `GOOGLE_WEB_CLIENT_ID`, `RESEND_API_KEY` (أو `BREVO_API_KEY`), `EMAIL_FROM`
- **للنشر فقط (خارج الكود):** `CLOUDFLARE_API_TOKEN`, `CLOUDFLARE_ACCOUNT_ID`
- **في Google Cloud Console:** Package `com.primeott.app` + Android SHA-1 (Debug / Release / Play App Signing) + Web Client ID.

---

## REYZO v2.8.0 — Unified Backend Migration (`reyzo-api`) — ALL COMPLETED ✅
- **Current Version:** `v2.8.0` (`versionCode = 18`)
- **Live Worker URL:** `https://reyzo-api.reyzo-app.workers.dev`
- **D1 Database:** `reyzo-db` (`69ae347a-aeb4-494e-bbcb-761a74681832`, region `WEUR`)
- **Panel Catalog Worker (kept temporarily for `/api/app/config`, `/api/v2/*`):** `https://prime-ott-panel.prime-ott-stream.workers.dev`
- **APK Size:** `9.7 MB` (`isMinifyEnabled = false`)
- **APK SHA-256:** `8f117b01cae3f38ca5130577f98b213951bf39639fc9b464e93d217dd248e000`
- **Direct APK Link:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/raw/v2.8.0/REYZO-v2.8.0.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v2.8.0
- [x] **Step 1:** تفعيل Subdomain (`reyzo-app.workers.dev`) وإنشاء قاعدة البيانات `reyzo-db` على Cloudflare D1.
- [x] **Step 2:** إنشاء الخادم الموحد `reyzo-api/` (`wrangler.toml`, `schema.sql`, `src/index.js`) بدون KV (PBKDF2 + HS256 JWT + Google ID Token + Brevo OTP + Presence في ذاكرة DO + الغرف والصوت WebSocket).
- [x] **Step 3:** تطبيق `schema.sql` على D1 (`5 tables` في `WEUR`)، نشر `reyzo-api` على `https://reyzo-api.reyzo-app.workers.dev`، وضبط الأسرار (`JWT_SECRET`, `GOOGLE_WEB_CLIENT_ID`, `BREVO_API_KEY`, `EMAIL_FROM`).
- [x] **Step 4:** تحديث تطبيق الأندرويد ليربط المصادقة والبروفايل والأصدقاء والغرف والصور واستعادة كلمة السر بـ `https://reyzo-api.reyzo-app.workers.dev` (مع حفظ وإرسال JWT Bearer Token) والإبقاء على `prime-ott-panel` للكتالوج فقط + إضافة `GOOGLE_WEB_CLIENT_ID` في `secrets.properties` المحلي (المتجاهل في Git).
- [x] **Step 5:** فحص حي ناجح لكل مسارات `reyzo-api`، رفع الإصدار إلى `v2.8.0` (`versionCode = 18`)، بناء الـ APK مع `GOOGLE_WEB_CLIENT_ID` الحقيقي، ورفعه على GitHub Releases (`v2.8.0`).

### Next Step (Optional Follow-ups)
- التأكد في Google Cloud Console أن بصمة SHA-1 لبناء هذا الـ APK (`F3:6B:C3:FB:30:7D:2F:BC:A5:B6:FB:E4:FF:D9:9A:0F:F2:2E:72:3F`) مسجّلة في Android OAuth Client (مع `com.primeott.app`) حتى تعمل نافذة Google Sign-In الحديثة فوراً على هذا الـ APK.
- التأكد في حساب Brevo أن بريد المرسل `reyzonsupport@gmail.com` موثّق (Verified Sender) لإرسال رموز استعادة كلمة السر.
- تدوير مفاتيح API (`CLOUDFLARE_API_TOKEN` و`BREVO_API_KEY`) كإجراء أمني إضافي بعد إكمال الإعداد.

---

## REYZO Admin Panel (v2.9.0) — Phase 1 COMPLETED ✅
- **Owner (`SUPER_ADMIN`):** `reyzonsupport@gmail.com` (auto-promoted on verified Google Sign-In or OTP-verified Owner Activation)
- **Backend API:** `https://reyzo-api.reyzo-app.workers.dev/api/admin/*` (deployed `v2.9.0-phase1`)
- **Frontend Pages (Cloudflare Pages):** `https://reyzo-admin.pages.dev`
- [x] **Phase 1.1 (D1 Migration):** إنشاء وتنفيذ `reyzo-api/migrations/002_admin_panel.sql` على `reyzo-db` (`12 tables`: أعمدة `role`, `is_banned`, `ban_reason`, `banned_at`, `last_login_at` + جداول `app_config`, `live_categories`, `live_channels`, `vod_overrides`, `notifications`, `notification_reads`, `audit_logs`).
- [x] **Phase 1.2 (Admin API + RBAC + Ban + Remote Config):** إنشاء `reyzo-api/src/admin.js` ودمجه في `reyzo-api/src/index.js` + نشره على `reyzo-api.reyzo-app.workers.dev` (حماية RBAC كاملة، تفعيل آمن للمالك بـ OTP عبر Brevo، إحصائيات DO الحية، إدارة المستخدمين والحظر، إعدادات `/api/app/config`، وسجل العمليات `audit_logs`).
- [x] **Phase 1.3 (`reyzo-admin` Frontend on Cloudflare Pages):** بناء ونشر لوحة التحكم الداكنة المتجاوبة بـ 3 لغات (AR RTL / EN / FR) على `https://reyzo-admin.pages.dev` (تسجيل الدخول، تفعيل المالك برمز OTP، لوحة الإحصائيات الحية، إدارة المستخدمين، الإعدادات عن بُعد، وسجل العمليات).
- [x] **Phase 1.4 (Android Integration):** ربط `OttRepository`, `SessionManager`, `FriendsManager`, `LoginActivity`, `MainActivity` بـ `/api/app/config` على `reyzo-api` مع شاشة وضع الصيانة (يتجاوزها المشرفون تلقائياً)، التحديث الإجباري (`min_version_code` + `update_url`)، معالجة الحظر الحي (`403 banned`)، و`feature_flags` + نجاح فحص `./gradlew compileReleaseKotlin`.
- **Live Verification Passed:** `/health`, `/api/app/config`, حظر تسجيل بريد المالك بدون تفعيل (`OWNER_USE_ACTIVATION`)، حظر `/api/admin/*` بدون توكن (`401`) وللمستخدم العادي (`403`)، دورة كاملة (`Ban -> 403 Login -> Unban -> Delete -> Audit Logs`) ثم تنظيف السجلات التجريبية من D1.

## REYZO Admin Panel (v2.9.0) — Phase 2 COMPLETED ✅
- [x] **Phase 2.1 (Content Backend — `reyzo-api/src/content.js`):**
  - مسارات التطبيق العامة: `/api/v2/catalog` (يقرأ من D1 مع fallback تلقائي لـ `prime-ott-panel` إن كان D1 فارغاً)، `/api/v2/vod-overrides`، و`/api/v2/vod-stream` (حجب الأفلام المخفية وحقن السيرفرات المخصصة بأولوية قصوى).
  - مسارات الإدارة (RBAC + Audit Log): CRUD كامل للأقسام (`/api/admin/categories`)، القنوات مع تعدد المصادر ووسم `is_hidden`/`is_broken` (`/api/admin/channels`)، زر استيراد بنقرة واحدة من `prime-ott-panel` (`/api/admin/catalog/import-panel`)، وتحكم VOD (`/api/admin/vod-overrides`).
- [x] **Phase 2.2 (Content Manager UI — `reyzo-admin/content-ui.js`):** 3 تبويبات كاملة باللغات الثلاث (أقسام البث، القنوات المباشرة مع محرر مصادر ديناميكي، وتحكم الأفلام والمسلسلات) + زر الاستيراد الفوري.
- [x] **Phase 2.3 (Android Integration):** ربط `OttRepository.kt` بـ `/api/v2/catalog` و`/api/v2/vod-overrides` (إخفاء الأفلام/المسلسلات تلقائياً في كل الواجهات والبحث)، وربط `PrimeVodExtractor.kt` بـ `/api/v2/vod-stream` لتطبيق السيرفرات المخصصة والحجب.

## REYZO Admin Panel (v2.9.0) — Phase 3 COMPLETED ✅
- [x] **Phase 3.1 (Operations Backend — `reyzo-api/src/operations.js`):**
  - مسارات مراقبة الغرف وإغلاقها إجبارياً (`/api/admin/rooms`, `POST /api/admin/rooms/:code/close` مع بث `ROOM_CLOSED` فوري عبر WebSocket في Durable Object وحذف الغرفة + تسجيل `ROOM_FORCE_CLOSED`).
  - نظام الإشعارات الكامل (`/api/admin/notifications` CRUD + عدّاد القراءات + `/api/notifications/inbox` و`/api/notifications/read` للأندرويد).
- [x] **Phase 3.2 (Operations UI — `reyzo-admin/ops-ui.js`):** شاشة الغرف النشطة بتحديث تلقائي + نافذة الإغلاق الإجباري مع سبب، وشاشة الإشعارات (إرسال عام أو لمستخدم محدد، نوع التنبيه، رابط إجراء، مدة صلاحية، إيقاف/تفعيل، حذف، وعدّاد قراءات).
- [x] **Phase 3.3 (Android Integration):** إنشاء `InAppNotificationManager.kt` وربطه في `MainActivity.kt` (عرض الإعلانات العامة `ANNOUNCEMENT_TEXT` والإشعارات غير المقروءة ببطاقة زجاجية أنيقة وإرسال إيصال القراءة) + تمرير سبب الإغلاق الإداري في `WatchRoomSyncClient.kt` و`WatchRoomActivity.kt` + حماية شاملة لكل مداخل `WatchRoomActivity` بـ `WATCH_TOGETHER_ENABLED`.

## REYZO v2.9.0 — Phase 4 Verification & APK Release COMPLETED ✅
- **Current Version:** `v2.9.0` (`versionCode = 19`)
- **Admin Panel URL (Cloudflare Pages):** https://reyzo-admin.pages.dev
- **Unified API URL (Cloudflare Workers):** https://reyzo-api.reyzo-app.workers.dev (`version: 2.9.0`)
- **APK Size:** `9.7 MB` (`GOOGLE_WEB_CLIENT_ID` verified baked in)
- **APK SHA-256:** `8e0d392f3dc86d43dea2e97a2b5290237efa28d6a8ed4e026aacef9cb2fd8857`
- **Direct APK Link:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/raw/v2.9.0/REYZO-v2.9.0.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v2.9.0
- [x] **Full E2E API Verification:** اختبار حي لكل المسارات (`Categories`, `Channels`, `/api/v2/catalog`, `isBroken`, `VOD Hide & Custom Streams`, `/api/v2/vod-stream`, `Rooms Monitor & Force-Close`, `Notifications & Inbox & Read Receipt`, `Remote Config PUT`, `Audit Logs`) ثم تنظيف جميع بيانات الاختبار من D1.
- [x] **Full Browser Button-by-Button UI Audit:** اختبار حي بالمتصفح على `https://reyzo-admin.pages.dev` لكل الشاشات السبع، التبويبات الفرعية، النوافذ المنبثقة، تبديل اللغات (AR RTL / EN LTR / FR LTR)، وتسجيل الخروج — `0` أخطاء Console.
- [x] **Release Build & Publish:** رفع الإصدار إلى `v2.9.0` (`versionCode = 19`)، بناء `./gradlew assembleRelease` بنجاح، ورفع `REYZO-v2.9.0.apk` على `apk-releases` + GitHub Release `v2.9.0`.

---

## REYZO v2.9.1 — Real-Time Sync, Full i18n Alerts, Active Rooms & UI Polish COMPLETED ✅
- **Branch:** `cleanup/restructure`
- **Current Version:** `v2.9.1` (`versionCode = 20`)
- **Admin Panel URL (Cloudflare Pages):** https://reyzo-admin.pages.dev
- **Unified API URL (Cloudflare Workers):** https://reyzo-api.reyzo-app.workers.dev (`version: 2.9.1`)
- **APK Size:** `9.7 MB` (`GOOGLE_WEB_CLIENT_ID` & `SOCIAL_API_URL` verified baked in)
- **APK SHA-256:** `af51ab95da34350fb18017b74e490785f3a2489ec9629640c5698d1e18df1cde`
- **Direct APK Link:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/raw/v2.9.1/REYZO-v2.9.1.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v2.9.1
- [x] **Step 1 (Backend `reyzo-api` + D1 Migration `003_i18n_messages.sql` + Admin Panel `reyzo-admin`):**
  - إضافة دعم اللغات الثلاث (`ar` / `en` / `fr`) في `app_config` و`notifications.i18n_json` (ترحيل `003_i18n_messages.sql` منفّذ على `reyzo-db`).
  - توحيد نبضة `POST /friends/heartbeat` (تدعم المستخدمين والزوار) لتعيد `invites + notifications + liveConfig` مترجمة فوراً حسب لغة التطبيق بدون إعادة تشغيل.
  - إضافة `POST /friends/offline` لإنهاء حالة «متصل الآن» فوراً وتقليص نافذة Presence إلى `22s`.
  - إصلاح اختفاء الغرف النشطة في لوحة التحكم واللوبي: إزالة الحذف الفوري للغرفة عند انقطاع WebSocket مؤقتاً، رفع مهلة عدم النشاط إلى `180s`، وحفظ تحديث `content_type` (`VOD`/`LIVE`) في `/api/watch/sync`.
  - ترقية `reyzo-admin` (`https://reyzo-admin.pages.dev`): تحديث تلقائي حي كل `4s`، شارات `LIVE TV / MOVIE` في جدول الغرف النشطة، وحقول ترجمة EN/FR للإشعارات وإعدادات التطبيق.
- [x] **Step 2 (Android Kotlin — Watch Together):** إزالة اسم المستخدم/«أنت» فوق رسائلي الصادرة (`WatchRoomAdapters.kt`)، تفعيل المزامنة الحية لدخول/خروج المشاركين (`USER_JOINED`/`USER_LEFT` في `WatchRoomSyncClient.kt` و`WatchRoomActivity.kt`)، إصلاح ظهور الغرف المفتوحة وتحديث اللوبي كل `4s` مع شارات التصنيف (عامة/خاصة + فيلم/قناة مباشرة) في `WatchLobbyManager.kt` و`WatchRoomsFragment.kt`.
- [x] **Step 3 (Android Kotlin — Real-Time Presence, Config Pulse & Localized Dialogs):** نبضة موحدة كل `6s` في `MainActivity.kt` مع إغلاق فوري لشاشة الصيانة عند تعطيلها وإرسال `POST /friends/offline` عند الخروج أو تسجيل الخروج، تحديث حي لقائمة الأصدقاء كل `3s` (`FriendsBottomSheet.kt`)، وإعادة تصميم نوافذ الصيانة/التحديث/الحظر/الإشعارات بتصميم متوازن (`wt_bg_dialog_card.xml`) ومترجم بالكامل (`AR`/`EN`/`FR`) في `MainActivity.kt` و`InAppNotificationManager.kt` و`LoginActivity.kt`.
- [x] **Step 4 (Live Verification & APK v2.9.1 Release):** نجاح الاختبارات الحية لـ `reyzo-api` (AR/EN/FR + Guest/User Pulse + Instant Offline + Active Rooms & LIVE/VOD Switch)، وبناء ورفع `REYZO-v2.9.1.apk` (`versionCode = 20`) على `apk-releases` وGitHub Releases (`HTTP 200`).

---

## REYZO v2.9.2 — External Push Notifications, Settings Redesign, Room Privacy Fix & 100% App Localization COMPLETED ✅
- **Branch:** `cleanup/restructure`
- **Current Version:** `v2.9.2` (`versionCode = 21`)
- **Admin Panel URL (Cloudflare Pages):** https://reyzo-admin.pages.dev
- **Unified API URL (Cloudflare Workers):** https://reyzo-api.reyzo-app.workers.dev (`version: 2.9.2`)
- **APK Size:** `11 MB` (`GOOGLE_WEB_CLIENT_ID` & `SOCIAL_API_URL` verified baked in)
- **APK SHA-256:** `a26f0553fa155c58625bf8b510ae80ec6eb941d42644884bef56d73b3c6ca8a4`
- **Direct APK Link:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/raw/v2.9.2/REYZO-v2.9.2.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v2.9.2
- [x] **Step 1 (Backend `reyzo-api` Deployed Live):**
  - إضافة أوامر `SET_PRIVACY` (تغيير الغرفة بين عامة وخاصة مع كلمة مرور اختيارية وتحديث السجل فوراً) و`SET_CHAT_LOCK` في `/api/watch/manage`.
  - دعم `backgroundPoll: true` وإرجاع `friendRequests` في `/friends/heartbeat` لجلب إشعارات الخلفية بدون تغيير حالة المستخدم الأوفلاين إلى أونلاين.
  - ترجمة جميع رسائل مسارات الأصدقاء (`/friends/request`, `/friends/respond`, `/friends/invite`) إلى AR/EN/FR حسب `lang` + نجاح الاختبار الحي.
- [x] **Step 2 (Android System Notifications + WorkManager):** إضافة `POST_NOTIFICATIONS` + `work-runtime-ktx:2.9.1` وإنشاء `ReyzoNotificationCenter.kt` و`ReyzoBackgroundNotifWorker` (3 قنوات مترجمة: إشعارات الإدارة، دعوات الغرف، طلبات الصداقة) مع منع التكرار بين داخل وخارج التطبيق.
- [x] **Step 3 (Room Privacy Toggle + Bottom Nav Fix + Watch Together 100% i18n):** ربط تبديل الخصوصية وقفل الدردشة بالسيرفر مع حقل كلمة مرور اختياري في `WatchRoomDialogs.kt` و`WatchRoomActivity.kt`، ضمان عودة شريط التنقل السفلي دائماً عبر `ensureBottomNavState()` في `MainActivity.kt` و`WatchRoomsFragment.kt` و`WatchLobbyManager.kt`، وتوحيد عرض وارتفاع جميع النوافذ المنبثقة.
- [x] **Step 4 (Professional Settings UI Redesign + Notification Preferences + Full App i18n Audit):** إعادة تنسيق `fragment_profile_settings.xml` و`ProfileSettingsActivity.kt` إلى 5 تصنيفات احترافية + قسم مخصّص لتخصيص الإشعارات الخارجية (مع زر اختبار فوري ورابط إعدادات النظام) + إصدار ديناميكي (`BuildConfig.VERSION_NAME`) + أسهم متكيفة LTR/RTL + إزالة جميع النصوص العربية الثابتة من كافة الشاشات (`FriendsManager`, `Login`, `Register`, `Watch`, `Ads`, `LiveTV`, `Player`, `Library`).
- [x] **Step 5 (Build & Release `REYZO v2.9.2`, `versionCode = 21`):** بناء ناجح (`BUILD SUCCESSFUL`) ورفع `REYZO-v2.9.2.apk` على `apk-releases` وGitHub Releases (`HTTP 200`).

---

## REYZO v3.0.0 — 100% Standalone `reyzo-api`, In-App APK Updater, Telegram Channel, Private Rooms & Real External Notifications COMPLETED ✅
- **Branch:** `cleanup/restructure`
- **Current Version:** `v3.0.0` (`versionCode = 22`)
- **Admin Panel URL (Cloudflare Pages):** https://reyzo-admin.pages.dev
- **Unified Standalone API URL:** `https://reyzo-api.reyzo-app.workers.dev` (`version: 3.0.0`, **0% dependency on `prime-ott-panel`**)
- **Official Telegram Channel:** `https://t.me/reyzo_official`
- **APK Size:** `11 MB` (`GOOGLE_WEB_CLIENT_ID` & standalone `reyzo-api` URL verified baked in)
- **APK SHA-256:** `c068302d981e65b4bf58025fe47ea710a9693240c952c429ddc46735bf574d0c`
- **APK Signing SHA-1 (Debug Keystore):** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- **Direct APK Link (HTTP 200 — جاهز لـ `update_url`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/raw/v3.0.0/REYZO-v3.0.0.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v3.0.0
- [x] **Step 1 (Standalone `reyzo-api` v3.0.0 + D1 Migration `004` + Backup):**
  - حفظ نسخة احتياطية كاملة من كتالوج وإعدادات `prime-ott-panel` في `reyzo-api/backups/prime-ott-panel-backup.json` والتحقق أن جميع الأقسام والقنوات موجودة بالكامل في `reyzo-db`.
  - تنفيذ ترحيل `reyzo-api/migrations/004_telegram_and_standalone_config.sql` على `reyzo-db` (`telegram_channel_url = https://t.me/reyzo_official`, `support_url`, وإعدادات Xtream في D1).
  - إزالة جميع الروابط والـ Fallbacks الخاصة بـ `prime-ott-panel` نهائياً من `reyzo-api/src/` وإضافة مسارات `/api/v2/subtitles` و`/api/app/activate` و`/api/admin/catalog/import-json` محلياً.
  - إخفاء الغرف الخاصة بالكامل من القائمة العامة `GET /api/watch/rooms`، وتثبيت تبديل الخصوصية (`SET_PRIVACY` + `playback_update.is_private`) بحيث تختفي الغرفة الخاصة وتعود فوراً عند إرجاعها عامة، ونشر `reyzo-api` v3.0.0 مع نجاح كل اختبارات E2E الحية.
- [x] **Step 2 (`reyzo-admin` Deployed Live):** إضافة حقلي `telegram_channel_url` و`support_url` في إعدادات التطبيق، واستبدال زر `prime-ott-panel` القديم باستيراد كتالوج JSON (`/api/admin/catalog/import-json`) مع ترجمة AR/EN/FR وفحص syntax ناجح، ونشره على Cloudflare Pages (`https://reyzo-admin.pages.dev` — `befa1497.reyzo-admin.pages.dev`) والتحقق الحي من كل العناصر الجديدة وغياب `prime-ott-panel` بالكامل.
- [x] **Step 3 (Android — In-App APK Updater):** إضافة `REQUEST_INSTALL_PACKAGES`، وتهيئة `FileProvider` + `res/xml/file_paths.xml`، وإنشاء `InAppUpdater.kt` بشريط تقدم حي وحل تلقائي لروابط GitHub Releases وطلب إذن التثبيت على أندرويد 8+، وربطه في نافذة التحديث الإجباري في `MainActivity.kt` وخيار التحقق اليدوي في الإعدادات.
- [x] **Step 4 (Android — Real External Notifications, Private Rooms, Telegram & 100% `reyzo-api` URLs):**
  - تتبع حقيقي لدخول وخروج التطبيق بالكامل في `PrimeOttApp.kt` (`ActivityLifecycleCallbacks`) لمنع تسجيل الخروج الوهمي عند التنقل بين الشاشات، وترقية `ReyzoNotificationCenter.kt` بتسلسل فحص خلفي متدرج (`12s -> 20s -> 35s -> 60s -> 90s -> 120s` + دوري كل 15 دقيقة) مع ترويسة JWT وقناة أصدقاء عالية الأهمية وإشعارات الإعلان العام.
  - إخفاء فلتر الغرف الخاصة من لوبي المشاهدة الجماعية (`activity_watch_room.xml` و`WatchLobbyManager.kt`) ومزامنة `is_private` في `WatchRoomSyncClient.kt` و`WatchRoomActivity.kt` و`WatchRoomDialogs.kt`.
  - إضافة زر قناة تيليغرام الرسمية (`https://t.me/reyzo_official`) ورابط الدعم الديناميكي من `SessionManager` في الإعدادات (`fragment_profile_settings.xml` و`ProfileSettingsActivity.kt`) مع ترجمة AR/EN/FR كاملة.
  - حذف جميع روابط `prime-ott-panel` و`prime-ott-friends` نهائياً من `app/build.gradle.kts`, `AndroidManifest.xml`, `OttRepository.kt`, `PrimeVodExtractor.kt`, `WatchRoomSubtitleManager.kt`, `SessionManager.kt`, و`secrets.properties.example`.
- [x] **Step 5 (Build & Release `REYZO v3.0.0`, `versionCode = 22`):** رفع `versionCode = 22` و`versionName = "3.0.0"`، بناء `./gradlew assembleRelease` بنجاح (`BUILD SUCCESSFUL`)، ورفع `REYZO-v3.0.0.apk` على فرع `apk-releases` + GitHub Release `v3.0.0` كملف مباشر قابل للتنزيل داخل التطبيق عبر `update_url`.

---

## REYZO v3.1.0 — Speaking Avatar Halo, True Edge-to-Edge Fullscreen, Android TV & Tablet Responsive UI, Smart Caching & Player Auto-Reconnect COMPLETED ✅
- **Branch:** `cleanup/restructure`
- **Current Version:** `v3.1.0` (`versionCode = 23`)
- **Admin Panel URL (Cloudflare Pages):** https://reyzo-admin.pages.dev
- **Unified Standalone API URL:** `https://reyzo-api.reyzo-app.workers.dev` (`version: 3.0.0`)
- **APK Size:** `10.1 MB` (`10,550,350` bytes — `GOOGLE_WEB_CLIENT_ID` & standalone `reyzo-api` URL verified baked in)
- **APK SHA-256:** `c83cc712fd866ea6e7b55faa81e712692ddb77402ef5c853c9a8d9725bfe0961`
- **APK Signing SHA-1 (Debug Keystore):** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- **Direct APK Link (HTTP 200 — جاهز لـ `update_url`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/raw/v3.1.0/REYZO-v3.1.0.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v3.1.0
- [x] **Feature 1 (Speaking Indicator on Profile Photo in Watch Together):**
  - ترقية `renderParticipantsCircles()` في `WatchRoomActivity.kt` و`ParticipantsAdapter` في `WatchRoomAdapters.kt` و`activity_watch_room.xml` (`clipChildren="false"`): عند تحدث مستخدم يضع صورة شخصية تظهر هالة زمردية نابضة (`ObjectAnimator` scale + alpha) حول الصورة، إطار زمردي واضح يحيط بالصورة والحرف الأول معاً، شارة ميكروفون حية عائمة فوق زاوية الصورة، وتلوين الاسم بالزمردي العريض أثناء الكلام.
- [x] **Feature 2 (True 100% Edge-to-Edge Fullscreen on Landscape Rotation in Watch Together):**
  - ترقية `applyFullscreenMode()` في `WatchRoomPlayerUI.kt` لتبديل `watchPlayerView.resizeMode` إلى `RESIZE_MODE_ZOOM` في الوضع الأفقي (وإعادته لـ `RESIZE_MODE_FIT` في الوضع العمودي)، خلفية `#000000`، تصفير كل الهوامش والحواف، تفعيل `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`، وملء الشاشة 100% للأفلام والمسلسلات وقنوات البث المباشر.
  - إضافة اكتشاف الوضع الأفقي الأولي عند دخول الغرفة وتوجيه `onConfigurationChanged` من `MainActivity.kt` مع حراسة ذكية للهواتف حتى تبقى الأجهزة اللوحية والتلفاز مريحة في الوضع الأفقي.
- [x] **Feature 3 (Android TV / Google TV / Fire TV + Full D-Pad Remote + Responsive Tablets `sw600dp`+):**
  - إضافة `DeviceDisplayUtils.kt` (كشف TV/Tablet/Landscape، حساب أعمدة الشبكة تلقائياً `3/4/5/6` للأفلام و`2/3/4` للمباريات، ارتفاع مشغّل تكيفي، توسيط الواجهات على الشاشات الكبيرة، وتأثير تركيز D-Pad بتوهّج قرمزي وتكبير لطيف `attachTvFocusEffect`).
  - إضافة `drawable/tv_banner_reyzo.xml` وأبعاد `values/dimens.xml` و`values-sw600dp/dimens.xml` و`values-sw720dp/dimens.xml`، وتحديث `AndroidManifest.xml` بدعم `android.software.leanback` (`required="false"`) و`LEANBACK_LAUNCHER` و`touchscreen`/`microphone` اختيارية.
  - تطبيق الشبكات المرنة وتأثير D-Pad والتحكم بأزرار الريموت (`Play/Pause`, `Seek ±10s/±15s`, `Menu/Overlay`) في `MainActivity.kt`, `AppSectionsFragments.kt`, `LiveTvFragment.kt`, `LiveTvAdapters.kt`, `PlayerActivity.kt`, `ContentDetailActivity.kt`, `WatchRoomActivity.kt`, `WatchRoomAdapters.kt`, `WatchRoomDialogs.kt`, `LoginActivity.kt`, `RegisterActivity.kt`, `ProfileSettingsActivity.kt` دون المساس بتجربة الهواتف.
- [x] **Feature 4 (Smart Caching — Local Persistence + Stale-While-Revalidate + Offline Fallback):**
  - إنشاء `SmartCacheManager.kt` لتخزين `/api/v2/catalog` (صلاحية طازجة 3 ساعات + تحديث بالخلفية حتى 24 ساعة)، `/api/app/config` (ساعة واحدة لكل لغة)، و`/api/v2/vod-overrides` (3 ساعات) مع Fallback كامل عند انقطاع الشبكة.
  - ربط التهيئة الفورية عند تشغيل التطبيق في `PrimeOttApp.kt` (`hydrateFromSmartCache`) ومنطق الاختصار والتحديث بالخلفية في `OttRepository.kt`، مع مسح الكاش الذكي من الإعدادات وإجبار التحديث عند «التحقق من التحديثات» أو «إعادة المحاولة في الصيانة».
- [x] **Feature 5 (Player Auto-Reconnect — 3 Progressive Retries + Focusable Retry Overlay):**
  - إنشاء `PlayerReconnectOverlay.kt` (بطاقة زجاجية داكنة مع عدّاد المحاولات التلقائية وزر «إعادة المحاولة» قابل للتركيز بالريموت) وترجمة كافة النصوص في `values`, `values-ar`, `values-en`, `values-fr`.
  - ترقية `PrimePlayerEngine.kt` و`LiveTvPlayerEngine.kt` بـ 3 محاولات إعادة اتصال تلقائية متدرجة (`1.8s -> 3.5s -> 6.0s`) مع `onReconnectStateChanged` و`retryCurrentSource()`، وربطها بالكامل في `PlayerActivity.kt`, `LiveTvFragment.kt`, `WatchRoomActivity.kt`, `ContentDetailActivity.kt`.
- [x] **Release Build & Publish (`REYZO v3.1.0`, `versionCode = 23`):** رفع `versionCode = 23` و`versionName = "3.1.0"`، بناء `./gradlew assembleRelease` بنجاح (`BUILD SUCCESSFUL`)، التحقق من `aapt2 dump badging` وتوقيع الـ APK، ورفع `REYZO-v3.1.0.apk` على `apk-releases` + GitHub Release `v3.1.0`.

---

## REYZO v3.1.1 — Force-Update Loop Fix, Brand-New REYZO Logo Everywhere & Luxury Incoming Watch Room Chat Bubbles COMPLETED ✅
- **Branch:** `cleanup/restructure`
- **Current Version:** `v3.1.1` (`versionCode = 24`)
- **Admin Panel URL (Cloudflare Pages):** https://reyzo-admin.pages.dev
- **Unified Standalone API URL:** `https://reyzo-api.reyzo-app.workers.dev`
- **APK Size:** `10.3 MB` (`10,763,682` bytes — `GOOGLE_WEB_CLIENT_ID` & standalone `reyzo-api` URL verified baked in)
- **APK SHA-256:** `1909e55c7f8cf037d34654c2628aac31a065e5e85434704d382aa9566b0afa37`
- **APK Signing SHA-1 (Debug Keystore):** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- **Direct APK Link (HTTP 200 — جاهز لـ `update_url`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/raw/v3.1.1/REYZO-v3.1.1.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v3.1.1
- [x] **Fix 1 (Force-Update Infinite Loop & Auto-Resume Installer):**
  - إضافة أعلام حالة صريحة (`isUpdateDialogShowing`, `isDownloadingUpdate`, `isAwaitingInstallPermission`, `isUpdateFlowActive()`) في `InAppUpdater.kt` و`MainActivity.kt` لمنع تكرار أو تكديس نافذة التحديث أثناء التحميل أو في `onResume()` أو عند كل نبضة `6s`.
  - الاحتفاظ بملف الـ APK المُحمَّل وإعادة استخدامه تلقائياً، واستئناف التثبيت فور العودة من إعدادات `REQUEST_INSTALL_PACKAGES` (`resumePendingInstallIfAllowed`) دون إعادة التحميل أو فتح نافذة مكررة (مع دعم `ProfileSettingsActivity.onResume()` أيضاً).
  - توحيد مقارنة الإصدارات في `SessionManager.kt` (`compareSemVer`, `needsForceUpdate`, `hasAvailableUpdate`) وتنظيف كاش إعدادات `/api/app/config` تلقائياً في `SmartCacheManager.init()` فور ترقية `BuildConfig.VERSION_CODE` لمنع بقاء أي علم تحديث قديم.
- [x] **Feature 2 (Brand-New Official REYZO Logo Everywhere):**
  - استبدال جميع أيقونات التطبيق (`mipmap-mdpi` حتى `mipmap-xxxhdpi` لـ `ic_launcher.png` و`ic_launcher_round.png`)، إضافة أيقونات أندرويد 8+ التكيفية (`mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml`, `ic_launcher_foreground_reyzo.png`, `ic_launcher_background_reyzo.xml`)، وتحديث `drawable-nodpi/reyzo_app_logo.png`، بانر التلفاز `tv_banner_reyzo.xml`، شاشة البداية `activity_splash.xml`، تسجيل الدخول `activity_login_royal.xml`، الهيدر `fragment_home.xml`، والأيقونة الكبيرة للإشعارات الخارجية في `ReyzoNotificationCenter.kt`.
- [x] **Feature 3 (Luxury Incoming Chat Bubbles in Watch Together Room):**
  - ترقية `ChatAdapter` في `WatchRoomAdapters.kt` و`wt_bg_chat_bubble_other.xml` و`wt_bg_chat_bubble_me.xml`: استبدال الفقاعة الداكنة البسيطة بـ 5 تدرجات سينمائية فخمة متناسقة ومستقرة لكل مشارك (Sapphire / Amethyst / Emerald / Ocean Cyan / Velvet Rose) مع حدود مضيئة، حلقة لونية حول الصورة الشخصية، ذيل فقاعة متكيف مع RTL/LTR، وتصميم ملكي ذهبي مع شارة `HOST` خاصة بصاحب الغرفة.
- [x] **Release Build & Publish (`REYZO v3.1.1`, `versionCode = 24`):** رفع `versionCode = 24` و`versionName = "3.1.1"`، بناء `./gradlew assembleRelease` بنجاح، التحقق من التوقيع والـ Manifest، ورفع `REYZO-v3.1.1.apk` على `apk-releases` + GitHub Release `v3.1.1`.

---

## REYZO v3.1.2 — Unified Host Chat Bubble, Instant Participant Leave & Dedupe, Responsive Auth & Clickable Support Links COMPLETED ✅
- **Branch:** `cleanup/restructure`
- **Current Version:** `v3.1.2` (`versionCode = 25`)
- **Admin Panel URL (Cloudflare Pages):** https://reyzo-admin.pages.dev
- **Unified Standalone API URL:** `https://reyzo-api.reyzo-app.workers.dev`
- **APK Size:** `10.3 MB` (`10,773,206` bytes — `GOOGLE_WEB_CLIENT_ID` & standalone `reyzo-api` URL verified baked in)
- **APK SHA-256:** `4e7cb5f4989de3af41ca7699f54f4e8ca0cd00d1450f4788017ce0347b89d867`
- **APK Signing SHA-1 (Debug Keystore):** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- **Direct APK Link (HTTP 200 — جاهز لـ `update_url`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/raw/v3.1.2/REYZO-v3.1.2.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v3.1.2
- [x] **Watch Room — Unified `HOST` Chat Bubble (`WatchRoomAdapters.kt`):**
  - توحيد تصميم رسائل صاحب الغرفة (`isHost == true`) بحيث تظهر بنفس التدرج الذهبي الفاخر واسم المرسل وشارة `HOST / Hôte` عند صاحب الغرفة نفسه وعند باقي المشاركين (مع بقاء محاذاة الرسالة في جهة «رسائلي» عند المرسل وتكيّف ذيل الفقاعة مع RTL/LTR).
- [x] **Watch Room — Instant Leave Removal & No Duplicate Leave Notices (`WatchRoomActivity.kt` & `WatchRoomSyncClient.kt`):**
  - إضافة `recentlyLeftPeers` و`lastLeftNoticeAt` (debounce 20s) مع إزالة العضو المغادر لحظياً من `participantsMap` وتحديث الدوائر والعداد فوراً، وتصفية أي نسخة قديمة من `applyServerSyncResult` حتى لا يعود العضو المغادر للظهور أبداً، وإيقاف سباق `onImmediateSyncRequested` عند `USER_LEFT`، وإرسال `LEAVE` تلقائياً عند خروج غير المضيف في `release()`.
- [x] **Auth — Responsive Login & Register + Clickable Support Links (`AuthUiHelper.kt`, `activity_login_royal.xml`, `activity_register_royal.xml`, `LoginActivity.kt`, `RegisterActivity.kt`):**
  - توحيد عرض البطاقتين (`Connexion` و`Créer un compte`) عبر `AuthUiHelper.applyResponsiveAuthLayout()` لجميع المقاسات (هاتف صغير/كبير، تابلت، وAndroid TV — بحد أقصى موحد `480dp` وتعديل تلقائي عند تدوير الشاشة `onConfigurationChanged`).
  - جعل `Se souvenir de moi` في سطر واحد بدون نزول كلمة `moi`، وفصل حقلي `Nom complet` و`Nom d'utilisateur` في سطرين كاملَي العرض في شاشة إنشاء الحساب.
  - إضافة نافذة الدعم التفاعلية (`AuthUiHelper.showSupportBottomSheet`) في كلتا الشاشتين مع روابط قابلة للنقر (`ClickableSpan` + بطاقات مباشرة) لتيليغرام (`@REYZO_Support` / `SessionManager.SUPPORT_URL`) والبريد الإلكتروني (`mailto:reyzonsupport@gmail.com`).
- [x] **Release Build & Publish (`REYZO v3.1.2`, `versionCode = 25`):** رفع `versionCode = 25` و`versionName = "3.1.2"`، بناء `./gradlew assembleRelease` بنجاح، ورفع `REYZO-v3.1.2.apk` على `apk-releases` + GitHub Release `v3.1.2`.

---

## REYZO v3.2.0 — New Official Ribbon Logo, Instant Live Friends Search, Localized Security Reset Emails & Redesigned Support/About Sheets COMPLETED ✅
- **Branch:** `cleanup/restructure`
- **Current Version:** `v3.2.0` (`versionCode = 26`)
- **Admin Panel URL (Cloudflare Pages):** https://reyzo-admin.pages.dev
- **Unified Standalone API URL:** `https://reyzo-api.reyzo-app.workers.dev` (`version: 3.2.0`, deployed live)
- **APK Size:** `10.0 MB` (`10,510,146` bytes — `GOOGLE_WEB_CLIENT_ID` & standalone `reyzo-api` URL verified baked in)
- **APK SHA-256:** `c3a437b89fe4bc2a24c15e0bc96344908a8ce71bc310be42a5360e37b7674238`
- **APK Signing SHA-1 (Debug Keystore):** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- **Direct APK Link (HTTP 200 — جاهز لـ `update_url`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/raw/v3.2.0/REYZO-v3.2.0.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v3.2.0
- [x] **New Official REYZO Logo Everywhere:**
  - استبدال جميع أيقونات التطبيق (`mipmap-mdpi..xxxhdpi` لـ `ic_launcher.png` و`ic_launcher_round.png`، أيقونات أندرويد 8+ التكيفية بخلفية `#000000`، `reyzo_app_logo.png` في شاشة البداية وتسجيل الدخول والهيدر وبانر التلفاز والإشعارات الخارجية) + استضافته على `GET /assets/reyzo-logo.png` في `reyzo-api` لقالب الإيميل (`reyzo-api/src/logo.js`).
- [x] **Redesigned Support Sheets (`AuthUiHelper.kt` & `ProfileSettingsActivity.kt`):**
  - نافذة الدعم في تسجيل الدخول وإنشاء الحساب: حذف السطور النصية المكررة، عنوان مترجم (`Besoin d'aide ?` / `Need help?` / `هل تحتاج مساعدة؟`) مع سطر فرعي (`Notre équipe vous répond sous 24 h`)، بطاقتان بأيقونات واضحة (Telegram + Email)، واستبدال زر الإغلاق الأحمر السفلي بأيقونة إغلاق علوية `✕`.
  - نافذة `Support & About` في الإعدادات (`ProfileSettingsActivity.kt`): نفس التصميم الموحد بأيقونة إغلاق علوية `✕` و4 بطاقات منظمة بأيقونات وسطر فرعي منفصل بدون التفاف نص (`Official Telegram Channel @reyzo_official`، `Support on Telegram @REYZO_Support`، `Email Support reyzonsupport@gmail.com`، `Check for Updates` باللون الزمردي) مع أسهم `↗`/`›` وتركيز D-Pad لـ Android TV.
- [x] **Password Reset Security Email (`reyzo-api/src/index.js` — Deployed Live):**
  - شعار REYZO الرسمي في أعلى الإيميل، اسم مرسل قصير `REYZO`، إزالة ترويسات `List-Unsubscribe` / `List-Unsubscribe-Post` (إيميل أمني)، إرسال الإيميل بنفس لغة التطبيق (`ar` / `fr` / `en`)، وتذييل بروابط الدعم (`@REYZO_Support` + `reyzonsupport@gmail.com`).
- [x] **Instant Live Friends Search (`reyzo-api/src/index.js`, `FriendsManager.kt`, `FriendsBottomSheet.kt`):**
  - إضافة `GET /api/friends/search?q=...` في `reyzo-api` للبحث الفوري في D1 (`LIMIT 10`) مع استبعاد المستخدم الحالي وإرجاع `id`, `name`, `username`, `avatar_url`, `avatar_base64`, `status` (`none` / `pending` / `friend`).
  - تطوير حقل الإضافة في `FriendsBottomSheet.kt` إلى بحث حي بـ `debounce 300ms` يعرض النتائج فوراً بالصورة والاسم و`@username` وزر حالة ذكي (`Add` / `Pending` / `Friends`) مع الإبقاء على زر الإضافة المباشرة.
- [x] **Deploy & Release (`REYZO v3.2.0`, `versionCode = 26`):** نشر `reyzo-api` v3.2.0 على Cloudflare Workers والتحقق الحي من كل المسارات، وبناء ونشر `REYZO-v3.2.0.apk` على `apk-releases` + GitHub Release `v3.2.0`.

---

## REYZO v3.2.1 — Iconic Sculpted R Logo, Netflix-Grade Cinematic Intro, Global Keyboard/IME Fix, Clean Home Header & Support & About Polish COMPLETED ✅
- **Branch:** `cleanup/restructure`
- **Current Version:** `v3.2.1` (`versionCode = 27`)
- **Admin Panel URL (Cloudflare Pages):** https://reyzo-admin.pages.dev
- **Unified Standalone API URL:** `https://reyzo-api.reyzo-app.workers.dev` (`version: 3.2.0`, updated `/assets/reyzo-logo.png` deployed live)
- **APK Size:** `10.0 MB` (`10,448,390` bytes — `GOOGLE_WEB_CLIENT_ID` & standalone `reyzo-api` URL verified baked in)
- **APK SHA-256:** `a47fbb2849605b6f5aa5f1348a3089538e575592b5d9c7c66a5c1a0459e1189c`
- **APK Signing SHA-1 (Debug Keystore):** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- **Direct APK Link (HTTP 200 — جاهز لـ `update_url`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/raw/v3.2.1/REYZO-v3.2.1.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v3.2.1
- [x] **New Iconic Sculpted Crimson `R` Logo Everywhere:**
  - استبدال الشعار الجديد في جميع الدقات (`mipmap-mdpi..xxxhdpi`، أيقونات أندرويد 8+ التكيفية `#000000`، `reyzo_app_logo.png` لشاشة البداية وتسجيل الدخول وبانر التلفاز والإشعارات) ونشره على `GET /assets/reyzo-logo.png` في `reyzo-api` لقالب الإيميل (`14.9 KB`, `HTTP 200`).
- [x] **Netflix-Grade Cinematic Launch Intro (`SplashActivity.kt` & `activity_splash.xml` & `AndroidManifest.xml`):**
  - تحويل `SplashActivity` إلى نقطة الدخول الرئيسية (`LAUNCHER` و`LEANBACK_LAUNCHER`) بدخلة سينمائية من 7 مراحل (إضاءة قرمزية متوهجة، دخول ثلاثي الأبعاد لشعار `R` مع حلقتَي نبض طاقة وبريق معدني مائل، ظهور حركي لـ `REYZO` بتضييق تباعد الأحرف، خط ليزر أحمر متمدد، وانتقال ناعم إلى `MainActivity` أو `LoginActivity` مع تهيئة الكاش بالخلفية).
- [x] **Home Header & Support & About Polish (`fragment_home.xml`, `ProfileSettingsActivity.kt`, `AuthUiHelper.kt`):**
  - حذف أيقونة الشعار الصغيرة على يسار `REYZO ▶ TV` في الهيدر الرئيسي وضبط التوازن والهوامش مع زر البحث عبر الهواتف والتابلت والتلفاز.
  - حذف زر الإغلاق `✕` من نافذة `Support & About` في الإعدادات مع إبقاء البطاقات الأربع كما هي تماماً.
- [x] **Global Keyboard / IME Overlap Fix (`KeyboardInsetsHelper.kt`, `AndroidManifest.xml`, `MainActivity.kt`, `WatchRoomActivity.kt`, `LoginActivity.kt`, `RegisterActivity.kt`, `ProfileSettingsActivity.kt`, `FriendsBottomSheet.kt`, `WatchRoomDialogs.kt`, `AppSectionsFragments.kt`):**
  - إنشاء `KeyboardInsetsHelper` لإدارة `WindowInsetsCompat.Type.ime()` بدون Double-Padding وتفعيل `windowSoftInputMode="adjustResize"` على جميع شاشات الإدخال (`MainActivity`, `WatchRoomActivity`, `LoginActivity`, `RegisterActivity`, `ProfileSettingsActivity`).
  - في `WatchRoomActivity`: تقليص المساحة العلوية مؤقتاً عند فتح الكيبورد عمودياً وإخفاء شريط التنقل السفلي في `MainActivity` مع تمرير آخر الرسائل ليبقى مربع الكتابة `Write a message...` وزر الإرسال ظاهرين 100% فوق الكيبورد، وتعميم الحل على جميع الـ `BottomSheetDialog` ونافذة البحث.
- [x] **Release Build & Publish (`REYZO v3.2.1`, `versionCode = 27`):** رفع `versionCode = 27` و`versionName = "3.2.1"`، بناء `./gradlew assembleRelease` بنجاح، التحقق من `aapt2 dump badging` وتوقيع الـ APK، ورفع `REYZO-v3.2.1.apk` على `apk-releases` + GitHub Release `v3.2.1`.

---

## REYZO v3.2.2 + Admin Panel v3.3 + `reyzo-api` v3.3.0 — Full 13-Point Admin Control Center & WatchRoom IME Root-Cause Fix COMPLETED ✅
- **Branch:** `cleanup/restructure`
- **Current App Version:** `v3.2.2` (`versionCode = 28`)
- **Admin Panel URL (Cloudflare Pages — Deployed Live):** https://reyzo-admin.pages.dev
- **Unified Standalone API URL (Deployed Live):** `https://reyzo-api.reyzo-app.workers.dev` (`version: 3.3.0`, Zero-KV D1 + Durable Objects)
- **APK Size:** `10.0 MB` (`10,455,350` bytes)
- **APK SHA-256:** `25602ea352ad3fa07333eddae13fcba7a556b13598767aed754e00c75c83cae2`
- **APK Signing SHA-1:** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- **Direct APK Link (HTTP 200 — جاهز لـ `update_url`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/raw/v3.2.2/REYZO-v3.2.2.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v3.2.2
- [x] **Admin Panel v3.3 & `reyzo-api` v3.3.0 (All 13 Features Live):**
  1. **Brand Identity & Mobile Card Tables:** شعار `R` القرمزي (`/assets/reyzo-logo.png`) في Favicon وشاشة الدخول والشريط الجانبي، وتحويل الجداول إلى بطاقات مرتبة تلقائياً على شاشات الهاتف (`< 720px`).
  2. **GitHub Releases Sync & APK Tester:** زر **جلب آخر إصدار من GitHub** (`/api/admin/tools/latest-github-release`) + زر **فحص الرابط (Test APK)** (`/api/admin/tools/test-url`) مع تحديث الافتراضي إلى `3.2.2`.
  3. **Dashboard Analytics & Quick Toggles:** رسم بياني لآخر 14 يوماً للمستخدمين الجدد، توزيع المصادقة والغرف، وأزرار تحكم سريعة مباشرة لوضع الصيانة والتحديث الإجباري.
  4. **Users Upgrades:** نافذة تفاصيل المستخدم (`GET /api/admin/users/:id` مع الصورة وعدد الأصدقاء وسجل العمليات)، زر إشعار مباشر، وتصدير **CSV / JSON** (`/api/admin/users/export`).
  5. **Content Manager & Stream Health Test:** فحص البث الحي (`Test Stream`) لكل قناة، فلترة سريعة، وتصدير الكتالوج JSON (`/api/admin/catalog/export`).
  6. **Live Watch Rooms Controls (Zero-KV عبر `RoomHubDO`):** عرض الحاضرين، إرسال رسالة نظام من الإدارة (`ADMIN_BROADCAST`)، كتم الصوت للجميع (`MUTE_ALL`)، وطرد مستخدم (`USER_KICKED`) بدون أي استهلاك KV.
  7. **Notification Templates & Live Phone Preview:** 4 قوالب جاهزة بضغطة زر ومعاينة حية على هاتف باللغات الثلاث (AR / EN / FR).
  8. **Cloudflare Daily Usage Monitor:** بطاقة مراقبة استهلاك Workers / D1 وتأكيد `0% KV` (Zero-KV) مع تنبيه واضح عند تجاوز `70%`.
  9. **Remote Config Fields:** حقول `@reyzo_official`، `@REYZO_Support`، بريد الدعم `support_email`، ومفتاح + نص شريط الإعلان العلوي الاختياري داخل التطبيق (`HomeFragment`).
  10. **Release History & Quick Rollback:** حفظ آخر 5 إصدارات تلقائياً مع زر رجوع سريع (`/api/admin/releases/rollback`).
  11. **Multilingual Update Changelog (AR / FR / EN):** 3 خانات لملاحظات التحديث تُعرض تلقائياً داخل نافذة التحديث في التطبيق (`MainActivity` و`InAppUpdater`) بلغة المستخدم.
  12. **Smart Import Auto-Cleaning (JSON & M3U):** حذف الفواصل الديكورية (`---`, `⭐⭐`, `◉◉`, `••`)، حذف شعارات `data:image/base64` والروابط الناقصة، ومنع التكرار تلقائياً مع تقرير تنظيف فوري.
  13. **Security & Audit Log:** إخفاء بيانات دخول Xtream (Write-only)، تنقية الأسرار من سجلات العمليات تلقائياً، وتوثيق كل الإجراءات الحساسة في `audit_logs`.
- [x] **WatchRoom Portrait Keyboard (IME) Root-Cause Fix (`KeyboardInsetsHelper.kt`, `WatchRoomActivity.kt`, `activity_watch_room.xml`):**
  - اعتماد رصد مزدوج للكيبورد (`WindowInsetsCompat.Type.ime()` + `OnGlobalLayoutListener` عبر `getWindowVisibleDisplayFrame`) على الحاوية الجذرية الظاهرة دائماً `rootWatchTogether` بدلاً من الحاوية المخفية عند البداية.
  - عند فتح الكيبورد في الوضع العمودي: إخفاء `participantsScrollRow` و`roomInfoRow` (وشريط الإيموجي إن كان مفتوحاً)، وتقليص ارتفاع مشغّل الفيديو ديناميكياً حسب الارتفاع المرئي الفعلي فوق الكيبورد لضمان `minHeight >= 176dp` للدردشة وبقاء `chatComposerBar` (حقل `Write a message...` + زر الإرسال) ظاهراً 100% فوق لوحة المفاتيح مع عودة سلسة عند إغلاق الكيبورد.

---

## REYZO v3.3.0 — Merged Ultra-Fast Player, FHD Auto-Upgrade, Pro Subtitle Engine, Live TV Redesign, Full Favorites & Offline Movie Downloader COMPLETED ✅
- **Branch:** `cleanup/restructure`
- **Current App Version:** `v3.3.0` (`versionCode = 29`)
- **Admin Panel URL (Cloudflare Pages):** https://reyzo-admin.pages.dev
- **Unified Standalone API URL:** `https://reyzo-api.reyzo-app.workers.dev` (`version: 3.3.0`, Zero-KV D1 + Durable Objects)
- **APK Size:** `10.1 MB` (`10,595,608` bytes, `isMinifyEnabled = false`)
- **APK SHA-256:** `aa265b11515fdd9dd7302e2e6be14be83a2455d443b784038bd5c7219fb1664e`
- **APK Signing SHA-1 (Official Signed Original Key — Verified):** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- **Direct APK Link (HTTP 200 — جاهز لـ `update_url`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/raw/v3.3.0/REYZO-v3.3.0.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v3.3.0
- **Zero-Loss Merge Guarantee:** تم دمج كل تطويرات `v3.2.2` (الشعار المنحوت الجديد، الدخلة السينمائية، `reyzo-api` المستقل، `SmartCacheManager`، `InAppUpdater`، `ReyzoNotificationCenter`، `KeyboardInsetsHelper`، `PlayerReconnectOverlay`، `DeviceDisplayUtils` لـ Android TV / D-Pad والتابلت، نوافذ الدعم، شريط الإعلان، وتحديثات لوحة التحكم) مع كامل ترقيات المشغل والترجمة والبث المباشر والمفضلة والتحميل بدون أي خسارة من الطرفين.
- [x] **1. Sub-Second Movie Startup & Smart FHD Auto-Upgrade (`PrimePlayerEngine.kt`, `PrimeVodExtractor.kt`, `ContentDetailActivity.kt`, `MovieInlinePlayerController.kt`):**
  - كاش محلي مشترك `SimpleCache` بحجم `120MB` (`media3-database`) + عميل `OkHttp` موسّع (`64/16`) + `DefaultLoadControl` بإقلاع في `250ms` + تقدير سرعة أولي `6.5 Mbps` لبدء الفيديو فوراً بجودة `1080p/720p` بدلاً من `SD` + الحفاظ على الشاشة عبر `PlayerView.keepScreenOn` (بدون `setWakeMode`) مع الإبقاء على إعادة الاتصال التلقائي المتدرجة (`3 محاولات` + `PlayerReconnectOverlay`).
  - تسخين مسبق `prefetchForVod` عند النقر من كل شاشات التطبيق + سباق `t=0ms` متوازٍ مع احترام `OttRepository.isVodHidden` و`AppConfig.REYZO_API_URL` (`reyzo-api`) + إصلاح خلل استحواذ السيرفرات المعطلة على روابط `vidlink.pro` + ترقية صامتة في الخلفية من `SD` إلى `FHD/HD` دون إشعار المستخدم بانقطاع (`seamlesslyUpgradeSource`).
  - إصلاح `headlessSnifferWebView` (`360x200dp INVISIBLE`) مع حظر `.ts/.m4s` وحقن `HTMLMediaElement.src` + دعم كامل لمفاتيح ريموت Android TV (`onKeyDown` + `attachTvFocusEffect`) وإيماءات اللمس (القفز التراكمي بالنقر المزدوج، السحب الأفقي للتقديم/التأخير، اختيار المسار الصوتي، وزر الحلقة التالية).
- [x] **2. Pro Multi-Source Subtitle Engine (`SubtitleEngine.kt`, `OttRepository.kt`, `dialog_subtitles_sheet.xml`, `WatchRoomSubtitleManager.kt`):**
  - جلب متوازٍ من `reyzo-api/api/v2/subtitles` + Wyzie + Stremio OpenSubtitles v3 + استخراج تلقائي لترجمات HLS المدمجة (`#EXT-X-MEDIA:TYPE=SUBTITLES`)، فك ضغط GZIP/ZIP، كشف تلقائي لترميز العربية (`UTF-8`/`UTF-16`/`Windows-1256`)، دعم SRT/VTT/ASS، بحث ثنائي `O(log N)` مع تنسيق RTL BiDi (`\u200F`)، ومعاينة حية للون/حجم/خلفية ومزامنة `±0.1s`.
- [x] **3. Complete Live TV Redesign & Fast Zapping (`LiveTvFragment.kt`, `LiveTvAdapters.kt`, `LiveTvPlayerEngine.kt`, `fragment_live_tv.xml`, `item_channel*.xml`, `item_category.xml`):**
  - واجهة Live TV احترافية مع مشغّل متكيف للهواتف والتابلت والتلفاز (`DeviceDisplayUtils.adaptivePlayerHeightPx`)، إقلاع سريع `400ms` و`5 Mbps` مع HLS Chunkless + DASH + `PlayerReconnectOverlay`، درج قنوات سريع في ملء الشاشة، قفل شاشة حقيقي، إيماءات السطوع والصوت، شريط "يُعرض الآن"، بحث شامل فوري، تبويبات (الكل / المفضلة / الأخيرة)، تبديل القائمة/الشبكة المرنة (`matchGridSpanCount`)، وتأثير تركيز D-Pad كامل لأجهزة Android TV.
- [x] **4. Persistent Favorites & Built-In Offline Movie Downloader (`MovieDownloadManager.kt`, `SessionManager.kt`, `AppSectionsFragments.kt`, `fragment_home.xml`, `ProfileSettingsActivity.kt`, `fragment_profile_settings.xml`, `ProfileFragment.kt`):**
  - إصلاح حفظ المفضلة بـ CSV + JSON كامل (`favorite_vod_items_v2_json`) مع صف «مفضلتي» الحي في الرئيسية، شريحة `♥ المفضلة` في الأفلام والمسلسلات، ونوافذ المفضلة والسجل التفاعلية في البروفايل (مع الإبقاء على هيدر الرئيسية النظيف وشريط الإعلان وتصميم الإعدادات ذي الـ 5 أقسام بالكامل).
  - محرّك تحميل داخلي حقيقي للأفلام والحلقات يدعم الروابط المباشرة وHLS `.m3u8` متعددة الجودات (4 عمال متوازين + `#EXT-X-MAP` + فك تشفير AES-128)، الحفظ في `Downloads/REYZO`، شريط تقدم وإشعار آمن، ومدير التحميلات في البروفايل مع التشغيل بدون إنترنت (`Play Offline`).
- [x] **5. 3-Language i18n (`AR / FR / EN`) & Build Verification:**
  - دمج `46` مفتاح ترجمة جديد مع `432` مفتاحاً موجوداً (`478` مفتاحاً مطابقاً في اللغات الثلاث بدون أي تضارب)، والتحقق من `assembleRelease` (`BUILD SUCCESSFUL`) و`apksigner verify` و`aapt2 dump badging`.

---

## REYZO v3.3.1 — Home Hero Banner Redesign, Dynamic Brand-Themed Streaming Platforms Hub, Anti-Freeze Dedicated Live TV Player & WOW Left-Categories Live TV UI COMPLETED ✅
- **Branch:** `cleanup/restructure`
- **Current App Version:** `v3.3.1` (`versionCode = 30`)
- **Admin Panel URL (Cloudflare Pages):** https://reyzo-admin.pages.dev
- **Unified Standalone API URL:** `https://reyzo-api.reyzo-app.workers.dev` (`version: 3.3.0`, Zero-KV D1 + Durable Objects)
- **APK Signing SHA-1 (Official Signed Original Key via GitHub Actions):** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- **Direct APK Link (Official Signed GitHub Release — جاهز لـ `update_url`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.3.1/REYZO-v3.3.1.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v3.3.1
- [x] **1. Home Hero Banner Redesign (`fragment_home.xml`, `item_hero_banner.xml`, `bg_hero_play_badge_red.xml`, `bg_btn_watch_now_crimson.xml`, `bg_btn_hero_fav_dark.xml`, `AppSectionsFragments.kt`):**
  - شارة تشغيل قرمزية في هيدر `REYZO ▶ TV`، كاروسيل Hero طويل بزوايا `20dp` وشارتي التقييم (أعلى اليسار) والسنة (أعلى اليمين) وعنوان عريض أبيض أسفل البطاقة بمحاذاة البداية، مع زر `▶ Watch Now` القرمزي وزر المفضلة الداكن المحدّد أسفل الكاروسيل.
- [x] **2. Dynamic Brand-Themed Streaming Platforms Hub (`StreamingPlatformHub.kt`, `OttRepository.kt`, `fragment_home.xml`, `AppSectionsFragments.kt`):**
  - صف دائري تفاعلي لـ 9 منصات عالمية أسفل أزرار الـ Hero مباشرة (**NETFLIX**، **HBO Max**، **Disney+**، **Prime Video**، **Apple TV+**، **Paramount+**، **Hulu**، **SHAHID**، **Crunchyroll**) مع شعارات Vector/Canvas فائقة الدقة ودعم D-Pad لـ Android TV.
  - عند الدخول لأي منصة تُفتح شاشة كاملة تتلوّن ديناميكياً بهوية ولون المنصة الحقيقي (أحمر Netflix، بنفسجي HBO، سماوي Disney+، أزرق Prime، أخضر Hulu/Shahid، برتقالي Crunchyroll...) مع بحث مخصّص داخل المنصة، تبويبي `Series` / `Movies` متساويين، وشبكة بوسترات متجاوبة (`3` أعمدة على الهاتف وأكثر على التابلت/التلفاز) تجلب أعمال المنصة حصرياً من TMDB (`with_networks` + `with_type=4|2` للمسلسلات، `with_watch_providers` + `flatrate` للأفلام مع استبعاد برامج الحوار والأخبار والتحقق عند البحث).
- [x] **3. Dedicated Anti-Freeze Live TV Player Engine (`LiveTvPlayerEngine.kt`):**
  - إعادة بناء جذرية لمحرك البث المباشر المستقل للقضاء على التجمّد والبلوكاج في بث `.ts` و`.m3u8`: عميل `OkHttp` مخصّص بـ `HTTP/1.1` + `ConnectionPool(0)` وترويسة `Connection: close` لإغلاق مقابس `.ts` فوراً عند تبديل القناة بدون تعليق.
  - إزالة `FLAG_ALLOW_NON_IDR_KEYFRAMES` وتفعيل `TsExtractor.MODE_SINGLE_PMT` و`setTsExtractorTimestampSearchBytes(600 * 188)` و`setAllowChunklessPreparation(false)` و`DefaultRenderersFactory.setEnableDecoderFallback(true)` و`C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF` مع تحكم سرعة لطيف (`0.99f..1.01f`).
  - ضبط Buffer متوازن لبث IPTV الحقيقي (`10s..36s`, `playback=1.4s`, `rebuffer=3.0s`) + عداد تسلسل `playSeq` لعزل تقليب القنوات السريع + إعادة إنشاء نظيفة لـ `ExoPlayer` عند أخطاء MediaCodec + **مراقب تجمّد تلقائي (`Freeze Watchdog`)** يكتشف توقف الإطارات الصامت بعد `8.5s` ويعيد الاتصال أو يبدّل للسيرفر الاحتياطي تلقائياً.
- [x] **4. WOW Live TV UI & Left Vertical Panel-Ordered Categories (`fragment_live_tv.xml`, `LiveTvFragment.kt`, `LiveTvAdapters.kt`, `item_category.xml`, `item_channel.xml`, `live_bg_*.xml`):**
  - خلفية سينمائية فاخرة بتوهج قرمزي/أزرق عميق (`createLiveTvLuxuryBackdrop` + `live_bg_page_ambient.xml`) وإطار زجاجي `16dp` أنيق لمشغّل `TextureView` (يتمدد بسلاسة لملء الشاشة الكامل عند التكبير) مع زر إعادة تحميل سريع `↻` في شريط «يُعرض الآن».
  - عمود باقات عمودي على اليسار (`leftCategoriesRail`, `layoutDirection="ltr"`) يعرض الأقسام واحداً فوق الآخر بنفس ترتيب لوحة التحكم بالضبط، حيث يتلوّن القسم المختار باللون **الأحمر** والباقي بتصميم زجاجي داكن نظيف، وتظهر قنوات القسم المختار مباشرة على اليمين مع دعم D-Pad كامل (`nextFocusLeft`/`nextFocusRight`).
- [x] **5. 3-Language i18n (`AR / FR / EN`) & Automated Official Signed Release (`483` keys):**
  - إضافة `5` مفاتيح ترجمة جديدة في اللغات الثلاث (`483` مفتاحاً مطابقاً)، التحقق من البناء المحلي (`BUILD SUCCESSFUL`, `versionCode = 30`, `versionName = 3.3.1`)، وإطلاق التوقيع الرسمي التلقائي عبر GitHub Actions (`v3.3.1`).

---

## REYZO v3.3.2 — Dedicated Native LibVLC IPTV Live Player, Pure OLED Black Live TV Split-Screen, Official TMDB Platform Logos, Full-Screen StreamingPlatformActivity & Smooth 3D Tilted Home Carousel COMPLETED ✅
- **Branch:** `cleanup/restructure`
- **Current App Version:** `v3.3.2` (`versionCode = 31`)
- **Admin Panel URL (Cloudflare Pages):** https://reyzo-admin.pages.dev
- **Unified Standalone API URL:** `https://reyzo-api.reyzo-app.workers.dev`
- **APK Signing SHA-1 (Official Signed Original Key via GitHub Actions):** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- **Direct APK Link (Official Signed GitHub Release — جاهز لـ `update_url`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.3.2/REYZO-v3.3.2.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v3.3.2
- [x] **1. Dedicated Native LibVLC IPTV Live TV Player (`LiveTvPlayerEngine.kt`, `app/build.gradle.kts`, `fragment_live_tv.xml`, `LiveTvFragment.kt`):**
  - استبدال محرّك البث المباشر بمحرك **`org.videolan.android:libvlc-all:3.6.5` (VLC + FFmpeg)** المستقل 100% خصيصاً لقنوات البث المباشر (`.ts` / `.m3u8` / `.mpd` / `4K HEVC` / `Interlaced H.264 50fps`) عبر **`VLCVideoLayout` (`SurfaceView`)** للقضاء التام على تجمّد الصورة بعد 3 ثوانٍ وتداخل الإطارات مع استمرار الصوت.
  - ضبط خيارات IPTV الاحترافية (`--network-caching=1500`, `--live-caching=1500`, `--http-reconnect`, `--clock-jitter=0`, `--clock-synchro=0`, `--deinterlace=-1`, `--deinterlace-mode=yadif`, `--drop-late-frames`, `--skip-frames`)، فك تشفير هجين (`HW+ Auto` مع تحويل تلقائي لـ `FFmpeg SW` عند أي خلل + زر تبديل يدوي داخل نافذة السيرفرات)، وإغلاق غير حاجز للمقابس القديمة بالخلفية عند تقليب القنوات.
  - حصر المكتبات الأصلية في `arm64-v8a` و`armeabi-v7a` مع تفعيل `jniLibs.useLegacyPackaging = true` لتقليص حجم الـ APK بأكثر من 50%.
- [x] **2. Pure OLED Black Live TV Split-Screen & Brand Logos (`fragment_live_tv.xml`, `LiveTvAdapters.kt`, `LiveBrandLogoResolver.kt`, `item_category.xml`, `item_channel.xml`, `item_channel_grid.xml`, `live_bg_*.xml`):**
  - إزالة اللون الرمادي بالكامل واعتماد الأسود الخالص `#000000`، وتقسيم الشاشة بنظافة (`43%` باقات يساراً | خط فاصل `1dp` | `57%` قنوات يميناً) مع رأس `● LIVE TV [count]`، إبراز القسم النشط باللون الأحمر وشريط جانبي أحمر، وإضافة [`LiveBrandLogoResolver.kt`](app/src/main/java/com/primeott/app/presentation/livetv/LiveBrandLogoResolver.kt) لتوليد شعارات باقات وقنوات مميزة وواضحة تلقائياً عند فراغ شعار البانل.
- [x] **3. Official TMDB Platform Logos & True Full-Screen `StreamingPlatformActivity` (`StreamingPlatformHub.kt`, `activity_streaming_platform.xml`, `AndroidManifest.xml`, `res/drawable-nodpi/ic_platform_*.png`):**
  - استبدال الرسم اليدوي بـ 9 شعارات أصلية رسمية مجمّعة من TMDB (`NETFLIX`, `HBO Max`, `Disney+`, `Prime Video`, `Apple TV+`, `Paramount+`, `Hulu`, `SHAHID`, `Crunchyroll`).
  - تحويل شاشة المنصة من `Dialog` إلى **`StreamingPlatformActivity`** حقيقية Edge-to-Edge بملء الشاشة الكامل على جميع الهواتف والتابلت وAndroid TV، مع خلفية سوداء تتلاشى من لون المنصة في الأعلى، شارة تقييم بنجمة ذهبية `★`، وشبكة بوسترات متناسقة بنسبة `2:3` مضبوطة ديناميكياً حسب عرض الشاشة.
- [x] **4. Home Hero Carousel 3D Tilt & Original Buttons Restored (`fragment_home.xml`, `AppSectionsFragments.kt`):**
  - استرجاع أزرار `Watch Now` البيضاء الفاخرة وزر المفضلة الزجاجي الأصلي كما طلب المالك، مع إعادة التأثير الثلاثي الأبعاد المائل للبطاقتين اليمنى واليسرى في بانر الرئيسية (`rotation` + `rotationY` + `translationY`) ومنع `ScrollView` من سرقة السحب الأفقي لتجربة سحب ناعمة جداً بإصبع واحد.

---

## REYZO v3.3.3 — WatchRoom Movie-Player Overlay, Cleaned Room Options, Live TV Landscape Fix & Admin Panel v3.4 Polish COMPLETED ✅
- **Branch:** `cleanup/restructure`
- **Current App Version:** `v3.3.3` (`versionCode = 32`)
- **Admin Panel URL (Production Cloudflare Pages):** https://reyzo-admin.pages.dev
- **Unified Standalone API URL (Cloudflare Workers):** `https://reyzo-api.reyzo-app.workers.dev`
- **APK Signing SHA-1 (Official Signed Original Key via GitHub Actions):** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- **Direct APK Link (Official Signed GitHub Release — جاهز لـ `update_url`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.3.3/REYZO-v3.3.3.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v3.3.3
- [x] **1. Unified Movie-Player Top Overlay in WatchRoom (`WatchRoomPlayerUI.kt`, `WatchRoomActivity.kt`, `WatchRoomsFragment.kt`, `AndroidManifest.xml`):**
  - اعتماد نفس تصميم وشريط التحكم العلوي الموجود في مشغّل الأفلام (`MovieInlinePlayerController`) داخل غرفة المشاهدة الجماعية: عنوان الفيلم على اليسار + الأزرار الزجاجية الأربعة على اليمين (**السيرفر** بأيقونة السيرفرات، **الجودة** بشارة `4K/FHD/HD/SD`، **الترجمة `CC`**، و**صورة داخل صورة `PiP`** حقيقي مع تفعيل `supportsPictureInPicture="true"` على `WatchRoomActivity` و`MainActivity`).
  - الإبقاء على أزرار الوسط (`-15s` / `Play-Pause` / `+15s`) وشريط التقدم وزر ملء الشاشة مع دعم كامل لتركيز ريموت Android TV (`DeviceDisplayUtils.attachTvFocusEffect`) والحفاظ الكامل على إصلاح لوحة المفاتيح (`KeyboardInsetsHelper`).
- [x] **2. Cleaned `Options du salon` BottomSheet (`WatchRoomDialogs.kt`, `WatchRoomActivity.kt`):**
  - حذف الأزرار الأربعة المكررة (`Serveur`, `Qualité`, `Sous-titres`, `Image dans l'image / PiP`) من نافذة خيارات الغرفة بعد نقلها لشريط المشغّل العلوي.
  - تنسيق الخيارات الخمسة الخاصة بالغرفة فقط (**Son**, **Synchroniser**, **Changer le film**, **Partager**, **Paramètres**) في صفّين متوازنين (`3 + 2`) مع زر **Quitter le salon** ودعم D-Pad كامل باللغات الثلاث (AR / FR / EN).
- [x] **3. Hide Bottom Navigation Bar in Live TV Landscape & Fullscreen (`LiveTvFragment.kt`, `MainActivity.kt`):**
  - إصلاح السبب الجذري لظهور شريط التنقل السفلي فوق مشغّل القنوات المباشرة في الوضع الأفقي: تحديث `MainActivity.ensureBottomNavState()` لاحترام حالة `LiveTvFragment.isFullscreenOrLandscape()` عند أي حدث Insets أو دوران، مع تدوير سلس تلقائي لإخفاء الشريط السفلي بالكامل (`View.GONE`) في الوضع الأفقي وإعادته (`View.VISIBLE`) عند العودة للوضع العمودي.
- [x] **4. Admin Panel v3.4 Reorganization & Rate-Limit-Free GitHub Release Sync (`reyzo-api/src/admin.js`, `reyzo-admin/index.html`, `app.js`, `styles.css`, `i18n.js`, `_headers`):**
  - **إصلاح جذري لزر «جلب آخر إصدار من GitHub»:** استبدال الاعتماد الحصري على `api.github.com` (الذي كان يضرب حد 403 Rate Limit على IPs Cloudflare Workers المشتركة) بجلب مباشر بلا حدود عبر `/releases/latest` + `/releases/expanded_assets/<tag>` + قراءة `versionCode` و`versionName` الحقيقيين مباشرة من `app/build.gradle.kts` مع فحص تلقائي فوري لصحة رابط الـ APK (`HTTP 200` + الحجم بالميغابايت).
  - **إعادة تقسيم وتنسيق لوحة التحكم:** تقسيم **إعدادات التطبيق** إلى **4 تبويبات منظّمة** (**التحديث والإصدارات**، **الصيانة والإعلانات والبانر**، **الميزات والدعم والتواصل**، **خادم البث Xtream**) مع شريط حفظ سفلي عائم (`sticky`), تقسيم لوحة الإحصائيات إلى 3 نطاقات واضحة مع لمسات لونية لكل بطاقة KPI، دعم كامل للغات الثلاث (AR / EN / FR)، والنشر المباشر على الإنتاج (`https://reyzo-admin.pages.dev`).

---

## REYZO v3.3.4 — Cloudflare Live Usage Monitor, Bulk IPTV Server Swap & Live TV Player Polish COMPLETED ✅
- **Branch:** `cleanup/restructure`
- **Current App Version:** `v3.3.4` (`versionCode = 33`)
- **Admin Panel URL (Production):** https://reyzo-admin.pages.dev
- **API URL (Cloudflare Workers):** `https://reyzo-api.reyzo-app.workers.dev`
- **APK Signing SHA-1 (Official Signed Original Key via GitHub Actions):** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- **Direct APK Link (Official Signed GitHub Release — جاهز لـ `update_url`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.3.4/REYZO-v3.3.4.apk
- **GitHub Release:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/tag/v3.3.4
- [x] **1. Real Cloudflare Daily Usage Monitor (`reyzo-api/src/admin.js`, `reyzo-api/src/index.js`, `reyzo-admin/app.js`, `index.html`, `styles.css`):**
  - ربط `reyzo-api` مباشرة مع **Cloudflare GraphQL Analytics API** (`workersInvocationsAdaptive` + `d1AnalyticsAdaptiveGroups`) عبر أسرار Worker المشفّرة (`CF_ACCOUNT_ID` و`CF_API_TOKEN`) مع كاش `25s` لجلب الطلبات الحقيقية اليومية لـ Workers وقراءات/كتابات D1، بالتوازي مع عدّاد يومي دائم محفوظ في جدول D1 (`daily_usage_metrics`) وتخزين `RoomHubDO` (مع إبقاء **Workers KV** على `0%` — Zero-KV).
  - إصلاح اتجاه الأرقام في الواجهة العربية RTL (`dir="ltr"` + `.mono-ltr` + `toLocaleString("en-US")`) لتظهر بدقة (`313 / 100,000 req` و`482 rows • 26,613 reads • 10 writes`) بدون انقلاب.
- [x] **2. Live TV Recovery Tools in Admin Panel (`reyzo-api/src/content.js`, `reyzo-admin/content-ui.js`, `api.js`, `index.html`, `i18n.js`):**
  - تنظيم شريط أدوات إدارة المحتوى في بطاقة أدوات واضحة وإضافة أداة **«استبدال خادم البث للكل» (`POST /api/admin/channels/bulk-replace-server` + `GET /api/admin/channels/hosts`)** لتبديل خادم IPTV/خط Xtream المتوقف عبر كل القنوات بضغطة واحدة.
  - التشخيص المؤكّد لتوقف القنوات الحالية: الخادم الموجود في روابط D1 (`alfaiptv.live:8080`) متوقف بالكامل (`Connection timed out` على كل المنافذ) واشتراك `kwick.cc:8080` منتهي الصلاحية (`Expired`).
- [x] **3. Live TV Player & Reconnect Overlay Polish (`PlayerReconnectOverlay.kt`, `LiveTvFragment.kt`, `LiveTvPlayerEngine.kt`):**
  - إصلاح انضغاط بطاقة إعادة الاتصال (`Con / Reco`) بتحديد `minimumWidth = 236dp` ومنع تداخل `liveBufferingCard` خلفها، وإزالة تكرار شارة الجودة (`4K • 4K` ← `4K`).
  - تمرير `--http-user-agent=IPTVSmartersPlayer` و`--http-forward-cookies` على مستوى `LibVLC` العام مع تبديل تلقائي بين `.ts` و`.m3u8` عند إعادة المحاولة الثانية.

---

## REYZO v3.3.5 (`versionCode = 34`) — Luxury OLED Watch Together Lobby Redesign ✅
- **Date:** 2026-12-26
- **Branch:** `cleanup/restructure`
- **APK Release:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.3.5/REYZO-v3.3.5.apk` (موقّع رسمياً بالمفتاح الأصلي عبر GitHub Actions `SHA-1: 7E:A8:94:...`)
- [x] **1. توحيد هوية OLED السوداء السينمائية (`wt_bg_screen.xml`, `wt_bg_glass_card.xml`, `wt_bg_lobby_hero_card.xml`):**
  - تحويل خلفية واجهة `Regarder ensemble` إلى أسود OLED خالص (`#000000`) مع توهج قرمزي علوي خفيف يطابق الشاشة الرئيسية و`Live TV`.
- [x] **2. شريط الأصدقاء المتصلين (Stories-Style Strip) + النبض الحي في الهيدر (`WatchLobbyManager.kt`, `activity_watch_room.xml`):**
  - عرض دوائر الأصدقاء المتصلين الآن (حلقة خضراء متوهجة للمتصلين، وحلقة قرمزية مع `▶` للانضمام بنقرة واحدة لصديق داخل غرفة) + دائرة `+ أصدقاء` مع شارة عداد الطلبات والدعوات المعلقة + نبض أخضر حي في الهيدر (`X متصل • Y غرفة نشطة`).
- [x] **3. بطاقة VIP Cinema Hero المزدوجة + صف «اقتراحات للسهرة» بنقرة واحدة (`QuickPartyPicksAdapter`):**
  - استبدال الصندوق الفارغ القديم ببطاقة Hero فاخرة بزرّي إطلاق سريعين (**`🎬 فيلم / مسلسل`** يفتح منتقي الأفلام فوراً، و**`📺 بث مباشر`** يفتح تبويب القنوات فوراً) + زر ثانوي للانضمام بالرمز.
  - إضافة صف أفقي لأشهر أفلام TMDB مع تقييم `★` وزر **`▶ Party`** ينشئ غرفة سهرة ويبدأ تشغيل الفيلم فوراً بنقرة واحدة.
- [x] **4. ترقية بطاقات الغرف النشطة + الرصد الذكي للحافظة + نافذة OTP من 6 خانات (`ActiveRoomsAdapter`, `WatchRoomDialogs.kt`):**
  - بطاقات الغرف النشطة تعرض خلفية بوستر الفيلم/القناة مع تدرج سينمائي داكن، شارة `● LIVE`، نوع المحتوى، رمز الغرفة، صورة المضيف، وعداد الحاضرين.
  - إزالة الشريط السفلي المزدحم فوق شريط التنقل العائم واستبداله بنافذة سفلية عصرية بـ **6 خانات OTP** + زر **«لصق الرمز»** + شريط ذكي يظهر تلقائياً عند وجود رمز غرفة (`#XXXXXX` أو رابط دعوة) في الحافظة.
  - مطابقة 100% للغات الثلاث (`AR` / `FR` / `EN` — 502 مفتاح ترجمة) مع دعم كامل لتنقل الريموت (Android TV D-Pad) والحفاظ على إصلاح لوحة المفاتيح (`KeyboardInsetsHelper`).

---

## REYZO v3.3.6 (`versionCode = 35`) — Watch Together 10/10 Polish & In-Room Add Friend ✅
- **Date:** 2026-12-26
- **Branch:** `cleanup/restructure`
- **APK Release:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.3.6/REYZO-v3.3.6.apk` (موقّع رسمياً بالمفتاح الأصلي عبر GitHub Actions `SHA-1: 7E:A8:94:...`)
- [x] **1. إضافة صديق مباشرة من داخل الغرفة (`WatchRoomDialogs.showParticipantManagementDialog` + `WatchRoomActivity.openParticipantDialog`):**
  - عند الضغط على صورة أي مشارك أو رسالته في الدردشة أو اسمه في قائمة الحاضرين، تظهر بطاقة تفاعلية فاخرة تحتوي صورته و`@handle` وزر **`➕ إضافة إلى الأصدقاء`** الذكي (يعرف تلقائياً إذا كان صديقاً بالفعل `✓` أو تم إرسال طلب `⏳`) ويرسل طلب الصداقة فوراً عبر `FriendsManager.sendFriendRequest`.
- [x] **2. إظهار «Idées de soirée» فوق الطية + تدرج تلاشي سفلي ناعم (`wt_bg_bottom_fade.xml`):**
  - ضغط وتنسيق بطاقة VIP Cinema Hero + إزالة تكرار زر الكود الثالث وأيقونة الأصدقاء المكررة في الهيدر + إخفاء شرائح الفلترة تلقائياً عند وجود 0 غرف نشطة.
  - إضافة طبقة تلاشي سوداء ناعمة (Velvet Bottom Fade) فوق شريط التنقل العائم.
- [x] **3. شريط أصدقاء تفاعلي بألوان أفاتار متدرجة + دعوة بنقرة واحدة (`showFriendQuickActionSheet`):**
  - ألوان تدرّج فاخرة ومميزة لكل صديق بدون صورة + نقطة اتصال خضراء بحد أسود حاد (`wt_bg_online_dot_cutout.xml`) + نبض حي متحرك.
  - الضغط على أي صديق متصل يفتح قائمة سريعة بـ **`🎬 دعوة <الاسم> إلى غرفة جديدة`** ينشئ الغرفة ويرسل له الدعوة تلقائياً بنقرة واحدة.
- [x] **4. بحث شامل فوري + صف «قنوات ومباريات مباشرة» بنقرة واحدة (`QuickLiveChannelsAdapter`, `LobbyInstantSearchAdapter`):**
  - شريط البحث يبحث لحظياً في الغرف النشطة + أفلام TMDB + القنوات المباشرة مع زر **`▶ Party`** للتشغيل الفوري.
  - صف أفقي جديد لأهم القنوات الرياضية والمباشرة (`beIN`, `SSC`, `CANAL+`...) يفتح غرفة بث مباشر بنقرة واحدة.
- [x] **5. دقة المفرد/الجمع باللغات الثلاث (520 مفتاح ترجمة) + ذكاء ذاكرة الحافظة:**
  - إصلاح `1 ami` / `1 friend` / `صديق واحد` مقابل الجمع في كل اللغات + عدم اقتراح رمز الغرفة التي أنشأها أو غادرها المستخدم للتو.

---

## REYZO v3.3.7 (`versionCode = 36`) — Public Rooms Visibility, In-Room Participants Add Friend + Kick/Ban & Visual 10/10 Polish ✅
- **Date:** 2026-12-26
- **Branch:** `cleanup/restructure`
- **APK Release:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.3.7/REYZO-v3.3.7.apk` (موقّع رسمياً بالمفتاح الأصلي عبر GitHub Actions `SHA-1: 7E:A8:94:...`)
- **Backend Deployed:** `reyzo-api` (`d96362c9-05a9-4f71-9172-7acb99eb917f`) على `https://reyzo-api.reyzo-app.workers.dev`
- [x] **1. إصلاح قائمة المشاهدين (`Participants`) + إضافة صديق مباشرة + طرد (Kick) وباند دائم (Ban) على السيرفر (`reyzo-api`, `WatchRoomAdapters.kt`, `WatchRoomDialogs.kt`, `WatchRoomActivity.kt`):**
  - إضافة زر **`+ إضافة`** المباشر داخل كل صف في نافذة المشاهدين (`ParticipantsAdapter`) مع تحوله الفوري لـ `⏳` أو `✓`، وجعل الضغط على أي دائرة مشارك أعلى الدردشة يفتح بطاقة إدارته مباشرة.
  - إضافة زرّي **`🚪 طرد (Kick)`** و**`🚫 باند (Ban)`** جنباً إلى جنب لصاحب الغرفة، مع إخراج فوري عبر WebSocket (`USER_KICKED`) وحظر فعلي في `RoomHubDO` (`banned_ids` + `banned_handles`) يمنع المحظور من إعادة الدخول للغرفة نهائياً (`HTTP 403 banned`).
- [x] **2. استعادة وإبراز قسم «الغرف العامة المفتوحة» ومحتواها بشكل دائم (`activity_watch_room.xml`, `WatchLobbyManager.kt`, `WatchRoomSyncClient.kt`):**
  - إبقاء شرائح الفلترة (`Tout / Publiques / Films / Chaînes TV`) وعنوان **«الغرف العامة المفتوحة»** مع العداد الحي ظاهرة دائماً، مع مزامنة `content_poster` لحظياً عند اختيار فيلم ليظهر البوستر واسم الفيلم/القناة داخل بطاقة الغرفة العامة.
- [x] **3. اللمسات البصرية الخمس النهائية:**
  - استبدال زر `+ Créer une salle` العريض بدائرة قرمزية `40dp` (`+`) لحل قصّ عنوان `Regarder ensemble` نهائياً.
  - إعطاء الأولوية للأفلام الصادرة فعلياً (`Popular` / `Top Rated` ≤ 2025) في «Idées de soirée» لضمان تشغيل فوري حقيقي.
  - تحويل أزرار `▶ Party` على البوسترات والقنوات إلى أزرار زجاجية فاخرة بإطار قرمزي (`wt_bg_party_pill_glass.xml`) + تعميق التدرج أسفل البوستر + توحيد شارة `● DIRECT` باللون الزمردي (`wt_bg_live_pill_green.xml`) + رفع وضوح صور الأصدقاء غير المتصلين إلى `0.86`.

---

## REYZO v3.3.8 (`versionCode = 37`) — Watch Together 3.3.7 Live TV Aesthetic, Panel-Controlled Logos + Unified Standard Fallbacks, LibVLC Shrink Glitch Root-Cause Fix & True Phone-Fitted Fullscreen ✅
- **Date:** 2026-12-26
- **Branch:** `cleanup/restructure`
- **APK Release:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.3.8/REYZO-v3.3.8.apk` (موقّع رسمياً بالمفتاح الأصلي عبر GitHub Actions `SHA-1: 7E:A8:94:...`)
- [x] **1. توحيد خلفية وهوية Live TV مع Watch Together 3.3.7 (`fragment_live_tv.xml`, `item_category.xml`, `item_channel.xml`, `item_channel_grid.xml`, `live_bg_*.xml`):**
  - اعتماد نفس الخلفية الفاخرة `@drawable/wt_bg_screen` (`#0C070A -> #040406 -> #000000` مع التوهج القرمزي العلوي) + تلاشي سفلي مخملي `@drawable/wt_bg_bottom_fade` فوق شريط التنقل العائم.
  - ترقية بطاقة «يُعرض الآن» لتتطابق مع `@drawable/wt_bg_live_quick_card`، وشريط البحث مع `@drawable/wt_bg_pill_input`، وشارات البث المباشر باللون الزمردي `@drawable/wt_bg_live_pill_green`، مع تقسيم نظيف شفاف (`42%` باقات | `58%` قنوات).
- [x] **2. شعارات البانل أولاً + شعار قياسي موحّد للباقات وآخر للقنوات (`LiveTvAdapters.kt`, `OttRepository.kt`, `ic_live_category_default.xml`, `ic_live_channel_default.xml`, `live_bg_logo_frame.xml`):**
  - حذف مولّد الشعارات اليدوية (`LiveBrandLogoResolver.kt`) نهائياً، وتحصين قراءة `icon_url`/`iconUrl` للباقات و`logo_url`/`logoUrl`/`logo` للقنوات من لوحة التحكم مع عرضها بـ `fitCenter` داخل إطار زجاجي أنيق بدون قصّ.
  - عند فراغ الشعار في البانل يُعرض شعار Vector قياسي واحد نظيف لجميع الباقات (`ic_live_category_default`) وشعار قياسي واحد نظيف لجميع القنوات المباشرة (`ic_live_channel_default`).
- [x] **3. الإصلاح الجذري لمشكلة تقلّص فيديو LibVLC (`LiveTvPlayerEngine.kt`, `LiveTvFragment.kt`):**
  - تفعيل `mp.setUseOrientationFromBounds(true)` لمنع `VideoHelper` من عكس العرض والارتفاع (`sw <-> sh`) داخل المشغّل العمودي 16:9، وإعادة تعيين أبعاد حاوية `VLCVideoLayout` الداخلية إلى `MATCH_PARENT` مع `syncVideoSurfaceNow()` عند كل تغيير في أبعاد الحاوية أو `Vout` أو التدوير (مع الحفاظ على كل تحسينات `v3.3.4`).
- [x] **4. إخفاء الشريط السفلي نهائياً في Fullscreen + أداة ضبط حجم الشاشة للهاتف (`LiveTvFragment.kt`, `MainActivity.kt`, `strings.xml` AR/FR/EN):**
  - إضافة حماية `manualFullscreenLockUntilMs` لمنع إلغاء Fullscreen أثناء التدوير، تفعيل `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES` لملء منطقة النوتش/ثقب الكاميرا بالكامل، وتشديد إخفاء `floatingBottomBar` في `MainActivity.kt` عبر جميع أحداث `onConfigurationChanged` والـ Insets.
  - إضافة **5 أوضاع لحجم شاشة البث** في ملء الشاشة (**أصلي Fit**، **ملء الهاتف Fill** الافتراضي بكامل أبعاد شاشة الهاتف، **تكبير Zoom**، **16:9**، **4:3**) مع نافذة اختيار فورية وإشعار HUD مركزي وحفظ تلقائي لخيار المستخدم باللغات الثلاث (`AR / FR / EN`).

---

## REYZO v3.3.9 (`versionCode = 38`) — Watch Together OLED Unification (Live + Account), Panel-Only Logos, Marquee & Global Scroll-Shrinking Bottom Bar COMPLETED ✅
- **Date:** 2026-12-26
- **Branch:** `cleanup/restructure`
- **APK Release:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.3.9/REYZO-v3.3.9.apk` (موقّع رسمياً بالمفتاح الأصلي عبر GitHub Actions `SHA-1: 7E:A8:94:...`)
- [x] **1. توحيد خلفية Watch Together 3.3.7 على Live TV وصفحة الحساب (`fragment_profile_settings.xml`, `fragment_live_tv.xml`, `live_bg_wt_surface.xml`, `MainActivity.kt`):**
  - استبدال `wt_bg_hero_cinema` بـ `@drawable/wt_bg_screen` في شاشة الحساب (`fragment_profile_settings.xml`).
  - وضع خلفية `@drawable/live_bg_wt_surface` (مطابقة 100% لـ `wt_bg_screen`: أسود OLED `#000000` + التوهج القرمزي العلوي `#34E50914`) مباشرة على الحاوية أسفل المشغّل (`liveBelowPlayerSurface`) حتى لا يحجب المشغّل التوهج القرمزي، مع إزالة كل الألوان الرمادية/المزرقّة من البطاقات والفلاتر وخلفية التبويب (`Color.BLACK`).
- [x] **2. شعارات البانل فقط بحجم أصغر (بدون أي أيقونة افتراضية عند الغياب) + خط أصغر وتحريك Marquee تلقائي (`item_category.xml`, `item_channel.xml`, `item_channel_grid.xml`, `LiveTvAdapters.kt`, `LiveTvFragment.kt`):**
  - إضافة دالة `loadPanelLogoOrHide` بحماية `container.tag`: تعرض شعار البانل فقط بحجم مصغّر (`24dp` للباقات، `26dp` للقنوات، `28dp` للبطاقة أسفل المشغّل) وتخفي إطار الشعار بالكامل (`View.GONE`) إذا لم يوجد شعار في البانل أو فشل تحميله.
  - تصغير خط أسماء الباقات (`11.5sp`) والقنوات (`12sp` قائمة / `11.5sp` شبكة) وتفعيل حركة النص الأفقية التلقائية (`ellipsize="marquee"`, `marqueeRepeatLimit="marquee_forever"`, `isSelected = true`) للأسماء الطويلة.
- [x] **3. تنظيم تقسيم الباقات والقنوات والفاصل العمودي + بطاقة معلومات فاخرة بدون أي نصوص ثابتة (`fragment_live_tv.xml`, `live_bg_now_playing_wow.xml`, `live_bg_split_divider.xml`, `LiveTvPlayerEngine.kt`, `LiveTvFragment.kt`):**
  - تنظيم التقسيم إلى `38%` باقات / `62%` قنوات برؤوس متوازية وفاصل عمودي متوهج (`live_bg_split_divider`).
  - إعادة تصميم بطاقة القناة أسفل المشغّل (`live_bg_now_playing_wow`) وإزالة جميع النصوص الثابتة (`VLC • HW/SW`, `Server 1`, `HD` الوهمي) لتعرض فقط شارة `LIVE` الزمردية وجودة البث الفعلية المكتشفة (`4K` / `FHD` / `HD` / `SD`) بلون مميز عند توفرها.
- [x] **4. تصغير الشريط السفلي تلقائياً عند التمرير في كل شاشات التطبيق (`MainActivity.kt`, `activity_main.xml`, `AppSectionsFragments.kt`, `LiveTvFragment.kt`, `WatchRoomsFragment.kt`, `ProfileFragment.kt`):**
  - إضافة نظام `attachBottomBarScrollBehavior` / `setBottomBarCompact` في `MainActivity.kt` وربطه بشاشات **Home** و**Library (Movies & Series)** و**Live TV** و**Watch Together** و**Account**، ليصغر الشريط السفلي بسلاسة أثناء التمرير للأسفل ويعود لحجمه الكامل تلقائياً عند الصعود أو التوقف عن التمرير (مع تعطيله تلقائياً على Android TV).

---

## REYZO v3.4.0 (`versionCode = 39`) — Instant Catalog Sync, Bulk Clear Safety Tools, VOD Sources & Subtitles Panel Fix & Full REYZO AI Suite ✅
- **Date:** 2026-12-26
- **Branch:** `cleanup/restructure`
- **Official Signed APK Release:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.4.0/REYZO-v3.4.0.apk`
- **Signing SHA-1 (Official Original Key via GitHub Actions):** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- **Backend Deployed:** `reyzo-api` v3.4.0 (`1208ecfb-5eff-4e76-b653-4cce3aaedc21`) على `https://reyzo-api.reyzo-app.workers.dev` (Zero-KV D1 + Durable Objects + Cloudflare Workers AI + Gemini 2.5 Flash Auto-Upgrade)
- **Admin Panel Deployed:** `reyzo-admin` على `https://reyzo-admin.pages.dev` (`8cf307f8.reyzo-admin.pages.dev`)
- [x] **1. Instant Sync (`catalog_version`) & Zero-Stale Cache (`reyzo-api`, `SmartCacheManager.kt`, `SessionManager.kt`, `OttRepository.kt`, `LiveTvFragment.kt`):**
  - تنفيذ ترحيل D1 `005_instant_sync_subtitles_and_ai.sql` على `reyzo-db` (`15 tables`).
  - تفعيل ترويسة `Cache-Control: no-store, no-cache, must-revalidate` في `reyzo-api` + إضافة `GET /api/v2/catalog-version` وتحديث `catalog_version` فورياً في D1 عند كل إضافة/تعديل/حذف/استيراد/مسح.
  - تمرير `catalog_version` تلقائياً ضمن نبضة `/friends/heartbeat` كل `6s` وفي `/api/app/config`، وتقليص نافذة الكاش الطازج في `SmartCacheManager` إلى `20s` مع مستمع حي (`SessionManager.addCatalogSyncListener`) وفحص فوري عند فتح `LiveTvFragment` لتحديث القنوات والأفلام لحظياً دون إعادة تشغيل التطبيق.
- [x] **2. Bulk Clear Safety Tools + VOD Movie Sources & Subtitles Fix (`reyzo-api/src/content.js`, `reyzo-admin/index.html`, `content-ui.js`, `api.js`, `styles.css`, `i18n.js`):**
  - إضافة **`DELETE /api/admin/channels/clear-all`** (مع خيار مسح الأقسام أيضاً) و**`DELETE /api/admin/vod-overrides/clear-all`** مع نافذة تأكيد أمان (`confirmBulkClearModal`) وتحديث فوري لـ `catalog_version`.
  - إضافة عمود `custom_subtitles_json` في `vod_overrides` وإعادة إظهار حقول **مصادر الأفلام (`vodStreamsList`)** و**الترجمة المخصّصة (`vodSubtitlesList` — SRT/VTT باللغات AR/FR/EN/ES/TR/DE)** كاملة في نافذة VOD بالبانل، مع إرجاع ترجمات الإدارة بأولوية قصوى في `GET /api/v2/subtitles` و`GET /api/v2/vod-stream`.
- [x] **3. Full `REYZO AI` Suite — Backend + Admin + Android (`reyzo-api/src/ai.js`, `ReyzoAiRepository.kt`, `ReyzoAiActivity.kt`, `AppSectionsFragments.kt`, `ContentDetailActivity.kt`, `WatchRoomDialogs.kt`):**
  - **Backend Zero-KV على D1:** محرّك **Cloudflare Workers AI** (`Llama 3.3 70B` / `Qwen 2.5`) افتراضياً مجاناً، مع تحوّل تلقائي إلى **Gemini 2.5 Flash** فور وجود `GEMINI_API_KEY` في Cloudflare Secrets، مع حد استخدام يومي لكل مستخدم في D1 (`ai_usage_daily`)، كاش ذكي (`ai_response_cache`)، مطابقة حقيقية مع **TMDB**، ميزة **«صف الفيلم اللي نسيت اسمه»** (تفهَم الدارجة الجزائرية والعربية والفرنسية والإنجليزية)، ومطابقة **القنوات المباشرة** من كتالوج D1.
  - **Admin Panel:** إضافة بطاقة تحكم **`✦ REYZO AI`** في إعدادات التطبيق لتفعيل/تعطيل الميزة وتحديد الحد اليومي للرسائل لكل مستخدم.
  - **Android OLED UI (AR/FR/EN + Phone & Android TV D-Pad):**
    - زر متوهّج **`✦ AI`** في هيدر الرئيسية وداخل نافذة البحث يفتح شاشة محادثة **`ReyzoAiActivity`** بأزرار المزاج السريعة + بطاقات TMDB حقيقية بزرّي **`▶ شاهد الآن`** و**`🎉 سهرة جماعية`** + بطاقات القنوات المباشرة **`▶ شاهد البث`**.
    - صف **`✦ مختار لك بالذكاء الاصطناعي`** في الشاشة الرئيسية يقرأ المفضلة والمشاهدات الأخيرة محلياً.
    - زر **`✦ ملخص بدون حرق وأفلام مشابهة`** داخل `ContentDetailActivity` يعرض ملخصاً بدون حرق + تقييم ملاءمة العائلة + 3 أفلام مشابهة حقيقية قابلة للتشغيل الفوري.
    - زر **`✨ اقترح فيلم للسهرة`** داخل منتقي الأفلام في `Watch Together` يعطي 3 ترشيحات سهرة فورية للاختيار بضغطة واحدة.

---

## REYZO v3.4.1 (`versionCode = 40`) — AI UI Luxury Upgrade, Detail Auto-Peek, Auto Device Language, LibVLC Watch Together & Admin Multi-Quality Sources COMPLETED ✅
- **Current Version:** `v3.4.1` (`versionCode = 40`) — Signed with original key via GitHub Actions (`SHA-1: 7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`)
- **Direct APK Link:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.4.1/REYZO-v3.4.1.apk`
- **Admin Panel Deployed:** `reyzo-admin` على `https://reyzo-admin.pages.dev` (`a837fd8d.reyzo-admin.pages.dev`)
- [x] **1. إصلاح شريط الدردشة وتطوير واجهة `✦ REYZO AI` بالكامل (`ReyzoAiActivity.kt`):**
  - إصلاح جذري لاختفاء خانة الكتابة وزر الإرسال خلف شريط التنقّل السفلي (`3-button nav` / `gesture nav` / الكيبورد) على جميع الهواتف والأحجام عبر `WindowInsetsCompat` (`maxOf(ime.bottom, systemBars.bottom)`) + `displayCutout` + fallback ذكي لهواتف MIUI/OneUI/ColorOS + توسيط تلقائي للتابلت وAndroid TV (`maxWidth = 660dp`).
  - ترقية بصرية شاملة: رأس أنيق في سطر واحد + شاشة ترحيب OLED متحركة مع كرة متوهجة نابضة `✦` و4 بطاقات Bento تفاعلية سريعة + شريط المزاج + شارة وضع «صف الفيلم» + زر نسخ الردود `⧉` + شريحة متابعة **`✨ اقترح المزيد`** + شارة التقييم الذهبية `★` فوق بوستر بطاقات TMDB.
- [x] **2. نقل زر الذكاء الاصطناعي في صفحة الفيلم/المسلسل للأعلى بجانب المفضلة مع حركة تلميح تلقائية (`activity_content_detail.xml`, `ContentDetailActivity.kt`):**
  - إزالة الزر العريض أسفل أزرار التشغيل ووضع زر `✦` متوهّج مدمج بجوار زر المفضلة (`btnFavBox`) في أعلى الشاشة.
  - عند الدخول لأي فيلم أو مسلسل، يتمدّد الزر تلقائياً بسلاسة بعد `750ms` ليكشف وظيفته (`ملخص بدون حرق` / `Spoiler-Free AI` / `Résumé IA`) لمدة `3.4s` ثم ينغلق بسلاسة إلى دائرة `✦` أنيقة.
- [x] **3. اعتماد لغة الهاتف تلقائياً عند أول فتح للتطبيق (`SessionManager.kt`):**
  - إضافة `detectDeviceLanguage()` بحيث يقرأ التطبيق لغة النظام تلقائياً (`ar` / `fr` / `en`) عند أول تشغيل دون الحاجة لتغييرها يدوياً، مع بقاء خيار تغيير اللغة من الإعدادات يعمل كالمعتاد.
- [x] **4. تطبيق مشغّل البث المباشر المطوّر (`LiveTvPlayerEngine` — LibVLC + FFmpeg) وأوضاع الشاشة الخمسة على `Watch Together` (`activity_watch_room.xml`, `WatchRoomActivity.kt`, `WatchRoomPlayerUI.kt`):**
  - دمج `VLCVideoLayout` ومحرك `LiveTvPlayerEngine` لقنوات البث المباشر داخل غرف المشاهدة الجماعية (مع التبديل التلقائي بين السيرفرات والجودات، ومراقب التجمّد، وفك التشفير الهجين HW/SW)، مع الإبقاء على `PrimePlayerEngine` (ExoPlayer) للأفلام والمسلسلات لمزامنة التوقيت والترجمة بدقة.
  - إضافة أوضاع حجم الشاشة الخمسة (`Fit / Fill / Zoom / 16:9 / 4:3`) مع زر التبديل `⊞` ومؤشر HUD عائم ومزامنة فورية لسطح العرض عند التدوير أو ملء الشاشة.
- [x] **5. تعدد الجودات لكل سورس في لوحة التحكم (`reyzo-admin/content-ui.js`, `styles.css`, `i18n.js`):**
  - ترقية نافذة إضافة/تعديل القناة المباشرة بحيث يحتوي كل سورس (مثلاً `Server 1` / `VIP`) على اسمه ورابطه الافتراضي الاختياري + قسم جودات متعدد (**`+ إضافة جودة`**: `4K / FHD / HD / SD / LOW` + رابط كل جودة) متوافق بالكامل مع `reyzo-api` والتطبيق، مع إضافة هامش سفلي آمن لنوافذ الهاتف لمنع قص أزرار الحفظ والإلغاء.

---

## REYZO v3.4.2 (`versionCode = 41`) — Capsule Pill Live Cards, Circular Panel Logos, Smart Connection-Aware Auto Quality & Custom Vector Controls COMPLETED ✅
- **Date:** 2026-12-26
- **Branch:** `cleanup/restructure`
- **APK Release:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.4.2/REYZO-v3.4.2.apk` (موقّع رسمياً بالمفتاح الأصلي عبر GitHub Actions `SHA-1: 7E:A8:94:...`)
- [x] **1. بطاقات كبسولية دائرية فاخرة للباقات والقنوات مع تباين زجاجي واضح (`live_bg_cat_rail_normal.xml`, `live_bg_cat_rail_active.xml`, `item_category.xml`, `item_channel.xml`, `item_channel_grid.xml`, `LiveTvAdapters.kt`):**
  - تحويل كل بطاقات الباقات والقنوات إلى شكل كبسولة دائرية كاملة (`999dp`): زجاج داكن مصقول بإطار واضح (`#30FFFFFF`) للبطاقات العادية لتبرز القنوات بوضوح تام فوق الخلفية السوداء، وكبسولة قرمزية مشعة (`#EB0B17 -> #B5060F`) مع نص أبيض واضح عند الاختيار أو التشغيل.
  - تحويل جميع شعارات البانل (الباقات، القنوات، وبطاقة القناة المشغّلة) إلى دوائر مثالية تلقائياً عبر `Glide.circleCrop()` وإطار دائري (`live_bg_logo_circle.xml`) حتى لو كانت الصورة الأصلية مربعة أو مستطيلة، مع إخفائها تماماً عند غياب الشعار في البانل.
- [x] **2. اختيار جودة `Auto` ذكي حسب سرعة الإنترنت + إظهار الجودة الحقيقية أسفل المشغّل (`LiveTvPlayerEngine.kt`, `LiveTvFragment.kt`):**
  - إضافة تقدير سرعة الاتصال (`ConnectivityManager` + نوع الشبكة) لاختيار الجودة الأنسب تلقائياً من جودات البانل المتعددة (`4K / FHD / HD / SD / LOW`) في وضع `Auto`، مع خفض تلقائي ذكي للجودة عند التقطيع المستمر (> 5 ثوانٍ) أو الفشل.
  - قراءة وإظهار جودة القناة الحقيقية فوراً بجانب شارة `● LIVE` أسفل المشغّل ومن مسارات `IMedia.VideoTrack` و`currentVideoTrack` وجدول جودات البانل، مع إظهار الجودة المختارة داخل `Auto (FHD)` في نافذة الجودات.
- [x] **3. أيقونات Vector مخصّصة للجودة وإعادة التحميل + إزالة خيار `Video Decoder` اليدوي (`ic_live_quality.xml`, `ic_live_reload.xml`, `fragment_live_tv.xml`, `LiveTvFragment.kt`):**
  - استبدال إيموجي الإعدادات `⚙` ورمز `↻` بأيقونات Vector نظيفة مخصّصة (`ic_live_quality` + شارة الجودة الفعلية، و`ic_live_reload`).
  - إزالة قسم `Video Decoder` اليدوي من واجهة المستخدم مع الإبقاء على التحويل الهجين الذكي التلقائي (`HW -> SW`) في الخلفية ليعمل بسلاسة على جميع الأجهزة.

---

## REYZO v3.4.3 (`versionCode = 42`) — OLED Modern 3-Card Account & Settings, WatchRoom 4 Quick Circles + Settings Gear & REYZO AI Voice Input COMPLETED ✅
- **Current Version:** `v3.4.3` (`versionCode = 42`) — Signed with original key via GitHub Actions (`SHA-1: 7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`)
- **Direct APK Link:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.4.3/REYZO-v3.4.3.apk`
- [x] **1. إعادة تصميم شاشة الحساب والإعدادات (`fragment_profile_settings.xml`, `ProfileSettingsActivity.kt`):**
  - الإبقاء على بطاقة البروفايل العلوية الأنيقة وشريط الإحصائيات النحيف (`Favoris | Historique | Amis`) مع إزالة الزر الأحمر الضخم (`Définir un mot de passe Google`) ونقله كشارة تنبيه وخيار مدمج داخل **`Compte et sécurité`**.
  - دمج كل الإعدادات في **3 بطاقات OLED رئيسية فقط** (`Préférences` • `Compte & Social` • `Support`) بأيقونات موحّدة بأسلوب REYZO OLED (دوائر داكنة + أيقونات فضية/بيضاء ولمسة قرمزية خفيفة).
  - إضافة بطاقة اختصار متوهجة مدمجة لـ **`✦ REYZO AI`** تعرض الحصة المتبقية يومياً، وتصغير زر `Déconnexion` مع إضافة هامش سفلي ديناميكي (`156dp + navBars`) يمنع تداخل شريط التنقل العائم نهائياً، مع دعم D-Pad الكامل لـ Android TV.
- [x] **2. إعادة ترتيب خيارات الغرفة في المشاهدة الجماعية (`activity_watch_room.xml`, `WatchRoomActivity.kt`, `WatchRoomDialogs.kt`):**
  - إضافة 4 أزرار دائرية زجاجية سريعة بجانب عنوان الفيلم/القناة (بنفس تصميم `Live TV`): **الصوت (`Son`)** • **المزامنة (`Synchroniser`)** • **تغيير الفيلم/القناة (`Changer le film`)** • **المشاركة (`Partager`)**.
  - نقل شارة الحالة (`EN PAUSE 1` / `LIVE 1`) أسفل اسم المحتوى مباشرة حتى لا تزاحم الأيقونات الأربعة.
  - تحويل زر الـ 3 نقاط في الرأس العلوي إلى أيقونة **الترس/الإعدادات (`ic_wt_settings`)** لفتح إعدادات الغرفة مباشرة (مع زر `Quitter le salon` للمضيف والضيف) مع الحفاظ الكامل على `KeyboardInsetsHelper`.
- [x] **3. ترقيات إضافية لـ `✦ REYZO AI` (`ReyzoAiActivity.kt`):**
  - إضافة زر **الإدخال الصوتي (`🎤`)** داخل شريط الكتابة (عربي/دارجة/فرنسي/إنجليزي) + حركة ظهور سلسة للردود الجديدة + شريحتي متابعة سريعتين (`✨ اقترح المزيد` و`🔥 أكثر تشويقاً`).

---

## REYZO v3.4.4 (`versionCode = 43`) — Universal In-App Voice Mic (SpeechRecognizer + Cloudflare Whisper) & Flagship Centered OLED Profile Hero COMPLETED ✅
- **Current Version:** `v3.4.4` (`versionCode = 43`) — Signed with original key via GitHub Actions (`SHA-1: 7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`)
- **Direct APK Link:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.4.4/REYZO-v3.4.4.apk`
- **Backend Deployed:** `reyzo-api` (`0825e406`) على `https://reyzo-api.reyzo-app.workers.dev` مع مسار **`POST /api/ai/transcribe`** (Cloudflare Workers AI `@cf/openai/whisper-large-v3-turbo`).
- [x] **1. حل جذري لمشكلة الميكروفون على جميع الأجهزة (`AndroidManifest.xml`, `UniversalVoiceCapture.kt`, `ReyzoAiActivity.kt`, `ReyzoAiRepository.kt`, `VoiceChatManager.kt`, `reyzo-api/src/ai.js`):**
  - إضافة `<queries>` لـ `RecognitionService` و`RECOGNIZE_SPEECH` في `AndroidManifest.xml` (إصلاح رؤية خدمات الصوت على Android 11+).
  - بناء محرك **`UniversalVoiceCapture`** المدمج داخل التطبيق: يلتقط الصوت عبر `SpeechRecognizer` مع شريط Equalizer حي بـ 5 أشرطة متفاعلة مع الصوت، وعند غياب أو فشل خدمة Google على أي هاتف (Xiaomi / HyperOS / Huawei / Samsung) يتحول تلقائياً وبصمت إلى تسجيل 16kHz WAV وإرساله إلى **`POST /api/ai/transcribe`** (Whisper Large v3 Turbo على Cloudflare Workers AI) لدعم الدارجة والعربية والفرنسية والإنجليزية على 100% من الأجهزة.
  - تقوية `VoiceChatManager` داخل المشاهدة الجماعية بآلية fallback تلقائية بين `VOICE_COMMUNICATION -> MIC -> DEFAULT`.
- [x] **2. بطاقة البروفايل المركزية الفاخرة في الإعدادات (`fragment_profile_settings.xml`):**
  - توسيط صورة البروفايل الدائرية (`88dp`) مع الهالة المضيئة وشارة الكاميرا، وتحتها مباشرةً الاسم وبطاقة `@username` القابلة للنسخ وشريط الإحصائيات المدمج (`Favoris | Historique | Amis`) داخل بطاقة OLED Hero واحدة أنيقة، مع وضع زر **`Modifier` / تعديل** في الزاوية العلوية بشكل مرتب ومتوازن.

---

## REYZO v3.4.5 (`versionCode = 44`) — Unified Sender Chat Bubble Colors, Live TV WatchRoom Controls & Freeze Fix, True Multilingual AI (All Spoken & Written Languages) & Arabic RTL Polish COMPLETED ✅
- **Current Version:** `v3.4.5` (`versionCode = 44`) — Signed with original key via GitHub Actions (`SHA-1: 7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`)
- **Direct APK Link:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.4.5/REYZO-v3.4.5.apk`
- **Backend Deployed:** `reyzo-api` على `https://reyzo-api.reyzo-app.workers.dev`
- [x] **1. توحيد لون فقاعة الدردشة بين المُرسِل والأصدقاء (`WatchRoomAdapters.kt`):**
  - في `ChatAdapter` لم تعد رسائل المُرسِل تظهر بالفقاعة الحمراء العادية فقط، بل تستخدم نفس لوحة الألوان المميّزة (`resolveIncomingTheme`) التي يراها الأصدقاء (مثلاً الأخضر الزمردي لـ `REYZO Owner` والذهبي الفاخر للمضيف) مع الاسم وبقاء محاذاة الرسالة في جهة المُرسِل.
- [x] **2. إصلاح جذري لتجمّد مشغّل القنوات المباشرة والتحكّم فيه داخل غرفة المشاهدة الجماعية (`WatchRoomPlayerUI.kt`, `WatchRoomActivity.kt`, `LiveTvPlayerEngine.kt`):**
  - ربط `touchListener` بـ `watchVlcLayout` و`playerFrameContainer` حتى لا يُقفل المشغّل بعد اختفاء الـ Overlay في القنوات المباشرة.
  - إضافة وضع مخصّص للقنوات المباشرة (`applyMediaModeUI`) يخفي أدوات الأفلام (`-15s`، `+15s`، `CC`، وشريط التوقيت `00:00`) ويُظهر شارة `● LIVE` + زر إعادة التحميل الفوري `↻` مع الحفاظ على السيرفر والجودة وPiP وحجم الشاشة وملء الشاشة.
  - إصلاح `startProgressLoop()` لقراءة حالة `liveTvPlayerEngine` بدلاً من `ExoPlayer` المتوقف، ومنع `applySmartPlaybackDriftCorrection()` من إيقاف/تجميد القناة المباشرة أثناء الاتصال الأولي، وتحديث الحالة فوراً إلى `LIVE` عند أول إطار مع إعادة اتصال نظيفة عند الاستئناف بعد التوقف.
- [x] **3. ذكاء اصطناعي متعدد اللغات بالكامل مهما كانت لغة التطبيق (`reyzo-api/src/ai.js`, `UniversalVoiceCapture.kt`):**
  - إزالة تقييد `language` في Whisper Large v3 Turbo واعتماد التسجيل الصوتي المباشر عبر Whisper كمحرك أساسي ليتم اكتشاف **أي لغة منطوقة (+99 لغة والدارجة وخلط العربية/الفرنسية/الإنجليزية)** تلقائياً مهما كانت لغة واجهة التطبيق.
  - تحديث تعليمات `/api/ai/chat` ليفهم الذكاء الاصطناعي كل اللغات واللهجات (بما فيها الدارجة والعربيزي) ويرد تلقائياً بنفس لغة ولهجة المستخدم.
- [x] **4. لمسات RTL وواجهة البروفايل (`WatchRoomActivity.kt`, `activity_watch_room.xml`, `fragment_profile_settings.xml`):**
  - فرض `LocaleHelper.layoutDirection` على جذر شاشة `Watch Together` مع `viewStart` لعناوين الأقسام لحل تباعد النقطة الحمراء عن النص العربي على الهواتف ذات النظام الفرنسي، والسماح بسطرين لوصف بطاقة `✦ REYZO AI` في البروفايل.

---

## REYZO v3.5.0 (`versionCode = 45`) — Delta Patch Updates + Per-Screen Maintenance Mode COMPLETED ✅
- **Direct Full APK Link (`update_url`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.0/REYZO-v3.5.0.apk
- **Delta Patch Asset (from `v3.4.5` / `code 44` -> `v3.5.0` / `code 45`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.0/REYZO-patch-from-44-to-45.patch
- **Update Manifest JSON:** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.0/update-manifest.json
- **Live Backend (`reyzo-api`):** `https://reyzo-api.reyzo-app.workers.dev` (Version ID `0283c36b-aba1-444e-9a80-9226ebfb5002`, Zero-KV D1 + Durable Objects)
- **Live Admin Panel (`reyzo-admin`):** `https://reyzo-admin.pages.dev`
- [x] **1. نظام التحديث الذكي بالفروقات (Delta Patch Updates) مع Fallback تلقائي للـ APK الكامل:**
  - **GitHub Actions (`.github/workflows/release-apk.yml`):** يثبّت NDK + CMake + `bsdiff`، يبني `libreyzopatch.so` (`arm64-v8a` & `armeabi-v7a`)، يتحقق من بصمة المفتاح الأصلي (`SHA-1: 7E:A8:94:...`)، يجلب آخر APK رسمي سابق، يولّد ويتحقق ذاتياً (bit-for-bit SHA-256) من ملف `REYZO-patch-from-<OLD>-to-<NEW>.patch`، ويصدر `update-manifest.json` ويرفعها جميعاً معاً على GitHub Releases.
  - **محرك الدمج الأصلي (`app/src/main/cpp/reyzo_bspatch.cpp`, `bzip2/`, `CMakeLists.txt`, `DeltaPatchEngine.kt`):** دمج `BSDIFF40` بتدفّق منخفض الذاكرة (< 2 MB RAM) عبر Native C++ NDK مع fallback نقي بلغة Kotlin (`commons-compress`) والتحقق التام من بصمات `SHA-256`.
  - **محدّث التطبيق (`InAppUpdater.kt`, `SessionManager.kt`):** يتحقق من تطابق `versionCode == patch_from_version_code` وبصمة `patch_base_sha256` للـ APK المثبّت (`sourceDir`) والمساحة الكافية في `cacheDir`، يحمّل الـ Patch الصغير فقط مع شارة خضراء، يدمج ويطابق `full_apk_sha256`، وفي أي حالة عدم تطابق أو فشل يمسح الملفات المؤقتة ويرجع تلقائياً وبصمت إلى تحميل الـ APK الكامل (`full_apk_url`)، مع تنظيف تلقائي لمجلد `cacheDir/updates` عند بدء التشغيل.
  - **الباكند ولوحة التحكم (`reyzo-api/src/admin.js`, `index.js`, `reyzo-admin/`):** تخزين وإرجاع حقول الفروقات ضمن `/api/app/config` و`/api/update` وسجل Rollback، وتطوير زر **«جلب آخر إصدار من GitHub»** ليقرأ `update-manifest.json` وملف `.patch` وجميع بصمات `SHA-256` تلقائياً.
- [x] **2. قفل شاشات معينة أثناء الصيانة (Per-Screen Maintenance Mode — Zero-KV على D1):**
  - **الباكند (`reyzo-api/src/admin.js`):** إضافة `section_maintenance` للأقسام الخمسة (`live_tv`, `movies`, `series`, `watch_together`, `ai_assistant`) مع `enabled` و`message` مخصصة، وبثها لحظياً ضمن `/api/app/config` والـ Heartbeat `liveConfig` مع ترقية `catalog_version` تلقائياً لتطبيق القفل/الفتح فوراً.
  - **لوحة التحكم (`reyzo-admin/index.html`, `app.js`, `i18n.js`):** قسم كامل «وضع الصيانة للأقسام / Maintenance par section» بـ 5 أزرار Toggle مستقلة وحقول رسائل اختيارية باللغات الثلاث (AR/FR/EN).
  - **التطبيق (`SectionMaintenanceOverlay.kt`, `LiveTvFragment.kt`, `AppSectionsFragments.kt`, `ContentDetailActivity.kt`, `WatchRoomsFragment.kt`, `WatchRoomActivity.kt`, `ReyzoAiActivity.kt`):** واجهة صيانة OLED أنيقة تحترم شريط التنقل السفلي (لا تقفل التطبيق بالكامل) وتدعم Android TV (D-Pad) مع زر «إعادة المحاولة / تحديث» وتحديث حي فوري.

---

## REYZO v3.5.1 (`versionCode = 46`) — Flagship Icons Redesign, Scroll-to-Top & Live 2-Step Delta Bridge COMPLETED ✅
- **Direct Full APK Link (`full_apk_url`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.1/REYZO-v3.5.1.apk
- **Tiny Delta Patch (from `v3.5.0` / `code 45` -> `v3.5.1` / `code 46`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.1/REYZO-patch-from-45-to-46.patch
- **2-Step Bridge APK (`bridge_apk_url` for users `< v3.5.0`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.0/REYZO-v3.5.0.apk
- [x] **1. تجديد شامل للأيقونات وهوية الصيانة والتحديث:**
  - أيقونات مخصصة وهالات نبضية وألوان مستقلة لكل شاشة صيانة (`ic_maint_live_tv`, `ic_maint_movies`, `ic_maint_series`, `ic_maint_watch_together`, `ic_maint_ai` + `ic_maint_wrench`) مع بطاقة OLED بخط توهّج علوي أنيق.
  - إعادة تصميم أيقونات شريط التنقل السفلي الخمس (`ic_nav_home`, `ic_nav_movies`, `ic_nav_live_tv`, `ic_nav_events`, `ic_nav_profile`) بنظام حالتين (`outline` غير نشط / `filled` مملوء نشط).
  - ترقية نافذة `InAppUpdater` بأيقونة سحابية جديدة + أيقونة البرق الزمردي `ic_updater_bolt` وشريط تقدم متدرّج دائري (`bg_updater_progress` / `bg_updater_progress_delta`) مع هالة نبضية حية.
- [x] **2. العودة السلسة لأعلى الصفحة (`scrollToTop`):** الضغط على تبويب **الرئيسية** (أو أي تبويب نشط: المكتبة، المباشر، الجماعي) أثناء التمرير للأسفل يعيد الصفحة بسلاسة إلى الأعلى مع ارتداد لطيف للأيقونة وتوسيع الشريط السفلي.
- [x] **3. التحديث المرحلي الذكي (`< v3.5.0` -> `v3.5.0` -> `v3.5.1` Delta Patch):**
  - المستخدمون على نسخ أقدم (`<= v3.4.5`) يتلقون عبر `update.url` رابط `v3.5.0` أولاً (التي تحتوي على محرك `libreyzopatch.so`)، وبمجرد فتح `v3.5.0` يُطلب منهم التحديث فوراً إلى `v3.5.1` عبر ملف الفروقات الصغير (~1–3 MB فقط) لتعميم وتجربة التحديث السريع لدى الجميع!

---

## REYZO v3.5.2 (`versionCode = 47`) — Aggressive APK Size Reduction (~55 MB → ~24 MB) with ZERO Feature Loss COMPLETED ✅
- **Lean `arm64-v8a` APK (64-bit Phones & Google TV — Auto-delivered):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.2/REYZO-v3.5.2-arm64-v8a.apk
- **Lean `armeabi-v7a` APK (32-bit Phones / Android TV Boxes / Fire TV — Auto-delivered):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.2/REYZO-v3.5.2-armeabi-v7a.apk
- **Universal APK (All Devices Fallback):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.2/REYZO-v3.5.2.apk
- **2-Step Bridge APK (`bridge_apk_url` for users `< v3.5.0`):** https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.0/REYZO-v3.5.0.apk
- [x] **1. تقسيم المعالجات (ABI Splits + استبعاد `x86/x86_64`):** فصل `arm64-v8a` و`armeabi-v7a` في حزمتين مستقلتين (إزالة ~19.5 MB مكررة من `libvlc.so` في كل هاتف) مع الإبقاء على النسخة الشاملة كاحتياط، وتحديث [`reyzo-api`](reyzo-api/src/admin.js) و[`OttRepository.kt`](app/src/main/java/com/primeott/app/data/repository/OttRepository.kt) لإرسال المعالج `abi` وتسليم النسخة الخفيفة تلقائياً لكل جهاز.
- [x] **2. تفعيل R8 Code & Resource Shrinking الآمن (`app/proguard-rules.pro`):** تقليص ملفات `classes.dex` من `8.47 MB` (3 ملفات DEX) إلى `2.95 MB` (ملف واحد، **-65%**) مع حماية كاملة لكل نقاط JNI (`libreyzopatch.so` / `LibVLC`), `@JavascriptInterface`, `@Parcelize`, `Media3`, `Glide`, `WorkManager`, و`Google Credential Manager`.
- [x] **3. تصفية اللغات وضغط الأصول وإزالة الزوائد:**
  - تصفية اللغات بـ `localeFilters += listOf("ar", "en", "fr")` لتقليص `resources.arsc` بنسبة **-64%** (`1.76 MB → 632 KB`).
  - تحويل 11 صورة PNG عالية الدقة في `drawable-nodpi/` إلى **WebP** (`475 KB → 134 KB`, **-72%**).
  - حذف مكتبة `Gson` غير المستخدمة وتنظيف ملفات `META-INF` و`DebugProbesKt.bin` بدون إزالة أي ميزة أو كسر أي شاشة.
- [x] **4. أتمتة GitHub Actions و`reyzo-admin`:** بناء وتوقيع الـ 3 نسخ (`arm64-v8a` + `armeabi-v7a` + `universal`) بالمفتاح الأصلي (`SHA-1: 7E:A8:94:...`) وتوليد `update-manifest.json` وملفات Delta Patch لكل معالج تلقائياً.

---

## REYZO v3.5.3 (`versionCode = 48`) — Sculpted R+EYZO TV Wordmark, Wide Studio Platform Cards (+6 Studios), Official Google Auth & VIP AI Onboarding COMPLETED ✅
- **Date:** 2026-12-26
- **Branch:** `cleanup/restructure`
- **Lean `arm64-v8a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.3/REYZO-v3.5.3-arm64-v8a.apk`
- **Lean `armeabi-v7a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.3/REYZO-v3.5.3-armeabi-v7a.apk`
- **Universal APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.3/REYZO-v3.5.3.apk`
- [x] **1. شعار `R` ثلاثي الأبعاد مع `EYZO TV` في الشاشة الرئيسية (`fragment_home.xml`, `ic_reyzo_r_wordmark.webp`, `bg_reyzo_tv_badge.xml`):**
  - تحويل الشعار المرفق `R` إلى WebP خفيف عالي الدقة (`14 KB`) ودمجه مباشرة كحرف أول في عنوان الرئيسية `R`+`EYZO` متبوعاً بشارة `TV` قرمزية زجاجية متناسقة.
- [x] **2. بطاقات المنصات العريضة بحواف دائرية + 6 منصات عالمية وعربية جديدة (`StreamingPlatformHub.kt`, `ic_platform_*.xml`):**
  - تحويل صف المنصات في الرئيسية من الدوائر إلى بطاقات استوديو عريضة (`138×54dp` بحواف دائرية `16dp`) بتدرّج زجاجي وإطار مضيء بلون هوية كل منصة.
  - إضافة 6 منصات جديدة (`CANAL+`, `OSN+`, `Peacock`, `STARZ`, `AMC+`, `SHOWTIME`) بمعرّفات TMDB الأصلية ليرتفع الإجمالي إلى **15 منصة بث عالمية**.
- [x] **3. شاشات الدخول وإنشاء الحساب بخلفية Watch Together/Live وشعار Google الرسمي (`activity_login_royal.xml`, `activity_register_royal.xml`, `ic_google_official.xml`, `wt_bg_auth_sheet_card.xml`, `LoginActivity.kt`, `RegisterActivity.kt`):**
  - استبدال الخلفية القديمة بـ `@drawable/wt_bg_screen` (الأسود OLED + التوهج القرمزي) وتوحيد بطاقة الدخول الزجاجية.
  - إضافة شعار Google الرسمي الملوّن بـ 4 ألوان (`ic_google_official.xml`) داخل أزرار المتابعة بحساب Google.
- [x] **4. تجربة الترحيب الفاخرة VIP Onboarding المربوطة مباشرة بـ `REYZO AI` والترجمة (`OnboardingActivity.kt`, `UserPreferencesManager.kt`, `SplashActivity.kt`, `ReyzoAiRepository.kt`, `ContentDetailActivity.kt`, `AndroidManifest.xml`, `proguard-rules.pro`):**
  - إطلاق شاشة ترحيب تفاعلية من 5 خطوات فور انتهاء `SplashActivity` قبل شاشة الدخول للمستخدمين الجدد: (1) اختيار اللغة بأسلوب VIP مع تحديث حي فوري (`AR / FR / EN`)، (2) تحديد الاهتمامات (أفلام، مسلسلات، بث مباشر، أنمي، سهرات جماعية)، (3) لغة الترجمة المفضلة وأجواء المشاهدة، (4) تعليم `✦ REYZO AI` أنواع الأفلام وأسلوب التوصيات، (5) ملخص الملف الشخصي الذكي.
  - تغذية إشارات الذوق مباشرة في `ReyzoAiRepository.fetchPersonalizedForYou` و`sendChat` لتخصيص صف `✦ AI Picked For You` في الشاشة الرئيسية من أول ثانية، وتطبيق لغة الترجمة المختارة تلقائياً في `ContentDetailActivity`.

---

## REYZO v3.5.4 (`versionCode = 49`) — Liquid Glass Studio Plaques, Official TMDB Wordmarks, Flags/3D Onboarding & "Welcome to Magic" Showcase COMPLETED ✅
- **Date:** 2026-12-26
- **Branch:** `cleanup/restructure`
- **Lean `arm64-v8a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.4/REYZO-v3.5.4-arm64-v8a.apk`
- **Lean `armeabi-v7a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.4/REYZO-v3.5.4-armeabi-v7a.apk`
- **Universal APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.4/REYZO-v3.5.4.apk`
- [x] **1. محرك الزجاج السائل الفاتح الخفيف (`LiquidGlassDrawable.kt`):**
  - بناء محرك GPU Canvas للزجاج السائل (`FROSTED_LIGHT`, `CRIMSON_ACTIVE`, `AI_ACTIVE`, `STUDIO_STAGE`, `AUTH_SHEET`) بطبقات شفافية بيضاء لؤلؤية متعادلة (بدون أي زروقية داكنة) مع انعكاس ضوئي مقوّس وحواف كريستالية مضيئة وأداء 60–120fps بدون إثقال التطبيق.
- [x] **2. بطاقات المنصات الفاخرة بالشعارات الرسمية العريضة الأصلية من TMDB (`StreamingPlatformHub.kt`, `ic_platform_wide_*.webp`, `ic_platform_*.webp`):**
  - جلب الشعارات الرسمية العريضة الأصلية لجميع المنصات الـ 15 مباشرة من TMDB واستبدال الأيقونات المرسومة يدوياً للـ 6 منصات الجديدة (`CANAL+`, `OSN+`, `Peacock`, `STARZ`, `AMC+`, `SHOWTIME`) بشعارات TMDB الرسمية (النسخة العريضة + الدائرية) وتصحيح معرّفات `OSN+` و`SHOWTIME`.
  - إعادة تصميم صف المنصات في الرئيسية إلى **بطاقات استوديو زجاجية عريضة (`146×74dp`، حواف `20dp`)** بشعارات أكبر وأوضح مع هالة لونية زجاجية لكل منصة وخط إضاءة سفلي ناعم بدون أي قص للنص.
- [x] **3. ترقية شاشة الترحيب VIP Onboarding (`OnboardingActivity.kt`, `ic_flag_*.webp`, `ic_onb_3d_*.webp`):**
  - استبدال شعار البداية بشعار التطبيق الرسمي (`reyzo_app_logo`) داخل إطار Liquid Glass.
  - إضافة الأعلام الرسمية الحقيقية لاختيار اللغة ولغة الترجمة (`🇩🇿 الجزائر` للعربية، `🇫🇷 فرنسا` للفرنسية، `🇬🇧 بريطانيا` للإنجليزية مع شارة `CC`).
  - استبدال شارات النص البسيطة (`4K / TV / LIVE / ANI / VIP`) بأيقونات ثلاثية الأبعاد حقيقية (Microsoft Fluent 3D) لكل الاهتمامات وأجواء المشاهدة مع بطاقات Liquid Glass فاتحة وخلفية انكسار ضوئي مموّهة خفيفة الأداء.
- [x] **4. شاشة «Welcome to Magic» السينمائية بعد تسجيل الدخول (`WelcomeMagicActivity.kt`, `LoginActivity.kt`, `RegisterActivity.kt`, `AndroidManifest.xml`, `proguard-rules.pro`):**
  - عرض انتقال سينمائي ساحر فور إتمام تسجيل الدخول (إيميل، Google، أو ضيف) بتأثير ثلاثي الأبعاد على الشعار الرسمي (توهج قرمزي، وميض معدني عابر، حلقات ضوئية متوسعة، شفق وشرارات ضوئية 60fps) ورسالة **"Welcome to Magic"** باللغات الثلاث (`مرحباً بك في عالم السحر` / `Bienvenue dans la Magie` / `Welcome to Magic`) قبل الدخول السلس إلى الرئيسية، مع تطبيق Liquid Glass على بطاقات الدخول والتسجيل.

---

## REYZO v3.5.5 (`versionCode = 50`) — Dark Smoked Frosted Blur UI & Compact Matte-Velvet Studio Platform Tiles COMPLETED ✅
- **Date:** 2026-12-26
- **Branch:** `cleanup/restructure`
- **Lean `arm64-v8a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.5/REYZO-v3.5.5-arm64-v8a.apk`
- **Lean `armeabi-v7a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.5/REYZO-v3.5.5-armeabi-v7a.apk`
- **Universal APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.5.5/REYZO-v3.5.5.apk`
- [x] **1. استبدال الـ Liquid Glass الفاتح بتصميم داكن مدخّن ومموّه أنيق (`LiquidGlassDrawable.kt`, `OnboardingActivity.kt`):**
  - إزالة اللمعة البيضاء الفاتحة بالكامل واستبدالها ببطاقات داكنة مدخّنة شفافة (`Dark Smoked Frosted Blur`) فوق خلفية ضبابية قرمزية دافئة مع حواف رفيعة هادئة وتباين سينمائي فائق لبطاقات الترحيب والدخول والتسجيل.
- [x] **2. بطاقات المنصات المخملية المدمجة بدون تأثير زجاجي (`StreamingPlatformHub.kt`):**
  - تصغير بطاقات المنصات الـ 15 في الرئيسية إلى مقاس أنيق متوازن (`122×56dp` بحواف `16dp`) وتحويلها من الزجاج الفاتح إلى بطاقات مخملية داكنة (`Matte Velvet Studio Tiles`) مع الحفاظ على الشعارات الرسمية العريضة الأصلية من TMDB بوضوح تام وهالة لونية ناعمة لكل منصة.

---

## Reyzo TV v3.6.0 (`versionCode = 51`) — Official TMDB Hero Logos, Zero-Emoji 3D/Vector Redesign, Full-Screen Netflix Downloads Center & Smart Offline Mode COMPLETED ✅
- **Date:** 2026-12-27
- **Branch:** `cleanup/restructure`
- **Lean `arm64-v8a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.6.0/REYZO-v3.6.0-arm64-v8a.apk`
- **Lean `armeabi-v7a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.6.0/REYZO-v3.6.0-armeabi-v7a.apk`
- **Universal APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.6.0/REYZO-v3.6.0.apk`
- [x] **1. شعارات الأفلام والمسلسلات الرسمية في البانر الرئيسي + تأطير الغلاف المرجعي (`OttRepository.kt`, `item_hero_banner.xml`, `fragment_home.xml`, `AppSectionsFragments.kt`):**
  - جلب الشعار الرسمي الأصلي لكل فيلم ومسلسل مباشرة من TMDB (`/{movie|tv}/{id}/images`) وعرضه فوق البانر الرئيسي فقط مع تسخين متوازٍ لأول 6 أعمال واختيار الغلاف النظيف تلقائياً عند توفر الشعار، وتعديل تأطير البطاقات الجانبية لتصبح مستقيمة وقريبة تماماً مثل التصميم المرجعي.
- [x] **2. إزالة كاملة للإيموجيات في كامل التطبيق واستبدالها بأيقونات 3D وVector احترافية (`WatchRoomActivity.kt`, `activity_watch_room.xml`, `ReyzoAiActivity.kt`, `activity_player.xml`, `strings.xml`):**
  - استبدال تفاعلات المشاهدة الجماعية الثمانية والتفاعلات الطائرة بأيقونات ثلاثية الأبعاد حقيقية عالية الدقة (`ic_react_*.webp`, `ic_onb_3d_*.webp`) مع توافق كامل للـ WebSocket، وتنظيف شامل للنصوص والأزرار في جميع الواجهات واللغات الثلاث (AR/FR/EN) واستبدالها بـ 13 أيقونة Vector حادة (`ic_ui_*.xml`).
- [x] **3. مركز التحميلات الكامل بأسلوب Netflix + محرك تحميل حقيقي موثوق (`DownloadsActivity.kt`, `MovieDownloadManager.kt`, `SessionManager.kt`, `ContentDetailActivity.kt`, `ProfileSettingsActivity.kt`):**
  - بناء شاشة كاملة للتحميلات (`DownloadsActivity`) بخلفية التطبيق الموحدة (`wt_bg_screen`) وبطاقات Dark Smoked Frosted: شريط مساحة تخزين ثلاثي الأجزاء، تبويبات (الكل / أفلام / مسلسلات / قيد التحميل)، تجميع ذكي لحلقات المسلسلات بأسلوب Netflix (`S01 • E01`)، عرض سرعة وتقدّم التحميل الحقيقي، حفظ تلقائي للبوستر والترجمة المفضلة للعمل بدون إنترنت، وتحديث نافذة التحميل داخل الفيلم بدعم الكشف التلقائي لروابط HLS المخفية ومحاولة السيرفرات المتعددة.
- [x] **4. واجهة انقطاع الإنترنت الذكية في الرئيسية (`fragment_home.xml`, `AppSectionsFragments.kt`):**
  - عند فتح التطبيق بدون إنترنت تظهر شاشة أنيقة موحدة الخلفية تخبر المستخدم بعدم وجود اتصال مع معاينة فورية للأفلام المحمّلة الجاهزة وزر مباشر **"الذهاب إلى التحميلات"** وزر إعادة المحاولة، بالإضافة لاستعادة تلقائية فورية للرئيسية بمجرد عودة الإنترنت عبر `ConnectivityManager.NetworkCallback`.
- [x] **5. الاسم الخارجي الرسمي للتطبيق (`AndroidManifest.xml`, `values*/strings.xml`):**
  - توحيد اسم التطبيق الخارجي على الهاتف والتلفاز بالكامل إلى **`Reyzo TV`** في جميع اللغات.

---

## Reyzo TV v3.6.1 (`versionCode = 52`) — Global RTL/LTR Layout Fix, Cinema Nav Vignette, Watch Together Visual Polish, Profile/AI Luxury Upgrade & Downloads Quick Settings COMPLETED ✅
- **Date:** 2026-12-27
- **Branch:** `cleanup/restructure`
- **Lean `arm64-v8a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.6.1/REYZO-v3.6.1-arm64-v8a.apk`
- **Lean `armeabi-v7a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.6.1/REYZO-v3.6.1-armeabi-v7a.apk`
- **Universal APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.6.1/REYZO-v3.6.1.apk`
- [x] **1. إصلاح شامل لاتجاه الواجهات (RTL/LTR) في كامل التطبيق (`MainActivity.kt`, `ProfileFragment.kt`, `ProfileSettingsActivity.kt`):**
  - فرض `LocaleHelper.applyLayoutDirection(this)` صراحةً في `MainActivity` و`ProfileFragment` و`ProfileSettingsBinder` لحل مشكلة انقلاب واجهة الحساب (`Compte` / `Profile`) إلى اليمين عند اختيار الفرنسية أو الإنجليزية على هواتف ذات لغة نظام عربية، مع ضمان اتجاه صحيح لجميع الأسهم والعناصر.
- [x] **2. تدرّج سينمائي سفلي خلف شريط التنقل العائم (`activity_main.xml`, `bg_nav_bottom_vignette.xml`, `MainActivity.kt`):**
  - إضافة تدرّج سفلي داكن ناعم (`bottomNavVignette`) خلف `floatingBottomBar` ليختفي المحتوى بسلاسة أثناء التمرير بدون تداخل بصري مع الشريط العائم، مع مزامنة تلقائية لحالة الإظهار والإخفاء.
- [x] **3. ترقية بصرية شاملة لواجهة المشاهدة الجماعية (`WatchRoomAdapters.kt`, `WatchRoomActivity.kt`, `WatchLobbyManager.kt`, `activity_watch_room.xml`, `wt_bg_party_pill_glass.xml`, `wt_bg_offline_dot_cutout.xml`):**
  - عرض الشعارات الحقيقية الدائرية للقنوات في قسم `Matchs & Chaînes en direct` عبر Glide مع شارة `LIVE` حادة بدون أي رموز نصية.
  - حذف التكرار المزدوج لزر الانضمام بالكود (`btnHeroJoinCode`) وتكثيف البطاقة الترحيبية لتظهر بوسترات `Idées de soirée` بوضوح أكبر.
  - إعادة تموضع شارة التقييم الزجاجية في الزاوية العلوية للبطاقات لحماية عناوين البوسترات، وترقية زر `Party` لتدرّج قرمزي مع أيقونة تشغيل Vector وحركة `AnimUtils.attachPressBounce`.
  - ترقية شريط الأصدقاء بشارة `LIVE` حمراء لمن داخل غرفة ونقطة رمادية هادئة لمن هو غير متصل.
- [x] **4. ترقية صفحة الحساب وبطاقة `REYZO AI` (`fragment_profile_settings.xml`, `ProfileSettingsActivity.kt`, `ic_ai_sparkle.xml`, `values*/strings.xml`):**
  - استبدال الرمز النصي `✦` في بطاقة `REYZO AI` بأيقونة Vector ثنائية النجوم (`ic_ai_sparkle.xml`) مع عنوان نظيف وشريط تقدّم مصغّر يوضح الرصيد المتبقي (`50/50`) ديناميكياً.
  - إزالة تكرار رقم الإصدار أسفل «الدعم الفني وحول التطبيق» واستبداله بوصف مفيد مترجم بـ 3 لغات، مع توحيد اسم الإصدار في التذييل إلى `Reyzo TV • v3.6.1`.
  - تلوين وتناسق أيقونات الإعدادات بألوان سينمائية هادئة تميّز كل قسم بصرياً مع الحفاظ على هوية OLED الداكنة.
- [x] **5. ترقية مركز التحميلات وإضافة إعدادات التحميل الذكي (`DownloadsActivity.kt`, `MovieDownloadManager.kt`):**
  - توحيد تصميم أزرار الفلترة مع أزرار Watch Together القرمزية (`wt_bg_chip_active` / `wt_bg_chip_inactive`).
  - عرض السعة الإجمالية للهاتف في شريط التخزين (`Libre : XX GB / 128 GB`) مع شريط قرمزي متدرّج بسمك `8dp`.
  - إضافة زر ونافذة **إعدادات التحميل الذكي** (خيار **التحميل عبر Wi-Fi فقط** المُفعّل فعلياً داخل `MovieDownloadManager` + اختيار جودة التحميل المفضلة `Auto / 1080p / 720p / 480p`) مع شارة ملخصة سريعة داخل بطاقة التخزين.

---

## Reyzo TV v3.7.0 (`versionCode = 53`) — Reyzo Reels Trailer Feed, Watch Party Match Game, Daily Live Match Center, Netflix Top 10, Coming Soon & Notify Me, Next-Episode Auto-Countdown, Cloud Sync & Cinephile Stats COMPLETED ✅
- **Date:** 2026-12-27
- **Branch:** `cleanup/restructure`
- **Lean `arm64-v8a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.0/REYZO-v3.7.0-arm64-v8a.apk`
- **Lean `armeabi-v7a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.0/REYZO-v3.7.0-armeabi-v7a.apk`
- **Universal APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.0/REYZO-v3.7.0.apk`
- [x] **1. تغذية تريلرات عمودية بملء الشاشة — `Reyzo Reels` (`TrailersReelsActivity.kt`, `OttRepository.kt`, `fragment_home.xml`, `AppSectionsFragments.kt`, `ic_reels_clapper.xml`):**
  - إضافة زر **Reels** في الهيدر العلوي للرئيسية يفتح تغذية عمودية سريعة (`ViewPager2`) لتريلرات الأفلام والمسلسلات من TMDB YouTube مع فلاتر فورية (`رائج / أفلام / مسلسلات / أكشن / أنمي`)، مشغّل واحد معاد التدوير للصفحة النشطة فقط (بدون تداخل صوتي أو استنزاف للذاكرة)، وشريط إجراءات جانبي (`شاهد الآن`، `Watch Party` مباشر، `قائمتي`، `الصوت`، `مشاركة`).
- [x] **2. لعبة اختيار فيلم السهرة التفاعلية — `Watch Party Match` (`WatchPartyMatchSheet.kt`, `WatchLobbyManager.kt`, `activity_watch_room.xml`):**
  - بطاقات أفلام قابلة للسحب يميناً (`LIKE`) ويساراً (`PASS`) مع إمالة واقعية ورمز جلسة ثنائي (`#XXXX`) لمزامنة نفس ترتيب البطاقات مع صديقك، وشاشة فوز تطلق غرفة **Watch Party** فوراً بالفيلم المختار.
- [x] **3. مركز المباريات اليومي داخل `Live TV` (`MatchCenterManager.kt`, `LiveTvFragment.kt`, `fragment_live_tv.xml`, `ic_match_ball.xml`):**
  - جلب جدول مباريات اليوم المباشرة والقادمة مع شعارات الفرق الرسمية والنتائج الحية بتوقيت جهاز المستخدم تلقائياً، وربط كل مباراة بأفضل قناة رياضية متوفرة مع زر **«شاهد البث»** وزر **«سهرة جماعية (Watch Party)»** بضغطة واحدة.
- [x] **4. صف `Top 10` بأسلوب Netflix + قسم `قادم قريباً وذكّرني` (`HomeShowcaseSections.kt`, `AppSectionsFragments.kt`, `SessionManager.kt`, `MainActivity.kt`):**
  - صف **Top 10** في الرئيسية بأرقام ضخمة سينمائية متداخلة على البوسترات، وصف **قادم قريباً** للأفلام القادمة مع تواريخ الإصدار الحقيقية وزر **«ذكّرني»** التفاعلي الذي يطلق إشعاراً محلياً عبر `ReyzoNotificationCenter` عند حلول موعد الإصدار.
- [x] **5. عدّ تنازلي تلقائي 5 ثوانٍ للحلقة التالية (`MovieInlinePlayerController.kt`):**
  - ترقية زر الحلقة التالية ليعمل بعدّ تنازلي حي (`5 → 4 → 3 → 2 → 1`) عند انتهاء الحلقة مع إمكانية التشغيل الفوري بضغطة واحدة.
- [x] **6. المزامنة السحابية للمفضلة وسجل المشاهدة + بطاقة `الملف السينمائي والشارات` (`SessionManager.kt`, `LoginActivity.kt`, `ProfileSettingsActivity.kt`, `fragment_profile_settings.xml`):**
  - مزامنة تلقائية في الخلفية للمفضلة وسجل المشاهدة (`cloudFavorites`, `cloudHistory`) واستعادتها تلقائياً عند تسجيل الدخول على أي جهاز جديد، مع بطاقة **الملف السينمائي** في صفحة الحساب تعرض ساعات المشاهدة والشارات المكتسبة (`عاشق السينما`، `مدمن مسلسلات`، `مشاهد أوفلاين`، `ذوق رفيع`...).

---

## Reyzo TV v3.7.1 (`versionCode = 54`) — Chromeless Full-Bleed Cinema Reels, Clean Home Reels Strip + Hero Button, Fixed Full-Screen Match de Soirée inside Friend Menu & Silent Background Delta Pre-Patching COMPLETED ✅
- **Date:** 2026-12-27
- **Branch:** `cleanup/restructure`
- **Lean `arm64-v8a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.1/REYZO-v3.7.1-arm64-v8a.apk`
- **Lean `armeabi-v7a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.1/REYZO-v3.7.1-armeabi-v7a.apk`
- **Universal APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.1/REYZO-v3.7.1.apk`
- [x] **1. إعادة تصميم كاملة لـ `Reyzo Reels` بدون أي أزرار أو شعارات YouTube (`TrailersReelsActivity.kt`):**
  - تحويل التريلرات لعرض عمودي سينمائي **9:16 يملأ الشاشة بالكامل (Edge-to-Edge)** مع خيار تبديل سريع لـ `16:9` نظيف، قص ذكي يخفي شريط وعنوان وشعار واقتراحات YouTube نهائياً، ستارة بوستر تتلاشى لحظة بدء الفيديو فعلياً، لمسة واحدة للإيقاف/التشغيل، لمسة مزدوجة للإعجاب مع نبضة قلب، وشريط تقدّم قرمزي نحيف في الأسفل.
- [x] **2. نقل زر Reels لمكان فخم ونظيف في الرئيسية (`fragment_home.xml`, `HomeShowcaseSections.kt`, `AppSectionsFragments.kt`):**
  - تنظيف الهيدر العلوي للرئيسية بالكامل، ونقل زر Reels لدائرة زجاجية متناغمة بجانب زر القلب في البانر الرئيسي + إضافة **شريط قصص Reels عمودية (9:16)** داخل الرئيسية يفتح أي تريلر مباشرة بضغطة واحدة.
- [x] **3. إصلاح كامل لـ `Match de soirée` ودمجه مباشرة داخل قائمة الصديق بدون كود (`WatchPartyMatchSheet.kt`, `WatchRoomDialogs.kt`, `WatchLobbyManager.kt`):**
  - تحويل Match de soirée لنافذة OLED كاملة بدون أي تعارض سحب، مع تحميل تلقائي للكتالوج، وإضافته مباشرة داخل القائمة التي تظهر عند الضغط على أيقونة أي صديق في أعلى المشاهدة الجماعية بمزامنة تلقائية يومية وإرسال دعوة فورية للغرفة بمجرد اختيار الفيلم (بدون إدخال أي كود).
- [x] **4. التجهيز الصامت للتحديثات في الخلفية + المزامنة المباشرة من GitHub بدون الحاجة للوحة التحكم (`InAppUpdater.kt`, `OttRepository.kt`, `MainActivity.kt`):**
  - إضافة `prefetchSilentUpdateInBackground` لتنزيل ملف الفرق الصغير (`~3 MB`) ودمجه عبر Native `bspatch` والتحقق من `SHA-256` صامتاً في الخلفية بدون أي إزعاج، ليصبح التثبيت فورياً (`0.1s`) بضغطة واحدة، بالإضافة لاكتشاف الإصدارات الجديدة تلقائياً مباشرة من `update-manifest.json` على GitHub Releases.

---

## Reyzo TV v3.7.2 (`versionCode = 55`) — Guaranteed Live Video Playback in Reyzo Reels, Polished Friend Quick Action Sheet & Direct Live TV Match Watch Party COMPLETED ✅
- **Date:** 2026-12-27
- **Branch:** `cleanup/restructure`
- **Lean `arm64-v8a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.2/REYZO-v3.7.2-arm64-v8a.apk`
- **Lean `armeabi-v7a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.2/REYZO-v3.7.2-armeabi-v7a.apk`
- **Universal APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.2/REYZO-v3.7.2.apk`
- [x] **1. إصلاح تشغيل الفيديو الحقيقي داخل `Reyzo Reels` 100% (`TrailersReelsActivity.kt`):**
  - استبدال `YT.Player` (الذي كان يعلّق على ستارة البوستر الثابتة) بتضمين `youtube-nocookie.com/embed` المباشر المضمون مع `controls=0` + قص 9:16 يملأ الشاشة بالكامل بدون أزرار YouTube، مع تصفية متوازية تعرض فقط الأعمال التي تملك تريلر فيديو حقيقي على TMDB، وتحكم أصلي عبر `postMessage` (لمسة إيقاف/تشغيل، لمسة مزدوجة إعجاب، وكتم فوري).
- [x] **2. تحسين وتنسيق قائمة الصديق المنبثقة (`WatchRoomDialogs.kt`):**
  - إصلاح تلاصق الأزرار داخل `showFriendQuickActionSheet` وتحويل خيار `Match de soirée` لبطاقة زجاجية داكنة أنيقة بأيقونة متوهّجة ووصف واضح ومسافات متوازنة.
- [x] **3. إصلاح فتح `Watch Party` من داخل «مباريات اليوم» (`LiveTvFragment.kt`, `WatchRoomActivity.kt`, `MatchCenterManager.kt`):**
  - إنشاء غرفة `LIVE` مباشرة برابط القناة الرياضية وتمرير `EXTRA_ROOM_CODE` وإيقاف مشغّل الخلفية، بالإضافة لاعتماد روابط البث المباشر في `WatchRoomActivity` حتى لا تظهر نافذة «اختر ماذا تشاهد» فوق البث المباشر أبداً.

---

## Reyzo TV v3.7.3 (`versionCode = 56`) — Instant TikTok-Style Reels (16:9 Default, Clean Chrome & Auto-Skip), Floating AI Orb, Zero-Panel Silent Auto-Updates, Online Friends Presence & Stability COMPLETED ✅
- **Date:** 2026-12-27
- **Branch:** `cleanup/restructure`
- **Lean `arm64-v8a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.3/REYZO-v3.7.3-arm64-v8a.apk`
- **Lean `armeabi-v7a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.3/REYZO-v3.7.3-armeabi-v7a.apk`
- **Universal APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.3/REYZO-v3.7.3.apk`
- **Verified Original Keystore SHA-1:** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- [x] **1. ترقية شاملة لـ `Reyzo Reels` (`TrailersReelsActivity.kt` v4):**
  - جعل حجم **`16:9`** هو الأساسي والافتراضي و**`9:16`** اختياري عبر زر التبديل.
  - إزالة كاملة لأيقونات YouTube الوسطى (`|< || >|`) والمقبض الأبيض السفلي (`___`) باستخدام YouTube IFrame API + تأخير كشف الفيديو حتى يبدأ الإطار الفعلي (`>0.28s`) + قص دقيق لإطار الفيديو + غطاء نظيف عند الإيقاف المؤقت.
  - حذف تلقائي واستباقي للفيديوهات المعطلة أو المحجوبة جغرافياً (فحص `oEmbed` المتوازي + حذف فوري عند `onError` للأكواد `100/101/150/2/5` أو انتهاء مهلة التشغيل `5.8s`).
  - سحب سلس وفوري مثل TikTok عبر **Dual Warm WebView Pool** يجهّز الفيديو التالي صامتاً في الخلفية ليبدأ لحظياً عند السحب.
- [x] **2. تبديل مواقع أزرار `Reels` و`✦ REYZO AI` (`fragment_home.xml`, `activity_main.xml`, `MainActivity.kt`, `AppSectionsFragments.kt`):**
  - نقل زر **`Reels`** بأسلوب زجاجي قرمزي إلى أعلى الصفحة الرئيسية مكان زر الذكاء الاصطناعي.
  - تحويل **`✦ AI`** إلى زر عائم حيوي وأنيق في الأسفل على اليمين (`fabReyzoAiContainer`) بهالة متوهّجة نابضة وحركة طفو ناعمة ودعم D-Pad، يختفي تلقائياً مع الكيبورد وملء الشاشة.
- [x] **3. إصلاح التحديث الصامت التلقائي بدون الحاجة للبانل (`reyzo-api/src/admin.js`, `OttRepository.kt`, `SessionManager.kt`, `InAppUpdater.kt`, `MainActivity.kt`):**
  - مزامنة تلقائية في `reyzo-api` مع `update-manifest.json` من GitHub Releases وتحديث D1 تلقائياً كل 3 دقائق بدون فتح لوحة التحكم.
  - حماية بيانات الإصدار الأحدث في `SessionManager` وتطوير `InAppUpdater.prefetchSilentUpdateInBackground` ليدعم Delta Patch + fallback للـ APK الخفيف وإشعار فوري عند جاهزية التثبيت (`0.1s`).
- [x] **4. إصلاح إعادة تشغيل التطبيق والخروج المفاجئ (`SplashActivity.kt`, `PrimeOttApp.kt`, `MainActivity.kt`, `AndroidManifest.xml`):**
  - إضافة حارس `!isTaskRoot` في `SplashActivity` لمنع إعادة تشغيل التطبيق عند العودة من الخلفية عبر الأيقونة، ومنع استدعاء `setApplicationLocales` غير الضروري في `PrimeOttApp`، وحفظ/استعادة التبويب النشط في `MainActivity`، وتوسيع `configChanges`، وتحويل coroutines إلى `lifecycleScope` محمي بـ `runCatching`.
- [x] **5. إصلاح لعبة `Match de soirée` (`WatchPartyMatchSheet.kt`):**
  - إلغاء اختيار العنصر الأخير دائماً (`likedMovies.last()`) واستبداله باختيار عشوائي عادل من بين الإعجابات، مع شريط مصغّر أسفل الفائز يسمح بالتبديل بين جميع الأفلام التي أعجب بها المستخدم بضغطة واحدة.
- [x] **6. إصلاح ظهور الأصدقاء المتصلين (Online Friends) (`reyzo-api/src/index.js`, `PrimeOttApp.kt`, `FriendsManager.kt`):**
  - نقل نبض الحضور إلى `PrimeOttApp` ليبقى المستخدم Online أثناء تصفح كل الشاشات والأفلام والريلز، وتوسيع مهلة الحضور في `PresenceHubDO` من `22s` إلى `75s` مع مطابقة case-insensitive لأسماء المستخدمين وربط JWT في `/friends/heartbeat` و`/friends/list`، ونشر `reyzo-api` على Cloudflare Workers.

---

## Reyzo TV v3.7.4 (`versionCode = 57`) — Zero-Bezel Reyzo Reels (No `||` Icon on Entry/Swipe + Bottom Progress Bar) & Unstoppable REYZO AI Engine COMPLETED ✅
- **Date:** 2026-12-27
- **Branch:** `cleanup/restructure`
- **Lean `arm64-v8a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.4/REYZO-v3.7.4-arm64-v8a.apk`
- **Lean `armeabi-v7a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.4/REYZO-v3.7.4-armeabi-v7a.apk`
- **Universal APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.4/REYZO-v3.7.4.apk`
- **Verified Original Keystore SHA-1:** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- [x] **1. إزالة علامة `||` الدائرية نهائياً عند دخول الريلز وعند السحب (`TrailersReelsActivity.kt` v5):**
  - إبقاء المشغّل الاحتياطي `preloadSlot` يعمل صامتاً بدون `pauseVideo()` حتى يتجاوز مهلة إشعار YouTube (`1.65s`) في الخلفية؛ وعند السحب يتم التبديل وإلغاء الكتم مباشرة بدون انتقال `pause -> play` (صفر علامة `||` وتشغيل فوري `<100ms`).
  - للفيديو الأول: تأخير كشف الفيديو حتى `t >= 1.65s` مع حركة Ken Burns ناعمة على البوستر + إضافة شريط تقدّم سينمائي قرمزي رفيع في الأسفل ودعم أزرار Up/Down لـ Android TV.
- [x] **2. إصلاح محرّك `REYZO AI` ليصبح يعمل 100% دائماً بدون توقف (`reyzo-api/src/ai.js`, `ReyzoAiActivity.kt`):**
  - معالجة استنفاد حصة Cloudflare Workers AI اليومية المجانية (`10,000 neurons/day` — خطأ `4006`) عبر: (1) ترتيب النماذج الأوفر في الاستهلاك بـ 15× (`llama-3.2-3b-instruct` أولاً)، (2) تحويل توصيات `for_you` لـ TMDB مع كاش 12 ساعة (0 neurons)، (3) إضافة محرّك ذكي مدمج يعمل دائماً (**Smart Cinema + Wikipedia Plot Search + D1 Live TV + Smart Detail Summary**) بحيث لا يظهر خطأ «المساعد غير متوفر» أبداً.
  - إصلاح خطأ `loadAppConfigMap` في مسار التفريغ الصوتي `/api/ai/transcribe`.
  - تحسين واجهة محادثة `ReyzoAiActivity`: إصلاح تمدد فقاعة رسائل المستخدم لتأخذ عرضها الطبيعي بتناسق عصري، محاذاة تلقائية RTL/LTR حسب لغة الرسالة، ومنع إرسال رسائل رموز فارغة مثل `.`.

---

## Reyzo TV v3.7.5 (`versionCode = 58`) — Panel-Controlled Home Background Mode, Sculpted Top 10 Numerals, Luxury Alexandria Typography, Smart 4K Live TV Failover, True Future Coming Soon & Resumable Foreground Background Downloads COMPLETED ✅
- **Date:** 2026-12-27
- **Branch:** `cleanup/restructure`
- **Lean `arm64-v8a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.5/REYZO-v3.7.5-arm64-v8a.apk`
- **Lean `armeabi-v7a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.5/REYZO-v3.7.5-armeabi-v7a.apk`
- **Universal APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.5/REYZO-v3.7.5.apk`
- **Verified Original Keystore SHA-1:** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- [x] **1. التحكم المباشر في خلفية الرئيسية من لوحة التحكم (`reyzo-api/src/admin.js`, `reyzo-admin/`, `SessionManager.kt`, `OttRepository.kt`, `MainActivity.kt`):**
  - الحفاظ الكامل على الخلفية الديناميكية التي تتغير تلقائياً مع البانر وكل فيلم، وإضافة خيار **`home_bg_mode`** في لوحة التحكم (`dynamic` مقابل `static` بخلفية Reyzo الداكنة الموحدة مثل Live TV و Watch Together) مع نشر مباشر لـ `reyzo-api` و`reyzo-admin`.
- [x] **2. إعادة تصميم أرقام `Top 10 on Reyzo` بأسلوب سينمائي فاخر (`HomeShowcaseSections.kt`, `reyzo_display_numeral.ttf`):**
  - بناء `Top10SculptedRankView` على Canvas بخط `Anton` السينمائي وتدرّجات معدنية منحوتة (ذهبي ملكي للمركز `#1`، قرمزي لامع للمركزين `#2–#3`، وفضي بلاتيني لبقية المراكز) بدون أي قص للأرقام بما فيها الرقم `10`.
- [x] **3. ترقية شاملة لخطوط التطبيق (`res/font/product_sans_*.ttf`, `res/values/themes.xml`, `AndroidManifest.xml`, `fragment_home.xml`):**
  - استبدال الخط البسيط بعائلة **Alexandria** الفاخرة الداعمة للعربية والفرنسية والإنجليزية بتناغم كامل مع ثيم عام `Theme.ReyzoTV` وتحديث عناوين الأقسام في الرئيسية.
- [x] **4. ذكاء اختيار جودة 4K والانتقال الفوري بين السيرفرات في `Live TV` وإخفاء زر AI (`LiveTvPlayerEngine.kt`, `MainActivity.kt`):**
  - ترقية وضع `AUTO` ليبدأ بأعلى جودة متاحة (`4K`) عند جودة الاتصال ويهبط تلقائياً فقط عند التقطيع الفعلي، مع انتقال فوري (`sur place`) من السيرفر 1 إلى السيرفر 2 بأعلى جودة يدعمها الاتصال عند توقف الرابط، وإخفاء زر الذكاء الاصطناعي العائم داخل تبويب `Live TV`.
- [x] **5. إصلاح قسم «قادم قريباً (Coming Soon)» ليعرض الأفلام القادمة فعلياً فقط (`OttRepository.kt`):**
  - إنشاء `fetchComingSoonMovies` باستعلام `/discover/movie` وتصفية صارمة `release_date > اليوم` مع عرض تاريخ الإصدار الفعلي (`dd MMM yyyy`) بدلاً من الأفلام الصادرة مسبقاً.
- [x] **6. محرك تحميل حقيقي في الخلفية مع إيقاف مؤقت واستئناف بدون فقدان التقدّم + استخراج فوري للجودات (`MovieDownloadService.kt`, `MovieDownloadManager.kt`, `DownloadsActivity.kt`, `ContentDetailActivity.kt`, `PrimeOttApp.kt`):**
  - تشغيل التحميلات داخل Android Foreground Service (`dataSync` مع أقفال CPU/Wi-Fi وإشعار حي بأزرار إيقاف مؤقت وإلغاء) حتى يستمر التحميل خارج التطبيق وبعد إطفاء الشاشة.
  - إضافة إيقاف مؤقت واستئناف حقيقي من نفس البايت (`HTTP Range`) أو نفس المقطع (`HLS`) مع حفظ المهام على القرص لاستكمالها حتى بعد إغلاق التطبيق، وتطوير استخراج الجودات في صفحة الفيلم ليعمل من أول ضغطة عبر فحص متوازٍ وتدوير تلقائي لـ 4 سيرفرات وزر إعادة محاولة فوري.

---

## Reyzo TV v3.7.6 (`versionCode = 59`) — Turbo Prime-OTT Movie Player Engine, Offline Seek Fix, Luxury El Messiri Typography, Exact Home Ordering & Full AR/FR/EN i18n, Movies-First Platforms & Calm Luxury Matches Center COMPLETED ✅
- **Date:** 2026-12-27
- **Branch:** `cleanup/restructure`
- **Lean `arm64-v8a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.6/REYZO-v3.7.6-arm64-v8a.apk`
- **Lean `armeabi-v7a` APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.6/REYZO-v3.7.6-armeabi-v7a.apk`
- **Universal APK:** `https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/download/v3.7.6/REYZO-v3.7.6.apk`
- **Verified Original Keystore SHA-1:** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73`
- [x] **1. محرّك تشغيل أفلام فائق السرعة بأسلوب Prime OTT (`PrimeVodExtractor.kt`, `ContentDetailActivity.kt`, `MovieInlinePlayerController.kt`, `PrimePlayerEngine.kt`):**
  - إزالة الانتظار المتسلسل لـ TMDB وPanel قبل بدء المسح: إطلاق قائمة السيرفرات المدمجة وسباق الاستخراج المباشر (`VixSrc`, `MultiEmbed`, وروابط VIP من لوحة التحكم `/api/v2/vod-stream`) فوراً عند `t = 0ms`، مع إطلاق الـ Dual-WebView Race بعد `160ms` فقط لإقلاع الفيلم في **~2–3 ثوانٍ** وبأعلى جودة (`initialBitrateEstimate = 10 Mbps`, `bufferForPlaybackMs = 200ms`).
  - عرض مراحل التشغيل المباشرة بوضوح (`Fetching data...` ← `Scanning servers...` ← `Starting REYZO... • N servers found • Scanning more...` بالعربية والفرنسية والإنجليزية)، ومواصلة اكتشاف 2–3 سيرفرات إضافية سريعة في الخلفية مع شارة «جاهز / Fast» داخل قائمة السيرفرات.
  - حماية تلقائية ضد المقاطع القصيرة الوهمية (مثل 15:02 لفيلم مدته ساعتان) والترقية الصامتة الفورية من SD إلى HD/FHD عند توفرها.
- [x] **2. إصلاح جذري للتقديم والتأخير (±15ث والسحب اليدوي) في مشغل الأوفلاين (`PrimePlayerEngine.kt`, `MovieInlinePlayerController.kt`, `MovieDownloadManager.kt`):**
  - إصلاح خطأ تصنيف الملفات المحلية `.ts` كقنوات بث مباشر في `isLiveStreamUrl` وتجاوز `SimpleCache` للملفات المحلية (`file://` و`content://`).
  - بناء غلاف `SeekGuaranteedTsExtractor` (بنافذة بحث PCR `4MB` + خطة طوارئ `ConstantBitrateSeekMap` بمحاذاة 188 بايت عبر `MediaMetadataRetriever`) ليعمل التقديم/التأخير والسحب اليدوي 100% حتى على الأفلام المحمّلة سابقاً، بالإضافة إلى تحويل سريع بدون إعادة ترميز (`MediaMuxer` Lossless Remux) من `.ts` إلى `.mp4` لكل التحميلات الجديدة.
- [x] **3. ترقية شاملة لخطوط التطبيق إلى خط `El Messiri` الفاخر (`res/font/product_sans_*.ttf`, `res/values/themes.xml`):**
  - اعتماد عائلة **El Messiri** السينمائية الفاخرة بأوزانها الثلاثة (`Medium 500` / `SemiBold 600` / `Bold 700`) بدعم كامل لـ 587 محرفاً (العربية + الفرنسية بكامل الحركات `é,è,ê,à,ç` + الإنجليزية).
- [x] **4. إعادة ترتيب أقسام الرئيسية + تعريب وفرنسة كاملة + أيقونة Vector للمفضلة (`fragment_home.xml`, `item_home_section_row.xml`, `fragment_vod_grid.xml`, `item_genre_chip.xml`, `ic_ui_favorite_heart.xml`, `AppSectionsFragments.kt`):**
  - ترتيب الرئيسية بالضبط أسفل البانر والمنصات: **Top 10 على Reyzo** ← **مختارات REYZO AI** ← **الرائج اليوم (Trending Today)** ← **أفلام شائعة (Popular Movies)** ← **مسلسلات شائعة (Popular Series)** ← ثم متابعة المشاهدة والمفضلة وبقية الأقسام.
  - ترجمة شاملة لكل العناوين والأزرار في الرئيسية والمكتبة (`الأفلام / Films / Movies` و`المسلسلات / Séries / Series`، التصنيفات، خيارات الفرز، البحث، وسجل المشاهدة) باللغات الثلاث AR/FR/EN.
  - استبدال إيموجي القلب (`♥`) في شريحة المفضلة بأيقونة Vector مصمّمة خصيصاً (`ic_ui_favorite_heart.xml`).
- [x] **5. فتح المنصات (Netflix / Disney+ / HBO Max / ...) على تبويب «الأفلام» أولاً (`activity_streaming_platform.xml`, `StreamingPlatformHub.kt`):**
  - قلب ترتيب التبويبين ليصبح **الأفلام** أولاً ومختاراً افتراضياً (`isSeriesTab = false`) ثم **المسلسلات**.
- [x] **6. إعادة تصميم صفحة «المباريات (Matches)» في Live TV بتصميم هادئ مريح بدون أزرار حمراء مع القنوات الناقلة وتشغيل القناة المطابقة (`MatchCenterManager.kt`, `LiveTvFragment.kt`, `fragment_live_tv.xml`, `live_bg_matches_calm_pill.xml`):**
  - بناء صفحة مباريات كاملة مريحة للعين بألوان ليليّة هادئة (Slate-Indigo & Emerald — صفر أزرار حمراء) مع فلاتر (`الكل / مباشر / قادمة / انتهت`).
  - جلب الدوريات الكبرى بدقة مع استخراج القنوات الناقلة وربط كل مباراة بالقنوات الحقيقية في قائمة Live TV وتوزيع المباريات المتزامنة عبر القنوات الرياضية (`beIN 1..N`, `SSC`, `Canal+`, `DAZN`, `AD Sports`...).
  - عند الضغط على **«شاهد المباراة»** أو أي قناة ناقلة، ينتقل `LiveTvFragment` مباشرة إلى باقة القناة المحددة ويفتحها ويشغّلها فوراً.

---

## Reyzo TV Official Auto-Updating Download Website (`reyzo-web/` → Cloudflare Pages) COMPLETED ✅
- **Date:** 2026-12-27
- **Live Shareable URL:** `https://reyzo-tv.pages.dev` (Cloudflare Pages project `reyzo-tv`)
- **Evergreen Direct Download Gateway (302 → Latest Universal APK):** `https://reyzo-api.reyzo-app.workers.dev/download/latest`
- **Public Live Stats API:** `https://reyzo-api.reyzo-app.workers.dev/api/site/stats`
- **Source Directory:** `reyzo-web/` (`index.html`, `styles.css`, `app.js`, `_headers`, `assets/`)
- **Ultra-Minimal Download-Only Design (Universal APK Only + Telegram):**
  - تصميم سينمائي داكن فائق البساطة في بطاقة مركزية واحدة بدون أي نصوص زائدة: أيقونة Reyzo TV بهالة متوهجة + رقم أحدث إصدار وحجمه + عدّاد تحميلات حي أنيق (`↓ N`) يظهر تلقائياً عند وجود تحميلات + زر تحميل **النسخة الشاملة فقط (`REYZO-vX.Y.Z.apk`)** + زر **قناة تيليغرام الرسمية** + زر مشاركة سريع وتبديل اللغات الثلاث (**AR / FR / EN**).
  - يتحدّث تلقائياً فور إطلاق أي إصدار جديد من مصدرين متوازيين (`GitHub Releases Latest API` + `reyzo-api /api/site/stats`) بدون أي تعديل يدوي على الموقع.
- **Zero-KV Real-Time Download Analytics (D1 `site_downloads` + `reyzo-admin` Dashboard):**
  - جدول D1 جديد (`reyzo-api/migrations/007_site_downloads.sql` — مطبّق على `reyzo-db`) يسجل كل تحميل حقيقي عبر بوابة `/download/latest` مع الدولة (`cf.country`) والمدينة (`cf.city`) ونوع الجهاز (`Android / Android TV / Desktop / Tablet / iPhone`) ورقم النسخة وبصمة `ip_hash` لتمييز الأشخاص الفريدين ومنع التكرار خلال 30 ثانية.
  - لوحة تحليلات حية داخل الصفحة الرئيسية لـ **`reyzo-admin` (`https://reyzo-admin.pages.dev`)**: 4 عدادات (إجمالي التحميلات، أشخاص فريدون، اليوم، آخر 7 أيام) + مخطط بياني SVG لآخر 7 أيام + أعلى الدول بالأعلام + توزيع الأجهزة + بث حي لآخر التحميلات + زر نسخ رابط الموقع (`AR / FR / EN`).

---

## Account Verification Badges — Telegram / Instagram Style (`v3.8.2` / `versionCode = 62`) COMPLETED ✅
- **Date:** 2026-12-28
- **D1 Migration:** `reyzo-api/migrations/008_user_verification.sql` (مطبّق على `reyzo-db`: أعمدة `is_verified`, `verified_badge`, `verified_at` + فهرس `idx_users_verified`).
- **3 Official Badge Styles:**
  - `blue` (`#1D9BF0`): شارة التوثيق الزرقاء الرسمية (مثل Telegram / Instagram).
  - `gold` (`#F59E0B`): شارة التوثيق الذهبية VIP.
  - `staff` (`#E50914`): شارة فريق REYZO القرمزية.
- **Backend (`reyzo-api`):**
  - مسار التحكم الحصري للآدمن `POST /api/admin/users/:id/verify` (مع تسجيل في `audit_logs` وإرسال إشعار تهنئة تلقائي مترجم بـ AR/EN/FR للمستخدم فور توثيقه) + دعم تعديل التوثيق داخل `PATCH /api/admin/users/:id` وفلتر `status=VERIFIED` في `GET /api/admin/users`.
  - إرجاع `isVerified` / `verifiedBadge` تلقائياً في `toSafeUser`, `/friends/heartbeat` (مزامنة حيّة فورية بدون إعادة تسجيل دخول!), `/friends/search`, `/friends/list`, و`RoomHubDO` (قائمة الغرف المفتوحة، المشاركين، وفقاعات الدردشة).
- **Admin Panel (`reyzo-admin` → `https://reyzo-admin.pages.dev`):**
  - شارة SVG الرسمية بجانب اسم كل مستخدم موثّق + فلتر **«موثّق ✓»** + زر **«توثيق / موثّق»** في جدول المستخدمين يفتح نافذة اختيار شكل الشارة (أزرق / ذهبي / فريق REYZO) أو سحب التوثيق بضغطة واحدة (AR / EN / FR).
- **Android App (`REYZO v3.8.2` / `versionCode = 62`):**
  - أيقونات Vector رسمية (`ic_verified_badge_blue.xml`, `ic_verified_badge_gold.xml`, `ic_verified_badge_staff.xml`) + [`VerifiedBadgeHelper.kt`] يعرضها بتناسق مثالي (RTL/LTR) في: البروفايل والإعدادات، قائمة الأصدقاء وطلبات الصداقة والبحث، قائمة الغرف المفتوحة، شريط وقائمة المشاركين، وفقاعات الدردشة الحيّة.
- **Universal Verified Badges Everywhere + Cinematic Reels/Join Share Pages (`v3.8.3` / `versionCode = 63`):**
  - إضافة شارة التوثيق الرسمية على زاوية الصور الدائرية + بجانب الأسماء + كبسولة التوثيق الفاخرة المترجمة (`✓ فريق REYZO الرسمي` / `✓ حساب موثّق VIP` / `✓ حساب موثّق`) في: **شريط الأصدقاء الأفقي** أعلى المشاهدة الجماعية، **نافذة إجراءات الصديق السريعة**، **نافذة التفاعل مع المشاركين**، **هيدر الغرفة العلوي**، **دعوات الغرف الواردة**، **شاشة Match de soirée**، و**بطاقة البروفايل المركزية**.
  - ترقية صفحات مشاركة الروابط في `reyzo-api` (`/reel/:type/:id`, `/trailer/:type/:id`, `/movie/:id`, `/tv/:id`, `/join/:code`) بـ Open Graph كامل + **مشغّل التريلر الرسمي من YouTube مدمج داخل الصفحة** + دعم 3 لغات تلقائياً (AR/FR/EN) + زر فتح في التطبيق مع رجوع تلقائي ذكي لموقع التحميل (`S.browser_fallback_url=https://reyzo-tv.pages.dev`) + زر تحميل مباشر عبر بوابة `/download/latest` + شارة التوثيق بجانب اسم المضيف.

---

## REYZO TV v4.0.0 — Mega Feature Release (`v4.0.0` / `versionCode = 64`) COMPLETED ✅
- **Date:** 2026-12-28
- **Architecture:** 100% **Zero-KV** (Cloudflare D1 `reyzo-db` + Durable Objects `RoomHubDO` WebSockets).
- **D1 Migration:** `reyzo-api/migrations/009_v4_mega_features.sql` (مطبّق على `reyzo-db`: 4 جداول جديدة `watch_progress`, `match_predictions`, `subtitle_prefs_cache`, `referral_events` + أعمدة `now_watching_json`, `top_picks_json`, `cine_stats_json`, `invited_by`, `referral_count`, `prediction_points` على `users` و`ref_code` على `site_downloads`).
- **All 8 Mega Features Shipped & Verified:**
  1. **Match Live Mode + Goal Alert + Score Predictions & Weekly Top Predictors Leaderboard:**
     - تنبيه هدف لحظي (`⚽ GOAL!`) في مركز المباريات (`MatchCenterManager.kt`) + نافذة توقع النتيجة بنقرة واحدة (`MatchPredictionsUi.kt`) + نسب توقعات المجتمع الحية + حساب النقاط التلقائي للمباريات المنتهية (`/api/matches/resolve`) + لوحة المتصدرين الأسبوعية (`🏆`) مع شارات التوثيق والضغط لعرض الملف السينمائي.
  2. **Cloud Continue Watching Sync Across Devices:**
     - مزامنة لحظية لنقطة التوقف بين الهاتف وAndroid TV عبر جدول D1 `watch_progress` (`/api/progress`, `ReyzoV4CloudManager.kt`, `SessionManager.kt`, `MainActivity.kt`).
  3. **Smart Community Subtitles Cache:**
     - حفظ تلقائي لأفضل ترجمة تعمل بدقة لكل فيلم/حلقة في D1 (`subtitle_prefs_cache` عبر `/api/subtitles/report`) وإعطاؤها الأولوية الفورية (`★ ... REYZO Community Verified`) لكل مستخدم عبر `/api/subtitles/best` داخل `SubtitleEngine.kt`.
  4. **Cinematic Public Profile Card + Rich Presence ("Now Watching") + Top 3 Favorite Movies:**
     - بطاقة ملف سينمائي فخمة (`PublicProfileSheet.kt`) تعرض الصورة بهالة ملونة حسب التوثيق، شارة التوثيق، إحصائيات المشاهدة والنقاط، حالة «يشاهد الآن» الحية مع زر انضمام مباشر للغرفة، وقائمة «أفضل 3 أفلام» مع محرر لاختيارها من المفضلة/السجل — متاحة من قائمة الأصدقاء، المشاركين في الغرفة، ولوحة المتصدرين.
  5. **Live Watch Room Movie Polls (20s Countdown) & Live `⚽ GOAL!` Celebration Burst:**
     - تصويت حي داخل غرفة المشاهدة (`📊 Poll` للمضيف مع عدّاد 20 ثانية وتحديث فوري للأصوات عبر `RoomHubDO` WebSockets وتشغيل الفيلم الفائز تلقائياً) + زر `⚽ GOAL!` لإطلاق احتفال لحظي غير مزعج لدى جميع أعضاء الغرفة (`RoomPollAndCelebrationHelper.kt`, `WatchRoomSyncClient.kt`, `WatchRoomActivity.kt`).
  6. **Invite & Earn VIP Referral Program:**
     - روابط إحالة شخصية `https://reyzo-tv.pages.dev/?ref=@username` تُظهر شارة دعوة ذهبية أنيقة في موقع التحميل (`reyzo-web`) وتُسجَّل تلقائياً في D1 عند التحميل (`/download/latest`) + شاشة تتبع التقدم (`🎁 دعوة VIP`) داخل التطبيق (`ReyzoWrappedAndReferralSheet.kt`) + بطاقة **أفضل الداعين (Top Referrers)** مع زر منح شارة VIP الذهبية بضغطة واحدة في `reyzo-admin`.
  7. **Auto Stream Health Checker in Admin Panel:**
     - فحص تلقائي لروابط البث المباشر من سحابة Cloudflare Edge (`POST /api/admin/channels/health-check`) مع تقرير فوري للقنوات العاملة/المعطلة ومتوسط زمن الاستجابة (ms) وخيار إخفاء القنوات المعطلة تلقائياً بضغطة واحدة داخل `reyzo-admin`.
  8. **Shareable 9:16 "Reyzo Wrapped" Story Card:**
     - توليد فوري لبطاقة سينمائية عالية الدقة **`1080×1920` (9:16 PNG)** بتصميم OLED فخم (صورة البروفايل، الاسم وشارة التوثيق، ساعات المشاهدة، الأفلام، الأوسمة، وأفضل 3 أفلام + رابط `reyzo-tv.pages.dev`) ومشاركتها مباشرة عبر Android Share Sheet باستخدام `FileProvider` (`ReyzoWrappedAndReferralSheet.kt`).
- **Deployed Cloud Targets:**
  - `reyzo-api`: `https://reyzo-api.reyzo-app.workers.dev`
  - `reyzo-web`: `https://reyzo-tv.pages.dev`
  - `reyzo-admin`: `https://reyzo-admin.pages.dev`

### REYZO TV v4.0.1 — UI Luxury Polish & Referral Anti-Cheat (`v4.0.1` / `versionCode = 65`) COMPLETED ✅
- **D1 Migration:** `reyzo-api/migrations/010_referral_anti_abuse.sql` (`verified_expires_at` للتوثيق الأزرق المؤقت 30 يوماً + `device_id` على `referral_events` لمنع تكرار الحسابات الوهمية من نفس الجهاز، وإعادة احتساب `referral_count` من التسجيلات الحقيقية فقط).
- **Anti-Cheat Referral System (Real Account Signups Only + Temporary Blue Badge):**
  - إلغاء احتساب النقاط عند الضغط على رابط التحميل (تحليلات فقط في `site_downloads`).
  - تُحتسب النقطة حصراً عند **إنشاء حساب حقيقي داخل التطبيق** عبر كود الدعوة في `RegisterActivity` أو عبر `/api/referrals/claim` داخل التطبيق (مع قفل بصمة الجهاز `ANDROID_ID` + IP + مرة واحدة لكل حساب خلال 7 أيام).
  - المكافأة عند 5 حسابات مسجّلة هي **شارة التوثيق الزرقاء المؤقتة لمدة 30 يوماً** (وليست Gold VIP)، تنتهي تلقائياً بعد 30 يوماً، مع إصلاح خطأ عرض `Bravo! (1/5)` وإعادة تصميم شاشة الدعوة بالكامل بالهوية الزرقاء الرسمية.
- **Redesigned OLED Cinephile Bento Card (`fragment_profile_settings.xml` + `ProfileSettingsActivity.kt`):**
  - استبدال الزر الأحمر الصارخ والرموز الكرتونية بـ 3 بطاقات OLED Bento متناسقة بأيقونات Vector نظيفة (`Story 9:16` • `دعوة وتوثيق` • `أفضل 3`) مع معاينة الملف العام بضغطة على الهيدر.
- **Always-Visible Watch Room Interactive Bar (`activity_watch_room.xml` + `WatchRoomActivity.kt`):**
  - نقل زرّي **`تصويت فيلم (Movie Poll)`** و**`هدف! (GOAL!)`** من شريط الإيموجي المخفي إلى شريط أنيق ظاهر دائماً أعلى الدردشة داخل الغرفة.
- **Duplicate Verified Badge Fix:**
  - إزالة الشارة المكررة على زاوية الصور الدائرية في شريط الأصدقاء (`WatchLobbyManager.kt`) وبطاقات المشاركين والأصدقاء (`WatchRoomDialogs.kt`) والملف العام (`PublicProfileSheet.kt`) لتظهر شارة واحدة نظيفة بجانب الاسم فقط.

---

## REYZO v4.0.4 (`versionCode = 68`) — Email OTP Verification, Configurable Referral Badge, Gemini 2.5 Flash Upgrade, Crash & Stability Fixes COMPLETED ✅
- [x] **1. توثيق البريد الإلكتروني برمز OTP قبل فتح الحساب (`POST /auth/register/send-code` + `POST /auth/register` + `RegisterActivity.kt`):**
  - عند التسجيل بالبريد الإلكتروني يُرسل رمز تحقق من 6 أرقام عبر Brevo بقالب REYZO المترجم (AR/FR/EN، بدون `List-Unsubscribe`) مع مهلة 10 دقائق وعداد 30 ثانية لإعادة الإرسال، ولا يُفتح الحساب إلا بعد التحقق الصحيح من الرمز.
- [x] **2. التحكم الكامل من لوحة التحكم في شارة الدعوات (`referral_badge_goal` & `referral_badge_duration_days`):**
  - أُضيف قسم **«التحكم في شارة التوثيق بالدعوات»** في `reyzo-admin` لتحديد عدد المدعوين المطلوب (`1–50`) ومدة صلاحية الشارة بالأيام (`0 = دائم` أو `1–365`) مع تطبيق فوري في `reyzo-api/src/v4-features.js` و`ReyzoWrappedAndReferralSheet.kt`.
- [x] **3. ترقية REYZO AI إلى Google Gemini 2.5 Flash (`reyzo-api/src/ai.js` + `reyzo-admin`):**
  - تفعيل سلسلة نماذج `gemini-2.5-flash` (مع `thinkingBudget: 0` لسرعة فائقة وإخراج JSON كامل) ← `gemini-2.0-flash` ← `gemini-2.5-flash-lite`، ودعم حفظ مفتاح `GEMINI_API_KEY` عبر أسرار Cloudflare Workers أو من لوحة التحكم (`Write-only`).
- [x] **4. إصلاح كراش `Canvas: trying to use a recycled bitmap` من سجل الخطأ المرفق:**
  - إزالة تمرير `ivHeroPoster.drawable` المملوك لـ Glide كـ `placeholder` واستبدال `DrawableTransitionOptions.withCrossFade(...)` بـ `.dontAnimate()` في كل محولات RecyclerView (`AppSectionsFragments`, `ContinueWatchingAndMyListPages`, `StreamingPlatformHub`, `WatchRoomAdapters`).
- [x] **5. إصلاح إغلاق التطبيق عند الضغط على فيلم من مفضلة ملف شخصي آخر (`PublicProfileSheet.kt` + `ContentDetailActivity.kt`):**
  - تمرير `VodItem` الكامل عبر `ContentDetailActivity.EXTRA_VOD` مع إضافة fallback دفاعي داخل `ContentDetailActivity`.
- [x] **6. إصلاح إعادة تشغيل التطبيق تلقائياً عند الخروج والعودة (`AndroidManifest.xml`, `SplashActivity.kt`, `MainActivity.kt`):**
  - تحويل `MainActivity` إلى `singleTop` وإزالة `FLAG_ACTIVITY_CLEAR_TASK` من انتقال `SplashActivity → MainActivity` مع حارس `MainActivity.isAlive` لاستئناف نفس الجلسة فوراً دون إعادة التشغيل.
- [x] **7. توحيد لغة غرف Watch Together وتحديث السونداج (`WatchRoomUtils.kt`, `WatchRoomAdapters.kt`, `WatchLobbyManager.kt`, `WatchRoomActivity.kt`, `RoomPollAndCelebrationHelper.kt`):**
  - تعريب/ترجمة أسماء الغرف التلقائية (`غرفة X` / `Salon de X` / `X's Room`) وعبارات المحتوى الافتراضية تلقائياً حسب لغة المستخدم الحالي.
  - إخفاء النسب المئوية (`%`) من تصويت الفيلم وعرض **عدد المصوتين لكل فيلم + إجمالي عدد المصوتين (`👥`)** مع منع تكرار عدّ صوت المستخدم المحلي.

---

## REYZO v4.0.7 (`versionCode = 71`) — Zero-Stutter Watch Together Sync Engine, Live Server Extrapolation & Guest Auto IP-Native Stream COMPLETED ✅
- [x] **1. القضاء التام على تقطيع الفيديو عند الضيف في المشاهدة الجماعية (`WatchRoomActivity.kt` & `WatchRoomSyncClient.kt`):**
  - استبدال القفز القاسي (`seekTo` عند فرق `1.8s`) بمحرك مزامنة سلس يعتمد على ضبط السرعة تدريجياً (`1.04x`/`0.96x` لفرق `0.8s–2.2s` و`1.08x`/`0.92x` لفرق `2.2s–5.5s`)، مع منع أي `seekTo` قسري إلا عند فرق يتجاوز `5.5s` وبفترة تهدئة `10` ثوانٍ (`lastHardSeekAtMs`) وعدم مقاطعة `STATE_BUFFERING` أبداً.
  - التمييز بين الإجراءات الصريحة للمضيف (`explicit = true`: تقديم/ترجيع/تشغيل/إيقاف) والنبضات الدورية (`explicit = false`)، وإزالة انحراف ساعات الهواتف (`System.currentTimeMillis() - sentAt`) بتعويض شبكة ثابت (`120ms`).
  - منع تعارض مزامنة HTTP الدورية مع WebSocket اللحظي (`lastWsPlaybackSyncAtMs` لمدة `12s`)، مع تصفير فوري لفترة التهدئة عند ضغط الضيف يدوياً على زر المزامنة.
- [x] **2. استقراء التوقيت الحي على الخادم (`reyzo-api/src/index.js` — `RoomHubDO`):**
  - حفظ `playback_updated_at` داخل `RoomHubDO` واحتساب التوقيت الحي الدقيق (`+ min(25000, now - playback_updated_at)`) عند كل رد لـ `/api/watch/join` و`/api/watch/sync` حتى لا يستلم الضيف توقيتاً متأخراً بـ 3–5 ثوانٍ.
- [x] **3. تحسين سيرفر البث للضيف تلقائياً ومحلياً (`WatchRoomActivity.kt` & `PrimePlayerEngine.kt`):**
  - تفعيل `onRebufferAfterPlay` في `PrimePlayerEngine` ورفع `bufferForPlaybackAfterRebufferMs` إلى `2.5s` كوسادة أمان ضد التقطيع المتتالي.
  - عند رصد 3 تقطيعات خلال 25 ثانية عند الضيف (أو فشل رابط المضيف المرتبط بـ IP المضيف)، يقوم التطبيق تلقائياً باستخراج رابط بث خاص بجهاز وIP الضيف (`triggerGuestLocalStreamOptimization`) مع تحميل السيرفرات الاحتياطية في الخلفية وحماية `guestLocalStreamForMovieId` من الكتابة فوقه بواسطة مزامنة المضيف.
  - السماح للضيف أيضاً بتبديل السيرفر محلياً لجهازه فقط (`switchServerInRoom`) دون التأثير على بث المضيف، مع حراسة `triggerPlaybackSyncBroadcast()` لتكون للمضيف فقط.
- [x] **4. تسريع REYZO AI عبر `gemini-3.1-flash-lite` + `thinkingLevel: MINIMAL` (`reyzo-api/src/ai.js`):**
  - خفض زمن استجابة المساعد الذكي من `~12s` إلى `~1.5s–3.9s` مع سلسلة نماذج احتياطية كاملة (`gemini-3.1-flash-lite` → `gemini-3-flash-preview` → `gemini-3.5-flash-lite` → `gemini-3.5-flash`).

---

## REYZO v4.0.8 (`versionCode = 72`) — Watch Room Verified Badges on Long Names & Bluetooth Headset Audio Routing Fix COMPLETED ✅
- [x] **1. إظهار شارة التوثيق دائماً لأصحاب الأسماء الطويلة داخل الغرفة (`VerifiedBadgeHelper.kt`, `WatchRoomActivity.kt`, `WatchRoomAdapters.kt`):**
  - في شريط دوائر الحاضرين (`renderParticipantsCircles`): نقل شارة التوثيق إلى **الزاوية العلوية لصورة العضو** (`createCornerBadgeView`) مع عرض **الاسم الأول فقط** (`extractFirstName`) أسفل الدائرة حتى لا تنقص الشارة أبداً مهما طال الاسم.
  - في فقاعات الدردشة (`ChatAdapter`)، قائمة الحاضرين (`ParticipantsAdapter`)، وبطاقات الغرف (`ActiveRoomsAdapter`): ترقية `VerifiedBadgeHelper.applyNameWithBadge` لتثبيت شارة التوثيق عبر `setCompoundDrawablesRelative` (`drawableEnd`) على النصوص أحادية السطر (`ellipsize = END`) بحيث تبقى الشارة ظاهرة دوماً بجانب الاسم ولا يقصّها الاقتطاع (`…`).
- [x] **2. إصلاح خروج الصوت من سماعات الهاتف عند دخول الغرفة بسماعات بلوتوث (`VoiceChatManager.kt`, `WatchRoomActivity.kt`, `AndroidManifest.xml`):**
  - إيقاف فرض `MODE_IN_COMMUNICATION` و`isSpeakerphoneOn = true` عند دخول الغرفة أثناء كتم المايك (الوضع الافتراضي)، والإبقاء على `MODE_NORMAL` + `USAGE_MEDIA` ليبقى صوت الفيلم والدردشة داخل سماعات البلوتوث (`A2DP Stereo Hi-Fi`) أو السماعة السلكية فوراً بدون الحاجة لإطفاء البلوتوث وإعادة تشغيله.
  - تفعيل التوجيه الذكي عند فتح المايك للتحدث (`setCommunicationDevice` لـ `BLE/SCO` على Android 12+ و`startBluetoothSco` على Android 7–11 مع إذن `BLUETOOTH maxSdkVersion=30`)، وعدم تفعيل مكبر صوت الهاتف إلا عند غياب أي سماعة متصلة.
  - إضافة `AudioDeviceCallback` حي لمراقبة توصيل/فصل السماعات داخل الغرفة لحظياً، واستعادة `MODE_NORMAL` تلقائياً عند كتم المايك أو مغادرة الغرفة.

---

## Automated Official-Key APK Signing & Release CI/CD (GitHub Actions) COMPLETED ✅
- **Workflow File:** `.github/workflows/release-apk.yml` (**Build & Publish Signed REYZO APK**)
- **Verified Original Keystore SHA-1 Gate:** `7E:A8:94:FD:45:B8:01:C2:E5:1B:1C:00:69:A3:9F:EB:8C:23:71:73` (الـ workflow يتحقق تلقائياً عبر `apksigner` ويفشل فوراً إذا لم تطابق البصمة المفتاح الأصلي).
- **Configured GitHub Repository Secrets (Encrypted — غير موجودة في الكود المصدري إطلاقاً):**
  1. `REYZO_KEYSTORE_B64`
  2. `REYZO_STORE_PASSWORD`
  3. `REYZO_KEY_ALIAS`
  4. `REYZO_KEY_PASSWORD`
  5. `GOOGLE_WEB_CLIENT_ID`
- **دليل إصدار نسخة جديدة رسمياً (لإسلام أو أي مطوّر على المستودع):**
  1. **رفع رقم الإصدار ودفع الكود:**
     - افتح `app/build.gradle.kts` وارفع `versionCode` (مثلاً `30`) و`versionName` (مثلاً `"3.3.1"`).
     - نفّذ `git add` و`git commit` و`git push origin cleanup/restructure`.
  2. **تشغيل البناء والتوقيع التلقائي (بطريقتين — اختر الأنسب):**
     - **الطريقة أ (الأسرع عبر Git Tag):**
       ```bash
       git tag v3.3.1
       git push origin v3.3.1
       ```
     - **الطريقة ب (يدوياً من واجهة GitHub بدون Terminal):**
       - افتح **Actions** → **Build & Publish Signed REYZO APK** → **Run workflow**.
       - اختر الفرع **`cleanup/restructure`** (يمكنك ترك حقل `tag` فارغاً ليقرأ `versionName` تلقائياً من `app/build.gradle.kts`، وإضافة `release_notes` اختيارياً) ثم اضغط **Run workflow**.
  3. **تحديث لوحة التحكم (`reyzo-admin`) بضغطة واحدة:**
     - انتظر دقيقتين حتى يكتمل الـ workflow وينشر ملف `REYZO-vX.Y.Z.apk` الموقّع رسمياً على **GitHub Releases**.
     - افتح https://reyzo-admin.pages.dev → **إعدادات التطبيق** → اضغط **«جلب آخر إصدار من GitHub»** ثم **«فحص الرابط (Test APK)»** ثم **حفظ**.
- **تنبيه أمني:** لا ترفع أبداً ملف `.keystore` أو `.jks` أو `secrets.properties` إلى Git؛ جميع الأسرار محمية داخل **GitHub Repository Secrets** وتُفك مؤقتاً أثناء البناء فقط ثم تُحذف تلقائياً (`if: always()`).


