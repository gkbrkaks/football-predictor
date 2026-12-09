-- When each user last used the app (any signed-in request, written at most every few minutes) and from where.
ALTER TABLE users ADD COLUMN IF NOT EXISTS last_seen_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS last_platform VARCHAR(10);
CREATE INDEX IF NOT EXISTS idx_users_last_seen ON users (last_seen_at DESC);
