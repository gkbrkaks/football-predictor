-- When the user accepted the Terms of Use and Privacy Policy at sign-up.
-- Null for accounts created before the sign-up screen asked for it.
ALTER TABLE users ADD COLUMN IF NOT EXISTS terms_accepted_at TIMESTAMP WITH TIME ZONE;
