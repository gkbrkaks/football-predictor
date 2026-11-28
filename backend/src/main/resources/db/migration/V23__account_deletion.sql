-- Deleted accounts: personal data is removed, the row stays anonymised so past rankings keep working.
ALTER TABLE users ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP WITH TIME ZONE;
