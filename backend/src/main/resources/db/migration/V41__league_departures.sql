-- Leaving a league and being removed by its owner.
-- LEFT: starts the free plan's join cooldown for that league type (the same league can be rejoined).
-- REMOVED: the user cannot join that league again.
CREATE TABLE IF NOT EXISTS league_departures (
    id          BIGSERIAL PRIMARY KEY,
    league_id   BIGINT      NOT NULL REFERENCES leagues(id) ON DELETE CASCADE,
    user_id     BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    league_type VARCHAR(20) NOT NULL,
    reason      VARCHAR(20) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_league_departures_user_type ON league_departures (user_id, league_type, created_at);
CREATE INDEX IF NOT EXISTS idx_league_departures_league_user ON league_departures (league_id, user_id);

-- A lapsed-premium user who leaves their active league: the other leagues of that type stay
-- read-only until the active-league change cooldown has passed.
ALTER TABLE active_league_changes ADD COLUMN IF NOT EXISTS vacated BOOLEAN NOT NULL DEFAULT FALSE;
