-- Ensure global league exists after V4 schema changes
UPDATE leagues
SET league_type = 'GLOBAL',
    is_active   = TRUE,
    season_id   = COALESCE(season_id, (SELECT id FROM seasons WHERE is_active = TRUE LIMIT 1))
WHERE id = 1 OR name ILIKE '%global%';

INSERT INTO leagues (id, name, season, is_active, league_type, season_id, max_members)
SELECT 1, 'Global League', '2025/26', TRUE, 'GLOBAL',
       (SELECT id FROM seasons WHERE name = '2025/26' LIMIT 1), 999999
WHERE NOT EXISTS (
    SELECT 1 FROM leagues WHERE league_type = 'GLOBAL' AND is_active = TRUE
);
