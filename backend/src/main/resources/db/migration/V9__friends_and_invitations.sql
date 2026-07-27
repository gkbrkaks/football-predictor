-- User profile & social
ALTER TABLE users ADD COLUMN IF NOT EXISTS public_user_code VARCHAR(20);
ALTER TABLE users ADD COLUMN IF NOT EXISTS display_name VARCHAR(100);
ALTER TABLE users ADD COLUMN IF NOT EXISTS searchable_by_code BOOLEAN NOT NULL DEFAULT TRUE;

UPDATE users
SET public_user_code = 'GP-' || LPAD(id::text, 6, '0')
WHERE public_user_code IS NULL;

UPDATE users SET display_name = username WHERE display_name IS NULL;

ALTER TABLE users ALTER COLUMN public_user_code SET NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_users_public_code ON users(public_user_code);

-- Friend requests
CREATE TABLE IF NOT EXISTS friend_requests (
    id              BIGSERIAL PRIMARY KEY,
    sender_id       BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    receiver_id     BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    responded_at    TIMESTAMPTZ,
    cancelled_at    TIMESTAMPTZ,
    CHECK (sender_id <> receiver_id)
);

CREATE INDEX IF NOT EXISTS idx_friend_req_receiver_status ON friend_requests(receiver_id, status);
CREATE INDEX IF NOT EXISTS idx_friend_req_sender_status ON friend_requests(sender_id, status);
CREATE UNIQUE INDEX IF NOT EXISTS uq_friend_req_pending_pair
    ON friend_requests(LEAST(sender_id, receiver_id), GREATEST(sender_id, receiver_id))
    WHERE status = 'PENDING';

-- Accepted friendships (canonical pair)
CREATE TABLE IF NOT EXISTS friend_links (
    id              BIGSERIAL PRIMARY KEY,
    user_low_id     BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_high_id    BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (user_low_id < user_high_id),
    UNIQUE (user_low_id, user_high_id)
);

CREATE INDEX IF NOT EXISTS idx_friend_links_low ON friend_links(user_low_id);
CREATE INDEX IF NOT EXISTS idx_friend_links_high ON friend_links(user_high_id);

INSERT INTO friend_links (user_low_id, user_high_id, created_at)
SELECT LEAST(requester_id, addressee_id), GREATEST(requester_id, addressee_id), created_at
FROM friendships
WHERE status = 'ACCEPTED'
ON CONFLICT DO NOTHING;

INSERT INTO friend_requests (sender_id, receiver_id, status, created_at, responded_at)
SELECT requester_id, addressee_id,
       CASE WHEN status = 'PENDING' THEN 'PENDING' WHEN status = 'ACCEPTED' THEN 'ACCEPTED' ELSE 'REJECTED' END,
       created_at,
       CASE WHEN status <> 'PENDING' THEN updated_at END
FROM friendships
WHERE status = 'PENDING'
ON CONFLICT DO NOTHING;

-- Blocked users
CREATE TABLE IF NOT EXISTS blocked_users (
    id              BIGSERIAL PRIMARY KEY,
    blocker_id      BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    blocked_id      BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (blocker_id, blocked_id),
    CHECK (blocker_id <> blocked_id)
);

CREATE INDEX IF NOT EXISTS idx_blocked_blocker ON blocked_users(blocker_id);

-- League invitations
CREATE TABLE IF NOT EXISTS league_invitations (
    id              BIGSERIAL PRIMARY KEY,
    league_id       BIGINT NOT NULL REFERENCES leagues(id) ON DELETE CASCADE,
    inviter_id      BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    invited_id      BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    expires_at      TIMESTAMPTZ NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    responded_at    TIMESTAMPTZ,
    CHECK (inviter_id <> invited_id)
);

CREATE INDEX IF NOT EXISTS idx_league_inv_invited ON league_invitations(invited_id, status);
CREATE UNIQUE INDEX IF NOT EXISTS uq_league_inv_pending
    ON league_invitations(league_id, invited_id)
    WHERE status = 'PENDING';

ALTER TABLE notifications ADD COLUMN IF NOT EXISTS related_entity_id BIGINT;
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS read_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_notifications_user_read ON notifications(user_id, read_at, created_at DESC);
