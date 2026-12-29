-- New XP rules (GamificationService): XP no longer follows ranking points, levels go from 1 to 100.
-- Recalculate every user's XP once from their history with the new rules:
--   coupon made: +10, at most 5 coupons a day (Europe/Istanbul)
--   correctly predicted match: +5
--   won coupon: 20 + 10 per match, at most 100
--   achievements: their xp_reward
-- level = least(100, 1 + floor(sqrt(xp / 10)))
WITH daily AS (
    SELECT user_id, LEAST(COUNT(*), 5) * 10 AS xp
    FROM coupons
    GROUP BY user_id, (created_at AT TIME ZONE 'Europe/Istanbul')::date
),
coupon_xp AS (
    SELECT user_id, SUM(xp) AS xp FROM daily GROUP BY user_id
),
correct_xp AS (
    SELECT c.user_id, COUNT(*) * 5 AS xp
    FROM coupon_selections s
    JOIN coupons c ON c.id = s.coupon_id
    WHERE s.scored
      AND (s.settlement IN ('WON', 'HALF_WON') OR (s.settlement IS NULL AND s.points > 0))
    GROUP BY c.user_id
),
won_xp AS (
    SELECT user_id, SUM(LEAST(100, 20 + 10 * selections_count)) AS xp
    FROM coupons
    WHERE status = 'SCORED' AND total_points > 0
    GROUP BY user_id
),
achievement_xp AS (
    SELECT ua.user_id, SUM(a.xp_reward) AS xp
    FROM user_achievements ua
    JOIN achievements a ON a.id = ua.achievement_id
    GROUP BY ua.user_id
),
total AS (
    SELECT u.id,
           (COALESCE(cx.xp, 0) + COALESCE(rx.xp, 0) + COALESCE(wx.xp, 0) + COALESCE(ax.xp, 0))::int AS xp
    FROM users u
    LEFT JOIN coupon_xp cx ON cx.user_id = u.id
    LEFT JOIN correct_xp rx ON rx.user_id = u.id
    LEFT JOIN won_xp wx ON wx.user_id = u.id
    LEFT JOIN achievement_xp ax ON ax.user_id = u.id
)
UPDATE users u
SET xp = t.xp,
    level = LEAST(100, 1 + FLOOR(SQRT(t.xp / 10.0))::int)
FROM total t
WHERE t.id = u.id;
