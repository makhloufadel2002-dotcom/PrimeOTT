/**
 * REYZO TV WEB — Live TV IPTV (HLS.js + Stream Proxy + Multi-Quality + Instant Sync)
 * & Live Match Center (Goal Alerts + Score Predictions + Weekly Top Predictors Leaderboard)
 */
import { proxyStreamUrl } from "./config.js";
import { ReyzoApi } from "./api.js";
import { State, toggleFavoriteChannel, showToast, openModal, onState } from "./state.js";
import { escHtml, t, tr, verifiedBadgeHtml } from "./i18n.js";

let liveHls = null;
let selectedCategoryId = "ALL";
let channelQuery = "";
let activeChannel = null;
let activeSourceIdx = 0;
let activeQualityIdx = 0;
const lastKnownScores = new Map();

export async function loadLiveCatalog(force = false) {
  if (!force && State.liveChannels.length > 0) return;
  try {
    const res = await ReyzoApi.getCatalog();
    State.catalogVersion = String(res.catalog_version || "1");
    State.liveCategories = Array.isArray(res.categories) ? res.categories : [];
    State.liveChannels = Array.isArray(res.channels) ? res.channels : [];
  } catch (_) {}
}

export async function renderLiveTv() {
  const view = document.getElementById("view-livetv");
  if (!view) return;
  await loadLiveCatalog();

  view.innerHTML = `
    <div class="container page-pad">
      <div class="section-head" style="flex-wrap:wrap;gap:8px;margin-bottom:12px">
        <h1 class="section-title" style="font-size:1.25rem">
          <span class="live-dot">LIVE</span> ${escHtml(t("livetv_title"))}
        </h1>
        <div style="display:flex;gap:6px;align-items:center">
          <button id="btnLiveOpenMatches" type="button" class="btn btn-emerald btn-sm">${escHtml(t("livetv_matches_btn"))}</button>
          <button id="btnLiveRefreshCatalog" type="button" class="btn btn-glass btn-sm" style="padding:0 11px" title="${escHtml(tr("تحديث", "Actualiser", "Refresh"))}" aria-label="${escHtml(tr("تحديث", "Actualiser", "Refresh"))}">↻</button>
        </div>
      </div>

      <div class="livetv-layout">
        <!-- Left: HLS Live Player Stage -->
        <div class="player-stage">
          <div class="video-aspect" id="liveVideoHost">
            <video id="liveVideoEl" controls playsinline class="hidden"></video>
            <div id="livePlaceholder" class="player-placeholder">
              <div style="font-size:2.4rem">📺</div>
              <p>${escHtml(t("livetv_pick_channel"))}</p>
            </div>
          </div>
          <div class="player-controls-bar">
            <div style="min-width:0">
              <div id="liveActiveTitle" style="font-weight:800;font-size:1rem">${escHtml(activeChannel ? activeChannel.name : t("livetv_title"))}</div>
              <div id="liveActiveSub" style="font-size:0.78rem;color:var(--text-muted)">${escHtml(activeChannel ? (activeChannel.category_name || "IPTV") : `${State.liveChannels.length} ${t("livetv_channels")}`)}</div>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center">
              <div id="liveQualityBar" style="display:flex;gap:6px;flex-wrap:wrap"></div>
              <button id="btnLiveWatchParty" type="button" class="btn btn-primary btn-sm hidden">🎉 ${escHtml(t("common_watch_party"))}</button>
            </div>
          </div>
        </div>

        <!-- Right: Category Filter + Search + Channels List -->
        <aside class="channel-list-panel">
          <input id="liveSearchInput" type="search" class="input" value="${escHtml(channelQuery)}" placeholder="${escHtml(t("livetv_search_hint"))}" />
          <div id="liveCatPills" class="cat-pills"></div>
          <div id="liveChannelsScroll" class="channels-scroll"></div>
        </aside>
      </div>
    </div>`;

  view.querySelector("#btnLiveOpenMatches")?.addEventListener("click", openMatchCenterModal);
  view.querySelector("#btnLiveRefreshCatalog")?.addEventListener("click", async () => {
    await loadLiveCatalog(true);
    renderLiveCatsAndList();
    showToast(tr("تم تحديث قائمة القنوات ✓", "Liste des chaînes actualisée ✓", "Channels refreshed ✓"), "success");
  });
  view.querySelector("#liveSearchInput")?.addEventListener("input", (e) => {
    channelQuery = e.target.value.trim();
    renderLiveCatsAndList();
  });
  view.querySelector("#btnLiveWatchParty")?.addEventListener("click", () => {
    if (activeChannel) window.ReyzoApp.startWatchPartyWithChannel(activeChannel, getActiveChannelStreamUrl());
  });

  renderLiveCatsAndList();
  if (activeChannel) playLiveChannel(activeChannel);
}

function getFlattenedVariants(ch) {
  const out = [];
  (ch.sources || []).forEach((s, si) => {
    if (Array.isArray(s.qualities) && s.qualities.length > 0) {
      s.qualities.forEach((q, qi) => {
        if (q.url) out.push({ label: `${s.label || `S${si + 1}`} • ${q.label || "HD"}`, url: q.url, si, qi });
      });
    } else if (s.url) {
      out.push({ label: s.label || `Server ${si + 1}`, url: s.url, si, qi: 0 });
    }
  });
  return out;
}

function getActiveChannelStreamUrl() {
  if (!activeChannel) return "";
  const vars = getFlattenedVariants(activeChannel);
  return (vars[activeQualityIdx] || vars[0] || {}).url || "";
}

function renderLiveCatsAndList() {
  const pillsHost = document.getElementById("liveCatPills");
  const listHost = document.getElementById("liveChannelsScroll");
  if (!pillsHost || !listHost) return;

  const cats = [
    { id: "ALL", name: t("common_all") },
    { id: "FAV", name: `★ ${t("profile_favorites")}` },
    ...State.liveCategories
  ];
  pillsHost.innerHTML = cats.map((c) => `
    <button type="button" class="chip ${String(selectedCategoryId) === String(c.id) ? "active" : ""}" data-cat-id="${escHtml(c.id)}">${escHtml(c.name)}</button>`).join("");
  pillsHost.querySelectorAll("[data-cat-id]").forEach((b) => {
    b.addEventListener("click", () => {
      selectedCategoryId = b.getAttribute("data-cat-id");
      renderLiveCatsAndList();
    });
  });

  const q = channelQuery.toLowerCase();
  const filtered = State.liveChannels.filter((ch) => {
    if (selectedCategoryId === "FAV" && !State.favoriteChannels.has(String(ch.id))) return false;
    if (selectedCategoryId !== "ALL" && selectedCategoryId !== "FAV" && String(ch.category_id) !== String(selectedCategoryId)) return false;
    if (q && !ch.name.toLowerCase().includes(q) && !(ch.category_name || "").toLowerCase().includes(q)) return false;
    return true;
  });

  if (filtered.length === 0) {
    listHost.innerHTML = `<div style="text-align:center;padding:30px;color:var(--text-muted)">${escHtml(tr("لا توجد قنوات مطابقة", "Aucune chaîne trouvée", "No matching channels"))}</div>`;
    return;
  }

  listHost.innerHTML = filtered.map((ch) => {
    const isAct = activeChannel && String(activeChannel.id) === String(ch.id);
    const isFav = State.favoriteChannels.has(String(ch.id));
    return `
      <div class="channel-row ${isAct ? "active" : ""}" data-ch-id="${escHtml(ch.id)}">
        <img class="channel-logo" src="${escHtml(ch.logo_url || "https://reyzo-api.reyzo-app.workers.dev/assets/reyzo-logo.png")}" onerror="this.onerror=null;this.src='https://reyzo-api.reyzo-app.workers.dev/assets/reyzo-logo.png'" alt="" loading="lazy" />
        <div class="channel-row-meta">
          <div class="channel-row-name">${escHtml(ch.name)}</div>
          <div class="channel-row-cat">${escHtml(ch.category_name || "IPTV")} • ${getFlattenedVariants(ch).length} ${tr("مصدر", "sources", "sources")}</div>
        </div>
        <button type="button" class="btn btn-xs btn-glass" data-fav-ch="${escHtml(ch.id)}" style="color:${isFav ? "#F59E0B" : "#64748B"}">${isFav ? "★" : "☆"}</button>
      </div>`;
  }).join("");

  listHost.querySelectorAll("[data-ch-id]").forEach((row) => {
    row.addEventListener("click", (e) => {
      if (e.target.closest("[data-fav-ch]")) return;
      const ch = State.liveChannels.find((x) => String(x.id) === row.getAttribute("data-ch-id"));
      if (ch) {
        activeQualityIdx = 0;
        playLiveChannel(ch);
      }
    });
  });
  listHost.querySelectorAll("[data-fav-ch]").forEach((btn) => {
    btn.addEventListener("click", (e) => {
      e.stopPropagation();
      toggleFavoriteChannel(btn.getAttribute("data-fav-ch"));
      renderLiveCatsAndList();
    });
  });
}

export function playLiveChannel(ch, variantIdx = 0) {
  activeChannel = ch;
  const variants = getFlattenedVariants(ch);
  activeQualityIdx = Math.min(variantIdx, Math.max(0, variants.length - 1));
  const chosen = variants[activeQualityIdx];
  if (!chosen) return;

  const video = document.getElementById("liveVideoEl");
  const placeholder = document.getElementById("livePlaceholder");
  const titleEl = document.getElementById("liveActiveTitle");
  const subEl = document.getElementById("liveActiveSub");
  const qBar = document.getElementById("liveQualityBar");
  const wpBtn = document.getElementById("btnLiveWatchParty");

  if (placeholder) placeholder.classList.add("hidden");
  if (video) video.classList.remove("hidden");
  if (titleEl) titleEl.textContent = ch.name;
  if (subEl) subEl.textContent = `${ch.category_name || "Live TV"} • ${chosen.label}`;
  if (wpBtn) wpBtn.classList.remove("hidden");

  if (qBar) {
    qBar.innerHTML = variants.map((v, i) => `
      <button type="button" class="chip ${i === activeQualityIdx ? "active" : ""}" style="height:28px;font-size:0.74rem;padding:0 10px" data-live-var="${i}">${escHtml(v.label)}</button>`).join("");
    qBar.querySelectorAll("[data-live-var]").forEach((b) => {
      b.addEventListener("click", () => playLiveChannel(ch, Number(b.getAttribute("data-live-var"))));
    });
  }

  if (liveHls) {
    try { liveHls.destroy(); } catch (_) {}
    liveHls = null;
  }

  const streamUrl = proxyStreamUrl(chosen.url);
  if (video) {
    if (window.Hls && window.Hls.isSupported()) {
      liveHls = new window.Hls({ enableWorker: true, lowLatencyMode: true });
      liveHls.loadSource(streamUrl);
      liveHls.attachMedia(video);
      liveHls.on(window.Hls.Events.MANIFEST_PARSED, () => video.play().catch(() => {}));
      liveHls.on(window.Hls.Events.ERROR, (_, data) => {
        if (data.fatal && activeQualityIdx + 1 < variants.length) {
          playLiveChannel(ch, activeQualityIdx + 1);
        }
      });
    } else if (video.canPlayType("application/vnd.apple.mpegurl")) {
      video.src = streamUrl;
      video.play().catch(() => {});
    } else {
      video.src = streamUrl;
      video.play().catch(() => {});
    }
  }

  // Update active highlight in list
  document.querySelectorAll("#liveChannelsScroll .channel-row").forEach((el) => {
    el.classList.toggle("active", el.getAttribute("data-ch-id") === String(ch.id));
  });

  // Update Rich Presence ("Now Watching")
  if (State.user && !State.isGuest) {
    ReyzoApi.updatePresenceShowcase({
      nowWatching: { title: ch.name, type: "live", id: String(ch.id), poster: ch.logo_url || "", roomCode: "" }
    }).catch(() => {});
  }
}

export function stopLivePlayer() {
  if (liveHls) {
    try { liveHls.destroy(); } catch (_) {}
    liveHls = null;
  }
  const v = document.getElementById("liveVideoEl");
  if (v) { v.pause(); v.removeAttribute("src"); }
}

// ==================== LIVE MATCH CENTER + GOAL ALERTS + PREDICTIONS + LEADERBOARD ====================
export async function openMatchCenterModal() {
  const { body, close } = openModal(`
    <div style="display:flex;flex-direction:column;gap:14px">
      <div style="display:flex;align-items:center;justify-content:space-between;flex-wrap:wrap;gap:10px">
        <div>
          <h2 style="font-size:1.3rem;font-weight:800">⚽ ${escHtml(t("matches_title"))}</h2>
          <p style="font-size:0.8rem;color:var(--text-muted)">${escHtml(tr("توقع النتائج واجمع النقاط في لوحة المتصدرين الأسبوعية", "Pronostiquez les scores et grimpez dans le classement", "Predict live match scores & climb the weekly leaderboard"))}</p>
        </div>
        <div style="display:flex;gap:8px">
          <button id="btnOpenLeaderboard" type="button" class="btn btn-sm" style="background:var(--gold-soft);color:#fcd34d;border:1px solid rgba(245,158,11,0.4)">${escHtml(t("matches_leaderboard"))}</button>
          <button id="btnRefreshMatches" type="button" class="btn btn-glass btn-sm">↻</button>
        </div>
      </div>

      <div id="goalAlertStrip" class="hidden" style="padding:12px 16px;border-radius:14px;background:var(--emerald-soft);border:1px solid rgba(16,185,129,0.45);color:#6ee7b7;font-weight:800"></div>

      <div id="matchFilterChips" style="display:flex;gap:6px;flex-wrap:wrap">
        <button type="button" class="chip active" data-mf="all">${escHtml(t("common_all"))}</button>
        <button type="button" class="chip" data-mf="in">● ${escHtml(t("matches_live"))}</button>
        <button type="button" class="chip" data-mf="pre">${escHtml(t("matches_upcoming"))}</button>
        <button type="button" class="chip" data-mf="post">${escHtml(t("matches_finished"))}</button>
      </div>

      <div id="matchesListHost" style="display:flex;flex-direction:column;gap:10px;min-height:240px">
        <div style="text-align:center;padding:40px;color:var(--text-muted)">${escHtml(t("common_loading"))}</div>
      </div>
    </div>`, { size: "medium" });

  let filter = "all";
  let matches = [];
  let predSnap = { myPredictions: {}, community: {}, leaderboard: [] };

  const loadData = async () => {
    const listHost = body.querySelector("#matchesListHost");
    listHost.innerHTML = `<div style="text-align:center;padding:40px;color:var(--text-muted)">${escHtml(t("common_loading"))}</div>`;
    try {
      const feed = await ReyzoApi.getMatchesFeed();
      matches = feed.matches || [];

      // Live Goal Detection!
      const goalStrip = body.querySelector("#goalAlertStrip");
      matches.filter((m) => m.state === "in").forEach((m) => {
        const h = parseInt(m.homeScore, 10) || 0;
        const a = parseInt(m.awayScore, 10) || 0;
        const prev = lastKnownScores.get(m.id);
        if (prev && (h > prev.h || a > prev.a)) {
          goalStrip.textContent = `⚽ GOAL!! ${m.homeTeam} ${h} - ${a} ${m.awayTeam} (${m.clock || "LIVE"})`;
          goalStrip.classList.remove("hidden");
        }
        lastKnownScores.set(m.id, { h, a });
      });

      // Auto-resolve finished matches for scoring!
      const finished = matches.filter((m) => m.state === "post").slice(0, 12).map((m) => ({
        matchId: m.id,
        actualHome: parseInt(m.homeScore, 10) || 0,
        actualAway: parseInt(m.awayScore, 10) || 0
      }));
      if (finished.length > 0) ReyzoApi.resolveFinishedMatches(finished).catch(() => {});

      predSnap = await ReyzoApi.getMatchPredictions(matches.map((m) => m.id).slice(0, 35)).catch(() => predSnap);
      renderList();
    } catch (_) {
      listHost.innerHTML = `<div style="text-align:center;padding:30px;color:var(--text-muted)">${escHtml(tr("تعذّر تحميل المباريات حالياً", "Impossible de charger les matchs", "Could not load matches"))}</div>`;
    }
  };

  const renderList = () => {
    const listHost = body.querySelector("#matchesListHost");
    const filtered = filter === "all" ? matches : matches.filter((m) => m.state === filter);
    if (filtered.length === 0) {
      listHost.innerHTML = `<div style="text-align:center;padding:34px;color:var(--text-muted)">${escHtml(tr("لا توجد مباريات في هذا التصنيف اليوم", "Aucun match dans cette catégorie aujourd'hui", "No matches in this category today"))}</div>`;
      return;
    }

    listHost.innerHTML = filtered.slice(0, 35).map((m) => {
      const localTime = m.date ? new Date(m.date).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" }) : "";
      const statusBadge = m.state === "in"
        ? `<span class="live-dot">LIVE ${escHtml(m.clock || "")}</span>`
        : `<span style="font-size:0.74rem;color:var(--text-muted)">${escHtml(m.state === "post" ? (m.detail || "FT") : localTime)}</span>`;
      const myP = predSnap.myPredictions?.[m.id];
      const comm = predSnap.community?.[m.id];
      const commHtml = comm && comm.total > 0
        ? `<span style="font-size:0.72rem;color:var(--text-muted)">${escHtml(m.homeTeam)} ${comm.homePct}% • ${tr("تعادل", "Nul", "Draw")} ${comm.drawPct}% • ${escHtml(m.awayTeam)} ${comm.awayPct}%</span>`
        : "";
      const predBtnText = myP
        ? `${t("matches_your_pred")}: ${myP.predHome} - ${myP.predAway}${myP.status === "SCORED" ? ` (+${myP.pointsAwarded})` : ""}`
        : `🎯 ${t("matches_predict")}`;

      return `
        <div class="match-card">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:8px">
            <span style="font-size:0.76rem;font-weight:700;color:#7dd3fc">${escHtml(m.league)}</span>
            ${statusBadge}
          </div>
          <div class="match-teams-row">
            <div class="match-team">
              ${m.homeLogo ? `<img src="${escHtml(m.homeLogo)}" alt="" />` : ""}
              <strong style="font-size:0.9rem">${escHtml(m.homeTeam)}</strong>
            </div>
            <div class="match-score-box">${m.state === "pre" ? "VS" : `${escHtml(m.homeScore)} - ${escHtml(m.awayScore)}`}</div>
            <div class="match-team away">
              <strong style="font-size:0.9rem">${escHtml(m.awayTeam)}</strong>
              ${m.awayLogo ? `<img src="${escHtml(m.awayLogo)}" alt="" />` : ""}
            </div>
          </div>
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;border-top:1px solid rgba(255,255,255,0.05);padding-top:8px">
            <div style="display:flex;flex-direction:column;gap:2px">
              ${m.broadcasts?.length ? `<span style="font-size:0.73rem;color:#fcd34d">📡 ${escHtml(m.broadcasts.join(" • "))}</span>` : ""}
              ${commHtml}
            </div>
            <div style="display:flex;gap:6px">
              ${m.state !== "post" ? `<button type="button" class="btn btn-xs ${myP ? "btn-emerald" : "btn-glass"}" data-predict-match="${escHtml(m.id)}">${escHtml(predBtnText)}</button>` : (myP ? `<span class="chip" style="height:28px;font-size:0.74rem">${escHtml(predBtnText)}</span>` : "")}
              <button type="button" class="btn btn-xs btn-primary" data-watch-match="${escHtml(m.homeTeam)}">▶ ${escHtml(t("nav_livetv"))}</button>
            </div>
          </div>
        </div>`;
    }).join("");

    listHost.querySelectorAll("[data-predict-match]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const m = matches.find((x) => x.id === btn.getAttribute("data-predict-match"));
        if (m) openPredictScoreDialog(m, predSnap.myPredictions?.[m.id], loadData);
      });
    });
    listHost.querySelectorAll("[data-watch-match]").forEach((btn) => {
      btn.addEventListener("click", () => {
        close();
        window.ReyzoApp.switchTab("livetv");
      });
    });
  };

  body.querySelectorAll("[data-mf]").forEach((c) => {
    c.addEventListener("click", () => {
      filter = c.getAttribute("data-mf");
      body.querySelectorAll("[data-mf]").forEach((x) => x.classList.toggle("active", x === c));
      renderList();
    });
  });
  body.querySelector("#btnRefreshMatches")?.addEventListener("click", loadData);
  body.querySelector("#btnOpenLeaderboard")?.addEventListener("click", () => openLeaderboardModal(predSnap.leaderboard || []));
  loadData();
}

function openPredictScoreDialog(match, existing, onSaved) {
  if (State.isGuest) {
    showToast(tr("سجّل دخولك أولاً للمشاركة في التوقعات", "Connectez-vous pour pronostiquer", "Sign in to submit predictions"), "error");
    window.ReyzoApp.openAuthModal();
    return;
  }
  let h = existing?.predHome ?? 1;
  let a = existing?.predAway ?? 1;
  const { body, close } = openModal(`
    <h3 style="font-size:1.15rem;font-weight:800;margin-bottom:6px">🎯 ${escHtml(t("matches_predict"))}</h3>
    <p style="font-size:0.8rem;color:var(--text-muted);margin-bottom:16px">${escHtml(tr("النتيجة الدقيقة = 3 نقاط • الفائز الصحيح = 1 نقطة", "Score exact = 3 pts • Bon résultat = 1 pt", "Exact score = 3 pts • Correct outcome = 1 pt"))}</p>
    <div style="display:grid;grid-template-columns:1fr auto 1fr;gap:12px;align-items:center;text-align:center;margin-bottom:18px">
      <div>
        <div style="font-weight:700;margin-bottom:8px">${escHtml(match.homeTeam)}</div>
        <div style="display:flex;justify-content:center;align-items:center;gap:10px">
          <button type="button" class="btn btn-glass btn-xs" id="hDec">−</button>
          <strong id="hVal" style="font-size:1.5rem;min-width:26px">${h}</strong>
          <button type="button" class="btn btn-glass btn-xs" id="hInc">+</button>
        </div>
      </div>
      <span style="font-weight:800;color:var(--text-muted)">:</span>
      <div>
        <div style="font-weight:700;margin-bottom:8px">${escHtml(match.awayTeam)}</div>
        <div style="display:flex;justify-content:center;align-items:center;gap:10px">
          <button type="button" class="btn btn-glass btn-xs" id="aDec">−</button>
          <strong id="aVal" style="font-size:1.5rem;min-width:26px">${a}</strong>
          <button type="button" class="btn btn-glass btn-xs" id="aInc">+</button>
        </div>
      </div>
    </div>
    <button type="button" id="btnSubmitPred" class="btn btn-primary btn-block">${escHtml(t("common_save"))}</button>`, { size: "narrow" });

  const upd = () => { body.querySelector("#hVal").textContent = h; body.querySelector("#aVal").textContent = a; };
  body.querySelector("#hDec").onclick = () => { h = Math.max(0, h - 1); upd(); };
  body.querySelector("#hInc").onclick = () => { h = Math.min(15, h + 1); upd(); };
  body.querySelector("#aDec").onclick = () => { a = Math.max(0, a - 1); upd(); };
  body.querySelector("#aInc").onclick = () => { a = Math.min(15, a + 1); upd(); };
  body.querySelector("#btnSubmitPred").onclick = async () => {
    try {
      await ReyzoApi.submitMatchPrediction({
        matchId: match.id,
        homeTeam: match.homeTeam,
        awayTeam: match.awayTeam,
        predHome: h,
        predAway: a
      });
      showToast(tr("تم حفظ توقعك بنجاح ✓", "Pronostic enregistré ✓", "Prediction saved ✓"), "success");
      close();
      onSaved();
    } catch (err) {
      showToast(err.message, "error");
    }
  };
}

function openLeaderboardModal(leaders) {
  const { body, close } = openModal(`
    <h2 style="font-size:1.25rem;font-weight:800;margin-bottom:14px">🏆 ${escHtml(tr("أفضل المتوقعين هذا الأسبوع", "Top Pronostiqueurs", "Weekly Top Predictors"))}</h2>
    ${leaders.length === 0
      ? `<p style="text-align:center;padding:30px;color:var(--text-muted)">${escHtml(tr("كن أول من يتوقع المباريات ويتصدر القائمة!", "Soyez le premier à pronostiquer !", "Be the first to predict and top the leaderboard!"))}</p>`
      : `<div style="display:flex;flex-direction:column;gap:8px">
          ${leaders.map((u) => `
            <div class="channel-row" data-lb-user="${escHtml(u.username)}">
              <strong style="min-width:28px;text-align:center;color:${u.rank <= 3 ? "#F59E0B" : "#94A3B8"}">#${u.rank}</strong>
              <div class="channel-row-meta">
                <div class="channel-row-name">${escHtml(u.displayName)} ${verifiedBadgeHtml(u.isVerified, u.verifiedBadge, "vbadge-sm")}</div>
                <div class="channel-row-cat">@${escHtml(u.username)} • ${u.exactHits || 0} 🎯</div>
              </div>
              <span class="rating-tag">${u.points} pts</span>
            </div>`).join("")}
        </div>`}`, { size: "narrow" });

  body.querySelectorAll("[data-lb-user]").forEach((row) => {
    row.addEventListener("click", () => {
      close();
      window.ReyzoApp.openPublicProfile(row.getAttribute("data-lb-user"));
    });
  });
}

onState("catalogBumped", async () => {
  await loadLiveCatalog(true);
  if (State.activeTab === "livetv") renderLiveCatsAndList();
});
