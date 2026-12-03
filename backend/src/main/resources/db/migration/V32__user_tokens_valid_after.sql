-- Sessions (JWTs) issued before this moment are rejected: set when the password is reset
ALTER TABLE users ADD COLUMN IF NOT EXISTS tokens_valid_after TIMESTAMP WITH TIME ZONE;
