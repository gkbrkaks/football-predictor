# Football Predictor

Ücretsiz futbol tahmin ve puanlama oyunu. Gerçek para yok: kredilerle kupon yapılır, kazanınca sıralama puanı alınır. Krediler satın alınamaz.

## Stack

- **Mobile:** Expo (React Native)
- **Backend:** Spring Boot 3 (Java 21) + JWT
- **Database:** PostgreSQL (Flyway migration'ları)
- **Veri:** [API-Football](https://www.api-football.com) (maçlar, sonuçlar, oranlar)

## Proje yapısı

```
football-predictor/
├── backend/     # Spring Boot API
├── mobile/      # Expo uygulaması
└── docs/        # MVP planı ve şema
```

## Hızlı başlangıç

### 1. Gereksinimler

```bash
brew install openjdk@21 maven
```

### 2. Ortam değişkenleri

```bash
cp backend/.env.example backend/.env
```

`backend/.env` içinde en az şunları doldur:

| Değişken | Açıklama |
|---|---|
| `API_FOOTBALL_KEY` | API-Football anahtarı (dashboard.api-football.com) |
| `API_FOOTBALL_LEAGUES` | Takip edilecek lig id'leri, virgülle: `203` Süper Lig, `39` Premier League, `140` La Liga, `2` Şampiyonlar Ligi |
| `JWT_SECRET` | En az 32 byte rastgele değer (`openssl rand -base64 48`). Dev dışında zorunlu, yoksa uygulama açılmaz |
| `INTERNAL_API_KEY` | `/api/internal/**`, `POST /api/demo/**` ve actuator detayları için `X-Internal-Key` header'ı |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL bağlantısı (varsayılan: localhost / postgres) |

Veri sağlayıcı `FOOTBALL_DATA_PROVIDER` ile değiştirilebilir: `api-football` (varsayılan), `odds-api`, `football-data`, `mock`.

### 3. Backend

Seçenek A — PostgreSQL (Docker), proje kökünden:

```bash
docker compose up -d postgres
```

```bash
cd backend && ./mvnw spring-boot:run
```

Seçenek B — H2 dosya DB (Docker gerekmez, hızlı test):

```bash
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

API: http://localhost:8080 · Sağlık: http://localhost:8080/actuator/health

Hepsi container'da:

```bash
docker compose --profile api up --build
```

### 4. Mobile

```bash
cd mobile
npm install
EXPO_PUBLIC_API_URL=http://localhost:8080/api npm start
```

### Testler

```bash
cd backend && ./mvnw verify
```

```bash
cd mobile && npx tsc --noEmit
```

CI (`.github/workflows/ci.yml`) her push/PR'da backend testlerini, PostgreSQL üzerinde migration + açılış kontrolünü ve mobil tip kontrolünü çalıştırır.

## Veri senkronu ve API-Football kotası

Tüm senkron işleri `DataSyncScheduler`'da, aralıklar `football.sync.*` ile ayarlanır (ücretsiz plan: günde 100 istek, dakikada 10):

| İş | Varsayılan | Not |
|---|---|---|
| Fikstür | 12 saatte bir | Lig başına 1 istek, `days-ahead` (7) gün ileri |
| Oranlar | 3 saatte bir | Lig + gün başına 1 `/odds` isteği, sadece 72 saat içindeki maçlar |
| Sonuçlar | 15 dakikada bir | Sadece başlama + 105 dk geçmiş, bitmemiş maç varsa; 20 maç / istek |
| Gecikmiş maçlar | Saatlik | 48 saat ertelenmiş ya da 72 saattir sonuçsuz maçlar iptal edilir, seçimler iade |

Günlük kota `daily-request-reserve` (10) seviyesine inince oran çağrıları durur, sonuç çağrıları devam eder. Kalan kota: `GET /actuator/health` (header `X-Internal-Key`) → `footballData.remainingDailyRequests`.

## Kupon kuralları

- Oranlar **sunucuda** saklanan değerlerden alınır; istemcinin gönderdiği oran sadece "oran değişti mi" kontrolü içindir. Fark varsa 409 döner.
- Sunulan marketler: Maç Sonucu, Çifte Şans, Alt/Üst (gol), Karşılıklı Gol, Doğru Skor, Asya Handikap. Hepsi **normal süre (90 dk)** skoruyla değerlendirilir; uzatma ve penaltılar sayılmaz.
- Sonuçlar: kazandı / kaybetti / iade (push, ör. Üst 2.0'da 2 gol) / void (iptal maç) / yarım kazandı-kaybetti (çeyrek çizgiler). İade ve void seçimler 1.00 oran sayılır; tamamı iade olan kupon kredisini geri alır.

Detaylı IDE kurulumu: `docs/IDE_SETUP.md`  
MVP planı: `docs/MVP_PLAN.md`
