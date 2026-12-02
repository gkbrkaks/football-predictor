# Mobile — Hızlı Başlangıç

## 1. Backend çalışıyor olmalı

```bash
curl http://localhost:8080/api/matches?status=SCHEDULED
```

## 2. Node 22 (nvm) ve Java 17

```bash
cd ~/football-predictor/mobile
nvm install 22 && nvm alias default 22 && nvm use 22
```

Android derlemesi için Java 17 gerekir (`export JAVA_HOME=$(/usr/libexec/java_home -v 17)`).
Uygulama Expo SDK 58 (React Native 0.88, yeni mimari) kullanır; iOS derlemesi Xcode 26 ister.

## 3. Watchman (Metro için gerekli)

```bash
brew install watchman
```

`EMFILE: too many open files` hatası alırsan Watchman şart.

## 4. Bağımlılıklar

```bash
npm install
```

## 5. Simülatörde çalıştır (telefon / QR yok)

### iOS Simulator (Mac)

**Gereksinim:** App Store'dan **Xcode** kurulu olmalı (sadece Command Line Tools yetmez).

```bash
nvm use 18
cd /Users/gokberkaksakalli/football-predictor/mobile

# Yol A — Hızlı: Simulator + Expo Go (simülatör içinde)
npm run ios

# Yol B — Native build: Expo Go gerekmez
npm run ios:sim
```

İlk `ios:sim` çalıştırması `ios/` klasörü oluşturur ve derleme birkaç dakika sürebilir.

### Android Emulator

**Gereksinim:** Android Studio + bir AVD (sanal cihaz) açık olmalı.

```bash
nvm use 18
npm run android        # Expo Go ile emülatörde
# veya
npm run android:sim    # native build
```

API adresi simülatörde otomatik: iOS `localhost`, Android `10.0.2.2` (`src/config.ts`).

## API adresi

| Ortam | URL |
|-------|-----|
| iOS simülatör | `http://localhost:8080/api` |
| Android emülatör | `http://10.0.2.2:8080/api` |
| Fiziksel cihaz | `http://<MAC-IP>:8080/api` |

Fiziksel cihaz için:

```bash
EXPO_PUBLIC_API_URL=http://192.168.x.x:8080/api npx expo start --offline
```

Mac IP: `ipconfig getifaddr en0`
