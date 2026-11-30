-- Firebase Cloud Messaging registration tokens (one row per app install).
CREATE TABLE IF NOT EXISTS device_tokens (
    id            BIGSERIAL PRIMARY KEY,
    user_id       BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token         VARCHAR(512) NOT NULL,
    platform      VARCHAR(10)  NOT NULL,              -- IOS | ANDROID
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    last_seen_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_device_tokens_token UNIQUE (token)
);
CREATE INDEX IF NOT EXISTS idx_device_tokens_user ON device_tokens(user_id);

-- Push preferences per category (the in-app notification list is always filled).
ALTER TABLE users ADD COLUMN IF NOT EXISTS push_coupons BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS push_credits BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS push_friends BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS push_leagues BOOLEAN NOT NULL DEFAULT TRUE;
