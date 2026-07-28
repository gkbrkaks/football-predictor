ALTER TABLE matches
    ADD COLUMN IF NOT EXISTS ml_odds_json TEXT;
