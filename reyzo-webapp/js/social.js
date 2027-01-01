/**
 * REYZO TV WEB — REYZO AI Chat, Trailers Reels (TikTok), Friends Hub,
 * Public Cinematic Profile + Top 3 Editor, and Notifications Center
 */
import { CONFIG, getWebDeviceId } from "./config.js";
import { ReyzoApi, tmdbGet, normalizeTmdbItem } from "./api.js";
import {
  State, toggleFavorite, isFavorite, showToast, openModal, performHeartbeat
} from "./state.js";
import { escHtml, getLang, t, tr, verifiedBadgeHtml, verifiedPillHtml } from "./i18n.js";

// ==================== 1. REYZO AI ASSISTANT MODAL ====================
const aiHistory = [];

export function openAiModal(initialPrompt = "") {
  if (!State.aiEnabled) {
    showToast(tr("مساعد REYZO AI متوقف مؤقتاً من الإدارة", "REYZO AI temporairement désactivé", "REYZO AI is temporarily disabled"), "error");
    return;
  }
  const { body, close } = openModal(`
    <div style="display:flex;flex-direction:column;gap:12px">
      <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
        <div>
          <h2 style="font-size:1.28rem;font-weight:800">✦ ${escHtml(t("ai_title"))}</h2>
          <p style="font-size:0.8rem;color:var(--text-muted)">${escHtml(t("ai_subtitle"))}</p>
        </div>
        <span id="aiQuotaPill" class="chip" style="height:28px;font-size:0.76rem">✦ --/--</span>
      </div>

      <!-- 5 Quick Mood Chips -->
      <div id="aiMoodChips" style="display:flex;gap:6px;flex-wrap:wrap">
        <button type="button" class="chip" data-mood="${escHtml(tr("اقترح لي 4 أفلام ذات نهاية صادمة ومفاجئة", "Propose 4 films avec un twist final choquant", "Recommend 4 mind-blowing plot twist movies"))}">🤯 ${escHtml(tr("نهاية صادمة", "Twist final", "Plot Twist"))}</button>
        <button type="button" class="chip" data-mood="${escHtml(tr("اقترح لي 4 أفلام رائعة لسهرة مشاهدة جماعية مع الأصدقاء", "Propose 4 films parfaits pour une soirée entre amis", "Recommend 4 fun movies for a Watch Party with friends"))}">🔥 ${escHtml(tr("سهرة مع الأصدقاء", "Soirée amis", "Watch Party"))}</button>
        <button type="button" class="chip" data-mood="${escHtml(tr("اقترح لي 4 أفلام كوميدية خفيفة ومضحكة", "Propose 4 comédies légères et drôles", "Recommend 4 feel-good comedy movies"))}">😂 ${escHtml(tr("خفيف ومضحك", "Comédie", "Feel-Good"))}</button>
        <button type="button" class="chip" data-mood="${escHtml(tr("اقترح لي 4 أفلام رعب حقيقي مرعبة جداً", "Propose 4 vrais films d'horreur terrifiants", "Recommend 4 genuinely terrifying horror movies"))}">😱 ${escHtml(tr("رعب حقيقي", "Vraie horreur", "True Horror"))}</button>
        <button type="button" class="chip" data-mood="${escHtml(tr("اقترح لي 4 أفلام رائعة ومغمورة لم يشاهدها الكثيرون", "Propose 4 pépites ciné méconnues", "Recommend 4 hidden gem movies"))}">💎 ${escHtml(tr("جواهر مخفية", "Pépites", "Hidden Gems"))}</button>
      </div>

      <div id="aiChatLog" style="height:360px;overflow-y:auto;padding:12px;border-radius:14px;background:rgba(255,255,255,0.03);border:1px solid var(--border);display:flex;flex-direction:column;gap:10px"></div>

      <form id="aiForm" style="display:flex;gap:8px">
        <input id="aiInput" class="input" value="${escHtml(initialPrompt)}" placeholder="${escHtml(t("ai_placeholder"))}" autocomplete="off" />
        <button type="submit" id="aiSendBtn" class="btn btn-primary btn-sm" style="height:44px;padding:0 18px">${escHtml(t("ai_send"))}</button>
      </form>
    </div>`, { size: "medium" });

  const logEl = body.querySelector("#aiChatLog");
  const inputEl = body.querySelector("#aiInput");
  const sendBtn = body.querySelector("#aiSendBtn");
  const quotaEl = body.querySelector("#aiQuotaPill");

  const renderLog = () => {
    if (aiHistory.length === 0) {
      logEl.innerHTML = `<div style="margin:auto;text-align:center;color:var(--text-muted);max-width:360px">
        <div style="font-size:2rem;margin-bottom:8px;color:var(--crimson)">✦</div>
        <p style="font-size:0.88rem;line-height:1.6">${escHtml(t("ai_subtitle"))}</p>
      </div>`;
      return;
    }
    logEl.innerHTML = aiHistory.map((m) => `
      <div class="chat-bubble ${m.role === "user" ? "me" : ""}" style="max-width:95%">
        <div style="white-space:pre-wrap">${escHtml(m.text)}</div>
        ${Array.isArray(m.movies) && m.movies.length > 0 ? `
          <div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(210px,1fr));gap:8px;margin-top:10px">
            ${m.movies.map((mv) => `
              <div style="display:flex;gap:10px;padding:8px;border-radius:12px;background:rgba(0,0,0,0.35);border:1px solid var(--border)">
                ${mv.posterUrl ? `<img src="${escHtml(mv.posterUrl)}" alt="" style="width:52px;height:76px;border-radius:8px;object-fit:cover;flex-shrink:0" />` : ""}
                <div style="min-width:0;flex:1;display:flex;flex-direction:column;justify-content:space-between;gap:4px">
                  <div>
                    <div style="font-weight:800;font-size:0.82rem">${escHtml(mv.title)}</div>
                    <div style="font-size:0.72rem;color:#fcd34d">★ ${escHtml(mv.rating || "7.8")}</div>
                    ${mv.reason ? `<div style="font-size:0.72rem;color:var(--text-muted);margin-top:2px">${escHtml(mv.reason)}</div>` : ""}
                  </div>
                  <div style="display:flex;gap:5px;flex-wrap:wrap">
                    <button type="button" class="btn btn-primary btn-xs" data-ai-watch="${escHtml(mv.id || mv.tmdbId)}" data-ai-type="${escHtml(mv.mediaType || "movie")}">▶</button>
                    <button type="button" class="btn btn-glass btn-xs" data-ai-party="${escHtml(mv.id || mv.tmdbId)}" data-ai-title="${escHtml(mv.title)}" data-ai-poster="${escHtml(mv.posterUrl || "")}">🎉</button>
                  </div>
                </div>
              </div>`).join("")}
          </div>` : ""}
        ${Array.isArray(m.channels) && m.channels.length > 0 ? `
          <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:8px">
            ${m.channels.map((c) => `<button type="button" class="chip" data-ai-ch="${escHtml(c.id)}">📺 ${escHtml(c.name)}</button>`).join("")}
          </div>` : ""}
      </div>`).join("");
    logEl.scrollTop = logEl.scrollHeight;

    logEl.querySelectorAll("[data-ai-watch]").forEach((b) => {
      b.onclick = () => { close(); window.ReyzoApp.openDetail(b.getAttribute("data-ai-watch"), b.getAttribute("data-ai-type") === "tv", { autoPlay: true }); };
    });
    logEl.querySelectorAll("[data-ai-party]").forEach((b) => {
      b.onclick = () => {
        close();
        window.ReyzoApp.startWatchPartyWithVod({
          id: b.getAttribute("data-ai-party"),
          title: b.getAttribute("data-ai-title"),
          posterUrl: b.getAttribute("data-ai-poster"),
          isSeries: false
        });
      };
    });
    logEl.querySelectorAll("[data-ai-ch]").forEach((b) => {
      b.onclick = () => { close(); window.ReyzoApp.openLiveChannelById(b.getAttribute("data-ai-ch")); };
    });
  };

  const refreshQuota = async () => {
    try {
      const q = await ReyzoApi.getAiQuota(State.user?.username || getWebDeviceId());
      if (quotaEl && q.limit) quotaEl.textContent = `✦ ${q.remaining ?? q.limit}/${q.limit}`;
    } catch (_) {}
  };

  const sendMessage = async (textRaw) => {
    const text = (textRaw || inputEl.value).trim();
    if (!text) return;
    inputEl.value = "";
    aiHistory.push({ role: "user", text });
    renderLog();
    sendBtn.disabled = true;
    const typingRow = document.createElement("div");
    typingRow.className = "chat-bubble";
    typingRow.textContent = "✦ ...";
    logEl.appendChild(typingRow);
    logEl.scrollTop = logEl.scrollHeight;

    try {
      const compactHistory = aiHistory.slice(-8).map((x) => ({ role: x.role, content: x.text }));
      const favTitles = State.favorites.slice(0, 8).map((f) => f.title);
      const res = await ReyzoApi.aiChat(text, compactHistory, favTitles, State.user?.username || getWebDeviceId());
      typingRow.remove();
      const movies = (res.recommendations || res.movies || []).map((m) => ({
        id: m.tmdbId || m.id || "",
        title: m.title || "",
        posterUrl: m.posterUrl || (m.poster_path ? `${CONFIG.TMDB_IMG_POSTER}${m.poster_path}` : ""),
        rating: m.rating || m.vote_average || "7.8",
        reason: m.reason || "",
        mediaType: m.mediaType || m.type || "movie"
      }));
      aiHistory.push({ role: "assistant", text: res.reply || res.message || "", movies, channels: res.channels || [] });
      renderLog();
      refreshQuota();
    } catch (err) {
      typingRow.remove();
      aiHistory.push({ role: "assistant", text: err.message || "AI Error" });
      renderLog();
    } finally {
      sendBtn.disabled = false;
    }
  };

  body.querySelector("#aiForm").addEventListener("submit", (e) => { e.preventDefault(); sendMessage(); });
  body.querySelectorAll("[data-mood]").forEach((b) => { b.onclick = () => sendMessage(b.getAttribute("data-mood")); });
  renderLog();
  refreshQuota();
  if (initialPrompt) sendMessage(initialPrompt);
}

// ==================== 2. TRAILERS REELS (TIKTOK VERTICAL FEED) ====================
export async function openReelsOverlay() {
  let aspectPortrait = false; // 16:9 default, 9:16 optional (exact Android v3.8+ spec!)
  const overlay = document.createElement("div");
  overlay.className = "reels-overlay";
  overlay.innerHTML = `
    <div style="position:fixed;top:14px;inset-inline:18px;z-index:20;display:flex;justify-content:space-between;align-items:center">
      <div style="display:flex;align-items:center;gap:8px">
        <strong style="font-size:1.05rem">🎬 REYZO Reels</strong>
        <button id="btnReelAspect" type="button" class="btn btn-glass btn-xs">16:9</button>
      </div>
      <button id="btnCloseReels" type="button" class="btn btn-glass btn-sm">✕ ${escHtml(t("common_close"))}</button>
    </div>
    <div id="reelsFeed" class="reels-feed">
      <div class="reel-slide"><p style="color:var(--text-muted)">${escHtml(t("common_loading"))}</p></div>
    </div>`;
  document.body.appendChild(overlay);

  const close = () => overlay.remove();
  overlay.querySelector("#btnCloseReels").onclick = close;

  try {
    const trending = await tmdbGet("/trending/all/week");
    const candidates = (trending.results || []).filter((x) => x.media_type !== "person").slice(0, 14);
    const enriched = (await Promise.all(
      candidates.map(async (c) => {
        const type = c.media_type === "tv" ? "tv" : "movie";
        try {
          const vids = await tmdbGet(`/${type}/${c.id}/videos`, { language: "en-US" });
          const yt = (vids.results || []).find((v) => v.site === "YouTube" && (v.type === "Trailer" || v.type === "Teaser"));
          if (!yt || !yt.key) return null;
          return { ...normalizeTmdbItem(c, type), youtubeKey: yt.key };
        } catch (_) {
          return null;
        }
      })
    )).filter(Boolean);

    const feed = overlay.querySelector("#reelsFeed");
    if (enriched.length === 0) {
      feed.innerHTML = `<div class="reel-slide"><p>${escHtml(tr("لا توجد تريلرات متاحة حالياً", "Aucune bande-annonce disponible", "No trailers available"))}</p></div>`;
      return;
    }

    feed.innerHTML = enriched.map((item, idx) => `
      <div class="reel-slide" data-reel-idx="${idx}" data-yt="${escHtml(item.youtubeKey)}">
        <div class="reel-frame-wrap ${aspectPortrait ? "portrait" : ""}">
          ${idx === 0 ? `<iframe src="https://www.youtube.com/embed/${encodeURIComponent(item.youtubeKey)}?autoplay=1&rel=0&playsinline=1" allowfullscreen allow="autoplay; fullscreen"></iframe>` : `<img src="${escHtml(item.backdropUrl)}" alt="" style="width:100%;height:100%;object-fit:cover" />`}
        </div>
        <div class="reel-hud">
          <div style="max-width:560px">
            <span class="rating-tag" style="margin-bottom:6px;display:inline-flex">★ ${escHtml(item.rating)} • ${escHtml(item.year)}</span>
            <h3 style="font-size:1.25rem;font-weight:800">${escHtml(item.title)}</h3>
            <p style="font-size:0.82rem;color:var(--text-soft);margin-top:4px;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden">${escHtml(item.overview)}</p>
          </div>
          <div style="display:flex;flex-direction:column;gap:8px;flex-shrink:0">
            <button type="button" class="btn btn-primary btn-sm" data-reel-play="${escHtml(item.id)}" data-reel-type="${item.mediaType}">▶ ${escHtml(t("common_play"))}</button>
            <button type="button" class="btn btn-glass btn-sm" data-reel-party="${idx}">🎉 ${escHtml(t("common_watch_party"))}</button>
            <button type="button" class="btn btn-glass btn-sm" data-reel-save="${idx}">${isFavorite(item.id) ? "✓" : "+"} ${escHtml(t("common_save"))}</button>
            <button type="button" class="btn btn-glass btn-sm" data-reel-share="${idx}">↗ ${escHtml(t("common_share"))}</button>
          </div>
        </div>
      </div>`).join("");

    // Instant TikTok-like snap playback on scroll via IntersectionObserver!
    const io = new IntersectionObserver((entries) => {
      entries.forEach((en) => {
        const slide = en.target;
        const wrap = slide.querySelector(".reel-frame-wrap");
        const key = slide.getAttribute("data-yt");
        const idx = Number(slide.getAttribute("data-reel-idx"));
        if (en.isIntersecting) {
          if (!wrap.querySelector("iframe")) {
            wrap.innerHTML = `<iframe src="https://www.youtube.com/embed/${encodeURIComponent(key)}?autoplay=1&rel=0&playsinline=1" allowfullscreen allow="autoplay; fullscreen"></iframe>`;
          }
        } else {
          if (wrap.querySelector("iframe")) {
            wrap.innerHTML = `<img src="${escHtml(enriched[idx].backdropUrl)}" alt="" style="width:100%;height:100%;object-fit:cover" />`;
          }
        }
      });
    }, { root: feed, threshold: 0.72 });
    feed.querySelectorAll(".reel-slide").forEach((s) => io.observe(s));

    overlay.querySelector("#btnReelAspect").onclick = (e) => {
      aspectPortrait = !aspectPortrait;
      e.currentTarget.textContent = aspectPortrait ? "9:16" : "16:9";
      feed.querySelectorAll(".reel-frame-wrap").forEach((w) => w.classList.toggle("portrait", aspectPortrait));
    };
    feed.querySelectorAll("[data-reel-play]").forEach((b) => {
      b.onclick = () => { close(); window.ReyzoApp.openDetail(b.getAttribute("data-reel-play"), b.getAttribute("data-reel-type") === "tv", { autoPlay: true }); };
    });
    feed.querySelectorAll("[data-reel-party]").forEach((b) => {
      b.onclick = () => { const it = enriched[Number(b.getAttribute("data-reel-party"))]; close(); window.ReyzoApp.startWatchPartyWithVod(it); };
    });
    feed.querySelectorAll("[data-reel-save]").forEach((b) => {
      b.onclick = () => { const it = enriched[Number(b.getAttribute("data-reel-save"))]; const added = toggleFavorite(it); b.textContent = `${added ? "✓" : "+"} ${t("common_save")}`; };
    });
    feed.querySelectorAll("[data-reel-share]").forEach((b) => {
      b.onclick = () => {
        const it = enriched[Number(b.getAttribute("data-reel-share"))];
        const shareUrl = `${CONFIG.API_BASE}/reel/${it.mediaType}/${it.id}`;
        navigator.clipboard?.writeText(shareUrl).catch(() => {});
        if (navigator.share) navigator.share({ title: it.title, url: shareUrl }).catch(() => {});
        showToast(t("common_copied"), "success");
      };
    });
  } catch (_) {}
}

// ==================== 3. FRIENDS HUB MODAL ====================
export async function openFriendsModal() {
  if (State.isGuest || !State.user) {
    window.ReyzoApp.openAuthModal();
    return;
  }
  const { body, close } = openModal(`
    <div style="display:flex;flex-direction:column;gap:14px">
      <h2 style="font-size:1.25rem;font-weight:800">👥 ${escHtml(t("friends_title"))}</h2>
      <div style="display:flex;gap:8px">
        <input id="frSearchIn" class="input" placeholder="${escHtml(t("friends_search"))}" />
        <button id="frSearchBtn" type="button" class="btn btn-primary btn-sm" style="height:44px">${escHtml(tr("بحث", "Chercher", "Search"))}</button>
      </div>
      <div id="frSearchResults"></div>
      <div id="frRequestsHost"></div>
      <div id="frListHost"><p style="color:var(--text-muted);text-align:center;padding:24px">${escHtml(t("common_loading"))}</p></div>
    </div>`, { size: "medium" });

  const loadFriends = async () => {
    try {
      const res = await ReyzoApi.getFriendsList(State.user.username);
      State.friends = res.friends || [];
      const reqs = res.requests || [];

      const reqHost = body.querySelector("#frRequestsHost");
      reqHost.innerHTML = reqs.length === 0 ? "" : `
        <h3 style="font-size:0.9rem;font-weight:800;margin-bottom:8px">${escHtml(t("friends_requests"))} (${reqs.length})</h3>
        <div style="display:flex;flex-direction:column;gap:8px">
          ${reqs.map((r) => `
            <div class="channel-row">
              <div class="channel-row-meta">
                <div class="channel-row-name">${escHtml(r.fromDisplayName || r.fromUsername)} ${verifiedBadgeHtml(!!r.isVerified, r.verifiedBadge, "vbadge-sm")}</div>
                <div class="channel-row-cat">@${escHtml(r.fromUsername)}</div>
              </div>
              <div style="display:flex;gap:6px">
                <button type="button" class="btn btn-emerald btn-xs" data-acc="${escHtml(r.fromUsername)}">✓</button>
                <button type="button" class="btn btn-danger-outline btn-xs" data-dec="${escHtml(r.fromUsername)}">✕</button>
              </div>
            </div>`).join("")}
        </div>`;
      reqHost.querySelectorAll("[data-acc]").forEach((b) => {
        b.onclick = async () => { await ReyzoApi.respondFriendRequest(State.user.username, b.getAttribute("data-acc"), true); showToast("✓", "success"); loadFriends(); };
      });
      reqHost.querySelectorAll("[data-dec]").forEach((b) => {
        b.onclick = async () => { await ReyzoApi.respondFriendRequest(State.user.username, b.getAttribute("data-dec"), false); loadFriends(); };
      });

      const listHost = body.querySelector("#frListHost");
      listHost.innerHTML = `
        <h3 style="font-size:0.9rem;font-weight:800;margin-bottom:8px">${escHtml(t("friends_list"))} (${State.friends.length})</h3>
        ${State.friends.length === 0
          ? `<p style="color:var(--text-muted);text-align:center;padding:20px">${escHtml(tr("ابحث عن أصدقائك بـ @username لإضافتهم", "Recherchez vos amis par @pseudo", "Search friends by @username to add them"))}</p>`
          : `<div style="display:flex;flex-direction:column;gap:8px">
              ${State.friends.map((f) => `
                <div class="channel-row" data-open-prof="${escHtml(f.username)}">
                  <div class="friend-avatar-wrap ${f.isOnline ? "online" : ""}" style="width:42px;height:42px;flex-shrink:0">
                    <div class="friend-avatar-inner" style="font-size:0.9rem">${f.avatarBase64 ? `<img src="data:image/jpeg;base64,${f.avatarBase64}" alt="" />` : escHtml((f.displayName || f.username).slice(0, 1).toUpperCase())}</div>
                  </div>
                  <div class="channel-row-meta">
                    <div class="channel-row-name">${escHtml(f.displayName || f.username)} ${verifiedBadgeHtml(!!f.isVerified, f.verifiedBadge, "vbadge-sm")}</div>
                    <div class="channel-row-cat">@${escHtml(f.username)} • ${f.isOnline ? "● Online" : "Offline"}</div>
                  </div>
                  <button type="button" class="btn btn-danger-outline btn-xs" data-rm-fr="${escHtml(f.username)}">✕</button>
                </div>`).join("")}
            </div>`}`;

      listHost.querySelectorAll("[data-open-prof]").forEach((row) => {
        row.onclick = (e) => { if (e.target.closest("[data-rm-fr]")) return; close(); openPublicProfileModal(row.getAttribute("data-open-prof")); };
      });
      listHost.querySelectorAll("[data-rm-fr]").forEach((b) => {
        b.onclick = async (e) => { e.stopPropagation(); await ReyzoApi.removeFriend(State.user.username, b.getAttribute("data-rm-fr")); loadFriends(); };
      });
    } catch (_) {}
  };

  const runUserSearch = async () => {
    const q = body.querySelector("#frSearchIn").value.trim().replace(/^@+/, "");
    const resBox = body.querySelector("#frSearchResults");
    if (q.length < 2) { resBox.innerHTML = ""; return; }
    try {
      const r = await ReyzoApi.searchUsers(q, State.user.username);
      const users = r.users || [];
      resBox.innerHTML = users.length === 0
        ? `<p style="font-size:0.82rem;color:var(--text-muted)">${escHtml(tr("لم يتم العثور على مستخدم", "Aucun utilisateur trouvé", "No user found"))}</p>`
        : `<div style="display:flex;flex-direction:column;gap:6px">
            ${users.map((u) => `
              <div class="channel-row">
                <div class="channel-row-meta">
                  <div class="channel-row-name">${escHtml(u.displayName || u.fullName || u.username)} ${verifiedBadgeHtml(!!(u.isVerified || u.is_verified), u.verifiedBadge || u.verified_badge, "vbadge-sm")}</div>
                  <div class="channel-row-cat">@${escHtml(u.username)}</div>
                </div>
                <button type="button" class="btn btn-primary btn-xs" data-add-u="${escHtml(u.username)}">+ ${escHtml(t("friends_add"))}</button>
              </div>`).join("")}
          </div>`;
      resBox.querySelectorAll("[data-add-u]").forEach((b) => {
        b.onclick = async () => {
          await ReyzoApi.sendFriendRequest(State.user.username, State.user.fullName || State.user.username, b.getAttribute("data-add-u")).catch(() => {});
          b.disabled = true;
          b.textContent = "✓";
          showToast(tr("تم إرسال طلب الصداقة ✓", "Demande envoyée ✓", "Friend request sent ✓"), "success");
        };
      });
    } catch (_) {}
  };

  body.querySelector("#frSearchBtn").onclick = runUserSearch;
  body.querySelector("#frSearchIn").addEventListener("keydown", (e) => { if (e.key === "Enter") runUserSearch(); });
  loadFriends();
}

// ==================== 4. PUBLIC CINEMATIC PROFILE + TOP 3 EDITOR ====================
export async function openPublicProfileModal(username) {
  const { body, close } = openModal(`<div style="padding:40px;text-align:center;color:var(--text-muted)">${escHtml(t("common_loading"))}</div>`, { size: "narrow" });
  try {
    const res = await ReyzoApi.getPublicProfile(username);
    const p = res.profile;
    if (!p) throw new Error("Not found");
    const auraColor = p.isVerified
      ? (p.verifiedBadge === "staff" ? "#E50914" : (p.verifiedBadge === "gold" ? "#F59E0B" : "#1D9BF0"))
      : (p.isOnline ? "#10B981" : "#475569");
    const topPicks = Array.isArray(p.topPicks) ? p.topPicks : [];
    const nw = p.nowWatching;

    body.innerHTML = `
      <div style="display:flex;flex-direction:column;align-items:center;text-align:center;gap:10px">
        <div class="profile-avatar-big" style="border-color:${auraColor};cursor:default">
          ${p.avatarBase64 ? `<img src="data:image/jpeg;base64,${p.avatarBase64}" alt="" />` : escHtml((p.displayName || p.username).slice(0, 1).toUpperCase())}
        </div>
        <h2 style="font-size:1.3rem;font-weight:800;display:flex;align-items:center;gap:6px">
          ${escHtml(p.displayName)} ${verifiedBadgeHtml(!!p.isVerified, p.verifiedBadge)}
        </h2>
        <div style="font-size:0.82rem;color:${p.isOnline ? "#6ee7b7" : "var(--text-muted)"}">@${escHtml(p.username)} • ${p.isOnline ? tr("متصل الآن", "En ligne", "Online") : tr("غير متصل", "Hors ligne", "Offline")}</div>
        ${verifiedPillHtml(!!p.isVerified, p.verifiedBadge)}

        <div class="stats-strip">
          <div class="stat-tile"><div class="stat-num">${Number(p.cineStats?.hoursWatched || 0)}h</div><div class="stat-lbl">${escHtml(tr("ساعات", "Heures", "Hours"))}</div></div>
          <div class="stat-tile"><div class="stat-num">${Number(p.predictionPoints || 0)}</div><div class="stat-lbl">⚽ ${escHtml(tr("نقاط", "Points", "Pts"))}</div></div>
          <div class="stat-tile"><div class="stat-num">${Number(p.friendsCount || 0)}</div><div class="stat-lbl">${escHtml(t("profile_friends"))}</div></div>
        </div>

        ${nw && nw.title ? `
          <div style="width:100%;padding:12px 14px;border-radius:14px;background:var(--emerald-soft);border:1px solid rgba(16,185,129,0.4);text-align:start;display:flex;justify-content:space-between;align-items:center;gap:10px">
            <div>
              <div style="font-size:0.72rem;font-weight:800;color:#6ee7b7">● ${escHtml(tr("يشاهد الآن", "Regarde actuellement", "Now Watching"))}</div>
              <div style="font-weight:800;font-size:0.9rem;margin-top:2px">${escHtml(nw.title)}</div>
            </div>
            ${nw.roomCode ? `<button type="button" id="ppJoinRoom" class="btn btn-primary btn-xs">${escHtml(t("common_join"))} ▶</button>` : ""}
          </div>` : ""}

        ${topPicks.length > 0 ? `
          <div style="width:100%;text-align:start;margin-top:4px">
            <h3 style="font-size:0.88rem;font-weight:800;margin-bottom:8px">⭐ ${escHtml(tr("أفضل 3 أفلام مفضلة", "Top 3 Films Préférés", "Top 3 Favorite Picks"))}</h3>
            <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px">
              ${topPicks.slice(0, 3).map((m) => `
                <div style="cursor:pointer;border-radius:10px;overflow:hidden;border:1px solid var(--border)" data-pp-mv="${escHtml(m.id)}" data-pp-tv="${m.isSeries ? "1" : "0"}">
                  <img src="${escHtml(m.poster || "https://reyzo-api.reyzo-app.workers.dev/assets/reyzo-logo.png")}" alt="" style="width:100%;aspect-ratio:2/3;object-fit:cover" />
                  <div style="padding:5px;font-size:0.7rem;font-weight:700;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${escHtml(m.title)}</div>
                </div>`).join("")}
            </div>
          </div>` : ""}
      </div>`;

    body.querySelector("#ppJoinRoom")?.addEventListener("click", () => { close(); window.ReyzoApp.joinRoomCode(nw.roomCode); });
    body.querySelectorAll("[data-pp-mv]").forEach((el) => {
      el.onclick = () => { close(); window.ReyzoApp.openDetail(el.getAttribute("data-pp-mv"), el.getAttribute("data-pp-tv") === "1"); };
    });
  } catch (_) {
    body.innerHTML = `<p style="text-align:center;padding:30px;color:var(--text-muted)">${escHtml(tr("تعذّر تحميل الملف", "Impossible de charger ce profil", "Could not load profile"))}</p>`;
  }
}

export function openTopPicksEditorModal() {
  const candidates = [...State.favorites, ...State.history].filter((v, idx, arr) => arr.findIndex((x) => String(x.id) === String(v.id)) === idx);
  if (candidates.length === 0) {
    showToast(tr("أضف أفلاماً إلى قائمتي أولاً لتختار أفضل 3", "Ajoutez d'abord des favoris pour choisir votre Top 3", "Add favorites first to choose your Top 3"), "error");
    return;
  }
  const selected = new Set((State.topPicks || []).map((x) => String(x.id)));
  const { body, close } = openModal(`
    <h2 style="font-size:1.2rem;font-weight:800;margin-bottom:6px">⭐ ${escHtml(tr("اختر أفضل 3 أفلام بملفك العام", "Choisissez votre Top 3", "Choose Your Top 3 Picks"))}</h2>
    <p style="font-size:0.8rem;color:var(--text-muted);margin-bottom:12px">${escHtml(tr("ستظهر في ملفك السينمائي العام وبطاقة Story 9:16", "Affichés sur votre profil public et Story 9:16", "Displayed on your Public Profile & 9:16 Story Card"))}</p>
    <div id="tpGrid" style="max-height:360px;overflow-y:auto;display:flex;flex-direction:column;gap:8px;margin-bottom:14px"></div>
    <button id="tpSave" type="button" class="btn btn-primary btn-block">${escHtml(t("common_save"))}</button>`, { size: "narrow" });

  const renderGrid = () => {
    const host = body.querySelector("#tpGrid");
    host.innerHTML = candidates.slice(0, 25).map((m) => {
      const isSel = selected.has(String(m.id));
      return `
        <button type="button" class="channel-row ${isSel ? "active" : ""}" data-tp-id="${escHtml(m.id)}">
          <img src="${escHtml(m.posterUrl || "")}" alt="" style="width:38px;height:52px;border-radius:7px;object-fit:cover" />
          <div class="channel-row-meta"><div class="channel-row-name">${escHtml(m.title)}</div></div>
          <strong>${isSel ? "✓" : "+"}</strong>
        </button>`;
    }).join("");
    host.querySelectorAll("[data-tp-id]").forEach((b) => {
      b.onclick = () => {
        const id = b.getAttribute("data-tp-id");
        if (selected.has(id)) selected.delete(id);
        else if (selected.size < 3) selected.add(id);
        else showToast(tr("الحد الأقصى 3 أفلام", "Maximum 3 titres", "Max 3 picks"));
        renderGrid();
      };
    });
  };
  renderGrid();

  body.querySelector("#tpSave").onclick = async () => {
    const picks = candidates.filter((c) => selected.has(String(c.id))).slice(0, 3).map((c) => ({
      id: String(c.id),
      title: c.title,
      poster: c.posterUrl || "",
      isSeries: !!c.isSeries,
      rating: c.rating || ""
    }));
    State.topPicks = picks;
    localStorage.setItem("reyzo_web_top_picks", JSON.stringify(picks));
    if (!State.isGuest) {
      await ReyzoApi.updatePresenceShowcase({ topPicks: picks }).catch(() => {});
    }
    showToast(tr("تم حفظ أفضل 3 أفلام ✓", "Top 3 enregistré ✓", "Top 3 saved ✓"), "success");
    close();
  };
}

// ==================== 5. NOTIFICATIONS CENTER MODAL ====================
export function openNotificationsModal() {
  const list = State.notifications || [];
  const { body } = openModal(`
    <h2 style="font-size:1.2rem;font-weight:800;margin-bottom:14px">🔔 ${escHtml(t("notifs_title"))}</h2>
    ${list.length === 0
      ? `<p style="text-align:center;padding:34px;color:var(--text-muted)">${escHtml(t("notifs_empty"))}</p>`
      : `<div style="display:flex;flex-direction:column;gap:10px">
          ${list.map((n) => `
            <div class="match-card">
              <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px">
                <strong>${escHtml(n.title || "REYZO")}</strong>
                <button type="button" class="btn btn-glass btn-xs" data-read-notif="${escHtml(n.id)}">✓</button>
              </div>
              <p style="font-size:0.84rem;color:var(--text-soft);line-height:1.5">${escHtml(n.body || "")}</p>
            </div>`).join("")}
        </div>`}`, { size: "narrow" });

  body.querySelectorAll("[data-read-notif]").forEach((b) => {
    b.onclick = async () => {
      const id = b.getAttribute("data-read-notif");
      await ReyzoApi.markNotificationRead(id, State.user?.username || "", getWebDeviceId()).catch(() => {});
      b.closest(".match-card")?.remove();
      performHeartbeat();
    };
  });
}
