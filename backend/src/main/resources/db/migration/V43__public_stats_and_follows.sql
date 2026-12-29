-- All-time coupon counters shown on public profiles (coupon history itself is kept for 30 days only).
ALTER TABLE user_stats ADD COLUMN IF NOT EXISTS coupons_submitted INTEGER NOT NULL DEFAULT 0;
ALTER TABLE user_stats ADD COLUMN IF NOT EXISTS coupons_won INTEGER NOT NULL DEFAULT 0;
ALTER TABLE user_stats ADD COLUMN IF NOT EXISTS coupons_lost INTEGER NOT NULL DEFAULT 0;
ALTER TABLE user_stats ADD COLUMN IF NOT EXISTS selections_won INTEGER NOT NULL DEFAULT 0;
ALTER TABLE user_stats ADD COLUMN IF NOT EXISTS selections_lost INTEGER NOT NULL DEFAULT 0;
-- average winning odds = won_odds_sum / won_odds_count (kept apart from coupons_won: the backfill only sees 30 days)
ALTER TABLE user_stats ADD COLUMN IF NOT EXISTS won_odds_sum NUMERIC(14,2) NOT NULL DEFAULT 0;
ALTER TABLE user_stats ADD COLUMN IF NOT EXISTS won_odds_count INTEGER NOT NULL DEFAULT 0;

-- Backfill: total_predictions / correct_predictions have counted every submitted / won coupon since launch.
UPDATE user_stats s SET
    coupons_submitted = s.total_predictions,
    coupons_won = s.correct_predictions,
    coupons_lost = GREATEST(0, s.total_predictions - s.correct_predictions
        - (SELECT COUNT(*) FROM coupons c WHERE c.user_id = s.user_id AND c.status <> 'SCORED')
        - (SELECT COUNT(*) FROM coupons c WHERE c.user_id = s.user_id AND c.status = 'SCORED' AND c.total_points = 0
             AND NOT EXISTS (SELECT 1 FROM coupon_selections cs WHERE cs.coupon_id = c.id AND cs.settlement IN ('LOST', 'HALF_LOST')))),
    selections_won = (SELECT COUNT(*) FROM coupon_selections cs JOIN coupons c ON c.id = cs.coupon_id
        WHERE c.user_id = s.user_id AND cs.settlement IN ('WON', 'HALF_WON')),
    selections_lost = (SELECT COUNT(*) FROM coupon_selections cs JOIN coupons c ON c.id = cs.coupon_id
        WHERE c.user_id = s.user_id AND cs.settlement IN ('LOST', 'HALF_LOST')),
    won_odds_sum = COALESCE((SELECT SUM(ROUND(c.total_points::numeric / NULLIF(c.stake_amount, 0), 2)) FROM coupons c
        WHERE c.user_id = s.user_id AND c.status = 'SCORED' AND c.total_points > 0 AND c.stake_amount > 0), 0),
    won_odds_count = (SELECT COUNT(*) FROM coupons c
        WHERE c.user_id = s.user_id AND c.status = 'SCORED' AND c.total_points > 0 AND c.stake_amount > 0);

-- Premium: follow up to 5 players and get a push when they submit a coupon.
CREATE TABLE IF NOT EXISTS user_follows (
    id BIGSERIAL PRIMARY KEY,
    follower_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    followed_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    last_notified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_user_follows UNIQUE (follower_id, followed_id),
    CONSTRAINT ck_user_follows_self CHECK (follower_id <> followed_id)
);
CREATE INDEX IF NOT EXISTS idx_user_follows_followed ON user_follows(followed_id);

ALTER TABLE users ADD COLUMN IF NOT EXISTS push_following BOOLEAN NOT NULL DEFAULT TRUE;

-- One-time in-app notice: coupons can no longer be hidden (no push: SYSTEM notifications stay in the app).
INSERT INTO notifications (user_id, type, title, body, is_read, created_at)
SELECT u.id, 'SYSTEM',
    CASE COALESCE(u.language, 'tr')
        WHEN 'en' THEN 'Your coupons are now public'
        WHEN 'de' THEN 'Deine Tippscheine sind jetzt öffentlich'
        WHEN 'es' THEN 'Tus cupones ahora son públicos'
        WHEN 'pt' THEN 'Seus cupons agora são públicos'
        WHEN 'fr' THEN 'Tes coupons sont maintenant publics'
        WHEN 'it' THEN 'Le tue schedine ora sono pubbliche'
        WHEN 'nl' THEN 'Je coupons zijn nu openbaar'
        WHEN 'ru' THEN 'Ваши купоны теперь видны всем'
        WHEN 'az' THEN 'Kuponların artıq hamıya açıqdır'
        ELSE 'Kuponların artık herkese açık' END,
    CASE COALESCE(u.language, 'tr')
        WHEN 'en' THEN 'Premium players can now see the global league coupons of every player, and your profile shows your coupon statistics. League coupons stay visible only to that league''s members.'
        WHEN 'de' THEN 'Premium-Spieler sehen jetzt die Tippscheine aller Spieler in der globalen Liga, und dein Profil zeigt deine Statistiken. Liga-Tippscheine sehen weiterhin nur die Mitglieder der Liga.'
        WHEN 'es' THEN 'Los jugadores Premium ya pueden ver los cupones de la liga global de todos, y tu perfil muestra tus estadísticas. Los cupones de liga solo los ven los miembros de esa liga.'
        WHEN 'pt' THEN 'Jogadores Premium agora podem ver os cupons da liga global de todos, e seu perfil mostra suas estatísticas. Cupons de liga continuam visíveis só para os membros da liga.'
        WHEN 'fr' THEN 'Les joueurs Premium peuvent maintenant voir les coupons de la ligue globale de tous les joueurs, et ton profil affiche tes statistiques. Les coupons de ligue restent visibles uniquement par les membres de la ligue.'
        WHEN 'it' THEN 'I giocatori Premium ora possono vedere le schedine della lega globale di tutti, e il tuo profilo mostra le tue statistiche. Le schedine di lega restano visibili solo ai membri della lega.'
        WHEN 'nl' THEN 'Premium-spelers kunnen nu de coupons van iedereen in de globale competitie zien, en je profiel toont je statistieken. Competitiecoupons blijven alleen zichtbaar voor leden van die competitie.'
        WHEN 'ru' THEN 'Игроки Premium теперь видят купоны всех игроков в глобальной лиге, а в профиле показана ваша статистика. Купоны лиг по-прежнему видят только участники этой лиги.'
        WHEN 'az' THEN 'Premium oyunçular artıq hər kəsin qlobal liqa kuponlarını görə bilər, profilində isə statistikaların görünür. Liqa kuponlarını yenə yalnız həmin liqanın üzvləri görür.'
        ELSE 'Premium üyeler artık herkesin global lig kuponlarını görebiliyor; profilinde de kupon istatistiklerin görünüyor. Lig kuponlarını yine sadece o ligin üyeleri görür.' END,
    FALSE, NOW()
FROM users u
WHERE u.deleted_at IS NULL;
