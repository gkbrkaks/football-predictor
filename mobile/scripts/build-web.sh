#!/usr/bin/env bash
# Web sürümünü üretip ninetyduel.com/app altında yayınlanacak şekilde site/app klasörüne yazar.
# Cloudflare'de derleme adımı yok: bu betiği çalıştırıp site/app değişikliklerini commit etmek gerekir.
#   cd mobile && ./scripts/build-web.sh
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=../site/app
export EXPO_PUBLIC_API_URL=https://api.ninetyduel.com/api
export EXPO_PUBLIC_TERMS_URL=https://ninetyduel.com/terms/
export EXPO_PUBLIC_PRIVACY_URL=https://ninetyduel.com/privacy/
export EXPO_PUBLIC_APPLE_APP_ID=6841824385
export EXPO_PUBLIC_WEB_APP_URL=https://ninetyduel.com/app
# "Google ile devam et": Google Cloud web istemci kimliği (eas.json ile aynı). Boşsa düğme gizlenir.
export EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID="${EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID:-$(node -p "require('./eas.json').build.base.env.EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID || ''")}"
rm -rf "$OUT"
npx expo export --platform web --output-dir "$OUT" --clear
rm -f "$OUT/metadata.json"
# Türkçe sayfa, arama motorlarına kapalı (tanıtım sayfası ninetyduel.com'da)
sed -i.bak -e 's/<html lang="en">/<html lang="tr">/' \
  -e 's#<title>NinetyDuel</title>#<title>NinetyDuel</title>\n    <meta name="robots" content="noindex" />#' "$OUT/index.html"
rm -f "$OUT/index.html.bak"
# Cloudflare, dosya yolundaki "@" işaretini %40'a çevirip sonsuz yönlendirmeye giriyor:
# node_modules/@paket klasörlerini node_modules/_paket yap ve JS'teki yolları güncelle.
for d in "$OUT"/assets/node_modules/@*; do [ -d "$d" ] && mv "$d" "$(dirname "$d")/_$(basename "$d" | cut -c2-)"; done
find "$OUT/assets" -name '*@[0-9]x.*' -delete
for js in "$OUT"/_expo/static/js/web/*.js; do sed -i.bak 's#/assets/node_modules/@#/assets/node_modules/_#g' "$js" && rm -f "$js.bak"; done
# İçerik değiştiği için dosya adlarını yeni içeriğe göre yeniden üret (uzun önbellek sorunu olmasın)
for js in "$OUT"/_expo/static/js/web/*.js; do
  old=$(basename "$js"); new="${old%-*}-$(md5sum "$js" | cut -c1-32).js"
  [ "$old" = "$new" ] && continue
  mv "$js" "$(dirname "$js")/$new"
  grep -rl "$old" "$OUT/index.html" "$OUT"/_expo/static/js/web/*.js | xargs sed -i.bak "s#$old#$new#g"
  find "$OUT" -name '*.bak' -delete
done
echo "Web build hazır: site/app"
