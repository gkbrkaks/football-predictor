-- =============================================================================
-- V4: Seasons, custom leagues, gamification, social, notifications
-- =============================================================================

-- Seasons
CREATE TABLE IF NOT EXISTS seasons (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(50)  NOT NULL UNIQUE,
    start_date  DATE         NOT NULL,
    end_date    DATE         NOT NULL,
    is_active   BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

INSERT INTO seasons (name, start_date, end_date, is_active)
VALUES ('2025/26', '2025-08-01', '2026-05-31', TRUE)
ON CONFLICT (name) DO NOTHING;

-- League extensions (GLOBAL / PUBLIC / PRIVATE)
ALTER TABLE leagues ADD COLUMN IF NOT EXISTS owner_id     BIGINT REFERENCES users(id);
ALTER TABLE leagues ADD COLUMN IF NOT EXISTS league_type  VARCHAR(20) NOT NULL DEFAULT 'GLOBAL';
ALTER TABLE leagues ADD COLUMN IF NOT EXISTS invite_code  VARCHAR(20) UNIQUE;
ALTER TABLE leagues ADD COLUMN IF NOT EXISTS description  VARCHAR(500);
ALTER TABLE leagues ADD COLUMN IF NOT EXISTS season_id    BIGINT REFERENCES seasons(id);
ALTER TABLE leagues ADD COLUMN IF NOT EXISTS max_members  INT NOT NULL DEFAULT 50;

UPDATE leagues
SET league_type = 'GLOBAL',
    season_id   = (SELECT id FROM seasons WHERE name = '2025/26' LIMIT 1)
WHERE league_type = 'GLOBAL' AND season_id IS NULL;

-- League membership (many-to-many)
CREATE TABLE IF NOT EXISTS league_members (
    id         BIGSERIAL PRIMARY KEY,
    league_id  BIGINT      NOT NULL REFERENCES leagues(id) ON DELETE CASCADE,
    user_id    BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role       VARCHAR(20) NOT NULL DEFAULT 'MEMBER',
    joined_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (league_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_league_members_user ON league_members(user_id);

-- Backfill global league members from existing users
INSERT INTO league_members (league_id, user_id, role)
SELECT u.league_id, u.id, 'MEMBER'
FROM users u
ON CONFLICT (league_id, user_id) DO NOTHING;

-- User gamification fields
ALTER TABLE users ADD COLUMN IF NOT EXISTS xp         INT NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN IF NOT EXISTS level      INT NOT NULL DEFAULT 1;
ALTER TABLE users ADD COLUMN IF NOT EXISTS avatar_url VARCHAR(500);

-- Match season / week (for weekly bonus)
ALTER TABLE matches ADD COLUMN IF NOT EXISTS season_id  BIGINT REFERENCES seasons(id);
ALTER TABLE matches ADD COLUMN IF NOT EXISTS match_week   INT;

UPDATE matches
SET season_id = (SELECT id FROM seasons WHERE is_active = TRUE LIMIT 1)
WHERE season_id IS NULL;

-- Exact score predictions
ALTER TABLE predictions ADD COLUMN IF NOT EXISTS predicted_home_score INT;
ALTER TABLE predictions ADD COLUMN IF NOT EXISTS predicted_away_score INT;

-- User statistics
CREATE TABLE IF NOT EXISTS user_stats (
    user_id                  BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    total_predictions        INT NOT NULL DEFAULT 0,
    correct_predictions      INT NOT NULL DEFAULT 0,
    exact_score_predictions  INT NOT NULL DEFAULT 0,
    total_points_earned      INT NOT NULL DEFAULT 0,
    current_streak           INT NOT NULL DEFAULT 0,
    best_streak              INT NOT NULL DEFAULT 0,
    weekly_bonuses           INT NOT NULL DEFAULT 0,
    updated_at               TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO user_stats (user_id)
SELECT u.id FROM users u
ON CONFLICT (user_id) DO NOTHING;

-- User scores: support league + period rankings
ALTER TABLE user_scores DROP CONSTRAINT IF EXISTS user_scores_user_id_key;
ALTER TABLE user_scores ADD COLUMN IF NOT EXISTS period_type VARCHAR(20) NOT NULL DEFAULT 'ALL_TIME';
ALTER TABLE user_scores ADD COLUMN IF NOT EXISTS period_key   VARCHAR(20) NOT NULL DEFAULT '';

CREATE UNIQUE INDEX IF NOT EXISTS uq_user_scores_scope
    ON user_scores (user_id, league_id, period_type, period_key);

CREATE INDEX IF NOT EXISTS idx_user_scores_league_period
    ON user_scores (league_id, period_type, period_key, total_points DESC);

-- Achievement catalog
CREATE TABLE IF NOT EXISTS achievements (
    id           BIGSERIAL PRIMARY KEY,
    code         VARCHAR(50)  NOT NULL UNIQUE,
    name         VARCHAR(100) NOT NULL,
    description  VARCHAR(500) NOT NULL,
    category     VARCHAR(30)  NOT NULL,
    xp_reward    INT          NOT NULL DEFAULT 0,
    threshold    INT          NOT NULL DEFAULT 1,
    icon         VARCHAR(50),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS user_achievements (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    achievement_id  BIGINT      NOT NULL REFERENCES achievements(id) ON DELETE CASCADE,
    earned_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, achievement_id)
);

-- Badge catalog
CREATE TABLE IF NOT EXISTS badges (
    id           BIGSERIAL PRIMARY KEY,
    code         VARCHAR(50)  NOT NULL UNIQUE,
    name         VARCHAR(100) NOT NULL,
    description  VARCHAR(500) NOT NULL,
    tier         VARCHAR(20)  NOT NULL DEFAULT 'BRONZE',
    icon         VARCHAR(50),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS user_badges (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    badge_id   BIGINT      NOT NULL REFERENCES badges(id) ON DELETE CASCADE,
    earned_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, badge_id)
);

-- Friendships
CREATE TABLE IF NOT EXISTS friendships (
    id            BIGSERIAL PRIMARY KEY,
    requester_id  BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    addressee_id  BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status        VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (requester_id, addressee_id),
    CHECK (requester_id <> addressee_id)
);

CREATE INDEX IF NOT EXISTS idx_friendships_addressee ON friendships(addressee_id, status);

-- Notifications
CREATE TABLE IF NOT EXISTS notifications (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type       VARCHAR(30)  NOT NULL,
    title      VARCHAR(200) NOT NULL,
    body       VARCHAR(1000),
    data_json  TEXT,
    is_read    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_notifications_user_unread ON notifications(user_id, is_read, created_at DESC);

-- Season rewards
CREATE TABLE IF NOT EXISTS season_rewards (
    id           BIGSERIAL PRIMARY KEY,
    season_id    BIGINT       NOT NULL REFERENCES seasons(id) ON DELETE CASCADE,
    rank_from    INT          NOT NULL,
    rank_to      INT          NOT NULL,
    reward_type  VARCHAR(30)  NOT NULL,
    title        VARCHAR(100) NOT NULL,
    description  VARCHAR(500),
    badge_id     BIGINT REFERENCES badges(id),
    xp_amount    INT          NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Weekly perfect-prediction bonus tracking
CREATE TABLE IF NOT EXISTS weekly_bonus_claims (
    id            BIGSERIAL PRIMARY KEY,
    user_id       BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    season_id     BIGINT      NOT NULL REFERENCES seasons(id) ON DELETE CASCADE,
    match_week    INT         NOT NULL,
    bonus_points  INT         NOT NULL DEFAULT 5,
    claimed_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, season_id, match_week)
);

-- Seed achievements
INSERT INTO achievements (code, name, description, category, xp_reward, threshold, icon) VALUES
    ('FIRST_PREDICTION',   'İlk Tahmin',        'İlk maç tahminini yaptın',           'PREDICTIONS', 10,  1,  'target'),
    ('TEN_CORRECT',        'Onluk Seri',        '10 doğru sonuç tahmini',             'PREDICTIONS', 50,  10, 'check'),
    ('EXACT_SCORE_MASTER', 'Skor Ustası',       '5 tam skor tahmini',                 'PREDICTIONS', 100, 5,  'star'),
    ('WEEKLY_PERFECT',     'Haftalık Kahin',    'Bir haftadaki tüm maçları tahmin et','PREDICTIONS', 75,  1,  'calendar'),
    ('STREAK_FIVE',        'Beşli Seri',        '5 maç üst üste doğru tahmin',        'STREAKS',     60,  5,  'flame'),
    ('LEAGUE_FOUNDER',     'Lig Kurucusu',      'İlk ligini oluşturdun',              'LEAGUE',      30,  1,  'shield'),
    ('SOCIAL_BUTTERFLY',   'Sosyal Kelebek',    '5 arkadaş edindin',                  'SOCIAL',      40,  5,  'users')
ON CONFLICT (code) DO NOTHING;

-- Seed badges
INSERT INTO badges (code, name, description, tier, icon) VALUES
    ('ROOKIE',       'Çaylak',         'İlk sezona katıldın',           'BRONZE',   'medal'),
    ('PREDICTOR',    'Tahminci',       '50 tahmin yaptın',              'SILVER',   'medal'),
    ('ORACLE',       'Kahin',          '100 doğru tahmin',              'GOLD',     'medal'),
    ('CHAMPION',     'Şampiyon',       'Sezon sonu top 3',              'PLATINUM', 'trophy'),
    ('STREAK_KING',  'Seri Kralı',     '10 maçlık kazanma serisi',      'GOLD',     'flame')
ON CONFLICT (code) DO NOTHING;
