/**
 * REYZO AI Module (v3.7.4 — Unstoppable Zero-Downtime Engine on Cloudflare D1 + Workers AI + Smart TMDB/Wikipedia Engine)
 *
 * Endpoints:
 *   GET  /api/ai/quota          -> Returns { enabled, used, limit, remaining, engine }
 *   POST /api/ai/chat           -> Conversational movie/series/channel assistant (chat / mood / describe / party / for_you)
 *   POST /api/ai/detail-summary -> Spoiler-free summary + family-friendly rating + 3 real TMDB similar titles
 *   POST /api/ai/transcribe     -> Universal Voice-to-Text via Cloudflare Whisper
 *
 * Engine priority:
 *   1) env.GEMINI_API_KEY (Gemini 2.5 Flash) or env.GROQ_API_KEY (Llama 3.3 70B) if configured in Secrets.
 *   2) Neuron-efficient Cloudflare Workers AI (@cf/meta/llama-3.2-3b-instruct -> llama-3.1-8b-instruct-fast -> qwen2.5-7b -> llama-3.3-70b).
 *   3) ALWAYS-ON Smart Cinema Intelligence Engine (TMDB Discover/Search + Wikipedia Plot Search + D1 Live TV):
 *      Guarantees 100% uptime with real verified movie/series/channel cards even if daily free AI neurons are exhausted!
 */

import { loadAppConfigMap, buildStructuredConfig } from "./admin.js";

const DEFAULT_TMDB_KEY = "8265bd1679663a7ea12ac168da84d2e8";
const DEFAULT_TMDB_ALT = "8476a7ab80ad76f0936744df0430e67c";
const TMDB_IMG_POSTER = "https://image.tmdb.org/t/p/w500";
const TMDB_IMG_BACKDROP = "https://image.tmdb.org/t/p/w780";

let cfAiExhaustedUntilMs = 0;

const LIVE_TV_KEYWORDS = [
  "قناة", "قنوات", "بث", "مباشر", "مباراة", "مباريات", "رياضة", "رياضية", "كورة", "كرة",
  "أخبار", "اخبار", "قرآن", "أطفال", "اطفال", "وثائقي", "تلفاز", "تلفزيون", "شاشة",
  "bein", "beinsport", "ssc", "canal", "mbc", "rotana", "osn", "shahid", "aljazeera", "alarabiya",
  "rmc", "tf1", "france", "m6", "eurosport", "espn", "sky", "dazn", "bt sport", "fox", "cnn", "bbc",
  "chaine", "chaîne", "chaines", "chaînes", "direct", "sport", "match", "foot", "football", "infos",
  "channel", "channels", "live tv", "live", "sports", "news", "stream", "iptv", "tv"
];

function utcDayKey() {
  return new Date().toISOString().slice(0, 10);
}

function normLang(raw) {
  const l = (raw || "ar").toString().trim().toLowerCase().slice(0, 2);
  return l === "fr" || l === "en" ? l : "ar";
}

function detectMessageLang(message, fallbackLang = "ar") {
  const s = (message || "").toString().trim();
  if (!s) return normLang(fallbackLang);
  if (/[\u0600-\u06FF]/.test(s)) return "ar";
  const lower = s.toLowerCase();
  if (/[éèêëàâçùûôîïœ]/.test(lower) || /\b(film|films|série|séries|soirée|drôle|choquante|horreur|chaîne|chaînes|regarder|entre amis|pépites|bonjour|salut|avec|pour)\b/i.test(lower)) {
    return "fr";
  }
  if (/\b(movie|movies|series|show|shows|watch|funny|horror|twist|party|channel|channels|hidden|gems|recommend|suggest|action|thriller|scary|comedy)\b/i.test(lower)) {
    return "en";
  }
  return normLang(fallbackLang);
}

function langName(lang) {
  if (lang === "fr") return "French";
  if (lang === "en") return "English";
  return "Arabic (friendly, natural Arabic; if the user writes in Algerian Darija, understand it effortlessly and reply warmly in clear Arabic/light Darija)";
}

function localizedSystemMessage(lang, code) {
  const msgs = {
    disabled: {
      ar: "ميزة REYZO AI متوقفة مؤقتاً من قِبل الإدارة.",
      fr: "REYZO AI est temporairement désactivé par l'administration.",
      en: "REYZO AI is temporarily disabled by the admin."
    },
    limit: {
      ar: "لقد وصلت إلى الحد اليومي لرسائل REYZO AI. جرّب مجدداً غداً!",
      fr: "Vous avez atteint votre limite quotidienne REYZO AI. Réessayez demain !",
      en: "You have reached your daily REYZO AI message limit. Try again tomorrow!"
    },
    unavailable: {
      ar: "المساعد الذكي مشغول حالياً، يرجى المحاولة بعد لحظات.",
      fr: "L'assistant IA est momentanément indisponible, veuillez réessayer.",
      en: "AI assistant is momentarily busy, please try again shortly."
    },
    empty: {
      ar: "اكتب سؤالك أو صف الفيلم الذي تبحث عنه.",
      fr: "Écrivez votre question ou décrivez le film que vous cherchez.",
      en: "Please enter a question or describe the movie you are looking for."
    }
  };
  return (msgs[code] && msgs[code][lang]) || (msgs[code] && msgs[code].en) || "Error";
}

async function resolveUserKey(request, body, env, helpers) {
  const { extractAuthClaims, cleanKey } = helpers;
  try {
    const claims = await extractAuthClaims(request, env);
    if (claims && (claims.username || claims.email || claims.sub)) {
      const k = cleanKey(claims.username || claims.email || `uid_${claims.sub}`);
      if (k) return { userKey: `u:${k}`, role: (claims.role || "USER").toUpperCase() };
    }
  } catch (_) {}

  const bodyUser = cleanKey(body?.userKey || body?.username || body?.email || "");
  if (bodyUser) return { userKey: `u:${bodyUser}`, role: "USER" };

  const devId = (body?.deviceId || body?.device_id || "").toString().trim().replace(/[^a-zA-Z0-9_.-]/g, "").slice(0, 48);
  if (devId) return { userKey: `d:${devId}`, role: "USER" };

  const ip = (request.headers.get("CF-Connecting-IP") || request.headers.get("X-Forwarded-For") || "guest").split(",")[0].trim();
  return { userKey: `ip:${ip.slice(0, 40)}`, role: "USER" };
}

async function getDailyUsage(db, userKey, dayKey) {
  try {
    const row = await db.prepare(
      "SELECT count FROM ai_usage_daily WHERE user_key = ? AND day_key = ? LIMIT 1"
    ).bind(userKey, dayKey).first();
    return Number(row?.count || 0);
  } catch (_) {
    return 0;
  }
}

async function incrementDailyUsage(db, userKey, dayKey) {
  const now = Date.now();
  try {
    await db.prepare(
      `INSERT INTO ai_usage_daily (user_key, day_key, count, updated_at)
       VALUES (?, ?, 1, ?)
       ON CONFLICT(user_key, day_key) DO UPDATE SET count = count + 1, updated_at = excluded.updated_at`
    ).bind(userKey, dayKey, now).run();
    return await getDailyUsage(db, userKey, dayKey);
  } catch (_) {
    return 1;
  }
}

async function readAiCache(db, cacheKey) {
  try {
    const now = Date.now();
    const row = await db.prepare(
      "SELECT response_json, expires_at FROM ai_response_cache WHERE cache_key = ? LIMIT 1"
    ).bind(cacheKey).first();
    if (!row || !row.response_json) return null;
    if (Number(row.expires_at || 0) <= now) return null;
    return JSON.parse(row.response_json);
  } catch (_) {
    return null;
  }
}

async function writeAiCache(db, cacheKey, lang, dataObj, ttlMs) {
  try {
    const now = Date.now();
    const expiresAt = now + ttlMs;
    await db.prepare(
      `INSERT INTO ai_response_cache (cache_key, response_json, lang, created_at, expires_at)
       VALUES (?, ?, ?, ?, ?)
       ON CONFLICT(cache_key) DO UPDATE SET response_json = excluded.response_json, lang = excluded.lang, created_at = excluded.created_at, expires_at = excluded.expires_at`
    ).bind(cacheKey, JSON.stringify(dataObj), lang, now, expiresAt).run();
    if (Math.random() < 0.05) {
      await db.prepare("DELETE FROM ai_response_cache WHERE expires_at < ?").bind(now).run().catch(() => {});
    }
  } catch (_) {}
}

function extractJsonObject(rawText) {
  if (!rawText) return null;
  if (typeof rawText === "object") return rawText;
  const s = String(rawText).trim();
  try {
    return JSON.parse(s);
  } catch (_) {}
  const fenced = s.match(/```(?:json)?\s*([\s\S]*?)```/i);
  if (fenced && fenced[1]) {
    try {
      return JSON.parse(fenced[1].trim());
    } catch (_) {}
  }
  const firstBrace = s.indexOf("{");
  const lastBrace = s.lastIndexOf("}");
  if (firstBrace >= 0 && lastBrace > firstBrace) {
    try {
      return JSON.parse(s.slice(firstBrace, lastBrace + 1));
    } catch (_) {}
  }
  return null;
}

async function callGeminiJson(env, systemPrompt, userPrompt, overrideApiKey = "") {
  const apiKey = (env.GEMINI_API_KEY || overrideApiKey || "").toString().trim();
  if (!apiKey) return null;

  // Benchmarked ultra-fast cascade: gemini-3.1-flash-lite (~1.5s) -> gemini-3-flash-preview (~1.8s) -> 3.5 fallbacks
  const models = [
    "gemini-3.1-flash-lite",
    "gemini-3-flash-preview",
    "gemini-3.5-flash-lite",
    "gemini-3.5-flash"
  ];

  for (const model of models) {
    const url = `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${encodeURIComponent(apiKey)}`;
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 5500);
    try {
      const genCfg = {
        temperature: 0.55,
        maxOutputTokens: 1024,
        responseMimeType: "application/json",
        thinkingConfig: { thinkingLevel: "MINIMAL" }
      };
      const resp = await fetch(url, {
        method: "POST",
        signal: controller.signal,
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          systemInstruction: { parts: [{ text: systemPrompt }] },
          contents: [{ role: "user", parts: [{ text: userPrompt }] }],
          generationConfig: genCfg
        })
      });
      clearTimeout(timer);
      if (!resp.ok) {
        if (resp.status === 401 || resp.status === 403) return null;
        continue;
      }
      const data = await resp.json();
      const parts = data?.candidates?.[0]?.content?.parts || [];
      const text = parts
        .filter(p => p && !p.thought && typeof p.text === "string")
        .map(p => p.text)
        .join("\n")
        .trim();
      const parsed = extractJsonObject(text);
      if (parsed) {
        return { engine: model, data: parsed };
      }
    } catch (_) {
      clearTimeout(timer);
    }
  }
  return null;
}

async function callGroqJson(env, systemPrompt, userPrompt) {
  if (!env.GROQ_API_KEY) return null;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 12000);
  try {
    const resp = await fetch("https://api.groq.com/openai/v1/chat/completions", {
      method: "POST",
      signal: controller.signal,
      headers: {
        "Content-Type": "application/json",
        "Authorization": `Bearer ${env.GROQ_API_KEY}`
      },
      body: JSON.stringify({
        model: "llama-3.3-70b-versatile",
        messages: [
          { role: "system", content: systemPrompt },
          { role: "user", content: userPrompt }
        ],
        response_format: { type: "json_object" },
        temperature: 0.6,
        max_tokens: 1100
      })
    });
    clearTimeout(timer);
    if (!resp.ok) return null;
    const data = await resp.json();
    const text = data?.choices?.[0]?.message?.content || "";
    const parsed = extractJsonObject(text);
    return parsed ? { engine: "groq:llama-3.3-70b", data: parsed } : null;
  } catch (_) {
    clearTimeout(timer);
    return null;
  }
}

async function callWorkersAiJson(env, systemPrompt, userPrompt) {
  if (!env.AI || typeof env.AI.run !== "function") return null;
  if (Date.now() < cfAiExhaustedUntilMs) return null;

  // Smartest accuracy-first fallback order when GEMINI_API_KEY is not configured yet (never use tiny 3B!)
  const models = [
    "@cf/meta/llama-3.3-70b-instruct-fp8-fast",
    "@cf/qwen/qwen2.5-7b-instruct-fast",
    "@cf/meta/llama-3.1-8b-instruct-fast"
  ];
  for (const model of models) {
    try {
      const res = await env.AI.run(model, {
        messages: [
          { role: "system", content: systemPrompt },
          { role: "user", content: userPrompt }
        ],
        max_tokens: 950,
        temperature: 0.6
      });
      const raw = res?.response
        ?? res?.result?.response
        ?? res?.choices?.[0]?.message?.content
        ?? (typeof res === "string" ? res : "");
      const parsed = extractJsonObject(raw);
      if (parsed) {
        return { engine: `workers-ai:${model.split("/").pop()}`, data: parsed };
      }
    } catch (err) {
      const msg = String(err?.message || err || "");
      // Code 4006 = daily free neuron allocation exhausted -> short-circuit immediately to Smart Cinema Engine!
      if (msg.includes("4006") || msg.toLowerCase().includes("allocation") || msg.toLowerCase().includes("neurons")) {
        cfAiExhaustedUntilMs = Date.now() + 10 * 60 * 1000;
        return null;
      }
    }
  }
  return null;
}

async function runStructuredAi(env, systemPrompt, userPrompt, overrideGeminiKey = "") {
  const effectiveGeminiKey = (env.GEMINI_API_KEY || overrideGeminiKey || "").toString().trim();
  if (effectiveGeminiKey) {
    const gem = await callGeminiJson(env, systemPrompt, userPrompt, effectiveGeminiKey);
    if (gem) return gem;
  }
  if (env.GROQ_API_KEY) {
    const groq = await callGroqJson(env, systemPrompt, userPrompt);
    if (groq) return groq;
  }
  const cf = await callWorkersAiJson(env, systemPrompt, userPrompt);
  if (cf) return cf;
  return null;
}

// ==================== TMDB VERIFICATION & HIDDEN FILTER ====================
async function getHiddenVodSet(db) {
  const hidden = new Set();
  try {
    const rows = await db.prepare("SELECT tmdb_id, media_type FROM vod_overrides WHERE is_hidden = 1").all();
    for (const r of (rows.results || [])) {
      hidden.add(`${r.media_type}:${r.tmdb_id}`);
    }
  } catch (_) {}
  return hidden;
}

async function tmdbFetchJson(env, endpointPath, params = {}) {
  const apiKeys = [env.TMDB_API_KEY || DEFAULT_TMDB_KEY, DEFAULT_TMDB_ALT];
  for (const key of apiKeys) {
    const qs = new URLSearchParams({ api_key: key, ...params });
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 4500);
    try {
      const r = await fetch(`https://api.themoviedb.org/3${endpointPath}?${qs.toString()}`, {
        signal: controller.signal,
        headers: { "User-Agent": "REYZO-App/3.7" }
      });
      clearTimeout(timer);
      if (r.ok) return await r.json();
    } catch (_) {
      clearTimeout(timer);
    }
  }
  return null;
}

function mapTmdbHitToRec(hit, resolvedType, reason = "") {
  if (!hit || !hit.id) return null;
  const relDate = String(hit.release_date || hit.first_air_date || "");
  const rating = Number(hit.vote_average || 0);
  return {
    tmdb_id: String(hit.id),
    media_type: resolvedType,
    title: String(hit.title || hit.name || ""),
    original_title: String(hit.original_title || hit.original_name || hit.title || hit.name || ""),
    year: relDate ? relDate.slice(0, 4) : "",
    rating: Math.round(rating * 10) / 10,
    poster_url: hit.poster_path ? (TMDB_IMG_POSTER + hit.poster_path) : "",
    backdrop_url: hit.backdrop_path ? (TMDB_IMG_BACKDROP + hit.backdrop_path) : "",
    overview: String(hit.overview || "").slice(0, 260),
    reason: String(reason || "").trim().slice(0, 180)
  };
}

async function searchTmdbOne(env, item, lang) {
  const title = (item?.title || item?.name || "").toString().trim();
  if (!title) return null;
  const rawType = (item?.media_type || item?.type || "movie").toString().toLowerCase();
  const preferredType = rawType === "tv" || rawType === "series" ? "tv" : "movie";
  const year = (item?.year || "").toString().replace(/[^0-9]/g, "").slice(0, 4);
  const tmdbLang = lang === "fr" ? "fr-FR" : (lang === "en" ? "en-US" : "ar-SA");

  const tryFetch = async (endpoint, queryTitle, yr) => {
    const params = { query: queryTitle, language: tmdbLang, include_adult: "false" };
    if (yr) {
      if (endpoint === "movie") params.year = yr;
      else params.first_air_date_year = yr;
    }
    const d = await tmdbFetchJson(env, `/search/${endpoint}`, params);
    const results = Array.isArray(d?.results) ? d.results : [];
    if (results.length === 0) return null;
    return results.find(x => x && x.poster_path) || results[0];
  };

  let hit = await tryFetch(preferredType, title, year);
  let resolvedType = preferredType;
  if (!hit && year) hit = await tryFetch(preferredType, title, "");
  if (!hit) {
    const altType = preferredType === "movie" ? "tv" : "movie";
    hit = await tryFetch(altType, title, year) || await tryFetch(altType, title, "");
    if (hit) resolvedType = altType;
  }
  if (!hit || !hit.id) return null;
  return mapTmdbHitToRec(hit, resolvedType, item?.reason || "");
}

async function verifyRecommendationsWithTmdb(env, rawItems, lang, maxCount = 5, excludeTmdbId = "") {
  if (!Array.isArray(rawItems) || rawItems.length === 0) return [];
  const hiddenSet = await getHiddenVodSet(env.DB);
  const candidates = rawItems.slice(0, Math.min(rawItems.length, maxCount + 3));
  const resolved = await Promise.all(candidates.map(item => searchTmdbOne(env, item, lang)));

  const seen = new Set();
  const out = [];
  for (const r of resolved) {
    if (!r || !r.tmdb_id) continue;
    if (excludeTmdbId && r.tmdb_id === String(excludeTmdbId)) continue;
    const key = `${r.media_type}:${r.tmdb_id}`;
    if (hiddenSet.has(key) || seen.has(key)) continue;
    seen.add(key);
    out.push(r);
    if (out.length >= maxCount) break;
  }
  return out;
}

// ==================== ALWAYS-ON SMART CINEMA FALLBACK ENGINE ====================
// Guarantees REYZO AI NEVER goes down (even if Cloudflare free daily AI neurons are 100% used!)
async function searchWikipediaPlotTitles(query, lang) {
  const clean = (query || "").toString().trim();
  if (clean.length < 4) return [];
  const wikiHost = lang === "ar" ? "ar.wikipedia.org" : (lang === "fr" ? "fr.wikipedia.org" : "en.wikipedia.org");
  const filmSuffix = lang === "ar" ? " فيلم" : " film";
  const qs = new URLSearchParams({
    action: "query",
    list: "search",
    srsearch: `${clean}${filmSuffix}`,
    srlimit: "6",
    format: "json"
  });
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 3500);
  try {
    const resp = await fetch(`https://${wikiHost}/w/api.php?${qs.toString()}`, {
      signal: controller.signal,
      headers: { "User-Agent": "ReyzoTV-CinemaAI/3.7" }
    });
    clearTimeout(timer);
    if (!resp.ok) return [];
    const data = await resp.json();
    const list = Array.isArray(data?.query?.search) ? data.query.search : [];
    const titles = [];
    for (const entry of list) {
      const rawTitle = String(entry?.title || "").trim();
      if (!rawTitle) continue;
      // Ignore Wikipedia list/category articles
      if (/^(قائمة|تصنيف|liste de|list of|category:)/i.test(rawTitle)) continue;
      const cleaned = rawTitle
        .replace(/\s*\((?:فلم|فيلم|مسلسل|film|movie|tv series|série télévisée)[^)]*\)\s*/gi, "")
        .replace(/\s*\(\d{4}\)\s*/g, "")
        .trim();
      if (cleaned.length >= 2) {
        const isTv = /(مسلسل|series|série)/i.test(rawTitle);
        titles.push({ title: cleaned, media_type: isTv ? "tv" : "movie" });
      }
    }
    return titles.slice(0, 4);
  } catch (_) {
    clearTimeout(timer);
    return [];
  }
}

function detectCinemaIntent(message, mode) {
  const lower = (message || "").toLowerCase();
  const wantsSeries = /(مسلسل|مسلسلات|حلقات|موسم|série|séries|series|tv show|anime|أنمي|انمي|animé)/i.test(lower);
  const mediaType = wantsSeries ? "tv" : "movie";

  if (mode === "party" || /(سهرة|أصدقاء|اصدقاء|سهره|soirée|entre amis|watch party|friends|party)/i.test(lower)) {
    return {
      key: "party",
      mediaType: "movie",
      genres: "28,35,12",
      minRating: "7.0",
      minVotes: "800",
      reply: {
        ar: "إليك أقوى 3 أفلام حماسية وممتعة مثالية لسهرة جماعية مع الأصدقاء!",
        fr: "Voici une sélection parfaite de films captivants pour une soirée Watch Party entre amis !",
        en: "Here are awesome crowd-pleasing picks made for a Watch Party night with friends!"
      },
      reason: {
        ar: "خيار ممتع ومليء بالإثارة للسهرة الجماعية",
        fr: "Idéal pour une soirée animée entre amis",
        en: "Crowd-pleasing pick for a fun group night"
      }
    };
  }
  if (/(نهاية صادمة|نهايه صادمه|تقلب|غموض|ذكاء|تشويق|fin choquante|plot twist|mind.?bending|twist|mystère|thriller)/i.test(lower)) {
    return {
      key: "twist",
      mediaType,
      genres: mediaType === "tv" ? "9648,80" : "53,9648",
      minRating: "7.5",
      minVotes: "1000",
      reply: {
        ar: "حضرتُ لك أعمالاً قوية بنهايات صادمة وتشويق لا يُنسى!",
        fr: "Voici des chefs-d'œuvre au suspense haletant et aux fins totalement imprévisibles !",
        en: "Here are gripping picks packed with unforgettable twists and suspense!"
      },
      reason: {
        ar: "حبكة ذكية وتشويق مستمر حتى اللحظة الأخيرة",
        fr: "Intrigue brillante et rebondissement mémorable",
        en: "Twisty, gripping plot from start to finish"
      }
    };
  }
  if (/(رعب|خوف|مرعب|جن|أشباح|horreur|peur|flippant|horror|scary|creepy)/i.test(lower)) {
    return {
      key: "horror",
      mediaType: "movie",
      genres: "27,53",
      minRating: "6.7",
      minVotes: "600",
      reply: {
        ar: "استعد لجرعة حقيقية من الرعب والتوتر مع هذه الترشيحات المرعبة!",
        fr: "Préparez-vous à frissonner avec ces excellents films d'horreur !",
        en: "Get ready for real chills with these standout horror picks!"
      },
      reason: {
        ar: "أجواء رعب مشدودة وتقييم قوي",
        fr: "Atmosphère terrifiante et suspense garanti",
        en: "Chilling atmosphere with strong ratings"
      }
    };
  }
  if (/(مضحك|كوميدي|كوميديا|خفيف|ضحك|drôle|léger|comédie|comedy|funny|laugh)/i.test(lower)) {
    return {
      key: "comedy",
      mediaType,
      genres: "35",
      minRating: "7.0",
      minVotes: "700",
      reply: {
        ar: "إليك اختيارات خفيفة ومضحكة ترفع المعنويات فوراً!",
        fr: "Voici des comédies légères et vraiment drôles pour passer un super moment !",
        en: "Here are fun, feel-good comedies guaranteed to lift your mood!"
      },
      reason: {
        ar: "كوميديا ذكية وخفيفة وممتعة جداً",
        fr: "Comédie fraîche, drôle et très bien notée",
        en: "Lighthearted, funny, and crowd-favorite"
      }
    };
  }
  if (/(فضاء|فضائي|صحن طائر|كائنات|خيال علمي|alien|ufo|space|sci-?fi|science.?fiction|futur)/i.test(lower)) {
    return {
      key: "scifi",
      mediaType,
      genres: mediaType === "tv" ? "10765" : "878",
      minRating: "7.1",
      minVotes: "700",
      reply: {
        ar: "إليك أقوى أعمال الخيال العلمي والفضاء التي تطابق طلبك!",
        fr: "Voici les meilleurs titres de science-fiction et d'extraterrestres correspondant à votre recherche !",
        en: "Here are top sci-fi & alien picks matching what you're looking for!"
      },
      reason: {
        ar: "خيال علمي مشوّق وقصة فضائية مميزة",
        fr: "Science-fiction captivante et univers fascinant",
        en: "Gripping sci-fi concept with stellar visuals"
      }
    };
  }
  if (/(أنمي|انمي|كرتون|ياباني|animé|anime|manga)/i.test(lower)) {
    return {
      key: "anime",
      mediaType: "tv",
      genres: "16",
      origLang: "ja",
      minRating: "7.8",
      minVotes: "300",
      reply: {
        ar: "إليك نخبة من أقوى أعمال الأنمي بتقييمات عالية جداً!",
        fr: "Voici une sélection d'animés incontournables et très bien notés !",
        en: "Here are top-rated anime picks you'll love!"
      },
      reason: {
        ar: "أنمي مذهل بقصة قوية وتحريك رائع",
        fr: "Animé culte avec une histoire prenante",
        en: "Critically acclaimed anime with gripping story"
      }
    };
  }
  if (/(جواهر مخفية|غير معروف|تحفة|pépites|caché|hidden gem|underrated)/i.test(lower)) {
    return {
      key: "gems",
      mediaType,
      genres: "",
      minRating: "7.7",
      minVotes: "250",
      maxVotes: "3200",
      reply: {
        ar: "اكتشف هذه الجواهر السينمائية المخفية ذات التقييمات العالية!",
        fr: "Découvrez ces véritables pépites méconnues aux notes exceptionnelles !",
        en: "Discover these underrated hidden gems with outstanding ratings!"
      },
      reason: {
        ar: "جوهرة سينمائية مميزة وتقييم عالٍ",
        fr: "Pépite originale saluée par les spectateurs",
        en: "Underrated gem with rave audience scores"
      }
    };
  }
  if (/(أكشن|اكشن|قتال|حرب|انتقام|action|bagarre|guerre|fight)/i.test(lower)) {
    return {
      key: "action",
      mediaType,
      genres: mediaType === "tv" ? "10759" : "28",
      minRating: "7.1",
      minVotes: "900",
      reply: {
        ar: "إليك أقوى ترشيحات الأكشن والإثارة عالية الأدرينالين!",
        fr: "Voici le meilleur de l'action intense et explosive !",
        en: "Here are high-octane action picks packed with adrenaline!"
      },
      reason: {
        ar: "أكشن متواصل وإثارة من البداية للنهاية",
        fr: "Action non-stop et scènes spectaculaires",
        en: "High-energy action from start to finish"
      }
    };
  }
  if (/(جريمة|عصابات|مافيا|بوليسي|تحقيق|crime|mafia|policier|detective)/i.test(lower)) {
    return {
      key: "crime",
      mediaType,
      genres: "80",
      minRating: "7.4",
      minVotes: "700",
      reply: {
        ar: "إليك أقوى أعمال الجريمة والتحقيق المشوّقة!",
        fr: "Voici des polars et récits criminels captivants !",
        en: "Here are gripping crime and detective picks!"
      },
      reason: {
        ar: "دراما جريمة قوية ومحبوكة بإتقان",
        fr: "Thriller criminel intense et haletant",
        en: "Masterful crime storytelling and tension"
      }
    };
  }
  if (/(رومانسي|حب|عاطفي|romance|amour|romantique|love)/i.test(lower)) {
    return {
      key: "romance",
      mediaType,
      genres: "10749,18",
      minRating: "7.2",
      minVotes: "500",
      reply: {
        ar: "إليك اختيارات رومانسية دافئة ومؤثرة لمشاهدة ممتعة!",
        fr: "Voici de belles histoires romantiques et émouvantes !",
        en: "Here are heartfelt romantic picks for a cozy watch!"
      },
      reason: {
        ar: "قصة رومانسية مؤثرة وأداء رائع",
        fr: "Histoire d'amour touchante et captivante",
        en: "Heartfelt romance with memorable performances"
      }
    };
  }

  return {
    key: "trending",
    mediaType,
    genres: "",
    minRating: "7.3",
    minVotes: "900",
    reply: {
      ar: "إليك أفضل الترشيحات المتطابقة مع بحثك على Reyzo TV!",
      fr: "Voici les meilleures recommandations trouvées pour vous sur Reyzo TV !",
      en: "Here are the top matches curated for you on Reyzo TV!"
    },
    reason: {
      ar: "ترشيح مميز بتقييم عالٍ على Reyzo TV",
      fr: "Sélection très bien notée sur Reyzo TV",
      en: "Top-rated pick ready to stream on Reyzo TV"
    }
  };
}

async function runSmartCinemaFallback(env, { message, mode, lang, favorites, recent, recCount }) {
  const replyLang = mode === "for_you" ? normLang(lang) : detectMessageLang(message, lang);
  const tmdbLang = replyLang === "fr" ? "fr-FR" : (replyLang === "en" ? "en-US" : "ar-SA");
  const hiddenSet = await getHiddenVodSet(env.DB);

  // 1. Live TV channels directly from D1
  if (looksLikeLiveChannelQuery(message)) {
    const channels = await matchLiveChannelsInD1(env.DB, message, []);
    if (channels.length > 0) {
      const tvReply = replyLang === "fr"
        ? "Voici les chaînes en direct disponibles maintenant sur Reyzo TV :"
        : (replyLang === "en"
          ? "Here are the live channels available right now on Reyzo TV:"
          : "إليك القنوات المباشرة المتوفرة الآن على Reyzo TV:");
      return {
        engine: "reyzo-smart-tv",
        reply: tvReply,
        recommendations: [],
        live_channels: channels
      };
    }
  }

  // 2. Personalized "For You" via TMDB Recommendations (0 AI neurons burned!)
  if (mode === "for_you") {
    const seedTitles = [...(favorites || []), ...(recent || [])].filter(Boolean).slice(0, 3);
    const out = [];
    const seen = new Set();
    for (const seed of seedTitles) {
      const hit = await searchTmdbOne(env, { title: seed, media_type: "movie" }, replyLang);
      if (hit && hit.tmdb_id) {
        seen.add(`${hit.media_type}:${hit.tmdb_id}`);
        const recData = await tmdbFetchJson(env, `/${hit.media_type}/${hit.tmdb_id}/recommendations`, { language: tmdbLang, page: "1" });
        const list = Array.isArray(recData?.results) ? recData.results : [];
        for (const r of list) {
          if (!r || !r.id || !r.poster_path) continue;
          const k = `${hit.media_type}:${r.id}`;
          if (seen.has(k) || hiddenSet.has(k)) continue;
          seen.add(k);
          const why = replyLang === "fr"
            ? `Parce que vous avez aimé ${hit.title}`
            : (replyLang === "en" ? `Because you liked ${hit.title}` : `لأنك أحببت ${hit.title}`);
          out.push(mapTmdbHitToRec(r, hit.media_type, why));
          if (out.length >= recCount) break;
        }
      }
      if (out.length >= recCount) break;
    }
    if (out.length < recCount) {
      const trend = await tmdbFetchJson(env, "/trending/all/week", { language: tmdbLang, page: "1" });
      for (const r of (trend?.results || [])) {
        if (!r || !r.id || !r.poster_path) continue;
        const mt = r.media_type === "tv" ? "tv" : "movie";
        const k = `${mt}:${r.id}`;
        if (seen.has(k) || hiddenSet.has(k)) continue;
        seen.add(k);
        const why = replyLang === "fr" ? "Tendance incontournable" : (replyLang === "en" ? "Trending hit right now" : "الأكثر رواجاً وتقييماً هذا الأسبوع");
        out.push(mapTmdbHitToRec(r, mt, why));
        if (out.length >= recCount) break;
      }
    }
    return {
      engine: "reyzo-smart-foryou",
      reply: replyLang === "fr" ? "Sélection personnalisée selon vos goûts !" : (replyLang === "en" ? "Handpicked just for your taste!" : "اختيارات مخصّصة تماماً لذوقك السينمائي!"),
      recommendations: out.slice(0, recCount),
      live_channels: []
    };
  }

  // 3. Plot / Direct Title / Wikipedia + TMDB Discover Smart Matching
  const intent = detectCinemaIntent(message, mode);
  const collected = [];
  const seen = new Set();
  const pushRec = (rec) => {
    if (!rec || !rec.tmdb_id || !rec.poster_url) return;
    const k = `${rec.media_type}:${rec.tmdb_id}`;
    if (seen.has(k) || hiddenSet.has(k)) return;
    seen.add(k);
    collected.push(rec);
  };

  const isDescribeLike = mode === "describe" || (intent.key === "trending" && message.length >= 4);

  if (isDescribeLike) {
    // Run direct TMDB search + Wikipedia plot search in parallel for specific titles or describe-to-find plots
    const [multiRes, wikiHits] = await Promise.all([
      tmdbFetchJson(env, "/search/multi", { query: message.slice(0, 80), language: tmdbLang, include_adult: "false" }),
      searchWikipediaPlotTitles(message, replyLang)
    ]);

    for (const r of (multiRes?.results || []).slice(0, 3)) {
      if (r && (r.media_type === "movie" || r.media_type === "tv") && r.poster_path) {
        const why = replyLang === "fr" ? "Correspond directement à votre recherche" : (replyLang === "en" ? "Direct match for your search" : "مطابق مباشرة لبحثك");
        pushRec(mapTmdbHitToRec(r, r.media_type, why));
      }
    }

    if (wikiHits.length > 0 && collected.length < recCount) {
      const resolvedWiki = await Promise.all(
        wikiHits.map(w => searchTmdbOne(env, {
          title: w.title,
          media_type: w.media_type,
          reason: replyLang === "fr" ? "Trouvé d'après votre description" : (replyLang === "en" ? "Matched from your plot description" : "مطابق لوصف القصة الذي ذكرته")
        }, replyLang))
      );
      for (const r of resolvedWiki) {
        pushRec(r);
        if (collected.length >= recCount) break;
      }
    }
  }

  // Fill remaining slots with high-rated TMDB discovery tailored to the detected mood/genre
  if (collected.length < recCount) {
    const preferTopRated = intent.key === "twist" || intent.key === "gems" || intent.key === "anime" || intent.key === "crime";
    const randomPage = String(1 + (Date.now() % 3));
    const discoverParams = {
      language: tmdbLang,
      sort_by: preferTopRated ? "vote_average.desc" : "popularity.desc",
      include_adult: "false",
      "vote_average.gte": intent.minRating || "7.0",
      "vote_count.gte": preferTopRated ? "1500" : (intent.minVotes || "400"),
      page: randomPage
    };
    if (intent.genres) discoverParams.with_genres = intent.genres;
    if (intent.origLang) discoverParams.with_original_language = intent.origLang;
    if (intent.maxVotes) {
      discoverParams["vote_count.gte"] = "300";
      discoverParams["vote_count.lte"] = intent.maxVotes;
    }

    let disc = await tmdbFetchJson(env, `/discover/${intent.mediaType}`, discoverParams);
    if (!disc?.results?.length) {
      discoverParams.page = "1";
      disc = await tmdbFetchJson(env, `/discover/${intent.mediaType}`, discoverParams);
    }
    const reasonStr = intent.reason[replyLang] || intent.reason.en;
    const pool = Array.isArray(disc?.results) ? [...disc.results] : [];
    // Shuffle top 12 gently so clicking "More picks" gives fresh gems each time
    for (let i = Math.min(pool.length, 12) - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [pool[i], pool[j]] = [pool[j], pool[i]];
    }
    for (const r of pool) {
      if (!r || !r.poster_path) continue;
      pushRec(mapTmdbHitToRec(r, intent.mediaType, reasonStr));
      if (collected.length >= recCount) break;
    }
  }

  const replyText = intent.reply[replyLang] || intent.reply.en;
  return {
    engine: "reyzo-smart-cinema",
    reply: replyText,
    recommendations: collected.slice(0, recCount),
    live_channels: []
  };
}

async function runSmartDetailFallback(env, { tmdbId, mediaType, title, overview, genres, lang }) {
  const tmdbLang = lang === "fr" ? "fr-FR" : (lang === "en" ? "en-US" : "ar-SA");
  const hiddenSet = await getHiddenVodSet(env.DB);
  let detail = null;
  if (tmdbId) {
    detail = await tmdbFetchJson(env, `/${mediaType}/${tmdbId}`, {
      language: tmdbLang,
      append_to_response: "recommendations,similar"
    });
  }

  const cleanOverview = String(detail?.overview || overview || "").trim();
  const summary = cleanOverview
    ? cleanOverview.slice(0, 320)
    : (lang === "fr"
      ? `${title} offre une expérience captivante sans rien dévoiler de son dénouement.`
      : (lang === "en"
        ? `${title} delivers an engaging watch with plenty of memorable moments and zero spoilers.`
        : `يقدم «${title}» تجربة مشاهدة مشوّقة وممتعة بدون حرق لأي أحداث.`));

  const genreNames = Array.isArray(detail?.genres) && detail.genres.length > 0
    ? detail.genres.map(g => String(g.name || "").trim()).filter(Boolean)
    : String(genres || "").split(/[,،•|]/).map(s => s.trim()).filter(Boolean);

  const genreText = genreNames.join(" ").toLowerCase();
  const isHardMature = !!detail?.adult || /(horror|رعب|horreur|crime|جريمة|war|حرب|thriller)/i.test(genreText);
  const isFamily = /(family|عائلي|familial|animation|كرتون|أنمي|comedy|كوميدي)/i.test(genreText) && !isHardMature;
  const familyFriendly = isFamily ? "yes" : (isHardMature ? "no" : "moderate");
  const familyNote = familyFriendly === "yes"
    ? (lang === "fr" ? "Convient parfaitement à une séance en famille." : (lang === "en" ? "Great choice for family viewing." : "مناسب جداً للمشاهدة العائلية."))
    : familyFriendly === "no"
      ? (lang === "fr" ? "Contient des scènes intenses ou sombres — plutôt recommandé aux ados et adultes." : (lang === "en" ? "Contains intense or dark themes — better suited for teens and adults." : "يتضمن مشاهد حماسية أو داكنة — يُفضّل للمراهقين والكبار."))
      : (lang === "fr" ? "Convient au grand public avec quelques moments intenses." : (lang === "en" ? "Suitable for general audiences with some intense moments." : "مناسب لأغلب المشاهدين مع بعض لحظات التشويق."));

  const rawSim = [
    ...(Array.isArray(detail?.recommendations?.results) ? detail.recommendations.results : []),
    ...(Array.isArray(detail?.similar?.results) ? detail.similar.results : [])
  ];
  const similar = [];
  const seen = new Set();
  for (const r of rawSim) {
    if (!r || !r.id || !r.poster_path) continue;
    if (String(r.id) === String(tmdbId)) continue;
    const k = `${mediaType}:${r.id}`;
    if (seen.has(k) || hiddenSet.has(k)) continue;
    seen.add(k);
    const why = lang === "fr" ? "Même ambiance et style similaire" : (lang === "en" ? "Similar vibe and storytelling" : "أجواء وقصة قريبة جداً منه");
    similar.push(mapTmdbHitToRec(r, mediaType, why));
    if (similar.length >= 3) break;
  }

  return {
    engine: "reyzo-smart-detail",
    summary_no_spoiler: summary,
    family_friendly: familyFriendly,
    family_note: familyNote,
    vibe_tags: genreNames.slice(0, 3),
    similar
  };
}

// ==================== D1 LIVE CHANNELS MATCHING ====================
function looksLikeLiveChannelQuery(text) {
  const lower = (text || "").toString().toLowerCase();
  return LIVE_TV_KEYWORDS.some(k => lower.includes(k));
}

async function matchLiveChannelsInD1(db, message, aiKeywords = []) {
  try {
    const rawTerms = [];
    if (Array.isArray(aiKeywords)) {
      for (const kw of aiKeywords) {
        const s = (kw || "").toString().trim().toLowerCase();
        if (s.length >= 2) rawTerms.push(s);
      }
    }
    const cleanWords = (message || "")
      .toString()
      .toLowerCase()
      .replace(/[^\p{L}\p{N}\s+]/gu, " ")
      .split(/\s+/)
      .filter(w => w.length >= 2);

    const synonymMap = [
      { keys: ["رياضة", "رياضية", "كورة", "كرة", "مباراة", "مباريات", "sport", "sports", "foot", "football", "match"], adds: ["sport", "bein", "ssc", "canal", "rmc", "eurosport", "dazn"] },
      { keys: ["أخبار", "اخبار", "news", "infos"], adds: ["news", "jazeera", "arabiya", "france 24", "cnn", "bbc", "sky"] },
      { keys: ["أطفال", "اطفال", "كرتون", "kids", "enfants", "cartoon"], adds: ["kids", "cartoon", "disney", "spacetoon", "mbc 3", "jeem"] },
      { keys: ["أفلام", "افلام", "سينما", "cinema", "cinéma", "films", "movies"], adds: ["mbc 2", "mbc max", "osn", "rotana", "cinema", "action", "canal"] },
      { keys: ["فرنسية", "فرنسي", "france", "français", "francais"], adds: ["fr", "tf1", "france", "m6", "canal", "rmc"] },
      { keys: ["عربية", "عربي", "arabe", "arabic"], adds: ["mbc", "rotana", "bein", "osn", "jazeera", "ar"] }
    ];

    const tokens = new Set([...rawTerms, ...cleanWords]);
    for (const entry of synonymMap) {
      if (entry.keys.some(k => cleanWords.includes(k) || (message || "").toLowerCase().includes(k))) {
        for (const a of entry.adds) tokens.add(a);
      }
    }

    const rows = await db.prepare(
      `SELECT c.id, c.category_id, c.name, c.logo_url, c.sources_json, cat.name AS category_name
       FROM live_channels c
       LEFT JOIN live_categories cat ON cat.id = c.category_id
       WHERE c.is_hidden = 0 AND c.is_broken = 0 AND (cat.is_hidden IS NULL OR cat.is_hidden = 0)
       ORDER BY COALESCE(cat.sort_order, 9999) ASC, c.sort_order ASC, c.name ASC
       LIMIT 350`
    ).all();

    const scored = [];
    for (const r of (rows.results || [])) {
      let sources = [];
      try {
        sources = JSON.parse(r.sources_json || "[]");
      } catch (_) {}
      if (!Array.isArray(sources) || sources.length === 0) continue;
      const hay = `${r.name || ""} ${r.category_name || ""}`.toLowerCase();
      let score = 0;
      for (const tok of tokens) {
        if (tok.length < 2) continue;
        if (hay.includes(tok)) {
          score += tok.length >= 4 ? 3 : 2;
        }
      }
      if (score > 0) {
        scored.push({
          score,
          id: r.id,
          category_id: r.category_id,
          category_name: r.category_name || "",
          name: r.name,
          logo_url: r.logo_url || "",
          stream_url: sources[0]?.url || "",
          sources
        });
      }
    }

    if (scored.length === 0 && looksLikeLiveChannelQuery(message)) {
      for (const r of (rows.results || []).slice(0, 6)) {
        let sources = [];
        try { sources = JSON.parse(r.sources_json || "[]"); } catch (_) {}
        if (!Array.isArray(sources) || sources.length === 0) continue;
        scored.push({
          score: 1,
          id: r.id,
          category_id: r.category_id,
          category_name: r.category_name || "",
          name: r.name,
          logo_url: r.logo_url || "",
          stream_url: sources[0]?.url || "",
          sources
        });
      }
    }

    scored.sort((a, b) => b.score - a.score);
    return scored.slice(0, 6).map(({ score, ...rest }) => rest);
  } catch (_) {
    return [];
  }
}

// ==================== ROUTE HANDLER ====================
export async function handleAiRoutes(request, env, url, path, helpers) {
  const { jsonResp, sha256Hex } = helpers;

  // 1. GET /api/ai/quota
  if (path === "/api/ai/quota" && request.method === "GET") {
    const { map } = await loadAppConfigMap(env.DB);
    const cfg = buildStructuredConfig(map);
    const fakeBody = {
      userKey: url.searchParams.get("user") || "",
      deviceId: url.searchParams.get("device_id") || ""
    };
    const { userKey, role } = await resolveUserKey(request, fakeBody, env, helpers);
    const dayKey = utcDayKey();
    const used = await getDailyUsage(env.DB, userKey, dayKey);
    const isAdmin = role === "ADMIN" || role === "SUPER_ADMIN";
    const limit = isAdmin ? Math.max(cfg.ai_daily_limit, 100) : cfg.ai_daily_limit;
    const hasGemini = !!(env.GEMINI_API_KEY || (cfg.gemini_api_key && cfg.gemini_api_key.trim()));
    return jsonResp({
      status: "success",
      enabled: !!cfg.ai_enabled,
      engine: hasGemini ? "gemini-3.1-flash-lite" : (env.GROQ_API_KEY ? "groq-llama-3.3" : "reyzo-hybrid-ai"),
      used,
      limit,
      remaining: Math.max(0, limit - used)
    });
  }

  // 2. POST /api/ai/chat
  if (path === "/api/ai/chat" && request.method === "POST") {
    try {
      const body = await request.json();
      const lang = normLang(body.lang);
      const mode = (body.mode || "chat").toString().toLowerCase().trim();
      const message = (body.message || "").toString().trim().slice(0, 600);
      const history = Array.isArray(body.history) ? body.history.slice(-4) : [];
      const favorites = Array.isArray(body.favorites) ? body.favorites.slice(0, 12).map(x => String(x || "").trim()).filter(Boolean) : [];
      const recent = Array.isArray(body.recent) ? body.recent.slice(0, 10).map(x => String(x || "").trim()).filter(Boolean) : [];

      if (!message && mode !== "for_you" && mode !== "party") {
        return jsonResp({ status: "error", message: localizedSystemMessage(lang, "empty") }, 400);
      }

      const { map } = await loadAppConfigMap(env.DB);
      const cfg = buildStructuredConfig(map);
      if (!cfg.ai_enabled) {
        return jsonResp({ status: "disabled", errorType: "AI_DISABLED", message: localizedSystemMessage(lang, "disabled") }, 403);
      }

      const { userKey, role } = await resolveUserKey(request, body, env, helpers);
      const dayKey = utcDayKey();
      const isAdmin = role === "ADMIN" || role === "SUPER_ADMIN";
      const limit = isAdmin ? Math.max(cfg.ai_daily_limit, 100) : cfg.ai_daily_limit;
      const currentUsed = await getDailyUsage(env.DB, userKey, dayKey);

      if (currentUsed >= limit && mode !== "for_you") {
        return jsonResp({
          status: "limit_reached",
          errorType: "AI_LIMIT_REACHED",
          message: localizedSystemMessage(lang, "limit"),
          quota: { used: currentUsed, limit, remaining: 0 }
        }, 429);
      }

      const recCount = mode === "party" ? 3 : (mode === "for_you" ? 6 : 4);

      // Zero-Neuron Personalized Home Picks (cached 12h per user taste)
      if (mode === "for_you") {
        const tasteSig = `${lang}|${favorites.slice(0, 6).join(",")}|${recent.slice(0, 4).join(",")}`;
        const fyKey = "foryou_" + (await sha256Hex(tasteSig)).slice(0, 28);
        const cachedFy = await readAiCache(env.DB, fyKey);
        if (cachedFy && Array.isArray(cachedFy.recommendations) && cachedFy.recommendations.length > 0) {
          return jsonResp({
            status: "success",
            engine: cachedFy.engine || "reyzo-smart-foryou",
            cached: true,
            reply: cachedFy.reply || "",
            recommendations: cachedFy.recommendations,
            live_channels: [],
            quota: { used: currentUsed, limit, remaining: Math.max(0, limit - currentUsed) }
          });
        }
        const fyRes = await runSmartCinemaFallback(env, { message, mode, lang, favorites, recent, recCount });
        if (fyRes.recommendations.length > 0) {
          await writeAiCache(env.DB, fyKey, lang, fyRes, 12 * 3600 * 1000);
        }
        return jsonResp({
          status: "success",
          engine: fyRes.engine,
          cached: false,
          reply: fyRes.reply,
          recommendations: fyRes.recommendations,
          live_channels: [],
          quota: { used: currentUsed, limit, remaining: Math.max(0, limit - currentUsed) }
        });
      }

      // Check cache for common single-turn queries (scoped by engine tier so Gemini never serves stale fallback answers!)
      const hasGeminiKey = !!((env.GEMINI_API_KEY || cfg.gemini_api_key || "").toString().trim());
      const engineTier = hasGeminiKey ? "gemini_v2" : "cf70b_v2";
      const isCacheable = history.length === 0 && message.length <= 160;
      let cacheKey = "";
      if (isCacheable) {
        const normKey = `${engineTier}|${mode}|${lang}|${message.toLowerCase().replace(/\s+/g, " ")}`;
        cacheKey = "chat_" + (await sha256Hex(normKey)).slice(0, 32);
        const cached = await readAiCache(env.DB, cacheKey);
        if (cached) {
          let liveChannels = [];
          if (looksLikeLiveChannelQuery(message) || (Array.isArray(cached.channel_keywords) && cached.channel_keywords.length > 0)) {
            liveChannels = await matchLiveChannelsInD1(env.DB, message, cached.channel_keywords || []);
          }
          const usedAfter = await incrementDailyUsage(env.DB, userKey, dayKey);
          return jsonResp({
            status: "success",
            engine: cached.engine || "cache",
            cached: true,
            reply: cached.reply || "",
            recommendations: cached.recommendations || [],
            live_channels: liveChannels,
            quota: { used: usedAfter, limit, remaining: Math.max(0, limit - usedAfter) }
          });
        }
      }

      const detectedLang = detectMessageLang(message, lang);
      const hasFreeText = message.length > 0;
      const languageRule = hasFreeText
        ? `CRITICAL MULTILINGUAL RULE: Automatically detect the EXACT language and dialect of the user's message (Arabic, Algerian Darija, Arabizi, French, English, Spanish, etc.). ALWAYS write "reply" and every "reason" in the EXACT same language/dialect the user wrote — fall back to ${langName(detectedLang)} if ambiguous.`
        : `Language for "reply" and "reason": ${langName(detectedLang)}.`;

      const systemPrompt = `You are REYZO AI, an expert multilingual cinema, TV series & live TV assistant inside the REYZO streaming app.
ALWAYS respond with STRICT valid JSON ONLY (no markdown outside JSON).
${languageRule}

Required JSON schema:
{
  "reply": "Clear, accurate 1-2 sentence response in the user's detected language/dialect.",
  "recommendations": [
    {
      "title": "Exact official English or original title for TMDB search (e.g. The Vampire Diaries, Inception, Breaking Bad)",
      "media_type": "movie" or "tv",
      "year": "YYYY",
      "reason": "One punchy line in the user's detected language explaining why it matches"
    }
  ],
  "channel_keywords": ["optional keywords if user asks for Live TV / sports / news channels; otherwise []"]
}

Rules:
- Recommend ONLY real, well-known, already-released movies or TV series (released <= 2026).
- CRITICAL: If the user asks to identify a SPECIFIC movie or TV series by character name, actor, or plot (e.g. "Elena vampire" -> "The Vampire Diaries"), identify the EXACT real title first with its exact official TMDB English title, correct media_type ("tv" vs "movie"), and release year — do NOT guess random unrelated shows!
- For general recommendation requests, return up to ${recCount} strong, diverse recommendations.
- Never include spoilers.`;

      let userPrompt = "";
      if (mode === "party") {
        userPrompt = `Mode: WATCH TOGETHER PARTY NIGHT.\nUser request: ${message || "Suggest 3 awesome movies for a Watch Together night with friends!"}\nRecommend exactly 3 great group-watch movies.`;
      } else {
        const histText = history.length
          ? "Recent conversation:\n" + history.map(h => `${h.role === "assistant" ? "REYZO AI" : "User"}: ${String(h.text || "").slice(0, 200)}`).join("\n") + "\n\n"
          : "";
        userPrompt = `${histText}Mode: ${mode.toUpperCase()}\nUser message: ${message}`;
      }

      const aiRes = await runStructuredAi(env, systemPrompt, userPrompt, cfg.gemini_api_key);

      let engineName = "";
      let replyText = "";
      let recommendations = [];
      let liveChannels = [];
      let chKeywords = [];

      if (aiRes && aiRes.data) {
        const parsed = aiRes.data;
        engineName = aiRes.engine;
        replyText = (parsed.reply || "").toString().trim().slice(0, 500);
        const rawRecs = Array.isArray(parsed.recommendations) ? parsed.recommendations : [];
        chKeywords = Array.isArray(parsed.channel_keywords) ? parsed.channel_keywords : [];
        const wantLive = looksLikeLiveChannelQuery(message) || chKeywords.length > 0;
        const [recs, chs] = await Promise.all([
          verifyRecommendationsWithTmdb(env, rawRecs, detectedLang, recCount),
          wantLive ? matchLiveChannelsInD1(env.DB, message, chKeywords) : Promise.resolve([])
        ]);
        recommendations = recs;
        liveChannels = chs;
      }

      // ALWAYS-ON Smart Cinema Fallback: if LLM failed / daily free neurons hit 10k / empty cards -> instant verified response!
      if (!replyText || (recommendations.length === 0 && liveChannels.length === 0)) {
        const fb = await runSmartCinemaFallback(env, {
          message,
          mode,
          lang: detectedLang,
          favorites,
          recent,
          recCount
        });
        if (!engineName) engineName = fb.engine;
        if (!replyText) replyText = fb.reply;
        if (recommendations.length === 0) recommendations = fb.recommendations;
        if (liveChannels.length === 0) liveChannels = fb.live_channels;
      }

      const usedAfter = await incrementDailyUsage(env.DB, userKey, dayKey);

      if (isCacheable && (recommendations.length > 0 || liveChannels.length > 0)) {
        const ttl = engineName.startsWith("reyzo-smart-") ? (15 * 60 * 1000) : (6 * 3600 * 1000);
        await writeAiCache(env.DB, cacheKey, detectedLang, {
          engine: engineName,
          reply: replyText,
          recommendations,
          channel_keywords: chKeywords
        }, ttl);
      }

      return jsonResp({
        status: "success",
        engine: engineName,
        cached: false,
        reply: replyText,
        recommendations,
        live_channels: liveChannels,
        quota: { used: usedAfter, limit, remaining: Math.max(0, limit - usedAfter) }
      });
    } catch (e) {
      return jsonResp({ status: "error", message: e.message || "AI Error" }, 500);
    }
  }

  // 3. POST /api/ai/detail-summary
  if (path === "/api/ai/detail-summary" && request.method === "POST") {
    try {
      const body = await request.json();
      const lang = normLang(body.lang);
      const tmdbId = (body.tmdb_id ?? body.tmdbId ?? "").toString().replace(/[^0-9]/g, "").trim();
      const mediaType = (body.media_type ?? body.mediaType ?? "movie").toString().toLowerCase() === "tv" ? "tv" : "movie";
      const title = (body.title || "").toString().trim().slice(0, 160);
      const overview = (body.overview || "").toString().trim().slice(0, 600);
      const genres = (body.genres || "").toString().trim().slice(0, 160);
      const year = (body.year || "").toString().trim().slice(0, 10);

      if (!title && !tmdbId) {
        return jsonResp({ status: "error", message: "Missing title or tmdb_id" }, 400);
      }

      const { map } = await loadAppConfigMap(env.DB);
      const cfg = buildStructuredConfig(map);
      if (!cfg.ai_enabled) {
        return jsonResp({ status: "disabled", errorType: "AI_DISABLED", message: localizedSystemMessage(lang, "disabled") }, 403);
      }

      const { userKey, role } = await resolveUserKey(request, body, env, helpers);
      const dayKey = utcDayKey();
      const isAdmin = role === "ADMIN" || role === "SUPER_ADMIN";
      const limit = isAdmin ? Math.max(cfg.ai_daily_limit, 100) : cfg.ai_daily_limit;
      const currentUsed = await getDailyUsage(env.DB, userKey, dayKey);

      const cacheKey = `detail_${mediaType}_${tmdbId || (await sha256Hex(title.toLowerCase())).slice(0, 16)}_${lang}`;
      const cached = await readAiCache(env.DB, cacheKey);
      if (cached) {
        return jsonResp({
          status: "success",
          engine: cached.engine || "cache",
          cached: true,
          summary_no_spoiler: cached.summary_no_spoiler || "",
          family_friendly: cached.family_friendly || "moderate",
          family_note: cached.family_note || "",
          vibe_tags: cached.vibe_tags || [],
          similar: cached.similar || [],
          quota: { used: currentUsed, limit, remaining: Math.max(0, limit - currentUsed) }
        });
      }

      if (currentUsed >= limit) {
        return jsonResp({
          status: "limit_reached",
          errorType: "AI_LIMIT_REACHED",
          message: localizedSystemMessage(lang, "limit"),
          quota: { used: currentUsed, limit, remaining: 0 }
        }, 429);
      }

      const systemPrompt = `You are REYZO AI inside a cinema app.
Given a movie or TV series, return STRICT valid JSON ONLY in ${langName(lang)}:
{
  "summary_no_spoiler": "Engaging 2-3 sentence spoiler-free summary in target language (NEVER reveal plot twists or ending).",
  "family_friendly": "yes" | "moderate" | "no",
  "family_note": "Short 1-sentence guidance in target language explaining if it's suitable for family viewing.",
  "vibe_tags": ["3 short mood tags in target language"],
  "similar": [
    {
      "title": "Exact official English or original title for TMDB search (different from the input title)",
      "media_type": "movie" or "tv",
      "year": "YYYY",
      "reason": "One short line in target language explaining why fans will love it"
    }
  ]
}
Return exactly 3 real, well-known similar titles released <= 2025.`;

      const userPrompt = `Title: ${title} (${year || "N/A"})\nType: ${mediaType}\nGenres: ${genres || "N/A"}\nOverview: ${overview || "N/A"}`;

      const aiRes = await runStructuredAi(env, systemPrompt, userPrompt, cfg.gemini_api_key);
      let payloadToCache = null;

      if (aiRes && aiRes.data) {
        const p = aiRes.data;
        const similar = await verifyRecommendationsWithTmdb(env, Array.isArray(p.similar) ? p.similar : [], lang, 3, tmdbId);
        const famRaw = (p.family_friendly || "moderate").toString().toLowerCase();
        const familyFriendly = famRaw === "yes" || famRaw === "no" ? famRaw : "moderate";
        const vibeTags = Array.isArray(p.vibe_tags) ? p.vibe_tags.slice(0, 4).map(x => String(x || "").trim()).filter(Boolean) : [];
        payloadToCache = {
          engine: aiRes.engine,
          summary_no_spoiler: (p.summary_no_spoiler || "").toString().trim().slice(0, 600),
          family_friendly: familyFriendly,
          family_note: (p.family_note || "").toString().trim().slice(0, 240),
          vibe_tags: vibeTags,
          similar
        };
      } else {
        payloadToCache = await runSmartDetailFallback(env, { tmdbId, mediaType, title, overview, genres, lang });
      }

      const ttl = payloadToCache.engine === "reyzo-smart-detail" ? (30 * 60 * 1000) : (48 * 3600 * 1000);
      await writeAiCache(env.DB, cacheKey, lang, payloadToCache, ttl);
      const usedAfter = await incrementDailyUsage(env.DB, userKey, dayKey);

      return jsonResp({
        status: "success",
        engine: payloadToCache.engine,
        cached: false,
        ...payloadToCache,
        quota: { used: usedAfter, limit, remaining: Math.max(0, limit - usedAfter) }
      });
    } catch (e) {
      return jsonResp({ status: "error", message: e.message || "AI Error" }, 500);
    }
  }

  // 4. POST /api/ai/transcribe
  if (path === "/api/ai/transcribe" && request.method === "POST") {
    try {
      const { map } = await loadAppConfigMap(env.DB);
      const cfg = buildStructuredConfig(map);
      const urlObj = new URL(request.url);
      let lang = normLang(urlObj.searchParams.get("lang") || "ar");

      if (!cfg.ai_enabled) {
        return jsonResp({ status: "error", error: "ai_disabled", message: localizedSystemMessage(lang, "disabled") }, 403);
      }
      if (!env.AI) {
        return jsonResp({ status: "error", message: localizedSystemMessage(lang, "unavailable") }, 503);
      }

      const contentType = (request.headers.get("Content-Type") || "").toLowerCase();
      let audioBase64 = "";
      let audioBytes = null;

      if (contentType.includes("application/json")) {
        const body = await request.json().catch(() => ({}));
        if (body.lang) lang = normLang(body.lang);
        audioBase64 = (body.audioBase64 || body.audio || "").toString().trim();
        if (audioBase64.includes(",")) audioBase64 = audioBase64.split(",").pop() || "";
        if (audioBase64.length > 4_200_000) {
          return jsonResp({ status: "error", message: "Audio too large" }, 413);
        }
      } else {
        const buf = await request.arrayBuffer();
        if (!buf || buf.byteLength < 512) {
          return jsonResp({ status: "error", message: "Audio too short" }, 400);
        }
        if (buf.byteLength > 3_000_000) {
          return jsonResp({ status: "error", message: "Audio too large" }, 413);
        }
        audioBytes = new Uint8Array(buf);
        let bin = "";
        const chunk = 0x8000;
        for (let i = 0; i < audioBytes.length; i += chunk) {
          bin += String.fromCharCode.apply(null, audioBytes.subarray(i, i + chunk));
        }
        audioBase64 = btoa(bin);
      }

      if (!audioBase64 || audioBase64.length < 100) {
        return jsonResp({ status: "error", message: "Empty audio" }, 400);
      }

      let transcript = "";
      try {
        const res = await env.AI.run("@cf/openai/whisper-large-v3-turbo", {
          audio: audioBase64,
          task: "transcribe"
        });
        transcript = (res?.text || "").toString().trim();
      } catch (_) {}

      if (!transcript) {
        try {
          if (!audioBytes) {
            const rawBin = atob(audioBase64);
            audioBytes = new Uint8Array(rawBin.length);
            for (let i = 0; i < rawBin.length; i++) audioBytes[i] = rawBin.charCodeAt(i);
          }
          const res2 = await env.AI.run("@cf/openai/whisper", {
            audio: Array.from(audioBytes)
          });
          transcript = (res2?.text || "").toString().trim();
        } catch (_) {}
      }

      if (!transcript) {
        return jsonResp({ status: "error", message: localizedSystemMessage(lang, "empty") }, 422);
      }

      return jsonResp({ status: "success", text: transcript.slice(0, 500) });
    } catch (e) {
      return jsonResp({ status: "error", message: e.message || "Transcribe Error" }, 500);
    }
  }

  return null;
}
