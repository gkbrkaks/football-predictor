-- Two-step login for the admin page: one authenticator secret per admin e-mail, and a log of admin sign-ins.
CREATE TABLE IF NOT EXISTS admin_totp (
    email        VARCHAR(255) PRIMARY KEY,
    secret       VARCHAR(64)  NOT NULL,
    confirmed_at TIMESTAMP WITH TIME ZONE,
    last_step    BIGINT       NOT NULL DEFAULT 0,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS admin_access_log (
    id         BIGSERIAL PRIMARY KEY,
    email      VARCHAR(255) NOT NULL,
    event      VARCHAR(20)  NOT NULL,   -- SETUP, LOGIN, BAD_CODE, LOCKED
    ip         VARCHAR(64),
    user_agent VARCHAR(300),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_admin_access_log_time ON admin_access_log (created_at DESC);
