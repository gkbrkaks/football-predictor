#!/bin/bash
set -e

echo "==> Xcode yolu ayarlanıyor..."
sudo xcode-select -s /Applications/Xcode.app/Contents/Developer

echo "==> Xcode lisansı (gerekirse)..."
sudo xcodebuild -license accept 2>/dev/null || true

echo "==> Watchman..."
if ! command -v watchman &>/dev/null; then
  brew install watchman
fi

echo "==> Node 18..."
source ~/.nvm/nvm.sh
nvm use 18

echo "==> Hazır. Simülatörde başlatmak için:"
echo "    cd $(dirname "$0")"
echo "    npm run ios"
