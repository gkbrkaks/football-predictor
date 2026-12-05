-- Half-time score: settles first/second-half markets (İY sonucu, İY/MS, 2. yarı alt/üst, ...)
ALTER TABLE matches ADD COLUMN IF NOT EXISTS ht_home_score INT;
ALTER TABLE matches ADD COLUMN IF NOT EXISTS ht_away_score INT;
