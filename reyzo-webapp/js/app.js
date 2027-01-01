/**
 * REYZO TV WEB — Application Bootloader, Router & Deep-Link Controller
 */
import { ReyzoApi } from "./api.js";
import {
  State, applyLiveConfig, updateHeaderUserChip, pullCloudProgress,
  startHeartbeatLoop, onState, showToast
} from "./state.js";
import { getLang, setLang, tr } from "./i18n.js";
import { renderHome, renderMyList, openSearchModal, openContentDetail } from "./home.js";
import { renderLiveTv, loadLiveCatalog, playLiveChannel, stopLivePlayer, openMatchCenterModal } from "./livetv.js";
import { renderWatchTab, createRoomOnServer, joinRoomByCode } from "./watch.js";
import { openAiModal, openReelsOverlay, openFriendsModal, openPublicProfileModal, openTopPicksEditorModal, openNotificationsModal } from "./social.js";
import { openAuthModal, renderProfileTab } from "./profile.js";

function switchTab(tab) {
  if (!["home", "livetv", "watch", "mylist", "profile"].includes(tab)) tab = "home";
  if (State.activeTab === "livetv" && tab !== "livetv") stopLivePlayer();
  State.activeTab = tab;

  document.querySelectorAll(".app-view").forEach((s) => s.classList.toggle("active", s.id === `view-${tab}`));
  document.querySelectorAll("[data-tab]").forEach((b) => b.classList.toggle("active", b.getAttribute("data-tab") === tab));
  window.scrollTo({ top: 0, behavior: "instant" });

  if (tab === "home") {
    const view = document.getElementById("view-home");
    if (!view.dataset.loaded) { view.dataset.loaded = "1"; renderHome(); }
  } else if (tab === "livetv") {
    renderLiveTv();
  } else if (tab === "watch") {
    renderWatchTab();
  } else if (tab === "mylist") {
    renderMyList();
  } else if (tab === "profile") {
    renderProfileTab();
  }
}

function rerenderCurrentTab() {
  const homeEl = document.getElementById("view-home");
  if (homeEl) delete homeEl.dataset.loaded;
  updateHeaderUserChip();
  switchTab(State.activeTab);
}

// Global bridge for cross-module interactions
window.ReyzoApp = {
  switchTab,
  rerenderCurrentTab,
  openDetail: openContentDetail,
  openAuthModal,
  openAiModal,
  openFriendsModal,
  openPublicProfile: openPublicProfileModal,
  openTopPicksEditor: openTopPicksEditorModal,
  openMatchCenter: openMatchCenterModal,
  openReels: openReelsOverlay,
  joinRoomCode: (code) => { switchTab("watch"); joinRoomByCode(code); },
  openLiveChannelById: async (id) => {
    await loadLiveCatalog();
    switchTab("livetv");
    const ch = State.liveChannels.find((c) => String(c.id) === String(id));
    if (ch) setTimeout(() => playLiveChannel(ch), 120);
  },
  startWatchPartyWithVod: async (item) => {
    if (State.isGuest) {
      showToast(tr("سجّل دخولك لإنشاء غرفة مشاهدة جماعية", "Connectez-vous pour créer une salle", "Sign in to start a Watch Party"), "error");
      openAuthModal();
      return;
    }
    switchTab("watch");
    await createRoomOnServer({
      roomName: tr(`غرفة ${State.user.fullName || State.user.username}`, `Salle de ${State.user.fullName || State.user.username}`, `${State.user.fullName || State.user.username}'s Room`),
      media: { id: item.id, title: item.title, poster: item.posterUrl || "", isMovie: true, streamUrl: "" }
    });
  },
  startWatchPartyWithChannel: async (ch, streamUrl) => {
    if (State.isGuest) {
      showToast(tr("سجّل دخولك لإنشاء غرفة مشاهدة جماعية", "Connectez-vous pour créer une salle", "Sign in to start a Watch Party"), "error");
      openAuthModal();
      return;
    }
    stopLivePlayer();
    switchTab("watch");
    await createRoomOnServer({
      roomName: tr(`غرفة ${State.user.fullName || State.user.username}`, `Salle de ${State.user.fullName || State.user.username}`, `${State.user.fullName || State.user.username}'s Room`),
      media: { id: ch.id, title: ch.name, poster: ch.logo_url || "", isMovie: false, streamUrl: streamUrl || "" }
    });
  }
};

async function boot() {
  // Restore language & font
  setLang(getLang());
  const savedFont = localStorage.getItem("reyzo_web_font");
  if (savedFont && savedFont !== "Default") document.body.classList.add(savedFont);

  // Capture ?ref= code if user arrived via a friend's invite link
  const params = new URLSearchParams(window.location.search);
  const refParam = (params.get("ref") || "").trim().replace(/^@+/, "");
  if (refParam) sessionStorage.setItem("reyzo_web_ref", refParam);

  // Header scroll glass
  window.addEventListener("scroll", () => {
    document.getElementById("topHeader")?.classList.toggle("scrolled", window.scrollY > 24);
  }, { passive: true });

  // Bind navigation & top header triggers
  document.querySelectorAll("[data-tab]").forEach((btn) => {
    btn.addEventListener("click", () => switchTab(btn.getAttribute("data-tab")));
  });
  document.getElementById("btnBrandHome")?.addEventListener("click", () => switchTab("home"));
  document.getElementById("btnOpenSearch")?.addEventListener("click", openSearchModal);
  document.getElementById("btnOpenReels")?.addEventListener("click", openReelsOverlay);
  document.getElementById("btnOpenMatches")?.addEventListener("click", openMatchCenterModal);
  document.getElementById("btnOpenNotifs")?.addEventListener("click", openNotificationsModal);
  document.getElementById("fabReyzoAi")?.addEventListener("click", () => openAiModal());

  document.getElementById("btnHeaderLang")?.addEventListener("click", () => {
    const order = ["ar", "fr", "en"];
    const next = order[(order.indexOf(getLang()) + 1) % order.length];
    setLang(next);
    rerenderCurrentTab();
  });

  document.getElementById("btnHeaderAuth")?.addEventListener("click", () => {
    if (State.isGuest) openAuthModal("login");
    else switchTab("profile");
  });

  document.getElementById("btnDismissAnnouncement")?.addEventListener("click", () => {
    const txt = document.getElementById("announcementText")?.textContent || "";
    sessionStorage.setItem("reyzo_dismissed_ann", txt);
    document.getElementById("announcementStrip")?.classList.add("hidden");
  });

  document.getElementById("btnRetryMaintenance")?.addEventListener("click", async () => {
    const cfg = await ReyzoApi.getAppConfig().catch(() => null);
    if (cfg) applyLiveConfig(cfg);
  });

  document.getElementById("btnAcceptRoomInvite")?.addEventListener("click", () => {
    const inv = State.currentPendingInvite;
    document.getElementById("roomInviteBanner")?.classList.add("hidden");
    if (inv) {
      sessionStorage.setItem(`dismiss_inv_${inv.inviteId}`, "1");
      if (State.user?.username) ReyzoApi.dismissRoomInvite(State.user.username, inv.inviteId).catch(() => {});
      switchTab("watch");
      joinRoomByCode(inv.roomCode);
    }
  });

  document.getElementById("btnDismissRoomInvite")?.addEventListener("click", () => {
    const inv = State.currentPendingInvite;
    document.getElementById("roomInviteBanner")?.classList.add("hidden");
    if (inv) {
      sessionStorage.setItem(`dismiss_inv_${inv.inviteId}`, "1");
      if (State.user?.username) ReyzoApi.dismissRoomInvite(State.user.username, inv.inviteId).catch(() => {});
    }
  });

  onState("auth", () => {
    if (State.activeTab === "watch") renderWatchTab();
    if (State.activeTab === "profile") renderProfileTab();
  });

  updateHeaderUserChip();

  // Fetch initial live config + Live TV catalog in background + render Home immediately
  ReyzoApi.getAppConfig().then(applyLiveConfig).catch(() => {});
  loadLiveCatalog();
  switchTab("home");

  if (!State.isGuest) {
    pullCloudProgress();
  }
  startHeartbeatLoop();

  // Handle Deep Links (?join=CODE, ?movie=ID, ?tv=ID)
  const joinCode = (params.get("join") || params.get("code") || "").trim().toUpperCase();
  const movieParam = (params.get("movie") || "").trim();
  const tvParam = (params.get("tv") || "").trim();
  if (joinCode && joinCode.length >= 4) {
    switchTab("watch");
    joinRoomByCode(joinCode);
  } else if (movieParam) {
    openContentDetail(movieParam, false);
  } else if (tvParam) {
    openContentDetail(tvParam, true);
  }
}

document.addEventListener("DOMContentLoaded", boot);
