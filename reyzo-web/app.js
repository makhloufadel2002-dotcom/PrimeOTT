(() => {
  "use strict";

  const REPO = "makhloufadel2002-dotcom/PrimeOTT";
  const GITHUB_LATEST_API = `https://api.github.com/repos/${REPO}/releases/latest`;
  const REYZO_API_BASE = "https://reyzo-api.reyzo-app.workers.dev";
  const SITE_STATS_API = `${REYZO_API_BASE}/api/site/stats`;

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
      share_text: "Download the latest official Reyzo TV app:",
      invited_by: "Invited by @{u} • Enter code on signup"
    }
  };
  I18N.ar.invited_by = "بدعوة من @{u} • أدخل الكود عند التسجيل";
  I18N.fr.invited_by = "Invité par @{u} • Code à l'inscription";

  function detectRefCode() {
    try {
      const p = new URLSearchParams(window.location.search);
      const raw = (p.get("ref") || "").trim().replace(/^@+/, "").toLowerCase().replace(/[^a-z0-9._-]/g, "").slice(0, 40);
      if (raw && raw.length >= 2) {
        sessionStorage.setItem("reyzo_ref_code", raw);
        return raw;
      }
      return sessionStorage.getItem("reyzo_ref_code") || "";
    } catch (_) {
      return "";
    }
  }

  const state = {
    lang: detectInitialLang(),
    refCode: detectRefCode(),
    versionTag: "v4.0.0",
    universalSize: "44.5 MB",
    telegramUrl: "https://t.me/reyzo_official",
    totalDownloads: 0,
    animatedOnce: false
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

  function formatCount(n) {
    const num = Number(n || 0);
    if (num >= 1000000) return `${(num / 1000000).toFixed(1)}M`;
    if (num >= 10000) return `${(num / 1000).toFixed(1)}K`;
    return num.toLocaleString("en-US");
  }

  function showToast(msg) {
    const el = document.getElementById("toast");
    if (!el) return;
    el.textContent = msg;
    el.classList.add("is-visible");
    clearTimeout(showToast._t);
    showToast._t = setTimeout(() => el.classList.remove("is-visible"), 2400);
  }

  function animateDownloadsCounter(target) {
    const wrap = document.getElementById("liveDownloadsWrap");
    const el = document.getElementById("liveDownloadsCount");
    if (!wrap || !el) return;
    if (!target || target <= 0) {
      wrap.classList.add("is-hidden");
      return;
    }
    wrap.classList.remove("is-hidden");

    if (state.animatedOnce) {
      el.textContent = `↓ ${formatCount(target)}`;
      el.classList.add("is-pop");
      setTimeout(() => el.classList.remove("is-pop"), 320);
      return;
    }

    state.animatedOnce = true;
    const start = Math.max(0, target - Math.min(target, 25));
    const duration = 550;
    const t0 = performance.now();
    const step = (now) => {
      const p = Math.min(1, (now - t0) / duration);
      const eased = 1 - Math.pow(1 - p, 3);
      const cur = Math.round(start + (target - start) * eased);
      el.textContent = `↓ ${formatCount(cur)}`;
      if (p < 1) requestAnimationFrame(step);
    };
    requestAnimationFrame(step);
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

    const refEl = document.getElementById("refInvitePill");
    if (refEl) {
      if (state.refCode) {
        refEl.textContent = `✦ ${(dict.invited_by || "Invited by @{u}").replace("{u}", state.refCode)}`;
        refEl.classList.remove("is-hidden");
      } else {
        refEl.classList.add("is-hidden");
      }
    }

    const verEl = document.getElementById("liveVersion");
    if (verEl) verEl.textContent = state.versionTag;

    const sizeEl = document.getElementById("liveSize");
    if (sizeEl) sizeEl.textContent = state.universalSize;

    // Always route through our tracked Cloudflare D1 gateway -> instant 302 to latest Universal APK!
    const dlBtn = document.getElementById("downloadUniversalBtn");
    if (dlBtn) {
      const refQ = state.refCode ? `&ref=${encodeURIComponent(state.refCode)}` : "";
      dlBtn.href = `${REYZO_API_BASE}/download/latest?lang=${encodeURIComponent(state.lang)}${refQ}`;
    }

    const dlLabel = document.getElementById("downloadBtnLabel");
    if (dlLabel) dlLabel.textContent = `${dict.download_btn} ${state.versionTag}`;

    const tgBtn = document.getElementById("telegramBtn");
    if (tgBtn) tgBtn.href = state.telegramUrl;

    if (state.totalDownloads > 0) {
      animateDownloadsCounter(state.totalDownloads);
    }
  }

  async function syncLiveStatsAndRelease() {
    const [stats, gh] = await Promise.all([
      fetch(SITE_STATS_API).then(r => (r.ok ? r.json() : null)).catch(() => null),
      fetch(GITHUB_LATEST_API, { headers: { Accept: "application/vnd.github+json" } })
        .then(r => (r.ok ? r.json() : null))
        .catch(() => null)
    ]);

    if (stats && stats.status === "success") {
      if (stats.latest_version) state.versionTag = String(stats.latest_version).trim();
      if (stats.telegram_url) state.telegramUrl = stats.telegram_url;
      const sz = formatMb(stats.universal_size_bytes);
      if (sz) state.universalSize = sz;
      state.totalDownloads = Number(stats.total_downloads || 0);
    }

    if (gh && gh.tag_name) {
      const tag = String(gh.tag_name).trim();
      state.versionTag = tag.startsWith("v") ? tag : `v${tag}`;
      const assets = Array.isArray(gh.assets) ? gh.assets : [];
      const uniAsset = assets.find(
        a => /\.apk$/i.test(a.name || "") && !/arm64-v8a|armeabi-v7a/i.test(a.name || "")
      );
      if (uniAsset && uniAsset.size) {
        const sz = formatMb(uniAsset.size);
        if (sz) state.universalSize = sz;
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
        state.totalDownloads = Math.max(0, state.totalDownloads) + 1;
        animateDownloadsCounter(state.totalDownloads);
      });
    }

    const shareBtn = document.getElementById("btnShareLink");
    if (shareBtn) shareBtn.addEventListener("click", handleShare);

    render();
    syncLiveStatsAndRelease();
  });
})();
