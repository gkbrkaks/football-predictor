#!/usr/bin/env bash
# Günlük veritabanı yedeği: /opt/ninetyduel-backups/ninetyduel-YYYY-MM-DD_HHMM.sql.gz, 14 gün saklanır.
# cron (root):  15 4 * * * /opt/football-predictor/deploy/backup.sh >> /var/log/ninetyduel-backup.log 2>&1
set -euo pipefail
DIR=/opt/ninetyduel-backups
KEEP_DAYS=14
mkdir -p "$DIR"
cd "$(dirname "$0")"
FILE="$DIR/ninetyduel-$(date +%F_%H%M).sql.gz"
docker compose exec -T postgres pg_dump -U ninetyduel -d ninetyduel --no-owner | gzip -9 > "$FILE.tmp"
mv "$FILE.tmp" "$FILE"
find "$DIR" -name 'ninetyduel-*.sql.gz' -mtime +"$KEEP_DAYS" -delete
echo "$(date -Is) backup ok: $FILE ($(du -h "$FILE" | cut -f1))"
