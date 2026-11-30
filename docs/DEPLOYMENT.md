# Canlıya geçiş kontrol listesi

## 1. Sunucu ve ağ
- Backend'i **HTTPS** veren bir reverse proxy'nin (Nginx, Caddy, bulut yük dengeleyicisi) arkasında çalıştır. Uygulama `X-Forwarded-For`'u kullanır (`server.forward-headers-strategy: framework`): giriş / kayıt / şifre sıfırlama hız sınırı istemci IP'sine göre işler. Backend'in 8080 portu internete **doğrudan açık olmamalı**, yoksa bu başlık taklit edilip sınır aşılabilir.
- Proxy `X-Forwarded-For` başlığını gelen değere eklemek yerine **üzerine yazmalı** (Nginx: `proxy_set_header X-Forwarded-For $remote_addr;`).
- Java 21, en az 1 GB RAM. Tek örnekle başla; birden fazla örnek çalıştırırsan zamanlanmış işler ShedLock ile tek örnekte çalışır, ama hız sınırı örnek başınadır.

## 2. Veritabanı
- PostgreSQL 16 (yönetilen bir servis önerilir), **otomatik yedek** açık.
- Şemayı Flyway kurar; ilk açılışta 31 migration uygulanır. `spring.jpa.hibernate.ddl-auto=validate` olduğu için şema ile kod uyuşmazsa uygulama hiç açılmaz.
- `dev` profilini **kullanma** (H2 veritabanı ve H2 konsolu açar).

## 3. Ortam değişkenleri (`backend/.env` ya da sunucunun ortamı)
| Değişken | Not |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Canlı veritabanı |
| `JWT_SECRET` | `openssl rand -base64 48`; zayıfsa uygulama açılmaz. Değiştirirsen herkes yeniden giriş yapar |
| `INTERNAL_API_KEY` | Uzun rastgele değer; `/api/internal/**` ve actuator detayları için |
| `API_FOOTBALL_KEY`, `API_FOOTBALL_LEAGUES` | Ücretli plan önerilir; ücretsizde `API_FOOTBALL_MIN_INTERVAL_MS=6500` |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM` | Şifremi unuttum e-postaları (Gmail: Uygulama Şifresi) |
| `APPLE_*`, `GOOGLE_*`, `GOOGLE_RTDN_TOKEN` | Premium satın alma doğrulaması (README → Premium) |
| `FIREBASE_SERVICE_ACCOUNT_PATH` | Push bildirimleri (README → Push bildirimleri) |

Açılışta log'da tek satır özet çıkar:
`=== API ready | build ... | profiles default | port 8080 | db jdbc:postgresql://... | .env ...`
Ardından `E-mail via ...` satırı ve `Apple/Google ... configured` uyarılarının **olmadığını** kontrol et.

## 4. Canlıya almadan önce
- CI yeşil olmalı: birim testleri + PostgreSQL üzerinde migration + `scripts/e2e` (83 uçtan uca kontrol).
- Uçtan uca testi **asla canlı veritabanında çalıştırma** (kullanıcı, kupon, lig oluşturur ve maç bitirir). Bir staging veritabanında çalıştır:
  ```bash
  psql -f scripts/e2e/seed.sql && E2E_BASE_URL=https://staging... E2E_INTERNAL_KEY=... python3 scripts/e2e/api_e2e.py
  ```
- `GET /actuator/health` (header `X-Internal-Key`) → `footballData` bölümünde kalan günlük API-Football kotasını gör.

## 5. Mobil sürüm
- Mağaza kimliği iOS ve Android'de `com.ninetyduel.app` (`mobile/app.json`); App Store Connect, Play Console ve Firebase uygulamaları bu kimlikle oluşturulmalı. Her sürümde `version` artırılmalı.
- Push için `mobile/firebase/` altında Firebase dosyaları olmalı; mağaza derlemesinde `aps-environment` Xcode/EAS tarafından otomatik `production` yapılır.
- "Uygulamayı paylaş" linkleri: `EXPO_PUBLIC_APPLE_APP_ID` = App Store Connect → App Information → **Apple ID** (sayısal; yoksa mesajda iPhone linki çıkmaz). Google Play linki `android.package`'tan oluşur. İstersen tam adresleri `EXPO_PUBLIC_APP_STORE_URL` / `EXPO_PUBLIC_PLAY_STORE_URL` ile ver.
- Derleme ortamında `EXPO_PUBLIC_API_URL=https://SUNUCU/api` tanımlı olmalı (yoksa uygulama `localhost`'a bağlanır; release derlemesi log'a uyarı yazar). `EXPO_PUBLIC_TERMS_URL`, `EXPO_PUBLIC_PRIVACY_URL` gerçek sayfalar olmalı.
- Mağaza metinleri, yaş derecelendirme ve inceleme notları: `docs/store/`.
- Sezon otomatik ilerler (1 Temmuz – 30 Haziran); elle bir şey yapmak gerekmez.

## 6. İzleme
- Her API isteği tek satır log'lanır (`POST /api/... -> 200 (35 ms)`); beklenmeyen hatalar `Unexpected error [id]` ile yığın izini yazar, istemci aynı `errorId`'yi görür.
- Uptime izleme için `GET /actuator/health` (herkese açık, detaysız).

## 7. Web sitesi (ninetyduel.com)
`site/` klasörü düz HTML'dir (derleme yok): ana sayfa, `/privacy/`, `/terms/`, `/kvkk/`, `/delete-account/`, `/support/`.
Cloudflare **Workers** (statik dosyalar) ile yayınlanır; ayarlar repo kökündeki `wrangler.jsonc` dosyasındadır:
1. Cloudflare → **Workers & Pages** → `football-predictor` Worker'ı GitHub'daki `gkbrkaks/football-predictor` reposuna bağlı.
   Build ayarları: Build command boş · Deploy command `npx wrangler deploy` · Root directory `/` · branch `main`.
2. Alan adları (ninetyduel.com, www.ninetyduel.com) wrangler.jsonc içindeki "routes" ile her deploy'da Custom domain olarak bağlanır.
`main`'e her push'ta site kendiliğinden güncellenir. `site/_headers` güvenlik başlıklarını, `site/_redirects` kısa adresleri tanımlar.
Metinlerdeki `[VERİ SORUMLUSU AD SOYAD]`, `[DATA CONTROLLER NAME]` ve `[ADRES]` yer tutucuları yayından önce doldurulmalı; metinler yayından önce bir hukukçuya gösterilmeli.

## 8. Mağaza derlemesi (EAS Build)
`mobile/eas.json` iki profil tanımlar; ikisi de canlı API'ye (`https://api.ninetyduel.com/api`) bağlanır:
- `preview`: test için. Android'de doğrudan kurulabilen APK, iOS'ta kayıtlı cihazlara dağıtım.
- `production`: mağaza derlemesi (Android App Bundle, iOS App Store). Yapı numarası EAS'ta otomatik artar; kullanıcıya görünen sürüm `app.json` → `version`.
Firebase dosyaları (`mobile/firebase/GoogleService-Info.plist`, `google-services.json`) derlemeyi başlatan bilgisayarda bulunmalı; EAS onları derlemeye kendisi yükler.
```bash
cd mobile
npx eas-cli@latest login
npx eas-cli@latest init                          # ilk sefer: Expo projesini bağlar (app.json'a projectId ekler)
npx eas-cli@latest build -p android --profile preview
npx eas-cli@latest build -p ios --profile production    # Apple Developer hesabıyla giriş ister
npx eas-cli@latest submit -p ios                         # TestFlight'a yükler
```
