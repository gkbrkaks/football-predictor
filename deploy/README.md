# Canlı sunucu kurulumu

Tek sunucu: Ubuntu 24.04, Docker Compose ile üç konteyner:

| Konteyner | Görev | Dışarı açık mı |
|---|---|---|
| `caddy` | `https://api.ninetyduel.com` → API, Let's Encrypt sertifikası | 80, 443 |
| `api` | NinetyDuel Spring Boot API (`backend/`) | Hayır (sadece Caddy) |
| `postgres` | PostgreSQL 16, veri `pgdata` volume'ünde | Hayır |

Web sitesi (`ninetyduel.com`) bu sunucuda değil, Cloudflare Workers'ta (`wrangler.jsonc`).

## Ön koşullar
- Cloudflare DNS: `api` için **A** kaydı → sunucu IPv4, **Proxy status: DNS only** (gri bulut).
- Hetzner firewall: gelen TCP 22, 80, 443.

## 1. Sunucuyu hazırla (bir kez)
```bash
ssh root@SUNUCU_IP
apt update && apt -y upgrade
curl -fsSL https://get.docker.com | sh
# 2 GB swap: derleme sırasında bellek sıkışmasın
fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
echo '/swapfile none swap sw 0 0' >> /etc/fstab
```

## 2. Repoyu çek (GitHub deploy key, sadece okuma)
```bash
ssh-keygen -t ed25519 -f ~/.ssh/github_deploy -N "" -C "ninetyduel-prod"
cat ~/.ssh/github_deploy.pub
```
Çıkan satırı GitHub → `gkbrkaks/football-predictor` → Settings → Deploy keys → Add deploy key (Allow write access **kapalı**) olarak ekle. Sonra:
```bash
printf 'Host github.com\n  IdentityFile ~/.ssh/github_deploy\n  IdentitiesOnly yes\n' >> ~/.ssh/config
git clone git@github.com:gkbrkaks/football-predictor.git /opt/football-predictor
```

## 3. Gizli ayarlar
```bash
cd /opt/football-predictor/deploy
cp .env.example .env && chmod 600 .env
for k in DB_PASSWORD JWT_SECRET INTERNAL_API_KEY; do
  sed -i "s|^$k=.*|$k=$(openssl rand -base64 48 | tr -d '\n/+=')|" .env
done
mkdir -p secrets && chown 10001:10001 secrets && chmod 700 secrets   # API konteyneri uid 10001 ile okur
nano .env    # API_FOOTBALL_KEY, SMTP_* gibi değerleri doldur
```
`DB_PASSWORD` ilk açılıştan sonra değiştirilmez (veritabanı o şifreyle oluşur). `JWT_SECRET` değişirse herkes yeniden giriş yapar.
Firebase / Apple / Google anahtar dosyaları `deploy/secrets/` altına konur, `.env`'de `/secrets/...` yoluyla verilir. Dosya ekledikten sonra: `chown -R 10001:10001 secrets && chmod 600 secrets/*` (API konteyneri uid 10001 ile çalışır).

## 4. Başlat
```bash
docker compose up -d --build
docker compose logs -f api      # "=== API ready" görünce Ctrl+C
curl https://api.ninetyduel.com/actuator/health
```

## 5. Günlük yedek
```bash
(crontab -l 2>/dev/null; echo "15 4 * * * /opt/football-predictor/deploy/backup.sh >> /var/log/ninetyduel-backup.log 2>&1") | crontab -
/opt/football-predictor/deploy/backup.sh     # bir kez elle dene
```
Yedekler `/opt/ninetyduel-backups/` altında 14 gün tutulur. Hetzner'in sunucu yedeği de açık.
Geri yükleme (boş bir veritabanına):
```bash
gunzip -c /opt/ninetyduel-backups/DOSYA.sql.gz | docker compose exec -T postgres psql -U ninetyduel -d ninetyduel
```

## Güncelleme
```bash
cd /opt/football-predictor && git pull && cd deploy && docker compose up -d --build
```
Veritabanı değişikliklerini Flyway açılışta kendisi uygular.

## Veritabanına bilgisayardan bakmak (IntelliJ / DBeaver)
PostgreSQL sadece sunucunun içinde (`127.0.0.1:5432`) dinler; internete kapalıdır. Bağlantı SSH tüneliyle kurulur:
- IntelliJ → Database → + → PostgreSQL: Host `127.0.0.1` (localhost değil: sunucuda IPv6 ::1 çözülebilir), Port `5432`, User `ninetyduel`, Database `ninetyduel`,
  Password = sunucudaki `.env`'de `DB_PASSWORD`.
- SSH/SSL sekmesi → Use SSH tunnel: Host `SUNUCU_IP`, User `root`, Key pair `~/.ssh/id_ed25519`.
- Ya da terminalden: `ssh -N -L 15432:127.0.0.1:5432 root@SUNUCU_IP`, sonra `localhost:15432`'ye bağlan.
Canlı veritabanıdır: bağlantıyı Read-only işaretle, elle değişiklikten önce `./backup.sh` çalıştır.

## Sık kullanılanlar
```bash
docker compose ps                          # durum
docker compose logs --tail 200 api         # son loglar
docker compose restart api                 # API'yi yeniden başlat
docker compose exec postgres psql -U ninetyduel ninetyduel   # veritabanı
# iç uç noktalar (dışarıya kapalı): örn. haftalık krediyi elle tetikle
docker compose exec caddy wget -qO- --post-data= --header "X-Internal-Key: $(grep ^INTERNAL_API_KEY= .env | cut -d= -f2)" http://api:8080/api/internal/credits/weekly
```
