-- App builds that ignore a push without title/body set this when registering; only they get
-- badge-only pushes (older builds showed such a push as an empty in-app banner).
ALTER TABLE device_tokens ADD COLUMN IF NOT EXISTS silent_badge BOOLEAN NOT NULL DEFAULT FALSE;
