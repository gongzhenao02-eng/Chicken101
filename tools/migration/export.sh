#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
dst="${1:-shared/pack}"
mkdir -p build/export build/empty-home "$dst"
javac -encoding UTF-8 -cp dist/DKU-Online.jar -d build/export tools/migration/{Export,LegacyDefaults}.java
java -Xmx1500m -Djava.awt.headless=true -Duser.home="$PWD/build/empty-home" -cp build/export:dist/DKU-Online.jar Export "$dst" 222483e5996a188b8d63902d278b85596330e137 "$(shasum -a 256 dku-online/assets/dku-campus.glb | cut -d' ' -f1)"
javac -encoding UTF-8 -cp build/export:dist/DKU-Online.jar -d build/export tools/migration/Ground.java
java -Xmx1200m -Djava.awt.headless=true -Duser.home="$PWD/build/empty-home" -cp build/export:dist/DKU-Online.jar Ground "$dst"
