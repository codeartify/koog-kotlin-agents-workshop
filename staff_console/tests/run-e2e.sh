#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

stack=(docker compose -f ../compose.e2e.yml)
trap '"${stack[@]}" down --volumes' EXIT
"${stack[@]}" up --build --detach
# Wait for the full path through nginx, Spring and PostgreSQL.
curl --fail --silent --show-error --retry 60 --retry-all-errors --retry-delay 2 \
  --max-time 5 http://127.0.0.1:14200/api/transformations/catalog >/dev/null
npm run e2e
