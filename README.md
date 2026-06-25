# Football Predictor

Ücretsiz futbol tahmin ve puanlama oyunu MVP'si. Gerçek bahis yok — sadece tahmin, puan ve sıralama.

## Stack

- **Mobile:** Expo (React Native)
- **Backend:** Spring Boot + JWT
- **Database:** PostgreSQL

## Proje yapısı

```
football-predictor/
├── backend/     # Spring Boot API
├── mobile/      # Expo uygulaması
└── docs/        # MVP planı ve şema
```

## Hızlı başlangıç

### 1. Gereksinimler (Homebrew)

Docker yoksa sorun değil — `dev` profili H2 bellek veritabanı kullanır.

```bash
brew install openjdk@21 maven
```

### 2. Backend (Docker olmadan)

```bash
cd /Users/gokberkaksakalli/football-predictor/backend

# Seçenek A — PostgreSQL (Docker gerekir)
cd .. && docker compose up -d && cd backend
./mvnw spring-boot:run

# Seçenek B — H2 bellek DB (Docker gerekmez, hızlı test)
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

### Alternatif: PostgreSQL + Docker

```bash
brew install --cask docker   # veya postgres: brew install postgresql@16
docker compose up -d
mvn spring-boot:run
```

API: http://localhost:8080

### 3. Mobile

```bash
cd mobile
npm install
EXPO_PUBLIC_API_URL=http://localhost:8080/api npm start
```

Detaylı IDE kurulumu: `docs/IDE_SETUP.md`  
MVP planı: `docs/MVP_PLAN.md`
