#!/usr/bin/env bash
# Updates the server: backup, pull the latest main, rebuild and wait until the app is healthy.
# Run on the server:  bash ~/fincontrol/scripts/deploy.sh
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
[ -f .env ] || { echo "Falta o arquivo .env nesta pasta. Veja docs/HOSPEDAGEM.md (passo 6)."; exit 1; }
if docker compose ps --status running postgres | grep -q fincontrol-postgres; then
  bash scripts/backup.sh
fi
BEFORE=$(git rev-parse --short HEAD)
git pull --ff-only
AFTER=$(git rev-parse --short HEAD)
echo "Versão: $BEFORE -> $AFTER"
docker compose --profile app up -d --build --wait
docker image prune -f >/dev/null
curl -fsS http://127.0.0.1:8080/api/auth/status >/dev/null && echo "FinControl atualizado e respondendo."
