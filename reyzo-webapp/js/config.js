/**
 * REYZO TV WEB — Configuration & VOD Server Matrix (1:1 Android Parity)
 */
export const CONFIG = {
  API_BASE: "https://reyzo-api.reyzo-app.workers.dev",
  WS_BASE: "wss://reyzo-api.reyzo-app.workers.dev",
  TMDB_BASE: "https://api.themoviedb.org/3",
  TMDB_KEY: "8265bd1679663a7ea12ac168da84d2e8",
  TMDB_IMG_POSTER: "https://image.tmdb.org/t/p/w500",
  TMDB_IMG_BACKDROP: "https://image.tmdb.org/t/p/w1280",
  TMDB_IMG_STILL: "https://image.tmdb.org/t/p/w300",
  GOOGLE_WEB_CLIENT_ID: "876632196532-ihkfd36aer78ob1rk89t6ar0bpdqr90d.apps.googleusercontent.com",
  TELEGRAM_FALLBACK: "https://t.me/reyzo_official",
  ANDROID_DOWNLOAD_SITE: "https://reyzo-tv.pages.dev",
  APP_VERSION: "4.0.1 Web"
};

/**
 * Exact 8 VOD Streaming Servers from PrimeVodExtractor.kt
 * Ordered for Web compatibility with strict anti-popup sandbox protection
 */
export function buildVodServers(tmdbId, isSeries = false, season = 1, episode = 1, imdbId = "") {
  const cleanId = String(tmdbId || "").replace(/^tmdb_(movie|tv)_/, "").replace(/^tmdb_/, "").trim();
  const targetId = imdbId && imdbId.startsWith("tt") ? imdbId : cleanId;
  return [
    {
      name: "REYZO Ultra",
      url: isSeries
        ? `https://vidlink.pro/tv/${cleanId}/${season}/${episode}?primaryColor=E50914&autoplay=true`
        : `https://vidlink.pro/movie/${cleanId}?primaryColor=E50914&autoplay=true`
    },
    {
      name: "REYZO Multi",
      url: isSeries
        ? `https://vidfast.pro/tv/${targetId}/${season}/${episode}?autoPlay=true&theme=E50914&sub=ar`
        : `https://vidfast.pro/movie/${targetId}?autoPlay=true&theme=E50914&sub=ar`
    },
    {
      name: "REYZO Original",
      url: isSeries
        ? `https://vixsrc.to/tv/${cleanId}/${season}/${episode}?primaryColor=E50914`
        : `https://vixsrc.to/movie/${cleanId}?primaryColor=E50914`
    },
    {
      name: "REYZO HD",
      url: isSeries
        ? `https://vidsrc.cc/v2/embed/tv/${cleanId}/${season}/${episode}?autoPlay=true`
        : `https://vidsrc.cc/v2/embed/movie/${cleanId}?autoPlay=true`
    },
    {
      name: "REYZO Plus",
      url: isSeries
        ? `https://player.autoembed.cc/embed/tv/${cleanId}/${season}/${episode}?autoplay=true`
        : `https://player.autoembed.cc/embed/movie/${cleanId}?autoplay=true`
    },
    {
      name: "REYZO Global",
      url: isSeries
        ? `https://embed.su/embed/tv/${cleanId}/${season}/${episode}`
        : `https://embed.su/embed/movie/${cleanId}`
    },
    {
      name: "REYZO Classic",
      url: isSeries
        ? (imdbId ? `https://multiembed.mov/directstream.php?video_id=${imdbId}&s=${season}&e=${episode}` : `https://multiembed.mov/directstream.php?video_id=${cleanId}&tmdb=1&s=${season}&e=${episode}`)
        : (imdbId ? `https://multiembed.mov/directstream.php?video_id=${imdbId}` : `https://multiembed.mov/directstream.php?video_id=${cleanId}&tmdb=1`)
    },
    {
      name: "REYZO Prime",
      url: isSeries
        ? `https://player.videasy.net/tv/${cleanId}/${season}/${episode}?color=E50914&overlay=true`
        : `https://player.videasy.net/movie/${cleanId}?color=E50914&overlay=true`
    }
  ];
}

export const STREAMING_PLATFORMS = [
  { id: "netflix", name: "Netflix", color: "#E50914", providerId: 8 },
  { id: "prime", name: "Prime Video", color: "#00A8E1", providerId: 9 },
  { id: "disney", name: "Disney+", color: "#113CCF", providerId: 337 },
  { id: "apple", name: "Apple TV+", color: "#E2E8F0", providerId: 350 },
  { id: "max", name: "Max", color: "#3B82F6", providerId: 1899 },
  { id: "hulu", name: "Hulu", color: "#1CE783", providerId: 15 },
  { id: "arabic", name: "عربي • Arabic", color: "#F59E0B", originalLang: "ar" }
];

export function proxyStreamUrl(rawUrl, referer = "") {
  if (!rawUrl) return "";
  const qs = new URLSearchParams({ url: rawUrl });
  if (referer) qs.set("referer", referer);
  return `${CONFIG.API_BASE}/api/v2/stream-proxy?${qs.toString()}`;
}

export function getWebDeviceId() {
  let id = localStorage.getItem("reyzo_web_device_id");
  if (!id) {
    id = "web_" + Math.random().toString(36).slice(2, 10) + Date.now().toString(36);
    localStorage.setItem("reyzo_web_device_id", id);
  }
  return id;
}
