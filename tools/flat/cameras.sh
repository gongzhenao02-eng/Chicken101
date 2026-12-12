#!/bin/bash
set -eu
cd "$(dirname "$0")/../.."
dest="$1"
signals="$(mktemp -d)"
mkdir -p build/camera "$signals"/{web,godot} "$dest"/{web-cameras,godot-cameras}
javac -cp build/flat/game/DKU-Online.jar -d build/camera tools/flat/CameraAgent.java
printf 'Premain-Class: CameraAgent\n' >build/camera.mf
jar cfm build/camera.jar build/camera.mf -C build/camera .
JAVA_TOOL_OPTIONS="-javaagent:$PWD/build/camera.jar=$signals/web" DKU_TEST_HOME="$signals/home" node dku-online/server.mjs >build/camera-web.log 2>&1 & host=$!
trap 'kill "$host" 2>/dev/null || true' EXIT
sleep 1
kill -0 "$host"
node tools/flat/cameras.cjs "$signals/web" "$dest/web-cameras" "$dest/survey" >"$dest/web-pixels.tsv" & testpid=$!
JAVA_TOOL_OPTIONS="-javaagent:$PWD/build/camera.jar=$signals/godot" DKU_SIGNALS="$signals/godot" DKU_EVIDENCE="$dest/godot-cameras" "$GODOT" --always-on-top --path godot --script "$PWD/tools/flat/cameras.gd" >build/camera-godot.log 2>&1
node tools/flat/cameras.cjs "$signals/godot" "$dest/godot-cameras" "$dest/survey" compare >"$dest/godot-pixels.tsv"
wait "$testpid"
node tools/flat/cameras.cjs "" "$dest/desktop" "$dest/survey" compare >"$dest/desktop-pixels.tsv"
cat "$dest/"*-pixels.tsv
awk '$1!="scene"&&$4!=0{exit 1}' "$dest/"*-pixels.tsv
