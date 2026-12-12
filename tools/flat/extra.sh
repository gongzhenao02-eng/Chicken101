#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
dest="$1";main="$2";app="$3"
export DKU_SUPPLEMENT=1
mkdir -p build/camera "$dest"/{survey,desktop}
javac --release 17 -cp build/flat/game/DKU-Online.jar -d build/camera tools/flat/CameraAgent.java
printf 'Premain-Class: CameraAgent\n' >build/camera.mf
jar cfm build/camera.jar build/camera.mf -C build/camera .
DKU_CAPTURE_PANEL=1 java -Dsun.java2d.uiScale=1 "-javaagent:$PWD/build/camera.jar=$dest/survey" -jar "$main"
DKU_CAPTURE_PANEL=1 JAVA_TOOL_OPTIONS="-Dsun.java2d.uiScale=1 -javaagent:$PWD/build/camera.jar=$dest/desktop" "$app/Contents/MacOS/DKU Online 2.5D"
bash tools/flat/cameras.sh "$dest"
