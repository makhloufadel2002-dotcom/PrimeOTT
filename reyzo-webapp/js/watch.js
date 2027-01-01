/**
 * REYZO TV WEB — Watch Together (100% Cross-Platform Real-Time Sync with Android!)
 * Features:
 * - Guest Lock Screen
 * - Friends Online Strip (single clean verified badge next to name, quick actions & Public Profile)
 * - Public Rooms Directory (All / Movies / Live TV)
 * - Create Room (Public / Private + Password) & Join by 6-char Code
 * - Movie Night Match (Match de Soirée interactive picker)
 * - Real-Time WebSocket (wss://reyzo-api.../ws/room): Chat, Typing, Reactions, Playback Sync,
 *   8kHz u-law Binary Voice Chat compatible with Android, Always-Visible Movie Poll (20s) & GOAL! Burst!
 */
import { CONFIG, buildVodServers, proxyStreamUrl, getWebDeviceId } from "./config.js";
import { ReyzoApi, tmdbGet, normalizeTmdbItem } from "./api.js";
import { State, showToast, openModal, performHeartbeat } from "./state.js";
import { escHtml, t, tr, verifiedBadgeHtml } from "./i18n.js";

let roomFilter = "ALL";
let ws = null;
let roomHls = null;
let syncTimer = null;
let pingTimer = null;
let currentRoom = null;
let chatMessages = [];
let participants = [];
let lastMsgId = 0;
let isMicMuted = true;
let isSpeakerOn = true;
let activePoll = null;
let activePollTimer = null;
let typingTimer = null;
let remoteTypers = new Map();

// Web Audio 8kHz u-law Voice Chat state (compatible with Android VoiceChatManager!)
let audioCtx = null;
let micStream = null;
let micProcessor = null;

function linearToUlaw(sample) {
  const BIAS = 0x84;
  let s = Math.max(-32768, Math.min(32767, Math.round(sample * 32767)));
  const sign = (s < 0) ? 0x80 : 0;
  if (s < 0) s = -s;
  s += BIAS;
  if (s > 32767) s = 32767;
  let exp = 7;
  for (let mask = 0x4000; (s & mask) === 0 && exp > 0; exp--, mask >>= 1) {}
  const mantissa = (s >> (exp + 3)) & 0x0f;
  return (~(sign | (exp << 4) | mantissa)) & 0xff;
}

function ulawToLinear(uVal) {
  const u = (~uVal) & 0xff;
  const sign = u & 0x80;
  const exp = (u >> 4) & 0x07;
  const mant = u & 0x0f;
  let sample = ((mant << 3) + 0x84) << exp;
  sample -= 0x84;
  return (sign ? -sample : sample) / 32768;
}

function getLocalUserId() {
  return (State.user?.username || getWebDeviceId()).toLowerCase();
}
function getLocalDisplayName() {
  return State.user?.fullName || State.user?.username || "Viewer";
}

// ==================== MAIN WATCH TAB RENDERER ====================
export async function renderWatchTab() {
  const view = document.getElementById("view-watch");
  if (!view) return;

  if (State.isGuest || !State.user) {
    view.innerHTML = `
      <div class="container page-pad" style="max-width:560px">
        <div class="profile-hero-card" style="padding:40px 24px">
          <div style="width:68px;height:68px;border-radius:50%;background:var(--crimson-soft);border:1px solid rgba(229,9,20,0.4);display:flex;align-items:center;justify-content:center;font-size:1.9rem">🔒</div>
          <h1 style="font-size:1.45rem;font-weight:800">${escHtml(t("wt_guest_locked_title"))}</h1>
          <p style="color:var(--text-muted);font-size:0.9rem;line-height:1.6">${escHtml(t("wt_guest_locked_sub"))}</p>
          <div style="display:flex;gap:10px;flex-wrap:wrap;margin-top:8px">
            <button id="btnWtGuestLogin" type="button" class="btn btn-primary">${escHtml(t("common_sign_in"))}</button>
            <button id="btnWtGuestReg" type="button" class="btn btn-glass">${escHtml(t("common_sign_up"))}</button>
          </div>
        </div>
      </div>`;
    view.querySelector("#btnWtGuestLogin")?.addEventListener("click", () => window.ReyzoApp.openAuthModal("login"));
    view.querySelector("#btnWtGuestReg")?.addEventListener("click", () => window.ReyzoApp.openAuthModal("register"));
    return;
  }

  if (currentRoom) {
    renderActiveRoomView(view);
    return;
  }

  await renderLobbyView(view);
}

// ==================== WATCH LOBBY ====================
async function renderLobbyView(view) {
  view.innerHTML = `
    <div class="container page-pad">
      <div class="section-head" style="flex-wrap:wrap;gap:12px">
        <div>
          <h1 class="section-title" style="font-size:1.5rem">${escHtml(t("wt_title"))}</h1>
          <p style="font-size:0.84rem;color:var(--text-muted);margin-top:3px">${escHtml(t("wt_subtitle"))}</p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap">
          <button id="btnWtCreate" type="button" class="btn btn-primary btn-sm">+ ${escHtml(t("wt_create_room"))}</button>
          <button id="btnWtJoinCode" type="button" class="btn btn-glass btn-sm">🔑 ${escHtml(t("wt_join_code"))}</button>
          <button id="btnWtMovieMatch" type="button" class="btn btn-glass btn-sm" style="border-color:rgba(245,158,11,0.4);color:#fcd34d">${escHtml(t("wt_movie_match"))}</button>
          <button id="btnWtRefresh" type="button" class="btn btn-glass btn-sm">↻</button>
        </div>
      </div>

      <!-- Friends Strip -->
      <section class="section-block" style="margin-top:16px">
        <div class="section-head">
          <h2 class="section-title" style="font-size:1rem">${escHtml(t("wt_friends_online"))}</h2>
          <button id="btnWtManageFriends" type="button" class="section-more">${escHtml(t("friends_add"))} →</button>
        </div>
        <div id="wtFriendsStrip" class="wt-friends-strip"></div>
      </section>

      <!-- Open Public Rooms -->
      <section class="section-block">
        <div class="section-head" style="flex-wrap:wrap;gap:8px">
          <h2 class="section-title" style="font-size:1.08rem">${escHtml(t("wt_open_rooms"))}</h2>
          <div style="display:flex;gap:6px">
            <button type="button" class="chip ${roomFilter === "ALL" ? "active" : ""}" data-rf="ALL">${escHtml(t("common_all"))}</button>
            <button type="button" class="chip ${roomFilter === "VOD" ? "active" : ""}" data-rf="VOD">${escHtml(t("common_movie"))}</button>
            <button type="button" class="chip ${roomFilter === "LIVE" ? "active" : ""}" data-rf="LIVE">${escHtml(t("nav_livetv"))}</button>
          </div>
        </div>
        <div id="wtRoomsGrid" class="rooms-grid">
          <div class="skeleton" style="height:140px"></div>
          <div class="skeleton" style="height:140px"></div>
        </div>
      </section>
    </div>`;

  view.querySelector("#btnWtCreate")?.addEventListener("click", () => openCreateRoomModal());
  view.querySelector("#btnWtJoinCode")?.addEventListener("click", () => openJoinByCodeModal());
  view.querySelector("#btnWtMovieMatch")?.addEventListener("click", () => openMovieNightMatchModal());
  view.querySelector("#btnWtRefresh")?.addEventListener("click", () => loadLobbyData());
  view.querySelector("#btnWtManageFriends")?.addEventListener("click", () => window.ReyzoApp.openFriendsModal());
  view.querySelectorAll("[data-rf]").forEach((b) => {
    b.addEventListener("click", () => {
      roomFilter = b.getAttribute("data-rf");
      view.querySelectorAll("[data-rf]").forEach((x) => x.classList.toggle("active", x === b));
      loadLobbyData();
    });
  });

  await loadLobbyData();
}

async function loadLobbyData() {
  const [friendsRes, roomsRes] = await Promise.all([
    ReyzoApi.getFriendsList(State.user.username).catch(() => ({ friends: [] })),
    ReyzoApi.getPublicRooms().catch(() => ({ rooms: [] }))
  ]);

  State.friends = friendsRes.friends || [];
  renderFriendsStrip();

  const roomsGrid = document.getElementById("wtRoomsGrid");
  if (!roomsGrid) return;
  const allRooms = (roomsRes.rooms || []).filter((r) => !r.is_private);
  const filtered = allRooms.filter((r) => {
    if (roomFilter === "VOD") return (r.content_type || "VOD").toUpperCase() !== "LIVE";
    if (roomFilter === "LIVE") return (r.content_type || "").toUpperCase() === "LIVE";
    return true;
  });

  if (filtered.length === 0) {
    roomsGrid.innerHTML = `<div class="cinephile-card" style="grid-column:1/-1;text-align:center;padding:36px;color:var(--text-muted)">${escHtml(t("wt_no_rooms"))}</div>`;
    return;
  }

  roomsGrid.innerHTML = filtered.map((r) => {
    const isLive = (r.content_type || "").toUpperCase() === "LIVE";
    return `
      <article class="room-card">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px">
          <span class="live-dot">${isLive ? escHtml(t("nav_livetv")) : escHtml(t("common_movie"))}</span>
          <span style="font-size:0.78rem;color:var(--text-muted)">👥 ${Number(r.online_count || 1)} • <strong style="color:#fff">${escHtml(r.room_code)}</strong></span>
        </div>
        <div>
          <h3 style="font-size:1.02rem;font-weight:800">${escHtml(r.room_name || r.content_title || "Watch Room")}</h3>
          <div style="font-size:0.8rem;color:var(--text-muted);margin-top:4px;display:flex;align-items:center;gap:4px">
            <span>${escHtml(r.host_name || "Host")}</span>
            ${verifiedBadgeHtml(!!r.host_verified, r.host_badge, "vbadge-sm")}
            ${r.content_title ? `<span>• ${escHtml(r.content_title)}</span>` : ""}
          </div>
        </div>
        <button type="button" class="btn btn-primary btn-sm btn-block" data-join-room="${escHtml(r.room_code)}">${escHtml(t("common_join"))} ▶</button>
      </article>`;
  }).join("");

  roomsGrid.querySelectorAll("[data-join-room]").forEach((btn) => {
    btn.addEventListener("click", () => joinRoomByCode(btn.getAttribute("data-join-room")));
  });
}

function renderFriendsStrip() {
  const strip = document.getElementById("wtFriendsStrip");
  if (!strip) return;
  const addBtn = `
    <div class="friend-circle-item" id="wtStripAddFriend">
      <div class="friend-avatar-wrap" style="border-style:dashed"><div class="friend-avatar-inner" style="font-size:1.4rem">+</div></div>
      <span class="friend-circle-name">${escHtml(t("wt_friends_online"))}</span>
    </div>`;

  // Single clean verified badge next to the friend's name ONLY (never duplicated on avatar corner!)
  const friendItems = State.friends.map((f) => {
    const dName = f.displayName || f.username;
    const inRoom = !!f.activeRoomCode;
    return `
      <div class="friend-circle-item" data-friend-user="${escHtml(f.username)}">
        <div class="friend-avatar-wrap ${inRoom ? "in-room" : (f.isOnline ? "online" : "")}">
          <div class="friend-avatar-inner">
            ${f.avatarBase64 ? `<img src="data:image/jpeg;base64,${f.avatarBase64}" alt="" />` : escHtml(dName.slice(0, 1).toUpperCase())}
          </div>
          <span class="status-dot ${f.isOnline ? "online" : ""}"></span>
        </div>
        <span class="friend-circle-name">${escHtml(dName.split(" ")[0])} ${verifiedBadgeHtml(!!f.isVerified, f.verifiedBadge, "vbadge-sm")}</span>
      </div>`;
  }).join("");

  strip.innerHTML = addBtn + friendItems;
  strip.querySelector("#wtStripAddFriend")?.addEventListener("click", () => window.ReyzoApp.openFriendsModal());
  strip.querySelectorAll("[data-friend-user]").forEach((el) => {
    el.addEventListener("click", () => {
      const f = State.friends.find((x) => x.username === el.getAttribute("data-friend-user"));
      if (f) openFriendQuickModal(f);
    });
  });
}

function openFriendQuickModal(friend) {
  const dName = friend.displayName || friend.username;
  const { body, close } = openModal(`
    <div style="display:flex;align-items:center;gap:14px;margin-bottom:16px">
      <div class="friend-avatar-wrap ${friend.isOnline ? "online" : ""}" style="width:56px;height:56px;flex-shrink:0">
        <div class="friend-avatar-inner">
          ${friend.avatarBase64 ? `<img src="data:image/jpeg;base64,${friend.avatarBase64}" alt="" />` : escHtml(dName.slice(0, 1).toUpperCase())}
        </div>
      </div>
      <div>
        <div style="font-size:1.1rem;font-weight:800;display:flex;align-items:center;gap:6px">${escHtml(dName)} ${verifiedBadgeHtml(!!friend.isVerified, friend.verifiedBadge)}</div>
        <div style="font-size:0.8rem;color:${friend.isOnline ? "#6ee7b7" : "var(--text-muted)"}">@${escHtml(friend.username)} • ${friend.isOnline ? tr("متصل الآن", "En ligne", "Online") : tr("غير متصل", "Hors ligne", "Offline")}</div>
      </div>
    </div>
    <div style="display:flex;flex-direction:column;gap:9px">
      <button type="button" id="fqProfile" class="btn btn-glass btn-block" style="color:#7dd3fc">✦ ${escHtml(tr("عرض الملف السينمائي", "Voir le profil cinéphile", "View Cinematic Profile"))}</button>
      ${friend.activeRoomCode ? `<button type="button" id="fqJoin" class="btn btn-emerald btn-block">▶ ${escHtml(tr(`انضم لغرفة ${dName}`, `Rejoindre ${dName}`, `Join ${dName}'s Room`))} (${escHtml(friend.activeRoomCode)})</button>` : ""}
      <button type="button" id="fqInvite" class="btn btn-primary btn-block">🎉 ${escHtml(tr(`إنشاء غرفة ودعوة ${dName}`, `Inviter ${dName} en salle`, `Create Room & Invite ${dName}`))}</button>
      <button type="button" id="fqMatch" class="btn btn-glass btn-block">🔥 ${escHtml(t("wt_movie_match"))}</button>
    </div>`, { size: "narrow" });

  body.querySelector("#fqProfile").onclick = () => { close(); window.ReyzoApp.openPublicProfile(friend.username); };
  body.querySelector("#fqJoin")?.addEventListener("click", () => { close(); joinRoomByCode(friend.activeRoomCode); });
  body.querySelector("#fqInvite").onclick = async () => {
    close();
    const room = await createRoomOnServer({ roomName: tr(`غرفة ${getLocalDisplayName()}`, `Salle de ${getLocalDisplayName()}`, `${getLocalDisplayName()}'s Room`) });
    if (room) {
      ReyzoApi.inviteFriendToRoom({
        fromUsername: State.user.username,
        fromDisplayName: getLocalDisplayName(),
        toUsername: friend.username,
        roomCode: room.room_code,
        roomName: room.room_name,
        streamTitle: room.content_title || room.room_name
      }).catch(() => {});
      showToast(tr(`تم إرسال الدعوة إلى ${dName} ✓`, `Invitation envoyée à ${dName} ✓`, `Invite sent to ${dName} ✓`), "success");
    }
  };
  body.querySelector("#fqMatch").onclick = () => { close(); openMovieNightMatchModal(friend); };
}

// ==================== CREATE & JOIN ROOM MODALS ====================
function openCreateRoomModal(prefillMedia = null) {
  const defaultTitle = tr(`غرفة ${getLocalDisplayName()}`, `Salle de ${getLocalDisplayName()}`, `${getLocalDisplayName()}'s Room`);
  const { body, close } = openModal(`
    <h2 style="font-size:1.25rem;font-weight:800;margin-bottom:14px">${escHtml(t("wt_create_room"))}</h2>
    <div style="display:flex;flex-direction:column;gap:12px">
      <input id="crName" class="input" value="${escHtml(defaultTitle)}" placeholder="${escHtml(tr("اسم الغرفة", "Nom de la salle", "Room name"))}" />
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
        <button type="button" id="crPub" class="chip active" style="justify-content:center;height:40px">${escHtml(tr("غرفة عامة", "Salle Publique", "Public Room"))}</button>
        <button type="button" id="crPriv" class="chip" style="justify-content:center;height:40px">${escHtml(tr("غرفة خاصة 🔒", "Salle Privée 🔒", "Private Room 🔒"))}</button>
      </div>
      <input id="crPass" type="password" class="input hidden" placeholder="${escHtml(tr("كلمة مرور الغرفة الخاصة", "Mot de passe de la salle", "Private room password"))}" />
      <button type="button" id="crSubmit" class="btn btn-primary btn-block">${escHtml(t("wt_create_room"))} ▶</button>
    </div>`, { size: "narrow" });

  let isPriv = false;
  const pubBtn = body.querySelector("#crPub");
  const privBtn = body.querySelector("#crPriv");
  const passIn = body.querySelector("#crPass");
  pubBtn.onclick = () => { isPriv = false; pubBtn.classList.add("active"); privBtn.classList.remove("active"); passIn.classList.add("hidden"); };
  privBtn.onclick = () => { isPriv = true; privBtn.classList.add("active"); pubBtn.classList.remove("active"); passIn.classList.remove("hidden"); };

  body.querySelector("#crSubmit").onclick = async () => {
    const roomName = body.querySelector("#crName").value.trim() || defaultTitle;
    const password = passIn.value.trim();
    if (isPriv && !password) {
      showToast(tr("أدخل كلمة مرور للغرفة الخاصة", "Mot de passe requis", "Password required"), "error");
      return;
    }
    close();
    await createRoomOnServer({ roomName, isPrivate: isPriv, password, media: prefillMedia });
  };
}

function openJoinByCodeModal(initial = "") {
  const { body, close } = openModal(`
    <h2 style="font-size:1.25rem;font-weight:800;margin-bottom:10px">🔑 ${escHtml(t("wt_join_code"))}</h2>
    <p style="font-size:0.82rem;color:var(--text-muted);margin-bottom:14px">${escHtml(tr("أدخل رمز الغرفة (6 أحرف) أو الصق رابط الدعوة", "Entrez le code à 6 caractères ou collez le lien", "Enter the 6-character room code or paste an invite link"))}</p>
    <input id="jcInput" class="input" value="${escHtml(initial)}" placeholder="A1B2C3" style="text-align:center;font-size:1.2rem;font-weight:800;letter-spacing:0.18em;text-transform:uppercase;margin-bottom:14px" />
    <button type="button" id="jcSubmit" class="btn btn-primary btn-block">${escHtml(t("common_join"))} ▶</button>`, { size: "narrow" });

  body.querySelector("#jcSubmit").onclick = () => {
    let raw = body.querySelector("#jcInput").value.trim();
    if (raw.includes("/join/")) raw = raw.split("/join/").pop().split("?")[0];
    else if (raw.includes("code=")) raw = new URLSearchParams(raw.split("?")[1] || "").get("code") || raw;
    const clean = raw.toUpperCase().replace(/[^A-Z0-9]/g, "").slice(0, 6);
    if (clean.length < 4) {
      showToast(tr("أدخل رمزاً صحيحاً", "Code invalide", "Invalid room code"), "error");
      return;
    }
    close();
    joinRoomByCode(clean);
  };
}

async function openMovieNightMatchModal(friend = null) {
  const { body, close } = openModal(`
    <h2 style="font-size:1.25rem;font-weight:800;margin-bottom:6px">🔥 ${escHtml(t("wt_movie_match"))}</h2>
    <p style="font-size:0.82rem;color:var(--text-muted);margin-bottom:14px">${escHtml(tr("اختر الفيلم الذي يعجبك لبدء سهرة مشاهدة جماعية فوراً", "Swipez et choisissez le film parfait pour votre soirée", "Pick tonight's movie to launch an instant Watch Party"))}</p>
    <div id="matchDeckHost" style="text-align:center;padding:30px;color:var(--text-muted)">${escHtml(t("common_loading"))}</div>`, { size: "narrow" });

  try {
    const res = await tmdbGet("/movie/popular");
    const deck = (res.results || []).map((x) => normalizeTmdbItem(x, "movie")).filter((x) => x.posterUrl).sort(() => Math.random() - 0.5).slice(0, 12);
    let idx = 0;

    const renderCard = () => {
      const m = deck[idx];
      if (!m) { idx = 0; return renderCard(); }
      const host = body.querySelector("#matchDeckHost");
      host.innerHTML = `
        <div style="border-radius:16px;overflow:hidden;border:1px solid var(--border);background:var(--bg-card);margin-bottom:14px">
          <img src="${escHtml(m.backdropUrl || m.posterUrl)}" alt="${escHtml(m.title)}" style="width:100%;aspect-ratio:16/9;object-fit:cover" />
          <div style="padding:14px;text-align:start">
            <div style="display:flex;justify-content:space-between;align-items:center">
              <strong style="font-size:1.05rem">${escHtml(m.title)}</strong>
              <span class="rating-tag">★ ${escHtml(m.rating)}</span>
            </div>
            <p style="font-size:0.8rem;color:var(--text-muted);margin-top:6px;display:-webkit-box;-webkit-line-clamp:3;-webkit-box-orient:vertical;overflow:hidden">${escHtml(m.overview)}</p>
          </div>
        </div>
        <div style="display:grid;grid-template-columns:1fr 1.3fr;gap:10px">
          <button type="button" id="mdSkip" class="btn btn-glass">✕ ${escHtml(tr("تخطي", "Passer", "Skip"))}</button>
          <button type="button" id="mdPick" class="btn btn-primary">🎉 ${escHtml(tr("شاهد هذا!", "On regarde !", "Watch This!"))}</button>
        </div>`;
      host.querySelector("#mdSkip").onclick = () => { idx = (idx + 1) % deck.length; renderCard(); };
      host.querySelector("#mdPick").onclick = async () => {
        close();
        const room = await createRoomOnServer({
          roomName: tr(`غرفة ${getLocalDisplayName()}`, `Salle de ${getLocalDisplayName()}`, `${getLocalDisplayName()}'s Room`),
          media: { id: m.id, title: m.title, poster: m.posterUrl, isMovie: true, streamUrl: "" }
        });
        if (room && friend) {
          ReyzoApi.inviteFriendToRoom({
            fromUsername: State.user.username,
            fromDisplayName: getLocalDisplayName(),
            toUsername: friend.username,
            roomCode: room.room_code,
            roomName: room.room_name,
            streamTitle: m.title
          }).catch(() => {});
        }
      };
    };
    renderCard();
  } catch (_) {}
}

// ==================== SERVER ROOM LIFECYCLE ====================
export async function createRoomOnServer({ roomName, isPrivate = false, password = "", media = null } = {}) {
  if (State.isGuest || !State.user) {
    showToast(t("wt_guest_locked_title"), "error");
    window.ReyzoApp.openAuthModal();
    return null;
  }
  try {
    const res = await ReyzoApi.createRoom({
      host_id: getLocalUserId(),
      host_name: getLocalDisplayName(),
      host_handle: State.user.username,
      room_name: roomName || tr(`غرفة ${getLocalDisplayName()}`, `Salle de ${getLocalDisplayName()}`, `${getLocalDisplayName()}'s Room`),
      is_private: isPrivate,
      password,
      stream_id: media?.id ? String(media.id) : "",
      stream_url: media?.streamUrl || "",
      content_title: media?.title || "",
      content_poster: media?.poster || "",
      content_type: media ? (media.isMovie ? "VOD" : "LIVE") : "VOD"
    });
    if (res.status !== "success" || !res.room) throw new Error(res.message || "Create failed");
    enterActiveRoom(res.room, true);
    return res.room;
  } catch (err) {
    showToast(err.message, "error");
    return null;
  }
}

export async function joinRoomByCode(code, password = "") {
  if (State.isGuest || !State.user) {
    showToast(t("wt_guest_locked_title"), "error");
    window.ReyzoApp.openAuthModal();
    return;
  }
  try {
    const res = await ReyzoApi.joinRoom({
      room_code: code.toUpperCase(),
      device_id: getLocalUserId(),
      user_name: getLocalDisplayName(),
      user_handle: State.user.username,
      password
    });
    if (res.status === "password_required") {
      const { body, close } = openModal(`
        <h3 style="font-weight:800;margin-bottom:10px">🔒 ${escHtml(tr(`غرفة خاصة (${code})`, `Salle privée (${code})`, `Private Room (${code})`))}</h3>
        <input id="rpPass" type="password" class="input" placeholder="${escHtml(t("auth_password"))}" style="margin-bottom:12px" />
        <button id="rpGo" type="button" class="btn btn-primary btn-block">${escHtml(t("common_join"))}</button>`, { size: "narrow" });
      body.querySelector("#rpGo").onclick = () => {
        const p = body.querySelector("#rpPass").value.trim();
        if (p) { close(); joinRoomByCode(code, p); }
      };
      return;
    }
    if (res.status !== "success" || !res.room) throw new Error(res.message || "Join failed");
    enterActiveRoom(res.room, res.room.host_id === getLocalUserId());
  } catch (err) {
    showToast(err.message, "error");
  }
}

function enterActiveRoom(room, isHost) {
  cleanupRoomConnections();
  currentRoom = { ...room, isHost };
  chatMessages = [];
  participants = room.participants || [];
  lastMsgId = 0;
  isMicMuted = true;
  State.activeRoom = currentRoom;
  State.activeRoomCode = room.room_code;
  State.activeRoomTitle = room.content_title || room.room_name;

  window.ReyzoApp.switchTab("watch");
  const view = document.getElementById("view-watch");
  renderActiveRoomView(view);
  connectRoomWebSocket(room.room_code);
  performHeartbeat();

  // Rich Presence ("Now Watching" + Joinable Room Code)
  ReyzoApi.updatePresenceShowcase({
    nowWatching: {
      title: room.content_title || room.room_name,
      type: (room.content_type || "VOD") === "LIVE" ? "live" : "movie",
      id: String(room.stream_id || ""),
      poster: room.content_poster || "",
      roomCode: room.is_private ? "" : room.room_code
    }
  }).catch(() => {});

  // Periodic room sync
  syncTimer = setInterval(syncRoomStateWithServer, 6500);
  syncRoomStateWithServer();
}

// ==================== ACTIVE ROOM UI & REAL-TIME SYNC ====================
function renderActiveRoomView(view) {
  if (!view || !currentRoom) return;
  const r = currentRoom;
  const isHost = r.host_id === getLocalUserId();

  view.innerHTML = `
    <div class="container page-pad">
      <!-- Room Header -->
      <div class="section-head" style="flex-wrap:wrap;gap:10px;margin-bottom:14px">
        <div>
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
            <span class="live-dot">${escHtml(r.room_code)}</span>
            <h1 style="font-size:1.25rem;font-weight:800">${escHtml(r.room_name || "Watch Room")}</h1>
            <span id="wtConnBadge" class="chip" style="height:24px;font-size:0.7rem;color:#6ee7b7">● LIVE</span>
          </div>
          <div id="wtContentSub" style="font-size:0.82rem;color:var(--text-muted);margin-top:3px">${escHtml(r.content_title || tr("لم يتم اختيار فيلم بعد", "Aucun média sélectionné", "No media selected yet"))}</div>
        </div>
        <div style="display:flex;gap:7px;flex-wrap:wrap">
          <button id="wtBtnSound" type="button" class="btn btn-glass btn-sm">${isSpeakerOn ? "🔊" : "🔇"}</button>
          <button id="wtBtnSync" type="button" class="btn btn-glass btn-sm">↻ ${escHtml(t("wt_sync_now"))}</button>
          ${isHost ? `<button id="wtBtnPickMedia" type="button" class="btn btn-glass btn-sm">🎬 ${escHtml(t("wt_change_media"))}</button>` : ""}
          <button id="wtBtnShare" type="button" class="btn btn-glass btn-sm">↗ ${escHtml(t("common_share"))}</button>
          <button id="wtBtnSettings" type="button" class="btn btn-glass btn-sm">⚙</button>
          <button id="wtBtnLeave" type="button" class="btn btn-danger-outline btn-sm">${escHtml(t("wt_leave"))}</button>
        </div>
      </div>

      <div class="wt-active-room">
        <!-- Left Column: Synced Player + Reactions + Participants -->
        <div class="wt-player-col">
          <div class="wt-stage-wrap">
            <div id="wtPlayerStage" class="video-aspect">
              <div class="player-placeholder">
                <div style="font-size:2rem">🎬</div>
                <p>${escHtml(isHost ? tr("اضغط على «تغيير الفيلم / القناة» لبدء المشاهدة معاً", "Cliquez sur « Changer le film » pour lancer la séance", "Click Change Movie / Channel to start watching together") : tr("بانتظار أن يختار المضيف الفيلم أو القناة...", "En attente du choix de l'hôte...", "Waiting for host to pick a movie or channel..."))}</p>
                ${isHost ? `<button id="wtPlaceholderPick" type="button" class="btn btn-primary btn-sm">🎬 ${escHtml(t("wt_change_media"))}</button>` : ""}
              </div>
            </div>
            <div id="wtFloatingLayer" class="wt-floating-layer"></div>
          </div>

          <!-- Quick Reactions Bar -->
          <div style="display:flex;align-items:center;justify-content:space-between;flex-wrap:wrap;gap:8px;padding:10px 14px;background:var(--bg-elev);border:1px solid var(--border);border-radius:14px">
            <div style="display:flex;gap:6px;flex-wrap:wrap" id="wtEmojiButtons">
              ${["🔥", "❤️", "😂", "👏", "🍿", "🎬", "😱", "🎉"].map((em) => `<button type="button" class="btn btn-glass btn-xs" style="font-size:1rem" data-wt-emoji="${em}">${em}</button>`).join("")}
            </div>
            <div id="wtVoiceStatus" style="font-size:0.78rem;color:var(--text-muted)"></div>
          </div>

          <!-- Participants Strip -->
          <div style="padding:12px 14px;background:var(--bg-elev);border:1px solid var(--border);border-radius:14px">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
              <strong style="font-size:0.86rem" id="wtParticipantsCount">👥 (1)</strong>
              <button id="wtInviteFriendsBtn" type="button" class="btn btn-xs btn-primary">+ ${escHtml(tr("دعوة صديق", "Inviter un ami", "Invite Friend"))}</button>
            </div>
            <div id="wtParticipantsRow" class="wt-friends-strip" style="padding:0"></div>
          </div>
        </div>

        <!-- Right Column: Always-Visible Movie Poll & GOAL! Bar + Live Chat + Mic Composer -->
        <aside class="wt-chat-panel">
          <div class="wt-interactive-bar">
            <button id="wtBtnMoviePoll" type="button" class="btn btn-glass btn-sm" style="color:#fde68a;border-color:rgba(245,158,11,0.35)">📊 ${escHtml(t("wt_poll_btn"))}</button>
            <button id="wtBtnGoalBurst" type="button" class="btn btn-glass btn-sm" style="color:#6ee7b7;border-color:rgba(16,185,129,0.35)">⚽ ${escHtml(t("wt_goal_btn"))}</button>
          </div>
          <div id="wtChatMessages" class="wt-chat-messages"></div>
          <div id="wtTypingHint" class="hidden" style="padding:4px 14px;font-size:0.74rem;color:#7dd3fc"></div>
          <form id="wtChatForm" class="wt-composer">
            <button id="wtBtnMic" type="button" class="icon-btn" title="Voice Mic" style="flex-shrink:0;color:${isMicMuted ? "#fca5a5" : "#6ee7b7"}">${isMicMuted ? "🎙️" : "🟢"}</button>
            <input id="wtChatInput" class="input" style="height:40px" placeholder="${escHtml(t("wt_chat_hint"))}" autocomplete="off" />
            <button type="submit" class="btn btn-primary btn-sm">➤</button>
          </form>
        </aside>
      </div>
    </div>`;

  // Bind controls
  view.querySelector("#wtBtnSound")?.addEventListener("click", (e) => {
    isSpeakerOn = !isSpeakerOn;
    e.currentTarget.textContent = isSpeakerOn ? "🔊" : "🔇";
    const vid = document.getElementById("wtNativeVideo");
    if (vid) vid.muted = !isSpeakerOn;
  });
  view.querySelector("#wtBtnSync")?.addEventListener("click", () => {
    syncRoomStateWithServer();
    showToast(tr("تمت المزامنة مع الغرفة ✓", "Synchronisé avec la salle ✓", "Synced with room ✓"), "success");
  });
  view.querySelector("#wtBtnPickMedia")?.addEventListener("click", openRoomMediaPicker);
  view.querySelector("#wtPlaceholderPick")?.addEventListener("click", openRoomMediaPicker);
  view.querySelector("#wtBtnShare")?.addEventListener("click", () => {
    const shareUrl = `${CONFIG.API_BASE}/join/${r.room_code}`;
    navigator.clipboard?.writeText(shareUrl).catch(() => {});
    if (navigator.share) navigator.share({ title: r.room_name, text: `${r.room_name} (${r.room_code})`, url: shareUrl }).catch(() => {});
    showToast(tr(`تم نسخ رابط الغرفة (${r.room_code}) ✓`, `Lien de salle copié (${r.room_code}) ✓`, `Room link copied (${r.room_code}) ✓`), "success");
  });
  view.querySelector("#wtBtnSettings")?.addEventListener("click", openRoomSettingsModal);
  view.querySelector("#wtBtnLeave")?.addEventListener("click", () => leaveActiveRoom(false));
  view.querySelector("#wtInviteFriendsBtn")?.addEventListener("click", openInviteFriendToRoomModal);
  view.querySelector("#wtBtnMoviePoll")?.addEventListener("click", startRoomMoviePoll);
  view.querySelector("#wtBtnGoalBurst")?.addEventListener("click", triggerGoalBurst);
  view.querySelector("#wtBtnMic")?.addEventListener("click", toggleVoiceMic);

  view.querySelectorAll("[data-wt-emoji]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const em = btn.getAttribute("data-wt-emoji");
      spawnFloatingReaction(em);
      broadcastWsEvent("EMOJI", { emoji: em });
    });
  });

  const chatInput = view.querySelector("#wtChatInput");
  chatInput?.addEventListener("input", () => {
    broadcastWsEvent("USER_TYPING", { isTyping: chatInput.value.trim().length > 0 });
    clearTimeout(typingTimer);
    typingTimer = setTimeout(() => broadcastWsEvent("USER_TYPING", { isTyping: false }), 2500);
  });
  view.querySelector("#wtChatForm")?.addEventListener("submit", (e) => {
    e.preventDefault();
    const text = chatInput.value.trim();
    if (!text) return;
    if (currentRoom.is_chat_locked && !isHost) {
      showToast(tr("الدردشة مقفلة من المضيف", "Chat verrouillé par l'hôte", "Chat locked by host"), "error");
      return;
    }
    chatInput.value = "";
    const msg = {
      msgId: "W_" + Date.now(),
      senderId: getLocalUserId(),
      senderName: getLocalDisplayName(),
      senderRole: isHost ? "HOST" : "PARTICIPANT",
      text,
      senderVerified: !!State.user?.isVerified,
      senderBadge: State.user?.verifiedBadge || ""
    };
    appendChatMessage(msg);
    broadcastWsEvent("CHAT_MSG", msg);
    ReyzoApi.sendRoomMessage({ room_id: currentRoom.room_id, device_id: getLocalUserId(), message: text, message_type: "TEXT" }).catch(() => {});
  });

  renderRoomMediaPlayer();
  renderParticipantsRow();
  renderChatMessages();
}

function renderRoomMediaPlayer() {
  const stage = document.getElementById("wtPlayerStage");
  const sub = document.getElementById("wtContentSub");
  if (!stage || !currentRoom) return;
  if (sub) sub.textContent = currentRoom.content_title || tr("لم يتم اختيار فيلم بعد", "Aucun média", "No media selected");

  const streamUrl = (currentRoom.stream_url || "").split("||")[0].trim();
  const streamId = String(currentRoom.stream_id || "").replace(/^tmdb_(movie|tv)_/, "").trim();
  const isLive = (currentRoom.content_type || "").toUpperCase() === "LIVE";

  if (roomHls) { try { roomHls.destroy(); } catch (_) {} roomHls = null; }

  if (streamUrl && (isLive || /\.(m3u8|mp4|mkv|webm)(\?|$)/i.test(streamUrl))) {
    stage.innerHTML = `<video id="wtNativeVideo" controls autoplay playsinline ${isSpeakerOn ? "" : "muted"}></video>`;
    const vid = stage.querySelector("#wtNativeVideo");
    const proxied = proxyStreamUrl(streamUrl);
    if (window.Hls && window.Hls.isSupported() && /\.m3u8/i.test(streamUrl)) {
      roomHls = new window.Hls({ lowLatencyMode: true });
      roomHls.loadSource(proxied);
      roomHls.attachMedia(vid);
      roomHls.on(window.Hls.Events.MANIFEST_PARSED, () => vid.play().catch(() => {}));
    } else {
      vid.src = proxied;
      vid.play().catch(() => {});
    }
    if (currentRoom.host_id === getLocalUserId() && !isLive) {
      vid.addEventListener("play", () => broadcastPlaybackSync(true, Math.round(vid.currentTime * 1000)));
      vid.addEventListener("pause", () => broadcastPlaybackSync(false, Math.round(vid.currentTime * 1000)));
      vid.addEventListener("seeked", () => broadcastPlaybackSync(!vid.paused, Math.round(vid.currentTime * 1000)));
    }
  } else if (streamId && streamId !== "0") {
    const sv = buildVodServers(streamId, false, 1, 1)[0];
    stage.innerHTML = `<iframe src="${escHtml(sv.url)}" sandbox="allow-scripts allow-same-origin allow-forms allow-presentation allow-orientation-lock" allowfullscreen allow="autoplay; fullscreen; encrypted-media; picture-in-picture" referrerpolicy="no-referrer"></iframe>`;
  }
}

function broadcastPlaybackSync(isPlaying, posMs) {
  if (!currentRoom) return;
  broadcastWsEvent("PLAYBACK_SYNC", {
    stream_id: currentRoom.stream_id || "",
    stream_url: currentRoom.stream_url || "",
    content_title: currentRoom.content_title || "",
    content_type: currentRoom.content_type || "VOD",
    is_playing: isPlaying,
    playback_position_ms: posMs,
    position_ms: posMs
  });
}

// ==================== WEBSOCKET + BINARY VOICE CHAT ====================
function connectRoomWebSocket(roomCode) {
  const wsUrl = `${CONFIG.WS_BASE}/ws/room?roomId=${encodeURIComponent(roomCode)}&userId=${encodeURIComponent(getLocalUserId())}&userName=${encodeURIComponent(getLocalDisplayName())}&token=${encodeURIComponent(State.token || "")}`;
  ws = new WebSocket(wsUrl);
  ws.binaryType = "arraybuffer";

  ws.onopen = () => {
    const b = document.getElementById("wtConnBadge");
    if (b) { b.textContent = "● LIVE"; b.style.color = "#6ee7b7"; }
    clearInterval(pingTimer);
    pingTimer = setInterval(() => {
      if (ws && ws.readyState === WebSocket.OPEN) ws.send(JSON.stringify({ type: "PING", ts: Date.now() }));
    }, 15_000);
  };

  ws.onmessage = (ev) => {
    if (ev.data instanceof ArrayBuffer) {
      playIncomingVoiceFrame(new Uint8Array(ev.data));
      return;
    }
    try {
      const env = JSON.parse(ev.data);
      handleIncomingWsEvent(env);
    } catch (_) {}
  };

  ws.onclose = () => {
    clearInterval(pingTimer);
    const b = document.getElementById("wtConnBadge");
    if (b) { b.textContent = "● Reconnecting..."; b.style.color = "#fcd34d"; }
    if (currentRoom && currentRoom.room_code === roomCode) {
      setTimeout(() => { if (currentRoom && currentRoom.room_code === roomCode) connectRoomWebSocket(roomCode); }, 2500);
    }
  };
}

function broadcastWsEvent(type, data) {
  if (!ws || ws.readyState !== WebSocket.OPEN || !currentRoom) return;
  ws.send(JSON.stringify({
    type,
    roomId: currentRoom.room_code,
    senderId: getLocalUserId(),
    senderName: getLocalDisplayName(),
    sentAt: Date.now(),
    data: data || {}
  }));
}

function handleIncomingWsEvent(env) {
  const { type, senderId, senderName, data = {} } = env;
  if (!type || type === "PONG" || type === "PING") return;
  if (senderId === getLocalUserId()) return;

  if (type === "CHAT_MSG") {
    remoteTypers.delete(senderId);
    updateTypingHint();
    appendChatMessage({
      msgId: data.msgId || "WS_" + Date.now(),
      senderId,
      senderName: senderName || "Viewer",
      senderRole: data.senderRole || "PARTICIPANT",
      text: data.text || "",
      senderVerified: !!data.senderVerified,
      senderBadge: data.senderBadge || ""
    });
  } else if (type === "EMOJI") {
    spawnFloatingReaction(data.emoji || "🔥");
  } else if (type === "USER_TYPING") {
    if (data.isTyping) remoteTypers.set(senderId, senderName || "Viewer");
    else remoteTypers.delete(senderId);
    updateTypingHint();
  } else if (type === "VOICE_SPEAKING") {
    const el = document.getElementById("wtVoiceStatus");
    if (el) el.textContent = data.isSpeaking ? `🎙️ ${senderName} ${tr("يتحدث الآن...", "parle...", "is speaking...")}` : "";
  } else if (type === "PLAYBACK_SYNC") {
    const changed = (data.stream_url && data.stream_url !== currentRoom.stream_url) || (data.stream_id && data.stream_id !== currentRoom.stream_id);
    if (changed) {
      currentRoom.stream_url = data.stream_url || currentRoom.stream_url;
      currentRoom.stream_id = data.stream_id || currentRoom.stream_id;
      currentRoom.content_title = data.content_title || currentRoom.content_title;
      currentRoom.content_type = data.content_type || currentRoom.content_type;
      renderRoomMediaPlayer();
    } else {
      const vid = document.getElementById("wtNativeVideo");
      if (vid && typeof data.playback_position_ms === "number") {
        const targetSec = data.playback_position_ms / 1000;
        if (Math.abs(vid.currentTime - targetSec) > 2.2) vid.currentTime = targetSec;
        if (data.is_playing && vid.paused) vid.play().catch(() => {});
        if (!data.is_playing && !vid.paused) vid.pause();
      }
    }
  } else if (type === "USER_JOINED" || type === "USER_LEFT") {
    const joined = type === "USER_JOINED";
    appendSystemMsg(`${data.userName || senderName} ${joined ? tr("انضم إلى الغرفة", "a rejoint la salle", "joined the room") : tr("غادر الغرفة", "a quitté la salle", "left the room")}`);
    if (joined) syncRoomStateWithServer();
  } else if (type === "POLL_START") {
    const opts = Array.isArray(data.options) ? data.options : [];
    if (opts.length >= 2) openLivePollSheet(data.pollId || "poll_" + Date.now(), opts, false);
  } else if (type === "POLL_VOTE") {
    if (activePoll && activePoll.pollId === data.pollId) {
      activePoll.registerVote(senderId, Number(data.optionIndex));
    }
  } else if (type === "GOAL_CELEBRATION") {
    spawnGoalBurstOverlay(`${data.banner || "⚽ GOAL!!"} • ${senderName}`);
  } else if (type === "MUTE_ALL") {
    if (!isMicMuted) toggleVoiceMic();
    showToast(tr("قام المضيف بكتم الجميع", "L'hôte a coupé les micros", "Host muted everyone"));
  } else if (type === "ROOM_CLOSED" || type === "USER_KICKED") {
    showToast(data.reason || tr("تم إغلاق الغرفة", "Salle fermée", "Room closed"), "error");
    leaveActiveRoom(false);
  } else if (type === "ADMIN_BROADCAST" && data.text) {
    appendSystemMsg(`REYZO Admin: ${data.text}`);
    showToast(data.text);
  }
}

async function toggleVoiceMic() {
  const btn = document.getElementById("wtBtnMic");
  if (!isMicMuted) {
    stopVoiceCapture();
    isMicMuted = true;
    broadcastWsEvent("VOICE_SPEAKING", { isSpeaking: false });
    if (btn) { btn.textContent = "🎙️"; btn.style.color = "#fca5a5"; }
    return;
  }
  try {
    micStream = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true, channelCount: 1 } });
    audioCtx = audioCtx || new (window.AudioContext || window.webkitAudioContext)();
    const src = audioCtx.createMediaStreamSource(micStream);
    micProcessor = audioCtx.createScriptProcessor(2048, 1, 1);
    const ratio = audioCtx.sampleRate / 8000;
    const idBytes = new TextEncoder().encode(getLocalUserId().slice(0, 60));

    micProcessor.onaudioprocess = (ev) => {
      if (isMicMuted || !ws || ws.readyState !== WebSocket.OPEN) return;
      const input = ev.inputBuffer.getChannelData(0);
      const outLen = Math.floor(input.length / ratio);
      const packet = new Uint8Array(1 + idBytes.length + outLen);
      packet[0] = idBytes.length;
      packet.set(idBytes, 1);
      for (let i = 0; i < outLen; i++) {
        packet[1 + idBytes.length + i] = linearToUlaw(input[Math.floor(i * ratio)]);
      }
      ws.send(packet.buffer);
    };
    src.connect(micProcessor);
    micProcessor.connect(audioCtx.destination);
    isMicMuted = false;
    broadcastWsEvent("VOICE_SPEAKING", { isSpeaking: true });
    if (btn) { btn.textContent = "🟢"; btn.style.color = "#6ee7b7"; }
    showToast(t("wt_mic_on"), "success");
  } catch (_) {
    showToast(tr("يرجى السماح بصلاحية الميكروفون من المتصفح", "Autorisez le microphone dans votre navigateur", "Please allow microphone permission in browser"), "error");
  }
}

function stopVoiceCapture() {
  try { micProcessor?.disconnect(); } catch (_) {}
  try { micStream?.getTracks().forEach((tr) => tr.stop()); } catch (_) {}
  micProcessor = null;
  micStream = null;
}

function playIncomingVoiceFrame(arr) {
  if (!isSpeakerOn || arr.length < 4) return;
  const idLen = arr[0];
  if (idLen <= 0 || 1 + idLen >= arr.length) return;
  const sender = new TextDecoder().decode(arr.slice(1, 1 + idLen));
  if (sender === getLocalUserId()) return;
  try {
    audioCtx = audioCtx || new (window.AudioContext || window.webkitAudioContext)();
    if (audioCtx.state === "suspended") audioCtx.resume().catch(() => {});
    const ulaw = arr.slice(1 + idLen);
    const buf = audioCtx.createBuffer(1, ulaw.length, 8000);
    const ch = buf.getChannelData(0);
    for (let i = 0; i < ulaw.length; i++) ch[i] = ulawToLinear(ulaw[i]);
    const node = audioCtx.createBufferSource();
    node.buffer = buf;
    node.connect(audioCtx.destination);
    node.start();
  } catch (_) {}
}

// ==================== LIVE MOVIE POLL (20s) & GOAL! CELEBRATION ====================
function triggerGoalBurst() {
  if (!currentRoom) return;
  const label = `⚽ GOAL!! • ${getLocalDisplayName()}`;
  spawnGoalBurstOverlay(label);
  broadcastWsEvent("GOAL_CELEBRATION", { banner: "⚽ GOAL!!" });
}

function spawnGoalBurstOverlay(bannerText) {
  const layer = document.getElementById("wtFloatingLayer");
  if (!layer) return;
  const pill = document.createElement("div");
  pill.className = "goal-pill-banner";
  pill.textContent = bannerText;
  layer.appendChild(pill);
  setTimeout(() => pill.remove(), 2600);
  ["⚽", "🔥", "🎉", "⭐", "⚽", "🏆", "⚽"].forEach((em, i) => {
    setTimeout(() => spawnFloatingReaction(em), i * 95);
  });
}

function spawnFloatingReaction(emoji) {
  const layer = document.getElementById("wtFloatingLayer");
  if (!layer) return;
  const el = document.createElement("span");
  el.className = "floating-reaction";
  el.textContent = emoji;
  el.style.left = `${12 + Math.random() * 76}%`;
  layer.appendChild(el);
  setTimeout(() => el.remove(), 2200);
}

async function startRoomMoviePoll() {
  if (!currentRoom) return;
  if (currentRoom.host_id !== getLocalUserId()) {
    showToast(tr("المضيف فقط يمكنه إطلاق التصويت", "Seul l'hôte peut lancer un sondage", "Only the room host can launch a movie poll"), "error");
    return;
  }
  try {
    const res = await tmdbGet("/movie/popular");
    const picks = (res.results || []).map((x) => normalizeTmdbItem(x, "movie")).sort(() => Math.random() - 0.5).slice(0, 3).map((m) => ({
      id: m.id,
      title: m.title,
      poster: m.posterUrl,
      isMovie: true
    }));
    const pollId = "poll_" + Date.now();
    broadcastWsEvent("POLL_START", { pollId, options: picks });
    openLivePollSheet(pollId, picks, true);
  } catch (_) {}
}

function openLivePollSheet(pollId, options, isHost) {
  clearInterval(activePollTimer);
  const votes = new Map();
  let secLeft = 20;
  let myPick = -1;

  const { body, close } = openModal(`
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
      <h2 style="font-size:1.2rem;font-weight:800">📊 ${escHtml(t("wt_poll_btn"))}</h2>
      <span id="pollCountdown" class="rating-tag">20s</span>
    </div>
    <div id="pollOptionsList" style="display:flex;flex-direction:column;gap:8px"></div>`, {
    size: "narrow",
    onClose: () => { clearInterval(activePollTimer); activePoll = null; }
  });

  const renderVotes = () => {
    const counts = options.map(() => 0);
    votes.forEach((idx) => { if (counts[idx] !== undefined) counts[idx]++; });
    const tot = Math.max(1, votes.size);
    const list = body.querySelector("#pollOptionsList");
    list.innerHTML = options.map((opt, idx) => {
      const pct = Math.round((counts[idx] / tot) * 100);
      return `
        <button type="button" class="channel-row ${myPick === idx ? "active" : ""}" data-poll-opt="${idx}" style="justify-content:space-between">
          <strong style="text-align:start">${idx + 1}. ${escHtml(opt.title)}</strong>
          <span style="color:#7dd3fc;font-weight:800;font-size:0.84rem">${pct}% (${counts[idx]})</span>
        </button>`;
    }).join("");
    list.querySelectorAll("[data-poll-opt]").forEach((b) => {
      b.addEventListener("click", () => {
        myPick = Number(b.getAttribute("data-poll-opt"));
        votes.set("__me__", myPick);
        broadcastWsEvent("POLL_VOTE", { pollId, optionIndex: myPick });
        renderVotes();
      });
    });
  };

  activePoll = {
    pollId,
    registerVote: (voterId, idx) => { votes.set(voterId, idx); renderVotes(); }
  };
  renderVotes();

  activePollTimer = setInterval(() => {
    secLeft--;
    const cd = body.querySelector("#pollCountdown");
    if (cd) cd.textContent = `${Math.max(1, secLeft)}s`;
    if (secLeft <= 0) {
      clearInterval(activePollTimer);
      const counts = options.map(() => 0);
      votes.forEach((idx) => { if (counts[idx] !== undefined) counts[idx]++; });
      let best = 0;
      counts.forEach((c, i) => { if (c > counts[best]) best = i; });
      const winner = options[best];
      close();
      showToast(`🏆 ${winner.title}`, "success");
      if (isHost && currentRoom && winner) {
        applyNewMediaToRoom({ id: winner.id, title: winner.title, poster: winner.poster, isMovie: true, streamUrl: "" });
      }
    }
  }, 1000);
}

// ==================== CHAT, PARTICIPANTS, MEDIA PICKER & SETTINGS ====================
function appendChatMessage(msg) {
  if (chatMessages.some((m) => m.msgId === msg.msgId)) return;
  chatMessages.push(msg);
  renderChatMessages();
}
function appendSystemMsg(text) {
  chatMessages.push({ msgId: "SYS_" + Date.now() + Math.random(), isSystem: true, text });
  renderChatMessages();
}
function renderChatMessages() {
  const host = document.getElementById("wtChatMessages");
  if (!host) return;
  host.innerHTML = chatMessages.slice(-80).map((m) => {
    if (m.isSystem) return `<div class="chat-bubble system">${escHtml(m.text)}</div>`;
    const isMe = m.senderId === getLocalUserId();
    return `
      <div class="chat-bubble ${isMe ? "me" : ""}">
        ${!isMe ? `<div class="chat-sender">${escHtml(m.senderName)} ${verifiedBadgeHtml(!!m.senderVerified, m.senderBadge, "vbadge-sm")}</div>` : ""}
        <div>${escHtml(m.text)}</div>
      </div>`;
  }).join("");
  host.scrollTop = host.scrollHeight;
}
function updateTypingHint() {
  const el = document.getElementById("wtTypingHint");
  if (!el) return;
  const names = Array.from(remoteTypers.values());
  if (names.length === 0) { el.classList.add("hidden"); return; }
  el.textContent = `${names.join(", ")} ${tr("يكتب الآن...", "écrit...", "is typing...")}`;
  el.classList.remove("hidden");
}

function renderParticipantsRow() {
  const row = document.getElementById("wtParticipantsRow");
  const cnt = document.getElementById("wtParticipantsCount");
  if (cnt) cnt.textContent = `👥 (${Math.max(1, participants.length)})`;
  if (!row) return;
  row.innerHTML = participants.map((p) => {
    const name = p.user_name || p.username || "Viewer";
    const handle = p.user_handle || p.device_id || "";
    return `
      <div class="friend-circle-item" style="flex:0 0 68px" data-part-handle="${escHtml(handle)}" data-part-name="${escHtml(name)}" data-part-id="${escHtml(p.device_id || "")}">
        <div class="friend-avatar-wrap online" style="width:46px;height:46px">
          <div class="friend-avatar-inner" style="font-size:0.95rem">
            ${p.avatar_b64 ? `<img src="data:image/jpeg;base64,${p.avatar_b64}" alt="" />` : escHtml(name.slice(0, 1).toUpperCase())}
          </div>
        </div>
        <span class="friend-circle-name" style="max-width:68px">${escHtml(name.split(" ")[0])} ${verifiedBadgeHtml(!!p.is_verified, p.verified_badge, "vbadge-sm")}</span>
      </div>`;
  }).join("");

  row.querySelectorAll("[data-part-handle]").forEach((el) => {
    el.addEventListener("click", () => {
      const handle = el.getAttribute("data-part-handle");
      if (handle) window.ReyzoApp.openPublicProfile(handle);
    });
  });
}

async function syncRoomStateWithServer() {
  if (!currentRoom) return;
  try {
    const res = await ReyzoApi.syncRoom({
      room_id: currentRoom.room_id,
      device_id: getLocalUserId(),
      last_message_id: lastMsgId,
      is_muted: isMicMuted,
      in_voice: true
    });
    if (res.status === "success" && res.room) {
      participants = res.room.participants || participants;
      currentRoom.is_private = !!res.room.is_private;
      currentRoom.is_chat_locked = !!res.room.is_locked;
      renderParticipantsRow();
      if (Array.isArray(res.messages)) {
        res.messages.forEach((m) => {
          if (m.id > lastMsgId) lastMsgId = m.id;
          if (m.message_type === "TEXT" && m.sender_id !== getLocalUserId()) {
            appendChatMessage({
              msgId: "SRV_" + m.id,
              senderId: m.sender_id,
              senderName: m.sender_name || "Viewer",
              text: m.message || "",
              senderVerified: !!m.sender_verified,
              senderBadge: m.sender_badge || ""
            });
          }
        });
      }
    }
  } catch (_) {}
}

function applyNewMediaToRoom({ id = "", title = "", poster = "", isMovie = true, streamUrl = "" }) {
  if (!currentRoom) return;
  currentRoom.stream_id = String(id);
  currentRoom.stream_url = streamUrl;
  currentRoom.content_title = title;
  currentRoom.content_poster = poster;
  currentRoom.content_type = isMovie ? "VOD" : "LIVE";
  renderRoomMediaPlayer();
  broadcastPlaybackSync(true, 0);
  ReyzoApi.syncRoom({
    room_id: currentRoom.room_id,
    device_id: getLocalUserId(),
    playback_update: {
      stream_id: currentRoom.stream_id,
      stream_url: currentRoom.stream_url,
      content_title: currentRoom.content_title,
      content_poster: currentRoom.content_poster,
      content_type: currentRoom.content_type,
      is_playing: true,
      playback_position_ms: 0
    }
  }).catch(() => {});
}

async function openRoomMediaPicker() {
  const { body, close } = openModal(`
    <h2 style="font-size:1.2rem;font-weight:800;margin-bottom:12px">🎬 ${escHtml(t("wt_change_media"))}</h2>
    <div style="display:flex;gap:8px;margin-bottom:10px;flex-wrap:wrap">
      <button type="button" class="chip active" id="mpTabMovies">${escHtml(t("common_movie"))}</button>
      <button type="button" class="chip" id="mpTabLive">${escHtml(t("nav_livetv"))}</button>
      <button type="button" class="chip" id="mpTabCustom">URL</button>
    </div>
    <input id="mpSearch" class="input" placeholder="${escHtml(t("common_search"))}" style="margin-bottom:12px" />
    <div id="mpList" style="max-height:420px;overflow-y:auto;display:flex;flex-direction:column;gap:8px"></div>`, { size: "medium" });

  let tab = "movies";
  const listEl = body.querySelector("#mpList");
  const searchEl = body.querySelector("#mpSearch");

  const renderPicker = async () => {
    const q = searchEl.value.trim();
    if (tab === "custom") {
      listEl.innerHTML = `
        <input id="mpCustomTitle" class="input" placeholder="${escHtml(tr("اسم الفيديو", "Titre", "Title"))}" />
        <input id="mpCustomUrl" class="input" placeholder="https://.../stream.m3u8" />
        <button id="mpCustomPlay" type="button" class="btn btn-primary">${escHtml(t("common_play"))}</button>`;
      listEl.querySelector("#mpCustomPlay").onclick = () => {
        const u = listEl.querySelector("#mpCustomUrl").value.trim();
        const tt = listEl.querySelector("#mpCustomTitle").value.trim() || "Custom Stream";
        if (!u.startsWith("http")) return showToast("URL http(s) required", "error");
        close();
        applyNewMediaToRoom({ title: tt, streamUrl: u, isMovie: true });
      };
      return;
    }
    if (tab === "live") {
      const chs = (State.liveChannels || []).filter((c) => !q || c.name.toLowerCase().includes(q.toLowerCase())).slice(0, 40);
      listEl.innerHTML = chs.map((c) => `
        <button type="button" class="channel-row" data-pick-ch="${escHtml(c.id)}">
          <img class="channel-logo" src="${escHtml(c.logo_url || "https://reyzo-api.reyzo-app.workers.dev/assets/reyzo-logo.png")}" alt="" />
          <div class="channel-row-meta"><div class="channel-row-name">${escHtml(c.name)}</div><div class="channel-row-cat">${escHtml(c.category_name || "")}</div></div>
        </button>`).join("");
      listEl.querySelectorAll("[data-pick-ch]").forEach((b) => {
        b.onclick = () => {
          const ch = State.liveChannels.find((x) => String(x.id) === b.getAttribute("data-pick-ch"));
          const url = ch?.sources?.[0]?.qualities?.[0]?.url || ch?.sources?.[0]?.url || "";
          close();
          applyNewMediaToRoom({ id: ch.id, title: ch.name, poster: ch.logo_url, isMovie: false, streamUrl: url });
        };
      });
      return;
    }
    listEl.innerHTML = `<div style="text-align:center;padding:24px;color:var(--text-muted)">${escHtml(t("common_loading"))}</div>`;
    const res = q.length >= 2 ? await tmdbGet("/search/movie", { query: q }).catch(() => ({ results: [] })) : await tmdbGet("/movie/popular").catch(() => ({ results: [] }));
    const movies = (res.results || []).map((x) => normalizeTmdbItem(x, "movie")).filter((x) => x.posterUrl).slice(0, 20);
    listEl.innerHTML = movies.map((m) => `
      <button type="button" class="channel-row" data-pick-mv="${escHtml(m.id)}">
        <img src="${escHtml(m.posterUrl)}" alt="" style="width:42px;height:58px;border-radius:8px;object-fit:cover" />
        <div class="channel-row-meta"><div class="channel-row-name">${escHtml(m.title)}</div><div class="channel-row-cat">★ ${escHtml(m.rating)} • ${escHtml(m.year)}</div></div>
      </button>`).join("");
    listEl.querySelectorAll("[data-pick-mv]").forEach((b) => {
      b.onclick = () => {
        const m = movies.find((x) => x.id === b.getAttribute("data-pick-mv"));
        close();
        applyNewMediaToRoom({ id: m.id, title: m.title, poster: m.posterUrl, isMovie: true, streamUrl: "" });
      };
    });
  };

  body.querySelector("#mpTabMovies").onclick = () => { tab = "movies"; body.querySelectorAll(".chip").forEach((x) => x.classList.remove("active")); body.querySelector("#mpTabMovies").classList.add("active"); renderPicker(); };
  body.querySelector("#mpTabLive").onclick = () => { tab = "live"; body.querySelectorAll(".chip").forEach((x) => x.classList.remove("active")); body.querySelector("#mpTabLive").classList.add("active"); renderPicker(); };
  body.querySelector("#mpTabCustom").onclick = () => { tab = "custom"; body.querySelectorAll(".chip").forEach((x) => x.classList.remove("active")); body.querySelector("#mpTabCustom").classList.add("active"); renderPicker(); };
  searchEl.addEventListener("input", renderPicker);
  renderPicker();
}

function openInviteFriendToRoomModal() {
  if (!currentRoom) return;
  const { body, close } = openModal(`
    <h3 style="font-weight:800;margin-bottom:12px">${escHtml(tr("دعوة صديق للغرفة", "Inviter un ami", "Invite a Friend"))}</h3>
    ${State.friends.length === 0
      ? `<p style="color:var(--text-muted)">${escHtml(tr("أضف أصدقاء أولاً لدعوتهم", "Ajoutez des amis d'abord", "Add friends first to invite them"))}</p>`
      : `<div style="display:flex;flex-direction:column;gap:8px">
          ${State.friends.map((f) => `
            <div class="channel-row">
              <div class="channel-row-meta"><div class="channel-row-name">${escHtml(f.displayName || f.username)}</div><div class="channel-row-cat">@${escHtml(f.username)}</div></div>
              <button type="button" class="btn btn-primary btn-xs" data-inv-u="${escHtml(f.username)}">${escHtml(tr("دعوة", "Inviter", "Invite"))}</button>
            </div>`).join("")}
        </div>`}`, { size: "narrow" });

  body.querySelectorAll("[data-inv-u]").forEach((b) => {
    b.onclick = async () => {
      const toU = b.getAttribute("data-inv-u");
      await ReyzoApi.inviteFriendToRoom({
        fromUsername: State.user.username,
        fromDisplayName: getLocalDisplayName(),
        toUsername: toU,
        roomCode: currentRoom.room_code,
        roomName: currentRoom.room_name,
        streamTitle: currentRoom.content_title || currentRoom.room_name
      }).catch(() => {});
      b.disabled = true;
      b.textContent = "✓";
      showToast(tr("تم إرسال الدعوة ✓", "Invitation envoyée ✓", "Invite sent ✓"), "success");
    };
  });
}

function openRoomSettingsModal() {
  if (!currentRoom) return;
  const isHost = currentRoom.host_id === getLocalUserId();
  const { body, close } = openModal(`
    <h2 style="font-size:1.2rem;font-weight:800;margin-bottom:14px">⚙ ${escHtml(t("wt_host_controls"))}</h2>
    <div style="display:flex;flex-direction:column;gap:10px">
      ${isHost ? `
        <button id="rsToggleChat" type="button" class="btn btn-glass btn-block">${currentRoom.is_chat_locked ? "🔓 Unlock Chat" : "🔒 Lock Chat"}</button>
        <button id="rsTogglePriv" type="button" class="btn btn-glass btn-block">${currentRoom.is_private ? "🌍 Make Public Room" : "🔒 Make Private Room"}</button>
        <button id="rsMuteAll" type="button" class="btn btn-glass btn-block">🔇 Mute All Participants</button>
        <button id="rsClosePerm" type="button" class="btn btn-primary btn-block">${escHtml(t("wt_close_room"))}</button>` : ""}
      <button id="rsLeave" type="button" class="btn btn-danger-outline btn-block">${escHtml(t("wt_leave"))}</button>
    </div>`, { size: "narrow" });

  body.querySelector("#rsToggleChat")?.addEventListener("click", async () => {
    currentRoom.is_chat_locked = !currentRoom.is_chat_locked;
    await ReyzoApi.manageRoom({ room_id: currentRoom.room_id, device_id: getLocalUserId(), action: "TOGGLE_LOCK", is_locked: currentRoom.is_chat_locked }).catch(() => {});
    close();
  });
  body.querySelector("#rsTogglePriv")?.addEventListener("click", async () => {
    currentRoom.is_private = !currentRoom.is_private;
    await ReyzoApi.manageRoom({ room_id: currentRoom.room_id, device_id: getLocalUserId(), action: "SET_PRIVACY", is_private: currentRoom.is_private }).catch(() => {});
    showToast(currentRoom.is_private ? "🔒 Private" : "🌍 Public", "success");
    close();
  });
  body.querySelector("#rsMuteAll")?.addEventListener("click", () => {
    broadcastWsEvent("MUTE_ALL", {});
    showToast("🔇 Muted all", "success");
    close();
  });
  body.querySelector("#rsClosePerm")?.addEventListener("click", () => { close(); leaveActiveRoom(true); });
  body.querySelector("#rsLeave")?.addEventListener("click", () => { close(); leaveActiveRoom(false); });
}

export function leaveActiveRoom(closePermanently = false) {
  if (currentRoom) {
    if (closePermanently) broadcastWsEvent("ROOM_CLOSED", {});
    ReyzoApi.manageRoom({
      room_id: currentRoom.room_id,
      device_id: getLocalUserId(),
      action: closePermanently ? "CLOSE_ROOM" : "LEAVE"
    }).catch(() => {});
    ReyzoApi.updatePresenceShowcase({ nowWatching: null }).catch(() => {});
  }
  cleanupRoomConnections();
  currentRoom = null;
  State.activeRoom = null;
  State.activeRoomCode = "";
  State.activeRoomTitle = "";
  performHeartbeat();
  if (State.activeTab === "watch") renderWatchTab();
}

function cleanupRoomConnections() {
  clearInterval(syncTimer);
  clearInterval(pingTimer);
  clearInterval(activePollTimer);
  stopVoiceCapture();
  if (roomHls) { try { roomHls.destroy(); } catch (_) {} roomHls = null; }
  if (ws) { try { ws.onclose = null; ws.close(); } catch (_) {} ws = null; }
}
