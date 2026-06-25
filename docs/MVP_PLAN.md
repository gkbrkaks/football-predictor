# Football Predictor — MVP Planı

> Ücretsiz tahmin oyunu. Para yatırma, kupon veya bahis işlemi yoktur.

---

## 1. MVP Kapsamı

### Dahil

| Alan | Özellik |
|------|---------|
| Auth | Kayıt, giriş, JWT token, çıkış |
| Profil | Kullanıcı adı, e-posta, toplam puan, sıra |
| Maçlar | Yaklaşan ve tamamlanan maç listesi |
| Tahmin | 1X2 (Ev / Beraberlik / Deplasman), maç başlamadan değiştirilebilir |
| Puanlama | Doğru tahmin +3, yanlış 0; maç bitince otomatik hesaplama |
| Leaderboard | Tüm kullanıcıların puan sıralaması |
| Lig | Tek global lig; herkes aynı ligde başlar |
| Admin / Seed | `data.sql` ile mock maç ekleme (MVP'de admin panel yok) |
| Mimari | `FootballDataProvider` interface — ileride API-Football takılabilir |

### Hariç (MVP sonrası)

- Gerçek bahis, ödeme, cüzdan
- Çoklu lig / özel lig oluşturma
- Push notification
- Sosyal özellikler (arkadaş, yorum)
- Canlı skor
- Admin web paneli (MVP'de seed data yeterli)

### Puanlama kuralları

- Doğru 1X2 tahmin: **3 puan**
- Yanlış tahmin: **0 puan**
- Maç `SCHEDULED` iken tahmin oluşturulabilir / güncellenebilir
- Maç `LIVE` veya `FINISHED` olunca tahmin kilitlenir

---

## 2. Ekran Listesi

| # | Ekran | Açıklama |
|---|-------|----------|
| 1 | **Splash** | Token kontrolü → Login veya Home |
| 2 | **Login** | E-posta + şifre, "Kayıt ol" linki |
| 3 | **Register** | Kullanıcı adı, e-posta, şifre |
| 4 | **Home (Tab)** | Özet: yaklaşan maçlar, kullanıcı puanı |
| 5 | **Matches (Tab)** | Maç listesi (filtre: yaklaşan / tamamlanan) |
| 6 | **Match Detail** | Maç bilgisi + 1X2 tahmin butonları |
| 7 | **My Predictions (Tab)** | Kullanıcının tahmin geçmişi |
| 8 | **Leaderboard (Tab)** | Puan tablosu / sıralama |
| 9 | **Profile (Tab)** | Profil bilgisi, toplam puan, çıkış |

### Tab navigasyonu

```
Home | Matches | Leaderboard | Profile
```

---

## 3. Database Şeması

```sql
-- leagues
CREATE TABLE leagues (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    season      VARCHAR(20)  NOT NULL,
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- users
CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    league_id     BIGINT       NOT NULL REFERENCES leagues(id),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- matches
CREATE TABLE matches (
    id              BIGSERIAL PRIMARY KEY,
    external_id     VARCHAR(100),          -- API entegrasyonu için
    home_team       VARCHAR(100) NOT NULL,
    away_team       VARCHAR(100) NOT NULL,
    kickoff_at      TIMESTAMPTZ  NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'SCHEDULED',
    -- SCHEDULED | LIVE | FINISHED | CANCELLED
    home_score      INT,
    away_score      INT,
    result          VARCHAR(1),            -- H | D | A  (Home / Draw / Away)
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- predictions
CREATE TABLE predictions (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES users(id),
    match_id    BIGINT      NOT NULL REFERENCES matches(id),
    pick        VARCHAR(1)  NOT NULL,      -- H | D | A
    points      INT         NOT NULL DEFAULT 0,
    is_locked   BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, match_id)
);

-- user_scores (leaderboard cache / denormalized)
CREATE TABLE user_scores (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT      NOT NULL UNIQUE REFERENCES users(id),
    league_id   BIGINT      NOT NULL REFERENCES leagues(id),
    total_points INT        NOT NULL DEFAULT 0,
    rank        INT,
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_matches_status_kickoff ON matches(status, kickoff_at);
CREATE INDEX idx_predictions_user ON predictions(user_id);
CREATE INDEX idx_user_scores_league_points ON user_scores(league_id, total_points DESC);
```

---

## 4. Backend Endpoint Listesi

### Auth — `/api/auth`

| Method | Path | Açıklama |
|--------|------|----------|
| POST | `/register` | Yeni kullanıcı kaydı |
| POST | `/login` | Giriş → JWT döner |
| GET | `/me` | Oturum açmış kullanıcı bilgisi |

### Matches — `/api/matches`

| Method | Path | Açıklama |
|--------|------|----------|
| GET | `/` | Maç listesi (`?status=SCHEDULED`) |
| GET | `/{id}` | Maç detayı |

### Predictions — `/api/predictions`

| Method | Path | Açıklama |
|--------|------|----------|
| GET | `/me` | Kullanıcının tahminleri |
| POST | `/` | Yeni tahmin oluştur |
| PUT | `/{id}` | Tahmin güncelle (kilitli değilse) |

### Leaderboard — `/api/leaderboard`

| Method | Path | Açıklama |
|--------|------|----------|
| GET | `/` | Lig sıralaması (puan DESC) |
| GET | `/me` | Kullanıcının sırası ve puanı |

### Profile — `/api/users`

| Method | Path | Açıklama |
|--------|------|----------|
| GET | `/me` | Profil + istatistik |
| PUT | `/me` | Profil güncelle (username) |

### Admin / Internal (MVP: scheduler)

| Method | Path | Açıklama |
|--------|------|----------|
| POST | `/internal/matches/sync` | Mock/API'den maç çek (dev only) |
| POST | `/internal/matches/{id}/finish` | Maç sonucu gir + puan hesapla (dev) |

---

## 5. React Native Ekran Yapısı

```
mobile/
├── App.tsx
├── app.json
├── package.json
└── src/
    ├── navigation/
    │   ├── RootNavigator.tsx      # Auth vs Main stack
    │   ├── AuthStack.tsx          # Login, Register
    │   └── MainTabs.tsx           # Home, Matches, Leaderboard, Profile
    ├── screens/
    │   ├── SplashScreen.tsx
    │   ├── LoginScreen.tsx
    │   ├── RegisterScreen.tsx
    │   ├── HomeScreen.tsx
    │   ├── MatchesScreen.tsx
    │   ├── MatchDetailScreen.tsx
    │   ├── MyPredictionsScreen.tsx
    │   ├── LeaderboardScreen.tsx
    │   └── ProfileScreen.tsx
    ├── components/
    │   ├── MatchCard.tsx
    │   ├── PredictionPicker.tsx   # H / D / A butonları
    │   ├── LeaderboardRow.tsx
    │   └── LoadingSpinner.tsx
    ├── services/
    │   ├── api.ts                 # Axios instance + JWT interceptor
    │   ├── authService.ts
    │   ├── matchService.ts
    │   ├── predictionService.ts
    │   └── leaderboardService.ts
    ├── hooks/
    │   ├── useAuth.ts
    │   └── useMatches.ts
    └── types/
        ├── User.ts
        ├── Match.ts
        ├── Prediction.ts
        └── LeaderboardEntry.ts
```

---

## 6. Spring Boot Paket Yapısı

```
com.footballpredictor/
├── FootballPredictorApplication.java
├── config/
│   ├── SecurityConfig.java
│   └── JwtProperties.java
├── security/
│   ├── JwtService.java
│   ├── JwtAuthFilter.java
│   └── UserDetailsServiceImpl.java
├── entity/
│   ├── User.java
│   ├── League.java
│   ├── Match.java
│   ├── Prediction.java
│   └── UserScore.java
├── enums/
│   ├── MatchStatus.java
│   └── PredictionPick.java
├── dto/
│   ├── request/   (RegisterRequest, LoginRequest, PredictionRequest)
│   └── response/  (AuthResponse, MatchResponse, LeaderboardResponse)
├── repository/
│   ├── UserRepository.java
│   ├── LeagueRepository.java
│   ├── MatchRepository.java
│   ├── PredictionRepository.java
│   └── UserScoreRepository.java
├── service/
│   ├── AuthService.java
│   ├── MatchService.java
│   ├── PredictionService.java
│   ├── ScoringService.java
│   ├── LeaderboardService.java
│   └── football/                  # API entegrasyon katmanı
│       ├── FootballDataProvider.java
│       ├── MockFootballDataProvider.java
│       └── ApiFootballDataProvider.java  (ileride)
├── controller/
│   ├── AuthController.java
│   ├── MatchController.java
│   ├── PredictionController.java
│   ├── LeaderboardController.java
│   └── UserController.java
└── exception/
    ├── GlobalExceptionHandler.java
    └── ApiException.java
```

---

## 7. Adım Adım Geliştirme Planı

### Faz 1 — Altyapı (1–2 gün)

1. PostgreSQL Docker container başlat
2. Spring Boot projesi oluştur (`pom.xml`, `application.yml`)
3. Entity + migration / `schema.sql` çalıştır
4. `data.sql` ile mock lig ve maçları seed et

### Faz 2 — Auth (1 gün)

5. `User`, `League` entity + repository
6. JWT security config
7. `POST /auth/register`, `POST /auth/login`, `GET /auth/me`
8. Kayıt olunca otomatik default lige ve `user_scores` kaydına ekle

### Faz 3 — Maçlar ve Tahminler (2 gün)

9. `MatchController` + `MatchService`
10. `PredictionService` — oluştur, güncelle, kilit kontrolü
11. Maç `kickoff_at` geçince `is_locked = true` (scheduler veya sorgu anında)

### Faz 4 — Puanlama (1 gün)

12. `ScoringService` — maç `FINISHED` olunca tahminleri değerlendir
13. `user_scores.total_points` güncelle
14. `LeaderboardService` — rank hesapla

### Faz 5 — Mobile (2–3 gün)

15. Expo projesi scaffold
16. Auth flow (login, register, token storage)
17. Tab navigasyon + maç listesi + tahmin ekranı
18. Leaderboard ve profil ekranları

### Faz 6 — Test ve polish (1 gün)

19. End-to-end test: kayıt → tahmin → maç bitir → sıralama kontrol
20. Hata mesajları ve loading state'leri

---

## 8. API Entegrasyonu — Service Tasarımı

```java
public interface FootballDataProvider {
    List<ExternalMatchDto> fetchUpcomingMatches(LocalDate from, LocalDate to);
    Optional<ExternalMatchResultDto> fetchMatchResult(String externalId);
}

// MVP: MockFootballDataProvider (@Profile("mock") veya default)
// Prod: ApiFootballDataProvider (@Profile("api-football"))
```

**Akış:**

1. `MatchSyncScheduler` (veya manuel endpoint) → `FootballDataProvider.fetchUpcomingMatches()`
2. Gelen maçları `matches` tablosuna upsert (`external_id` ile)
3. Bitmiş maçlar için `fetchMatchResult()` → skor + `result` güncelle
4. `ScoringService.scoreFinishedMatch(matchId)` tetikle

**Config (`application.yml`):**

```yaml
football:
  data:
    provider: mock          # mock | api-football
    api-football:
      base-url: https://v3.football.api-sports.io
      api-key: ${API_FOOTBALL_KEY}
```

---

## 9. Mock Data — İlk Versiyon

Seed verisi `backend/src/main/resources/data.sql` dosyasında.

Örnek maçlar:
- Galatasaray vs Fenerbahçe
- Beşiktaş vs Trabzonspor
- Real Madrid vs Barcelona

Default lig: **Global League 2025/26**

Kod iskeleti `backend/` ve `mobile/` klasörlerinde ayrı dosyalar halinde oluşturulacak.
