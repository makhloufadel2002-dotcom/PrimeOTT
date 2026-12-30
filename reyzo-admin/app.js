import { AdminApi, getToken, setToken } from "./api.js";
import { applyLanguage, getLang, t } from "./i18n.js";
import { createContentManager } from "./content-ui.js";
import { createOpsManager } from "./ops-ui.js";

const ROLE_RANK = { USER: 0, MODERATOR: 1, ADMIN: 2, SUPER_ADMIN: 3 };

const state = {
  me: null,
  activeView: "dashboard",
  activeSub: "",
  configTab: "updates",
  configDirty: false,
  dashTimer: null,
  usersPage: 1,
  usersTotalPages: 1,
  usersCache: [],
  auditPage: 1,
  auditTotalPages: 1,
  lastStats: null,
  releaseHistory: [],
  cmdItems: [],
  cmdIndex: 0
};

function $(id) {
  return document.getElementById(id);
}

function escapeHtml(val) {
  return String(val ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function fmtDate(ts) {
  if (!ts || Number(ts) <= 0) return "—";
  try {
    const locale = getLang() === "ar" ? "ar-DZ" : getLang() === "fr" ? "fr-FR" : "en-US";
    return new Date(Number(ts)).toLocaleString(locale, {
      year: "numeric",
      month: "short",
      day: "numeric",
      hour: "2-digit",
      minute: "2-digit"
    });
  } catch (_) {
    return new Date(Number(ts)).toISOString().slice(0, 16).replace("T", " ");
  }
}

function roleBadgeClass(role) {
  switch (role) {
    case "SUPER_ADMIN": return "role-super";
    case "ADMIN": return "role-admin";
    case "MODERATOR": return "role-mod";
    default: return "role-user";
  }
}

function auditBadgeClass(action) {
  const a = String(action || "").toUpperCase();
  if (a.includes("DELETE") || a.includes("BAN") || a.includes("CLOSE") || a.includes("KICK")) return "status-banned";
  if (a.includes("CONFIG") || a.includes("ROLLBACK") || a.includes("MUTE")) return "badge-warn";
  if (a.includes("CREATED") || a.includes("IMPORTED") || a.includes("ACTIVATED") || a.includes("UNBAN")) return "status-active";
  return "badge-info";
}

function applyTheme(theme) {
  const next = theme === "light" ? "light" : "dark";
  document.documentElement.setAttribute("data-theme", next);
  localStorage.setItem("reyzo_admin_theme", next);
  const metaTheme = document.querySelector('meta[name="theme-color"]');
  if (metaTheme) metaTheme.setAttribute("content", next === "light" ? "#F5F5F7" : "#09090B");
}

function applySidebarCollapsed(collapsed) {
  $("appShell")?.classList.toggle("sidebar-collapsed", !!collapsed);
  localStorage.setItem("reyzo_admin_sidebar_collapsed", collapsed ? "1" : "0");
}

function setConfigDirty(dirty) {
  state.configDirty = !!dirty;
  $("configSaveBar")?.classList.toggle("is-dirty", state.configDirty);
  $("configUnsavedPill")?.classList.toggle("hidden", !state.configDirty);
}

function downloadBlob(filename, content, mimeType) {
  const blob = new Blob([content], { type: mimeType });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

function showToast(message, type = "success") {
  const container = $("toastContainer");
  const el = document.createElement("div");
  el.className = `toast ${type}`;
  el.textContent = message;
  container.appendChild(el);
  setTimeout(() => {
    el.style.opacity = "0";
    el.style.transition = "opacity 0.25s ease";
    setTimeout(() => el.remove(), 260);
  }, 3400);
}

function showAuthAlert(message, type = "error") {
  const box = $("authAlert");
  if (!message) {
    box.className = "inline-alert hidden";
    box.textContent = "";
    return;
  }
  box.className = `inline-alert ${type}`;
  box.textContent = message;
}

function openModal(id) {
  $(id)?.classList.remove("hidden");
}

function closeModal(id) {
  $(id)?.classList.add("hidden");
}

function closeSidebarMobile() {
  $("sidebar")?.classList.remove("open");
  $("sidebarBackdrop")?.classList.add("hidden");
}

// ==================== AUTH FLOW ====================
function showAuthScreen() {
  clearInterval(state.dashTimer);
  state.me = null;
  $("appShell").classList.add("hidden");
  $("authView").classList.remove("hidden");
}

function enterAppShell(user) {
  state.me = user;
  $("authView").classList.add("hidden");
  $("appShell").classList.remove("hidden");

  $("sidebarAdminName").textContent = user.fullName || user.username || user.email;
  $("sidebarAvatar").textContent = (user.fullName || user.username || "R").trim().slice(0, 1).toUpperCase();
  const roleEl = $("sidebarAdminRole");
  roleEl.textContent = user.role;
  roleEl.className = `role-badge ${roleBadgeClass(user.role)}`;

  const canEditConfig = (ROLE_RANK[user.role] || 0) >= ROLE_RANK.ADMIN;
  $("btnSaveConfig").disabled = !canEditConfig;
  if ($("quickMaintToggle")) $("quickMaintToggle").disabled = !canEditConfig;
  if ($("quickForceToggle")) $("quickForceToggle").disabled = !canEditConfig;
  ["btnExportUsersCsv", "btnExportUsersJson"].forEach((id) => {
    const el = $(id);
    if (el) el.classList.toggle("hidden", !canEditConfig);
  });

  switchView("dashboard");
  startAutoRefresh();
}

async function restoreSession() {
  const token = getToken();
  if (!token) {
    showAuthScreen();
    return;
  }
  try {
    const res = await AdminApi.me();
    if (res.success && res.user) {
      enterAppShell(res.user);
    } else {
      setToken("");
      showAuthScreen();
    }
  } catch (_) {
    setToken("");
    showAuthScreen();
  }
}

const contentManager = createContentManager({
  getMe: () => state.me,
  showToast,
  openModal,
  closeModal,
  onSubtabChange: (sub) => {
    if (state.activeView === "content") {
      state.activeSub = sub;
      syncSidebarAndHeader("content", sub);
    }
  }
});

const opsManager = createOpsManager({
  getMe: () => state.me,
  fmtDate,
  showToast,
  openModal,
  closeModal
});

// ==================== VIEW NAVIGATION & BREADCRUMBS ====================
const ROUTE_META = {
  dashboard: { groupKey: "nav_grp_overview", titleKey: "nav_dashboard", subKey: "dash_subtitle" },
  "content:channels": { groupKey: "nav_grp_media", titleKey: "nav_channels", subKey: "sub_channels" },
  "content:categories": { groupKey: "nav_grp_media", titleKey: "nav_categories", subKey: "sub_categories" },
  "content:vod": { groupKey: "nav_grp_media", titleKey: "nav_vod", subKey: "sub_vod" },
  content: { groupKey: "nav_grp_media", titleKey: "nav_content", subKey: "content_subtitle" },
  users: { groupKey: "nav_grp_community", titleKey: "nav_users", subKey: "users_subtitle" },
  rooms: { groupKey: "nav_grp_community", titleKey: "nav_rooms", subKey: "rooms_subtitle" },
  notifications: { groupKey: "nav_grp_community", titleKey: "nav_notifications", subKey: "notifications_subtitle" },
  "config:updates": { groupKey: "nav_grp_system", titleKey: "nav_updates", subKey: "sub_updates" },
  "config:maintenance": { groupKey: "nav_grp_system", titleKey: "nav_maintenance", subKey: "sub_maintenance" },
  "config:features": { groupKey: "nav_grp_system", titleKey: "nav_features", subKey: "sub_features" },
  "config:streaming": { groupKey: "nav_grp_system", titleKey: "nav_streaming", subKey: "sub_streaming" },
  config: { groupKey: "nav_grp_system", titleKey: "nav_config", subKey: "config_subtitle" },
  audit: { groupKey: "nav_grp_system", titleKey: "nav_audit", subKey: "audit_subtitle" }
};

function updateHeaderForView(view, sub = "") {
  const key = sub ? `${view}:${sub}` : view;
  const meta = ROUTE_META[key] || ROUTE_META[view] || ROUTE_META.dashboard;
  if ($("pageBreadcrumbGroup")) $("pageBreadcrumbGroup").textContent = t(meta.groupKey);
  if ($("pageBreadcrumbCurrent")) $("pageBreadcrumbCurrent").textContent = t(meta.titleKey);
  $("pageTitle").textContent = t(meta.titleKey);
  $("pageSubtitle").textContent = t(meta.subKey);
}

function syncSidebarAndHeader(view, sub = "") {
  document.querySelectorAll(".nav-item").forEach((btn) => {
    const bView = btn.getAttribute("data-view");
    const bSub = btn.getAttribute("data-sub") || "";
    const isMatch = bSub ? (bView === view && bSub === sub) : (bView === view && !sub);
    btn.classList.toggle("active", isMatch);
  });
  updateHeaderForView(view, sub);
}

function switchConfigTab(tab) {
  const valid = ["updates", "maintenance", "features", "streaming"].includes(tab) ? tab : "updates";
  state.configTab = valid;
  document.querySelectorAll("[data-config-tab]").forEach((b) => {
    b.classList.toggle("active", b.getAttribute("data-config-tab") === valid);
  });
  document.querySelectorAll(".config-tab-panel").forEach((panel) => {
    panel.classList.toggle("hidden", panel.id !== `configTab-${valid}`);
  });
  if (state.activeView === "config") {
    state.activeSub = valid;
    syncSidebarAndHeader("config", valid);
  }
}

function switchView(view, sub = null) {
  const prevView = state.activeView;
  state.activeView = view;
  let resolvedSub = "";
  if (view === "content") {
    resolvedSub = sub || contentManager.getSubtab() || "channels";
  } else if (view === "config") {
    resolvedSub = sub || state.configTab || "updates";
  }
  state.activeSub = resolvedSub;
  closeSidebarMobile();

  document.querySelectorAll(".view-section").forEach((sec) => {
    sec.classList.toggle("hidden", sec.id !== `view-${view}`);
  });

  syncSidebarAndHeader(view, resolvedSub);

  if (view === "dashboard") loadDashboard();
  else if (view === "users") loadUsers();
  else if (view === "content") contentManager.load(resolvedSub);
  else if (view === "rooms") opsManager.loadRooms();
  else if (view === "notifications") opsManager.loadNotifications();
  else if (view === "config") {
    switchConfigTab(resolvedSub);
    if (prevView !== "config" || !state.configDirty) loadConfig();
  }
  else if (view === "audit") loadAuditLogs();
}

function startAutoRefresh() {
  clearInterval(state.dashTimer);
  // 15-second lightweight polling (Zero-KV, gentle on Workers daily free tier)
  state.dashTimer = setInterval(() => {
    if (!$("autoRefreshToggle")?.checked) return;
    if (state.activeView === "dashboard") loadDashboard(true);
    else if (state.activeView === "rooms") opsManager.loadRooms(true);
  }, 15000);
}

// ==================== DASHBOARD ====================
async function loadDashboard(silent = false) {
  try {
    const data = await AdminApi.stats();
    state.lastStats = data;
    renderDashboard(data);
  } catch (err) {
    if (err.status === 401) {
      setToken("");
      showAuthScreen();
      return;
    }
    if (!silent) showToast(err.message, "error");
  }
}

function renderUsageMonitor(usage) {
  if (!usage) return;
  const fmtNum = (n) => Number(n || 0).toLocaleString("en-US");
  const setBar = (barId, pct, hasActivity = false) => {
    const el = $(barId);
    if (!el) return;
    const clamped = Math.max(0, Math.min(100, Number(pct || 0)));
    const visualWidth = hasActivity && clamped > 0 && clamped < 2 ? 2 : clamped;
    el.style.width = `${visualWidth}%`;
    el.className = `usage-bar-fill ${clamped >= 85 ? "danger" : clamped >= 70 ? "warn" : ""}`;
  };

  const w = usage.workers || { used: 0, limit: 100000, pct: 0 };
  const d1 = usage.d1 || { totalRows: 0, readsPct: 0, writesPct: 0, estReads: 0, rowsRead: 0, rowsWritten: 0, readsLimit: 5000000 };
  const d1RowsRead = Number(d1.rowsRead ?? d1.estReads ?? 0);
  const d1RowsWritten = Number(d1.rowsWritten ?? d1.estWrites ?? 0);
  const d1MaxPct = Math.max(Number(d1.readsPct || 0), Number(d1.writesPct || 0));
  const srcTag = usage.source === "cloudflare-graphql" ? "CF Live" : "D1 Live";

  if ($("cfUsageDayBadge")) $("cfUsageDayBadge").textContent = `${usage.day || ""} • ${srcTag} • Zero-KV`;
  if ($("cfUsageAlert")) $("cfUsageAlert").classList.toggle("hidden", !usage.alert70);

  if ($("usageWorkersPct")) $("usageWorkersPct").textContent = `${Number(w.pct || 0)}%`;
  setBar("usageWorkersBar", w.pct, Number(w.used || 0) > 0);
  if ($("usageWorkersMeta")) {
    $("usageWorkersMeta").textContent = `${fmtNum(w.used)} / ${fmtNum(w.limit || 100000)} req`;
  }

  if ($("usageKvPct")) $("usageKvPct").textContent = "0%";
  setBar("usageKvBar", 0, false);

  if ($("usageD1Pct")) $("usageD1Pct").textContent = `${d1MaxPct}%`;
  setBar("usageD1Bar", d1MaxPct, d1RowsRead > 0 || d1RowsWritten > 0);
  if ($("usageD1Meta")) {
    const writesPart = d1RowsWritten > 0 ? ` • ${fmtNum(d1RowsWritten)} writes` : "";
    const prefix = usage.source === "cloudflare-graphql" ? "" : "~";
    $("usageD1Meta").textContent = `${fmtNum(d1.totalRows)} rows • ${prefix}${fmtNum(d1RowsRead)} reads${writesPart}`;
  }
}

function renderAnalyticsCharts(charts, rooms) {
  const days = charts?.usersByDay || [];
  const total14 = days.reduce((acc, d) => acc + Number(d.count || 0), 0);
  if ($("chartSignupsTotal")) $("chartSignupsTotal").textContent = `+${total14}`;

  const wrap = $("signupsChartWrap");
  if (wrap) {
    const maxVal = Math.max(1, ...days.map((d) => Number(d.count || 0)));
    const barW = 24;
    const gap = 10;
    const chartH = 132;
    const svgW = Math.max(340, days.length * (barW + gap) + 16);
    const barsSvg = days.map((d, idx) => {
      const cnt = Number(d.count || 0);
      const h = Math.max(5, Math.round((cnt / maxVal) * (chartH - 32)));
      const x = 8 + idx * (barW + gap);
      const y = chartH - 22 - h;
      const fill = cnt > 0 ? "url(#reyzoBarGrad)" : "rgba(161,161,170,0.14)";
      return `
        <g>
          <title>${escapeHtml(d.label || "")}: ${cnt}</title>
          <rect x="${x}" y="${y}" width="${barW}" height="${h}" rx="6" fill="${fill}" />
          ${cnt > 0 ? `<text x="${x + barW / 2}" y="${y - 5}" text-anchor="middle" fill="currentColor" font-size="10" font-weight="700" font-family="JetBrains Mono">${cnt}</text>` : ""}
          <text x="${x + barW / 2}" y="${chartH - 5}" text-anchor="middle" fill="#71717a" font-size="9" font-family="JetBrains Mono">${escapeHtml(d.label || "")}</text>
        </g>
      `;
    }).join("");
    wrap.innerHTML = `<svg viewBox="0 0 ${svgW} ${chartH}" width="100%" height="145" role="img" aria-label="14 day signups">
      <defs>
        <linearGradient id="reyzoBarGrad" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stop-color="#f6121d" />
          <stop offset="100%" stop-color="#b90812" />
        </linearGradient>
      </defs>
      ${barsSvg}
    </svg>`;
  }

  const bWrap = $("breakdownChartWrap");
  if (bWrap) {
    const ab = charts?.authBreakdown || { googleOnly: 0, passwordOnly: 0, both: 0 };
    const authTotal = Math.max(1, ab.googleOnly + ab.passwordOnly + ab.both);
    const rmLive = Number(rooms?.liveCount || 0);
    const rmVod = Number(rooms?.vodCount || 0);
    const rmTotal = Math.max(1, rmLive + rmVod);

    const rowHtml = (label, val, pct, color) => `
      <div>
        <div class="breakdown-item-head">
          <span>${escapeHtml(label)}</span>
          <span class="mono">${val} (${pct}%)</span>
        </div>
        <div class="usage-bar-track">
          <div class="usage-bar-fill" style="width:${pct}%;background:${color}"></div>
        </div>
      </div>
    `;

    bWrap.innerHTML = [
      rowHtml("Google Sign-In", ab.googleOnly + ab.both, Math.round(((ab.googleOnly + ab.both) / authTotal) * 100), "#0ea5e9"),
      rowHtml("Email / Password", ab.passwordOnly + ab.both, Math.round(((ab.passwordOnly + ab.both) / authTotal) * 100), "#e50914"),
      rowHtml("Live TV Rooms", rmLive, rmLive + rmVod > 0 ? Math.round((rmLive / rmTotal) * 100) : 0, "#f59e0b"),
      rowHtml("Movie / VOD Rooms", rmVod, rmLive + rmVod > 0 ? Math.round((rmVod / rmTotal) * 100) : 0, "#10b981")
    ].join("");
  }
}

function countryCodeToFlag(cc) {
  const code = String(cc || "").trim().toUpperCase();
  if (!/^[A-Z]{2}$/.test(code)) return "🌍";
  return String.fromCodePoint(...[...code].map((c) => 127397 + c.charCodeAt(0)));
}

function renderSiteDownloads(sd) {
  if (!sd) return;
  const fmtNum = (n) => Number(n || 0).toLocaleString("en-US");
  if ($("siteDlTotal")) $("siteDlTotal").textContent = fmtNum(sd.total);
  if ($("siteDlUnique")) $("siteDlUnique").textContent = fmtNum(sd.unique);
  if ($("siteDlToday")) $("siteDlToday").textContent = `+${fmtNum(sd.today)}`;
  if ($("siteDlWeek")) $("siteDlWeek").textContent = fmtNum(sd.last7d);

  // 7-day bar chart
  const chartWrap = $("siteDlChartWrap");
  const days = Array.isArray(sd.byDay) ? sd.byDay : [];
  if (chartWrap && days.length > 0) {
    const maxVal = Math.max(1, ...days.map((d) => Number(d.count || 0)));
    const barW = 34;
    const gap = 14;
    const chartH = 104;
    const svgW = Math.max(320, days.length * (barW + gap) + 16);
    const bars = days.map((d, idx) => {
      const cnt = Number(d.count || 0);
      const h = Math.max(5, Math.round((cnt / maxVal) * (chartH - 30)));
      const x = 8 + idx * (barW + gap);
      const y = chartH - 20 - h;
      const fill = cnt > 0 ? "url(#reyzoDlGrad)" : "rgba(161,161,170,0.14)";
      return `
        <g>
          <title>${escapeHtml(d.label || "")}: ${cnt}</title>
          <rect x="${x}" y="${y}" width="${barW}" height="${h}" rx="7" fill="${fill}" />
          ${cnt > 0 ? `<text x="${x + barW / 2}" y="${y - 5}" text-anchor="middle" fill="currentColor" font-size="10.5" font-weight="700" font-family="JetBrains Mono">${cnt}</text>` : ""}
          <text x="${x + barW / 2}" y="${chartH - 4}" text-anchor="middle" fill="#71717a" font-size="9.5" font-family="JetBrains Mono">${escapeHtml(d.label || "")}</text>
        </g>
      `;
    }).join("");
    chartWrap.innerHTML = `<svg viewBox="0 0 ${svgW} ${chartH}" width="100%" height="110" role="img" aria-label="7 day downloads">
      <defs>
        <linearGradient id="reyzoDlGrad" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stop-color="#22c55e" />
          <stop offset="100%" stop-color="#15803d" />
        </linearGradient>
      </defs>
      ${bars}
    </svg>`;
  }

  // Countries
  const cWrap = $("siteDlCountries");
  if (cWrap) {
    const list = Array.isArray(sd.byCountry) ? sd.byCountry : [];
    cWrap.innerHTML = list.length === 0
      ? `<span class="muted-text">—</span>`
      : list.map((item) => `
          <span class="site-dl-chip">
            <span>${countryCodeToFlag(item.country)}</span>
            <span>${escapeHtml(item.country || "—")}</span>
            <strong>${fmtNum(item.count)}</strong>
          </span>
        `).join("");
  }

  // Devices
  const dWrap = $("siteDlDevices");
  if (dWrap) {
    const list = Array.isArray(sd.byDevice) ? sd.byDevice : [];
    dWrap.innerHTML = list.length === 0
      ? `<span class="muted-text">—</span>`
      : list.map((item) => `
          <span class="site-dl-chip">
            <span>${escapeHtml(item.device || "Android")}</span>
            <strong>${fmtNum(item.count)}</strong>
          </span>
        `).join("");
  }

  // Live recent downloads feed
  const rWrap = $("siteDlRecentList");
  if (rWrap) {
    const recent = Array.isArray(sd.recent) ? sd.recent : [];
    if (recent.length === 0) {
      rWrap.innerHTML = `<div class="empty-state">${escapeHtml(t("site_dl_empty"))}</div>`;
    } else {
      rWrap.innerHTML = recent.slice(0, 8).map((item) => {
        const flag = countryCodeToFlag(item.country);
        const loc = [item.city, item.country].filter(Boolean).join(", ") || "—";
        return `
          <div class="list-row">
            <div class="list-row-start">
              <span class="mini-avatar" style="font-size:1rem">${flag}</span>
              <div style="min-width:0">
                <div class="list-row-title">${escapeHtml(loc)} <span class="muted-text mono">${escapeHtml(item.device || "Android")}</span></div>
                <div class="list-row-sub mono">${escapeHtml(fmtDate(item.createdAt))}</div>
              </div>
            </div>
            <span class="count-chip mono">${escapeHtml(item.version || "v3.8.1")}</span>
          </div>
        `;
      }).join("");
    }
  }
}

async function loadTopReferrers() {
  const wrap = $("topReferrersList");
  const chip = $("topReferrersTotalChip");
  if (!wrap) return;
  try {
    const res = await AdminApi.getReferrals();
    const list = Array.isArray(res.topReferrers) ? res.topReferrers : [];
    if (chip) chip.textContent = String(res.totalReferralSignups ?? 0);
    const canGrant = (ROLE_RANK[state.me?.role] || 0) >= ROLE_RANK.ADMIN;
    if (list.length === 0) {
      wrap.innerHTML = `<div class="empty-state">${escapeHtml(t("top_referrers_empty"))}</div>`;
      return;
    }
    wrap.innerHTML = list.slice(0, 8).map((u, idx) => `
      <div class="list-row">
        <div class="list-row-start">
          <span class="mini-avatar" style="font-size:0.8rem">#${idx + 1}</span>
          <div style="min-width:0">
            <div class="list-row-title">${escapeHtml(u.fullName || u.username)}${verifiedBadgeSvg(u.isVerified, u.verifiedBadge)}</div>
            <div class="list-row-sub mono">@${escapeHtml(u.username)} • ${Number(u.referralCount || 0)} ✓</div>
          </div>
        </div>
        <div style="display:flex;align-items:center;gap:6px">
          <span class="count-chip mono">${Number(u.referralCount || 0)}</span>
          ${(canGrant && !u.isVerified) ? `<button type="button" class="btn btn-sm btn-verify-off" data-grant-blue-id="${u.id}">✓ ${escapeHtml(t("btn_grant_vip_gold"))}</button>` : ""}
        </div>
      </div>
    `).join("");
    wrap.querySelectorAll("button[data-grant-blue-id]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const uid = parseInt(btn.getAttribute("data-grant-blue-id"), 10);
        btn.disabled = true;
        try {
          await AdminApi.verifyUser(uid, true, "blue", 30);
          showToast(t("toast_user_verified"), "success");
          loadTopReferrers();
        } catch (err) {
          btn.disabled = false;
          showToast(err.message, "error");
        }
      });
    });
  } catch (_) {}
}

function renderDashboard(data) {
  if (!data) return;
  const u = data.users || {};
  const p = data.presence || {};
  const r = data.rooms || {};
  const c = data.config || {};

  $("lastUpdatedLabel").textContent = t("last_updated", { time: fmtDate(data.timestamp || Date.now()) });
  $("kpiTotalUsers").textContent = String(u.total ?? 0);
  $("kpiNewUsers").textContent = t("meta_new_users", { d1: u.new24h ?? 0, d7: u.new7d ?? 0 });

  $("kpiOnlineNow").textContent = String(p.onlineCount ?? 0);
  $("kpiActive24h").textContent = t("meta_active_24h", { n: u.active24h ?? 0 });

  $("kpiActiveRooms").textContent = String(r.activeCount ?? 0);
  $("kpiRoomViewers").textContent = t("meta_room_viewers", { n: r.totalViewers ?? 0 });

  $("kpiBannedUsers").textContent = t("meta_banned_count", { n: u.banned ?? 0 });
  const maintText = c.maintenanceMode ? t("sys_maint_on") : t("sys_maint_off");
  const updText = c.forceUpdate ? t("sys_update_on", { v: c.minVersionCode || 1 }) : t("sys_update_off");
  $("kpiSystemBadges").textContent = `${maintText} • ${updText}`;

  // Update Live Sidebar Badges
  const uBadge = $("navBadgeUsers");
  if (uBadge) {
    uBadge.textContent = String(u.total ?? 0);
    uBadge.classList.toggle("hidden", !u.total);
  }
  const rBadge = $("navBadgeRooms");
  if (rBadge) {
    const activeRooms = Number(r.activeCount || 0);
    rBadge.textContent = String(activeRooms);
    rBadge.classList.toggle("hidden", activeRooms <= 0);
    rBadge.classList.toggle("live", activeRooms > 0);
  }
  const mBadge = $("navBadgeMaint");
  if (mBadge) {
    mBadge.classList.toggle("hidden", !c.maintenanceMode);
  }

  // Sync Quick Toggles
  if ($("quickMaintToggle")) $("quickMaintToggle").checked = !!c.maintenanceMode;
  if ($("quickForceToggle")) $("quickForceToggle").checked = !!c.forceUpdate;
  if ($("quickLatestRelMeta")) {
    $("quickLatestRelMeta").textContent = `v${c.latestVersionName || "3.8.1"} • minCode ${c.minVersionCode || 1}`;
  }

  renderUsageMonitor(data.usage);
  renderAnalyticsCharts(data.charts, r);
  renderSiteDownloads(data.siteDownloads);
  loadTopReferrers();

  // Online users list
  const onlineList = p.onlineUsers || [];
  $("onlineCountBadge").textContent = String(onlineList.length);
  const onlineEl = $("onlineUsersList");
  if (onlineList.length === 0) {
    onlineEl.innerHTML = `<div class="empty-state">${escapeHtml(t("empty_online"))}</div>`;
  } else {
    onlineEl.innerHTML = onlineList.map((ou) => {
      const initial = (ou.displayName || ou.username || "U").trim().slice(0, 1).toUpperCase();
      return `
      <div class="list-row">
        <div class="list-row-start">
          <span class="mini-avatar">${escapeHtml(initial)}</span>
          <div style="min-width:0">
            <div class="list-row-title">${escapeHtml(ou.displayName || ou.username)} <span class="muted-text mono">@${escapeHtml(ou.username)}</span></div>
            <div class="list-row-sub">${ou.activeRoomCode ? `${escapeHtml(ou.activeRoomTitle || ou.activeRoomCode)} (#${escapeHtml(ou.activeRoomCode)})` : escapeHtml(ou.email || "Online")}</div>
          </div>
        </div>
        <span class="status-badge status-active">LIVE</span>
      </div>
    `;
    }).join("");
  }

  // Recent audit logs
  const logs = data.recentAuditLogs || [];
  const auditEl = $("dashAuditList");
  if (logs.length === 0) {
    auditEl.innerHTML = `<div class="empty-state">${escapeHtml(t("empty_audit"))}</div>`;
  } else {
    auditEl.innerHTML = logs.map((lg) => `
      <div class="list-row">
        <div style="min-width:0">
          <div class="list-row-title"><span class="status-badge ${auditBadgeClass(lg.action)} mono">${escapeHtml(lg.action)}</span></div>
          <div class="list-row-sub" style="margin-top:4px">${escapeHtml(lg.adminEmail)} • ${escapeHtml(lg.targetType)} #${escapeHtml(lg.targetId)}</div>
        </div>
        <span class="muted-text" style="flex-shrink:0">${escapeHtml(fmtDate(lg.createdAt))}</span>
      </div>
    `).join("");
  }
}

// ==================== USERS MANAGEMENT ====================
async function loadUsers() {
  const q = $("usersSearchInput").value.trim();
  const role = $("usersRoleFilter").value;
  const status = $("usersStatusFilter").value;
  const tbody = $("usersTableBody");
  tbody.innerHTML = `<tr><td colspan="6" class="empty-cell">...</td></tr>`;

  try {
    const res = await AdminApi.listUsers({ q, role, status, page: state.usersPage, limit: 20 });
    state.usersCache = res.users || [];
    state.usersTotalPages = res.totalPages || 1;
    renderUsersTable(res);
  } catch (err) {
    tbody.innerHTML = `<tr><td colspan="6" class="empty-cell">${escapeHtml(err.message)}</td></tr>`;
    showToast(err.message, "error");
  }
}

function verifiedBadgeSvg(isVerified, badgeType = "blue") {
  if (!isVerified) return "";
  const style = ["blue", "gold", "staff"].includes((badgeType || "").toLowerCase()) ? badgeType.toLowerCase() : "blue";
  const color = style === "gold" ? "#F59E0B" : (style === "staff" ? "#E50914" : "#1D9BF0");
  const title = style === "gold" ? "VIP Verified" : (style === "staff" ? "REYZO Staff Verified" : "Verified");
  return `<span class="verified-badge-ic badge-${style}" title="${title}" aria-label="${title}"><svg viewBox="0 0 24 24"><path fill="${color}" d="M22.25 12c0-1.43-.88-2.67-2.19-3.34.46-1.39.2-2.9-.81-3.91s-2.52-1.27-3.91-.81c-.66-1.31-1.91-2.19-3.34-2.19s-2.67.88-3.33 2.19c-1.4-.46-2.91-.2-3.92.81s-1.26 2.52-.8 3.91c-1.31.67-2.2 1.91-2.2 3.34s.89 2.67 2.2 3.34c-.46 1.39-.21 2.9.8 3.91s2.52 1.26 3.91.81c.67 1.31 1.91 2.19 3.34 2.19s2.68-.88 3.34-2.19c1.39.45 2.9.2 3.91-.81s1.27-2.52.81-3.91c1.31-.67 2.19-1.91 2.19-3.34z"/><path fill="#FFFFFF" d="M10.54 16.2L6.8 12.46l1.42-1.42 2.32 2.32 5.24-5.24 1.42 1.42-6.66 6.66z"/></svg></span>`;
}

function renderUsersTable(res) {
  const tbody = $("usersTableBody");
  const users = res.users || [];
  const myRank = ROLE_RANK[state.me?.role] || 0;

  if (users.length === 0) {
    tbody.innerHTML = `<tr><td colspan="6" class="empty-cell">${escapeHtml(t("empty_users"))}</td></tr>`;
  } else {
    tbody.innerHTML = users.map((u) => {
      const targetRank = ROLE_RANK[u.role] || 0;
      const isSelf = u.id === state.me?.id;
      const canVerify = myRank >= ROLE_RANK.ADMIN;
      const canEdit = myRank >= ROLE_RANK.ADMIN && (isSelf || state.me?.role === "SUPER_ADMIN" || targetRank < myRank);
      const canBan = !isSelf && u.role !== "SUPER_ADMIN" && targetRank < myRank;
      const canDelete = !isSelf && u.role !== "SUPER_ADMIN" && myRank >= ROLE_RANK.ADMIN && (u.role !== "ADMIN" || state.me?.role === "SUPER_ADMIN");
      const canNotify = myRank >= ROLE_RANK.ADMIN;

      const authTags = [
        u.isGoogleLinked ? "Google" : "",
        u.hasPassword ? "Password" : ""
      ].filter(Boolean).join(" + ") || "—";

      const statusHtml = u.isBanned
        ? `<span class="status-badge status-banned" title="${escapeHtml(u.banReason)}">${escapeHtml(t("status_banned"))}</span>`
        : `<span class="status-badge status-active">${escapeHtml(t("status_active"))}</span>`;

      const userInitial = (u.fullName || u.username || "U").trim().slice(0, 1).toUpperCase();
      const vBadge = verifiedBadgeSvg(u.isVerified, u.verifiedBadge);
      const verifyBtnClass = u.isVerified
        ? `btn btn-sm btn-verify-on badge-${escapeHtml(u.verifiedBadge || "blue")}`
        : "btn btn-sm btn-verify-off";
      return `
        <tr>
          <td data-label="${escapeHtml(t("col_user"))}">
            <div class="user-row-flex">
              <span class="mini-avatar">${escapeHtml(userInitial)}</span>
              <div class="user-cell">
                <span class="user-cell-name">${escapeHtml(u.fullName || u.username)}${vBadge}</span>
                <span class="user-cell-meta">@${escapeHtml(u.username)} • ${escapeHtml(u.email)}</span>
                ${u.isBanned && u.banReason ? `<span class="muted-text">⚠ ${escapeHtml(u.banReason)}</span>` : ""}
              </div>
            </div>
          </td>
          <td data-label="${escapeHtml(t("col_role"))}"><span class="role-badge ${roleBadgeClass(u.role)}">${escapeHtml(u.role)}</span></td>
          <td data-label="${escapeHtml(t("col_status"))}">${statusHtml}</td>
          <td data-label="${escapeHtml(t("col_auth"))}" class="mono muted-text">${escapeHtml(authTags)}</td>
          <td data-label="${escapeHtml(t("col_dates"))}">
            <div class="user-cell">
              <span>${escapeHtml(fmtDate(u.lastLoginAt))}</span>
              <span class="muted-text">${escapeHtml(fmtDate(u.createdAt))}</span>
            </div>
          </td>
          <td data-label="${escapeHtml(t("col_actions"))}">
            <div class="actions-cell">
              ${canVerify ? `<button type="button" class="${verifyBtnClass}" data-action="verify" data-id="${u.id}">✓ ${escapeHtml(u.isVerified ? t("btn_verified_tag") : t("btn_verify"))}</button>` : ""}
              <button type="button" class="btn btn-ghost btn-sm" data-action="details" data-id="${u.id}">${escapeHtml(t("btn_user_details"))}</button>
              ${canNotify ? `<button type="button" class="btn btn-ghost btn-sm" data-action="notify" data-id="${u.id}">🔔 ${escapeHtml(t("btn_send_direct_notif"))}</button>` : ""}
              ${canEdit ? `<button type="button" class="btn btn-secondary btn-sm" data-action="edit" data-id="${u.id}">${escapeHtml(t("btn_edit"))}</button>` : ""}
              ${canBan ? `<button type="button" class="btn ${u.isBanned ? "btn-success" : "btn-danger"} btn-sm" data-action="ban" data-id="${u.id}">${escapeHtml(u.isBanned ? t("btn_unban") : t("btn_ban"))}</button>` : ""}
              ${canDelete ? `<button type="button" class="btn btn-ghost btn-sm" data-action="delete" data-id="${u.id}">${escapeHtml(t("btn_delete"))}</button>` : ""}
            </div>
          </td>
        </tr>
      `;
    }).join("");
  }

  $("usersPaginationInfo").textContent = t("pagination_text", {
    page: res.page || 1,
    pages: res.totalPages || 1,
    total: res.total || 0
  });
  $("btnUsersPrev").disabled = (res.page || 1) <= 1;
  $("btnUsersNext").disabled = (res.page || 1) >= (res.totalPages || 1);
}

async function openUserDetailsModal(userId) {
  const body = $("userDetailsBody");
  if (!body) return;
  body.innerHTML = `<div class="empty-state">...</div>`;
  openModal("userDetailsModal");
  try {
    const res = await AdminApi.getUserDetails(userId);
    const u = res.user;
    if (!u) return;
    const avatarSrc = u.avatarBase64
      ? (u.avatarBase64.startsWith("data:") ? u.avatarBase64 : `data:image/jpeg;base64,${u.avatarBase64}`)
      : (u.photoUri && u.photoUri.startsWith("http") ? u.photoUri : "");
    const avatarHtml = avatarSrc
      ? `<img src="${escapeHtml(avatarSrc)}" alt="Avatar" />`
      : `<span>${escapeHtml((u.fullName || u.username || "U").slice(0, 1).toUpperCase())}</span>`;
    const logs = u.recentAuditLogs || [];
    const canNotify = (ROLE_RANK[state.me?.role] || 0) >= ROLE_RANK.ADMIN;

    body.innerHTML = `
      <div class="user-detail-hero">
        <div class="user-detail-avatar">${avatarHtml}</div>
        <div style="flex:1">
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
            <strong style="font-size:1.05rem">${escapeHtml(u.fullName || u.username)}${verifiedBadgeSvg(u.isVerified, u.verifiedBadge)}</strong>
            <span class="role-badge ${roleBadgeClass(u.role)}">${escapeHtml(u.role)}</span>
            <span class="status-badge ${u.isBanned ? "status-banned" : "status-active"}">${escapeHtml(u.isBanned ? t("status_banned") : t("status_active"))}</span>
          </div>
          <div class="user-cell-meta" style="margin-top:4px">@${escapeHtml(u.username)} • ${escapeHtml(u.email)}</div>
        </div>
        ${canNotify ? `<button type="button" id="btnDetailNotifyUser" class="btn btn-primary btn-sm">🔔 ${escapeHtml(t("btn_send_direct_notif"))}</button>` : ""}
      </div>

      <div class="detail-kv-grid">
        <div class="detail-kv"><div class="detail-kv-label">User ID / Lang</div><div class="detail-kv-val mono">#${u.id} • ${(u.appLang || "ar").toUpperCase()}</div></div>
        <div class="detail-kv"><div class="detail-kv-label">Friends</div><div class="detail-kv-val mono">${Number(u.friendsCount || 0)} 👥</div></div>
        <div class="detail-kv"><div class="detail-kv-label">Verification</div><div class="detail-kv-val">${u.isVerified ? `${verifiedBadgeSvg(true, u.verifiedBadge)} ${(u.verifiedBadge || "blue").toUpperCase()}` : "—"}</div></div>
        <div class="detail-kv"><div class="detail-kv-label">Auth Methods</div><div class="detail-kv-val mono">${[u.isGoogleLinked ? "Google" : "", u.hasPassword ? "Password" : ""].filter(Boolean).join(" + ") || "—"}</div></div>
        <div class="detail-kv"><div class="detail-kv-label">Last Login</div><div class="detail-kv-val">${escapeHtml(fmtDate(u.lastLoginAt))}</div></div>
        <div class="detail-kv"><div class="detail-kv-label">Registered</div><div class="detail-kv-val">${escapeHtml(fmtDate(u.createdAt))}</div></div>
        <div class="detail-kv"><div class="detail-kv-label">Ban Status</div><div class="detail-kv-val">${u.isBanned ? `⚠ ${escapeHtml(u.banReason || "Banned")} (${escapeHtml(fmtDate(u.bannedAt))})` : "Clean"}</div></div>
      </div>

      <div class="field">
        <label>Recent Admin Audit History</label>
        <div class="list-stack">
          ${logs.length === 0 ? `<div class="empty-state" style="padding:14px">${escapeHtml(t("empty_audit"))}</div>` : logs.map((lg) => `
            <div class="list-row">
              <div>
                <div class="list-row-title mono">${escapeHtml(lg.action)}</div>
                <div class="list-row-sub">${escapeHtml(lg.adminEmail)} • ${escapeHtml(JSON.stringify(lg.details || {}))}</div>
              </div>
              <span class="muted-text">${escapeHtml(fmtDate(lg.createdAt))}</span>
            </div>
          `).join("")}
        </div>
      </div>
    `;

    $("btnDetailNotifyUser")?.addEventListener("click", () => {
      closeModal("userDetailsModal");
      switchView("notifications");
      opsManager.openTargetedNotification(u.username || u.email);
    });
  } catch (err) {
    body.innerHTML = `<div class="empty-state">${escapeHtml(err.message)}</div>`;
  }
}

async function exportUsersData(format) {
  try {
    const res = await AdminApi.exportUsers();
    const list = res.users || [];
    const dateTag = new Date().toISOString().slice(0, 10);
    if (format === "json") {
      downloadBlob(`reyzo-users-${dateTag}.json`, JSON.stringify(list, null, 2), "application/json;charset=utf-8");
    } else {
      const headers = ["id", "username", "fullName", "email", "role", "isVerified", "verifiedBadge", "isBanned", "banReason", "isGoogleLinked", "hasPassword", "appLang", "createdAt", "lastLoginAt"];
      const csvEsc = (v) => `"${String(v ?? "").replace(/"/g, '""')}"`;
      const rows = [headers.join(","), ...list.map((u) => headers.map((h) => csvEsc(u[h])).join(","))];
      downloadBlob(`reyzo-users-${dateTag}.csv`, "\uFEFF" + rows.join("\n"), "text/csv;charset=utf-8");
    }
    showToast(`✓ Exported ${list.length} users (${format.toUpperCase()})`, "success");
  } catch (err) {
    showToast(err.message, "error");
  }
}

function openVerifyUserModal(userId) {
  const u = state.usersCache.find((x) => x.id === userId);
  if (!u) return;
  $("verifyUserId").value = String(u.id);
  $("verifyModalTargetInfo").textContent = `${u.fullName || u.username} (@${u.username} • ${u.email})`;
  const currentBadge = u.verifiedBadge || "blue";
  document.querySelectorAll("#verifyBadgePicker .badge-choice-card").forEach((card) => {
    const b = card.getAttribute("data-badge");
    const radio = card.querySelector('input[type="radio"]');
    const isSel = b === currentBadge;
    card.classList.toggle("selected", isSel);
    if (radio) radio.checked = isSel;
  });
  const removeBtn = $("btnRemoveVerification");
  if (removeBtn) removeBtn.classList.toggle("hidden", !u.isVerified);
  $("btnVerifyConfirm").textContent = u.isVerified ? t("btn_update_verify") : t("btn_grant_verify");
  openModal("verifyUserModal");
}

function openEditUserModal(userId) {
  const u = state.usersCache.find((x) => x.id === userId);
  if (!u) return;
  $("editUserId").value = String(u.id);
  $("editFullName").value = u.fullName || "";
  $("editUsername").value = u.username || "";
  $("editEmail").value = u.email || "";
  $("editNewPassword").value = "";
  if ($("editIsVerified")) $("editIsVerified").checked = !!u.isVerified;
  if ($("editVerifiedBadge")) $("editVerifiedBadge").value = u.verifiedBadge || "blue";

  const roleSel = $("editRole");
  const isSuper = state.me?.role === "SUPER_ADMIN";
  Array.from(roleSel.options).forEach((opt) => {
    if (opt.value === "ADMIN" || opt.value === "SUPER_ADMIN") {
      opt.disabled = !isSuper;
    }
  });
  roleSel.value = u.role || "USER";
  roleSel.disabled = u.id === state.me?.id;
  openModal("editUserModal");
}

function openBanUserModal(userId) {
  const u = state.usersCache.find((x) => x.id === userId);
  if (!u) return;
  const willBan = !u.isBanned;
  $("banUserId").value = String(u.id);
  $("banTargetState").value = willBan ? "1" : "0";
  $("banModalTitle").textContent = willBan ? t("modal_ban_user") : t("modal_unban_user");
  $("banModalTargetInfo").textContent = `${u.fullName || u.username} (@${u.username} • ${u.email})`;
  $("banReasonWrap").classList.toggle("hidden", !willBan);
  $("banReasonInput").value = u.banReason || "";
  $("btnBanConfirm").className = `btn ${willBan ? "btn-danger" : "btn-success"}`;
  openModal("banUserModal");
}

function openDeleteUserModal(userId) {
  const u = state.usersCache.find((x) => x.id === userId);
  if (!u) return;
  $("deleteUserId").value = String(u.id);
  $("deleteModalTargetInfo").textContent = t("delete_warning", { user: `${u.fullName || u.username} (${u.email})` });
  openModal("deleteUserModal");
}

// ==================== REMOTE APP CONFIG & RELEASE HISTORY ====================
function renderReleaseHistory(list) {
  state.releaseHistory = Array.isArray(list) ? list : [];
  const el = $("releaseHistoryList");
  const cnt = $("releaseHistoryCount");
  if (cnt) cnt.textContent = `${state.releaseHistory.length} / 5`;
  if (!el) return;
  const isAdmin = (ROLE_RANK[state.me?.role] || 0) >= ROLE_RANK.ADMIN;

  if (state.releaseHistory.length === 0) {
    el.innerHTML = `<div class="empty-state" style="padding:14px">${escapeHtml(t("release_history_empty"))}</div>`;
    return;
  }

  el.innerHTML = state.releaseHistory.map((rel, idx) => `
    <div class="release-row">
      <div class="user-cell">
        <span class="user-cell-name mono">v${escapeHtml(rel.latest_version_name)} <span class="muted-text">(minCode ${Number(rel.min_version_code || 1)})</span> ${idx === 0 ? `<span class="status-badge status-active">CURRENT</span>` : ""}</span>
        <span class="user-cell-meta">${escapeHtml(rel.update_url)}</span>
        <span class="muted-text" style="font-size:0.75rem">${escapeHtml(rel.saved_by || "")} • ${escapeHtml(fmtDate(rel.saved_at))}</span>
      </div>
      ${isAdmin ? `<button type="button" class="btn btn-secondary btn-sm" data-rollback-id="${escapeHtml(rel.id)}" data-rollback-ver="v${escapeHtml(rel.latest_version_name)}">↺ ${escapeHtml(t("btn_rollback"))}</button>` : ""}
    </div>
  `).join("");
}

function updateDeltaPatchSummaryBadge() {
  const badge = $("deltaPatchSummaryBadge");
  if (!badge) return;
  const patchUrl = ($("cfgPatchUrl")?.value || "").trim();
  const patchBytes = parseInt($("cfgPatchSizeBytes")?.value || "0", 10) || 0;
  const fullBytes = parseInt($("cfgFullApkSizeBytes")?.value || "0", 10) || 0;
  const fromCode = parseInt($("cfgPatchFromCode")?.value || "0", 10) || 0;
  if (patchUrl && patchBytes > 0) {
    const patchMb = (patchBytes / (1024 * 1024)).toFixed(1);
    let txt = `⚡ ${patchMb} MB`;
    if (fromCode > 0) txt += ` (from #${fromCode})`;
    if (fullBytes > patchBytes) {
      const pctSaved = Math.round((1 - patchBytes / fullBytes) * 100);
      txt += ` • -${pctSaved}%`;
    }
    badge.className = "test-result-pill ok";
    badge.textContent = txt;
  } else {
    badge.className = "test-result-pill hidden";
    badge.textContent = "";
  }
}

function updateSectionMaintBadge() {
  const badge = $("sectionMaintActiveBadge");
  if (!badge) return;
  const ids = ["smLiveTvEnabled", "smMoviesEnabled", "smSeriesEnabled", "smWatchTogetherEnabled", "smAiAssistantEnabled"];
  const activeCount = ids.reduce((acc, id) => acc + ($(id)?.checked ? 1 : 0), 0);
  badge.textContent = `${activeCount} / 5`;
}

function populateConfigForm(c) {
  $("cfgMaintenanceMode").checked = !!c.maintenance_mode;
  $("cfgMaintenanceMsg").value = c.maintenance_message || "";
  if ($("cfgMaintenanceMsgEn")) $("cfgMaintenanceMsgEn").value = c.maintenance_message_en || "";
  if ($("cfgMaintenanceMsgFr")) $("cfgMaintenanceMsgFr").value = c.maintenance_message_fr || "";
  if ($("cfgAnnouncementEnabled")) $("cfgAnnouncementEnabled").checked = !!c.announcement_enabled;
  $("cfgAnnouncementText").value = c.announcement_text || "";
  if ($("cfgAnnouncementTextEn")) $("cfgAnnouncementTextEn").value = c.announcement_text_en || "";
  if ($("cfgAnnouncementTextFr")) $("cfgAnnouncementTextFr").value = c.announcement_text_fr || "";

  // Per-Screen Maintenance
  const sm = c.section_maintenance || {};
  const setSm = (key, chkId, msgId) => {
    const entry = sm[key] || {};
    if ($(chkId)) $(chkId).checked = !!entry.enabled;
    if ($(msgId)) $(msgId).value = entry.message || "";
  };
  setSm("live_tv", "smLiveTvEnabled", "smLiveTvMsg");
  setSm("movies", "smMoviesEnabled", "smMoviesMsg");
  setSm("series", "smSeriesEnabled", "smSeriesMsg");
  setSm("watch_together", "smWatchTogetherEnabled", "smWatchTogetherMsg");
  setSm("ai_assistant", "smAiAssistantEnabled", "smAiAssistantMsg");
  updateSectionMaintBadge();

  $("cfgForceUpdate").checked = !!c.force_update;
  $("cfgMinVersionCode").value = String(c.min_version_code || 44);
  $("cfgLatestVersionName").value = c.latest_version_name || "3.5.0";
  $("cfgUpdateUrl").value = c.update_url || "";
  if ($("cfgBridgeApkUrl")) $("cfgBridgeApkUrl").value = c.bridge_apk_url || "";
  if ($("cfgFullApkSha256")) $("cfgFullApkSha256").value = c.full_apk_sha256 || "";
  if ($("cfgFullApkSizeBytes")) $("cfgFullApkSizeBytes").value = String(c.full_apk_size_bytes || 0);
  if ($("cfgPatchUrl")) $("cfgPatchUrl").value = c.patch_url || "";
  if ($("cfgPatchFromCode")) $("cfgPatchFromCode").value = String(c.patch_from_version_code || 0);
  if ($("cfgPatchSizeBytes")) $("cfgPatchSizeBytes").value = String(c.patch_size_bytes || 0);
  if ($("cfgPatchSha256")) $("cfgPatchSha256").value = c.patch_sha256 || "";
  if ($("cfgPatchBaseSha256")) $("cfgPatchBaseSha256").value = c.patch_base_sha256 || "";
  state.abiUpdates = (c.abi_updates && typeof c.abi_updates === "object") ? c.abi_updates : {};
  updateDeltaPatchSummaryBadge();

  $("cfgUpdateMsg").value = c.update_message || "";
  if ($("cfgUpdateMsgEn")) $("cfgUpdateMsgEn").value = c.update_message_en || "";
  if ($("cfgUpdateMsgFr")) $("cfgUpdateMsgFr").value = c.update_message_fr || "";
  if ($("cfgChangelogAr")) $("cfgChangelogAr").value = c.changelog_ar || "";
  if ($("cfgChangelogEn")) $("cfgChangelogEn").value = c.changelog_en || "";
  if ($("cfgChangelogFr")) $("cfgChangelogFr").value = c.changelog_fr || "";

  renderReleaseHistory(c.release_history || []);

  const ff = c.feature_flags || {};
  $("flagWatchTogether").checked = ff.watch_together_enabled !== false;
  $("flagRegistration").checked = ff.registration_enabled !== false;
  $("flagGuestMode").checked = ff.guest_mode_enabled !== false;
  $("flagGoogleSignIn").checked = ff.google_signin_enabled !== false;

  $("cfgAdsEnabled").checked = c.ads_enabled !== false;
  $("cfgAdSeconds").value = String(c.ad_seconds ?? 10);
  $("cfgAdUrl").value = c.ad_url || "";
  $("cfgBannerBadge").value = c.banner_badge || "";
  $("cfgBannerTitle").value = c.banner_title || "";
  $("cfgBannerStreamId").value = c.banner_stream_id || "";
  if ($("cfgHomeBgMode")) $("cfgHomeBgMode").value = c.home_bg_mode === "static" ? "static" : "dynamic";

  if ($("cfgTelegramChannelUrl")) $("cfgTelegramChannelUrl").value = c.telegram_channel_url || "https://t.me/reyzo_official";
  if ($("cfgSupportUrl")) $("cfgSupportUrl").value = c.support_url || "https://t.me/REYZO_Support";
  if ($("cfgSupportEmail")) $("cfgSupportEmail").value = c.support_email || "reyzonsupport@gmail.com";
  if ($("cfgAiEnabled")) $("cfgAiEnabled").checked = c.ai_enabled !== false;
  if ($("cfgAiDailyLimit")) $("cfgAiDailyLimit").value = String(c.ai_daily_limit ?? 20);
  if ($("cfgGeminiApiKey")) $("cfgGeminiApiKey").value = "";
  $("geminiSavedNotice")?.classList.toggle("hidden", !(c.has_gemini_api_key || c.has_gemini_env_secret));
  if ($("cfgReferralBadgeGoal")) $("cfgReferralBadgeGoal").value = String(c.referral_badge_goal ?? 5);
  if ($("cfgReferralBadgeDays")) $("cfgReferralBadgeDays").value = String(c.referral_badge_duration_days ?? 30);

  $("cfgXtreamHost").value = c.xtream_host || "";
  // Credentials are write-only for security (never expose raw username/password in UI)
  $("cfgXtreamUser").value = "";
  $("cfgXtreamPass").value = "";
  $("xtreamSavedNotice")?.classList.toggle("hidden", !c.has_xtream_credentials);

  $("configUpdatedMeta").textContent = c.updated_at
    ? t("config_updated_by", { by: c.updated_by || "system", time: fmtDate(c.updated_at) })
    : "—";
  $("navBadgeMaint")?.classList.toggle("hidden", !c.maintenance_mode);
  setConfigDirty(false);
}

async function loadConfig() {
  try {
    const res = await AdminApi.getConfig();
    populateConfigForm(res.config || {});
  } catch (err) {
    showToast(err.message, "error");
  }
}

async function saveConfig(e) {
  e.preventDefault();
  const btn = $("btnSaveConfig");
  btn.disabled = true;
  try {
    const bridgeUrlVal = $("cfgBridgeApkUrl")?.value.trim() || "";
    const payload = {
      maintenance_mode: $("cfgMaintenanceMode").checked,
      maintenance_message: $("cfgMaintenanceMsg").value.trim(),
      maintenance_message_en: $("cfgMaintenanceMsgEn")?.value.trim() || "",
      maintenance_message_fr: $("cfgMaintenanceMsgFr")?.value.trim() || "",
      section_maintenance: {
        live_tv: {
          enabled: !!$("smLiveTvEnabled")?.checked,
          message: $("smLiveTvMsg")?.value.trim() || ""
        },
        movies: {
          enabled: !!$("smMoviesEnabled")?.checked,
          message: $("smMoviesMsg")?.value.trim() || ""
        },
        series: {
          enabled: !!$("smSeriesEnabled")?.checked,
          message: $("smSeriesMsg")?.value.trim() || ""
        },
        watch_together: {
          enabled: !!$("smWatchTogetherEnabled")?.checked,
          message: $("smWatchTogetherMsg")?.value.trim() || ""
        },
        ai_assistant: {
          enabled: !!$("smAiAssistantEnabled")?.checked,
          message: $("smAiAssistantMsg")?.value.trim() || ""
        }
      },
      announcement_enabled: $("cfgAnnouncementEnabled") ? $("cfgAnnouncementEnabled").checked : true,
      announcement_text: $("cfgAnnouncementText").value.trim(),
      announcement_text_en: $("cfgAnnouncementTextEn")?.value.trim() || "",
      announcement_text_fr: $("cfgAnnouncementTextFr")?.value.trim() || "",
      force_update: $("cfgForceUpdate").checked,
      min_version_code: parseInt($("cfgMinVersionCode").value, 10) || 1,
      latest_version_name: $("cfgLatestVersionName").value.trim(),
      update_url: $("cfgUpdateUrl").value.trim(),
      bridge_apk_url: bridgeUrlVal,
      bridge_version_code: bridgeUrlVal ? 45 : 0,
      full_apk_sha256: $("cfgFullApkSha256")?.value.trim().toLowerCase() || "",
      full_apk_size_bytes: parseInt($("cfgFullApkSizeBytes")?.value || "0", 10) || 0,
      patch_url: $("cfgPatchUrl")?.value.trim() || "",
      patch_from_version_code: parseInt($("cfgPatchFromCode")?.value || "0", 10) || 0,
      patch_size_bytes: parseInt($("cfgPatchSizeBytes")?.value || "0", 10) || 0,
      patch_sha256: $("cfgPatchSha256")?.value.trim().toLowerCase() || "",
      patch_base_sha256: $("cfgPatchBaseSha256")?.value.trim().toLowerCase() || "",
      abi_updates: state.abiUpdates || {},
      update_message: $("cfgUpdateMsg").value.trim(),
      update_message_en: $("cfgUpdateMsgEn")?.value.trim() || "",
      update_message_fr: $("cfgUpdateMsgFr")?.value.trim() || "",
      changelog_ar: $("cfgChangelogAr")?.value.trim() || "",
      changelog_en: $("cfgChangelogEn")?.value.trim() || "",
      changelog_fr: $("cfgChangelogFr")?.value.trim() || "",
      ads_enabled: $("cfgAdsEnabled").checked,
      ad_seconds: parseInt($("cfgAdSeconds").value, 10) || 0,
      ad_url: $("cfgAdUrl").value.trim(),
      banner_badge: $("cfgBannerBadge").value.trim(),
      banner_title: $("cfgBannerTitle").value.trim(),
      banner_stream_id: $("cfgBannerStreamId").value.trim(),
      home_bg_mode: $("cfgHomeBgMode")?.value === "static" ? "static" : "dynamic",
      telegram_channel_url: $("cfgTelegramChannelUrl")?.value.trim() || "",
      support_url: $("cfgSupportUrl")?.value.trim() || "",
      support_email: $("cfgSupportEmail")?.value.trim() || "",
      ai_enabled: $("cfgAiEnabled") ? $("cfgAiEnabled").checked : true,
      ai_daily_limit: Math.max(1, Math.min(200, parseInt($("cfgAiDailyLimit")?.value || "20", 10) || 20)),
      referral_badge_goal: Math.max(1, Math.min(50, parseInt($("cfgReferralBadgeGoal")?.value || "5", 10) || 5)),
      referral_badge_duration_days: (() => {
        const parsed = parseInt($("cfgReferralBadgeDays")?.value ?? "30", 10);
        return Number.isNaN(parsed) ? 30 : Math.max(0, Math.min(365, parsed));
      })(),
      xtream_host: $("cfgXtreamHost").value.trim(),
      feature_flags: {
        watch_together_enabled: $("flagWatchTogether").checked,
        registration_enabled: $("flagRegistration").checked,
        guest_mode_enabled: $("flagGuestMode").checked,
        google_signin_enabled: $("flagGoogleSignIn").checked
      }
    };
    const xu = $("cfgXtreamUser").value.trim();
    const xp = $("cfgXtreamPass").value.trim();
    const gKey = $("cfgGeminiApiKey")?.value.trim() || "";
    if (xu) payload.xtream_username = xu;
    if (xp) payload.xtream_password = xp;
    if (gKey) payload.gemini_api_key = gKey;

    const res = await AdminApi.saveConfig(payload);
    populateConfigForm(res.config || {});
    showToast(t("toast_config_saved"), "success");
  } catch (err) {
    showToast(err.message, "error");
  } finally {
    btn.disabled = (ROLE_RANK[state.me?.role] || 0) < ROLE_RANK.ADMIN;
  }
}

// ==================== AUDIT LOGS ====================
async function loadAuditLogs() {
  const action = $("auditActionFilter").value;
  const tbody = $("auditTableBody");
  tbody.innerHTML = `<tr><td colspan="5" class="empty-cell">...</td></tr>`;

  try {
    const res = await AdminApi.listAuditLogs({ action, page: state.auditPage, limit: 30 });
    state.auditTotalPages = res.totalPages || 1;
    const logs = res.logs || [];
    if (logs.length === 0) {
      tbody.innerHTML = `<tr><td colspan="5" class="empty-cell">${escapeHtml(t("empty_audit"))}</td></tr>`;
    } else {
      tbody.innerHTML = logs.map((lg) => `
        <tr>
          <td data-label="${escapeHtml(t("audit_col_time"))}" class="muted-text">${escapeHtml(fmtDate(lg.createdAt))}</td>
          <td data-label="${escapeHtml(t("audit_col_admin"))}">
            <div class="user-cell">
              <span>${escapeHtml(lg.adminEmail)}</span>
              <span class="role-badge ${roleBadgeClass(lg.adminRole)}">${escapeHtml(lg.adminRole)}</span>
            </div>
          </td>
          <td data-label="${escapeHtml(t("audit_col_action"))}"><span class="status-badge ${auditBadgeClass(lg.action)} mono">${escapeHtml(lg.action)}</span></td>
          <td data-label="${escapeHtml(t("audit_col_target"))}" class="mono muted-text">${escapeHtml(lg.targetType)} #${escapeHtml(lg.targetId)}</td>
          <td data-label="${escapeHtml(t("audit_col_details"))}" class="mono muted-text" style="max-width:300px;word-break:break-word">${escapeHtml(JSON.stringify(lg.details || {}))}</td>
        </tr>
      `).join("");
    }
    $("auditPaginationInfo").textContent = t("pagination_text", {
      page: res.page || 1,
      pages: res.totalPages || 1,
      total: res.total || 0
    });
    $("btnAuditPrev").disabled = (res.page || 1) <= 1;
    $("btnAuditNext").disabled = (res.page || 1) >= (res.totalPages || 1);
  } catch (err) {
    tbody.innerHTML = `<tr><td colspan="5" class="empty-cell">${escapeHtml(err.message)}</td></tr>`;
    showToast(err.message, "error");
  }
}

// ==================== COMMAND PALETTE (CTRL+K) ====================
function getCommandItems() {
  const isAdmin = (ROLE_RANK[state.me?.role] || 0) >= ROLE_RANK.ADMIN;
  const navItems = [
    { group: "nav", label: t("nav_dashboard"), sub: t("nav_grp_overview"), run: () => switchView("dashboard") },
    { group: "nav", label: t("nav_channels"), sub: t("nav_grp_media"), run: () => switchView("content", "channels") },
    { group: "nav", label: t("nav_categories"), sub: t("nav_grp_media"), run: () => switchView("content", "categories") },
    { group: "nav", label: t("nav_vod"), sub: t("nav_grp_media"), run: () => switchView("content", "vod") },
    { group: "nav", label: t("nav_users"), sub: t("nav_grp_community"), run: () => switchView("users") },
    { group: "nav", label: t("nav_rooms"), sub: t("nav_grp_community"), run: () => switchView("rooms") },
    { group: "nav", label: t("nav_notifications"), sub: t("nav_grp_community"), run: () => switchView("notifications") },
    { group: "nav", label: t("nav_updates"), sub: t("nav_grp_system"), run: () => switchView("config", "updates") },
    { group: "nav", label: t("nav_maintenance"), sub: t("nav_grp_system"), run: () => switchView("config", "maintenance") },
    { group: "nav", label: t("nav_features"), sub: t("nav_grp_system"), run: () => switchView("config", "features") },
    { group: "nav", label: t("nav_streaming"), sub: t("nav_grp_system"), run: () => switchView("config", "streaming") },
    { group: "nav", label: t("nav_audit"), sub: t("nav_grp_system"), run: () => switchView("audit") }
  ];

  const actionItems = [
    { group: "act", label: t("cmd_act_refresh_dash"), sub: t("nav_dashboard"), run: () => { switchView("dashboard"); } }
  ];
  if (isAdmin) {
    actionItems.push(
      { group: "act", label: t("cmd_act_add_channel"), sub: t("nav_channels"), run: () => { switchView("content", "channels"); setTimeout(() => $("btnAddChannel")?.click(), 180); } },
      { group: "act", label: t("cmd_act_add_category"), sub: t("nav_categories"), run: () => { switchView("content", "categories"); setTimeout(() => $("btnAddCategory")?.click(), 180); } },
      { group: "act", label: t("cmd_act_add_vod"), sub: t("nav_vod"), run: () => { switchView("content", "vod"); setTimeout(() => $("btnAddVod")?.click(), 180); } },
      { group: "act", label: t("cmd_act_new_notif"), sub: t("nav_notifications"), run: () => { switchView("notifications"); setTimeout(() => $("btnNewNotification")?.click(), 120); } },
      { group: "act", label: t("cmd_act_bulk_server"), sub: t("nav_channels"), run: () => { switchView("content", "channels"); setTimeout(() => $("btnBulkReplaceServer")?.click(), 180); } }
    );
  }
  return [...navItems, ...actionItems];
}

function renderCommandResults(query = "") {
  const listEl = $("cmdResultsList");
  if (!listEl) return;
  const q = query.trim().toLowerCase();
  const all = getCommandItems();
  const filtered = q
    ? all.filter((item) => item.label.toLowerCase().includes(q) || item.sub.toLowerCase().includes(q))
    : all;
  state.cmdItems = filtered;
  state.cmdIndex = Math.min(state.cmdIndex, Math.max(0, filtered.length - 1));

  if (filtered.length === 0) {
    listEl.innerHTML = `<div class="empty-state">${escapeHtml(t("cmd_empty"))}</div>`;
    return;
  }

  let html = "";
  let idxCounter = 0;
  const navGroup = filtered.filter((x) => x.group === "nav");
  const actGroup = filtered.filter((x) => x.group === "act");

  if (navGroup.length > 0) {
    html += `<div class="cmd-section-title">${escapeHtml(t("cmd_sec_nav"))}</div>`;
    navGroup.forEach((item) => {
      const i = idxCounter++;
      html += `<button type="button" class="cmd-item ${i === state.cmdIndex ? "selected" : ""}" data-cmd-idx="${i}">
        <span>${escapeHtml(item.label)}</span>
        <span class="cmd-item-sub">${escapeHtml(item.sub)}</span>
      </button>`;
    });
  }

  if (actGroup.length > 0) {
    html += `<div class="cmd-section-title">${escapeHtml(t("cmd_sec_actions"))}</div>`;
    actGroup.forEach((item) => {
      const i = idxCounter++;
      html += `<button type="button" class="cmd-item ${i === state.cmdIndex ? "selected" : ""}" data-cmd-idx="${i}">
        <span>${escapeHtml(item.label)}</span>
        <span class="cmd-item-sub">${escapeHtml(item.sub)}</span>
      </button>`;
    });
  }

  listEl.innerHTML = html;
}

function openCommandPalette() {
  if (!state.me) return;
  state.cmdIndex = 0;
  const input = $("cmdSearchInput");
  if (input) input.value = "";
  renderCommandResults("");
  openModal("cmdModal");
  setTimeout(() => input?.focus(), 30);
}

// ==================== EVENT WIRING ====================
function bindEvents() {
  // Language switchers (strictly buttons with data-lang so preview buttons stay isolated)
  document.querySelectorAll(".lang-btn[data-lang]").forEach((btn) => {
    btn.addEventListener("click", () => {
      applyLanguage(btn.getAttribute("data-lang"));
      updateHeaderForView(state.activeView, state.activeSub);
      if (state.lastStats) renderDashboard(state.lastStats);
      if (state.activeView === "users" && state.usersCache.length) loadUsers();
      if (state.activeView === "content") contentManager.load(state.activeSub);
      if (state.activeView === "rooms") opsManager.loadRooms();
      if (state.activeView === "notifications") opsManager.loadNotifications();
      if (state.activeView === "config") renderReleaseHistory(state.releaseHistory);
    });
  });

  // Theme switcher (Obsidian Dark / Daylight Light)
  document.querySelectorAll(".btn-theme-toggle").forEach((btn) => {
    btn.addEventListener("click", () => {
      const current = document.documentElement.getAttribute("data-theme") === "light" ? "light" : "dark";
      applyTheme(current === "light" ? "dark" : "light");
    });
  });

  // Desktop sidebar collapse toggle
  $("btnToggleSidebar")?.addEventListener("click", () => {
    const isCollapsed = $("appShell")?.classList.contains("sidebar-collapsed");
    applySidebarCollapsed(!isCollapsed);
  });

  // Password visibility toggles
  document.querySelectorAll("[data-toggle-pass]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const target = $(btn.getAttribute("data-toggle-pass"));
      if (!target) return;
      target.type = target.type === "password" ? "text" : "password";
    });
  });

  // Command Palette (Ctrl+K / Cmd+K / Button)
  $("btnOpenCmd")?.addEventListener("click", openCommandPalette);
  $("cmdSearchInput")?.addEventListener("input", (e) => {
    state.cmdIndex = 0;
    renderCommandResults(e.target.value);
  });
  $("cmdSearchInput")?.addEventListener("keydown", (e) => {
    if (e.key === "ArrowDown") {
      e.preventDefault();
      if (state.cmdItems.length > 0) {
        state.cmdIndex = (state.cmdIndex + 1) % state.cmdItems.length;
        renderCommandResults($("cmdSearchInput").value);
      }
    } else if (e.key === "ArrowUp") {
      e.preventDefault();
      if (state.cmdItems.length > 0) {
        state.cmdIndex = (state.cmdIndex - 1 + state.cmdItems.length) % state.cmdItems.length;
        renderCommandResults($("cmdSearchInput").value);
      }
    } else if (e.key === "Enter") {
      e.preventDefault();
      const item = state.cmdItems[state.cmdIndex];
      if (item) {
        closeModal("cmdModal");
        item.run();
      }
    }
  });
  $("cmdResultsList")?.addEventListener("click", (e) => {
    const btn = e.target.closest("button[data-cmd-idx]");
    if (!btn) return;
    const idx = parseInt(btn.getAttribute("data-cmd-idx"), 10);
    const item = state.cmdItems[idx];
    if (item) {
      closeModal("cmdModal");
      item.run();
    }
  });
  document.addEventListener("keydown", (e) => {
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "k") {
      if (state.me) {
        e.preventDefault();
        openCommandPalette();
      }
    } else if (e.key === "Escape") {
      document.querySelectorAll(".modal-backdrop:not(.hidden)").forEach((m) => m.classList.add("hidden"));
    }
  });

  // Auth tabs
  $("tabBtnLogin").addEventListener("click", () => {
    showAuthAlert("");
    $("tabBtnLogin").classList.add("active");
    $("tabBtnOwner").classList.remove("active");
    $("loginForm").classList.remove("hidden");
    $("ownerForm").classList.add("hidden");
  });

  $("tabBtnOwner").addEventListener("click", () => {
    showAuthAlert("");
    $("tabBtnOwner").classList.add("active");
    $("tabBtnLogin").classList.remove("active");
    $("ownerForm").classList.remove("hidden");
    $("loginForm").classList.add("hidden");
  });

  // Login submit
  $("loginForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    showAuthAlert("");
    const btn = $("btnLoginSubmit");
    btn.disabled = true;
    try {
      const loginRes = await AdminApi.login($("loginIdentifier").value.trim(), $("loginPassword").value);
      if (!loginRes.token) throw new Error("Missing token");
      setToken(loginRes.token);
      const meRes = await AdminApi.me();
      enterAppShell(meRes.user);
    } catch (err) {
      setToken("");
      const msg = err.status === 403 && err.data?.errorType === "FORBIDDEN"
        ? t("err_not_admin")
        : (err.message || "Login failed");
      showAuthAlert(msg, "error");
    } finally {
      btn.disabled = false;
    }
  });

  // Owner send OTP code
  $("btnOwnerSendCode").addEventListener("click", async () => {
    showAuthAlert("");
    const btn = $("btnOwnerSendCode");
    btn.disabled = true;
    try {
      const email = $("ownerEmail").value.trim();
      const res = await AdminApi.ownerRequestCode(email);
      $("ownerStep2").classList.remove("hidden");
      showAuthAlert(t("owner_code_sent", { email: res.maskedEmail || email }), "success");
    } catch (err) {
      showAuthAlert(err.message, "error");
    } finally {
      btn.disabled = false;
    }
  });

  // Owner activate submit
  $("ownerForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    showAuthAlert("");
    const btn = $("btnOwnerActivate");
    btn.disabled = true;
    try {
      const res = await AdminApi.ownerActivate({
        email: $("ownerEmail").value.trim(),
        code: $("ownerCode").value.trim(),
        fullName: $("ownerFullName").value.trim(),
        password: $("ownerNewPassword").value
      });
      setToken(res.token);
      const meRes = await AdminApi.me();
      enterAppShell(meRes.user);
      showToast(t("toast_saved"), "success");
    } catch (err) {
      showAuthAlert(err.message, "error");
    } finally {
      btn.disabled = false;
    }
  });

  // Logout
  $("btnLogout").addEventListener("click", () => {
    setToken("");
    showAuthScreen();
  });

  // Sidebar mobile toggle
  $("btnOpenSidebar").addEventListener("click", () => {
    $("sidebar").classList.add("open");
    $("sidebarBackdrop").classList.remove("hidden");
  });
  $("btnCloseSidebar").addEventListener("click", closeSidebarMobile);
  $("sidebarBackdrop").addEventListener("click", closeSidebarMobile);

  // 4-Pillar Navigation (supports view + optional sub-section)
  document.querySelectorAll(".nav-item").forEach((btn) => {
    btn.addEventListener("click", () => {
      switchView(btn.getAttribute("data-view"), btn.getAttribute("data-sub") || null);
    });
  });
  document.querySelectorAll("[data-jump]").forEach((btn) => {
    btn.addEventListener("click", () => {
      switchView(btn.getAttribute("data-jump"), btn.getAttribute("data-jump-sub") || null);
    });
  });

  // Dashboard refresh & Quick Toggles
  $("btnRefreshDash").addEventListener("click", () => loadDashboard(false));
  $("btnCopyDownloadSite")?.addEventListener("click", async () => {
    const url = "https://reyzo-tv.pages.dev";
    try {
      await navigator.clipboard.writeText(url);
      showToast(t("site_dl_copied"), "success");
    } catch {
      const ta = document.createElement("textarea");
      ta.value = url;
      document.body.appendChild(ta);
      ta.select();
      document.execCommand("copy");
      ta.remove();
      showToast(t("site_dl_copied"), "success");
    }
  });
  $("quickMaintToggle")?.addEventListener("change", async (e) => {
    const val = e.target.checked;
    try {
      await AdminApi.saveConfig({ maintenance_mode: val });
      showToast(t("toast_config_saved"), "success");
      loadDashboard(true);
    } catch (err) {
      e.target.checked = !val;
      showToast(err.message, "error");
    }
  });
  $("quickForceToggle")?.addEventListener("change", async (e) => {
    const val = e.target.checked;
    try {
      await AdminApi.saveConfig({ force_update: val });
      showToast(t("toast_config_saved"), "success");
      loadDashboard(true);
    } catch (err) {
      e.target.checked = !val;
      showToast(err.message, "error");
    }
  });

  // Users filters, export & pagination
  let searchTimer = null;
  $("usersSearchInput").addEventListener("input", () => {
    clearTimeout(searchTimer);
    searchTimer = setTimeout(() => {
      state.usersPage = 1;
      loadUsers();
    }, 300);
  });
  $("usersRoleFilter").addEventListener("change", () => { state.usersPage = 1; loadUsers(); });
  $("usersStatusFilter").addEventListener("change", () => { state.usersPage = 1; loadUsers(); });
  $("btnReloadUsers").addEventListener("click", () => loadUsers());
  $("btnExportUsersCsv")?.addEventListener("click", () => exportUsersData("csv"));
  $("btnExportUsersJson")?.addEventListener("click", () => exportUsersData("json"));
  $("btnUsersPrev").addEventListener("click", () => {
    if (state.usersPage > 1) { state.usersPage--; loadUsers(); }
  });
  $("btnUsersNext").addEventListener("click", () => {
    if (state.usersPage < state.usersTotalPages) { state.usersPage++; loadUsers(); }
  });

  // Users table row actions
  $("usersTableBody").addEventListener("click", (e) => {
    const btn = e.target.closest("button[data-action]");
    if (!btn) return;
    const action = btn.getAttribute("data-action");
    const id = parseInt(btn.getAttribute("data-id"), 10);
    if (action === "verify") openVerifyUserModal(id);
    else if (action === "details") openUserDetailsModal(id);
    else if (action === "notify") {
      const u = state.usersCache.find((x) => x.id === id);
      if (u) {
        switchView("notifications");
        opsManager.openTargetedNotification(u.username || u.email);
      }
    }
    else if (action === "edit") openEditUserModal(id);
    else if (action === "ban") openBanUserModal(id);
    else if (action === "delete") openDeleteUserModal(id);
  });

  // Verify User badge picker cards
  $("verifyBadgePicker")?.addEventListener("click", (e) => {
    const card = e.target.closest(".badge-choice-card");
    if (!card) return;
    document.querySelectorAll("#verifyBadgePicker .badge-choice-card").forEach((c) => {
      const sel = c === card;
      c.classList.toggle("selected", sel);
      const r = c.querySelector('input[type="radio"]');
      if (r) r.checked = sel;
    });
  });

  // Verify User submit (grant or update badge)
  $("verifyUserForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const id = parseInt($("verifyUserId").value, 10);
    const selectedRadio = document.querySelector('#verifyBadgePicker input[name="verifyBadgeStyle"]:checked');
    const badge = selectedRadio ? selectedRadio.value : "blue";
    try {
      await AdminApi.verifyUser(id, true, badge);
      closeModal("verifyUserModal");
      showToast(t("toast_user_verified"), "success");
      loadUsers();
    } catch (err) {
      showToast(err.message, "error");
    }
  });

  // Remove Verification button
  $("btnRemoveVerification")?.addEventListener("click", async () => {
    const id = parseInt($("verifyUserId").value, 10);
    try {
      await AdminApi.verifyUser(id, false, "blue");
      closeModal("verifyUserModal");
      showToast(t("toast_user_unverified"), "success");
      loadUsers();
    } catch (err) {
      showToast(err.message, "error");
    }
  });

  // Edit User submit
  $("editUserForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const id = parseInt($("editUserId").value, 10);
    const payload = {
      fullName: $("editFullName").value.trim(),
      username: $("editUsername").value.trim(),
      email: $("editEmail").value.trim(),
      role: $("editRole").value
    };
    if ($("editIsVerified")) payload.isVerified = $("editIsVerified").checked;
    if ($("editVerifiedBadge")) payload.verifiedBadge = $("editVerifiedBadge").value;
    const newPass = $("editNewPassword").value;
    if (newPass) payload.newPassword = newPass;

    try {
      await AdminApi.updateUser(id, payload);
      closeModal("editUserModal");
      showToast(t("toast_user_updated"), "success");
      loadUsers();
    } catch (err) {
      showToast(err.message, "error");
    }
  });

  // Ban/Unban submit
  $("banUserForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const id = parseInt($("banUserId").value, 10);
    const willBan = $("banTargetState").value === "1";
    const reason = $("banReasonInput").value.trim();
    try {
      await AdminApi.banUser(id, willBan, reason);
      closeModal("banUserModal");
      showToast(willBan ? t("toast_user_banned") : t("toast_user_unbanned"), "success");
      loadUsers();
    } catch (err) {
      showToast(err.message, "error");
    }
  });

  // Delete user submit
  $("deleteUserForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const id = parseInt($("deleteUserId").value, 10);
    try {
      await AdminApi.deleteUser(id);
      closeModal("deleteUserModal");
      showToast(t("toast_user_deleted"), "success");
      loadUsers();
    } catch (err) {
      showToast(err.message, "error");
    }
  });

  // Config sub-tabs switching (synced with Sidebar & Breadcrumbs)
  document.querySelectorAll("[data-config-tab]").forEach((btn) => {
    btn.addEventListener("click", () => {
      switchConfigTab(btn.getAttribute("data-config-tab"));
    });
  });

  // Track unsaved changes inside configForm
  $("configForm")?.addEventListener("input", () => setConfigDirty(true));
  $("configForm")?.addEventListener("change", () => setConfigDirty(true));

  // Remote config submit + GitHub sync + APK URL tester + Rollback + Clear Xtream
  $("configForm").addEventListener("submit", saveConfig);

  // Per-Screen Maintenance live badge counter
  ["smLiveTvEnabled", "smMoviesEnabled", "smSeriesEnabled", "smWatchTogetherEnabled", "smAiAssistantEnabled"].forEach((id) => {
    $(id)?.addEventListener("change", updateSectionMaintBadge);
  });
  ["cfgPatchUrl", "cfgPatchFromCode", "cfgPatchSizeBytes", "cfgFullApkSizeBytes"].forEach((id) => {
    $(id)?.addEventListener("input", updateDeltaPatchSummaryBadge);
  });

  $("btnFetchGithubRelease")?.addEventListener("click", async () => {
    const btn = $("btnFetchGithubRelease");
    const syncBadge = $("githubSyncBadge");
    const testBadge = $("apkTestResultBadge");
    btn.disabled = true;
    if (syncBadge) {
      syncBadge.className = "test-result-pill";
      syncBadge.textContent = "⏳ GitHub...";
    }
    try {
      const res = await AdminApi.latestGithubRelease();
      if (res.versionName) $("cfgLatestVersionName").value = res.versionName;
      if (res.apkUrl) $("cfgUpdateUrl").value = res.apkUrl;
      if (res.suggestedVersionCode) $("cfgMinVersionCode").value = String(res.suggestedVersionCode);
      if ($("cfgFullApkSha256")) $("cfgFullApkSha256").value = res.fullApkSha256 || "";
      if ($("cfgFullApkSizeBytes")) $("cfgFullApkSizeBytes").value = String(res.fullApkSizeBytes || 0);
      if ($("cfgPatchUrl")) $("cfgPatchUrl").value = res.patchUrl || "";
      if ($("cfgPatchFromCode")) $("cfgPatchFromCode").value = String(res.patchFromVersionCode || 0);
      if ($("cfgPatchSizeBytes")) $("cfgPatchSizeBytes").value = String(res.patchSizeBytes || 0);
      if ($("cfgPatchSha256")) $("cfgPatchSha256").value = res.patchSha256 || "";
      if ($("cfgPatchBaseSha256")) $("cfgPatchBaseSha256").value = res.patchBaseSha256 || "";
      state.abiUpdates = (res.abis && typeof res.abis === "object") ? res.abis : {};
      updateDeltaPatchSummaryBadge();
      setConfigDirty(true);

      const verLabel = res.tag || (res.versionName ? `v${res.versionName}` : "latest");
      const vcSuffix = res.suggestedVersionCode ? ` • code ${res.suggestedVersionCode}` : "";
      const arm64Bytes = state.abiUpdates["arm64-v8a"]?.full_apk_size_bytes || 0;
      const abiSuffix = arm64Bytes ? ` • arm64 ${(arm64Bytes / (1024 * 1024)).toFixed(1)}MB` : "";
      const patchSuffix = res.patchUrl && res.patchSizeBytes
        ? ` • ⚡ ${(res.patchSizeBytes / (1024 * 1024)).toFixed(1)}MB patch`
        : "";
      if (syncBadge) {
        syncBadge.className = "test-result-pill ok";
        syncBadge.textContent = `✓ ${verLabel}${vcSuffix}${abiSuffix}${patchSuffix}`;
      }
      showToast(t("toast_github_synced", { v: verLabel }), "success");

      // Automatically verify fetched APK link reachability in background
      if (res.apkUrl && testBadge) {
        testBadge.className = "test-result-pill";
        testBadge.textContent = "Testing APK...";
        try {
          const tr = await AdminApi.testUrl(res.apkUrl);
          const sizeTxt = tr.sizeMB ? ` • ${tr.sizeMB} MB` : "";
          testBadge.className = `test-result-pill ${tr.ok ? "ok" : "fail"}`;
          testBadge.textContent = tr.ok ? `✓ HTTP ${tr.status}${sizeTxt}` : `✕ ${tr.statusText || ("HTTP " + tr.status)}`;
        } catch (_) {
          testBadge.classList.add("hidden");
        }
      }
    } catch (err) {
      if (syncBadge) {
        syncBadge.className = "test-result-pill fail";
        syncBadge.textContent = `✕ ${err.message}`;
      }
      showToast(err.message, "error");
    } finally {
      btn.disabled = false;
    }
  });

  $("btnTestApkUrl")?.addEventListener("click", async () => {
    const url = $("cfgUpdateUrl").value.trim();
    const badge = $("apkTestResultBadge");
    if (!url) {
      showToast("Enter update URL first", "error");
      return;
    }
    const btn = $("btnTestApkUrl");
    btn.disabled = true;
    if (badge) {
      badge.className = "test-result-pill";
      badge.textContent = "Testing...";
    }
    try {
      const r = await AdminApi.testUrl(url);
      if (badge) {
        badge.className = `test-result-pill ${r.ok ? "ok" : "fail"}`;
        const sizeTxt = r.sizeMB ? ` • ${r.sizeMB} MB` : "";
        badge.textContent = r.ok ? `✓ HTTP ${r.status}${sizeTxt} • ${r.latencyMs}ms` : `✕ ${r.statusText || ("HTTP " + r.status)}`;
      }
      showToast(r.ok ? `✓ APK reachable (HTTP ${r.status})` : `✕ APK test failed (${r.statusText || r.status})`, r.ok ? "success" : "error");
    } catch (err) {
      if (badge) {
        badge.className = "test-result-pill fail";
        badge.textContent = `✕ ${err.message}`;
      }
      showToast(err.message, "error");
    } finally {
      btn.disabled = false;
    }
  });

  $("releaseHistoryList")?.addEventListener("click", async (e) => {
    const btn = e.target.closest("button[data-rollback-id]");
    if (!btn) return;
    const id = btn.getAttribute("data-rollback-id");
    const ver = btn.getAttribute("data-rollback-ver") || "";
    if (!window.confirm(t("confirm_rollback", { v: ver }))) return;
    btn.disabled = true;
    try {
      const res = await AdminApi.rollbackRelease(id);
      populateConfigForm(res.config || {});
      showToast(t("toast_rollback_ok", { v: ver }), "success");
    } catch (err) {
      showToast(err.message, "error");
      btn.disabled = false;
    }
  });

  $("btnClearXtreamCreds")?.addEventListener("click", async () => {
    if (!window.confirm(t("confirm_delete_generic"))) return;
    try {
      const res = await AdminApi.saveConfig({ clear_xtream_credentials: true });
      populateConfigForm(res.config || {});
      showToast(t("toast_config_saved"), "success");
    } catch (err) {
      showToast(err.message, "error");
    }
  });

  // Audit filters & pagination
  $("auditActionFilter").addEventListener("change", () => { state.auditPage = 1; loadAuditLogs(); });
  $("btnReloadAudit").addEventListener("click", () => loadAuditLogs());
  $("btnAuditPrev").addEventListener("click", () => {
    if (state.auditPage > 1) { state.auditPage--; loadAuditLogs(); }
  });
  $("btnAuditNext").addEventListener("click", () => {
    if (state.auditPage < state.auditTotalPages) { state.auditPage++; loadAuditLogs(); }
  });

  // Modal close buttons & backdrop click
  document.querySelectorAll("[data-close-modal]").forEach((btn) => {
    btn.addEventListener("click", () => closeModal(btn.getAttribute("data-close-modal")));
  });
  document.querySelectorAll(".modal-backdrop").forEach((backdrop) => {
    backdrop.addEventListener("click", (e) => {
      if (e.target === backdrop) backdrop.classList.add("hidden");
    });
  });
}

// ==================== INIT ====================
applyTheme(localStorage.getItem("reyzo_admin_theme") || "dark");
applySidebarCollapsed(localStorage.getItem("reyzo_admin_sidebar_collapsed") === "1");
applyLanguage(getLang());
bindEvents();
contentManager.bindEvents();
opsManager.bindEvents();
restoreSession();
