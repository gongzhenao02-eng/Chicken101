#!/bin/bash
set -eu
here="$(cd "$(dirname "$0")" && pwd)"
data="${DKU_DATA_DIR:-$HOME/Library/Application Support/DKU Campus V1}"
mkdir -p "$data"
cd "$data"
exec "$here/Web/runtime/bin/java" -jar "$here/dku-campus-1.0.0.jar" --server.address=127.0.0.1
