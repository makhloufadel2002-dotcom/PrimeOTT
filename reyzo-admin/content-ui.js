/**
 * REYZO Admin Panel — Content Manager UI Controller (v3.3)
 * Handles:
 *  - Live Categories, Live Channels (multi-source editor + live Stream Health Test)
 *  - Smart JSON & M3U Import (auto-strips decorative dividers, base64 logos, invalid URLs, duplicates) + Export JSON Backup
 *  - VOD Overrides (hide titles + inject priority direct streams)
 */

import { AdminApi } from "./api.js";
import { t } from "./i18n.js";

const ROLE_RANK = { USER: 0, MODERATOR: 1, ADMIN: 2, SUPER_ADMIN: 3 };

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

function downloadJsonFile(filename, dataObj) {
  const blob = new Blob([JSON.stringify(dataObj, null, 2)], { type: "application/json;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

export function createContentManager({ getMe, showToast, openModal, closeModal, onSubtabChange }) {
  const cState = {
    subtab: "channels",
    categories: [],
    channels: [],
    availableServers: [],
    chPage: 1,
    chTotalPages: 1,
    vods: [],
    vodGlobalServers: [],
    streamHealth: {} // channelId -> { ok, status, latencyMs }
  };

  const VOD_SERVER_PRESETS = [
    { name: "Vidora", movie: "https://vidora.ac/movie/{tmdb_id}", tv: "https://vidora.ac/tv/{tmdb_id}/{season}/{episode}" },
    { name: "REYZO Multi", movie: "https://vidfast.pro/movie/{tmdb_id}?autoPlay=true&theme=E50914&sub=ar", tv: "https://vidfast.pro/tv/{tmdb_id}/{season}/{episode}?autoPlay=true&theme=E50914&sub=ar" },
    { name: "REYZO Ultra", movie: "https://vidlink.pro/movie/{tmdb_id}?autoplay=true", tv: "https://vidlink.pro/tv/{tmdb_id}/{season}/{episode}?autoplay=true" },
    { name: "REYZO Original", movie: "https://vixsrc.to/movie/{tmdb_id}", tv: "https://vixsrc.to/tv/{tmdb_id}/{season}/{episode}" },
    { name: "REYZO Prime", movie: "https://player.videasy.net/movie/{tmdb_id}?autoPlay=true", tv: "https://player.videasy.net/tv/{tmdb_id}/{season}/{episode}?autoPlay=true" },
    { name: "REYZO HD", movie: "https://vidsrc.cc/v2/embed/movie/{tmdb_id}?autoPlay=true", tv: "https://vidsrc.cc/v2/embed/tv/{tmdb_id}/{season}/{episode}?autoPlay=true" },
    { name: "REYZO Plus", movie: "https://player.autoembed.cc/embed/movie/{tmdb_id}?autoplay=true", tv: "https://player.autoembed.cc/embed/tv/{tmdb_id}/{season}/{episode}?autoplay=true" },
    { name: "REYZO Global", movie: "https://embed.su/embed/movie/{tmdb_id}", tv: "https://embed.su/embed/tv/{tmdb_id}/{season}/{episode}" },
    { name: "REYZO Backup", movie: "https://multiembed.mov/directstream.php?video_id={tmdb_id}&tmdb=1", tv: "https://multiembed.mov/directstream.php?video_id={tmdb_id}&tmdb=1&s={season}&e={episode}" },
    { name: "REYZO Rive", movie: "https://rivestream.org/embed?type=movie&id={tmdb_id}", tv: "https://rivestream.org/embed?type=tv&id={tmdb_id}&season={season}&episode={episode}" }
  ];

  function canAdmin() {
    const me = getMe();
    return (ROLE_RANK[me?.role] || 0) >= ROLE_RANK.ADMIN;
  }

  function switchSubtab(tab, { notify = true } = {}) {
    const validTab = ["channels", "categories", "vod"].includes(tab) ? tab : "channels";
    cState.subtab = validTab;
    document.querySelectorAll("[data-content-tab]").forEach((b) => {
      b.classList.toggle("active", b.getAttribute("data-content-tab") === validTab);
    });
    ["categories", "channels", "vod"].forEach((k) => {
      $(`contentPanel-${k}`)?.classList.toggle("hidden", k !== validTab);
    });
    // Only show Live TV catalog import/organize tools on Channels & Categories (never clutter VOD)
    $("liveCatalogToolsCard")?.classList.toggle("hidden", validTab === "vod");
    if (notify && typeof onSubtabChange === "function") {
      onSubtabChange(validTab);
    }
    if (validTab === "categories") loadCategories();
    else if (validTab === "channels") loadChannels();
    else if (validTab === "vod") {
      loadGlobalVodServers();
      loadVodOverrides();
    }
  }

  // ==================== 1. CATEGORIES ====================
  async function loadCategories() {
    const tbody = $("categoriesTableBody");
    if (!tbody) return;
    tbody.innerHTML = `<tr><td colspan="5" class="empty-cell">...</td></tr>`;
    try {
      const res = await AdminApi.listCategories();
      cState.categories = res.categories || [];
      populateCategoryDropdowns();
      renderCategories();
    } catch (err) {
      tbody.innerHTML = `<tr><td colspan="5" class="empty-cell">${escapeHtml(err.message)}</td></tr>`;
      showToast(err.message, "error");
    }
  }

  function populateCategoryDropdowns() {
    const filterSel = $("channelsCatFilter");
    const modalSel = $("chCategoryId");
    const prevFilter = filterSel ? filterSel.value : "ALL";
    if (filterSel) {
      filterSel.innerHTML = `<option value="ALL">${escapeHtml(t("filter_all_cats"))}</option>` +
        cState.categories.map((c) => `<option value="${escapeHtml(c.id)}">${escapeHtml(c.name)}</option>`).join("");
      if (Array.from(filterSel.options).some((o) => o.value === prevFilter)) {
        filterSel.value = prevFilter;
      }
    }
    if (modalSel) {
      modalSel.innerHTML = cState.categories.map((c) => `<option value="${escapeHtml(c.id)}">${escapeHtml(c.name)}</option>`).join("");
    }
  }

  function renderCategories() {
    const tbody = $("categoriesTableBody");
    const isAdmin = canAdmin();
    if (cState.categories.length === 0) {
      tbody.innerHTML = `<tr><td colspan="5" class="empty-cell">${escapeHtml(t("empty_categories"))}</td></tr>`;
      return;
    }
    tbody.innerHTML = cState.categories.map((c) => `
      <tr>
        <td data-label="${escapeHtml(t("col_cat_name"))}">
          <div class="channel-cell">
            ${c.iconUrl ? `<img class="channel-thumb" src="${escapeHtml(c.iconUrl)}" alt="" onerror="this.style.display='none'" />` : ""}
            <div class="user-cell">
              <span class="user-cell-name">${escapeHtml(c.name)}</span>
              <span class="user-cell-meta">${escapeHtml(c.id)}</span>
            </div>
          </div>
        </td>
        <td data-label="${escapeHtml(t("col_cat_order"))}" class="mono">${c.sortOrder}</td>
        <td data-label="${escapeHtml(t("col_cat_channels"))}" class="mono">${c.channelCount}</td>
        <td data-label="${escapeHtml(t("col_status"))}">
          <span class="status-badge ${c.isHidden ? "status-banned" : "status-active"}">
            ${escapeHtml(c.isHidden ? t("status_hidden") : t("status_visible"))}
          </span>
        </td>
        <td data-label="${escapeHtml(t("col_actions"))}">
          <div class="actions-cell">
            ${isAdmin ? `
              <button type="button" class="btn btn-secondary btn-sm" data-cat-act="edit" data-id="${escapeHtml(c.id)}">${escapeHtml(t("btn_edit"))}</button>
              <button type="button" class="btn btn-ghost btn-sm" data-cat-act="toggle" data-id="${escapeHtml(c.id)}">${escapeHtml(c.isHidden ? t("btn_show") : t("btn_hide"))}</button>
              <button type="button" class="btn btn-danger btn-sm" data-cat-act="delete" data-id="${escapeHtml(c.id)}">${escapeHtml(t("btn_delete"))}</button>
            ` : "—"}
          </div>
        </td>
      </tr>
    `).join("");
  }

  function openCategoryModal(cat = null) {
    $("catEditId").value = cat ? cat.id : "";
    $("catModalTitle").textContent = cat ? t("modal_cat_edit") : t("modal_cat_add");
    $("catNameInput").value = cat ? cat.name : "";
    $("catIconInput").value = cat ? (cat.iconUrl || "") : "";
    $("catOrderInput").value = String(cat ? (cat.sortOrder ?? 0) : cState.categories.length);
    $("catHiddenInput").checked = !!(cat && cat.isHidden);
    openModal("categoryModal");
  }

  // ==================== 2. CHANNELS ====================
  async function loadChannels() {
    const tbody = $("channelsTableBody");
    if (!tbody) return;
    tbody.innerHTML = `<tr><td colspan="5" class="empty-cell">...</td></tr>`;
    try {
      if (cState.categories.length === 0) {
        const cr = await AdminApi.listCategories();
        cState.categories = cr.categories || [];
        populateCategoryDropdowns();
      }
      const res = await AdminApi.listChannels({
        q: $("channelsSearchInput").value.trim(),
        category_id: $("channelsCatFilter").value,
        status: $("channelsStatusFilter").value,
        page: cState.chPage,
        limit: 30
      });
      cState.channels = res.channels || [];
      cState.availableServers = Array.isArray(res.availableServers) ? res.availableServers : [];
      cState.chTotalPages = res.totalPages || 1;
      renderChannels(res);
    } catch (err) {
      tbody.innerHTML = `<tr><td colspan="5" class="empty-cell">${escapeHtml(err.message)}</td></tr>`;
      showToast(err.message, "error");
    }
  }

  function renderChannels(res) {
    const tbody = $("channelsTableBody");
    const isAdmin = canAdmin();
    if (cState.channels.length === 0) {
      tbody.innerHTML = `<tr><td colspan="5" class="empty-cell">${escapeHtml(t("empty_channels"))}</td></tr>`;
    } else {
      tbody.innerHTML = cState.channels.map((ch) => {
        const badgeClass = ch.isBroken ? "badge-warn" : (ch.isHidden ? "status-banned" : "status-active");
        const badgeText = ch.isBroken ? t("status_broken") : (ch.isHidden ? t("status_hidden") : t("status_visible"));
        const health = cState.streamHealth[ch.id];
        const healthHtml = health
          ? `<span class="test-result-pill ${health.ok ? "ok" : "fail"}" style="margin-top:4px">${health.ok ? `✓ ${health.status} • ${health.latencyMs}ms` : `✕ ${health.status || "ERR"}`}</span>`
          : "";
        const prefHtml = ch.preferredServer
          ? `<div class="pref-server-pill">★ ${escapeHtml(ch.preferredServer)}</div>`
          : "";
        return `
          <tr>
            <td data-label="${escapeHtml(t("col_ch_name"))}">
              <div class="channel-cell">
                ${ch.logoUrl ? `<img class="channel-thumb" src="${escapeHtml(ch.logoUrl)}" alt="" onerror="this.style.display='none'" />` : ""}
                <div class="user-cell">
                  <span class="user-cell-name">${escapeHtml(ch.name)}</span>
                  <span class="user-cell-meta">${escapeHtml(ch.id)}</span>
                  ${healthHtml}
                </div>
              </div>
            </td>
            <td data-label="${escapeHtml(t("col_ch_cat"))}">${escapeHtml(ch.categoryName || ch.categoryId)}</td>
            <td data-label="${escapeHtml(t("col_ch_sources"))}" class="mono">
              <div>${(() => {
                const srcs = ch.sources || [];
                const qCount = srcs.reduce((acc, s) => acc + (Array.isArray(s.qualities) ? s.qualities.length : 0), 0);
                return qCount > 0 ? `${srcs.length} (${qCount}Q)` : String(srcs.length);
              })()}</div>
              ${prefHtml}
            </td>
            <td data-label="${escapeHtml(t("col_status"))}"><span class="status-badge ${badgeClass}">${escapeHtml(badgeText)}</span></td>
            <td data-label="${escapeHtml(t("col_actions"))}">
              <div class="actions-cell">
                <button type="button" class="btn btn-ghost btn-sm" data-ch-act="test" data-id="${escapeHtml(ch.id)}">⚡ ${escapeHtml(t("btn_test_stream"))}</button>
                ${isAdmin ? `
                  <button type="button" class="btn btn-secondary btn-sm" data-ch-act="edit" data-id="${escapeHtml(ch.id)}">${escapeHtml(t("btn_edit"))}</button>
                  <button type="button" class="btn btn-ghost btn-sm" data-ch-act="hide" data-id="${escapeHtml(ch.id)}">${escapeHtml(ch.isHidden ? t("btn_show") : t("btn_hide"))}</button>
                  <button type="button" class="btn ${ch.isBroken ? "btn-success" : "btn-ghost"} btn-sm" data-ch-act="broken" data-id="${escapeHtml(ch.id)}">${escapeHtml(ch.isBroken ? t("btn_mark_fixed") : t("btn_mark_broken"))}</button>
                  <button type="button" class="btn btn-danger btn-sm" data-ch-act="delete" data-id="${escapeHtml(ch.id)}">${escapeHtml(t("btn_delete"))}</button>
                ` : ""}
              </div>
            </td>
          </tr>
        `;
      }).join("");
    }

    $("channelsPaginationInfo").textContent = t("pagination_text", {
      page: res.page || 1,
      pages: res.totalPages || 1,
      total: res.total || 0
    });
    $("btnChannelsPrev").disabled = (res.page || 1) <= 1;
    $("btnChannelsNext").disabled = (res.page || 1) >= (res.totalPages || 1);
  }

  function ensureQualityDatalist() {
    if (document.getElementById("reyzoQualityPresets")) return;
    const dl = document.createElement("datalist");
    dl.id = "reyzoQualityPresets";
    ["4K", "FHD", "HD", "SD", "LOW", "1080p", "720p", "480p", "AUTO"].forEach((q) => {
      const opt = document.createElement("option");
      opt.value = q;
      dl.appendChild(opt);
    });
    document.body.appendChild(dl);
  }

  function syncPreferredServerUi(explicitPreferred = null) {
    const sel = $("chPreferredServerSelect");
    const list = $("chSourcesList");
    if (!sel || !list) return;

    const currentPref = explicitPreferred !== null
      ? String(explicitPreferred || "").trim()
      : String(sel.value || "").trim();
    const currentPrefLower = currentPref.toLowerCase();

    const cards = Array.from(list.querySelectorAll(".source-card"));
    const channelLabels = [];
    const seenLower = new Set();

    cards.forEach((card, idx) => {
      const lbl = (card.querySelector(".src-label")?.value || "").trim() || `Server ${idx + 1}`;
      const u = (card.querySelector(".src-url")?.value || "").trim();
      const qLabels = Array.from(card.querySelectorAll(".qual-label"))
        .map((i) => i.value.trim())
        .filter(Boolean);
      const keyLower = lbl.toLowerCase();
      if (!seenLower.has(keyLower)) {
        seenLower.add(keyLower);
        channelLabels.push({ label: lbl, url: u, qLabels });
      }
    });

    const otherAppServers = (cState.availableServers || []).filter(
      (srv) => srv && !seenLower.has(String(srv).trim().toLowerCase())
    );

    const optParts = [`<option value="">${escapeHtml(t("opt_preferred_auto"))}</option>`];

    if (channelLabels.length > 0) {
      optParts.push(`<optgroup label="${escapeHtml(t("grp_channel_servers"))}">`);
      channelLabels.forEach((item) => {
        const suffix = item.qLabels.length > 0 ? ` (${item.qLabels.join(", ")})` : "";
        optParts.push(`<option value="${escapeHtml(item.label)}">★ ${escapeHtml(item.label)}${escapeHtml(suffix)}</option>`);
      });
      optParts.push("</optgroup>");
    }

    if (otherAppServers.length > 0) {
      optParts.push(`<optgroup label="${escapeHtml(t("grp_all_app_servers"))}">`);
      otherAppServers.forEach((srv) => {
        optParts.push(`<option value="${escapeHtml(srv)}">${escapeHtml(srv)}</option>`);
      });
      optParts.push("</optgroup>");
    }

    // Preserve a previously saved custom value even if not in the list above
    const allOptionValues = new Set([
      "",
      ...channelLabels.map((c) => c.label.toLowerCase()),
      ...otherAppServers.map((s) => String(s).trim().toLowerCase())
    ]);
    if (currentPref && !allOptionValues.has(currentPrefLower)) {
      optParts.push(`<option value="${escapeHtml(currentPref)}">★ ${escapeHtml(currentPref)}</option>`);
    }

    sel.innerHTML = optParts.join("");
    const exactMatch = Array.from(sel.options).find(
      (o) => o.value.trim().toLowerCase() === currentPrefLower
    );
    sel.value = exactMatch ? exactMatch.value : "";

    const activeLower = sel.value.trim().toLowerCase();
    cards.forEach((card, idx) => {
      const lbl = ((card.querySelector(".src-label")?.value || "").trim() || `Server ${idx + 1}`).toLowerCase();
      const isPref = !!activeLower && lbl === activeLower;
      card.classList.toggle("is-preferred", isPref);
      const starBtn = card.querySelector(".btn-set-preferred");
      if (starBtn) {
        starBtn.classList.toggle("active", isPref);
        starBtn.textContent = isPref ? t("btn_is_first_choice") : t("btn_set_first_choice");
      }
    });
  }

  function addSourceQualityRow(qListEl, qLabel = "FHD", qUrl = "") {
    ensureQualityDatalist();
    const qRow = document.createElement("div");
    qRow.className = "quality-row";
    qRow.innerHTML = `
      <input type="text" class="qual-label" list="reyzoQualityPresets" placeholder="FHD / HD / SD" value="${escapeHtml(qLabel)}" />
      <input type="url" class="qual-url" dir="ltr" placeholder="${escapeHtml(t("ph_quality_url"))}" value="${escapeHtml(qUrl)}" />
      <button type="button" class="icon-btn btn-remove-qual" aria-label="Remove quality">✕</button>
    `;
    qRow.querySelector(".btn-remove-qual").addEventListener("click", () => {
      qRow.remove();
      syncPreferredServerUi();
    });
    qRow.querySelector(".qual-label").addEventListener("input", () => syncPreferredServerUi());
    qListEl.appendChild(qRow);
  }

  function addChannelSourceRow(label = "", url = "", qualities = []) {
    ensureQualityDatalist();
    const container = $("chSourcesList");
    const nextIdx = container.querySelectorAll(".source-card").length + 1;
    const card = document.createElement("div");
    card.className = "source-card";
    card.innerHTML = `
      <div class="source-card-head">
        <input type="text" class="src-label" placeholder="${escapeHtml(t("ph_source_name"))}" value="${escapeHtml(label || `Server ${nextIdx}`)}" />
        <button type="button" class="btn-set-preferred">${escapeHtml(t("btn_set_first_choice"))}</button>
        <button type="button" class="icon-btn btn-remove-src" aria-label="Remove">✕</button>
      </div>
      <input type="url" class="src-url" dir="ltr" placeholder="${escapeHtml(t("ph_source_default_url"))}" value="${escapeHtml(url)}" />
      <div class="source-qualities-box">
        <div class="source-qualities-head">
          <span class="source-qualities-label">${escapeHtml(t("lbl_source_qualities"))}</span>
          <button type="button" class="btn btn-ghost btn-xs btn-add-quality">${escapeHtml(t("btn_add_quality"))}</button>
        </div>
        <div class="source-qualities-list"></div>
      </div>
    `;
    const qList = card.querySelector(".source-qualities-list");
    const labelInput = card.querySelector(".src-label");
    labelInput.addEventListener("input", () => syncPreferredServerUi());
    card.querySelector(".btn-set-preferred").addEventListener("click", () => {
      const myLabel = (labelInput.value || "").trim() || `Server ${nextIdx}`;
      const sel = $("chPreferredServerSelect");
      const alreadySelected = sel && sel.value.trim().toLowerCase() === myLabel.toLowerCase();
      syncPreferredServerUi(alreadySelected ? "" : myLabel);
    });
    card.querySelector(".btn-remove-src").addEventListener("click", () => {
      card.remove();
      syncPreferredServerUi();
    });
    card.querySelector(".btn-add-quality").addEventListener("click", () => {
      const presets = ["4K", "FHD", "HD", "SD", "LOW"];
      const used = new Set(Array.from(qList.querySelectorAll(".qual-label")).map((i) => i.value.trim().toUpperCase()));
      const nextPreset = presets.find((p) => !used.has(p)) || "HD";
      addSourceQualityRow(qList, nextPreset, "");
      syncPreferredServerUi();
    });
    if (Array.isArray(qualities) && qualities.length > 0) {
      qualities.forEach((q) => {
        if (q && (q.url || q.label)) {
          addSourceQualityRow(qList, q.label || "HD", q.url || "");
        }
      });
    }
    container.appendChild(card);
    syncPreferredServerUi();
  }

  function openChannelModal(ch = null) {
    if (cState.categories.length === 0) {
      showToast(t("empty_categories"), "error");
      return;
    }
    populateCategoryDropdowns();
    $("chEditId").value = ch ? ch.id : "";
    $("chModalTitle").textContent = ch ? t("modal_ch_edit") : t("modal_ch_add");
    $("chNameInput").value = ch ? ch.name : "";
    $("chCategoryId").value = ch ? ch.categoryId : (cState.categories[0]?.id || "");
    $("chLogoInput").value = ch ? (ch.logoUrl || "") : "";
    $("chOrderInput").value = String(ch ? (ch.sortOrder ?? 0) : 0);
    $("chHiddenInput").checked = !!(ch && ch.isHidden);
    $("chBrokenInput").checked = !!(ch && ch.isBroken);

    const list = $("chSourcesList");
    list.innerHTML = "";
    const sources = ch && Array.isArray(ch.sources) && ch.sources.length > 0
      ? ch.sources
      : [{ label: "Server 1", url: "", qualities: [] }];
    sources.forEach((s) => addChannelSourceRow(s.label || "", s.url || "", Array.isArray(s.qualities) ? s.qualities : []));
    syncPreferredServerUi(ch ? (ch.preferredServer || "") : "");
    openModal("channelModal");
  }

  // ==================== 3A. GLOBAL VOD SERVERS ====================
  async function loadGlobalVodServers() {
    const tbody = $("vodGlobalServersTableBody");
    if (!tbody) return;
    tbody.innerHTML = `<tr><td colspan="4" class="empty-cell">...</td></tr>`;
    try {
      const res = await AdminApi.getConfig();
      const cfg = res.config || res || {};
      cState.vodGlobalServers = Array.isArray(cfg.vod_servers) ? cfg.vod_servers : [];
      renderGlobalVodServers();
    } catch (err) {
      tbody.innerHTML = `<tr><td colspan="4" class="empty-cell">${escapeHtml(err.message)}</td></tr>`;
      showToast(err.message, "error");
    }
  }

  async function saveGlobalVodServers(nextList, successMsg = "تم حفظ سيرفرات الأفلام والمسلسلات وتحديث التطبيق فوراً") {
    try {
      const normalized = nextList.map((s, idx) => ({
        id: s.id || `srv_${Date.now()}_${idx}`,
        name: s.name,
        movie_url_template: s.movie_url_template,
        tv_url_template: s.tv_url_template || s.movie_url_template,
        enabled: s.enabled !== false,
        is_default: !!s.is_default,
        priority: idx + 1,
        is_direct: !!s.is_direct
      }));
      const res = await AdminApi.saveConfig({ vod_servers: normalized });
      cState.vodGlobalServers = res?.config?.vod_servers || normalized;
      renderGlobalVodServers();
      showToast(successMsg, "success");
    } catch (err) {
      showToast(err.message, "error");
    }
  }

  function renderGlobalVodServers() {
    const tbody = $("vodGlobalServersTableBody");
    const countEl = $("vodGlobalServersCount");
    const isAdmin = canAdmin();
    const list = cState.vodGlobalServers || [];
    if (countEl) countEl.textContent = `${list.filter(s => s.enabled !== false).length} / ${list.length}`;
    if (!tbody) return;
    if (list.length === 0) {
      tbody.innerHTML = `<tr><td colspan="4" class="empty-cell">لا توجد سيرفرات مضافة — اضغط «+ إضافة سيرفر» أو «استعادة الافتراضي»</td></tr>`;
      return;
    }
    tbody.innerHTML = list.map((s, idx) => `
      <tr>
        <td data-label="الأولوية / الاسم">
          <div class="user-cell">
            <span class="user-cell-name" style="display:flex;align-items:center;gap:6px">
              <span class="mono" style="opacity:0.65">#${idx + 1}</span>
              <span>${escapeHtml(s.name)}</span>
              ${s.is_default ? `<span class="pref-server-pill" style="margin:0">★ الافتراضي #1</span>` : ""}
            </span>
            <span class="user-cell-meta mono">${escapeHtml(s.id)}</span>
          </div>
        </td>
        <td data-label="قالب الرابط" class="mono" dir="ltr" style="font-size:11.5px;max-width:340px;overflow-wrap:anywhere">
          <div>🎬 ${escapeHtml(s.movie_url_template || "")}</div>
          <div style="opacity:0.7;margin-top:2px">📺 ${escapeHtml(s.tv_url_template || "")}</div>
        </td>
        <td data-label="الحالة">
          <span class="status-badge ${s.enabled !== false ? "status-active" : "status-banned"}">
            ${s.enabled !== false ? "مفعّل" : "معطّل"}
          </span>
        </td>
        <td data-label="إجراءات">
          <div class="actions-cell">
            ${isAdmin ? `
              ${!s.is_default && s.enabled !== false ? `<button type="button" class="btn btn-primary btn-sm" data-gsrv-act="default" data-idx="${idx}">★ افتراضي #1</button>` : ""}
              ${idx > 0 ? `<button type="button" class="btn btn-ghost btn-sm" data-gsrv-act="up" data-idx="${idx}" title="أعلى">▲</button>` : ""}
              ${idx < list.length - 1 ? `<button type="button" class="btn btn-ghost btn-sm" data-gsrv-act="down" data-idx="${idx}" title="أسفل">▼</button>` : ""}
              <button type="button" class="btn btn-secondary btn-sm" data-gsrv-act="edit" data-idx="${idx}">${escapeHtml(t("btn_edit"))}</button>
              <button type="button" class="btn btn-ghost btn-sm" data-gsrv-act="toggle" data-idx="${idx}">${s.enabled !== false ? "تعطيل" : "تفعيل"}</button>
              <button type="button" class="btn btn-danger btn-sm" data-gsrv-act="delete" data-idx="${idx}">${escapeHtml(t("btn_delete"))}</button>
            ` : "—"}
          </div>
        </td>
      </tr>
    `).join("");
  }

  function openGlobalVodServerModal(srv = null) {
    $("vodGlobalSrvEditId").value = srv ? srv.id : "";
    $("vodGlobalSrvModalTitle").textContent = srv ? `تعديل السيرفر: ${srv.name}` : "إضافة سيرفر أفلام ومسلسلات";
    $("vodGlobalSrvName").value = srv ? srv.name : "";
    $("vodGlobalSrvMovieUrl").value = srv ? (srv.movie_url_template || "") : "";
    $("vodGlobalSrvTvUrl").value = srv ? (srv.tv_url_template || "") : "";
    $("vodGlobalSrvDefault").checked = !!(srv && srv.is_default);
    $("vodGlobalSrvEnabled").checked = srv ? (srv.enabled !== false) : true;

    const presetsWrap = $("vodGlobalSrvPresets");
    if (presetsWrap) {
      presetsWrap.innerHTML = VOD_SERVER_PRESETS.map((p, i) =>
        `<button type="button" class="btn btn-ghost btn-sm" data-gsrv-preset="${i}">${escapeHtml(p.name)}</button>`
      ).join("");
      presetsWrap.querySelectorAll("[data-gsrv-preset]").forEach((btn) => {
        btn.addEventListener("click", () => {
          const p = VOD_SERVER_PRESETS[Number(btn.getAttribute("data-gsrv-preset"))];
          if (!p) return;
          $("vodGlobalSrvName").value = p.name;
          $("vodGlobalSrvMovieUrl").value = p.movie;
          $("vodGlobalSrvTvUrl").value = p.tv;
        });
      });
    }
    openModal("vodGlobalServerModal");
  }

  // ==================== 3B. VOD OVERRIDES ====================
  async function loadVodOverrides() {
    const tbody = $("vodTableBody");
    if (!tbody) return;
    tbody.innerHTML = `<tr><td colspan="5" class="empty-cell">...</td></tr>`;
    try {
      const res = await AdminApi.listVodOverrides({
        q: $("vodSearchInput").value.trim(),
        media_type: $("vodTypeFilter").value
      });
      cState.vods = res.overrides || [];
      renderVodOverrides();
    } catch (err) {
      tbody.innerHTML = `<tr><td colspan="5" class="empty-cell">${escapeHtml(err.message)}</td></tr>`;
      showToast(err.message, "error");
    }
  }

  function renderVodOverrides() {
    const tbody = $("vodTableBody");
    const isAdmin = canAdmin();
    if (cState.vods.length === 0) {
      tbody.innerHTML = `<tr><td colspan="5" class="empty-cell">${escapeHtml(t("empty_vod"))}</td></tr>`;
      return;
    }
    tbody.innerHTML = cState.vods.map((v) => `
      <tr>
        <td data-label="${escapeHtml(t("col_vod_title"))}">
          <div class="user-cell">
            <span class="user-cell-name">${escapeHtml(v.title || `TMDB #${v.tmdbId}`)}</span>
            <span class="user-cell-meta">TMDB #${escapeHtml(v.tmdbId)} ${v.note ? `• ${escapeHtml(v.note)}` : ""}</span>
          </div>
        </td>
        <td data-label="${escapeHtml(t("col_vod_type"))}"><span class="role-badge ${v.mediaType === "tv" ? "role-mod" : "role-super"}">${escapeHtml(v.mediaType === "tv" ? t("type_tv") : t("type_movie"))}</span></td>
        <td data-label="${escapeHtml(t("col_vod_sources_subs"))}" class="mono">
          ▶ ${(v.customStreams || []).length} &nbsp;•&nbsp; CC ${(v.customSubtitles || []).length}
        </td>
        <td data-label="${escapeHtml(t("col_status"))}">
          <span class="status-badge ${v.isHidden ? "status-banned" : "status-active"}">
            ${escapeHtml(v.isHidden ? t("status_hidden") : t("status_visible"))}
          </span>
        </td>
        <td data-label="${escapeHtml(t("col_actions"))}">
          <div class="actions-cell">
            ${isAdmin ? `
              <button type="button" class="btn btn-secondary btn-sm" data-vod-act="edit" data-id="${v.id}">${escapeHtml(t("btn_edit"))}</button>
              <button type="button" class="btn btn-ghost btn-sm" data-vod-act="toggle" data-id="${v.id}">${escapeHtml(v.isHidden ? t("btn_show") : t("btn_hide"))}</button>
              <button type="button" class="btn btn-danger btn-sm" data-vod-act="delete" data-id="${v.id}">${escapeHtml(t("btn_delete"))}</button>
            ` : "—"}
          </div>
        </td>
      </tr>
    `).join("");
  }

  function addVodStreamRow(serverName = "", url = "", referer = "") {
    const container = $("vodStreamsList");
    if (!container) return;
    const row = document.createElement("div");
    row.className = "source-row-vod";
    row.innerHTML = `
      <input type="text" class="vod-srv-name" placeholder="REYZO VIP" value="${escapeHtml(serverName)}" />
      <input type="url" class="vod-srv-url" dir="ltr" placeholder="https://.../movie.m3u8" value="${escapeHtml(url)}" />
      <input type="text" class="vod-srv-ref" dir="ltr" placeholder="Referer (opt)" value="${escapeHtml(referer)}" />
      <button type="button" class="icon-btn btn-remove-src" aria-label="Remove">✕</button>
    `;
    row.querySelector(".btn-remove-src").addEventListener("click", () => row.remove());
    container.appendChild(row);
  }

  function addVodSubtitleRow(lang = "ar", label = "", url = "") {
    const container = $("vodSubtitlesList");
    if (!container) return;
    const normL = String(lang || "ar").toLowerCase();
    const row = document.createElement("div");
    row.className = "source-row-sub";
    row.innerHTML = `
      <select class="select-input vod-sub-lang">
        <option value="ar"${normL === "ar" ? " selected" : ""}>AR</option>
        <option value="fr"${normL === "fr" ? " selected" : ""}>FR</option>
        <option value="en"${normL === "en" ? " selected" : ""}>EN</option>
        <option value="es"${normL === "es" ? " selected" : ""}>ES</option>
        <option value="tr"${normL === "tr" ? " selected" : ""}>TR</option>
        <option value="de"${normL === "de" ? " selected" : ""}>DE</option>
      </select>
      <input type="text" class="vod-sub-label" placeholder="العربية / Français" value="${escapeHtml(label)}" />
      <input type="url" class="vod-sub-url" dir="ltr" placeholder="https://.../subtitle.srt" value="${escapeHtml(url)}" />
      <button type="button" class="icon-btn btn-remove-src" aria-label="Remove">✕</button>
    `;
    row.querySelector(".btn-remove-src").addEventListener("click", () => row.remove());
    container.appendChild(row);
  }

  function openVodModal(ov = null) {
    $("vodModalTitle").textContent = ov ? t("modal_vod_edit") : t("modal_vod_add");
    $("vodTmdbIdInput").value = ov ? ov.tmdbId : "";
    $("vodTmdbIdInput").readOnly = !!ov;
    $("vodTypeInput").value = ov ? ov.mediaType : "movie";
    $("vodTypeInput").disabled = !!ov;
    $("vodTitleInput").value = ov ? (ov.title || "") : "";
    $("vodHiddenInput").checked = !!(ov && ov.isHidden);
    $("vodNoteInput").value = ov ? (ov.note || "") : "";

    const list = $("vodStreamsList");
    if (list) {
      list.innerHTML = "";
      const streams = ov && Array.isArray(ov.customStreams) ? ov.customStreams : [];
      if (streams.length > 0) {
        streams.forEach((s) => addVodStreamRow(s.server_name || "", s.url || "", s.referer || ""));
      } else {
        // Always display 1 clean Movie Source row so fields are immediately visible
        addVodStreamRow("REYZO VIP 1", "", "");
      }
    }

    const subList = $("vodSubtitlesList");
    if (subList) {
      subList.innerHTML = "";
      const subs = ov && Array.isArray(ov.customSubtitles) ? ov.customSubtitles : [];
      if (subs.length > 0) {
        subs.forEach((s) => addVodSubtitleRow(s.lang || "ar", s.label || "", s.url || ""));
      } else {
        // Always display 1 clean Subtitle row so fields are immediately visible
        addVodSubtitleRow("ar", "العربية", "");
      }
    }
    openModal("vodModal");
  }

  // ==================== WIRE EVENTS ====================
  function bindEvents() {
    document.querySelectorAll("[data-content-tab]").forEach((btn) => {
      btn.addEventListener("click", () => switchSubtab(btn.getAttribute("data-content-tab")));
    });

    // Smart Import JSON or M3U into D1 (auto-strips separators, base64 logos, duplicates)
    $("btnImportJson")?.addEventListener("click", () => {
      const inp = $("importJsonFileInput");
      if (inp) {
        inp.value = "";
        inp.click();
      }
    });

    $("importJsonFileInput")?.addEventListener("change", async (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      const btn = $("btnImportJson");
      const replaceExisting = !!$("chkReplaceOnImport")?.checked;
      if (btn) btn.disabled = true;
      try {
        const text = await file.text();
        const isM3u = /\.m3u8?$/i.test(file.name) || text.trim().startsWith("#EXTM3U");
        let res;
        if (isM3u) {
          res = await AdminApi.importCatalogM3u(text, replaceExisting);
        } else {
          const parsed = JSON.parse(text);
          res = await AdminApi.importCatalogJson(parsed, replaceExisting);
        }
        const cs = res.cleaningStats || {};
        const reportEl = $("catalogCleanReport");
        if (reportEl) {
          reportEl.classList.remove("hidden");
          reportEl.textContent = `✓ Auto-organized ${res.importedCategories || 0} categories & ${res.importedChannels || 0} channels (sorted 1, 2, 3...) — Merged ${cs.mergedQualitySources || 0} multi-quality streams, cleaned ${cs.removedSeparators || 0} dividers, ${cs.removedDuplicates || 0} duplicates, ${cs.cleanedLogos || 0} bad logos.`;
        }
        showToast(t("toast_imported", { cats: res.importedCategories || 0, chs: res.importedChannels || 0 }), "success");
        await loadCategories();
        if (cState.subtab === "channels") await loadChannels();
      } catch (err) {
        showToast(err instanceof SyntaxError ? t("toast_invalid_json") : err.message, "error");
      } finally {
        if (btn) btn.disabled = false;
      }
    });

    // 1-Click Auto-Organize & Numeric Sort existing D1 catalog
    $("btnAutoOrganizeCatalog")?.addEventListener("click", async () => {
      const btn = $("btnAutoOrganizeCatalog");
      if (btn) btn.disabled = true;
      try {
        const res = await AdminApi.autoOrganizeCatalog();
        const cs = res.cleaningStats || {};
        const reportEl = $("catalogCleanReport");
        if (reportEl) {
          reportEl.classList.remove("hidden");
          reportEl.textContent = `✨ Organized into ${res.importedCategories || 0} categories & ${res.importedChannels || 0} channels (1, 2, 3...) — Merged ${cs.mergedQualitySources || 0} qualities, removed ${cs.removedSeparators || 0} dividers & ${cs.removedDuplicates || 0} duplicates.`;
        }
        showToast(t("toast_imported", { cats: res.importedCategories || 0, chs: res.importedChannels || 0 }), "success");
        await loadCategories();
        if (cState.subtab === "channels") await loadChannels();
      } catch (err) {
        showToast(err.message, "error");
      } finally {
        if (btn) btn.disabled = false;
      }
    });

    // Export full catalog JSON backup
    $("btnExportCatalog")?.addEventListener("click", async () => {
      const btn = $("btnExportCatalog");
      if (btn) btn.disabled = true;
      try {
        const res = await AdminApi.exportCatalog();
        const dateTag = new Date().toISOString().slice(0, 10);
        downloadJsonFile(`reyzo-catalog-${dateTag}.json`, {
          exportedAt: res.exportedAt,
          categories: res.categories || [],
          channels: res.channels || []
        });
        showToast(`✓ Exported ${(res.channels || []).length} channels`, "success");
      } catch (err) {
        showToast(err.message, "error");
      } finally {
        if (btn) btn.disabled = false;
      }
    });

    // Categories buttons
    $("btnAddCategory")?.addEventListener("click", () => openCategoryModal(null));
    $("btnReloadCategories")?.addEventListener("click", () => loadCategories());
    $("categoriesTableBody")?.addEventListener("click", async (e) => {
      const btn = e.target.closest("button[data-cat-act]");
      if (!btn) return;
      const act = btn.getAttribute("data-cat-act");
      const id = btn.getAttribute("data-id");
      const cat = cState.categories.find((x) => x.id === id);
      if (!cat) return;
      if (act === "edit") {
        openCategoryModal(cat);
      } else if (act === "toggle") {
        try {
          await AdminApi.updateCategory(id, { isHidden: !cat.isHidden });
          showToast(t("toast_cat_saved"), "success");
          loadCategories();
        } catch (err) { showToast(err.message, "error"); }
      } else if (act === "delete") {
        if (!window.confirm(t("confirm_delete_generic"))) return;
        try {
          await AdminApi.deleteCategory(id, false);
          showToast(t("toast_cat_deleted"), "success");
          loadCategories();
        } catch (err) { showToast(err.message, "error"); }
      }
    });

    $("categoryForm")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      const editId = $("catEditId").value.trim();
      const payload = {
        name: $("catNameInput").value.trim(),
        iconUrl: $("catIconInput").value.trim(),
        sortOrder: parseInt($("catOrderInput").value, 10) || 0,
        isHidden: $("catHiddenInput").checked
      };
      try {
        if (editId) await AdminApi.updateCategory(editId, payload);
        else await AdminApi.createCategory(payload);
        closeModal("categoryModal");
        showToast(t("toast_cat_saved"), "success");
        loadCategories();
      } catch (err) {
        showToast(err.message, "error");
      }
    });

    // Channels buttons & filters
    $("btnAddChannel")?.addEventListener("click", () => openChannelModal(null));
    $("btnAddChSource")?.addEventListener("click", () => addChannelSourceRow(`Server ${$("chSourcesList").children.length + 1}`, ""));
    $("btnReloadChannels")?.addEventListener("click", () => loadChannels());
    let chTimer = null;
    $("channelsSearchInput")?.addEventListener("input", () => {
      clearTimeout(chTimer);
      chTimer = setTimeout(() => { cState.chPage = 1; loadChannels(); }, 300);
    });
    $("channelsCatFilter")?.addEventListener("change", () => { cState.chPage = 1; loadChannels(); });
    $("channelsStatusFilter")?.addEventListener("change", () => { cState.chPage = 1; loadChannels(); });
    $("btnChannelsPrev")?.addEventListener("click", () => { if (cState.chPage > 1) { cState.chPage--; loadChannels(); } });
    $("btnChannelsNext")?.addEventListener("click", () => { if (cState.chPage < cState.chTotalPages) { cState.chPage++; loadChannels(); } });

    $("channelsTableBody")?.addEventListener("click", async (e) => {
      const btn = e.target.closest("button[data-ch-act]");
      if (!btn) return;
      const act = btn.getAttribute("data-ch-act");
      const id = btn.getAttribute("data-id");
      const ch = cState.channels.find((x) => x.id === id);
      if (!ch) return;
      if (act === "test") {
        const primaryUrl = ch.sources?.[0]?.url || "";
        if (!primaryUrl) {
          showToast("No stream URL found", "error");
          return;
        }
        btn.disabled = true;
        btn.textContent = "...";
        try {
          const r = await AdminApi.testUrl(primaryUrl);
          cState.streamHealth[ch.id] = { ok: !!r.ok, status: r.status || 0, latencyMs: r.latencyMs || 0 };
          showToast(r.ok ? `✓ ${ch.name}: HTTP ${r.status} (${r.latencyMs}ms)` : `✕ ${ch.name}: ${r.statusText || ("HTTP " + r.status)}`, r.ok ? "success" : "error");
          renderChannels({ page: cState.chPage, totalPages: cState.chTotalPages, total: cState.channels.length });
        } catch (err) {
          showToast(err.message, "error");
          btn.disabled = false;
          btn.textContent = `⚡ ${t("btn_test_stream")}`;
        }
      } else if (act === "edit") {
        openChannelModal(ch);
      } else if (act === "hide") {
        try {
          await AdminApi.updateChannel(id, { isHidden: !ch.isHidden });
          showToast(t("toast_ch_saved"), "success");
          loadChannels();
        } catch (err) { showToast(err.message, "error"); }
      } else if (act === "broken") {
        try {
          await AdminApi.updateChannel(id, { isBroken: !ch.isBroken });
          showToast(t("toast_ch_saved"), "success");
          loadChannels();
        } catch (err) { showToast(err.message, "error"); }
      } else if (act === "delete") {
        if (!window.confirm(t("confirm_delete_generic"))) return;
        try {
          await AdminApi.deleteChannel(id);
          showToast(t("toast_ch_deleted"), "success");
          loadChannels();
        } catch (err) { showToast(err.message, "error"); }
      }
    });

    $("chPreferredServerSelect")?.addEventListener("change", () => {
      syncPreferredServerUi($("chPreferredServerSelect")?.value || "");
    });

    $("channelForm")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      const editId = $("chEditId").value.trim();
      const sources = Array.from($("chSourcesList").querySelectorAll(".source-card")).map((card, idx) => {
        const label = card.querySelector(".src-label")?.value.trim() || `Server ${idx + 1}`;
        const baseUrl = card.querySelector(".src-url")?.value.trim() || "";
        const qualities = Array.from(card.querySelectorAll(".quality-row")).map((qRow, qIdx) => ({
          label: qRow.querySelector(".qual-label")?.value.trim() || `Q${qIdx + 1}`,
          url: qRow.querySelector(".qual-url")?.value.trim() || ""
        })).filter((q) => q.url);
        return {
          label,
          url: baseUrl || (qualities[0]?.url || ""),
          qualities
        };
      }).filter((s) => s.url);

      if (sources.length === 0) {
        showToast(t("err_need_source_url"), "error");
        return;
      }

      const payload = {
        name: $("chNameInput").value.trim(),
        categoryId: $("chCategoryId").value,
        logoUrl: $("chLogoInput").value.trim(),
        sortOrder: parseInt($("chOrderInput").value, 10) || 0,
        isHidden: $("chHiddenInput").checked,
        isBroken: $("chBrokenInput").checked,
        preferredServer: $("chPreferredServerSelect")?.value?.trim() || "",
        sources
      };
      try {
        if (editId) await AdminApi.updateChannel(editId, payload);
        else await AdminApi.createChannel(payload);
        closeModal("channelModal");
        showToast(t("toast_ch_saved"), "success");
        loadChannels();
      } catch (err) {
        showToast(err.message, "error");
      }
    });

    // VOD Overrides buttons & filters
    $("btnAddVod")?.addEventListener("click", () => openVodModal(null));
    $("btnAddVodStream")?.addEventListener("click", () => addVodStreamRow(`REYZO VIP ${($("vodStreamsList")?.children.length || 0) + 1}`, "", ""));
    $("btnAddVodSubtitle")?.addEventListener("click", () => addVodSubtitleRow("ar", "", ""));
    $("btnReloadVod")?.addEventListener("click", () => loadVodOverrides());
    let vodTimer = null;
    $("vodSearchInput")?.addEventListener("input", () => {
      clearTimeout(vodTimer);
      vodTimer = setTimeout(() => loadVodOverrides(), 300);
    });
    $("vodTypeFilter")?.addEventListener("change", () => loadVodOverrides());

    // Bulk Clear All Channels & Clear All Movies/Series (with Confirmation Modal)
    const openBulkClearConfirm = (targetType) => {
      const isCh = targetType === "channels";
      $("bulkClearTargetType").value = targetType;
      $("bulkClearModalTitle").textContent = isCh ? t("modal_clear_all_channels_title") : t("modal_clear_all_vod_title");
      $("bulkClearModalDesc").textContent = isCh ? t("modal_clear_all_channels_desc") : t("modal_clear_all_vod_desc");
      $("bulkClearIncludeCatsWrap")?.classList.toggle("hidden", !isCh);
      if ($("bulkClearIncludeCatsInput")) $("bulkClearIncludeCatsInput").checked = false;
      openModal("confirmBulkClearModal");
    };

    const runChannelsHealthCheck = async (autoHideBroken) => {
      const btn = $(autoHideBroken ? "btnHealthHideBroken" : "btnHealthCheckChannels");
      const banner = $("channelHealthBanner");
      const origText = btn ? btn.textContent : "";
      if (btn) { btn.disabled = true; btn.textContent = "⏳ ..."; }
      if (banner) {
        banner.classList.remove("hidden");
        banner.textContent = t("health_checking_msg");
      }
      try {
        const visibleIds = (cState.channels || []).map((c) => c.id).filter(Boolean).slice(0, 30);
        const res = await AdminApi.checkChannelsHealth({
          channelIds: visibleIds,
          autoHideBroken
        });
        const online = Number(res.onlineCount || 0);
        const broken = Number(res.brokenCount || 0);
        const avgMs = (res.results || []).filter(r => r.ok && r.latencyMs > 0);
        const meanMs = avgMs.length ? Math.round(avgMs.reduce((a, b) => a + b.latencyMs, 0) / avgMs.length) : 0;
        const summary = t("health_check_summary", { online, broken, ms: meanMs });
        if (banner) banner.textContent = summary;
        showToast(summary, broken > 0 ? "info" : "success");
        await loadChannels();
      } catch (err) {
        if (banner) banner.textContent = err.message;
        showToast(err.message, "error");
      } finally {
        if (btn) { btn.disabled = false; btn.textContent = origText; }
      }
    };
    $("btnHealthCheckChannels")?.addEventListener("click", () => runChannelsHealthCheck(false));
    $("btnHealthHideBroken")?.addEventListener("click", () => runChannelsHealthCheck(true));

    $("btnClearAllChannels")?.addEventListener("click", () => openBulkClearConfirm("channels"));
    $("btnClearAllVod")?.addEventListener("click", () => openBulkClearConfirm("vod"));

    $("confirmBulkClearForm")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      const targetType = $("bulkClearTargetType").value;
      const submitBtn = $("btnConfirmBulkClear");
      if (submitBtn) submitBtn.disabled = true;
      try {
        if (targetType === "channels") {
          const includeCats = !!$("bulkClearIncludeCatsInput")?.checked;
          const res = await AdminApi.clearAllChannels(includeCats);
          closeModal("confirmBulkClearModal");
          showToast(t("toast_channels_cleared", { chs: res.deletedChannels || 0 }), "success");
          cState.chPage = 1;
          await loadCategories();
          await loadChannels();
        } else {
          const res = await AdminApi.clearAllVodOverrides();
          closeModal("confirmBulkClearModal");
          showToast(t("toast_vod_cleared", { count: res.deletedCount || 0 }), "success");
          await loadVodOverrides();
        }
      } catch (err) {
        showToast(err.message, "error");
      } finally {
        if (submitBtn) submitBtn.disabled = false;
      }
    });

    $("vodTableBody")?.addEventListener("click", async (e) => {
      const btn = e.target.closest("button[data-vod-act]");
      if (!btn) return;
      const act = btn.getAttribute("data-vod-act");
      const id = parseInt(btn.getAttribute("data-id"), 10);
      const ov = cState.vods.find((x) => x.id === id);
      if (!ov) return;
      if (act === "edit") {
        openVodModal(ov);
      } else if (act === "toggle") {
        try {
          await AdminApi.updateVodOverride(id, { isHidden: !ov.isHidden });
          showToast(t("toast_vod_saved"), "success");
          loadVodOverrides();
        } catch (err) { showToast(err.message, "error"); }
      } else if (act === "delete") {
        if (!window.confirm(t("confirm_delete_generic"))) return;
        try {
          await AdminApi.deleteVodOverride(id);
          showToast(t("toast_vod_deleted"), "success");
          loadVodOverrides();
        } catch (err) { showToast(err.message, "error"); }
      }
    });

    $("vodForm")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      const customStreams = Array.from($("vodStreamsList").querySelectorAll(".source-row-vod")).map((row, idx) => ({
        server_name: row.querySelector(".vod-srv-name").value.trim() || `REYZO VIP ${idx + 1}`,
        url: row.querySelector(".vod-srv-url").value.trim(),
        referer: row.querySelector(".vod-srv-ref").value.trim(),
        is_direct: true
      })).filter((s) => s.url);

      const customSubtitles = Array.from(($("vodSubtitlesList")?.querySelectorAll(".source-row-sub") || [])).map((row) => ({
        lang: row.querySelector(".vod-sub-lang")?.value || "ar",
        label: row.querySelector(".vod-sub-label")?.value.trim() || "",
        url: row.querySelector(".vod-sub-url")?.value.trim() || ""
      })).filter((s) => s.url);

      const payload = {
        tmdbId: $("vodTmdbIdInput").value.trim(),
        mediaType: $("vodTypeInput").value,
        title: $("vodTitleInput").value.trim(),
        isHidden: $("vodHiddenInput").checked,
        note: $("vodNoteInput").value.trim(),
        customStreams,
        customSubtitles
      };
      try {
        await AdminApi.saveVodOverride(payload);
        closeModal("vodModal");
        showToast(t("toast_vod_saved"), "success");
        loadVodOverrides();
      } catch (err) {
        showToast(err.message, "error");
      }
    });

    // Bulk Stream Server / Host Replacement Modal
    $("btnBulkReplaceServer")?.addEventListener("click", async () => {
      $("bulkOldPrefixInput").value = "";
      $("bulkNewPrefixInput").value = "";
      $("bulkResetBrokenInput").checked = true;
      const hostsEl = $("bulkDetectedHosts");
      if (hostsEl) hostsEl.textContent = "...";
      openModal("bulkServerModal");
      try {
        const res = await AdminApi.listChannelHosts();
        const hosts = res.hosts || [];
        if (hosts.length > 0) {
          $("bulkOldPrefixInput").value = hosts[0].origin;
          if (hostsEl) {
            hostsEl.textContent = hosts.map((h) => `${h.origin} (${h.count})`).join(" • ");
          }
        } else if (hostsEl) {
          hostsEl.textContent = "—";
        }
      } catch (_) {
        if (hostsEl) hostsEl.textContent = "—";
      }
    });

    $("bulkServerForm")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      const oldPrefix = $("bulkOldPrefixInput").value.trim();
      const newPrefix = $("bulkNewPrefixInput").value.trim();
      const resetBroken = $("bulkResetBrokenInput").checked;
      if (!oldPrefix || !newPrefix) return;
      const submitBtn = e.target.querySelector('button[type="submit"]');
      if (submitBtn) submitBtn.disabled = true;
      try {
        const res = await AdminApi.bulkReplaceServer(oldPrefix, newPrefix, resetBroken);
        closeModal("bulkServerModal");
        showToast(
          t("toast_bulk_server_replaced", { chs: res.updatedChannels || 0, srcs: res.updatedSources || 0 }),
          "success"
        );
        loadChannels();
      } catch (err) {
        showToast(err.message, "error");
      } finally {
        if (submitBtn) submitBtn.disabled = false;
      }
    });

    // Global VOD Servers Manager Events
    $("btnReloadGlobalVodServers")?.addEventListener("click", () => loadGlobalVodServers());
    $("btnAddGlobalVodServer")?.addEventListener("click", () => openGlobalVodServerModal(null));
    $("btnResetGlobalVodServers")?.addEventListener("click", async () => {
      const defaults = VOD_SERVER_PRESETS.slice(0, 8).map((p, idx) => ({
        id: p.name.toLowerCase().replace(/[^a-z0-9]+/g, "_"),
        name: p.name,
        movie_url_template: p.movie,
        tv_url_template: p.tv,
        enabled: true,
        is_default: idx === 0,
        priority: idx + 1,
        is_direct: false
      }));
      await saveGlobalVodServers(defaults, "تمت استعادة السيرفرات الافتراضية");
    });

    $("vodGlobalServersTableBody")?.addEventListener("click", async (e) => {
      const btn = e.target.closest("[data-gsrv-act]");
      if (!btn) return;
      const act = btn.getAttribute("data-gsrv-act");
      const idx = Number(btn.getAttribute("data-idx"));
      const list = (cState.vodGlobalServers || []).map(s => ({ ...s }));
      if (!Number.isInteger(idx) || idx < 0 || idx >= list.length) return;

      if (act === "edit") {
        openGlobalVodServerModal(list[idx]);
      } else if (act === "default") {
        list.forEach((s, i) => { s.is_default = (i === idx); });
        const chosen = list.splice(idx, 1)[0];
        chosen.enabled = true;
        chosen.is_default = true;
        list.unshift(chosen);
        await saveGlobalVodServers(list, `تم تعيين «${chosen.name}» كالسيرفر الافتراضي الأول (#1)`);
      } else if (act === "up" && idx > 0) {
        [list[idx - 1], list[idx]] = [list[idx], list[idx - 1]];
        await saveGlobalVodServers(list, "تم تحديث ترتيب السيرفرات");
      } else if (act === "down" && idx < list.length - 1) {
        [list[idx + 1], list[idx]] = [list[idx], list[idx + 1]];
        await saveGlobalVodServers(list, "تم تحديث ترتيب السيرفرات");
      } else if (act === "toggle") {
        list[idx].enabled = list[idx].enabled === false;
        if (!list[idx].enabled) list[idx].is_default = false;
        await saveGlobalVodServers(list, list[idx].enabled ? "تم تفعيل السيرفر" : "تم تعطيل السيرفر");
      } else if (act === "delete") {
        const removed = list.splice(idx, 1)[0];
        await saveGlobalVodServers(list, `تم حذف السيرفر «${removed?.name || ""}»`);
      }
    });

    $("vodGlobalServerForm")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      const editId = $("vodGlobalSrvEditId").value.trim();
      const name = $("vodGlobalSrvName").value.trim();
      const movieUrl = $("vodGlobalSrvMovieUrl").value.trim();
      const tvUrl = $("vodGlobalSrvTvUrl").value.trim() || movieUrl;
      const isDefault = $("vodGlobalSrvDefault").checked;
      const enabled = $("vodGlobalSrvEnabled").checked;
      if (!name || !movieUrl) return;

      const list = (cState.vodGlobalServers || []).map(s => ({ ...s }));
      if (isDefault) list.forEach(s => { s.is_default = false; });

      const existingIdx = editId ? list.findIndex(s => s.id === editId) : -1;
      const entry = {
        id: editId || `${name.toLowerCase().replace(/[^a-z0-9]+/g, "_").slice(0, 24)}_${Date.now().toString(36).slice(-4)}`,
        name,
        movie_url_template: movieUrl,
        tv_url_template: tvUrl,
        enabled: isDefault ? true : enabled,
        is_default: isDefault,
        priority: existingIdx >= 0 ? list[existingIdx].priority : (list.length + 1),
        is_direct: false
      };
      if (existingIdx >= 0) {
        list[existingIdx] = entry;
        if (isDefault) {
          list.splice(existingIdx, 1);
          list.unshift(entry);
        }
      } else if (isDefault) {
        list.unshift(entry);
      } else {
        list.push(entry);
      }
      closeModal("vodGlobalServerModal");
      await saveGlobalVodServers(list, `تم حفظ السيرفر «${name}» وتحديث التطبيق`);
    });
  }

  return {
    bindEvents,
    getSubtab: () => cState.subtab,
    load(targetSub = null) {
      const isAdmin = canAdmin();
      ["btnImportJson", "btnAutoOrganizeCatalog", "btnBulkReplaceServer", "btnExportCatalog", "btnAddCategory", "btnAddChannel", "btnClearAllChannels", "btnAddVod", "btnClearAllVod", "btnAddGlobalVodServer", "btnResetGlobalVodServers"].forEach((id) => {
        const el = $(id);
        if (el) el.classList.toggle("hidden", !isAdmin);
      });
      switchSubtab(targetSub || cState.subtab, { notify: false });
    }
  };
}
