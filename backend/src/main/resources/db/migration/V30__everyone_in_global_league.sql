-- Every active player belongs to the global league and has an all-time score row there
-- (sign-up does this; accounts from before that, or created another way, are filled in here).
INSERT INTO league_members (league_id, user_id, role, joined_at)
SELECT g.id, u.id, 'MEMBER', COALESCE(u.created_at, now())
FROM users u
CROSS JOIN (SELECT id FROM leagues WHERE league_type = 'GLOBAL' AND is_active = TRUE ORDER BY id LIMIT 1) g
WHERE u.deleted_at IS NULL
  AND NOT EXISTS (SELECT 1 FROM league_members m WHERE m.league_id = g.id AND m.user_id = u.id);

INSERT INTO user_scores (user_id, league_id, period_type, period_key, total_points, updated_at)
SELECT u.id, g.id, 'ALL_TIME', '', 0, now()
FROM users u
CROSS JOIN (SELECT id FROM leagues WHERE league_type = 'GLOBAL' AND is_active = TRUE ORDER BY id LIMIT 1) g
WHERE u.deleted_at IS NULL
  AND NOT EXISTS (SELECT 1 FROM user_scores s WHERE s.user_id = u.id AND s.league_id = g.id
                  AND s.period_type = 'ALL_TIME' AND s.period_key = '');
