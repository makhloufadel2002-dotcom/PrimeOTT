/**
 * REYZO TV WEB — Unified API Client (reyzo-api + TMDB + Live Match Center)
 */
import { CONFIG, getWebDeviceId } from "./config.js";
import { getLang, tmdbLangCode } from "./i18n.js";

function authHeaders() {
  const token = localStorage.getItem("reyzo_web_jwt") || "";
  const headers = { "Content-Type": "application/json" };
  if (token) headers["Authorization"] = `Bearer ${token}`;
  return headers;
}

async function apiFetch(path, options = {}) {
  const res = await fetch(`${CONFIG.API_BASE}${path}`, {
    ...options,
    headers: { ...authHeaders(), ...(options.headers || {}) }
  });
  const text = await res.text();
  let data = {};
  try { data = text ? JSON.parse(text) : {}; } catch (_) { data = { raw: text }; }
  if (!res.ok) {
    const err = new Error(data.message || data.error || `HTTP ${res.status}`);
    err.status = res.status;
    err.code = data.code || data.errorType || "";
    err.data = data;
    throw err;
  }
  return data;
}

export const ReyzoApi = {
  // ---- Config & Catalog ----
  getAppConfig: () => apiFetch(`/api/app/config?lang=${getLang()}&vc=65`),
  getCatalogVersion: () => apiFetch("/api/v2/catalog-version"),
  getCatalog: () => apiFetch("/api/v2/catalog"),
  getVodOverrides: () => apiFetch("/api/v2/vod-overrides"),
  getVodStream: (tmdbId, type = "movie", s = 1, e = 1) =>
    apiFetch(`/api/v2/vod-stream?tmdb_id=${encodeURIComponent(tmdbId)}&type=${type}&s=${s}&e=${e}`),
  getSubtitles: (tmdbId, imdbId = "", type = "movie", s = 1, e = 1) =>
    apiFetch(`/api/v2/subtitles?tmdb_id=${encodeURIComponent(tmdbId)}&imdb_id=${encodeURIComponent(imdbId)}&type=${type}&s=${s}&e=${e}`),
  getBestCommunitySubtitle: (mediaKey, lang) =>
    apiFetch(`/api/subtitles/best?mediaKey=${encodeURIComponent(mediaKey)}&lang=${encodeURIComponent(lang)}`),
  reportSubtitle: (payload) =>
    apiFetch("/api/subtitles/report", { method: "POST", body: JSON.stringify(payload) }),
  getMatchesFeed: () => apiFetch("/api/v2/matches-feed"),

  // ---- Auth ----
  login: (identifier, password) =>
    apiFetch("/auth/login", { method: "POST", body: JSON.stringify({ username: identifier, email: identifier, password }) }),
  register: (payload) =>
    apiFetch("/auth/register", {
      method: "POST",
      body: JSON.stringify({ ...payload, deviceId: getWebDeviceId(), appLang: getLang() })
    }),
  googleAuth: (idToken) =>
    apiFetch("/auth/google", { method: "POST", body: JSON.stringify({ idToken, appLang: getLang() }) }),
  forgotPassword: (identifier) =>
    apiFetch("/auth/forgot-password", { method: "POST", body: JSON.stringify({ email: identifier, username: identifier, lang: getLang() }) }),
  resetPassword: (email, code, newPassword) =>
    apiFetch("/auth/reset-password", { method: "POST", body: JSON.stringify({ email, code, newPassword }) }),

  // ---- User Profile & Avatar ----
  getProfile: () => apiFetch("/user/profile"),
  updateProfile: (payload) => apiFetch("/user/profile", { method: "POST", body: JSON.stringify(payload) }),
  uploadAvatar: (username, avatarBase64) =>
    apiFetch("/user/avatar", { method: "POST", body: JSON.stringify({ username, avatarBase64 }) }),

  // ---- Cloud Progress (Continue Watching) ----
  getProgress: () => apiFetch("/api/progress?limit=30"),
  syncProgress: (items) => apiFetch("/api/progress/sync", { method: "POST", body: JSON.stringify({ items }) }),
  deleteProgress: (itemId) => apiFetch(`/api/progress/${encodeURIComponent(itemId)}`, { method: "DELETE" }),

  // ---- Public Profile, Rich Presence & Top 3 ----
  getPublicProfile: (username) => apiFetch(`/api/profile/public/${encodeURIComponent(username)}`),
  updatePresenceShowcase: (payload) => apiFetch("/api/profile/presence", { method: "POST", body: JSON.stringify(payload) }),

  // ---- Referrals (Anti-Cheat Signups & 30d Blue Badge) ----
  getMyReferrals: () => apiFetch("/api/referrals/me"),
  claimReferralCode: (code) =>
    apiFetch("/api/referrals/claim", { method: "POST", body: JSON.stringify({ code, deviceId: getWebDeviceId() }) }),

  // ---- Match Predictions & Leaderboard ----
  getMatchPredictions: (matchIds = []) =>
    apiFetch(`/api/matches/predictions?matchIds=${encodeURIComponent(matchIds.join(","))}`),
  submitMatchPrediction: (payload) =>
    apiFetch("/api/matches/predict", { method: "POST", body: JSON.stringify(payload) }),
  resolveFinishedMatches: (matches) =>
    apiFetch("/api/matches/resolve", { method: "POST", body: JSON.stringify({ matches }) }),

  // ---- Friends, Heartbeat & Notifications ----
  heartbeat: (payload) => apiFetch("/friends/heartbeat", { method: "POST", body: JSON.stringify(payload) }),
  goOffline: (username) => apiFetch("/friends/offline", { method: "POST", body: JSON.stringify({ username }) }),
  getFriendsList: (username) => apiFetch(`/friends/list?user=${encodeURIComponent(username)}`),
  searchUsers: (q, me) => apiFetch(`/friends/search?q=${encodeURIComponent(q)}&user=${encodeURIComponent(me)}`),
  sendFriendRequest: (fromUsername, fromDisplayName, toUsername) =>
    apiFetch("/friends/request", { method: "POST", body: JSON.stringify({ fromUsername, fromDisplayName, toUsername }) }),
  respondFriendRequest: (username, fromUsername, accept) =>
    apiFetch("/friends/respond", { method: "POST", body: JSON.stringify({ username, fromUsername, accept }) }),
  removeFriend: (username, friendUsername) =>
    apiFetch("/friends/remove", { method: "POST", body: JSON.stringify({ username, friendUsername }) }),
  inviteFriendToRoom: (payload) =>
    apiFetch("/friends/invite", { method: "POST", body: JSON.stringify(payload) }),
  dismissRoomInvite: (username, inviteId) =>
    apiFetch("/friends/invite/dismiss", { method: "POST", body: JSON.stringify({ username, inviteId }) }),
  markNotificationRead: (id, userKey, deviceId) =>
    apiFetch("/api/notifications/read", { method: "POST", body: JSON.stringify({ notificationId: id, userKey, deviceId }) }),

  // ---- Watch Together Rooms ----
  getPublicRooms: () => apiFetch("/api/watch/rooms"),
  createRoom: (payload) => apiFetch("/api/watch/create", { method: "POST", body: JSON.stringify(payload) }),
  joinRoom: (payload) => apiFetch("/api/watch/join", { method: "POST", body: JSON.stringify(payload) }),
  syncRoom: (payload) => apiFetch("/api/watch/sync", { method: "POST", body: JSON.stringify(payload) }),
  sendRoomMessage: (payload) => apiFetch("/api/watch/message", { method: "POST", body: JSON.stringify(payload) }),
  manageRoom: (payload) => apiFetch("/api/watch/manage", { method: "POST", body: JSON.stringify(payload) }),

  // ---- REYZO AI ----
  getAiQuota: (userKey) => apiFetch(`/api/ai/quota?user=${encodeURIComponent(userKey || getWebDeviceId())}`),
  aiChat: (message, history = [], favorites = [], userKey = "") =>
    apiFetch("/api/ai/chat", {
      method: "POST",
      body: JSON.stringify({
        message,
        history,
        favorites,
        lang: getLang(),
        userKey: userKey || getWebDeviceId()
      })
    }),
  aiDetailSummary: (title, mediaType, overview, tmdbId, userKey = "") =>
    apiFetch("/api/ai/detail-summary", {
      method: "POST",
      body: JSON.stringify({
        title,
        mediaType,
        overview,
        tmdbId,
        lang: getLang(),
        userKey: userKey || getWebDeviceId()
      })
    })
};

// ==================== TMDB API CLIENT ====================
const tmdbCache = new Map();

export async function tmdbGet(endpoint, extraParams = {}) {
  const qs = new URLSearchParams({
    api_key: CONFIG.TMDB_KEY,
    language: tmdbLangCode(),
    ...extraParams
  });
  const url = `${CONFIG.TMDB_BASE}${endpoint}?${qs.toString()}`;
  const cached = tmdbCache.get(url);
  if (cached && Date.now() - cached.ts < 5 * 60 * 1000) return cached.data;

  const r = await fetch(url);
  if (!r.ok) throw new Error(`TMDB ${r.status}`);
  const data = await r.json();
  tmdbCache.set(url, { ts: Date.now(), data });
  return data;
}

export function normalizeTmdbItem(raw, forcedType = "") {
  const isSeries = forcedType === "tv" || raw.media_type === "tv" || (!!raw.first_air_date && !raw.release_date);
  return {
    id: String(raw.id || ""),
    title: raw.title || raw.name || raw.original_title || raw.original_name || "Untitled",
    overview: raw.overview || "",
    posterUrl: raw.poster_path ? `${CONFIG.TMDB_IMG_POSTER}${raw.poster_path}` : "",
    backdropUrl: raw.backdrop_path ? `${CONFIG.TMDB_IMG_BACKDROP}${raw.backdrop_path}` : (raw.poster_path ? `${CONFIG.TMDB_IMG_POSTER}${raw.poster_path}` : ""),
    rating: raw.vote_average ? Number(raw.vote_average).toFixed(1) : "7.5",
    year: String(raw.release_date || raw.first_air_date || "").slice(0, 4),
    isSeries,
    mediaType: isSeries ? "tv" : "movie",
    genreIds: raw.genre_ids || (raw.genres || []).map(g => g.id)
  };
}
