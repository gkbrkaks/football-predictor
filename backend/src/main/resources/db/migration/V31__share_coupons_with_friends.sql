-- Premium players can see their friends' coupons; each player can hide theirs (default: shared).
ALTER TABLE users ADD COLUMN IF NOT EXISTS share_coupons BOOLEAN NOT NULL DEFAULT TRUE;
