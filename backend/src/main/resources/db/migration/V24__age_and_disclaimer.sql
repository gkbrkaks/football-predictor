-- 18+ confirmation at sign-up and acceptance of the "no real money" info screen.
ALTER TABLE users ADD COLUMN IF NOT EXISTS age_confirmed_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS disclaimer_accepted_at TIMESTAMP WITH TIME ZONE;
