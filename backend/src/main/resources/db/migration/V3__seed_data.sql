INSERT INTO leagues (id, name, season, is_active)
VALUES (1, 'Global League', '2025/26', TRUE)
ON CONFLICT (id) DO NOTHING;

INSERT INTO matches (external_id, home_team, away_team, kickoff_at, status)
SELECT v.external_id, v.home_team, v.away_team, v.kickoff_at, v.status
FROM (VALUES
    ('mock-001', 'Galatasaray', 'Fenerbahçe', NOW() + INTERVAL '2 days', 'SCHEDULED'),
    ('mock-002', 'Beşiktaş', 'Trabzonspor', NOW() + INTERVAL '3 days', 'SCHEDULED'),
    ('mock-003', 'Real Madrid', 'Barcelona', NOW() + INTERVAL '5 days', 'SCHEDULED'),
    ('mock-004', 'Manchester City', 'Liverpool', NOW() - INTERVAL '1 day', 'FINISHED')
) AS v(external_id, home_team, away_team, kickoff_at, status)
WHERE NOT EXISTS (
    SELECT 1 FROM matches m WHERE m.external_id = v.external_id
);

UPDATE matches
SET home_score = 2, away_score = 1, result = 'H'
WHERE external_id = 'mock-004' AND result IS NULL;
