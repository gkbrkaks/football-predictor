CREATE TABLE IF NOT EXISTS match_odds (
    id              BIGSERIAL PRIMARY KEY,
    match_id        BIGINT       NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
    selection_key   VARCHAR(200) NOT NULL,
    bookmaker       VARCHAR(100) NOT NULL,
    market_name     VARCHAR(100) NOT NULL,
    market_type     VARCHAR(30)  NOT NULL,
    outcome         VARCHAR(50)  NOT NULL,
    line_value      VARCHAR(50),
    label           VARCHAR(300),
    pick            VARCHAR(1),
    odds            NUMERIC(12, 4) NOT NULL,
    previous_odds   NUMERIC(12, 4),
    sort_order      INT          NOT NULL DEFAULT 0,
    fetched_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_match_odds_selection UNIQUE (match_id, selection_key)
);

CREATE INDEX IF NOT EXISTS idx_match_odds_match ON match_odds(match_id);

CREATE TABLE IF NOT EXISTS shedlock (
    name       VARCHAR(64)  NOT NULL PRIMARY KEY,
    lock_until TIMESTAMP    NOT NULL,
    locked_at  TIMESTAMP    NOT NULL,
    locked_by  VARCHAR(255) NOT NULL
);
