-- Credit wallets (per user per game context)
CREATE TABLE credit_wallets (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    league_id       BIGINT REFERENCES leagues(id) ON DELETE CASCADE,
    league_type     VARCHAR(20) NOT NULL,
    balance         INT NOT NULL DEFAULT 0 CHECK (balance >= 0),
    version         BIGINT NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_wallet_user_league_type UNIQUE (user_id, league_type)
        DEFERRABLE INITIALLY IMMEDIATE
);

-- Global wallets: league_id IS NULL; private/public wallets use league_id
CREATE UNIQUE INDEX uq_wallet_user_league ON credit_wallets(user_id, league_id)
    WHERE league_id IS NOT NULL;

CREATE INDEX idx_credit_wallets_user ON credit_wallets(user_id);
CREATE INDEX idx_credit_wallets_league ON credit_wallets(league_id);

-- Credit transactions (append-only ledger)
CREATE TABLE credit_transactions (
    id                  BIGSERIAL PRIMARY KEY,
    wallet_id           BIGINT NOT NULL REFERENCES credit_wallets(id) ON DELETE CASCADE,
    user_id             BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    league_id           BIGINT REFERENCES leagues(id) ON DELETE SET NULL,
    amount              INT NOT NULL,
    transaction_type      VARCHAR(30) NOT NULL,
    description         VARCHAR(500),
    idempotency_key     VARCHAR(80),
    balance_after       INT NOT NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_credit_tx_idempotency UNIQUE (idempotency_key)
);

CREATE INDEX idx_credit_tx_wallet ON credit_transactions(wallet_id);
CREATE INDEX idx_credit_tx_user ON credit_transactions(user_id, created_at DESC);

-- Idempotent bonus grants
CREATE TABLE credit_bonus_grants (
    id          BIGSERIAL PRIMARY KEY,
    wallet_id   BIGINT NOT NULL REFERENCES credit_wallets(id) ON DELETE CASCADE,
    bonus_type  VARCHAR(30) NOT NULL,
    period_key  VARCHAR(40) NOT NULL,
    amount      INT NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_bonus_grant UNIQUE (wallet_id, bonus_type, period_key)
);

CREATE INDEX idx_bonus_grants_period ON credit_bonus_grants(bonus_type, period_key);

-- Coupons
CREATE TABLE coupons (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    league_id       BIGINT REFERENCES leagues(id) ON DELETE SET NULL,
    context         VARCHAR(20) NOT NULL,
    stake_amount    INT NOT NULL CHECK (stake_amount >= 100),
    total_points    INT NOT NULL DEFAULT 0,
    status          VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED',
    selections_count INT NOT NULL DEFAULT 0,
    scored_count    INT NOT NULL DEFAULT 0,
    locked          BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_coupons_user ON coupons(user_id, created_at DESC);
CREATE INDEX idx_coupons_league ON coupons(league_id);
CREATE INDEX idx_coupons_context ON coupons(user_id, context);

-- Coupon selections
CREATE TABLE coupon_selections (
    id                      BIGSERIAL PRIMARY KEY,
    coupon_id               BIGINT NOT NULL REFERENCES coupons(id) ON DELETE CASCADE,
    match_id                BIGINT NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
    pick                    VARCHAR(1) NOT NULL,
    predicted_home_score    INT,
    predicted_away_score    INT,
    points                  INT NOT NULL DEFAULT 0,
    scored                  BOOLEAN NOT NULL DEFAULT FALSE,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_coupon_match UNIQUE (coupon_id, match_id)
);

CREATE INDEX idx_coupon_sel_match ON coupon_selections(match_id, scored);

-- Migrate existing user credits to global wallets
INSERT INTO credit_wallets (user_id, league_id, league_type, balance, created_at, updated_at)
SELECT u.id, NULL, 'GLOBAL', GREATEST(COALESCE(u.credits, 1000), 0), NOW(), NOW()
FROM users u
WHERE NOT EXISTS (
    SELECT 1 FROM credit_wallets w
    WHERE w.user_id = u.id AND w.league_type = 'GLOBAL' AND w.league_id IS NULL
);

-- Record initial credit transactions
INSERT INTO credit_transactions (wallet_id, user_id, league_id, amount, transaction_type, description, balance_after, created_at)
SELECT w.id, w.user_id, NULL, w.balance, 'INITIAL_CREDIT', 'Migration from legacy credits', w.balance, NOW()
FROM credit_wallets w
WHERE w.league_type = 'GLOBAL'
  AND NOT EXISTS (
      SELECT 1 FROM credit_transactions t
      WHERE t.wallet_id = w.id AND t.transaction_type = 'INITIAL_CREDIT'
  );

-- Wallets for existing private/public league members (one wallet per user per league type)
INSERT INTO credit_wallets (user_id, league_id, league_type, balance, created_at, updated_at)
SELECT DISTINCT ON (lm.user_id, l.league_type)
    lm.user_id,
    l.id,
    l.league_type,
    1000,
    NOW(),
    NOW()
FROM league_members lm
JOIN leagues l ON l.id = lm.league_id
WHERE l.league_type IN ('PRIVATE', 'PUBLIC')
  AND NOT EXISTS (
      SELECT 1 FROM credit_wallets w
      WHERE w.user_id = lm.user_id AND w.league_type = l.league_type
  )
ORDER BY lm.user_id, l.league_type, lm.joined_at DESC NULLS LAST, l.id;
