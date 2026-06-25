CREATE TABLE IF NOT EXISTS demo_round_state (
    id            BIGINT PRIMARY KEY,
    phase         VARCHAR(20) NOT NULL DEFAULT 'BETTING',
    transition_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_matches_external_id ON matches(external_id);

ALTER TABLE predictions ADD COLUMN IF NOT EXISTS is_submitted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE predictions ADD COLUMN IF NOT EXISTS is_scored BOOLEAN NOT NULL DEFAULT FALSE;

INSERT INTO demo_round_state (id, phase, transition_at)
VALUES (1, 'BETTING', NULL)
ON CONFLICT (id) DO NOTHING;
