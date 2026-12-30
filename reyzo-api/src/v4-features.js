/**
 * REYZO TV v4.0.0 — Mega Features Backend Module (Zero-KV on D1 + DO)
 * Covers:
 *  1) Match Predictions & Weekly Leaderboard (/api/matches/*)
 *  2) Cloud Continue Watching Sync (/api/progress*)
 *  3) Smart Community Subtitles Cache (/api/subtitles/*)
 *  4) Public Profile Card + Rich Presence ("Now Watching" & Top 3 Picks) (/api/profile/*)
 *  5) Invite & Earn VIP Referrals (/api/referrals/* & /api/admin/referrals)
 *  6) Auto Stream Health Checker (/api/admin/channels/health-check)
 */

function safeJsonParse(str, fallback) {
  if (!str || typeof str !== "string") return fallback;
  try {
    return JSON.parse(str);
  } catch (_) {
    return fallback;
  }
}

export function isVerificationActive(row, now = Date.now()) {
  if (!row || !row.is_verified) return false;
  const exp = Number(row.verified_expires_at || 0);
  if (exp > 0 && exp < now) return false;
  return true;
}

function normalizeBadge(isVerified, raw) {
  if (!isVerified) return "";
  const s = (raw || "blue").toString().toLowerCase().trim();
  return ["blue", "gold", "staff"].includes(s) ? s : "blue";
}

async function resolveUserKeyFromRequest(request, env, url, body, helpers) {
  const { extractAuthClaims, cleanKey, cleanEmail } = helpers;
  const claims = await extractAuthClaims(request, env);
  let uKey = cleanKey(claims?.username || body?.username || body?.userKey || url.searchParams.get("user") || "");
  const email = cleanEmail(claims?.email || body?.email || url.searchParams.get("email") || "");
  if (uKey || email) {
    const row = await env.DB.prepare(
      "SELECT id, username, email, full_name, role, is_banned, is_verified, verified_badge, verified_expires_at, invited_by, created_at FROM users WHERE LOWER(username) = ? OR (email != '' AND LOWER(email) = ?) LIMIT 1"
    ).bind(uKey || "__none__", email || uKey || "__none__").first().catch(() => null);
    if (row && row.username) {
      return { userKey: cleanKey(row.username), userRow: row, claims };
    }
  }
  return { userKey: uKey, userRow: null, claims };
}

/**
 * Analytics-only download attribution: NEVER awards referral points on link clicks/downloads!
 * Real referral points are awarded ONLY when a new unique user registers an account in the app.
 */
export async function recordReferralDownload(env, refCodeRaw, ipHash, now) {
  if (!env.DB || !refCodeRaw) return;
  const refKey = refCodeRaw.toString().trim().replace(/^@+/, "").toLowerCase().replace(/[^a-z0-9._-]/g, "").slice(0, 40);
  if (!refKey || refKey.length < 2) return;
  try {
    const owner = await env.DB.prepare(
      "SELECT id, username FROM users WHERE LOWER(username) = ? LIMIT 1"
    ).bind(refKey).first();
    if (!owner) return;
    const canonRef = owner.username.toLowerCase();
    if (ipHash) {
      const dup = await env.DB.prepare(
        "SELECT id FROM referral_events WHERE referrer_key = ? AND ip_hash = ? AND event_type = 'download' LIMIT 1"
      ).bind(canonRef, ipHash).first();
      if (dup && dup.id) return;
    }
    await env.DB.prepare(
      "INSERT INTO referral_events (referrer_key, ip_hash, event_type, target_user_key, device_id, created_at) VALUES (?, ?, 'download', '', '', ?)"
    ).bind(canonRef, ipHash || "", now).run();
  } catch (_) {}
}

/**
 * Anti-cheat verified account signup credit:
 * - Only real registered accounts (never Guests)
 * - Cannot self-refer
 * - Each account can only claim 1 inviter once, within 7 days of creation
 * - Device fingerprint (device_id) & IP deduplication prevent multi-account farming
 * - At 5 real signups, grants a 30-day Temporary Blue Verified Badge (never Gold VIP, never downgrades permanent badges)
 */
async function loadReferralRewardPolicy(db) {
  let goal = 5;
  let rewardDays = 30;
  try {
    const rows = await db.prepare(
      "SELECT key, value FROM app_config WHERE key IN ('referral_badge_goal', 'referral_badge_duration_days')"
    ).all();
    for (const r of (rows.results || [])) {
      if (r.key === "referral_badge_goal") {
        const g = parseInt(r.value, 10);
        if (!Number.isNaN(g)) goal = Math.max(1, Math.min(50, g));
      } else if (r.key === "referral_badge_duration_days") {
        const d = parseInt(r.value, 10);
        if (!Number.isNaN(d)) rewardDays = Math.max(0, Math.min(365, d));
      }
    }
  } catch (_) {}
  return { goal, rewardDays };
}

export async function creditVerifiedReferralSignup(env, inviterCodeRaw, inviteeRow, deviceIdRaw, ipHash, now = Date.now()) {
  if (!env.DB || !inviterCodeRaw || !inviteeRow || !inviteeRow.id) {
    return { ok: false, code: "INVALID_INPUT" };
  }
  const refKey = inviterCodeRaw.toString().trim().replace(/^@+/, "").toLowerCase().replace(/[^a-z0-9._-]/g, "").slice(0, 40);
  const inviteeKey = (inviteeRow.username || "").toString().trim().toLowerCase();
  if (!refKey || refKey.length < 2) return { ok: false, code: "INVALID_CODE" };
  if (refKey === inviteeKey) return { ok: false, code: "SELF_REFERRAL" };

  if (inviteeRow.invited_by && String(inviteeRow.invited_by).trim() !== "") {
    return { ok: false, code: "ALREADY_CLAIMED" };
  }
  const createdAt = Number(inviteeRow.created_at || now);
  if (createdAt > 0 && (now - createdAt) > 7 * 86400 * 1000) {
    return { ok: false, code: "ACCOUNT_TOO_OLD" };
  }

  const inviter = await env.DB.prepare(
    "SELECT id, username, email, is_verified, verified_badge, verified_expires_at, COALESCE(referral_count, 0) AS referral_count FROM users WHERE LOWER(username) = ? AND COALESCE(is_banned, 0) = 0 LIMIT 1"
  ).bind(refKey).first();
  if (!inviter || !inviter.id) return { ok: false, code: "CODE_NOT_FOUND" };
  if (inviter.id === inviteeRow.id || (inviter.email && inviteeRow.email && inviter.email.toLowerCase() === inviteeRow.email.toLowerCase())) {
    return { ok: false, code: "SELF_REFERRAL" };
  }

  const canonInviter = inviter.username.toLowerCase();
  const deviceId = (deviceIdRaw || "").toString().trim().slice(0, 80);

  // Anti-cheat 1: This user never triggered a signup event before
  const dupTarget = await env.DB.prepare(
    "SELECT id FROM referral_events WHERE event_type = 'signup' AND LOWER(target_user_key) = ? LIMIT 1"
  ).bind(inviteeKey).first();
  if (dupTarget && dupTarget.id) return { ok: false, code: "ALREADY_CLAIMED" };

  // Anti-cheat 2: Same Android device cannot register multiple fake accounts to farm referrals
  if (deviceId && deviceId.length >= 6) {
    const dupDevice = await env.DB.prepare(
      "SELECT id FROM referral_events WHERE event_type = 'signup' AND device_id = ? LIMIT 1"
    ).bind(deviceId).first();
    if (dupDevice && dupDevice.id) return { ok: false, code: "DEVICE_ALREADY_USED" };
  }

  // Anti-cheat 3: Same IP cannot credit the same inviter twice
  if (ipHash) {
    const dupIp = await env.DB.prepare(
      "SELECT id FROM referral_events WHERE event_type = 'signup' AND referrer_key = ? AND ip_hash = ? LIMIT 1"
    ).bind(canonInviter, ipHash).first();
    if (dupIp && dupIp.id) return { ok: false, code: "DUPLICATE_IP" };
  }

  const { goal: REFERRAL_GOAL, rewardDays: REWARD_DAYS } = await loadReferralRewardPolicy(env.DB);
  const newCount = Number(inviter.referral_count || 0) + 1;

  const stmts = [
    env.DB.prepare(
      "UPDATE users SET invited_by = ?, updated_at = ? WHERE id = ?"
    ).bind(inviter.username, now, inviteeRow.id),
    env.DB.prepare(
      "INSERT INTO referral_events (referrer_key, ip_hash, event_type, target_user_key, device_id, created_at) VALUES (?, ?, 'signup', ?, ?, ?)"
    ).bind(canonInviter, ipHash || "", inviteeRow.username || inviteeKey, deviceId, now),
    env.DB.prepare(
      "UPDATE users SET referral_count = ?, updated_at = ? WHERE id = ?"
    ).bind(newCount, now, inviter.id)
  ];

  // Auto-grant Blue Verified Badge every REFERRAL_GOAL real signups (never overwrites permanent staff/gold/blue!)
  const hasPermanentBadge = !!inviter.is_verified && Number(inviter.verified_expires_at || 0) === 0;
  let grantedTempBadge = false;
  if (newCount >= REFERRAL_GOAL && newCount % REFERRAL_GOAL === 0 && !hasPermanentBadge) {
    const isPermanentReward = REWARD_DAYS === 0;
    const baseTime = Math.max(now, Number(inviter.verified_expires_at || 0));
    const expiresAt = isPermanentReward ? 0 : (baseTime + REWARD_DAYS * 86400 * 1000);
    grantedTempBadge = true;
    stmts.push(
      env.DB.prepare(
        "UPDATE users SET is_verified = 1, verified_badge = 'blue', verified_at = ?, verified_expires_at = ?, updated_at = ? WHERE id = ?"
      ).bind(now, expiresAt, now, inviter.id)
    );
    const arDuration = isPermanentReward ? "بشكل دائم" : `لمدة ${REWARD_DAYS} يوماً`;
    const enDuration = isPermanentReward ? "permanently" : `for ${REWARD_DAYS} days`;
    const frDuration = isPermanentReward ? "de façon permanente" : `pendant ${REWARD_DAYS} jours`;
    const i18nPayload = JSON.stringify({
      ar: {
        title: "مبروك! حصلت على شارة التوثيق الزرقاء ✓",
        body: `أكملت دعوة ${newCount} أصدقاء سجّلوا حساباتهم في REYZO TV! تم تفعيل شارة التوثيق الزرقاء ${arDuration}.`
      },
      en: {
        title: "Blue Verified Badge Unlocked ✓",
        body: `You invited ${newCount} friends who registered on REYZO TV! Your Blue Verified Badge is now active ${enDuration}.`
      },
      fr: {
        title: "Badge Vérifié Bleu débloqué ✓",
        body: `Vous avez invité ${newCount} amis inscrits sur REYZO TV ! Votre badge vérifié bleu est actif ${frDuration}.`
      }
    });
    stmts.push(
      env.DB.prepare(
        `INSERT INTO notifications (title, body, type, target_user_key, action_url, i18n_json, is_active, expires_at, created_at, created_by)
         VALUES (?, ?, 'SUCCESS', ?, '', ?, 1, ?, ?, 'system')`
      ).bind(
        "مبروك! حصلت على شارة التوثيق الزرقاء ✓",
        `تم تفعيل شارة التوثيق الزرقاء ${arDuration}.`,
        canonInviter,
        i18nPayload,
        now + 14 * 86400 * 1000,
        now
      )
    );
  }

  await env.DB.batch(stmts);
  return { ok: true, inviterUsername: inviter.username, newCount, grantedTempBadge };
}

export async function handleV4PublicRoutes(request, env, url, path, helpers) {
  const { jsonResp, cleanKey } = helpers;

  // ==================== 1. CLOUD CONTINUE WATCHING SYNC ====================
  if (path === "/api/progress" && request.method === "GET") {
    const { userKey } = await resolveUserKeyFromRequest(request, env, url, null, helpers);
    if (!userKey) return jsonResp({ success: true, items: [] });

    const limit = Math.max(1, Math.min(50, parseInt(url.searchParams.get("limit") || "30", 10) || 30));
    const rows = await env.DB.prepare(
      `SELECT item_id, media_type, title, poster_url, season, episode, position_ms, duration_ms, updated_at
       FROM watch_progress
       WHERE user_key = ?
       ORDER BY updated_at DESC
       LIMIT ?`
    ).bind(userKey, limit).all();

    return jsonResp({
      success: true,
      items: (rows.results || []).map(r => ({
        itemId: r.item_id,
        mediaType: r.media_type || "movie",
        title: r.title || "",
        posterUrl: r.poster_url || "",
        season: Number(r.season || 0),
        episode: Number(r.episode || 0),
        positionMs: Number(r.position_ms || 0),
        durationMs: Number(r.duration_ms || 0),
        updatedAt: Number(r.updated_at || 0)
      }))
    });
  }

  if (path === "/api/progress/sync" && request.method === "POST") {
    try {
      const body = await request.json();
      const { userKey } = await resolveUserKeyFromRequest(request, env, url, body, helpers);
      if (!userKey) return jsonResp({ success: false, message: "user required" }, 400);

      const rawItems = Array.isArray(body.items) ? body.items : (body.itemId ? [body] : []);
      const now = Date.now();
      const stmts = [];
      for (const it of rawItems.slice(0, 35)) {
        const itemId = String(it.itemId || it.id || "").trim().slice(0, 80);
        if (!itemId) continue;
        const mediaType = String(it.mediaType || it.type || "movie").toLowerCase().slice(0, 16);
        const title = String(it.title || "").trim().slice(0, 140);
        const posterUrl = String(it.posterUrl || it.poster || "").trim().slice(0, 300);
        const season = Math.max(0, parseInt(it.season ?? "0", 10) || 0);
        const episode = Math.max(0, parseInt(it.episode ?? "0", 10) || 0);
        const positionMs = Math.max(0, Number(it.positionMs ?? it.position ?? 0) || 0);
        const durationMs = Math.max(0, Number(it.durationMs ?? it.duration ?? 0) || 0);
        const updatedAt = Math.max(0, Number(it.updatedAt || now) || now);

        stmts.push(
          env.DB.prepare(
            `INSERT INTO watch_progress (user_key, item_id, media_type, title, poster_url, season, episode, position_ms, duration_ms, updated_at)
             VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
             ON CONFLICT(user_key, item_id) DO UPDATE SET
               media_type = CASE WHEN excluded.updated_at >= watch_progress.updated_at THEN excluded.media_type ELSE watch_progress.media_type END,
               title = CASE WHEN excluded.updated_at >= watch_progress.updated_at AND excluded.title != '' THEN excluded.title ELSE watch_progress.title END,
               poster_url = CASE WHEN excluded.updated_at >= watch_progress.updated_at AND excluded.poster_url != '' THEN excluded.poster_url ELSE watch_progress.poster_url END,
               season = CASE WHEN excluded.updated_at >= watch_progress.updated_at THEN excluded.season ELSE watch_progress.season END,
               episode = CASE WHEN excluded.updated_at >= watch_progress.updated_at THEN excluded.episode ELSE watch_progress.episode END,
               position_ms = CASE WHEN excluded.updated_at >= watch_progress.updated_at THEN excluded.position_ms ELSE watch_progress.position_ms END,
               duration_ms = CASE WHEN excluded.updated_at >= watch_progress.updated_at THEN excluded.duration_ms ELSE watch_progress.duration_ms END,
               updated_at = MAX(watch_progress.updated_at, excluded.updated_at)`
          ).bind(userKey, itemId, mediaType, title, posterUrl, season, episode, positionMs, durationMs, updatedAt)
        );
      }
      if (stmts.length > 0) await env.DB.batch(stmts);

      const merged = await env.DB.prepare(
        `SELECT item_id, media_type, title, poster_url, season, episode, position_ms, duration_ms, updated_at
         FROM watch_progress WHERE user_key = ? ORDER BY updated_at DESC LIMIT 30`
      ).bind(userKey).all();

      return jsonResp({
        success: true,
        synced: stmts.length,
        items: (merged.results || []).map(r => ({
          itemId: r.item_id,
          mediaType: r.media_type || "movie",
          title: r.title || "",
          posterUrl: r.poster_url || "",
          season: Number(r.season || 0),
          episode: Number(r.episode || 0),
          positionMs: Number(r.position_ms || 0),
          durationMs: Number(r.duration_ms || 0),
          updatedAt: Number(r.updated_at || 0)
        }))
      });
    } catch (e) {
      return jsonResp({ success: false, message: e.message }, 400);
    }
  }

  const progDelMatch = path.match(/^\/api\/progress\/([^/]+)$/);
  if (progDelMatch && request.method === "DELETE") {
    const { userKey } = await resolveUserKeyFromRequest(request, env, url, null, helpers);
    if (!userKey) return jsonResp({ success: false }, 400);
    const itemId = decodeURIComponent(progDelMatch[1]);
    await env.DB.prepare("DELETE FROM watch_progress WHERE user_key = ? AND item_id = ?").bind(userKey, itemId).run();
    return jsonResp({ success: true });
  }

  // ==================== 2. SMART COMMUNITY SUBTITLES CACHE ====================
  if (path === "/api/subtitles/best" && request.method === "GET") {
    const mediaKey = (url.searchParams.get("id") || url.searchParams.get("mediaKey") || "").trim().slice(0, 80);
    const lang = (url.searchParams.get("lang") || "ar").trim().toLowerCase().slice(0, 8);
    if (!mediaKey) return jsonResp({ success: true, found: false });

    const row = await env.DB.prepare(
      "SELECT sub_url, label, offset_ms, votes, updated_at FROM subtitle_prefs_cache WHERE media_key = ? AND lang = ? LIMIT 1"
    ).bind(mediaKey, lang).first();

    if (!row || !row.sub_url) return jsonResp({ success: true, found: false });
    return jsonResp({
      success: true,
      found: true,
      subUrl: row.sub_url,
      label: row.label || "",
      offsetMs: Number(row.offset_ms || 0),
      votes: Number(row.votes || 1),
      updatedAt: Number(row.updated_at || 0)
    });
  }

  if (path === "/api/subtitles/report" && request.method === "POST") {
    try {
      const body = await request.json();
      const mediaKey = String(body.mediaKey || body.id || "").trim().slice(0, 80);
      const lang = String(body.lang || "ar").trim().toLowerCase().slice(0, 8);
      const subUrl = String(body.subUrl || body.url || "").trim().slice(0, 600);
      const label = String(body.label || "").trim().slice(0, 120);
      const offsetMs = Math.max(-30000, Math.min(30000, parseInt(body.offsetMs ?? "0", 10) || 0));
      if (!mediaKey || !subUrl.startsWith("http")) {
        return jsonResp({ success: false, message: "valid mediaKey and subUrl required" }, 400);
      }
      const now = Date.now();
      await env.DB.prepare(
        `INSERT INTO subtitle_prefs_cache (media_key, lang, sub_url, label, offset_ms, votes, updated_at)
         VALUES (?, ?, ?, ?, ?, 1, ?)
         ON CONFLICT(media_key, lang) DO UPDATE SET
           sub_url = excluded.sub_url,
           label = CASE WHEN excluded.label != '' THEN excluded.label ELSE subtitle_prefs_cache.label END,
           offset_ms = excluded.offset_ms,
           votes = subtitle_prefs_cache.votes + 1,
           updated_at = excluded.updated_at`
      ).bind(mediaKey, lang, subUrl, label, offsetMs, now).run();
      return jsonResp({ success: true });
    } catch (e) {
      return jsonResp({ success: false, message: e.message }, 400);
    }
  }

  // ==================== 3. MATCH PREDICTIONS & LEADERBOARD ====================
  if (path === "/api/matches/predict" && request.method === "POST") {
    try {
      const body = await request.json();
      const { userKey } = await resolveUserKeyFromRequest(request, env, url, body, helpers);
      if (!userKey) return jsonResp({ success: false, message: "Sign in required to predict" }, 401);

      const matchId = String(body.matchId || "").trim().slice(0, 80);
      const homeTeam = String(body.homeTeam || "").trim().slice(0, 80);
      const awayTeam = String(body.awayTeam || "").trim().slice(0, 80);
      const matchLabel = String(body.matchLabel || `${homeTeam} vs ${awayTeam}`).trim().slice(0, 160);
      const predHome = Math.max(0, Math.min(20, parseInt(body.predHome ?? "0", 10) || 0));
      const predAway = Math.max(0, Math.min(20, parseInt(body.predAway ?? "0", 10) || 0));
      if (!matchId) return jsonResp({ success: false, message: "matchId required" }, 400);

      const existing = await env.DB.prepare(
        "SELECT status FROM match_predictions WHERE match_id = ? AND user_key = ? LIMIT 1"
      ).bind(matchId, userKey).first();
      if (existing && existing.status === "SCORED") {
        return jsonResp({ success: false, message: "Match already scored" }, 409);
      }

      const now = Date.now();
      await env.DB.prepare(
        `INSERT INTO match_predictions (match_id, match_label, home_team, away_team, user_key, pred_home, pred_away, status, points_awarded, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING', 0, ?, ?)
         ON CONFLICT(match_id, user_key) DO UPDATE SET
           pred_home = excluded.pred_home,
           pred_away = excluded.pred_away,
           home_team = CASE WHEN excluded.home_team != '' THEN excluded.home_team ELSE match_predictions.home_team END,
           away_team = CASE WHEN excluded.away_team != '' THEN excluded.away_team ELSE match_predictions.away_team END,
           updated_at = excluded.updated_at`
      ).bind(matchId, matchLabel, homeTeam, awayTeam, userKey, predHome, predAway, now, now).run();

      const statsRow = await env.DB.prepare(
        `SELECT
           COUNT(*) AS total,
           SUM(CASE WHEN pred_home > pred_away THEN 1 ELSE 0 END) AS home_wins,
           SUM(CASE WHEN pred_home = pred_away THEN 1 ELSE 0 END) AS draws,
           SUM(CASE WHEN pred_home < pred_away THEN 1 ELSE 0 END) AS away_wins
         FROM match_predictions WHERE match_id = ?`
      ).bind(matchId).first();

      const total = Math.max(1, Number(statsRow?.total || 1));
      return jsonResp({
        success: true,
        prediction: { matchId, predHome, predAway },
        community: {
          total: Number(statsRow?.total || 1),
          homePct: Math.round((Number(statsRow?.home_wins || 0) / total) * 100),
          drawPct: Math.round((Number(statsRow?.draws || 0) / total) * 100),
          awayPct: Math.round((Number(statsRow?.away_wins || 0) / total) * 100)
        }
      });
    } catch (e) {
      return jsonResp({ success: false, message: e.message }, 400);
    }
  }

  if (path === "/api/matches/predictions" && request.method === "GET") {
    const { userKey } = await resolveUserKeyFromRequest(request, env, url, null, helpers);
    const idsParam = (url.searchParams.get("matchIds") || "").trim();
    const matchIds = idsParam ? idsParam.split(",").map(s => s.trim()).filter(Boolean).slice(0, 40) : [];

    const [myRows, lbRows] = await Promise.all([
      userKey
        ? env.DB.prepare(
            `SELECT match_id, pred_home, pred_away, actual_home, actual_away, status, points_awarded, updated_at
             FROM match_predictions WHERE user_key = ? ORDER BY updated_at DESC LIMIT 60`
          ).bind(userKey).all()
        : Promise.resolve({ results: [] }),
      env.DB.prepare(
        `SELECT username, full_name, avatar_b64, is_verified, verified_badge, prediction_points,
                (SELECT COUNT(*) FROM match_predictions mp WHERE mp.user_key = LOWER(users.username) AND mp.points_awarded >= 3) AS exact_hits,
                (SELECT COUNT(*) FROM match_predictions mp WHERE mp.user_key = LOWER(users.username)) AS total_preds
         FROM users
         WHERE COALESCE(is_banned, 0) = 0 AND (COALESCE(prediction_points, 0) > 0 OR EXISTS (SELECT 1 FROM match_predictions mp WHERE mp.user_key = LOWER(users.username)))
         ORDER BY COALESCE(prediction_points, 0) DESC, exact_hits DESC, total_preds DESC
         LIMIT 20`
      ).all()
    ]);

    const communityMap = {};
    if (matchIds.length > 0) {
      const placeholders = matchIds.map(() => "?").join(",");
      const cRows = await env.DB.prepare(
        `SELECT match_id,
                COUNT(*) AS total,
                SUM(CASE WHEN pred_home > pred_away THEN 1 ELSE 0 END) AS home_wins,
                SUM(CASE WHEN pred_home = pred_away THEN 1 ELSE 0 END) AS draws,
                SUM(CASE WHEN pred_home < pred_away THEN 1 ELSE 0 END) AS away_wins
         FROM match_predictions
         WHERE match_id IN (${placeholders})
         GROUP BY match_id`
      ).bind(...matchIds).all();
      for (const r of (cRows.results || [])) {
        const tot = Math.max(1, Number(r.total || 1));
        communityMap[r.match_id] = {
          total: Number(r.total || 0),
          homePct: Math.round((Number(r.home_wins || 0) / tot) * 100),
          drawPct: Math.round((Number(r.draws || 0) / tot) * 100),
          awayPct: Math.round((Number(r.away_wins || 0) / tot) * 100)
        };
      }
    }

    const myMap = {};
    for (const r of (myRows.results || [])) {
      myMap[r.match_id] = {
        predHome: Number(r.pred_home || 0),
        predAway: Number(r.pred_away || 0),
        actualHome: r.actual_home !== null && r.actual_home !== undefined ? Number(r.actual_home) : null,
        actualAway: r.actual_away !== null && r.actual_away !== undefined ? Number(r.actual_away) : null,
        status: r.status || "PENDING",
        pointsAwarded: Number(r.points_awarded || 0)
      };
    }

    return jsonResp({
      success: true,
      myPredictions: myMap,
      community: communityMap,
      leaderboard: (lbRows.results || []).map((r, idx) => ({
        rank: idx + 1,
        username: r.username,
        displayName: r.full_name || r.username,
        avatarBase64: r.avatar_b64 || "",
        isVerified: !!r.is_verified,
        verifiedBadge: normalizeBadge(!!r.is_verified, r.verified_badge),
        points: Number(r.prediction_points || 0),
        exactHits: Number(r.exact_hits || 0),
        totalPreds: Number(r.total_preds || 0)
      }))
    });
  }

  if (path === "/api/matches/resolve" && request.method === "POST") {
    try {
      const body = await request.json();
      const finishedList = Array.isArray(body.matches) ? body.matches : (body.matchId ? [body] : []);
      let scoredTotal = 0;
      const now = Date.now();

      for (const m of finishedList.slice(0, 15)) {
        const matchId = String(m.matchId || "").trim();
        const actualHome = parseInt(m.actualHome ?? "-1", 10);
        const actualAway = parseInt(m.actualAway ?? "-1", 10);
        if (!matchId || actualHome < 0 || actualAway < 0) continue;

        const pending = await env.DB.prepare(
          "SELECT id, user_key, pred_home, pred_away FROM match_predictions WHERE match_id = ? AND status = 'PENDING'"
        ).bind(matchId).all();

        const rows = pending.results || [];
        if (rows.length === 0) continue;

        const stmts = [];
        const actualDiff = Math.sign(actualHome - actualAway);
        for (const row of rows) {
          const ph = Number(row.pred_home || 0);
          const pa = Number(row.pred_away || 0);
          let pts = 0;
          if (ph === actualHome && pa === actualAway) pts = 3;
          else if (Math.sign(ph - pa) === actualDiff) pts = 1;

          stmts.push(
            env.DB.prepare(
              "UPDATE match_predictions SET actual_home = ?, actual_away = ?, status = 'SCORED', points_awarded = ?, updated_at = ? WHERE id = ?"
            ).bind(actualHome, actualAway, pts, now, row.id)
          );
          if (pts > 0) {
            stmts.push(
              env.DB.prepare(
                "UPDATE users SET prediction_points = COALESCE(prediction_points, 0) + ? WHERE LOWER(username) = ?"
              ).bind(pts, cleanKey(row.user_key))
            );
          }
          scoredTotal++;
        }
        if (stmts.length > 0) await env.DB.batch(stmts);
      }

      return jsonResp({ success: true, scoredCount: scoredTotal });
    } catch (e) {
      return jsonResp({ success: false, message: e.message }, 400);
    }
  }

  // ==================== 4. PUBLIC PROFILE CARD & RICH PRESENCE ====================
  if (path === "/api/profile/presence" && request.method === "POST") {
    try {
      const body = await request.json();
      const { userKey, userRow } = await resolveUserKeyFromRequest(request, env, url, body, helpers);
      if (!userKey || !userRow) return jsonResp({ success: false, message: "user not found" }, 404);

      const updates = [];
      const params = [];
      const now = Date.now();

      if (body.nowWatching !== undefined) {
        let nwJson = "";
        if (body.nowWatching && typeof body.nowWatching === "object" && body.nowWatching.title) {
          nwJson = JSON.stringify({
            title: String(body.nowWatching.title || "").trim().slice(0, 120),
            type: String(body.nowWatching.type || "movie").trim().slice(0, 20),
            id: String(body.nowWatching.id || "").trim().slice(0, 60),
            poster: String(body.nowWatching.poster || "").trim().slice(0, 300),
            roomCode: String(body.nowWatching.roomCode || "").trim().toUpperCase().slice(0, 16),
            updatedAt: now
          });
        }
        updates.push("now_watching_json = ?");
        params.push(nwJson);
      }

      if (Array.isArray(body.topPicks)) {
        const cleanPicks = body.topPicks.slice(0, 3).map(p => ({
          id: String(p.id || "").trim().slice(0, 40),
          title: String(p.title || "").trim().slice(0, 100),
          poster: String(p.poster || p.posterUrl || "").trim().slice(0, 300),
          isSeries: !!p.isSeries,
          rating: String(p.rating || "").trim().slice(0, 10)
        })).filter(p => p.id && p.title);
        updates.push("top_picks_json = ?");
        params.push(JSON.stringify(cleanPicks));
      }

      if (body.cineStats && typeof body.cineStats === "object") {
        const cs = {
          moviesWatched: Math.max(0, parseInt(body.cineStats.moviesWatched ?? "0", 10) || 0),
          hoursWatched: Math.max(0, Number(body.cineStats.hoursWatched ?? 0) || 0),
          favoriteGenre: String(body.cineStats.favoriteGenre || "").trim().slice(0, 50),
          rankTitle: String(body.cineStats.rankTitle || "").trim().slice(0, 60)
        };
        updates.push("cine_stats_json = ?");
        params.push(JSON.stringify(cs));
      }

      if (updates.length > 0) {
        updates.push("updated_at = ?");
        params.push(now, userRow.id);
        await env.DB.prepare(`UPDATE users SET ${updates.join(", ")} WHERE id = ?`).bind(...params).run();
      }

      return jsonResp({ success: true });
    } catch (e) {
      return jsonResp({ success: false, message: e.message }, 400);
    }
  }

  const pubProfileMatch = path.match(/^\/api\/profile\/public\/([^/]+)$/);
  if (pubProfileMatch && request.method === "GET") {
    const targetKey = cleanKey(decodeURIComponent(pubProfileMatch[1]));
    if (!targetKey) return jsonResp({ success: false, message: "username required" }, 400);

    const user = await env.DB.prepare(
      `SELECT id, username, full_name, role, avatar_b64, photo_uri, is_verified, verified_badge, verified_expires_at,
              now_watching_json, top_picks_json, cine_stats_json, prediction_points, referral_count, created_at
       FROM users
       WHERE COALESCE(is_banned, 0) = 0 AND (LOWER(username) = ? OR LOWER(email) = ?)
       LIMIT 1`
    ).bind(targetKey, targetKey).first();

    if (!user) return jsonResp({ success: false, message: "User not found" }, 404);

    const canon = cleanKey(user.username);
    const [friendsCountRow, presenceObj] = await Promise.all([
      env.DB.prepare("SELECT COUNT(*) AS cnt FROM friendships WHERE LOWER(user_key) = ?").bind(canon).first(),
      (async () => {
        if (!env.ROOM_HUB) return null;
        try {
          const pId = env.ROOM_HUB.idFromName("__PRESENCE_HUB__");
          const pStub = env.ROOM_HUB.get(pId);
          const pResp = await pStub.fetch("https://internal/internal/presence/batch", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ users: [canon] })
          });
          if (pResp.ok) {
            const pj = await pResp.json();
            return (pj.presence && pj.presence[canon]) || null;
          }
        } catch (_) {}
        return null;
      })()
    ]);

    const isOnline = !!(presenceObj && presenceObj.isOnline);
    const rawNw = safeJsonParse(user.now_watching_json, null);
    // Consider nowWatching live only if updated within the last 3 hours
    const nowWatching = (rawNw && rawNw.title && (Date.now() - Number(rawNw.updatedAt || 0)) < 3 * 3600 * 1000)
      ? rawNw
      : null;

    const pubIsVerified = isVerificationActive(user);
    return jsonResp({
      success: true,
      profile: {
        username: user.username,
        displayName: user.full_name || user.username,
        role: user.role || "USER",
        avatarBase64: user.avatar_b64 || "",
        photoUri: user.photo_uri || "",
        isVerified: pubIsVerified,
        verifiedBadge: normalizeBadge(pubIsVerified, user.verified_badge),
        isOnline,
        activeRoomCode: isOnline ? (presenceObj?.activeRoomCode || "") : "",
        activeRoomTitle: isOnline ? (presenceObj?.activeRoomTitle || "") : "",
        nowWatching,
        topPicks: safeJsonParse(user.top_picks_json, []),
        cineStats: safeJsonParse(user.cine_stats_json, {}),
        predictionPoints: Number(user.prediction_points || 0),
        referralCount: Number(user.referral_count || 0),
        friendsCount: Number(friendsCountRow?.cnt || 0),
        joinedAt: Number(user.created_at || 0)
      }
    });
  }

  // ==================== 5. INVITE & EARN TEMP BLUE BADGE (ANTI-CHEAT SIGNUPS) ====================
  if (path === "/api/referrals/me" && request.method === "GET") {
    const { userKey, userRow } = await resolveUserKeyFromRequest(request, env, url, null, helpers);
    if (!userKey || !userRow) return jsonResp({ success: false, message: "Sign in required" }, 401);

    const [uFull, evRows, policy] = await Promise.all([
      env.DB.prepare(
        "SELECT username, full_name, is_verified, verified_badge, verified_expires_at, invited_by, created_at, referral_count FROM users WHERE id = ?"
      ).bind(userRow.id).first(),
      env.DB.prepare(
        "SELECT event_type, target_user_key, created_at FROM referral_events WHERE referrer_key = ? AND event_type = 'signup' ORDER BY created_at DESC LIMIT 20"
      ).bind(userKey).all(),
      loadReferralRewardPolicy(env.DB)
    ]);

    const now = Date.now();
    const refCount = Number(uFull?.referral_count || 0);
    const goal = policy.goal;
    const rewardDays = policy.rewardDays;
    const activeVerified = isVerificationActive(uFull, now);
    const expiresAt = Number(uFull?.verified_expires_at || 0);
    const isTemporaryBadge = activeVerified && expiresAt > now;
    const daysRemaining = isTemporaryBadge ? Math.max(1, Math.ceil((expiresAt - now) / (86400 * 1000))) : 0;
    const invitedBy = (uFull?.invited_by || "").toString().trim();
    const createdAt = Number(uFull?.created_at || 0);
    const canClaimCode = !invitedBy && (createdAt === 0 || (now - createdAt) <= 7 * 86400 * 1000);
    const shareUrl = `https://reyzo-tv.pages.dev/?ref=${encodeURIComponent(uFull?.username || userKey)}`;

    return jsonResp({
      success: true,
      username: uFull?.username || userKey,
      inviteCode: uFull?.username || userKey,
      referralCount: refCount,
      vipGoal: goal,
      referralGoal: goal,
      rewardDays,
      vipUnlocked: refCount >= goal,
      rewardUnlocked: refCount >= goal,
      isVerified: activeVerified,
      verifiedBadge: normalizeBadge(activeVerified, uFull?.verified_badge),
      verifiedExpiresAt: isTemporaryBadge ? expiresAt : 0,
      isTemporaryBadge,
      daysRemaining,
      invitedBy,
      canClaimCode,
      shareUrl,
      recentEvents: (evRows.results || []).map(r => ({
        type: r.event_type || "signup",
        targetUser: r.target_user_key || "",
        createdAt: Number(r.created_at || 0)
      }))
    });
  }

  if (path === "/api/referrals/claim" && request.method === "POST") {
    try {
      const body = await request.json();
      const { userKey, userRow } = await resolveUserKeyFromRequest(request, env, url, body, helpers);
      if (!userKey || !userRow) {
        return jsonResp({ success: false, code: "AUTH_REQUIRED", message: "Sign in required" }, 401);
      }
      const code = (body.code || body.referralCode || "").toString().trim();
      const deviceId = (body.deviceId || "").toString().trim();
      const ipRaw = request.headers.get("CF-Connecting-IP") || request.headers.get("X-Forwarded-For") || "";
      let ipHash = "";
      if (ipRaw) {
        const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(`reyzo-ref:${ipRaw}`));
        ipHash = Array.from(new Uint8Array(digest)).map(b => b.toString(16).padStart(2, "0")).join("").slice(0, 24);
      }
      const res = await creditVerifiedReferralSignup(env, code, userRow, deviceId, ipHash, Date.now());
      if (!res.ok) {
        return jsonResp({ success: false, code: res.code }, 400);
      }
      return jsonResp({
        success: true,
        inviterUsername: res.inviterUsername,
        grantedTempBadge: res.grantedTempBadge
      });
    } catch (e) {
      return jsonResp({ success: false, code: "ERROR", message: e.message }, 400);
    }
  }

  return null;
}

/**
 * Admin V4 Routes:
 *  - GET /api/admin/referrals (Top referrers leaderboard + site referral stats)
 *  - POST /api/admin/channels/health-check (Auto Stream Health Checker from Cloudflare Edge!)
 */
export async function handleV4AdminRoutes(request, env, url, path, helpers, adminHelpers) {
  const { jsonResp } = helpers;
  const { requireAdmin, logAudit } = adminHelpers;

  if (path === "/api/admin/referrals" && request.method === "GET") {
    const auth = await requireAdmin(request, env, "MODERATOR", helpers);
    if (auth.error) return auth.error;

    const now = Date.now();
    const [topRows, totalRefSignups, totalRefDownloads] = await Promise.all([
      env.DB.prepare(
        `SELECT id, username, full_name, email, is_verified, verified_badge, verified_expires_at, COALESCE(referral_count, 0) AS referral_count
         FROM users
         WHERE COALESCE(referral_count, 0) > 0
         ORDER BY referral_count DESC, created_at ASC
         LIMIT 30`
      ).all(),
      env.DB.prepare("SELECT COUNT(*) AS cnt FROM referral_events WHERE event_type = 'signup'").first(),
      env.DB.prepare("SELECT COUNT(*) AS cnt FROM site_downloads WHERE ref_code != ''").first()
    ]);

    return jsonResp({
      success: true,
      totalReferralSignups: Number(totalRefSignups?.cnt || 0),
      totalReferralDownloads: Number(totalRefDownloads?.cnt || 0),
      topReferrers: (topRows.results || []).map(r => {
        const activeV = isVerificationActive(r, now);
        const exp = Number(r.verified_expires_at || 0);
        return {
          id: r.id,
          username: r.username,
          fullName: r.full_name || r.username,
          email: r.email || "",
          isVerified: activeV,
          verifiedBadge: normalizeBadge(activeV, r.verified_badge),
          verifiedExpiresAt: activeV && exp > now ? exp : 0,
          referralCount: Number(r.referral_count || 0)
        };
      })
    });
  }

  if (path === "/api/admin/channels/health-check" && request.method === "POST") {
    const auth = await requireAdmin(request, env, "ADMIN", helpers);
    if (auth.error) return auth.error;

    try {
      const body = await request.json().catch(() => ({}));
      const channelIds = Array.isArray(body.channelIds) ? body.channelIds.map(String).filter(Boolean).slice(0, 35) : [];
      const limit = Math.max(1, Math.min(35, parseInt(body.limit || "25", 10) || 25));
      const offset = Math.max(0, parseInt(body.offset || "0", 10) || 0);
      const autoHideBroken = !!body.autoHideBroken;

      let rows;
      if (channelIds.length > 0) {
        const ph = channelIds.map(() => "?").join(",");
        rows = await env.DB.prepare(
          `SELECT id, name, sources_json, is_hidden, is_broken FROM live_channels WHERE id IN (${ph})`
        ).bind(...channelIds).all();
      } else {
        rows = await env.DB.prepare(
          `SELECT id, name, sources_json, is_hidden, is_broken FROM live_channels ORDER BY sort_order ASC, id ASC LIMIT ? OFFSET ?`
        ).bind(limit, offset).all();
      }

      const channels = rows.results || [];
      const probeUrl = async (u) => {
        const started = Date.now();
        const ctrl = new AbortController();
        const timer = setTimeout(() => ctrl.abort(), 3800);
        try {
          let resp = await fetch(u, {
            method: "HEAD",
            redirect: "follow",
            signal: ctrl.signal,
            headers: { "User-Agent": "ExoPlayerLib/2.19.1 (Linux; Android 14) ReyzoHealth/4.0" }
          });
          if (resp.status === 405 || resp.status === 403 || resp.status === 400) {
            resp = await fetch(u, {
              method: "GET",
              redirect: "follow",
              signal: ctrl.signal,
              headers: {
                "User-Agent": "ExoPlayerLib/2.19.1 (Linux; Android 14) ReyzoHealth/4.0",
                "Range": "bytes=0-1024"
              }
            });
          }
          clearTimeout(timer);
          const ok = resp.status >= 200 && resp.status < 400;
          return { ok, status: resp.status, latencyMs: Date.now() - started };
        } catch (err) {
          clearTimeout(timer);
          return { ok: false, status: 0, latencyMs: Date.now() - started, error: err?.name === "AbortError" ? "TIMEOUT" : "UNREACHABLE" };
        }
      };

      const checkChannel = async (ch) => {
        const sources = safeJsonParse(ch.sources_json, []);
        const urls = [];
        for (const s of (Array.isArray(sources) ? sources : [])) {
          if (typeof s === "string" && s.startsWith("http")) urls.push(s);
          else if (s && typeof s === "object") {
            if (typeof s.url === "string" && s.url.startsWith("http")) urls.push(s.url);
            if (Array.isArray(s.qualities)) {
              for (const q of s.qualities) {
                if (q && typeof q.url === "string" && q.url.startsWith("http")) urls.push(q.url);
              }
            }
          }
        }
        if (urls.length === 0) {
          return { id: ch.id, name: ch.name, ok: false, status: 0, latencyMs: 0, error: "NO_URL" };
        }
        // Check up to 2 primary sources per channel
        let best = null;
        for (const u of urls.slice(0, 2)) {
          const r = await probeUrl(u);
          best = { id: ch.id, name: ch.name, checkedUrl: u, ...r };
          if (r.ok) break;
        }
        return best;
      };

      // Run in chunks of 6 concurrent probes to respect Worker subrequest/socket limits cleanly
      const results = [];
      for (let i = 0; i < channels.length; i += 6) {
        const chunk = channels.slice(i, i + 6);
        const chunkRes = await Promise.all(chunk.map(checkChannel));
        results.push(...chunkRes);
      }

      const now = Date.now();
      const dbStmts = [];
      for (const r of results) {
        if (autoHideBroken && !r.ok) {
          dbStmts.push(
            env.DB.prepare("UPDATE live_channels SET is_broken = 1, is_hidden = 1, updated_at = ? WHERE id = ?").bind(now, r.id)
          );
        } else {
          dbStmts.push(
            env.DB.prepare("UPDATE live_channels SET is_broken = ?, updated_at = ? WHERE id = ?").bind(r.ok ? 0 : 1, now, r.id)
          );
        }
      }
      if (dbStmts.length > 0) await env.DB.batch(dbStmts);

      const onlineCount = results.filter(r => r.ok).length;
      const brokenCount = results.length - onlineCount;
      await logAudit(env, auth.user, "CHANNELS_HEALTH_CHECK", "CATALOG", "bulk", { checked: results.length, onlineCount, brokenCount, autoHideBroken }, request);

      return jsonResp({
        success: true,
        checked: results.length,
        onlineCount,
        brokenCount,
        results
      });
    } catch (e) {
      return jsonResp({ success: false, message: e.message }, 400);
    }
  }

  return null;
}
