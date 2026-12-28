-- Migration 008: User Verification Badges (Telegram / Instagram style controlled from Admin Panel)
-- Supports 3 badge styles: 'blue' (official verified), 'gold' (VIP), 'staff' (REYZO team)

ALTER TABLE users ADD COLUMN is_verified INTEGER NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN verified_badge TEXT NOT NULL DEFAULT 'blue';
ALTER TABLE users ADD COLUMN verified_at INTEGER NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_users_verified ON users(is_verified);
