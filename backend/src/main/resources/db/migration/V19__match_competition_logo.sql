ALTER TABLE matches
    ADD COLUMN IF NOT EXISTS competition_logo VARCHAR(255),
    ADD COLUMN IF NOT EXISTS competition_flag VARCHAR(255);
