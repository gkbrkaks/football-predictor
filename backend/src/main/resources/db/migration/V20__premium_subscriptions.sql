-- Premium (auto-renewable subscriptions bought through the App Store / Google Play)
ALTER TABLE users ADD COLUMN IF NOT EXISTS store_account_token UUID;
CREATE UNIQUE INDEX IF NOT EXISTS uq_users_store_account_token ON users(store_account_token);

CREATE TABLE IF NOT EXISTS subscriptions (
    id                BIGSERIAL PRIMARY KEY,
    user_id           BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    platform          VARCHAR(10)  NOT NULL,               -- APPLE | GOOGLE
    store_id          VARCHAR(512) NOT NULL,               -- Apple originalTransactionId / Google purchaseToken
    product_id        VARCHAR(150) NOT NULL,
    status            VARCHAR(20)  NOT NULL,               -- ACTIVE, GRACE_PERIOD, BILLING_RETRY, PAUSED, PENDING, EXPIRED, REVOKED
    auto_renew        BOOLEAN      NOT NULL DEFAULT FALSE,
    started_at        TIMESTAMP WITH TIME ZONE,
    expires_at        TIMESTAMP WITH TIME ZONE,
    environment       VARCHAR(20),                         -- PRODUCTION | SANDBOX
    replaced_by_id    BIGINT REFERENCES subscriptions(id),
    last_verified_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_subscriptions_store UNIQUE (platform, store_id)
);
CREATE INDEX IF NOT EXISTS idx_subscriptions_user ON subscriptions(user_id, expires_at);
CREATE INDEX IF NOT EXISTS idx_subscriptions_status_expiry ON subscriptions(status, expires_at);

-- Every server-to-server notification from the stores (idempotency + audit)
CREATE TABLE IF NOT EXISTS store_notifications (
    id               BIGSERIAL PRIMARY KEY,
    platform         VARCHAR(10)  NOT NULL,
    notification_id  VARCHAR(200) NOT NULL,
    type             VARCHAR(80),
    store_id         VARCHAR(512),
    processed        BOOLEAN      NOT NULL DEFAULT FALSE,
    error            VARCHAR(500),
    received_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_store_notifications UNIQUE (platform, notification_id)
);
