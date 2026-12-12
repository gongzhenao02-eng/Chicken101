#!/bin/bash
set -eu
cd "$(dirname "$0")"
export DKU_SERVER_ORIGIN="${DKU_SERVER_ORIGIN:-http://127.0.0.1:8080}"
exec Web/runtime/bin/java -Xmx1400m -cp 'Web/game/channels.jar:Web/game/DKU-Online.jar' Desktop25
