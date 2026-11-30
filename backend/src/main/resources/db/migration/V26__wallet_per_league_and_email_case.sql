-- A user can be in several private/public leagues (premium): one wallet per league, not per league type.
-- The old (user_id, league_type) constraint made the second league fail with a duplicate key error.
-- Per-league uniqueness stays with uq_wallet_user_league (user_id, league_id).
ALTER TABLE credit_wallets DROP CONSTRAINT IF EXISTS uq_wallet_user_league_type;
CREATE UNIQUE INDEX IF NOT EXISTS uq_wallet_user_global ON credit_wallets(user_id) WHERE league_id IS NULL;

-- E-mails are stored lower-case from now on; existing ones too, unless that would clash with another account.
UPDATE users u SET email = lower(u.email)
WHERE u.email <> lower(u.email)
  AND NOT EXISTS (SELECT 1 FROM users o WHERE o.id <> u.id AND lower(o.email) = lower(u.email));
