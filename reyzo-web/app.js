(() => {
  "use strict";

  const REPO = "makhloufadel2002-dotcom/PrimeOTT";
  const GITHUB_LATEST_API = `https://api.github.com/repos/${REPO}/releases/latest`;
  const REYZO_API_BASE = "https://reyzo-api.reyzo-app.workers.dev";

  const I18N = {
    ar: {
      page_title: "Reyzo TV — التحميل الرسمي لأحدث إصدار | Android & Android TV",
      nav_telegram: "تيليغرام",
      eyebrow_platform: "Android & Android TV",
      hero_title: "السينما، القنوات المباشرة والسهرات الجماعية في تطبيق واحد.",
      hero_subtitle: "حمّل النسخة الرسمية الموقّعة من Reyzo TV مباشرة. هذه الصفحة مرتبطة تلقائياً بآخر إصدار لتجد دائماً أحدث نسخة فور صدورها.",
      var_arm64_name: "الهواتف الحديثة",
      var_armv7_name: "أجهزة أقدم / TV Box",
      var_uni_name: "النسخة الشاملة",
      btn_download: "تحميل Reyzo TV",
      meta_signed: "توقيع رسمي موثّق • مجاني 100%",
      hint_arm64: "النسخة الأخف والأسرع لمعظم هواتف أندرويد الحديثة (64-bit) — موصى بها.",
      hint_armv7: "مخصّصة للهواتف الأقدم وبعض أجهزة Android TV Box ذات معمارية 32-bit.",
      hint_uni: "تعمل على جميع الهواتف، التابلت وأجهزة Android TV بدون استثناء.",
      auto_sync_label: "رابط يتحدث تلقائياً",
      stat_latest: "أحدث إصدار",
      stat_size: "الحجم المختار",
      stat_langs: "دعم 3 لغات",
      changelog_title: "ما الجديد في آخر إصدار",
      changelog_sub: "يتم جلب سجل التحديثات وروابط التحميل مباشرة وبشكل تلقائي من خادم Reyzo الرسمي.",
      sha_label: "بصمة التوقيع الأصلية (SHA-1):",
      features_title: "كل ما تحتاجه لتجربة مشاهدة متكاملة",
      features_sub: "مصمم ليعمل بسلاسة فائقة على الهاتف، التابلت، وAndroid TV.",
      feat_1_title: "بث مباشر 4K ومركز المباريات",
      feat_1_desc: "قنوات رياضية وترفيهية متعددة السيرفرات مع تبديل تلقائي ذكي عند انقطاع أي سيرفر، ومركز مباريات يومي يفتح القناة الناقلة بلمسة واحدة.",
      feat_2_title: "أفلام، مسلسلات وReyzo Reels",
      feat_2_desc: "مشغّل أفلام فائق السرعة مع تحميل للمشاهدة بدون إنترنت، بث للشاشة الذكية (Smart TV Cast)، وتريلرات سريعة في Reyzo Reels.",
      feat_3_title: "المشاهدة الجماعية Watch Together",
      feat_3_desc: "أنشئ غرفة عامة أو خاصة مع أصدقائك، شاهدوا نفس الفيلم أو المباراة بتزامن لحظي مع دردشة فورية، صوت حي، ولعبة Match de soirée.",
      feat_4_title: "مساعد REYZO AI الذكي",
      feat_4_desc: "صف أي فيلم نسيت اسمه بالعربية، الدارجة، الفرنسية أو الإنجليزية، أو اطلب ترشيحات حسب مزاجك وملخصات بدون حرق في ثوانٍ.",
      install_title: "طريقة التثبيت في 20 ثانية",
      install_sub: "التطبيق يحدّث نفسه تلقائياً من الداخل لاحقاً بحجم لا يتجاوز 3 MB.",
      step_1_title: "حمّل ملف APK",
      step_1_desc: "اضغط زر التحميل في الأعلى لتحميل أحدث نسخة رسمية متوافقة مع هاتفك أو جهازك.",
      step_2_title: "اسمح بالتثبيت مرة واحدة",
      step_2_desc: "عند فتح الملف لأول مرة، فعّل خيار «السماح من هذا المصدر» في إعدادات أندرويد.",
      step_3_title: "ثبّت واستمتع",
      step_3_desc: "اضغط تثبيت وافتح Reyzo TV — ستصلك كل التحديثات القادمة تلقائياً داخل التطبيق.",
      footer_copy: "© Reyzo TV — الموقع الرسمي لتحميل أحدث إصدار.",
      footer_telegram: "قناة تيليغرام الرسمية",
      footer_support: "الدعم الفني",
      footer_releases: "كل الإصدارات",
      qr_title: "امسح الرمز للتحميل مباشرة",
      qr_desc: "وجّه كاميرا هاتفك لفتح رابط التحميل الرسمي لأحدث إصدار.",
      qr_copy: "نسخ الرابط",
      qr_close: "إغلاق",
      toast_copied: "تم نسخ رابط الموقع لمشاركته مع أصدقائك!",
      toast_downloading: "بدأ تحميل أحدث إصدار من Reyzo TV...",
      share_title: "تحميل تطبيق Reyzo TV",
      share_text: "حمّل أحدث إصدار رسمي من تطبيق Reyzo TV للأفلام، المسلسلات والقنوات المباشرة:",
      published_prefix: "تاريخ الإصدار:"
    },
    fr: {
      page_title: "Reyzo TV — Téléchargement Officiel | Android & Android TV",
      nav_telegram: "Telegram",
      eyebrow_platform: "Android & Android TV",
      hero_title: "Cinéma, TV en direct et soirées Watch Party dans une seule app.",
      hero_subtitle: "Téléchargez l'APK officiel signé de Reyzo TV directement. Cette page se met à jour automatiquement dès qu'une nouvelle version sort.",
      var_arm64_name: "Mobiles récents",
      var_armv7_name: "Anciens / TV Box",
      var_uni_name: "Universel",
      btn_download: "Télécharger Reyzo TV",
      meta_signed: "APK officiel signé • 100 % gratuit",
      hint_arm64: "La version la plus légère et rapide pour la majorité des smartphones Android (64-bit) — recommandée.",
      hint_armv7: "Optimisée pour les anciens téléphones et certains boîtiers Android TV 32-bit.",
      hint_uni: "Compatible avec absolument tous les téléphones, tablettes et Android TV.",
      auto_sync_label: "Lien mis à jour automatiquement",
      stat_latest: "Dernière version",
      stat_size: "Taille choisie",
      stat_langs: "3 langues",
      changelog_title: "Nouveautés de la dernière version",
      changelog_sub: "Les notes de version et les liens APK sont synchronisés en temps réel depuis le serveur officiel Reyzo.",
      sha_label: "Signature officielle vérifiée (SHA-1) :",
      features_title: "Tout pour une expérience cinéma complète",
      features_sub: "Conçu pour fonctionner avec une fluidité exemplaire sur mobile, tablette et Android TV.",
      feat_1_title: "Live TV 4K & Centre des Matchs",
      feat_1_desc: "Chaînes sportives et divertissement multi-serveurs avec bascule automatique en cas de coupure, et accès direct aux matchs du jour.",
      feat_2_title: "Films, Séries & Reyzo Reels",
      feat_2_desc: "Lecteur ultra-rapide, téléchargement hors-ligne, diffusion Smart TV Cast et bandes-annonces instantanées dans Reyzo Reels.",
      feat_3_title: "Watch Together entre amis",
      feat_3_desc: "Créez un salon public ou privé, regardez ensemble en synchronisation parfaite avec chat en direct, audio vocal et Match de soirée.",
      feat_4_title: "Assistant intelligent REYZO AI",
      feat_4_desc: "Décrivez un film dont vous avez oublié le nom en français, arabe ou anglais, ou demandez des recommandations selon votre humeur.",
      install_title: "Installation en 20 secondes",
      install_sub: "Les mises à jour suivantes s'appliquent ensuite automatiquement (~3 Mo) depuis l'app.",
      step_1_title: "Téléchargez l'APK",
      step_1_desc: "Appuyez sur le bouton ci-dessus pour récupérer la dernière version officielle compatible avec votre appareil.",
      step_2_title: "Autorisez une seule fois",
      step_2_desc: "Lors de l'ouverture du fichier, activez « Autoriser depuis cette source » dans les paramètres Android.",
      step_3_title: "Installez et profitez",
      step_3_desc: "Lancez l'installation et ouvrez Reyzo TV — chaque nouvelle mise à jour arrivera directement dans l'application.",
      footer_copy: "© Reyzo TV — Portail officiel de téléchargement.",
      footer_telegram: "Chaîne Telegram officielle",
      footer_support: "Support",
      footer_releases: "Toutes les versions",
      qr_title: "Scanner pour télécharger",
      qr_desc: "Pointez l'appareil photo de votre téléphone pour ouvrir le lien officiel.",
      qr_copy: "Copier le lien",
      qr_close: "Fermer",
      toast_copied: "Lien copié ! Partagez-le facilement avec vos amis.",
      toast_downloading: "Téléchargement de la dernière version de Reyzo TV...",
      share_title: "Télécharger Reyzo TV",
      share_text: "Télécharge la dernière version officielle de Reyzo TV (Films, Séries & Live TV) :",
      published_prefix: "Publié le :"
    },
    en: {
      page_title: "Reyzo TV — Official Latest Download | Android & Android TV",
      nav_telegram: "Telegram",
      eyebrow_platform: "Android & Android TV",
      hero_title: "Cinema, Live TV, and Watch Parties in one sleek app.",
      hero_subtitle: "Download the official signed Reyzo TV APK directly. This page syncs automatically with every new release so friends always get the latest version.",
      var_arm64_name: "Modern Phones",
      var_armv7_name: "Older / TV Box",
      var_uni_name: "Universal",
      btn_download: "Download Reyzo TV",
      meta_signed: "Official signed APK • 100% free",
      hint_arm64: "Lightest and fastest build for modern 64-bit Android smartphones — recommended.",
      hint_armv7: "Built for older Android devices and 32-bit Android TV Boxes.",
      hint_uni: "Universal package compatible with every Android phone, tablet, and TV.",
      auto_sync_label: "Always up-to-date link",
      stat_latest: "Latest release",
      stat_size: "Selected size",
      stat_langs: "3 languages",
      changelog_title: "What's new in the latest release",
      changelog_sub: "Release notes and direct APK links are pulled live from the official Reyzo release pipeline.",
      sha_label: "Verified official signing key (SHA-1):",
      features_title: "Everything built for effortless streaming",
      features_sub: "Crafted for smooth performance across Android phones, tablets, and Android TV.",
      feat_1_title: "4K Live TV & Match Center",
      feat_1_desc: "Multi-server sports and entertainment channels with smart automatic failover and one-tap access to live matches.",
      feat_2_title: "Movies, Series & Reyzo Reels",
      feat_2_desc: "Fast playback engine, offline downloads, Smart TV Cast support, and instant trailer browsing in Reyzo Reels.",
      feat_3_title: "Watch Together Rooms",
      feat_3_desc: "Host public or private watch parties with synchronized playback, real-time chat, live voice, and Match de soirée.",
      feat_4_title: "REYZO AI Assistant",
      feat_4_desc: "Describe a movie you forgot the title of in Arabic, French, or English, get mood picks, and spoiler-free summaries.",
      install_title: "Install in 20 seconds",
      install_sub: "Future updates patch automatically in-app (~3 MB delta updates).",
      step_1_title: "Download the APK",
      step_1_desc: "Tap the download button above to get the latest official build matched to your device.",
      step_2_title: "Allow once",
      step_2_desc: "When prompted by Android, enable \"Allow from this source\" to permit installing the official APK.",
      step_3_title: "Install & stream",
      step_3_desc: "Tap Install and open Reyzo TV — future releases will update seamlessly from inside the app.",
      footer_copy: "© Reyzo TV — Official latest download portal.",
      footer_telegram: "Official Telegram Channel",
      footer_support: "Support",
      footer_releases: "All Releases",
      qr_title: "Scan to download directly",
      qr_desc: "Point your phone camera to open the official Reyzo TV download page.",
      qr_copy: "Copy link",
      qr_close: "Close",
      toast_copied: "Link copied! Ready to share with your friends.",
      toast_downloading: "Starting Reyzo TV latest APK download...",
      share_title: "Download Reyzo TV",
      share_text: "Download the latest official Reyzo TV app (Movies, Series & Live TV):",
      published_prefix: "Released:"
    }
  };

  // Safe evergreen default (immediately replaced live from GitHub Releases + reyzo-api)
  const state = {
    lang: detectInitialLang(),
    selectedVariant: "arm64",
    versionTag: "v3.8.1",
    versionName: "3.8.1",
    publishedAt: "",
    telegramUrl: "https://t.me/reyzo_official",
    supportUrl: "https://t.me/REYZO_Support",
    releasePageUrl: `https://github.com/${REPO}/releases/latest`,
    changelogs: { ar: "", fr: "", en: "" },
    githubBody: "",
    variants: {
      arm64: {
        url: `https://github.com/${REPO}/releases/download/v3.8.1/REYZO-v3.8.1-arm64-v8a.apk`,
        sizeMb: "25.5 MB"
      },
      armv7: {
        url: `https://github.com/${REPO}/releases/download/v3.8.1/REYZO-v3.8.1-armeabi-v7a.apk`,
        sizeMb: "24.6 MB"
      },
      universal: {
        url: `https://github.com/${REPO}/releases/download/v3.8.1/REYZO-v3.8.1.apk`,
        sizeMb: "44.4 MB"
      }
    }
  };

  function detectInitialLang() {
    const saved = localStorage.getItem("reyzo_site_lang");
    if (saved && I18N[saved]) return saved;
    const nav = (navigator.language || "ar").toLowerCase().slice(0, 2);
    if (nav === "fr") return "fr";
    if (nav === "en") return "en";
    return "ar";
  }

  function formatMb(bytes) {
    const num = Number(bytes || 0);
    if (!num || num < 100000) return "";
    return `${(num / 1048576).toFixed(1)} MB`;
  }

  function formatDate(isoStr, lang) {
    if (!isoStr) return "";
    try {
      const dt = new Date(isoStr);
      if (Number.isNaN(dt.getTime())) return "";
      const locale = lang === "fr" ? "fr-FR" : (lang === "en" ? "en-US" : "ar-DZ");
      return new Intl.DateTimeFormat(locale, {
        year: "numeric",
        month: "short",
        day: "numeric"
      }).format(dt);
    } catch (_) {
      return "";
    }
  }

  function parseChangelogLines(rawText) {
    if (!rawText) return [];
    return String(rawText)
      .replace(/\\n/g, "\n")
      .split(/\r?\n/)
      .map(line => line.replace(/^[\s•\-*#]+/, "").trim())
      .filter(line => line.length >= 6 && !/^https?:\/\//i.test(line) && !/^SHA-/i.test(line))
      .slice(0, 7);
  }

  function showToast(msg) {
    const el = document.getElementById("toast");
    if (!el) return;
    el.textContent = msg;
    el.classList.add("is-visible");
    clearTimeout(showToast._timer);
    showToast._timer = setTimeout(() => el.classList.remove("is-visible"), 2600);
  }

  function applyLanguage(lang) {
    state.lang = I18N[lang] ? lang : "ar";
    localStorage.setItem("reyzo_site_lang", state.lang);

    const dict = I18N[state.lang];
    document.documentElement.lang = state.lang;
    document.documentElement.dir = state.lang === "ar" ? "rtl" : "ltr";
    document.title = dict.page_title;

    document.querySelectorAll("[data-i18n]").forEach(node => {
      const key = node.getAttribute("data-i18n");
      if (dict[key]) node.textContent = dict[key];
    });

    document.querySelectorAll(".lang-btn").forEach(btn => {
      btn.classList.toggle("is-active", btn.getAttribute("data-lang") === state.lang);
    });

    renderReleaseState();
  }

  function renderReleaseState() {
    const dict = I18N[state.lang];
    const vTag = state.versionTag.startsWith("v") ? state.versionTag : `v${state.versionName}`;
    const active = state.variants[state.selectedVariant] || state.variants.arm64;

    const badge = document.getElementById("liveVersionBadge");
    if (badge) badge.textContent = vTag;

    const cardVer = document.getElementById("cardVersionLabel");
    if (cardVer) cardVer.textContent = `Reyzo TV ${vTag}`;

    const statVer = document.getElementById("statVersion");
    if (statVer) statVer.textContent = vTag;

    const statSize = document.getElementById("statSize");
    if (statSize) statSize.textContent = active.sizeMb || "25 MB";

    const s64 = document.getElementById("sizeArm64");
    if (s64) s64.textContent = `arm64 • ${state.variants.arm64.sizeMb}`;
    const s32 = document.getElementById("sizeArmv7");
    if (s32) s32.textContent = `armv7 • ${state.variants.armv7.sizeMb}`;
    const sUni = document.getElementById("sizeUniversal");
    if (sUni) sUni.textContent = `Universal • ${state.variants.universal.sizeMb}`;

    const dlBtn = document.getElementById("primaryDownloadBtn");
    if (dlBtn) dlBtn.href = active.url;

    const dlLabel = document.getElementById("primaryDownloadLabel");
    if (dlLabel) dlLabel.textContent = `${dict.btn_download} ${vTag}`;

    const metaInfo = document.getElementById("metaReleaseInfo");
    if (metaInfo) metaInfo.textContent = `Android 7.0+ • ${active.sizeMb}`;

    const hintEl = document.getElementById("variantHintText");
    if (hintEl) {
      const hintKey = state.selectedVariant === "armv7"
        ? "hint_armv7"
        : (state.selectedVariant === "universal" ? "hint_uni" : "hint_arm64");
      hintEl.textContent = dict[hintKey];
    }

    document.querySelectorAll(".variant-tab").forEach(tab => {
      const isSelected = tab.getAttribute("data-variant") === state.selectedVariant;
      tab.classList.toggle("is-active", isSelected);
      tab.setAttribute("aria-selected", String(isSelected));
    });

    // External links
    const tgHeader = document.getElementById("headerTelegramLink");
    const tgFooter = document.getElementById("footerTelegramLink");
    const supFooter = document.getElementById("footerSupportLink");
    const ghFooter = document.getElementById("footerGithubLink");
    if (tgHeader) tgHeader.href = state.telegramUrl;
    if (tgFooter) tgFooter.href = state.telegramUrl;
    if (supFooter) supFooter.href = state.supportUrl;
    if (ghFooter) ghFooter.href = state.releasePageUrl;

    // Changelog
    const clTag = document.getElementById("changelogTag");
    if (clTag) clTag.textContent = `Reyzo TV ${vTag}`;

    const clDate = document.getElementById("changelogDate");
    if (clDate) {
      const formatted = formatDate(state.publishedAt, state.lang);
      clDate.textContent = formatted ? `${dict.published_prefix} ${formatted}` : "";
    }

    const clList = document.getElementById("changelogList");
    if (clList) {
      const preferredLog = state.changelogs[state.lang]
        || state.changelogs.ar
        || state.changelogs.fr
        || state.changelogs.en
        || state.githubBody;
      const lines = parseChangelogLines(preferredLog);
      clList.innerHTML = "";
      const finalLines = lines.length > 0 ? lines : [dict.hero_subtitle];
      finalLines.forEach(text => {
        const li = document.createElement("li");
        li.textContent = text;
        clList.appendChild(li);
      });
    }
  }

  async function fetchLiveReleaseData() {
    // Run GitHub Latest Release API + Reyzo Official Config API in parallel
    const ghPromise = fetch(GITHUB_LATEST_API, {
      headers: { "Accept": "application/vnd.github+json" }
    }).then(r => (r.ok ? r.json() : null)).catch(() => null);

    const apiPromise = fetch(`${REYZO_API_BASE}/api/app/config?lang=${state.lang}&vc=9999&abi=arm64-v8a`)
      .then(r => (r.ok ? r.json() : null)).catch(() => null);

    const [gh, api] = await Promise.all([ghPromise, apiPromise]);

    if (gh && gh.tag_name) {
      state.versionTag = String(gh.tag_name).trim();
      state.versionName = state.versionTag.replace(/^v/i, "");
      state.publishedAt = gh.published_at || "";
      state.releasePageUrl = gh.html_url || state.releasePageUrl;
      state.githubBody = gh.body || "";

      const assets = Array.isArray(gh.assets) ? gh.assets : [];
      const arm64Asset = assets.find(a => /arm64-v8a\.apk$/i.test(a.name || ""));
      const armv7Asset = assets.find(a => /armeabi-v7a\.apk$/i.test(a.name || ""));
      const uniAsset = assets.find(a => /\.apk$/i.test(a.name || "") && !/arm64-v8a|armeabi-v7a/i.test(a.name || ""));

      if (arm64Asset && arm64Asset.browser_download_url) {
        state.variants.arm64 = {
          url: arm64Asset.browser_download_url,
          sizeMb: formatMb(arm64Asset.size) || state.variants.arm64.sizeMb
        };
      }
      if (armv7Asset && armv7Asset.browser_download_url) {
        state.variants.armv7 = {
          url: armv7Asset.browser_download_url,
          sizeMb: formatMb(armv7Asset.size) || state.variants.armv7.sizeMb
        };
      }
      if (uniAsset && uniAsset.browser_download_url) {
        state.variants.universal = {
          url: uniAsset.browser_download_url,
          sizeMb: formatMb(uniAsset.size) || state.variants.universal.sizeMb
        };
      } else if (arm64Asset && arm64Asset.browser_download_url) {
        state.variants.universal = { ...state.variants.arm64 };
      }
    }

    if (api && api.status === "success") {
      if (api.telegram_channel_url) state.telegramUrl = api.telegram_channel_url;
      if (api.support_url) state.supportUrl = api.support_url;

      const upd = api.update || {};
      if (!gh && upd.latest_version_name) {
        state.versionName = String(upd.latest_version_name).replace(/^v/i, "");
        state.versionTag = `v${state.versionName}`;
        const tag = state.versionTag;
        state.releasePageUrl = `https://github.com/${REPO}/releases/tag/${tag}`;
        state.variants.arm64.url = upd.full_apk_url || `https://github.com/${REPO}/releases/download/${tag}/REYZO-${tag}-arm64-v8a.apk`;
        state.variants.armv7.url = `https://github.com/${REPO}/releases/download/${tag}/REYZO-${tag}-armeabi-v7a.apk`;
        state.variants.universal.url = `https://github.com/${REPO}/releases/download/${tag}/REYZO-${tag}.apk`;
        const sz = formatMb(upd.full_apk_size_bytes);
        if (sz) state.variants.arm64.sizeMb = sz;
        if (api.updated_at && !state.publishedAt) {
          state.publishedAt = new Date(Number(api.updated_at)).toISOString();
        }
      }
      if (upd.changelogs && typeof upd.changelogs === "object") {
        if (upd.changelogs.ar) state.changelogs.ar = upd.changelogs.ar;
        if (upd.changelogs.fr) state.changelogs.fr = upd.changelogs.fr;
        if (upd.changelogs.en) state.changelogs.en = upd.changelogs.en;
      } else if (upd.changelog) {
        state.changelogs[state.lang] = upd.changelog;
      }
    }

    renderReleaseState();
  }

  function copyShareLink() {
    const url = window.location.origin + window.location.pathname;
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(url)
        .then(() => showToast(I18N[state.lang].toast_copied))
        .catch(() => fallbackCopy(url));
    } else {
      fallbackCopy(url);
    }
  }

  function fallbackCopy(text) {
    const ta = document.createElement("textarea");
    ta.value = text;
    ta.style.position = "fixed";
    ta.style.opacity = "0";
    document.body.appendChild(ta);
    ta.select();
    try { document.execCommand("copy"); } catch (_) {}
    document.body.removeChild(ta);
    showToast(I18N[state.lang].toast_copied);
  }

  function handleShare() {
    const dict = I18N[state.lang];
    const url = window.location.origin + window.location.pathname;
    if (navigator.share) {
      navigator.share({
        title: `${dict.share_title} ${state.versionTag}`,
        text: `${dict.share_text}`,
        url
      }).catch(() => {});
    } else {
      copyShareLink();
    }
  }

  function openQrModal() {
    const modal = document.getElementById("qrModal");
    const qrImg = document.getElementById("qrImage");
    if (!modal || !qrImg) return;
    const shareUrl = window.location.origin + window.location.pathname;
    qrImg.src = `https://api.qrserver.com/v1/create-qr-code/?size=240x240&margin=6&data=${encodeURIComponent(shareUrl)}`;
    modal.classList.add("is-open");
  }

  function closeQrModal() {
    const modal = document.getElementById("qrModal");
    if (modal) modal.classList.remove("is-open");
  }

  document.addEventListener("DOMContentLoaded", () => {
    // Auto-select universal for Android TV user agents
    const ua = navigator.userAgent || "";
    if (/Android.*(TV|AFT|BRAVIA|SHIELD|MIBOX)/i.test(ua)) {
      state.selectedVariant = "universal";
    }

    document.querySelectorAll(".lang-btn").forEach(btn => {
      btn.addEventListener("click", () => applyLanguage(btn.getAttribute("data-lang")));
    });

    document.querySelectorAll(".variant-tab").forEach(tab => {
      tab.addEventListener("click", () => {
        state.selectedVariant = tab.getAttribute("data-variant") || "arm64";
        renderReleaseState();
      });
    });

    const dlBtn = document.getElementById("primaryDownloadBtn");
    if (dlBtn) {
      dlBtn.addEventListener("click", () => showToast(I18N[state.lang].toast_downloading));
    }

    const shareBtn = document.getElementById("btnShareLink");
    if (shareBtn) shareBtn.addEventListener("click", handleShare);

    const qrBtn = document.getElementById("btnShowQr");
    if (qrBtn) qrBtn.addEventListener("click", openQrModal);

    const closeBtn = document.getElementById("btnCloseQr");
    if (closeBtn) closeBtn.addEventListener("click", closeQrModal);

    const copyQrBtn = document.getElementById("btnCopyFromQr");
    if (copyQrBtn) {
      copyQrBtn.addEventListener("click", () => {
        copyShareLink();
        closeQrModal();
      });
    }

    const modal = document.getElementById("qrModal");
    if (modal) {
      modal.addEventListener("click", e => {
        if (e.target === modal) closeQrModal();
      });
    }

    document.addEventListener("keydown", e => {
      if (e.key === "Escape") closeQrModal();
    });

    applyLanguage(state.lang);
    fetchLiveReleaseData();
  });
})();
