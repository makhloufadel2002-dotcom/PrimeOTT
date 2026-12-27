-- Migration 006: Per-channel Preferred Server (First Choice) for Live TV
ALTER TABLE live_channels ADD COLUMN preferred_server TEXT NOT NULL DEFAULT '';
