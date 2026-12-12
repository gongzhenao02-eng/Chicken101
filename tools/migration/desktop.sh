#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
if [ -z "${GODOT:-}" ]; then
 for a in /Applications/Godot.app "$HOME/Downloads/Godot.app"; do if [ -x "$a/Contents/MacOS/Godot" ];then GODOT="$a/Contents/MacOS/Godot";break;fi;done
fi
GODOT="${GODOT:-godot}"
platform="${1:-macOS}"
dest="${2:-$PWD/build/DKU Online.zip}"
mkdir -p "$(dirname "$dest")"
"$GODOT" --version
"$GODOT" --headless --path godot --import
if [ -n "${DKU_TEMPLATES:-}" ];then
 cp godot/export_presets.cfg build/export_presets.saved
 trap 'cp build/export_presets.saved godot/export_presets.cfg' EXIT
 python3 - <<'PY'
import os,pathlib
p=pathlib.Path('godot/export_presets.cfg')
root=pathlib.Path(os.environ['DKU_TEMPLATES']).resolve()
s=p.read_text()
for f in ['macos.zip','windows_release_x86_64.exe']:
 s=s.replace('custom_template/release=""','custom_template/release="'+str(root/f)+'"',1)
p.write_text(s)
PY
fi
"$GODOT" --headless --path godot --export-release "$platform" "$dest"
