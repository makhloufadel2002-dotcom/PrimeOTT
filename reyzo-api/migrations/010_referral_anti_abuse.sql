-- REYZO TV v4.0.1: Referral Anti-Abuse (Real Account Signups Only) + Temporary Blue Verified Badge Expiry
ALTER TABLE users ADD COLUMN verified_expires_at INTEGER DEFAULT 0;
ALTER TABLE referral_events ADD COLUMN device_id TEXT DEFAULT '';

CREATE INDEX IF NOT EXISTS idx_ref_events_device ON referral_events(device_id, event_type);
CREATE INDEX IF NOT EXISTS idx_ref_events_target ON referral_events(target_user_key, event_type);

-- Recalculate referral_count strictly from real registered signups (eliminating old download-click points!)
UPDATE users
SET referral_count = (
  SELECT COUNT(*)
  FROM referral_events re
  WHERE re.referrer_key = LOWER(users.username)
    AND re.event_type = 'signup'
);
