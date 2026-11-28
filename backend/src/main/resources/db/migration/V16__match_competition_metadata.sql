ALTER TABLE matches
    ADD COLUMN IF NOT EXISTS competition_external_id VARCHAR(50),
    ADD COLUMN IF NOT EXISTS competition_name VARCHAR(100),
    ADD COLUMN IF NOT EXISTS competition_country VARCHAR(100),
    ADD COLUMN IF NOT EXISTS competition_season INT,
    ADD COLUMN IF NOT EXISTS home_logo VARCHAR(255),
    ADD COLUMN IF NOT EXISTS away_logo VARCHAR(255);
