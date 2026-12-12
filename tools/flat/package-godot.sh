#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
destination="$1"
runtime="$2"
app="$destination/DKU Online 2.5D.app"
mkdir -p "$destination"
bash tools/migration/desktop.sh macOS "$PWD/build/flat/godot.zip"
ditto -xk build/flat/godot.zip "$destination"
mkdir -p "$app/Contents/Resources/campus/game"
cp build/flat/game/DKU-Online.jar build/flat/online/channels.jar "$app/Contents/Resources/campus/game/"
ditto "$runtime" "$app/Contents/Resources/campus/runtime"
codesign --force --sign - "$app"
codesign --verify "$app"
