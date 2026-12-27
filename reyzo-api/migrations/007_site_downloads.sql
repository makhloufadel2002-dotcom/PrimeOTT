-- Migration 007: Live Download Tracking for Official Reyzo TV Download Site (reyzo-tv.pages.dev)
CREATE TABLE IF NOT EXISTS site_downloads (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  version TEXT NOT NULL DEFAULT '',
  device_type TEXT NOT NULL DEFAULT 'Android',
  country TEXT NOT NULL DEFAULT '',
  city TEXT NOT NULL DEFAULT '',
  lang TEXT NOT NULL DEFAULT 'ar',
  ip_hash TEXT NOT NULL DEFAULT '',
  created_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_site_downloads_created ON site_downloads(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_site_downloads_ip_time ON site_downloads(ip_hash, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_site_downloads_country ON site_downloads(country);
