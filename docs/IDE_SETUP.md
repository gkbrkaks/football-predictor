# IDE'den Çalıştırma Rehberi

Terminal yerine IntelliJ (backend) + Cursor (mobile) ile geliştirme.

---

## 1. IntelliJ IDEA — Backend

### Projeyi aç

1. IntelliJ → **Open**
2. Klasör: `/Users/gokberkaksakalli/football-predictor/backend`
3. Maven import bitsin (JDK **21** seç)

### Çalıştır

1. Üst menüden run config: **Football Predictor API (dev)**
   - Yoksa: `FootballPredictorApplication` → sağ tık → **Run**
   - **Edit Configurations** → **Active profiles:** `dev`
2. Yeşil ▶ butonu

Başarılı log: `Started FootballPredictorApplication` + `Demo round ready: phase=BETTING`

API: http://localhost:8080

---

## 2. Cursor — Mobile (Frontend)

### Projeyi aç

**File → Open Folder** → `/Users/gokberkaksakalli/football-predictor`

(Monorepo: hem `backend` hem `mobile` görünür.)

### İlk kurulum (bir kez)

Terminal panelinde:

```bash
cd mobile
nvm use 18
npm install
```

### Çalıştır (Run and Debug)

1. Sol panel → **Run and Debug** (⇧⌘D)
2. Seç: **Mobile: Expo (iOS Simulator)**
3. ▶ **Start Debugging**

Alternatif: `mobile` klasöründe terminal → `npx expo start` → `i` tuşu.

---

## 3. Veritabanını Görme

`dev` profili **H2 dosya tabanlı** DB kullanır (`backend/.data/`).

### Yöntem A — Tarayıcı (en kolay)

Backend çalışırken:

1. http://localhost:8080/h2-console
2. Ayarlar:

| Alan | Değer |
|------|--------|
| JDBC URL | `jdbc:h2:file:./.data/football_predictor` |
| User | `sa` |
| Password | *(boş)* |

3. **Connect** → tablolar: `users`, `matches`, `predictions`, `demo_round_state`, vb.

### Yöntem B — IntelliJ Database penceresi

1. **View → Tool Windows → Database**
2. **+** → **Data Source** → **H2**
3. **URL:** `jdbc:h2:file:/Users/gokberkaksakalli/football-predictor/backend/.data/football_predictor`
4. User: `sa`, Password: boş
5. **Test Connection** → **OK**

> Backend çalışırken bağlan. `AUTO_SERVER=TRUE` sayesinde IDE ve uygulama aynı anda bağlanabilir.

### Yöntem C — PostgreSQL (Docker)

```bash
cd /Users/gokberkaksakalli/football-predictor
docker compose up -d
```

IntelliJ Database → PostgreSQL:

| Alan | Değer |
|------|--------|
| Host | `localhost` |
| Port | `5432` |
| Database | `football_predictor` |
| User / Password | `postgres` / `postgres` |

Bu durumda backend'i **`dev` profili olmadan** çalıştır (varsayılan `application.yml`).

---

## 4. Önerilen günlük akış

```
1. IntelliJ  → ▶ Football Predictor API (dev)
2. Cursor    → ▶ Mobile: Expo (iOS Simulator)
3. H2 Console veya IntelliJ Database → veriyi izle
4. Simülatörde uygulamayı test et
```

---

## Sık sorunlar

| Sorun | Çözüm |
|-------|--------|
| IntelliJ JDK hatası | Project Structure → SDK **21** |
| H2 bağlanamıyor | Önce backend'i başlat |
| Expo Node hatası | `nvm use 18` |
| Port 8080 dolu | Eski backend sürecini durdur |
| Demo tur takıldı | `curl -X POST http://localhost:8080/api/demo/reset` |
