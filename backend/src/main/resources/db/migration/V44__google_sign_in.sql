-- How the account was created (EMAIL or GOOGLE), the Google account id, and when the username was last changed.
ALTER TABLE users ADD COLUMN auth_provider VARCHAR(16) NOT NULL DEFAULT 'EMAIL';
ALTER TABLE users ADD COLUMN google_sub VARCHAR(64);
ALTER TABLE users ADD COLUMN username_changed_at TIMESTAMPTZ;
CREATE UNIQUE INDEX ux_users_google_sub ON users (google_sub) WHERE google_sub IS NOT NULL;
