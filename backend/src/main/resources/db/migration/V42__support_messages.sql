-- "Bize yazın" messages sent from the app; listed on the admin page and e-mailed to support.
CREATE TABLE IF NOT EXISTS support_messages (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category    VARCHAR(20)  NOT NULL,
    message     VARCHAR(2000) NOT NULL,
    app_version VARCHAR(20),
    platform    VARCHAR(10),
    language    VARCHAR(5),
    status      VARCHAR(10)  NOT NULL DEFAULT 'NEW',
    emailed     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_support_messages_created ON support_messages (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_support_messages_user ON support_messages (user_id, created_at);
