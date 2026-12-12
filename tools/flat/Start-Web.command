#!/bin/bash
set -eu
cd "$(dirname "$0")"
export DKU_JAVA_HOME="$PWD/runtime"
export DKU_SERVER_ORIGIN="${DKU_SERVER_ORIGIN:-http://127.0.0.1:8080}"
export PORT="${PORT:-4173}"
echo "本机网页 · http://127.0.0.1:$PORT/    按 Control+C 停止"
if [ "${DKU_NO_OPEN:-0}" != 1 ]; then
 (sleep 1; open "http://127.0.0.1:$PORT/") &
fi
exec ./runtime-node/node ./site/server.mjs
