(() => {
  "use strict";

  const REPO = "makhloufadel2002-dotcom/PrimeOTT";
  const GITHUB_LATEST_API = `https://api.github.com/repos/${REPO}/releases/latest`;
  const REYZO_API_CONFIG = "https://reyzo-api.reyzo-app.workers.dev/api/app/config?vc=9999&abi=universal";

  const I18N = {
    ar: {
      page_title: "Reyzo TV — التحميل الرسمي",
      share_btn: "مشاركة",
      tagline: "أحدث إصدار رسمي — جاهز للتحميل المباشر",
      download_btn: "تحميل Reyzo TV",
      telegram_btn: "قناة تيليغرام الرسمية",
      universal_caption: "النسخة الشاملة • Android & Android TV",
      toast_downloading: "بدأ تحميل أحدث نسخة شاملة من Reyzo TV...",
      toast_copied: "تم نسخ الرابط بنجاح!",
      share_title: "تحميل Reyzo TV",
      share_text: "حمّل أحدث إصدار رسمي من تطبيق Reyzo TV:"
    },
    fr: {
      page_title: "Reyzo TV — Téléchargement Officiel",
      share_btn: "Partager",
      tagline: "Dernière version officielle — téléchargement direct",
      download_btn: "Télécharger Reyzo TV",
      telegram_btn: "Chaîne Telegram officielle",
      universal_caption: "Version Universelle • Android & Android TV",
      toast_downloading: "Téléchargement de la dernière version de Reyzo TV...",
      toast_copied: "Lien copié !",
      share_title: "Télécharger Reyzo TV",
      share_text: "Télécharge la dernière version officielle de Reyzo TV :"
    },
    en: {
      page_title: "Reyzo TV — Official Download",
      share_btn: "Share",
      tagline: "Latest official release — direct download",
      download_btn: "Download Reyzo TV",
      telegram_btn: "Official Telegram Channel",
      universal_caption: "Universal APK • Android & Android TV",
      toast_downloading: "Downloading latest Reyzo TV Universal APK...",
      toast_copied: "Link copied!",
      share_title: "Download Reyzo TV",
      share_text: "Download the latest official Reyzo TV app:"
    }
  };

  const state = {
    lang: detectInitialLang(),
    versionTag: "v3.8.1",
    universalUrl: `https://github.com/${REPO}/releases/download/v3.8.1/REYZO-v3.8.1.apk`,
    universalSize: "44.4 MB",
    telegramUrl: "https://t.me/reyzo_official"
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

  function showToast(msg) {
    const el = document.getElementById("toast");
    if (!el) return;
    el.textContent = msg;
    el.classList.add("is-visible");
    clearTimeout(showToast._t);
    showToast._t = setTimeout(() => el.classList.remove("is-visible"), 2400);
  }

  function render() {
    const dict = I18N[state.lang] || I18N.ar;
    document.documentElement.lang = state.lang;
    document.documentElement.dir = state.lang === "ar" ? "rtl" : "ltr";
    document.title = dict.page_title;

    document.querySelectorAll("[data-i18n]").forEach(node => {
      const k = node.getAttribute("data-i18n");
      if (dict[k]) node.textContent = dict[k];
    });

    document.querySelectorAll(".lang-btn").forEach(btn => {
      btn.classList.toggle("is-active", btn.getAttribute("data-lang") === state.lang);
    });

    const verEl = document.getElementById("liveVersion");
    if (verEl) verEl.textContent = state.versionTag;

    const sizeEl = document.getElementById("liveSize");
    if (sizeEl) sizeEl.textContent = state.universalSize;

    const dlBtn = document.getElementById("downloadUniversalBtn");
    if (dlBtn) dlBtn.href = state.universalUrl;

    const dlLabel = document.getElementById("downloadBtnLabel");
    if (dlLabel) dlLabel.textContent = `${dict.download_btn} ${state.versionTag}`;

    const tgBtn = document.getElementById("telegramBtn");
    if (tgBtn) tgBtn.href = state.telegramUrl;
  }

  async function syncLatestUniversalRelease() {
    const [gh, api] = await Promise.all([
      fetch(GITHUB_LATEST_API, { headers: { Accept: "application/vnd.github+json" } })
        .then(r => (r.ok ? r.json() : null))
        .catch(() => null),
      fetch(REYZO_API_CONFIG)
        .then(r => (r.ok ? r.json() : null))
        .catch(() => null)
    ]);

    if (gh && gh.tag_name) {
      const tag = String(gh.tag_name).trim();
      state.versionTag = tag.startsWith("v") ? tag : `v${tag}`;
      const assets = Array.isArray(gh.assets) ? gh.assets : [];
      const uniAsset = assets.find(
        a => /\.apk$/i.test(a.name || "") && !/arm64-v8a|armeabi-v7a/i.test(a.name || "")
      );
      if (uniAsset && uniAsset.browser_download_url) {
        state.universalUrl = uniAsset.browser_download_url;
        const sz = formatMb(uniAsset.size);
        if (sz) state.universalSize = sz;
      } else {
        state.universalUrl = `https://github.com/${REPO}/releases/download/${state.versionTag}/REYZO-${state.versionTag}.apk`;
      }
    }

    if (api && api.status === "success") {
      if (api.telegram_channel_url) {
        state.telegramUrl = api.telegram_channel_url;
      }
      const upd = api.update || {};
      if (!gh && upd.latest_version_name) {
        const cleanVer = String(upd.latest_version_name).replace(/^v/i, "").trim();
        if (cleanVer) {
          state.versionTag = `v${cleanVer}`;
          const candidateUrl = String(upd.full_apk_url || "");
          state.universalUrl = candidateUrl && !/arm64-v8a|armeabi-v7a/i.test(candidateUrl)
            ? candidateUrl
            : `https://github.com/${REPO}/releases/download/${state.versionTag}/REYZO-${state.versionTag}.apk`;
          const sz = formatMb(upd.full_apk_size_bytes);
          if (sz) state.universalSize = sz;
        }
      }
    }

    render();
  }

  function handleShare() {
    const dict = I18N[state.lang] || I18N.ar;
    const url = window.location.origin + window.location.pathname;
    if (navigator.share) {
      navigator.share({
        title: `${dict.share_title} ${state.versionTag}`,
        text: dict.share_text,
        url
      }).catch(() => {});
      return;
    }
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(url).then(() => showToast(dict.toast_copied)).catch(() => {});
    }
  }

  document.addEventListener("DOMContentLoaded", () => {
    document.querySelectorAll(".lang-btn").forEach(btn => {
      btn.addEventListener("click", () => {
        const next = btn.getAttribute("data-lang");
        if (I18N[next]) {
          state.lang = next;
          localStorage.setItem("reyzo_site_lang", next);
          render();
        }
      });
    });

    const dlBtn = document.getElementById("downloadUniversalBtn");
    if (dlBtn) {
      dlBtn.addEventListener("click", () => {
        showToast((I18N[state.lang] || I18N.ar).toast_downloading);
      });
    }

    const shareBtn = document.getElementById("btnShareLink");
    if (shareBtn) shareBtn.addEventListener("click", handleShare);

    render();
    syncLatestUniversalRelease();
  });
})();
