# NinetyDuel

NinetyDuel — ücretsiz futbol tahmin ve puanlama oyunu. Gerçek para yok: kredilerle kupon yapılır, kazanınca sıralama puanı alınır. Krediler satın alınamaz.

## Football Predictor'dan NinetyDuel'e geçiş (mevcut kurulumlar için bir kez)

Proje adı NinetyDuel oldu: Java paketi `com.ninetyduel`, ana sınıf `NinetyDuelApplication`, Maven modülü `ninetyduel-api`, veritabanı `ninetyduel`, mağaza kimliği `com.ninetyduel.app`.

1. Mevcut veritabanını yeniden adlandır (veriler korunur; uygulama kapalıyken):

```bash
psql -U postgres -d postgres -c 'ALTER DATABASE football_predictor RENAME TO ninetyduel;'
```

   Docker ile çalışıyorsan önce `docker compose up -d postgres`, sonra:

```bash
docker compose exec postgres psql -U postgres -d postgres -c 'ALTER DATABASE football_predictor RENAME TO ninetyduel;'
```

   `.env` içinde `DB_URL` tanımlıysa onu da `.../ninetyduel` yap.
2. IntelliJ: Maven panelinde **Reload All Maven Projects**; çalıştırma ayarları `NinetyDuel API (PostgreSQL)` / `NinetyDuel API (dev)` adıyla gelir.
3. Mobil: native projeyi yeni kimlikle yeniden üret (`cd mobile && npx expo prebuild --clean`, sonra `npm run ios`). Simülatördeki eski "Futbol Tahmin" uygulamasını silebilirsin; yeni uygulama ayrı kurulur.

## Stack

- **Mobile:** Expo (React Native)
- **Backend:** Spring Boot 3 (Java 21) + JWT
- **Database:** PostgreSQL (Flyway migration'ları)
- **Veri:** [API-Football](https://www.api-football.com) (maçlar, sonuçlar, oranlar)

## Proje yapısı

```
ninetyduel/ (GitHub repo: football-predictor)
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
| `API_FOOTBALL_LEAGUES` | `all` (varsayılan): oran kapsamı olan tüm ligler. Ya da virgülle lig id'leri: `203` Süper Lig, `39` Premier League, `140` La Liga, `2` Şampiyonlar Ligi |
| `API_FOOTBALL_PRIORITY_LEAGUES` | Maçlar ekranında en üstte gösterilecek ligler, sırayla (varsayılan: Süper Lig, 1. Lig, Türkiye Kupası, UEFA kupaları, büyük 5 lig…) |
| `JWT_SECRET` | En az 32 byte rastgele değer (`openssl rand -base64 48`). Dev dışında zorunlu, yoksa uygulama açılmaz |
| `INTERNAL_API_KEY` | `/api/internal/**`, `POST /api/demo/**` ve actuator detayları için `X-Internal-Key` header'ı |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL bağlantısı (varsayılan: localhost / postgres) |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME` (veya `SMTP_USER`), `SMTP_PASSWORD`, `MAIL_FROM` (veya `SMTP_FROM`) | "Şifremi unuttum" e-postaları için herhangi bir SMTP sağlayıcısı (Resend, SendGrid, Amazon SES, Brevo…). Boşsa e-posta gönderilmez; `dev` profilinde kod log'a yazılır |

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

Tüm senkron işleri `DataSyncScheduler`'da, aralıklar `football.sync.*` ile ayarlanır. Varsayılanlar ücretli plana göre (istekler arası 200 ms; ücretsiz planda `API_FOOTBALL_MIN_INTERVAL_MS=6500` yap).

| İş | Varsayılan | Not |
|---|---|---|
| Fikstür | 6 saatte bir | `all` modunda gün başına 1 istek (`days-ahead` = 3 gün), oran kapsamı olmayan ligler atlanır (`/leagues?current=true`, 12 saat önbellek). Lig listesi verilirse lig başına 1 istek |
| Oranlar | 30 dakikada bir | Sadece oranı eksik ya da bayat maçlar: 24 saat içindekiler 1 saatte, diğerleri 3 saatte bir yenilenir. Lig + gün başına 1 `/odds` isteği; kaçan maçlar tek tek sorulur |
| Anlık oran | Liste açılınca | Oranı olmayan maçlar arka planda toplu çekilir (maç başına 30 dk bekleme), mobil liste 5 sn'de bir yenilenir |
| Sonuçlar | 15 dakikada bir | Sadece başlama + 105 dk geçmiş, bitmemiş maç varsa; 20 maç / istek |
| Gecikmiş maçlar | Saatlik | 48 saat ertelenmiş ya da 72 saattir sonuçsuz maçlar iptal edilir, seçimler iade |
| Temizlik | Her gün 04:10 | Başlamış maçların oran satırları silinir; kupon/tahmin bağlı olmayan 30 günden eski maçlar ve eski sağlayıcıdan kalan maçlar silinir |

Maçlar ekranı sadece oranı gelmiş maçları gösterir (`football.matches.list-only-with-odds`), maçlar lig başlıkları altında öncelik sırasıyla listelenir.

Maçlar `data_provider` ile etiketlidir: başka sağlayıcıdan kalan maçlar listede görünmez ve id'leri API-Football'a sorulmaz.

Yönetim endpoint'leri (header `X-Internal-Key`):

```bash
curl -X POST -H "X-Internal-Key: $INTERNAL_API_KEY" http://localhost:8080/api/internal/maintenance/cleanup
```

```bash
curl -X POST -H "X-Internal-Key: $INTERNAL_API_KEY" http://localhost:8080/api/internal/odds/sync
```

Kalan günlük kota: `GET /actuator/health` (header `X-Internal-Key`) → `footballData.remainingDailyRequests`. Kota `daily-request-reserve` (500) seviyesine inince oran çağrıları durur, sonuç çağrıları devam eder.

## Premium üyelik (App Store / Google Play abonelikleri)

Uygulamada gerçek parayla oyun yoktur; premium kredi, puan ya da kazanma avantajı vermez.

| | Ücretsiz | Premium |
|---|---|---|
| Özel lig (oluşturma veya katılma) | 1 | Sınırsız |
| Açık lig (oluşturma veya katılma) | 1 | Sınırsız |
| Premium rozeti (profil, sıralama, lig üyeleri, arkadaşlar) | - | Var |
| Arkadaşla kafa kafaya karşılaştırma | Kilitli tanıtım | Var |
| Arkadaşların kuponlarını görme (son 30 gün, bekleyenler dahil) | Kilitli tanıtım | Var |

Oyuncu kuponları (`GET /api/friends/{id}/coupons`): premium kullanıcı, herhangi bir oyuncunun global lig kuponlarını ve ikisinin de üyesi olduğu liglerdeki kuponlarını görür (son 30 gün, bekleyen seçimler dahil); premium değilse `403 PREMIUM_REQUIRED`. Kupon gizleme kaldırıldı (`PATCH /api/profile/share-coupons` eski uygulamalar için duruyor, etkisi yok). Engellenen oyuncu görmez. Profil istatistikleri (`GET /api/users/{id}/public-stats`) herkese açık. Takip (`POST/DELETE /api/users/{id}/follow`, `GET /api/follows`): sadece premium, en fazla 5 oyuncu; takip edilen kupon yapınca bildirim (aynı kişi için 30 dakikada bir).

Kafa kafaya karşılaştırma (`GET /api/friends/{id}/head-to-head`) sadece arkadaşlar arasında ve sadece sonuçlanmış maçlardaki seçimlerle yapılır; açık kuponlar gösterilmez. Void/iade seçimler sayılmaz.

Bir özel ya da açık lige en fazla **20 oyuncu** katılabilir (premium bu sınırı değiştirmez; global lig sınırsız). Lig doluyken davet kodu, açık lige katılım ve lig daveti "Lig dolu" ile reddedilir; katılım sırasında lig satırı kilitlendiği için aynı anda katılan iki kişi son yeri birlikte alamaz.

Limitler `premium.free-limits.*` ile değiştirilebilir. Limit aşılınca API `403 {"code": "PREMIUM_REQUIRED"}` döner; uygulama satın alma ekranını açar.

**Nasıl çalışır:** Satın alma mağazada yapılır (`expo-iap`, iOS'ta StoreKit 2, Android'da Play Billing 8). Uygulama işlemi backend'e gönderir (`POST /api/premium/apple/verify` veya `/google/verify`); backend Apple App Store Server API / Google Play Developer API'den doğrular, aboneliği `subscriptions` tablosuna yazar, Google satın almasını onaylar (acknowledge). Yenileme, iptal, iade ve ödeme sorunları mağaza bildirimleriyle gelir; her bildirimde güncel durum mağazadan yeniden okunur. Saatlik bir iş, bitmek üzere olan abonelikleri ayrıca kontrol eder. Satın almalar kullanıcıya özel bir hesap anahtarıyla bağlanır (`appAccountToken` / `obfuscatedAccountId`), başka hesaba aktarılamaz.

### App Store Connect

1. **Abonelikler:** Uygulama → Subscriptions → bir abonelik grubu, içinde iki ürün: `premium.monthly` (1 ay) ve `premium.yearly` (1 yıl). Farklı id kullanırsan `APPLE_PREMIUM_PRODUCTS` ile ver.
2. **API anahtarı:** Users and Access → Integrations → In-App Purchase → anahtar oluştur. `.p8` dosyası, Key ID ve Issuer ID → `APPLE_IAP_PRIVATE_KEY_PATH`, `APPLE_IAP_KEY_ID`, `APPLE_IAP_ISSUER_ID`.
3. **Kök sertifikalar:** https://www.apple.com/certificateauthority/ adresinden `AppleRootCA-G3.cer`, `AppleRootCA-G2.cer`, `AppleIncRootCertificate.cer` indir, bir klasöre koy → `APPLE_ROOT_CERTS_DIR`.
4. **Bildirimler:** App Information → App Store Server Notifications → **Version 2**, Production ve Sandbox URL: `https://SUNUCU/api/store/apple/notifications`.
5. `APPLE_BUNDLE_ID` ve `APPLE_APP_APPLE_ID` (App Information → Apple ID, sayısal) değerlerini gir.
6. Abonelik açıklaması, Kullanım Koşulları ve Gizlilik Politikası linkleri zorunlu (uygulamada `EXPO_PUBLIC_TERMS_URL`, `EXPO_PUBLIC_PRIVACY_URL`).

**Aile paylaşımı:** her iki üründe **Family Sharing kapalı** kalmalı. Backend aile üyesi üzerinden gelen abonelikleri zaten kabul etmez.

**7 günlük ücretsiz deneme (sadece yıllık plan):** `premium.yearly` → Subscription Prices → Introductory Offers → **Free**, süre **1 week**, tüm ülkeler. Apple denemeyi her Apple ID için abonelik grubu başına bir kez verir.

### Google Play Console

1. **Abonelikler:** Monetize → Subscriptions → `premium_monthly` ve `premium_yearly` (her birinde bir base plan). Farklı id → `GOOGLE_PREMIUM_PRODUCTS`.
2. **Servis hesabı:** Google Cloud'da servis hesabı + JSON anahtar oluştur; Play Console → Users and permissions → bu hesaba "View financial data" ve "Manage orders and subscriptions" yetkisi ver → `GOOGLE_SERVICE_ACCOUNT_PATH`. `GOOGLE_PACKAGE_NAME` = uygulamanın paket adı.
3. **7 günlük ücretsiz deneme (sadece yıllık):** `premium_yearly` → base plan → **Add offer** → Free trial, 7 gün, uygunluk: "New customer acquisition — never had any subscription". Teklif id'sinde `trial` geçmesi önerilir (ör. `yearly-trial-7d`).
4. **Gerçek zamanlı bildirimler (RTDN):** Google Cloud Pub/Sub'da bir topic oluştur, `google-play-developer-notifications@system.gserviceaccount.com` hesabına Publisher yetkisi ver; Play Console → Monetization setup → Real-time developer notifications → topic adı. Topic için **push** subscription: `https://SUNUCU/api/store/google/notifications?token=GIZLI_DEGER` → `GOOGLE_RTDN_TOKEN=GIZLI_DEGER`.

### Mobil derleme

`expo-iap` native kod içerir: Expo Go'da satın alma çalışmaz, development build gerekir.

```bash
cd mobile && npx expo prebuild && npx expo run:ios
```

Deneme süresince kullanıcı tam premium'dur; deneme ücretli döneme geçmezse salt okunur lig kuralı devreye girer. Uygulama denemeyi sadece daha önce hiç abone olmamış kullanıcıya gösterir (`trialEligible`).

Test: iOS'ta Sandbox hesabı / TestFlight, Android'de Play Console "License testing" hesapları ve internal testing kanalı. Kullanıcının üyelik durumu: Profil → Ayarlar → Üyelik.

## Uygulamayı paylaş

Profil → **Arkadaş ekle** ekranının üstündeki "Arkadaşlarını davet et" kartı (ve profildeki kod paylaşma) telefonun paylaşım menüsünü açar. Mesajda kısa bir davet, kullanıcının arkadaş kodu ve iki mağaza linki bulunur:

- Google Play: `https://play.google.com/store/apps/details?id=<android.package>` (app.json'dan)
- App Store: `https://apps.apple.com/app/id<EXPO_PUBLIC_APPLE_APP_ID>` (App Store Connect'te uygulama oluşturulunca verilen sayısal Apple ID; tanımlı değilse iPhone linki mesaja eklenmez)

Tam adresleri `EXPO_PUBLIC_APP_STORE_URL` / `EXPO_PUBLIC_PLAY_STORE_URL` ile de verebilirsin.

## Push bildirimleri (Firebase Cloud Messaging)

Push giden olaylar ve kullanıcının Ayarlar → Bildirimler'den açıp kapatabildiği gruplar:

| Grup | Olaylar | Dokununca açılan ekran |
|---|---|---|
| Kupon sonuçları | Kupon kazandı / kaybetti / iade | Kuponlar |
| Haftalık kredi | Pazartesi +1000 yüklemesi | Ana sayfa |
| Arkadaşlar | Gelen istek, isteğin kabulü | İstekler / arkadaşın profili |
| Ligler | Lig daveti, davetin kabulü/reddi, ligine katılan, sahiplik devri | Davetler / lig detayı |

Başarım ve sistem bildirimleri sadece uygulama içi listede kalır. Uygulama içi bildirim listesi her zaman dolar; push, kayıt veritabanına yazıldıktan sonra arka planda gider (FCM yavaşsa ya da hata verirse kupon sonuçlandırma etkilenmez). FCM'in "kayıtsız" dediği token'lar silinir. Bildirim izni ilk kupon onaylandıktan sonra bir açıklamayla istenir (Ayarlar'dan da açılabilir); uygulama açıkken gelen bildirim üstte banner olarak görünür.

### Kurulum

1. [Firebase Console](https://console.firebase.google.com) → proje oluştur.
2. **iOS uygulaması ekle**: Bundle ID = `mobile/app.json` → `ios.bundleIdentifier`. `GoogleService-Info.plist` dosyasını indir → `mobile/firebase/GoogleService-Info.plist`.
3. **APNs anahtarı**: Apple Developer → Certificates, Identifiers & Profiles → Keys → **+** → "Apple Push Notifications service (APNs)" → `.p8` indir. Firebase → Project settings → Cloud Messaging → Apple app configuration → **APNs Authentication Key** yükle (Key ID ve Team ID ile). App ID'de **Push Notifications** yeteneği açık olmalı.
4. **Android uygulaması ekle**: paket adı = `mobile/app.json` → `android.package`. `google-services.json` → `mobile/firebase/google-services.json`.
5. **Backend için servis hesabı**: Firebase → Project settings → Service accounts → **Generate new private key** → JSON dosyasını sunucuya koy → `FIREBASE_SERVICE_ACCOUNT_PATH=/yol/firebase-service-account.json` (proje id dosyadan okunur; istersen `FIREBASE_PROJECT_ID`). Bu dosya gizlidir, repoya ekleme.
6. Native projeyi yeniden üret ve çalıştır (Firebase dosyaları değişince de):

```bash
cd mobile && npx expo prebuild --clean
```

```bash
npm run ios
```

iOS simülatörü gerçek push almaz; deneme için gerçek iPhone gerekir (Android emülatöründe Google Play'li imaj çalışır). `mobile/firebase/` içinde dosya yoksa uygulama yine derlenir, sadece telefon bildirimleri kapalı olur. Backend açılışta `Push notifications via FCM, project ...` ya da `Push notifications disabled` yazar.

## Şifremi unuttum

Giriş ekranı → **Şifremi unuttum**: kullanıcı e-postasını girer, `POST /api/auth/password/forgot` 6 haneli bir kod gönderir (15 dk geçerli, sadece hash'i saklanır). Kod ve yeni şifre uygulamada girilir: `POST /api/auth/password/reset`.

- Cevap e-postanın kayıtlı olup olmadığını belli etmez (her zaman 204).
- Aynı hesaba 60 saniyede bir, saatte en fazla 5 kod; bir kod en fazla 5 yanlış denemeden sonra geçersiz olur. İki uç nokta da IP başına dakikalık sınıra tabidir.

## Hesap silme

Profil → Ayarlar → Hesap → **Hesabı sil** (App Store 5.1.1(v) ve Google Play veri silme şartı). Şifre onayıyla `POST /api/account/delete` çağrılır; işlem hemen ve kalıcıdır:

- Kuponlar, tahminler, krediler, rozetler, bildirimler, arkadaşlıklar, davetler ve lig üyelikleri silinir.
- Kullanıcı satırı anonimleştirilir ("Silinmiş kullanıcı #id", e-posta serbest kalır, şifre geçersiz olur); geçmiş sıralamalar bozulmaz.
- Sahibi olunan ligler en eski üyeye devredilir (bildirim gider), kimse yoksa lig kapatılır.
- Mağaza aboneliği **iptal edilmez**; uygulama silmeden önce bunu belirtip "Aboneliği yönet" bağlantısını gösterir.

## Sıralama

- Her aktif oyuncu global ligin üyesidir (kayıtta eklenir; V30 eski hesapları tamamlar).
- Sıralama uç noktası (`GET /api/leaderboard`) en fazla **ilk 100** oyuncuyu döndürür. Sıra: puan, eşitlikte önce üye olan.
- Her oyuncu kendi sırasını `GET /api/leaderboard/me` ile görür; 100'ün dışında olsa da canlı hesaplanır (ana sayfa, profil ve arkadaş profilindeki global sıra da aynı hesabı kullanır).

## Krediler

Herkes aynı kurallarla oynar (premium kredi vermez):

| Ne zaman | Ne kadar |
|---|---|
| Üye olunca | Global Lig'de 1000 |
| Özel ya da açık lige katılınca / lig oluşturunca | O ligde 1000 |
| Her pazartesi 00:00 (Türkiye saati) | Üyesi olunan her ligde +1000 |

Haftalık yükleme cüzdan ve hafta başına bir kez yapılır; sunucu pazartesi kapalıysa hafta içinde saatlik iş eksikleri tamamlar. Pazartesiden sonra açılan cüzdanlar ilk yüklemeyi sonraki pazartesi alır. Ayrılınan, kapatılan liglere ve silinen hesaplara yükleme yapılmaz. Kullanıcıya haftada bir bildirim gider. Elle tetikleme: `POST /api/internal/credits/weekly` (header `X-Internal-Key`).

Kupon kazanınca bahis + kazanılan puan krediye eklenir; iade/iptal olan kuponun kredisi geri verilir.

## Kupon kuralları

- Oranlar **sunucuda** saklanan değerlerden alınır; istemcinin gönderdiği oran sadece "oran değişti mi" kontrolü içindir. Fark varsa 409 döner.
- Sunulan marketler: Maç Sonucu, Çifte Şans, Alt/Üst (gol), Karşılıklı Gol, Doğru Skor, Asya Handikap. Hepsi **normal süre (90 dk)** skoruyla değerlendirilir; uzatma ve penaltılar sayılmaz.
- Sonuçlar: kazandı / kaybetti / iade (push, ör. Üst 2.0'da 2 gol) / void (iptal maç) / yarım kazandı-kaybetti (çeyrek çizgiler). İade ve void seçimler 1.00 oran sayılır; tamamı iade olan kupon kredisini geri alır.

## Gerçek para yok bilgisi ve yaş sınırı (18+)

- Kayıtta "18 yaşından büyüğüm" onayı zorunlu (`ageConfirmed`, backend `@AssertTrue`); kayıt formunun altında gerçek para olmadığı notu var.
- Her hesap ilk girişte bir kez "Gerçek para yok" bilgi ekranını görür; kabul `POST /api/account/disclaimer` ile saklanır (`/api/auth/me` → `disclaimerAccepted`).
- Ayarlar → **Hakkında ve kurallar**: kurallar, kredilerin sanal olduğu, Premium'un avantaj vermediği, kumar sorunu için destek, koşullar ve gizlilik linkleri.

Mağaza metinleri, yaş derecelendirme cevapları ve inceleme notları: [`docs/store/`](docs/store/README.md)

Detaylı IDE kurulumu: `docs/IDE_SETUP.md`  
MVP planı: `docs/MVP_PLAN.md`
