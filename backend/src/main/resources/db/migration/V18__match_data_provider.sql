-- Namespace matches by the provider that created them, so ids of a previous provider
-- (e.g. Odds-API.io events) are never looked up in API-Football.
ALTER TABLE matches ADD COLUMN IF NOT EXISTS data_provider VARCHAR(30);

UPDATE matches
SET data_provider = CASE WHEN competition_external_id IS NOT NULL THEN 'api-football' ELSE 'legacy' END
WHERE data_provider IS NULL;

DROP INDEX IF EXISTS uq_matches_external_id;
CREATE UNIQUE INDEX IF NOT EXISTS uq_matches_provider_external_id ON matches(data_provider, external_id);
CREATE INDEX IF NOT EXISTS idx_matches_provider_status_kickoff ON matches(data_provider, status, kickoff_at);
