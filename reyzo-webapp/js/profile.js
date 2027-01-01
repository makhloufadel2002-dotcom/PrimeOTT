/**
 * REYZO TV WEB — Auth (Login / Register + Referral Code / Google / Forgot OTP),
 * OLED Profile & Settings, Anti-Cheat Blue Verified Invite Sheet, and 9:16 Wrapped Story PNG Generator!
 */
import { CONFIG } from "./config.js";
import { ReyzoApi } from "./api.js";
import {
  State, setAuthSession, logoutUser, computeCinephileStats,
  pullCloudProgress, performHeartbeat, showToast, openModal
} from "./state.js";
import { escHtml, getLang, setLang, t, tr, verifiedBadgeHtml, verifiedPillHtml } from "./i18n.js";

// ==================== 1. AUTH MODAL (LOGIN / REGISTER / GOOGLE / OTP RESET) ====================
export function openAuthModal(initialMode = "login") {
  let mode = initialMode;
  const { body, close } = openModal(`<div id="authSlot"></div>`, { size: "narrow" });

  const renderAuth = () => {
    const slot = body.querySelector("#authSlot");
    if (mode === "forgot") {
      slot.innerHTML = `
        <h2 style="font-size:1.25rem;font-weight:800;margin-bottom:8px">${escHtml(t("auth_reset_title"))}</h2>
        <p style="font-size:0.82rem;color:var(--text-muted);margin-bottom:14px">${escHtml(tr("أدخل بريدك الإلكتروني وسنرسل لك رمز تحقق من 6 أرقام", "Entrez votre e-mail pour recevoir un code à 6 chiffres", "Enter your email to receive a 6-digit verification code"))}</p>
        <div id="fpStep1" style="display:flex;flex-direction:column;gap:10px">
          <input id="fpIdent" class="input" placeholder="${escHtml(t("auth_email_or_user"))}" />
          <button id="fpSendBtn" type="button" class="btn btn-primary btn-block">${escHtml(t("auth_send_otp"))}</button>
        </div>
        <div id="fpStep2" class="hidden" style="display:flex;flex-direction:column;gap:10px;margin-top:10px">
          <input id="fpOtp" class="input" placeholder="${escHtml(t("auth_otp_code"))}" />
          <input id="fpNewPass" type="password" class="input" placeholder="${escHtml(t("auth_new_pass"))}" />
          <button id="fpResetBtn" type="button" class="btn btn-emerald btn-block">${escHtml(t("common_save"))}</button>
        </div>
        <button id="fpBack" type="button" class="btn btn-glass btn-sm btn-block" style="margin-top:12px">← ${escHtml(t("common_sign_in"))}</button>`;

      let resolvedEmail = "";
      slot.querySelector("#fpBack").onclick = () => { mode = "login"; renderAuth(); };
      slot.querySelector("#fpSendBtn").onclick = async (e) => {
        const val = slot.querySelector("#fpIdent").value.trim();
        if (!val) return;
        e.currentTarget.disabled = true;
        try {
          const r = await ReyzoApi.forgotPassword(val);
          resolvedEmail = r.email || val;
          slot.querySelector("#fpStep2").classList.remove("hidden");
          showToast(tr("تم إرسال رمز التحقق إلى بريدك ✓", "Code envoyé par e-mail ✓", "Verification code sent to email ✓"), "success");
        } catch (err) {
          showToast(err.message, "error");
        } finally {
          e.currentTarget.disabled = false;
        }
      };
      slot.querySelector("#fpResetBtn").onclick = async () => {
        const code = slot.querySelector("#fpOtp").value.trim();
        const np = slot.querySelector("#fpNewPass").value;
        if (code.length < 4 || np.length < 6) return showToast(tr("أدخل الرمز وكلمة مرور من 6 أحرف+", "Code et mot de passe 6+ caractères requis", "Enter code & 6+ char password"), "error");
        try {
          await ReyzoApi.resetPassword(resolvedEmail, code, np);
          showToast(tr("تم تغيير كلمة المرور بنجاح ✓", "Mot de passe mis à jour ✓", "Password updated ✓"), "success");
          mode = "login";
          renderAuth();
        } catch (err) {
          showToast(err.message, "error");
        }
      };
      return;
    }

    const isReg = mode === "register";
    const storedRef = sessionStorage.getItem("reyzo_web_ref") || "";
    slot.innerHTML = `
      <div style="text-align:center;margin-bottom:16px">
        <img src="https://reyzo-api.reyzo-app.workers.dev/assets/reyzo-logo.png" alt="" style="width:52px;height:52px;border-radius:14px;margin:0 auto 10px" />
        <h2 style="font-size:1.3rem;font-weight:800">${escHtml(t("auth_welcome"))}</h2>
      </div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-bottom:14px">
        <button type="button" id="authTabLogin" class="chip ${!isReg ? "active" : ""}" style="justify-content:center;height:38px">${escHtml(t("common_sign_in"))}</button>
        <button type="button" id="authTabReg" class="chip ${isReg ? "active" : ""}" style="justify-content:center;height:38px">${escHtml(t("common_sign_up"))}</button>
      </div>
      <form id="authForm" style="display:flex;flex-direction:column;gap:10px">
        ${isReg ? `
          <input id="aFull" class="input" placeholder="${escHtml(t("auth_fullname"))}" required />
          <input id="aUser" class="input" placeholder="${escHtml(t("auth_username"))}" required />
          <input id="aEmail" type="email" class="input" placeholder="${escHtml(t("auth_email"))}" required />
          <input id="aPass" type="password" class="input" placeholder="${escHtml(t("auth_password"))}" required />
          <input id="aRef" class="input" value="${escHtml(storedRef)}" placeholder="${escHtml(t("auth_ref_code"))}" />` : `
          <input id="aIdent" class="input" placeholder="${escHtml(t("auth_email_or_user"))}" required />
          <input id="aPass" type="password" class="input" placeholder="${escHtml(t("auth_password"))}" required />`}
        <button type="submit" id="authSubmitBtn" class="btn btn-primary btn-block">${escHtml(isReg ? t("common_sign_up") : t("common_sign_in"))}</button>
      </form>
      ${!isReg ? `<button type="button" id="authForgotBtn" class="section-more" style="display:block;margin:10px auto 0">${escHtml(t("auth_forgot"))}</button>` : ""}
      <div style="display:flex;align-items:center;gap:10px;margin:14px 0;color:var(--text-muted);font-size:0.78rem">
        <span style="flex:1;height:1px;background:var(--border)"></span>
        <span>${escHtml(tr("أو", "OU", "OR"))}</span>
        <span style="flex:1;height:1px;background:var(--border)"></span>
      </div>
      <div id="googleBtnWrap" style="display:flex;justify-content:center;min-height:44px"></div>`;

    slot.querySelector("#authTabLogin").onclick = () => { mode = "login"; renderAuth(); };
    slot.querySelector("#authTabReg").onclick = () => { mode = "register"; renderAuth(); };
    slot.querySelector("#authForgotBtn")?.addEventListener("click", () => { mode = "forgot"; renderAuth(); });

    slot.querySelector("#authForm").addEventListener("submit", async (e) => {
      e.preventDefault();
      const btn = slot.querySelector("#authSubmitBtn");
      btn.disabled = true;
      try {
        let res;
        if (isReg) {
          res = await ReyzoApi.register({
            fullName: slot.querySelector("#aFull").value.trim(),
            username: slot.querySelector("#aUser").value.trim().replace(/^@+/, ""),
            email: slot.querySelector("#aEmail").value.trim(),
            password: slot.querySelector("#aPass").value,
            referralCode: slot.querySelector("#aRef").value.trim().replace(/^@+/, "")
          });
        } else {
          res = await ReyzoApi.login(slot.querySelector("#aIdent").value.trim(), slot.querySelector("#aPass").value);
        }
        if (res.success && res.token && res.user) {
          setAuthSession(res.token, res.user);
          showToast(tr(`مرحباً ${res.user.fullName || res.user.username} ✓`, `Bienvenue ${res.user.fullName || res.user.username} ✓`, `Welcome ${res.user.fullName || res.user.username} ✓`), "success");
          close();
          pullCloudProgress();
          performHeartbeat();
          renderProfileTab();
        }
      } catch (err) {
        showToast(err.message, "error");
      } finally {
        btn.disabled = false;
      }
    });

    // Google Identity Services Official Sign-In Button (respects active app language!)
    if (window.google?.accounts?.id) {
      try {
        window.google.accounts.id.initialize({
          client_id: CONFIG.GOOGLE_WEB_CLIENT_ID,
          ux_mode: "popup",
          callback: async (resp) => {
            if (!resp?.credential) return;
            try {
              const r = await ReyzoApi.googleAuth(resp.credential);
              if (r.success && r.token && r.user) {
                setAuthSession(r.token, r.user);
                showToast(tr("تم تسجيل الدخول عبر Google ✓", "Connecté avec Google ✓", "Signed in with Google ✓"), "success");
                close();
                pullCloudProgress();
                performHeartbeat();
                renderProfileTab();
              }
            } catch (err) {
              showToast(err.message, "error");
            }
          }
        });
        window.google.accounts.id.renderButton(slot.querySelector("#googleBtnWrap"), {
          theme: "filled_black",
          size: "large",
          shape: "pill",
          width: 280,
          locale: getLang()
        });
      } catch (_) {}
    }
  };
  renderAuth();
}

// ==================== 2. ACCOUNT & SETTINGS TAB ====================
export function renderProfileTab() {
  const view = document.getElementById("view-profile");
  if (!view) return;
  const user = State.user;
  const isGuest = State.isGuest || !user;
  const displayName = isGuest ? tr("وضع الزائر", "Mode Invité", "Guest Mode") : (user.fullName || user.username);
  const handle = isGuest ? "guest" : user.username;
  const stats = computeCinephileStats();
  const hrsText = stats.totalWatchMinutes >= 60 ? `${Math.floor(stats.totalWatchMinutes / 60)}h ${stats.totalWatchMinutes % 60}m` : `${stats.totalWatchMinutes}m`;

  view.innerHTML = `
    <div class="container page-pad">
      <div class="profile-shell">
        <!-- Centered OLED Profile Hero Card -->
        <div class="profile-hero-card">
          ${!isGuest ? `<button id="btnEditProfile" type="button" class="btn btn-glass btn-xs" style="position:absolute;top:16px;inset-inline-end:16px">✎ ${escHtml(tr("تعديل", "Modifier", "Edit"))}</button>` : ""}
          <div id="profileAvatarClick" class="profile-avatar-big" title="${escHtml(tr("تغيير صورة البروفايل", "Changer la photo", "Change Avatar"))}">
            ${(!isGuest && user.avatarBase64) ? `<img src="data:image/jpeg;base64,${user.avatarBase64}" alt="" />` : escHtml(displayName.slice(0, 1).toUpperCase())}
          </div>
          <input id="avatarFileInput" type="file" accept="image/*" class="hidden" />
          <h1 style="font-size:1.35rem;font-weight:800;display:flex;align-items:center;gap:6px">
            ${escHtml(displayName)} ${!isGuest ? verifiedBadgeHtml(!!user.isVerified, user.verifiedBadge) : ""}
          </h1>
          <button id="btnCopyHandle" type="button" class="chip" dir="ltr" style="height:28px;font-size:0.78rem">@${escHtml(handle)} ❐</button>
          ${!isGuest ? verifiedPillHtml(!!user.isVerified, user.verifiedBadge) : `
            <div style="display:flex;gap:8px;margin-top:6px">
              <button id="btnProfLogin" type="button" class="btn btn-primary btn-sm">${escHtml(t("common_sign_in"))}</button>
              <button id="btnProfReg" type="button" class="btn btn-glass btn-sm">${escHtml(t("common_sign_up"))}</button>
            </div>`}

          <div class="stats-strip">
            <div class="stat-tile" id="tileProfFav"><div class="stat-num">${State.favorites.length}</div><div class="stat-lbl">${escHtml(t("profile_favorites"))}</div></div>
            <div class="stat-tile" id="tileProfHist"><div class="stat-num">${State.history.length}</div><div class="stat-lbl">${escHtml(t("profile_history"))}</div></div>
            <div class="stat-tile" id="tileProfFriends"><div class="stat-num">${State.friends.length}</div><div class="stat-lbl">${escHtml(t("profile_friends"))}</div></div>
          </div>
        </div>

        <!-- Redesigned OLED Cinephile Hub Bento Card (1:1 Android v4.0.1!) -->
        <div class="cinephile-card">
          <div id="profCineHeader" style="display:flex;justify-content:space-between;align-items:center;cursor:pointer">
            <div>
              <div style="font-weight:800;font-size:0.96rem">${escHtml(t("profile_cine_hub"))}</div>
              <div style="font-size:0.76rem;color:var(--text-muted)">${escHtml(t("profile_cine_sub"))}</div>
            </div>
            <span class="chip" style="height:28px;font-size:0.76rem">${escHtml(hrsText)}</span>
          </div>
          <div style="display:flex;gap:6px;flex-wrap:wrap">
            ${stats.badges.map((b) => `<span class="chip" style="height:26px;font-size:0.72rem">${escHtml(b)}</span>`).join("")}
          </div>
          <div style="height:1px;background:var(--border)"></div>
          <div class="bento-actions">
            <button type="button" id="btnGenStory" class="bento-tile">
              <span class="bento-icon-circle" style="color:#FF4D57">↗</span>
              <span>${escHtml(t("profile_story"))}</span>
            </button>
            <button type="button" id="btnOpenInviteSheet" class="bento-tile" style="color:#7DD3FC">
              <span class="bento-icon-circle">${verifiedBadgeHtml(true, "blue")}</span>
              <span>${escHtml(t("profile_invite"))}</span>
            </button>
            <button type="button" id="btnOpenTop3" class="bento-tile">
              <span class="bento-icon-circle" style="color:#FBBF24">★</span>
              <span>${escHtml(t("profile_top3"))}</span>
            </button>
          </div>
        </div>

        <!-- Card 1: Preferences -->
        <div style="font-size:0.76rem;font-weight:800;color:var(--text-muted);padding:0 6px">${escHtml(t("profile_settings_pref"))}</div>
        <div class="settings-group">
          <button type="button" id="rowSetLang" class="settings-row">
            <div><div class="settings-row-title">${escHtml(t("profile_lang"))}</div><div class="settings-row-sub">${getLang() === "ar" ? "العربية" : (getLang() === "fr" ? "Français" : "English")}</div></div>
            <span style="color:var(--text-muted)">›</span>
          </button>
          <button type="button" id="rowSetFont" class="settings-row">
            <div><div class="settings-row-title">${escHtml(t("profile_font"))}</div><div class="settings-row-sub">${escHtml(localStorage.getItem("reyzo_web_font") || "Default")}</div></div>
            <span style="color:var(--text-muted)">›</span>
          </button>
        </div>

        <!-- Card 2: Account & Social -->
        <div style="font-size:0.76rem;font-weight:800;color:var(--text-muted);padding:0 6px">${escHtml(t("profile_settings_account"))}</div>
        <div class="settings-group">
          <button type="button" id="rowOpenFriends" class="settings-row">
            <div><div class="settings-row-title">${escHtml(t("friends_title"))}</div><div class="settings-row-sub">${State.friends.length} ${escHtml(t("profile_friends"))}</div></div>
            <span style="color:var(--text-muted)">›</span>
          </button>
          <button type="button" id="rowOpenAi" class="settings-row">
            <div><div class="settings-row-title">✦ ${escHtml(t("ai_title"))}</div><div class="settings-row-sub">${escHtml(t("ai_subtitle"))}</div></div>
            <span style="color:var(--text-muted)">›</span>
          </button>
        </div>

        <!-- Card 3: Support & Android App -->
        <div style="font-size:0.76rem;font-weight:800;color:var(--text-muted);padding:0 6px">${escHtml(t("profile_settings_support"))}</div>
        <div class="settings-group">
          <a href="${escHtml(State.telegramUrl)}" target="_blank" rel="noopener" class="settings-row">
            <div><div class="settings-row-title">${escHtml(t("profile_telegram"))}</div><div class="settings-row-sub">${escHtml(State.telegramUrl)}</div></div>
            <span style="color:var(--text-muted)">↗</span>
          </a>
          <a href="${CONFIG.ANDROID_DOWNLOAD_SITE}" target="_blank" rel="noopener" class="settings-row">
            <div><div class="settings-row-title">${escHtml(t("profile_android_apk"))}</div><div class="settings-row-sub">reyzo-tv.pages.dev</div></div>
            <span style="color:var(--text-muted)">↗</span>
          </a>
        </div>

        ${!isGuest ? `<button id="btnLogout" type="button" class="btn btn-danger-outline btn-block">${escHtml(t("profile_logout"))}</button>` : ""}
        <div style="text-align:center;font-size:0.76rem;color:var(--text-muted);padding-bottom:10px">REYZO TV • ${CONFIG.APP_VERSION}</div>
      </div>
    </div>`;

  view.querySelector("#btnProfLogin")?.addEventListener("click", () => openAuthModal("login"));
  view.querySelector("#btnProfReg")?.addEventListener("click", () => openAuthModal("register"));
  view.querySelector("#btnCopyHandle")?.addEventListener("click", () => {
    navigator.clipboard?.writeText(handle).catch(() => {});
    showToast(`@${handle} ${t("common_copied")}`, "success");
  });
  view.querySelector("#tileProfFav")?.addEventListener("click", () => window.ReyzoApp.switchTab("mylist"));
  view.querySelector("#tileProfHist")?.addEventListener("click", () => window.ReyzoApp.switchTab("mylist"));
  view.querySelector("#tileProfFriends")?.addEventListener("click", () => window.ReyzoApp.openFriendsModal());
  view.querySelector("#rowOpenFriends")?.addEventListener("click", () => window.ReyzoApp.openFriendsModal());
  view.querySelector("#rowOpenAi")?.addEventListener("click", () => window.ReyzoApp.openAiModal());
  view.querySelector("#profCineHeader")?.addEventListener("click", () => {
    if (!isGuest) window.ReyzoApp.openPublicProfile(user.username);
  });
  view.querySelector("#btnGenStory")?.addEventListener("click", generateAndShareWrappedStoryPng);
  view.querySelector("#btnOpenInviteSheet")?.addEventListener("click", openInviteBlueBadgeModal);
  view.querySelector("#btnOpenTop3")?.addEventListener("click", () => window.ReyzoApp.openTopPicksEditor());
  view.querySelector("#btnLogout")?.addEventListener("click", () => { logoutUser(); renderProfileTab(); });

  // Avatar Upload & Compression (160x160 JPEG -> /user/avatar)
  const avInput = view.querySelector("#avatarFileInput");
  view.querySelector("#profileAvatarClick")?.addEventListener("click", () => { if (!isGuest) avInput?.click(); });
  avInput?.addEventListener("change", (e) => {
    const file = e.target.files?.[0];
    if (!file || isGuest) return;
    const img = new Image();
    img.onload = async () => {
      const c = document.createElement("canvas");
      c.width = 160; c.height = 160;
      const ctx = c.getContext("2d");
      const side = Math.min(img.width, img.height);
      ctx.drawImage(img, (img.width - side) / 2, (img.height - side) / 2, side, side, 0, 0, 160, 160);
      const b64 = c.toDataURL("image/jpeg", 0.72).split(",")[1];
      await ReyzoApi.uploadAvatar(user.username, b64).catch(() => {});
      State.user.avatarBase64 = b64;
      setAuthSession(State.token, State.user);
      showToast(tr("تم تحديث صورة البروفايل ✓", "Photo mise à jour ✓", "Avatar updated ✓"), "success");
      renderProfileTab();
    };
    img.src = URL.createObjectURL(file);
  });

  // Edit display name modal
  view.querySelector("#btnEditProfile")?.addEventListener("click", () => {
    const { body, close } = openModal(`
      <h3 style="font-weight:800;margin-bottom:12px">${escHtml(tr("تعديل الاسم الظاهر", "Modifier le nom", "Edit Display Name"))}</h3>
      <input id="epName" class="input" value="${escHtml(user.fullName || user.username)}" style="margin-bottom:12px" />
      <button id="epSave" type="button" class="btn btn-primary btn-block">${escHtml(t("common_save"))}</button>`, { size: "narrow" });
    body.querySelector("#epSave").onclick = async () => {
      const nm = body.querySelector("#epName").value.trim();
      if (!nm) return;
      try {
        const res = await ReyzoApi.updateProfile({ email: user.email, username: user.username, fullName: nm });
        State.user.fullName = nm;
        setAuthSession(res.token || State.token, State.user);
        showToast("✓", "success");
        close();
        renderProfileTab();
      } catch (err) { showToast(err.message, "error"); }
    };
  });

  // Language Picker
  view.querySelector("#rowSetLang")?.addEventListener("click", () => {
    const { body, close } = openModal(`
      <h3 style="font-weight:800;margin-bottom:12px">${escHtml(t("profile_lang"))}</h3>
      <div style="display:flex;flex-direction:column;gap:8px">
        <button type="button" class="btn ${getLang() === "ar" ? "btn-primary" : "btn-glass"}" data-sl="ar">العربية (RTL)</button>
        <button type="button" class="btn ${getLang() === "fr" ? "btn-primary" : "btn-glass"}" data-sl="fr">Français</button>
        <button type="button" class="btn ${getLang() === "en" ? "btn-primary" : "btn-glass"}" data-sl="en">English</button>
      </div>`, { size: "narrow" });
    body.querySelectorAll("[data-sl]").forEach((b) => {
      b.onclick = () => {
        setLang(b.getAttribute("data-sl"));
        close();
        window.ReyzoApp.rerenderCurrentTab();
      };
    });
  });

  // Font Picker
  view.querySelector("#rowSetFont")?.addEventListener("click", () => {
    const { body, close } = openModal(`
      <h3 style="font-weight:800;margin-bottom:12px">${escHtml(t("profile_font"))}</h3>
      <div style="display:flex;flex-direction:column;gap:8px">
        <button type="button" class="btn btn-glass" data-sf="">Default (Cairo / Jakarta)</button>
        <button type="button" class="btn btn-glass" data-sf="font-cairo">Cairo Cinema</button>
        <button type="button" class="btn btn-glass" data-sf="font-modern">Modern Sans</button>
        <button type="button" class="btn btn-glass" data-sf="font-classic">Classic Editorial</button>
      </div>`, { size: "narrow" });
    body.querySelectorAll("[data-sf]").forEach((b) => {
      b.onclick = () => {
        const cls = b.getAttribute("data-sf");
        document.body.classList.remove("font-cairo", "font-modern", "font-classic");
        if (cls) document.body.classList.add(cls);
        localStorage.setItem("reyzo_web_font", cls || "Default");
        close();
        renderProfileTab();
      };
    });
  });
}

// ==================== 3. INVITE & EARN 30-DAY BLUE VERIFIED BADGE (ANTI-CHEAT) ====================
export async function openInviteBlueBadgeModal() {
  if (State.isGuest || !State.user) {
    showToast(tr("سجّل دخولك أولاً للحصول على كود الدعوة", "Connectez-vous d'abord", "Sign in first"), "error");
    openAuthModal();
    return;
  }
  const { body } = openModal(`
    <div style="text-align:center;display:flex;flex-direction:column;align-items:center;gap:12px">
      <div style="width:66px;height:66px;border-radius:50%;background:var(--blue-soft);border:1px solid rgba(29,155,240,0.45);display:flex;align-items:center;justify-content:center">
        ${verifiedBadgeHtml(true, "blue", "vbadge-lg")}
      </div>
      <h2 style="font-size:1.22rem;font-weight:800">${escHtml(tr("ادعُ أصدقاءك واحصل على التوثيق الأزرق", "Invitez vos amis & obtenez le Badge Bleu", "Invite Friends & Earn Blue Verified"))}</h2>
      <p style="font-size:0.82rem;color:var(--text-muted);line-height:1.6">${escHtml(tr("تُحتسب النقطة فقط عند تسجيل صديقك حساباً جديداً داخل التطبيق باستخدام كودك. عند 5 حسابات مسجّلة تحصل على شارة التوثيق الزرقاء المؤقتة لمدة 30 يوماً.", "Un point est validé uniquement lorsqu'un ami crée un compte avec votre code. À 5 inscriptions, recevez le badge vérifié bleu temporaire (30 jours).", "Points count only when a friend registers a real account with your code. Reach 5 signups for a 30-day Temporary Blue Verified Badge."))}</p>
      <div id="invProgBox" style="width:100%;padding:14px;border-radius:14px;background:rgba(255,255,255,0.04);border:1px solid rgba(29,155,240,0.3);text-align:start">
        <div style="display:flex;justify-content:space-between;align-items:center">
          <strong id="invProgText" style="font-size:0.86rem">${escHtml(t("common_loading"))}</strong>
          <span id="invProgChip" class="chip" style="height:24px;font-size:0.74rem;color:#7dd3fc">0 / 5</span>
        </div>
        <div id="invExpiryNote" class="hidden" style="font-size:0.76rem;color:#38bdf8;margin-top:4px"></div>
        <div style="height:8px;border-radius:999px;background:rgba(255,255,255,0.12);margin-top:10px;overflow:hidden">
          <div id="invProgFill" style="height:100%;width:6%;background:linear-gradient(90deg,#1D9BF0,#38BDF8);border-radius:999px"></div>
        </div>
      </div>

      <div style="width:100%;padding:12px 14px;border-radius:14px;background:rgba(29,155,240,0.08);border:1px solid rgba(29,155,240,0.32);display:flex;justify-content:space-between;align-items:center">
        <div style="text-align:start">
          <div style="font-size:0.72rem;color:var(--text-muted)">${escHtml(tr("كود الدعوة الخاص بك", "Votre code d'invitation", "Your Invite Code"))}</div>
          <strong id="invCodeVal" style="color:#7dd3fc;font-size:1.05rem">@${escHtml(State.user.username)}</strong>
        </div>
        <button id="btnCopyInvCode" type="button" class="btn btn-blue btn-xs">${escHtml(tr("نسخ الكود", "Copier", "Copy Code"))}</button>
      </div>

      <div style="width:100%;display:grid;grid-template-columns:1fr 1.3fr;gap:8px">
        <button id="btnCopyInvLink" type="button" class="btn btn-glass btn-sm">${escHtml(tr("نسخ الرابط", "Copier le lien", "Copy Link"))}</button>
        <button id="btnShareInvLink" type="button" class="btn btn-blue btn-sm">${escHtml(tr("مشاركة الدعوة", "Partager", "Share Invite"))}</button>
      </div>

      <div id="invClaimWrap" class="hidden" style="width:100%;padding-top:10px;border-top:1px solid var(--border);text-align:start">
        <div style="font-size:0.78rem;color:var(--text-muted);margin-bottom:6px">${escHtml(tr("هل دعاك صديق؟ أدخل كوده هنا", "Invité par un ami ? Entrez son code", "Invited by a friend? Enter their code"))}</div>
        <div style="display:flex;gap:8px">
          <input id="invClaimIn" class="input" style="height:40px" placeholder="@username" />
          <button id="invClaimBtn" type="button" class="btn btn-glass btn-sm" style="height:40px">${escHtml(tr("تأكيد", "Valider", "Apply"))}</button>
        </div>
      </div>
    </div>`, { size: "narrow" });

  let inviteCode = State.user.username;
  let shareUrl = `${CONFIG.ANDROID_DOWNLOAD_SITE}/?ref=${encodeURIComponent(inviteCode)}`;

  body.querySelector("#btnCopyInvCode").onclick = () => {
    navigator.clipboard?.writeText(inviteCode).catch(() => {});
    showToast(`@${inviteCode} ${t("common_copied")}`, "success");
  };
  body.querySelector("#btnCopyInvLink").onclick = () => {
    navigator.clipboard?.writeText(shareUrl).catch(() => {});
    showToast(t("common_copied"), "success");
  };
  body.querySelector("#btnShareInvLink").onclick = () => {
    const msg = tr(
      `حمّل تطبيق REYZO TV وسجّل حسابك بكود الدعوة (@${inviteCode}):\n${shareUrl}`,
      `Télécharge REYZO TV et crée ton compte avec mon code (@${inviteCode}) :\n${shareUrl}`,
      `Get REYZO TV and sign up with my invite code (@${inviteCode}):\n${shareUrl}`
    );
    navigator.clipboard?.writeText(msg).catch(() => {});
    if (navigator.share) navigator.share({ title: "REYZO TV", text: msg, url: shareUrl }).catch(() => {});
    showToast(t("common_copied"), "success");
  };

  body.querySelector("#invClaimBtn").onclick = async () => {
    const code = body.querySelector("#invClaimIn").value.trim().replace(/^@+/, "");
    if (code.length < 2) return;
    try {
      const res = await ReyzoApi.claimReferralCode(code);
      body.querySelector("#invClaimWrap").classList.add("hidden");
      showToast(tr(`تم احتساب الدعوة لـ @${res.inviterUsername} ✓`, `Parrainage validé pour @${res.inviterUsername} ✓`, `Invite credited to @${res.inviterUsername} ✓`), "success");
    } catch (err) {
      showToast(err.code || err.message, "error");
    }
  };

  try {
    const st = await ReyzoApi.getMyReferrals();
    inviteCode = st.inviteCode || State.user.username;
    shareUrl = st.shareUrl || shareUrl;
    const goal = Number(st.referralGoal || 5);
    const cnt = Number(st.referralCount || 0);
    body.querySelector("#invCodeVal").textContent = `@${inviteCode}`;
    body.querySelector("#invProgChip").textContent = `${cnt} / ${goal}`;
    body.querySelector("#invProgFill").style.width = `${Math.max(5, Math.min(100, Math.round((cnt / goal) * 100)))}%`;
    body.querySelector("#invProgText").textContent = cnt >= goal
      ? tr(`مبروك! أكملت ${cnt} تسجيلات حقيقية ✓`, `Bravo ! ${cnt} inscriptions validées ✓`, `Unlocked! ${cnt} verified signups ✓`)
      : tr(`متبقي ${goal - cnt} تسجيلات للتوثيق الأزرق (30 يوم)`, `Plus que ${goal - cnt} inscriptions pour le Badge Bleu (30j)`, `${goal - cnt} more signups for Blue Verified (30d)`);
    if (st.isTemporaryBadge && st.daysRemaining > 0) {
      const exp = body.querySelector("#invExpiryNote");
      exp.textContent = tr(`✓ شارة التوثيق الزرقاء المؤقتة مفعّلة • متبقي ${st.daysRemaining} يوماً`, `✓ Badge Bleu temporaire actif • ${st.daysRemaining} jours restants`, `✓ Temporary Blue Verified active • ${st.daysRemaining} days left`);
      exp.classList.remove("hidden");
    }
    if (st.canClaimCode) body.querySelector("#invClaimWrap").classList.remove("hidden");
  } catch (_) {}
}

// ==================== 4. 9:16 REYZO WRAPPED STORY CARD PNG GENERATOR ====================
export async function generateAndShareWrappedStoryPng() {
  const w = 1080, h = 1920;
  const c = document.createElement("canvas");
  c.width = w; c.height = h;
  const ctx = c.getContext("2d");

  const bg = ctx.createLinearGradient(0, 0, w, h);
  bg.addColorStop(0, "#0B0D14");
  bg.addColorStop(0.52, "#140912");
  bg.addColorStop(1, "#06070B");
  ctx.fillStyle = bg;
  ctx.fillRect(0, 0, w, h);

  const glow = ctx.createRadialGradient(w / 2, 340, 20, w / 2, 340, 520);
  glow.addColorStop(0, "rgba(229,9,20,0.34)");
  glow.addColorStop(1, "rgba(229,9,20,0)");
  ctx.fillStyle = glow;
  ctx.fillRect(0, 0, w, h);

  ctx.strokeStyle = "rgba(255,255,255,0.14)";
  ctx.lineWidth = 3;
  ctx.beginPath();
  ctx.roundRect(42, 42, w - 84, h - 84, 52);
  ctx.stroke();

  ctx.textAlign = "center";
  ctx.fillStyle = "#E50914";
  ctx.font = "800 56px 'Plus Jakarta Sans', sans-serif";
  ctx.fillText("REYZO TV", w / 2, 180);

  ctx.fillStyle = "#FDE68A";
  ctx.font = "700 28px 'Plus Jakarta Sans', sans-serif";
  ctx.fillText("✦ CINEPHILE WRAPPED ✦", w / 2, 245);

  const user = State.user;
  const name = (!State.isGuest && user) ? (user.fullName || user.username) : "Reyzo Cinephile";
  const handle = (!State.isGuest && user) ? `@${user.username}` : "Reyzo Member";
  const stats = computeCinephileStats();

  // Avatar Circle
  ctx.beginPath();
  ctx.arc(w / 2, 460, 130, 0, Math.PI * 2);
  ctx.fillStyle = "#1E293B";
  ctx.fill();
  ctx.lineWidth = 10;
  ctx.strokeStyle = user?.isVerified ? (user.verifiedBadge === "staff" ? "#E50914" : (user.verifiedBadge === "gold" ? "#F59E0B" : "#1D9BF0")) : "#E50914";
  ctx.stroke();

  ctx.fillStyle = "#FFFFFF";
  ctx.font = "800 108px 'Plus Jakarta Sans', sans-serif";
  ctx.fillText(name.slice(0, 1).toUpperCase(), w / 2, 498);

  ctx.font = "800 56px 'Cairo', 'Plus Jakarta Sans', sans-serif";
  ctx.fillText(name.slice(0, 22), w / 2, 690);
  ctx.fillStyle = "#94A3B8";
  ctx.font = "500 32px 'Plus Jakarta Sans', sans-serif";
  ctx.fillText(handle, w / 2, 742);

  // 3 Stat Tiles
  const hrs = stats.totalWatchMinutes >= 60 ? `${Math.floor(stats.totalWatchMinutes / 60)}h` : `${stats.totalWatchMinutes}m`;
  const metrics = [
    [hrs, tr("ساعات المشاهدة", "Heures", "Watch Time"), "#FDE047"],
    [String(stats.moviesWatched + stats.seriesWatched), tr("تمت مشاهدتها", "Titres vus", "Watched"), "#FF6B73"],
    [String(stats.favoritesCount), tr("المفضلة", "Favoris", "Favorites"), "#7DD3FC"]
  ];
  const tileW = 292, tileH = 215, gap = 24, startX = (w - (tileW * 3 + gap * 2)) / 2;
  metrics.forEach(([val, lbl, col], idx) => {
    const x = startX + idx * (tileW + gap);
    ctx.fillStyle = "rgba(255,255,255,0.08)";
    ctx.beginPath();
    ctx.roundRect(x, 830, tileW, tileH, 32);
    ctx.fill();
    ctx.fillStyle = col;
    ctx.font = "800 60px 'Plus Jakarta Sans', sans-serif";
    ctx.fillText(val, x + tileW / 2, 938);
    ctx.fillStyle = "#CBD5E1";
    ctx.font = "600 24px 'Cairo', 'Plus Jakarta Sans', sans-serif";
    ctx.fillText(lbl, x + tileW / 2, 996);
  });

  // Badges
  let cy = 1165;
  stats.badges.slice(0, 3).forEach((b) => {
    ctx.fillStyle = "rgba(229,9,20,0.18)";
    ctx.beginPath();
    ctx.roundRect(180, cy, w - 360, 74, 999);
    ctx.fill();
    ctx.fillStyle = "#FFFFFF";
    ctx.font = "700 30px 'Cairo', 'Plus Jakarta Sans', sans-serif";
    ctx.fillText(b, w / 2, cy + 48);
    cy += 94;
  });

  // Footer
  ctx.fillStyle = "rgba(255,255,255,0.06)";
  ctx.beginPath();
  ctx.roundRect(96, h - 250, w - 192, 148, 32);
  ctx.fill();
  ctx.fillStyle = "#FFFFFF";
  ctx.font = "700 32px 'Cairo', 'Plus Jakarta Sans', sans-serif";
  ctx.fillText(tr("شاهد مجاناً معي على REYZO TV", "Regarde gratuitement sur REYZO TV", "Watch free with me on REYZO TV"), w / 2, h - 185);
  ctx.fillStyle = "#7DD3FC";
  ctx.font = "700 34px 'Plus Jakarta Sans', sans-serif";
  ctx.fillText("reyzo-tv.pages.dev", w / 2, h - 134);

  const dataUrl = c.toDataURL("image/png");
  const { body } = openModal(`
    <div style="text-align:center;display:flex;flex-direction:column;align-items:center;gap:14px">
      <h3 style="font-weight:800">✨ Reyzo Wrapped (9:16)</h3>
      <img src="${dataUrl}" alt="Reyzo Wrapped" style="max-height:58vh;border-radius:16px;border:1px solid var(--border)" />
      <div style="display:flex;gap:10px;width:100%">
        <a href="${dataUrl}" download="reyzo-wrapped-9x16.png" class="btn btn-primary" style="flex:1">⬇ ${escHtml(tr("حفظ الصورة PNG", "Télécharger PNG", "Download PNG"))}</a>
      </div>
    </div>`, { size: "narrow" });
  void body;
}
