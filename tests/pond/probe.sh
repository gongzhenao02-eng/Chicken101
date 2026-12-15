#!/usr/bin/env bash
set -euo pipefail
python3 tools/db/dialect.py --check
bash tools/db/run.sh check postgres
tmp=$(mktemp -d)
java -jar server/target/dku-campus-1.0.0.jar --spring.profiles.active=postgres --server.port=18921 >"$tmp/server.log" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true; wait "$pid" || true; rm -rf -- "$tmp"' EXIT
for i in {1..90}; do
  if curl --fail --silent http://127.0.0.1:18921/api/me > "$tmp/me"; then
    python3 -c 'import json,sys;assert json.load(open(sys.argv[1]))["csrf"]' "$tmp/me"
    echo 'PASS PostgreSQL startup and anonymous session'
    exit 0
  fi
  kill -0 "$pid"
  sleep 1
done
exit 1
