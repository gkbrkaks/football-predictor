CREATE TABLE IF NOT EXISTS leagues (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    season      VARCHAR(20)  NOT NULL,
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS users (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    league_id     BIGINT       NOT NULL REFERENCES leagues(id),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS matches (
    id              BIGSERIAL PRIMARY KEY,
    external_id     VARCHAR(100),
    home_team       VARCHAR(100) NOT NULL,
    away_team       VARCHAR(100) NOT NULL,
    kickoff_at      TIMESTAMPTZ  NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'SCHEDULED',
    home_score      INT,
    away_score      INT,
    result          VARCHAR(1),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS predictions (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES users(id),
    match_id    BIGINT      NOT NULL REFERENCES matches(id),
    pick        VARCHAR(1)  NOT NULL,
    points      INT         NOT NULL DEFAULT 0,
    is_locked   BOOLEAN     NOT NULL DEFAULT FALSE,
    is_submitted BOOLEAN    NOT NULL DEFAULT FALSE,
    is_scored   BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, match_id)
);

CREATE TABLE IF NOT EXISTS user_scores (
    id           BIGSERIAL PRIMARY KEY,
    user_id      BIGINT      NOT NULL UNIQUE REFERENCES users(id),
    league_id    BIGINT      NOT NULL REFERENCES leagues(id),
    total_points INT         NOT NULL DEFAULT 0,
    rank         INT,
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS demo_round_state (
    id            BIGINT PRIMARY KEY,
    phase         VARCHAR(20) NOT NULL DEFAULT 'BETTING',
    transition_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_matches_status_kickoff ON matches(status, kickoff_at);
CREATE INDEX IF NOT EXISTS idx_predictions_user ON predictions(user_id);
CREATE INDEX IF NOT EXISTS idx_user_scores_league_points ON user_scores(league_id, total_points DESC);
