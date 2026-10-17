#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")"
mvn --batch-mode verify
docker compose --profile app up -d --build --wait
printf '\nFinControl está pronto: http://localhost:8080\n'
