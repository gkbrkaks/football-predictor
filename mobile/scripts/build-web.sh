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
rm -rf "$OUT"
npx expo export --platform web --output-dir "$OUT" --clear
rm -f "$OUT/metadata.json"
# Türkçe sayfa, arama motorlarına kapalı (tanıtım sayfası ninetyduel.com'da)
sed -i.bak -e 's/<html lang="en">/<html lang="tr">/' \
  -e 's#<title>NinetyDuel</title>#<title>NinetyDuel</title>\n    <meta name="robots" content="noindex" />#' "$OUT/index.html"
rm -f "$OUT/index.html.bak"
echo "Web build hazır: site/app"
