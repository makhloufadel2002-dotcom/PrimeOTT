/**
 * REYZO TV WEB — Home, Streaming Platforms, My List, Search, Content Detail & Multi-Server VOD Player
 */
import { CONFIG, STREAMING_PLATFORMS, buildVodServers, proxyStreamUrl } from "./config.js";
import { ReyzoApi, tmdbGet, normalizeTmdbItem } from "./api.js";
import {
  State, isFavorite, toggleFavorite, recordWatchProgress,
  showToast, openModal, onState
} from "./state.js";
import { escHtml, getLang, t, tr } from "./i18n.js";

let heroItems = [];
let heroIdx = 0;
let heroTimer = null;
let activePlatformId = "";
let detailHlsInstance = null;

function isHiddenItem(id, isSeries) {
  const key = `${isSeries ? "tv" : "movie"}:${id}`;
  return State.hiddenTmdbSet.has(key);
}

function posterCardHtml(item) {
  const img = item.posterUrl || item.backdropUrl || "https://reyzo-api.reyzo-app.workers.dev/assets/reyzo-logo.png";
  return `
    <article class="poster-card" data-open-id="${escHtml(item.id)}" data-open-type="${item.isSeries ? "tv" : "movie"}">
      <div class="poster-img-wrap">
        <img src="${escHtml(img)}" alt="${escHtml(item.title)}" loading="lazy" />
        <span class="poster-rating">★ ${escHtml(item.rating || "7.5")}</span>
        <span class="poster-type">${item.isSeries ? escHtml(t("common_series")) : escHtml(t("common_movie"))}</span>
      </div>
      <div class="poster-meta">
        <div class="poster-title">${escHtml(item.title)}</div>
        <div class="poster-sub">${escHtml(item.year || "")}</div>
      </div>
    </article>`;
}

function bindPosterClicks(container) {
  container.querySelectorAll("[data-open-id]").forEach((card) => {
    card.addEventListener("click", () => {
      const id = card.getAttribute("data-open-id");
      const type = card.getAttribute("data-open-type") || "movie";
      openContentDetail(id, type === "tv");
    });
  });
}

// ==================== RENDER HOME VIEW ====================
export async function renderHome() {
  const view = document.getElementById("view-home");
  if (!view) return;
  view.innerHTML = `
    <div id="heroHost" class="hero-section">
      <div class="player-placeholder">
        <div class="skeleton" style="width:220px;height:24px"></div>
      </div>
    </div>
    <div class="container">
      <div id="continueWatchingHost"></div>
      <section class="section-block">
        <div class="section-head">
          <h2 class="section-title">${escHtml(t("home_platforms"))}</h2>
        </div>
        <div id="platformsRow" class="platforms-row"></div>
        <div id="platformResultsHost" style="margin-top:14px"></div>
      </section>
      <div id="homeRowsHost"></div>
    </div>`;

  // Load Admin VOD overrides (hidden titles + custom VIP streams)
  try {
    const ov = await ReyzoApi.getVodOverrides();
    State.hiddenTmdbSet.clear();
    (ov.hidden || []).forEach((h) => State.hiddenTmdbSet.add(`${h.media_type || "movie"}:${h.tmdb_id}`));
    State.vodOverridesMap.clear();
    (ov.overrides || []).forEach((o) => State.vodOverridesMap.set(`${o.media_type || "movie"}:${o.tmdb_id}`, o));
  } catch (_) {}

  renderContinueWatchingRow();
  renderPlatformsRow();

  // Fetch all cinematic rows in parallel
  const [trending, popMovies, topSeries, actionMovies, horrorMovies, animeList, arabicMovies] = await Promise.all([
    tmdbGet("/trending/all/day").then(r => (r.results || []).filter(x => x.media_type !== "person").map(x => normalizeTmdbItem(x))).catch(() => []),
    tmdbGet("/movie/popular").then(r => (r.results || []).map(x => normalizeTmdbItem(x, "movie"))).catch(() => []),
    tmdbGet("/tv/popular").then(r => (r.results || []).map(x => normalizeTmdbItem(x, "tv"))).catch(() => []),
    tmdbGet("/discover/movie", { with_genres: "28,53", sort_by: "popularity.desc" }).then(r => (r.results || []).map(x => normalizeTmdbItem(x, "movie"))).catch(() => []),
    tmdbGet("/discover/movie", { with_genres: "27,9648", sort_by: "popularity.desc" }).then(r => (r.results || []).map(x => normalizeTmdbItem(x, "movie"))).catch(() => []),
    tmdbGet("/discover/tv", { with_genres: "16", with_original_language: "ja", sort_by: "popularity.desc" }).then(r => (r.results || []).map(x => normalizeTmdbItem(x, "tv"))).catch(() => []),
    tmdbGet("/discover/movie", { with_original_language: "ar", sort_by: "popularity.desc" }).then(r => (r.results || []).map(x => normalizeTmdbItem(x, "movie"))).catch(() => [])
  ]);

  const filterVisible = (arr) => arr.filter((it) => it.posterUrl && !isHiddenItem(it.id, it.isSeries));

  heroItems = filterVisible(trending).filter((x) => x.backdropUrl).slice(0, 6);
  if (heroItems.length > 0) {
    heroIdx = 0;
    renderHeroSlide();
    if (heroTimer) clearInterval(heroTimer);
    heroTimer = setInterval(() => {
      if (State.activeTab === "home" && heroItems.length > 1) {
        heroIdx = (heroIdx + 1) % heroItems.length;
        renderHeroSlide();
      }
    }, 7500);
  }

  // Personalized AI-taste row based on user's favorites/history (if available)
  let personalRow = [];
  const seed = State.favorites[0] || State.history[0];
  if (seed && seed.id) {
    personalRow = await tmdbGet(`/${seed.isSeries ? "tv" : "movie"}/${seed.id}/recommendations`)
      .then((r) => filterVisible((r.results || []).map((x) => normalizeTmdbItem(x, seed.isSeries ? "tv" : "movie"))))
      .catch(() => []);
  }

  const rowsHost = document.getElementById("homeRowsHost");
  if (!rowsHost) return;

  const sections = [
    ...(personalRow.length >= 4 ? [{ title: t("home_ai_picks"), items: personalRow }] : []),
    { title: t("home_trending"), items: filterVisible(trending) },
    { title: t("home_popular_movies"), items: filterVisible(popMovies) },
    { title: t("home_top_series"), items: filterVisible(topSeries) },
    { title: t("home_arabic"), items: filterVisible(arabicMovies) },
    { title: t("home_action"), items: filterVisible(actionMovies) },
    { title: t("home_horror"), items: filterVisible(horrorMovies) },
    { title: t("home_anime"), items: filterVisible(animeList) }
  ];

  rowsHost.innerHTML = sections
    .filter((s) => s.items.length > 0)
    .map((sec) => `
      <section class="section-block">
        <div class="section-head">
          <h2 class="section-title">${escHtml(sec.title)}</h2>
        </div>
        <div class="poster-rail">${sec.items.slice(0, 20).map(posterCardHtml).join("")}</div>
      </section>`)
    .join("");

  bindPosterClicks(rowsHost);
}

function renderHeroSlide() {
  const host = document.getElementById("heroHost");
  const item = heroItems[heroIdx];
  if (!host || !item) return;
  const saved = isFavorite(item.id);

  host.innerHTML = `
    <img class="hero-backdrop" src="${escHtml(item.backdropUrl)}" alt="${escHtml(item.title)}" />
    <div class="hero-scrim"></div>
    <div class="hero-content">
      <div class="hero-meta-row">
        <span class="rating-tag">★ ${escHtml(item.rating)}</span>
        <span class="type-tag">${item.isSeries ? escHtml(t("common_series")) : escHtml(t("common_movie"))}</span>
        ${item.year ? `<span>${escHtml(item.year)}</span>` : ""}
      </div>
      <h1 class="hero-title">${escHtml(item.title)}</h1>
      <p class="hero-overview">${escHtml(item.overview)}</p>
      <div class="hero-actions">
        <button id="btnHeroPlay" type="button" class="btn btn-primary hero-btn-main">▶ ${escHtml(t("common_play"))}</button>
        <button id="btnHeroWatchParty" type="button" class="btn btn-glass hero-btn-party">🎉 ${escHtml(t("common_watch_party"))}</button>
        <button id="btnHeroSave" type="button" class="btn btn-glass hero-btn-save" title="${escHtml(t("common_save"))}" aria-label="${escHtml(t("common_save"))}">${saved ? "✓" : "+"} <span class="hero-save-txt">${saved ? escHtml(t("common_saved")) : escHtml(t("common_save"))}</span></button>
      </div>
      <div class="hero-dots">
        ${heroItems.map((_, idx) => `<button type="button" class="hero-dot ${idx === heroIdx ? "active" : ""}" data-hero-idx="${idx}" aria-label="Slide ${idx + 1}"></button>`).join("")}
      </div>
    </div>`;

  host.querySelector("#btnHeroPlay")?.addEventListener("click", () => openContentDetail(item.id, item.isSeries, { autoPlay: true }));
  host.querySelector("#btnHeroWatchParty")?.addEventListener("click", () => window.ReyzoApp.startWatchPartyWithVod(item));
  host.querySelector("#btnHeroSave")?.addEventListener("click", () => {
    toggleFavorite(item);
    renderHeroSlide();
  });
  host.querySelectorAll("[data-hero-idx]").forEach((dot) => {
    dot.addEventListener("click", () => {
      heroIdx = Number(dot.getAttribute("data-hero-idx"));
      renderHeroSlide();
    });
  });
}

export function renderContinueWatchingRow() {
  const host = document.getElementById("continueWatchingHost");
  if (!host) return;
  const list = State.continueWatching || [];
  if (list.length === 0) {
    host.innerHTML = "";
    return;
  }
  host.innerHTML = `
    <section class="section-block">
      <div class="section-head">
        <h2 class="section-title">${escHtml(t("home_continue"))}</h2>
      </div>
      <div class="poster-rail">
        ${list.slice(0, 15).map((item) => {
          const pct = Math.min(96, Math.max(8, Math.round(((item.positionMs || 0) / Math.max(1, item.durationMs || 5_400_000)) * 100)));
          const epTag = item.isSeries && item.season > 0 ? `S${item.season} E${item.episode}` : "";
          return `
            <article class="cw-card" data-cw-id="${escHtml(item.itemId || item.id)}" data-cw-type="${item.isSeries ? "tv" : "movie"}" data-cw-s="${item.season || 1}" data-cw-e="${item.episode || 1}">
              <div class="cw-thumb">
                <img src="${escHtml(item.backdropUrl || item.posterUrl || "https://reyzo-api.reyzo-app.workers.dev/assets/reyzo-logo.png")}" alt="${escHtml(item.title)}" loading="lazy" />
                <div class="cw-play-badge"><div class="cw-play-circle">▶</div></div>
                <div class="cw-progress-track"><div class="cw-progress-fill" style="width:${pct}%"></div></div>
              </div>
              <div class="cw-info">
                <div style="min-width:0">
                  <div class="poster-title">${escHtml(item.title)}</div>
                  <div class="poster-sub">${escHtml(epTag || `${pct}%`)}</div>
                </div>
                <button type="button" class="btn btn-xs btn-glass" data-cw-remove="${escHtml(item.itemId || item.id)}" title="Remove">×</button>
              </div>
            </article>`;
        }).join("")}
      </div>
    </section>`;

  host.querySelectorAll("[data-cw-id]").forEach((card) => {
    card.addEventListener("click", (e) => {
      if (e.target.closest("[data-cw-remove]")) return;
      openContentDetail(
        card.getAttribute("data-cw-id"),
        card.getAttribute("data-cw-type") === "tv",
        { autoPlay: true, season: Number(card.getAttribute("data-cw-s") || 1), episode: Number(card.getAttribute("data-cw-e") || 1) }
      );
    });
  });
  host.querySelectorAll("[data-cw-remove]").forEach((btn) => {
    btn.addEventListener("click", (e) => {
      e.stopPropagation();
      const id = btn.getAttribute("data-cw-remove");
      State.continueWatching = State.continueWatching.filter((x) => String(x.itemId || x.id) !== String(id));
      localStorage.setItem("reyzo_web_progress", JSON.stringify(State.continueWatching));
      if (!State.isGuest) ReyzoApi.deleteProgress(id).catch(() => {});
      renderContinueWatchingRow();
    });
  });
}

function renderPlatformsRow() {
  const row = document.getElementById("platformsRow");
  if (!row) return;
  row.innerHTML = STREAMING_PLATFORMS.map((p) => `
    <button type="button" class="platform-pill ${activePlatformId === p.id ? "active" : ""}" data-plat="${p.id}">
      <span style="width:9px;height:9px;border-radius:50%;background:${p.color}"></span>
      <span dir="ltr">${escHtml(p.name)}</span>
    </button>`).join("");

  row.querySelectorAll("[data-plat]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const pid = btn.getAttribute("data-plat");
      const resultsHost = document.getElementById("platformResultsHost");
      if (activePlatformId === pid) {
        activePlatformId = "";
        renderPlatformsRow();
        if (resultsHost) resultsHost.innerHTML = "";
        return;
      }
      activePlatformId = pid;
      renderPlatformsRow();
      const plat = STREAMING_PLATFORMS.find((x) => x.id === pid);
      if (!plat || !resultsHost) return;
      resultsHost.innerHTML = `<div class="poster-rail">${Array(6).fill('<div class="skeleton" style="flex:0 0 156px;height:240px"></div>').join("")}</div>`;

      try {
        const params = plat.originalLang
          ? { with_original_language: plat.originalLang, sort_by: "popularity.desc" }
          : { with_watch_providers: String(plat.providerId), watch_region: "US", sort_by: "popularity.desc" };
        const [mRes, tRes] = await Promise.all([
          tmdbGet("/discover/movie", params).catch(() => ({ results: [] })),
          tmdbGet("/discover/tv", params).catch(() => ({ results: [] }))
        ]);
        const items = [
          ...(mRes.results || []).slice(0, 10).map((x) => normalizeTmdbItem(x, "movie")),
          ...(tRes.results || []).slice(0, 10).map((x) => normalizeTmdbItem(x, "tv"))
        ].filter((x) => x.posterUrl && !isHiddenItem(x.id, x.isSeries));

        resultsHost.innerHTML = `
          <div class="section-head">
            <h3 class="section-title">${escHtml(plat.name)}</h3>
            <button type="button" class="section-more" id="btnClosePlat">× ${escHtml(t("common_close"))}</button>
          </div>
          <div class="poster-rail">${items.map(posterCardHtml).join("")}</div>`;
        resultsHost.querySelector("#btnClosePlat")?.addEventListener("click", () => {
          activePlatformId = "";
          renderPlatformsRow();
          resultsHost.innerHTML = "";
        });
        bindPosterClicks(resultsHost);
      } catch (_) {
        resultsHost.innerHTML = "";
      }
    });
  });
}

// ==================== MY LIST VIEW ====================
export function renderMyList() {
  const view = document.getElementById("view-mylist");
  if (!view) return;
  const favs = State.favorites || [];
  const hist = State.history || [];
  view.innerHTML = `
    <div class="container page-pad">
      <div class="section-head">
        <h1 class="section-title" style="font-size:1.5rem">${escHtml(t("nav_mylist"))} (${favs.length})</h1>
      </div>
      ${favs.length === 0
        ? `<div class="cinephile-card" style="text-align:center;padding:38px 20px;color:var(--text-muted)">${escHtml(t("mylist_empty"))}</div>`
        : `<div class="poster-grid">${favs.map(posterCardHtml).join("")}</div>`}
      ${hist.length > 0 ? `
        <section class="section-block" style="margin-top:34px">
          <div class="section-head">
            <h2 class="section-title">${escHtml(t("profile_history"))} (${hist.length})</h2>
          </div>
          <div class="poster-rail">${hist.slice(0, 20).map(posterCardHtml).join("")}</div>
        </section>` : ""}
    </div>`;
  bindPosterClicks(view);
}

// ==================== FULL SEARCH MODAL ====================
export function openSearchModal() {
  const { body, close } = openModal(`
    <div style="display:flex;flex-direction:column;gap:14px">
      <h2 style="font-size:1.25rem;font-weight:800">${escHtml(tr("البحث الشامل", "Recherche globale", "Global Search"))}</h2>
      <div style="display:flex;gap:8px;flex-wrap:wrap">
        <input id="globalSearchInput" type="search" class="input" style="flex:1;min-width:220px" placeholder="${escHtml(t("common_search"))}" autofocus />
        <button id="btnSearchAskAi" type="button" class="btn btn-primary btn-sm">✦ REYZO AI</button>
      </div>
      <div id="searchTypeChips" style="display:flex;gap:6px;flex-wrap:wrap">
        <button type="button" class="chip active" data-st="all">${escHtml(t("common_all"))}</button>
        <button type="button" class="chip" data-st="movie">${escHtml(t("common_movie"))}</button>
        <button type="button" class="chip" data-st="tv">${escHtml(t("common_series"))}</button>
        <button type="button" class="chip" data-st="channels">${escHtml(t("nav_livetv"))}</button>
      </div>
      <div id="searchResultsArea" style="min-height:220px"></div>
    </div>`, { size: "medium" });

  let filterType = "all";
  let debounce = null;
  const input = body.querySelector("#globalSearchInput");
  const area = body.querySelector("#searchResultsArea");

  body.querySelector("#btnSearchAskAi")?.addEventListener("click", () => {
    const q = input.value.trim();
    close();
    window.ReyzoApp.openAiModal(q);
  });

  body.querySelectorAll("[data-st]").forEach((ch) => {
    ch.addEventListener("click", () => {
      filterType = ch.getAttribute("data-st");
      body.querySelectorAll("[data-st]").forEach((x) => x.classList.toggle("active", x === ch));
      runSearch();
    });
  });

  async function runSearch() {
    const q = input.value.trim();
    if (q.length < 2) {
      area.innerHTML = `<p style="color:var(--text-muted);text-align:center;padding:40px 10px">${escHtml(t("common_search"))}</p>`;
      return;
    }
    area.innerHTML = `<p style="color:var(--text-muted);text-align:center;padding:30px">${escHtml(t("common_loading"))}</p>`;

    const matchedChannels = (State.liveChannels || []).filter((c) =>
      c.name.toLowerCase().includes(q.toLowerCase()) || (c.category_name || "").toLowerCase().includes(q.toLowerCase())
    ).slice(0, 12);

    let vodItems = [];
    if (filterType !== "channels") {
      const ep = filterType === "movie" ? "/search/movie" : (filterType === "tv" ? "/search/tv" : "/search/multi");
      const res = await tmdbGet(ep, { query: q }).catch(() => ({ results: [] }));
      vodItems = (res.results || [])
        .filter((x) => x.media_type !== "person")
        .map((x) => normalizeTmdbItem(x, filterType === "movie" ? "movie" : (filterType === "tv" ? "tv" : "")))
        .filter((x) => x.posterUrl && !isHiddenItem(x.id, x.isSeries));
    }

    let html = "";
    if ((filterType === "all" || filterType === "channels") && matchedChannels.length > 0) {
      html += `
        <h3 class="section-title" style="font-size:0.95rem;margin-bottom:10px">${escHtml(t("nav_livetv"))} (${matchedChannels.length})</h3>
        <div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(210px,1fr));gap:8px;margin-bottom:18px">
          ${matchedChannels.map((c) => `
            <button type="button" class="channel-row" data-play-ch="${escHtml(c.id)}">
              <img class="channel-logo" src="${escHtml(c.logo_url || "https://reyzo-api.reyzo-app.workers.dev/assets/reyzo-logo.png")}" alt="" />
              <div class="channel-row-meta"><div class="channel-row-name">${escHtml(c.name)}</div><div class="channel-row-cat">${escHtml(c.category_name || "")}</div></div>
            </button>`).join("")}
        </div>`;
    }
    if (vodItems.length > 0) {
      html += `<div class="poster-grid">${vodItems.slice(0, 24).map(posterCardHtml).join("")}</div>`;
    }
    if (!html) {
      html = `<p style="color:var(--text-muted);text-align:center;padding:36px">${escHtml(tr("لا توجد نتائج — جرّب وصف الفيلم لمساعد REYZO AI!", "Aucun résultat — essayez de décrire le film à REYZO AI !", "No results — try describing the movie to REYZO AI!"))}</p>`;
    }
    area.innerHTML = html;

    area.querySelectorAll("[data-open-id]").forEach((card) => {
      card.addEventListener("click", () => {
        const id = card.getAttribute("data-open-id");
        const isTv = card.getAttribute("data-open-type") === "tv";
        close();
        openContentDetail(id, isTv);
      });
    });
    area.querySelectorAll("[data-play-ch]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const cid = btn.getAttribute("data-play-ch");
        close();
        window.ReyzoApp.openLiveChannelById(cid);
      });
    });
  }

  input.addEventListener("input", () => {
    clearTimeout(debounce);
    debounce = setTimeout(runSearch, 300);
  });
  runSearch();
}

// ==================== CONTENT DETAIL MODAL + MULTI-SERVER VOD PLAYER ====================
export async function openContentDetail(tmdbId, isSeries = false, opts = {}) {
  const cleanId = String(tmdbId).replace(/^tmdb_(movie|tv)_/, "").replace(/^tmdb_/, "");
  const mediaType = isSeries ? "tv" : "movie";
  let currentSeason = opts.season || 1;
  let currentEpisode = opts.episode || 1;

  const { body, close } = openModal(`
    <div style="padding:48px 20px;text-align:center;color:var(--text-muted)">${escHtml(t("common_loading"))}</div>`, {
    onClose: () => {
      if (detailHlsInstance) {
        try { detailHlsInstance.destroy(); } catch (_) {}
        detailHlsInstance = null;
      }
    }
  });

  try {
    const [detail, vodAdmin] = await Promise.all([
      tmdbGet(`/${mediaType}/${cleanId}`, { append_to_response: "credits,videos,similar,external_ids" }),
      ReyzoApi.getVodStream(cleanId, mediaType, currentSeason, currentEpisode).catch(() => ({ streams: [], subtitles: [] }))
    ]);

    if (vodAdmin.hidden) {
      body.innerHTML = `<div style="padding:48px 20px;text-align:center"><h3>${escHtml(tr("هذا المحتوى غير متوفر حالياً", "Ce contenu n'est plus disponible", "This title is currently unavailable"))}</h3></div>`;
      return;
    }

    const item = normalizeTmdbItem(detail, mediaType);
    const imdbId = detail.external_ids?.imdb_id || detail.imdb_id || "";
    const genres = (detail.genres || []).map((g) => g.name).slice(0, 4).join(" • ");
    const runtime = detail.runtime ? `${detail.runtime} min` : (detail.number_of_seasons ? `${detail.number_of_seasons} ${tr("مواسم", "saisons", "seasons")}` : "");
    const cast = (detail.credits?.cast || []).slice(0, 12);
    const similar = (detail.similar?.results || []).map((x) => normalizeTmdbItem(x, mediaType)).filter((x) => x.posterUrl).slice(0, 12);
    const trailerVid = (detail.videos?.results || []).find((v) => v.site === "YouTube" && (v.type === "Trailer" || v.type === "Teaser")) || (detail.videos?.results || []).find((v) => v.site === "YouTube");

    const buildAllServers = (s, e) => {
      const adminStreams = (vodAdmin.streams || []).map((st, idx) => ({
        name: `★ ${st.server_name || `REYZO VIP ${idx + 1}`}`,
        url: st.url,
        referer: st.referer || "",
        isDirect: true
      }));
      const embeds = buildVodServers(cleanId, isSeries, s, e, imdbId).map((sv) => ({ ...sv, isDirect: false }));
      return [...adminStreams, ...embeds];
    };

    let servers = buildAllServers(currentSeason, currentEpisode);
    let activeServerIdx = 0;

    body.innerHTML = `
      <div style="position:relative;overflow:hidden;border-radius:20px 20px 0 0">
        <div id="detailPlayerHost" class="video-aspect">
          <img src="${escHtml(item.backdropUrl)}" alt="${escHtml(item.title)}" style="width:100%;height:100%;object-fit:cover" />
          <div style="position:absolute;inset:0;background:linear-gradient(0deg,#0e1118 0%,rgba(14,17,24,0.35) 55%,rgba(14,17,24,0.6) 100%);display:flex;align-items:center;justify-content:center">
            <button id="btnStartDetailPlayer" type="button" class="btn btn-primary" style="height:52px;padding:0 28px;font-size:1rem">▶ ${escHtml(t("common_play"))}</button>
          </div>
        </div>
      </div>

      <div style="padding:20px 22px 28px;display:flex;flex-direction:column;gap:18px">
        <div style="display:flex;flex-wrap:wrap;justify-content:space-between;align-items:flex-start;gap:12px">
          <div style="flex:1;min-width:220px">
            <div class="hero-meta-row" style="margin-bottom:8px;gap:6px">
              <span class="rating-tag">★ ${escHtml(item.rating)}</span>
              ${item.year ? `<span class="type-tag">${escHtml(item.year)}</span>` : ""}
              ${runtime ? `<span class="type-tag">${escHtml(runtime)}</span>` : ""}
            </div>
            ${genres ? `<div style="font-size:0.78rem;color:var(--text-muted);margin-bottom:6px">${escHtml(genres)}</div>` : ""}
            <h2 style="font-size:1.55rem;font-weight:800;line-height:1.2">${escHtml(item.title)}</h2>
          </div>
          <div style="display:flex;flex-wrap:wrap;gap:8px">
            <button id="btnDetailParty" type="button" class="btn btn-primary btn-sm">🎉 ${escHtml(t("common_watch_party"))}</button>
            <button id="btnDetailSave" type="button" class="btn btn-glass btn-sm">${isFavorite(item.id) ? escHtml(t("common_saved")) : `+ ${escHtml(t("common_save"))}`}</button>
            ${trailerVid ? `<button id="btnDetailTrailer" type="button" class="btn btn-glass btn-sm">🎬 ${escHtml(t("common_trailer"))}</button>` : ""}
            <button id="btnDetailShare" type="button" class="btn btn-glass btn-sm">↗ ${escHtml(t("common_share"))}</button>
          </div>
        </div>

        <p style="font-size:0.92rem;line-height:1.65;color:var(--text-soft)">${escHtml(item.overview)}</p>

        <!-- Server Switcher & Subtitles Bar -->
        <div id="detailServersWrap" class="hidden" style="display:flex;flex-direction:column;gap:10px;padding:14px;border-radius:14px;background:rgba(255,255,255,0.03);border:1px solid var(--border)">
          <div style="display:flex;align-items:center;justify-content:space-between;flex-wrap:wrap;gap:8px">
            <strong style="font-size:0.84rem;color:var(--text-muted)">${escHtml(t("detail_servers"))}</strong>
            <div id="detailSubStatus" style="font-size:0.78rem;color:#7dd3fc"></div>
          </div>
          <div id="detailServerButtons" style="display:flex;gap:6px;flex-wrap:wrap"></div>
        </div>

        <!-- REYZO AI Spoiler-Free Summary -->
        <div>
          <button id="btnDetailAiSummary" type="button" class="btn btn-glass btn-sm" style="border-color:rgba(229,9,20,0.4)">${escHtml(t("detail_ai_btn"))}</button>
          <div id="detailAiBox" class="hidden" style="margin-top:12px;padding:16px;border-radius:16px;background:rgba(229,9,20,0.08);border:1px solid rgba(229,9,20,0.28)"></div>
        </div>

        <!-- Series Seasons & Episodes -->
        ${isSeries && Array.isArray(detail.seasons) ? `
          <div>
            <h3 class="section-title" style="font-size:1rem;margin-bottom:10px">${escHtml(t("detail_seasons"))}</h3>
            <div id="detailSeasonsBar" style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:12px">
              ${detail.seasons.filter(s => s.season_number > 0).map(s => `
                <button type="button" class="chip ${s.season_number === currentSeason ? "active" : ""}" data-season="${s.season_number}">
                  ${escHtml(s.name || `${tr("الموسم", "Saison", "Season")} ${s.season_number}`)}
                </button>`).join("")}
            </div>
            <div id="detailEpisodesList" style="display:grid;grid-template-columns:repeat(auto-fill,minmax(230px,1fr));gap:10px"></div>
          </div>` : ""}

        <!-- Cast -->
        ${cast.length > 0 ? `
          <div>
            <h3 class="section-title" style="font-size:1rem;margin-bottom:10px">${escHtml(t("detail_cast"))}</h3>
            <div class="poster-rail">
              ${cast.map((c) => `
                <div class="friend-circle-item" style="flex:0 0 84px" data-actor-id="${c.id}" data-actor-name="${escHtml(c.name)}">
                  <div class="friend-avatar-wrap" style="width:64px;height:64px">
                    <div class="friend-avatar-inner">
                      ${c.profile_path ? `<img src="${CONFIG.TMDB_IMG_STILL}${c.profile_path}" alt="${escHtml(c.name)}" loading="lazy" />` : escHtml(c.name.slice(0, 1))}
                    </div>
                  </div>
                  <span class="friend-circle-name" style="max-width:84px">${escHtml(c.name)}</span>
                </div>`).join("")}
            </div>
          </div>` : ""}

        <!-- Similar -->
        ${similar.length > 0 ? `
          <div>
            <h3 class="section-title" style="font-size:1rem;margin-bottom:10px">${escHtml(t("detail_similar"))}</h3>
            <div class="poster-rail">${similar.map(posterCardHtml).join("")}</div>
          </div>` : ""}
      </div>`;

    const playAtServer = async (idx) => {
      activeServerIdx = idx;
      const sv = servers[idx];
      if (!sv) return;
      const host = body.querySelector("#detailPlayerHost");
      const wrap = body.querySelector("#detailServersWrap");
      wrap.classList.remove("hidden");

      if (detailHlsInstance) {
        try { detailHlsInstance.destroy(); } catch (_) {}
        detailHlsInstance = null;
      }

      if (sv.isDirect) {
        host.innerHTML = `<video id="detailNativeVideo" controls autoplay playsinline crossorigin="anonymous"></video>`;
        const video = host.querySelector("#detailNativeVideo");
        const proxied = proxyStreamUrl(sv.url, sv.referer || "");
        if (window.Hls && window.Hls.isSupported() && /\.m3u8/i.test(sv.url)) {
          detailHlsInstance = new window.Hls();
          detailHlsInstance.loadSource(proxied);
          detailHlsInstance.attachMedia(video);
        } else {
          video.src = proxied;
        }
        // Check Smart Community Subtitles Cache for direct playback!
        const mediaKey = `${isSeries ? "tv" : "m"}_${cleanId}_${currentSeason}_${currentEpisode}`;
        ReyzoApi.getBestCommunitySubtitle(mediaKey, getLang()).then((subRes) => {
          if (subRes && subRes.found && subRes.subUrl) {
            body.querySelector("#detailSubStatus").textContent = `★ ${subRes.label || getLang().toUpperCase()} (Community Verified)`;
          }
        }).catch(() => {});
      } else {
        // Strict HTML5 sandbox: blocks ALL popups, window.open(), external ad redirects, and fake alert() dialogs!
        host.innerHTML = `<iframe src="${escHtml(sv.url)}" sandbox="allow-scripts allow-same-origin allow-forms allow-presentation allow-orientation-lock" allowfullscreen allow="autoplay; fullscreen; encrypted-media; picture-in-picture" referrerpolicy="no-referrer"></iframe>`;
        const subStatus = body.querySelector("#detailSubStatus");
        if (subStatus) {
          subStatus.textContent = tr("🛡️ حماية ضد الإعلانات والنوافذ مفعّلة", "🛡️ Anti-Pub & Anti-Redirection actif", "🛡️ Popup & Redirect Shield Active");
        }
      }

      // Render server chips
      body.querySelector("#detailServerButtons").innerHTML = servers.map((s, i) => `
        <button type="button" class="chip ${i === activeServerIdx ? "active" : ""}" data-sv-idx="${i}">${escHtml(s.name)}</button>`).join("");
      body.querySelectorAll("[data-sv-idx]").forEach((b) => {
        b.addEventListener("click", () => playAtServer(Number(b.getAttribute("data-sv-idx"))));
      });

      recordWatchProgress(item, 120_000, (detail.runtime || 95) * 60_000, currentSeason, currentEpisode);
    };

    body.querySelector("#btnStartDetailPlayer")?.addEventListener("click", () => playAtServer(0));
    body.querySelector("#btnDetailSave")?.addEventListener("click", (e) => {
      const added = toggleFavorite(item);
      e.currentTarget.textContent = added ? t("common_saved") : `+ ${t("common_save")}`;
    });
    body.querySelector("#btnDetailParty")?.addEventListener("click", () => {
      close();
      window.ReyzoApp.startWatchPartyWithVod(item, currentSeason, currentEpisode);
    });
    body.querySelector("#btnDetailTrailer")?.addEventListener("click", () => {
      if (!trailerVid) return;
      body.querySelector("#detailPlayerHost").innerHTML =
        `<iframe src="https://www.youtube.com/embed/${encodeURIComponent(trailerVid.key)}?autoplay=1&rel=0" allowfullscreen allow="autoplay; fullscreen"></iframe>`;
    });
    body.querySelector("#btnDetailShare")?.addEventListener("click", () => {
      const url = `${CONFIG.API_BASE}/reel/${mediaType}/${cleanId}`;
      navigator.clipboard?.writeText(url).catch(() => {});
      if (navigator.share) navigator.share({ title: item.title, url }).catch(() => {});
      showToast(t("common_copied"), "success");
    });

    // REYZO AI Spoiler-Free Summary
    body.querySelector("#btnDetailAiSummary")?.addEventListener("click", async (e) => {
      const btn = e.currentTarget;
      const box = body.querySelector("#detailAiBox");
      btn.disabled = true;
      box.classList.remove("hidden");
      box.innerHTML = `<span style="color:var(--text-muted)">✦ ${escHtml(t("common_loading"))}</span>`;
      try {
        const res = await ReyzoApi.aiDetailSummary(item.title, mediaType, item.overview, cleanId, State.user?.username || "");
        const famTag = res.familyFriendly === true
          ? `<span class="chip" style="background:var(--emerald-soft);color:#6ee7b7;border-color:rgba(16,185,129,0.4)">${escHtml(t("detail_family_yes"))}</span>`
          : (res.familyFriendly === false ? `<span class="chip" style="background:var(--crimson-soft);color:#fda4af">${escHtml(t("detail_family_no"))}</span>` : "");
        const recs = (res.similar || res.recommendations || []).slice(0, 3);
        box.innerHTML = `
          <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;margin-bottom:8px">
            <strong>✦ REYZO AI</strong>
            ${famTag}
          </div>
          <p style="font-size:0.9rem;line-height:1.65;color:var(--text-soft)">${escHtml(res.summary || res.reply || "")}</p>
          ${recs.length > 0 ? `
            <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:12px">
              ${recs.map((r) => `<button type="button" class="chip" data-ai-open-id="${escHtml(r.id || r.tmdbId)}" data-ai-open-type="${escHtml(r.mediaType || r.type || "movie")}">▶ ${escHtml(r.title)}</button>`).join("")}
            </div>` : ""}`;
        box.querySelectorAll("[data-ai-open-id]").forEach((b) => {
          b.addEventListener("click", () => {
            close();
            openContentDetail(b.getAttribute("data-ai-open-id"), b.getAttribute("data-ai-open-type") === "tv");
          });
        });
      } catch (err) {
        box.innerHTML = `<span style="color:#fda4af">${escHtml(err.message)}</span>`;
      } finally {
        btn.disabled = false;
      }
    });

    // Series Episodes Loader
    if (isSeries) {
      const loadSeasonEpisodes = async (seasonNum) => {
        currentSeason = seasonNum;
        const epBox = body.querySelector("#detailEpisodesList");
        if (!epBox) return;
        epBox.innerHTML = `<div style="color:var(--text-muted)">${escHtml(t("common_loading"))}</div>`;
        try {
          const sData = await tmdbGet(`/tv/${cleanId}/season/${seasonNum}`);
          const eps = sData.episodes || [];
          epBox.innerHTML = eps.map((ep) => `
            <button type="button" class="channel-row ${ep.episode_number === currentEpisode ? "active" : ""}" data-ep-num="${ep.episode_number}" style="text-align:start">
              <img src="${ep.still_path ? CONFIG.TMDB_IMG_STILL + ep.still_path : item.posterUrl}" alt="" style="width:74px;height:46px;border-radius:8px;object-fit:cover;flex-shrink:0" />
              <div class="channel-row-meta">
                <div class="channel-row-name">${ep.episode_number}. ${escHtml(ep.name || `Ep ${ep.episode_number}`)}</div>
                <div class="channel-row-cat">${ep.runtime ? `${ep.runtime} min` : ""}</div>
              </div>
            </button>`).join("");
          epBox.querySelectorAll("[data-ep-num]").forEach((b) => {
            b.addEventListener("click", () => {
              currentEpisode = Number(b.getAttribute("data-ep-num"));
              epBox.querySelectorAll("[data-ep-num]").forEach((x) => x.classList.toggle("active", x === b));
              servers = buildAllServers(currentSeason, currentEpisode);
              playAtServer(activeServerIdx < servers.length ? activeServerIdx : 0);
            });
          });
        } catch (_) {
          epBox.innerHTML = "";
        }
      };
      body.querySelectorAll("[data-season]").forEach((sBtn) => {
        sBtn.addEventListener("click", () => {
          const sn = Number(sBtn.getAttribute("data-season"));
          body.querySelectorAll("[data-season]").forEach((x) => x.classList.toggle("active", x === sBtn));
          currentEpisode = 1;
          loadSeasonEpisodes(sn);
        });
      });
      loadSeasonEpisodes(currentSeason);
    }

    // Actor filmography popup
    body.querySelectorAll("[data-actor-id]").forEach((aEl) => {
      aEl.addEventListener("click", () => openActorFilmography(aEl.getAttribute("data-actor-id"), aEl.getAttribute("data-actor-name")));
    });

    // Similar titles click
    body.querySelectorAll("[data-open-id]").forEach((card) => {
      card.addEventListener("click", () => {
        close();
        openContentDetail(card.getAttribute("data-open-id"), card.getAttribute("data-open-type") === "tv");
      });
    });

    if (opts.autoPlay) playAtServer(0);
  } catch (err) {
    body.innerHTML = `<div style="padding:40px 20px;text-align:center;color:#fda4af">${escHtml(err.message)}</div>`;
  }
}

async function openActorFilmography(actorId, actorName) {
  const { body, close } = openModal(`
    <h2 style="font-size:1.2rem;font-weight:800;margin-bottom:14px">${escHtml(actorName)}</h2>
    <div id="actorGrid" style="color:var(--text-muted)">${escHtml(t("common_loading"))}</div>`, { size: "medium" });
  try {
    const data = await tmdbGet(`/person/${actorId}/combined_credits`);
    const items = (data.cast || [])
      .sort((a, b) => (b.popularity || 0) - (a.popularity || 0))
      .map((x) => normalizeTmdbItem(x))
      .filter((x) => x.posterUrl)
      .slice(0, 24);
    const grid = body.querySelector("#actorGrid");
    grid.innerHTML = `<div class="poster-grid">${items.map(posterCardHtml).join("")}</div>`;
    grid.querySelectorAll("[data-open-id]").forEach((c) => {
      c.addEventListener("click", () => {
        close();
        openContentDetail(c.getAttribute("data-open-id"), c.getAttribute("data-open-type") === "tv");
      });
    });
  } catch (_) {}
}

onState("progress", renderContinueWatchingRow);
onState("favorites", () => { if (State.activeTab === "mylist") renderMyList(); });
