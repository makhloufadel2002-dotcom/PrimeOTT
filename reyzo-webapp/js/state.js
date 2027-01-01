/**
 * REYZO TV WEB — Reactive App State, Cloud Sync, Heartbeat & UI Primitives
 */
import { CONFIG, getWebDeviceId } from "./config.js";
import { ReyzoApi } from "./api.js";
import { escHtml, getLang, tr, verifiedBadgeHtml } from "./i18n.js";

function loadJson(key, fallback) {
  try {
    const raw = localStorage.getItem(key);
    return raw ? JSON.parse(raw) : fallback;
  } catch (_) {
    return fallback;
  }
}

export const State = {
  activeTab: "home",
  user: loadJson("reyzo_web_user", null),
  token: localStorage.getItem("reyzo_web_jwt") || "",
  isGuest: !localStorage.getItem("reyzo_web_jwt"),
  appConfig: null,
  hiddenTmdbSet: new Set(),
  vodOverridesMap: new Map(),
  catalogVersion: "0",
  liveCategories: [],
  liveChannels: [],
  favoriteChannels: new Set(loadJson("reyzo_web_fav_channels", [])),
  favorites: loadJson("reyzo_web_favorites", []),
  history: loadJson("reyzo_web_history", []),
  continueWatching: loadJson("reyzo_web_progress", []),
  topPicks: loadJson("reyzo_web_top_picks", []),
  friends: [],
  incomingRequests: [],
  incomingInvites: [],
  notifications: [],
  activeRoom: null,
  activeRoomCode: "",
  activeRoomTitle: "",
  currentPendingInvite: null,
  aiEnabled: true,
  aiDailyLimit: 20,
  telegramUrl: CONFIG.TELEGRAM_FALLBACK
};

const listeners = new Map();
export function onState(event, fn) {
  if (!listeners.has(event)) listeners.set(event, new Set());
  listeners.get(event).add(fn);
}
export function emitState(event, payload) {
  (listeners.get(event) || []).forEach((fn) => {
    try { fn(payload); } catch (_) {}
  });
}

export function setAuthSession(token, user) {
  State.token = token || "";
  State.user = user || null;
  State.isGuest = !token || !user;
  if (token && user) {
    localStorage.setItem("reyzo_web_jwt", token);
    localStorage.setItem("reyzo_web_user", JSON.stringify(user));
  } else {
    localStorage.removeItem("reyzo_web_jwt");
    localStorage.removeItem("reyzo_web_user");
  }
  updateHeaderUserChip();
  emitState("auth", user);
}

export function logoutUser() {
  if (State.user?.username) {
    ReyzoApi.goOffline(State.user.username).catch(() => {});
  }
  setAuthSession("", null);
  State.friends = [];
  State.incomingRequests = [];
  State.incomingInvites = [];
  showToast(tr("تم تسجيل الخروج بنجاح", "Déconnecté avec succès", "Signed out successfully"), "success");
}

export function updateHeaderUserChip() {
  const avEl = document.getElementById("headerAvatar");
  const nameEl = document.getElementById("headerUserName");
  if (!avEl || !nameEl) return;
  if (State.user && !State.isGuest) {
    const display = State.user.fullName || State.user.username || "User";
    if (State.user.avatarBase64) {
      avEl.innerHTML = `<img src="data:image/jpeg;base64,${State.user.avatarBase64}" alt="" />`;
    } else {
      avEl.textContent = display.trim().slice(0, 1).toUpperCase() || "R";
    }
    nameEl.innerHTML = `${escHtml(display.split(" ")[0])}${verifiedBadgeHtml(State.user.isVerified, State.user.verifiedBadge, "vbadge-sm")}`;
  } else {
    avEl.textContent = "R";
    nameEl.textContent = tr("تسجيل الدخول", "Connexion", "Sign In");
  }
}

// ==================== FAVORITES & WATCH PROGRESS ====================
export function isFavorite(id) {
  return State.favorites.some((x) => String(x.id) === String(id));
}

export function toggleFavorite(item) {
  const idx = State.favorites.findIndex((x) => String(x.id) === String(item.id));
  if (idx >= 0) {
    State.favorites.splice(idx, 1);
    showToast(tr("تمت الإزالة من قائمتي", "Retiré de Ma Liste", "Removed from My List"));
  } else {
    State.favorites.unshift({ ...item, savedAt: Date.now() });
    showToast(tr("تمت الإضافة إلى قائمتي ✓", "Ajouté à Ma Liste ✓", "Added to My List ✓"), "success");
  }
  localStorage.setItem("reyzo_web_favorites", JSON.stringify(State.favorites.slice(0, 120)));
  emitState("favorites", State.favorites);
  return idx < 0;
}

export function toggleFavoriteChannel(chId) {
  const key = String(chId);
  if (State.favoriteChannels.has(key)) State.favoriteChannels.delete(key);
  else State.favoriteChannels.add(key);
  localStorage.setItem("reyzo_web_fav_channels", JSON.stringify(Array.from(State.favoriteChannels)));
  emitState("favChannels", State.favoriteChannels);
}

export function recordWatchProgress(item, positionMs = 60_000, durationMs = 5_400_000, season = 0, episode = 0) {
  if (!item || !item.id) return;
  const entry = {
    itemId: String(item.id),
    id: String(item.id),
    mediaType: item.isSeries ? "tv" : "movie",
    isSeries: !!item.isSeries,
    title: item.title || "Untitled",
    posterUrl: item.posterUrl || item.backdropUrl || "",
    backdropUrl: item.backdropUrl || item.posterUrl || "",
    rating: item.rating || "7.5",
    season: Number(season || 0),
    episode: Number(episode || 0),
    positionMs: Math.max(0, Number(positionMs || 0)),
    durationMs: Math.max(1, Number(durationMs || 5_400_000)),
    updatedAt: Date.now()
  };

  State.continueWatching = [entry, ...State.continueWatching.filter((x) => String(x.itemId || x.id) !== entry.itemId)].slice(0, 30);
  State.history = [entry, ...State.history.filter((x) => String(x.itemId || x.id) !== entry.itemId)].slice(0, 60);
  localStorage.setItem("reyzo_web_progress", JSON.stringify(State.continueWatching));
  localStorage.setItem("reyzo_web_history", JSON.stringify(State.history));
  emitState("progress", State.continueWatching);

  if (State.user && !State.isGuest) {
    ReyzoApi.syncProgress([entry]).catch(() => {});
    ReyzoApi.updatePresenceShowcase({
      nowWatching: {
        title: entry.title,
        type: entry.mediaType,
        id: entry.itemId,
        poster: entry.posterUrl,
        roomCode: State.activeRoomCode || ""
      }
    }).catch(() => {});
  }
}

export async function pullCloudProgress() {
  if (!State.user || State.isGuest) return;
  try {
    const res = await ReyzoApi.getProgress();
    if (res.success && Array.isArray(res.items) && res.items.length > 0) {
      const merged = new Map();
      for (const local of State.continueWatching) {
        merged.set(String(local.itemId || local.id), local);
      }
      for (const remote of res.items) {
        const key = String(remote.itemId);
        const existing = merged.get(key);
        if (!existing || Number(remote.updatedAt || 0) >= Number(existing.updatedAt || 0)) {
          merged.set(key, {
            ...remote,
            id: key,
            isSeries: remote.mediaType === "tv",
            backdropUrl: remote.posterUrl || ""
          });
        }
      }
      State.continueWatching = Array.from(merged.values())
        .sort((a, b) => Number(b.updatedAt || 0) - Number(a.updatedAt || 0))
        .slice(0, 30);
      localStorage.setItem("reyzo_web_progress", JSON.stringify(State.continueWatching));
      emitState("progress", State.continueWatching);
    }
  } catch (_) {}
}

export function computeCinephileStats() {
  const hist = State.history || [];
  const movies = hist.filter((x) => !x.isSeries).length;
  const series = hist.filter((x) => x.isSeries).length;
  const totalWatchMinutes = Math.max(
    hist.reduce((acc, x) => acc + Math.max(15, Math.round((x.positionMs || 900_000) / 60_000)), 0),
    (movies * 42) + (series * 28)
  );
  const badges = [];
  if (movies >= 5) badges.push(tr("عاشق السينما", "Cinéphile", "Cinema Lover"));
  if (series >= 3) badges.push(tr("مدمن المسلسلات", "Sérievore", "Binge Watcher"));
  if (State.favorites.length >= 3) badges.push(tr("جامع الروائع", "Collectionneur", "Curator"));
  if (badges.length === 0) badges.push(tr("عضو REYZO", "Membre REYZO", "REYZO Member"));
  return { moviesWatched: movies, seriesWatched: series, totalWatchMinutes, favoritesCount: State.favorites.length, badges };
}

// ==================== LIVE CONFIG, MAINTENANCE & HEARTBEAT ====================
export function applyLiveConfig(cfg) {
  if (!cfg) return;
  State.appConfig = cfg;
  State.aiEnabled = cfg.ai_enabled !== false;
  State.aiDailyLimit = Number(cfg.ai_daily_limit || 20);
  if (cfg.telegram_channel_url) State.telegramUrl = cfg.telegram_channel_url;

  // Toggle REYZO AI FAB
  document.getElementById("fabReyzoAi")?.classList.toggle("hidden", !State.aiEnabled);

  // Maintenance overlay
  const maint = cfg.maintenance || {};
  const overlay = document.getElementById("maintenanceOverlay");
  if (overlay) {
    if (maint.enabled) {
      document.getElementById("maintenanceTitle").textContent = tr("وضع الصيانة", "Mode Maintenance", "Maintenance Mode");
      document.getElementById("maintenanceMsg").textContent = maint.message || tr("نعود قريباً بتحسينات جديدة.", "De retour très bientôt.", "Back soon with improvements.");
      const tg = document.getElementById("maintenanceTelegram");
      if (tg) tg.href = State.telegramUrl;
      overlay.classList.remove("hidden");
    } else {
      overlay.classList.add("hidden");
    }
  }

  // Announcement Strip
  const strip = document.getElementById("announcementStrip");
  const annText = (cfg.announcement_text || "").trim();
  if (strip) {
    if (cfg.announcement_enabled && annText && sessionStorage.getItem("reyzo_dismissed_ann") !== annText) {
      document.getElementById("announcementText").textContent = annText;
      strip.classList.remove("hidden");
    } else {
      strip.classList.add("hidden");
    }
  }

  // Instant Sync: if catalog_version bumped on D1, reload live TV channels!
  if (cfg.catalog_version && State.catalogVersion !== "0" && String(cfg.catalog_version) !== String(State.catalogVersion)) {
    emitState("catalogBumped", String(cfg.catalog_version));
  }
}

let heartbeatTimer = null;

export async function performHeartbeat() {
  try {
    const payload = {
      username: State.user?.username || "",
      email: State.user?.email || "",
      displayName: State.user?.fullName || State.user?.username || "",
      isGuest: State.isGuest,
      deviceId: getWebDeviceId(),
      lang: getLang(),
      activeRoomCode: State.activeRoomCode || "",
      activeRoomTitle: State.activeRoomTitle || ""
    };
    const res = await ReyzoApi.heartbeat(payload);
    if (res.liveConfig) applyLiveConfig(res.liveConfig);

    // Real-time Verified Badge & Role Sync (no re-login needed!)
    if (State.user && !State.isGuest && res.success) {
      const changed = State.user.isVerified !== !!res.isVerified || State.user.verifiedBadge !== (res.verifiedBadge || "");
      State.user.isVerified = !!res.isVerified;
      State.user.verifiedBadge = res.verifiedBadge || "";
      State.user.role = res.role || State.user.role || "USER";
      if (changed) {
        localStorage.setItem("reyzo_web_user", JSON.stringify(State.user));
        updateHeaderUserChip();
        emitState("auth", State.user);
      }
    }

    // Notifications badge
    State.notifications = Array.isArray(res.notifications) ? res.notifications : [];
    const badge = document.getElementById("notifBadgeCount");
    if (badge) {
      const cnt = State.notifications.length;
      badge.textContent = cnt > 9 ? "9+" : String(cnt);
      badge.classList.toggle("hidden", cnt === 0);
    }

    // Live Incoming Room Invites banner
    State.incomingInvites = Array.isArray(res.invites) ? res.invites : [];
    State.incomingRequests = Array.isArray(res.friendRequests) ? res.friendRequests : [];
    const firstInv = State.incomingInvites[0];
    const invBanner = document.getElementById("roomInviteBanner");
    if (firstInv && invBanner && State.activeRoomCode !== firstInv.roomCode && sessionStorage.getItem(`dismiss_inv_${firstInv.inviteId}`) !== "1") {
      State.currentPendingInvite = firstInv;
      document.getElementById("inviteToastTitle").textContent = tr(
        `دعوة مشاهدة جماعية من ${firstInv.fromDisplayName}`,
        `Invitation de ${firstInv.fromDisplayName}`,
        `Watch Party invite from ${firstInv.fromDisplayName}`
      );
      document.getElementById("inviteToastSub").textContent = `${firstInv.streamTitle || firstInv.roomName} • ${firstInv.roomCode}`;
      invBanner.classList.remove("hidden");
    } else if (!firstInv && invBanner) {
      invBanner.classList.add("hidden");
    }
    emitState("heartbeat", res);
  } catch (err) {
    if (err.status === 403 && err.data?.isBanned) {
      showToast(err.message || tr("تم حظر الحساب", "Compte suspendu", "Account suspended"), "error");
      logoutUser();
    }
  }
}

export function startHeartbeatLoop() {
  if (heartbeatTimer) clearInterval(heartbeatTimer);
  performHeartbeat();
  heartbeatTimer = setInterval(performHeartbeat, 22_000);
}

// ==================== GLOBAL TOAST & MODAL STACK ====================
export function showToast(msg, type = "") {
  const stack = document.getElementById("toastStack");
  if (!stack) return;
  const el = document.createElement("div");
  el.className = `toast ${type}`;
  el.textContent = msg;
  stack.appendChild(el);
  setTimeout(() => {
    el.style.opacity = "0";
    el.style.transition = "opacity 0.25s ease";
    setTimeout(() => el.remove(), 260);
  }, 3000);
}

export function openModal(html, { size = "", onClose = null } = {}) {
  const root = document.getElementById("modalRoot");
  const backdrop = document.createElement("div");
  backdrop.className = "modal-backdrop";
  backdrop.innerHTML = `<div class="modal-panel ${size}"><button type="button" class="modal-close-fab" aria-label="Close">×</button><div class="modal-body-slot">${html}</div></div>`;
  const close = () => {
    backdrop.remove();
    if (typeof onClose === "function") onClose();
  };
  backdrop.addEventListener("click", (e) => {
    if (e.target === backdrop) close();
  });
  backdrop.querySelector(".modal-close-fab").addEventListener("click", close);
  root.appendChild(backdrop);
  return { backdrop, panel: backdrop.querySelector(".modal-panel"), body: backdrop.querySelector(".modal-body-slot"), close };
}
