#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
root="$PWD/build/native"
mkdir -p "$root"
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
printf 'Base %s, %s, %s, %s\n' "$(git rev-parse --short HEAD)" "$(python3 --version)" "$(node --version)" "$(godot --version)"
python3 tools/native/build.py
python3 tools/doors/registry.py
node tests/doors/import.mjs
node tests/journey/roles.mjs
node tests/journey/routes.mjs
cp tests/journey/route.gd "$root/app/check-route.gd"
python3 tests/language/audit.py
python3 tests/letters/content.py
python3 tests/cast/check.py
node tests/doors/probes.mjs | tee "$root/doors.log"
cp tests/doors/probes.gd tests/cast/transitions.gd "$root/app/"
node tests/cast/measure.mjs | tee "$root/stride.log"
node tests/language/check.mjs | tee "$root/language.log"
node tests/language/gate.mjs | tee "$root/gate.log"
python3 tests/native/visitor_test.py
for script in dku-online/native/*.mjs dku-online/native/sw.js; do node --check "$script"; done
for script in model replay save offline orbit travel elements atelier moments lookouts passage; do node "tests/native/$script.mjs" | tee "$root/$script.log"; done
cp tests/native/{replay,smoke,orbit_test,travel_test,elements_test,atelier_test,moments_test,lookouts_test,passage_test,solo,framing}.gd "$root/app/"
cp tests/cast/stride.gd "$root/app/"
engine=$(command -v godot)
mkdir "$tmp/empty"
function engine_test() {
  local name="$1"
  shift
  local log="$root/$name.log"
  env -u JAVA_HOME -u JDK_HOME PATH="$tmp/empty" HOME="$tmp" XDG_DATA_HOME="$tmp" XDG_CONFIG_HOME="$tmp" "$engine" --headless "$@" >"$log" 2>&1 || { tail -30 "$log";return 1; }
  if grep -E '(^ERROR:|SCRIPT ERROR:|FAIL )' "$log"; then return 1; fi
  grep -E 'LANGUAGE GATE|READY|replays|recovery OK|mesh nodes|skeleton routes|Godot directional|Godot outbound|Godot Top1|same door|PASS 12 Godot' "$log"
}
engine_test probes --path "$root/app" -s probes.gd
engine_test navigation --path "$root/app" -s check-route.gd
grep -q "Godot outbound and return 144" "$root/navigation.log"

engine_test elements-godot --path "$root/app" -s elements_test.gd
(tmp="$tmp/atelier"; mkdir -p "$tmp"; engine_test atelier-godot --path "$root/app" -s atelier_test.gd)
engine_test travel-godot --path "$root/app" -s travel_test.gd
engine_test replay-godot --path "$root/app" -s replay.gd
engine_test moments-godot --path "$root/app" -s moments_test.gd
(tmp="$tmp/gallery"; mkdir -p "$tmp"; engine_test gallery --path "$root/app" -s lookouts_test.gd)
grep -q "PASS Godot gallery" "$root/gallery.log"
(tmp="$tmp/passage"; mkdir -p "$tmp"; engine_test passage-godot --path "$root/app" -s passage_test.gd)
grep -q "PASS Godot 22 assisted" "$root/passage-godot.log"
(tmp="$tmp/solo"; mkdir -p "$tmp"; engine_test solo --path "$root/app" -s solo.gd)
grep -q "PASS 12 Godot route cards" "$root/solo.log"
grep -q "PASS Godot lap directions" "$root/solo.log"
grep -q "PASS 12 Godot campus views" "$root/moments-godot.log"
engine_test stride-godot --path "$root/app" -s stride.gd
grep -q "PASS 48 Godot skeleton routes" "$root/stride-godot.log"
(tmp="$tmp/orbit"; mkdir -p "$tmp"; engine_test orbit-godot --path "$root/app" -s orbit_test.gd)
grep -q "PASS orbit mouse" "$root/orbit-godot.log"
(tmp="$tmp/framing"; mkdir -p "$tmp"; engine_test framing-godot --path "$root/app" -s framing.gd)
engine_test cold --path "$root/app" --quit-after 3
grep -q 'LANGUAGE GATE' "$root/cold.log"
engine_test smoke --path "$root/app" -s smoke.gd
grep -q 'recovery OK' "$root/smoke.log"
(tmp="$tmp/transitions"; mkdir -p "$tmp"; engine_test transitions --path "$root/app" -s transitions.gd)
python3 tools/native/package.py
python3 tests/living24/check.py 26
python3 tests/native/landscape.py
engine_test desktop --path "$root/desktop" --quit-after 3
grep -q 'READY' "$root/desktop.log"
grep -q 'Ground UV2 overrides 2' "$root/desktop.log"
HOME="$tmp" XDG_DATA_HOME="$tmp" "$engine" --headless --path "$root/desktop" --import >"$root/editor.log" 2>&1
HOME="$tmp" XDG_DATA_HOME="$tmp" "$engine" --headless --path "$root/desktop" --export-pack Linux "$root/release/DKU-Native-26.pck" >"$root/export-pack.log" 2>&1
engine_test pck --main-pack "$root/release/DKU-Native-26.pck" --quit-after 3
grep -q 'READY' "$root/pck.log"
python3 tools/native/matrix.py
git -c core.whitespace=cr-at-eol diff --check
