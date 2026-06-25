INSERT INTO leagues (id, name, season, is_active)
VALUES (1, 'Global League', '2025/26', TRUE)
ON CONFLICT DO NOTHING;

INSERT INTO matches (external_id, home_team, away_team, kickoff_at, status)
VALUES
    ('mock-001', 'Galatasaray', 'Fenerbahçe', NOW() + INTERVAL '2 days', 'SCHEDULED'),
    ('mock-002', 'Beşiktaş', 'Trabzonspor', NOW() + INTERVAL '3 days', 'SCHEDULED'),
    ('mock-003', 'Real Madrid', 'Barcelona', NOW() + INTERVAL '5 days', 'SCHEDULED'),
    ('mock-004', 'Manchester City', 'Liverpool', NOW() - INTERVAL '1 day', 'FINISHED')
ON CONFLICT DO NOTHING;

UPDATE matches
SET home_score = 2, away_score = 1, result = 'H'
WHERE external_id = 'mock-004' AND result IS NULL;

INSERT INTO demo_round_state (id, phase, transition_at)
VALUES (1, 'BETTING', NULL)
ON CONFLICT (id) DO NOTHING;
