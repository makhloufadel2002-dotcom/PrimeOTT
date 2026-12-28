-- Migration 009: REYZO TV v4.0.0 Mega Features (Zero-KV D1 Schema)
-- 1) Rich Presence ("Now Watching"), Top 3 Picks, Cinephile Stats, Referrals & Prediction Points on users
-- 2) Referral tracking on site_downloads
-- 3) Cloud Continue Watching Sync (watch_progress)
-- 4) Match Predictions & Weekly Leaderboard (match_predictions)
-- 5) Smart Community Subtitles Cache (subtitle_prefs_cache)
-- 6) Anti-abuse referral deduplication (referral_events)

ALTER TABLE users ADD COLUMN now_watching_json TEXT NOT NULL DEFAULT '';
ALTER TABLE users ADD COLUMN top_picks_json TEXT NOT NULL DEFAULT '[]';
ALTER TABLE users ADD COLUMN cine_stats_json TEXT NOT NULL DEFAULT '{}';
ALTER TABLE users ADD COLUMN invited_by TEXT NOT NULL DEFAULT '';
ALTER TABLE users ADD COLUMN referral_count INTEGER NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN prediction_points INTEGER NOT NULL DEFAULT 0;

ALTER TABLE site_downloads ADD COLUMN ref_code TEXT NOT NULL DEFAULT '';
CREATE INDEX IF NOT EXISTS idx_site_dl_ref ON site_downloads(ref_code);

CREATE TABLE IF NOT EXISTS watch_progress (
  user_key TEXT NOT NULL,
  item_id TEXT NOT NULL,
  media_type TEXT NOT NULL DEFAULT 'movie',
  title TEXT NOT NULL DEFAULT '',
  poster_url TEXT NOT NULL DEFAULT '',
  season INTEGER NOT NULL DEFAULT 0,
  episode INTEGER NOT NULL DEFAULT 0,
  position_ms INTEGER NOT NULL DEFAULT 0,
  duration_ms INTEGER NOT NULL DEFAULT 0,
  updated_at INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY (user_key, item_id)
);
CREATE INDEX IF NOT EXISTS idx_watch_progress_user_time ON watch_progress(user_key, updated_at DESC);

CREATE TABLE IF NOT EXISTS match_predictions (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  match_id TEXT NOT NULL,
  match_label TEXT NOT NULL DEFAULT '',
  home_team TEXT NOT NULL DEFAULT '',
  away_team TEXT NOT NULL DEFAULT '',
  user_key TEXT NOT NULL,
  pred_home INTEGER NOT NULL DEFAULT 0,
  pred_away INTEGER NOT NULL DEFAULT 0,
  actual_home INTEGER,
  actual_away INTEGER,
  status TEXT NOT NULL DEFAULT 'PENDING',
  points_awarded INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL DEFAULT 0,
  updated_at INTEGER NOT NULL DEFAULT 0,
  UNIQUE(match_id, user_key)
);
CREATE INDEX IF NOT EXISTS idx_match_pred_match ON match_predictions(match_id);
CREATE INDEX IF NOT EXISTS idx_match_pred_user ON match_predictions(user_key, updated_at DESC);

CREATE TABLE IF NOT EXISTS subtitle_prefs_cache (
  media_key TEXT NOT NULL,
  lang TEXT NOT NULL,
  sub_url TEXT NOT NULL DEFAULT '',
  label TEXT NOT NULL DEFAULT '',
  offset_ms INTEGER NOT NULL DEFAULT 0,
  votes INTEGER NOT NULL DEFAULT 1,
  updated_at INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY (media_key, lang)
);

CREATE TABLE IF NOT EXISTS referral_events (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  referrer_key TEXT NOT NULL,
  ip_hash TEXT NOT NULL DEFAULT '',
  event_type TEXT NOT NULL DEFAULT 'download',
  target_user_key TEXT NOT NULL DEFAULT '',
  created_at INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_ref_events_referrer ON referral_events(referrer_key, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ref_events_dedupe ON referral_events(referrer_key, ip_hash, event_type);
