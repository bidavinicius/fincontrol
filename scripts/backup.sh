#!/usr/bin/env bash
# Daily PostgreSQL backup. Keeps the last 14 dumps in ~/fincontrol-backups (outside the Git checkout).
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
DIR="${FINCONTROL_BACKUP_DIR:-$HOME/fincontrol-backups}"
mkdir -p "$DIR" && chmod 700 "$DIR"
FILE="$DIR/fincontrol-$(date +%Y%m%d-%H%M%S).dump"
docker compose exec -T postgres pg_dump -U fincontrol -d fincontrol -Fc > "$FILE.partial"
mv "$FILE.partial" "$FILE"
chmod 600 "$FILE"
ls -1t "$DIR"/fincontrol-*.dump | tail -n +15 | xargs -r rm --
echo "Backup salvo em $FILE"
