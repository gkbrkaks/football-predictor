# "Google ile devam et" kurulumu

Uygulama ve sunucu hazır. Google kimlikleri girilene kadar Google düğmesi gizli kalır;
misafir modu ve e-posta ile kayıt bu sürede çalışmaya devam eder.

## 1. Google Cloud'da OAuth izin ekranı

1. https://console.cloud.google.com adresine gir. Play Console'a bağlı projeyi seç
   (yoksa yeni proje oluştur: `NinetyDuel`).
2. **APIs & Services → OAuth consent screen** (Google Auth Platform → Branding).
   - User type: **External**
   - App name: `NinetyDuel`, destek e-postası, logo (isteğe bağlı)
   - App domain: `https://ninetyduel.com`, gizlilik: `https://ninetyduel.com/privacy/`,
     şartlar: `https://ninetyduel.com/terms/`
   - Authorized domain: `ninetyduel.com`
   - Scopes: yalnızca `openid`, `email`, `profile` (hassas izin yok, Google incelemesi gerekmez)
3. **Audience → Publish app** ile durumu "In production" yap. Testing'de kalırsa yalnızca
   eklediğin test kullanıcıları giriş yapabilir.

## 2. OAuth istemci kimlikleri (Credentials → Create credentials → OAuth client ID)

| Tür | Ayar | Ne için |
|---|---|---|
| **Web application** | Authorized JavaScript origins: `https://ninetyduel.com` | Sunucunun doğruladığı ana kimlik; web uygulaması ve Android bunu kullanır |
| **Android** | Package: `com.ninetyduel.app`, SHA-1: **Play App Signing** sertifikası | Play'den indirilen uygulama |
| **Android** (ikinci) | Package aynı, SHA-1: **Upload key** sertifikası | Kendi derlediğin / iç test APK'ları |
| iOS (sonra) | Bundle ID: `com.ninetyduel.app` | Apple sürümü çıkınca |

SHA-1 değerleri: Play Console → uygulama → **Test ve yayınla → Uygulama bütünlüğü →
Uygulama imzalama**. "Uygulama imzalama anahtarı sertifikası" ve "Yükleme anahtarı
sertifikası" altındaki SHA-1'leri kopyala. (EAS ile derlediğin için yükleme anahtarı
`eas credentials -p android` komutunda da görünür.)

**Dikkat (anahtar yükseltmesi):** Play'de imzalama anahtarı yükseltildiyse ("Kuantum uyumlu",
"Önceki uygulama imzalama anahtarları") telefonlara kurulan uygulama hâlâ eski anahtarla imzalı olabilir.
Uygulama imzalama sayfasında **Sertifikaları indir** ile dosyaları indir ve hepsinin SHA-1'ini kaydet:

```
openssl x509 -in deployment_cert.der -inform DER -noout -fingerprint -sha1
```

NinetyDuel'de kullanılan: `60:67:BF:EB:E8:79:89:BC:93:50:6E:4B:8F:F7:9D:EA:F5:F5:12:33` (deployment_cert),
ayrıca yeni anahtarın `CA:09:...:AF:8C` ve `D3:98:...:37:5D` değerleri. Eksik SHA-1 → Android'de `DEVELOPER_ERROR`.
SHA-1'leri Firebase → Proje ayarları → Android uygulaması → SHA certificate fingerprints'e eklemek en kolayı.

Android istemcilerinden kimlik kopyalamana gerek yok: Google, paket adı + SHA-1 ile
eşleştirir. Uygulamaya ve sunucuya **Web** istemci kimliği girilir.

## 3. Kimliği uygulamaya ve sunucuya gir

Web istemci kimliği gizli değildir (uygulamanın içinde görünür), bu yüzden repoda durabilir.

- `mobile/eas.json` → `build.base.env.EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID`
- Sunucuda `deploy/.env`:

  ```
  GOOGLE_SIGNIN_CLIENT_IDS=<web istemci kimliği>
  ```

  Sonra: `cd /opt/football-predictor/deploy && docker compose up -d`

- Web uygulamasını yeniden üret: `cd mobile && ./scripts/build-web.sh` ve `site/app`'i commit et.
- Yeni Android derlemesi al (`eas build -p android --profile production`) ve Play'e yükle.

## 4. iOS (Apple sürümünde)

iOS istemcisini oluşturduktan sonra derlemede iki değişken gerekir:

- `EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID=<ios istemci kimliği>`
- `GOOGLE_IOS_URL_SCHEME=com.googleusercontent.apps.<kimliğin baş kısmı>`

İkisi de yoksa iOS'ta Google düğmesi gösterilmez. Apple kuralı gereği Google ile giriş
sunan bir uygulama "Sign in with Apple" da sunmalıdır; bu, Apple sürümünden önce eklenmeli.

## Nasıl çalışır

- Uygulama Google'dan bir kimlik jetonu (ID token) alır ve `POST /api/auth/google` ile sunucuya yollar.
- Sunucu jetonu Google'a doğrulatır (`aud` kimliklerimizden biri olmalı, e-posta doğrulanmış olmalı).
- Bu Google hesabı ya da aynı e-posta ile bir hesap varsa giriş yapılır (e-posta hesabı Google'a bağlanır).
- Yoksa uygulama kullanıcı adı önerisini ve 18+ / şartlar onayını gösterir; `POST /api/auth/google/complete` hesabı açar.
- Kullanıcı adı sonradan Ayarlar'dan 30 günde bir değiştirilebilir.
- Yönetici sayfasında her kullanıcının kayıt yöntemi (E-posta / Google) görünür.
