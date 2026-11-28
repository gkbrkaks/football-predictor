-- When premium ends, leagues above the free limit become read-only.
-- The oldest membership stays active unless the user picked another one (at most every 7 days).
ALTER TABLE league_members ADD COLUMN IF NOT EXISTS preferred_active BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE IF NOT EXISTS active_league_changes (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    league_type VARCHAR(20) NOT NULL,
    changed_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_active_league_changes UNIQUE (user_id, league_type)
);
