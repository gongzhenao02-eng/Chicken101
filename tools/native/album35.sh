#!/usr/bin/env bash
# Generate an optional local album. The tracked gallery is left untouched.
set -euo pipefail
cd "$(dirname "$0")/../.."
out="$PWD/build/native/album35"
test -f build/native/app/project.godot
mkdir "$out" || { echo "Please move your previous album before another capture."; exit 1; }
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/app" "$work/profile"
cp -R build/native/app/. "$work/app"
cp tests/native/lookout_album.gd "$work/app/"
HOME="$work/profile" XDG_DATA_HOME="$work/profile" godot --audio-driver Dummy \
    --path "$work/app" --resolution 1440x900 -s lookout_album.gd -- "$out"
test "$(find "$out" -name '*.webp' | wc -l)" -eq 20
echo "Local gallery is ready. To update your local working copy and rebuild:"
echo 'cp build/native/album35/*.webp dku-online/src/native/gallery/'
echo 'bash tools/native/verify.sh'
