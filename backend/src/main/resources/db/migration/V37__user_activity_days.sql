-- One row per user per (Turkey) day the app was used; drives the retention table on the admin page.
CREATE TABLE IF NOT EXISTS user_activity_days (
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    day     DATE   NOT NULL,
    PRIMARY KEY (user_id, day)
);
CREATE INDEX IF NOT EXISTS idx_user_activity_day ON user_activity_days (day);

-- Seed the history we already have: sign-up days and days with a coupon.
INSERT INTO user_activity_days (user_id, day)
SELECT id, (created_at AT TIME ZONE 'Europe/Istanbul')::date FROM users
ON CONFLICT DO NOTHING;
INSERT INTO user_activity_days (user_id, day)
SELECT DISTINCT user_id, (created_at AT TIME ZONE 'Europe/Istanbul')::date FROM coupons
ON CONFLICT DO NOTHING;
