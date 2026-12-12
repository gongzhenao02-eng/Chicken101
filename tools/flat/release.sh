#!/bin/bash
# macOS / arm64. Supply an unused destination, JDK 21, Maven, Node with its license and matching Godot templates.
set -euo pipefail
cd "$(dirname "$0")/../.."
out="${1:?supply a new absolute output path}"
[[ "$out" = /* && ! -e "$out" && -f "${NODE_LICENSE:?set NODE_LICENSE}" ]] || exit 1
mkdir -p "$out/Web"/{game,runtime-node}
bash tools/flat/build.sh
bash tools/flat/runtime.sh "$out/Web/runtime"
cp -R build/flat/site "$out/Web/"
cp build/flat/game/DKU-Online.jar build/flat/online/channels.jar "$out/Web/game/"
cp "$(command -v node)" "$out/Web/runtime-node/node"
cp "$NODE_LICENSE" "$out/Web/runtime-node/LICENSE"
cp tools/flat/Start-Web.command "$out/Web/"
cp tools/flat/Start-{Community,Desktop-Online,Godot-Online,Web-Online}.command "$out/"
chmod +x "$out/"*.command "$out/Web/Start-Web.command"
mkdir -p build/flat/transfer
javac --release 17 -encoding UTF-8 -cp build/flat/game/DKU-Online.jar -d build/flat/transfer tools/flat/SavePort.java
jar cf "$out/Web/game/transfer.jar" -C build/flat/transfer .
bash tools/flat/mac.sh "$out"
ditto -c -k --keepParent "$out/DKU Online 2.5D.app" "$out/DKU-Online-2.5D-macOS-arm64.zip"
bash tools/flat/package-godot.sh "$out/Godot" "$out/Web/runtime"
mvn -f server/pom.xml clean package
cp server/target/dku-campus-1.0.0.jar "$out/"
cp migration/V1.md "$out/使用说明.md"
