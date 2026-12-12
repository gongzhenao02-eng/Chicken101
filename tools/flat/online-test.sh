#!/bin/bash
# Keep the original cloud suite isolated and prepend the packaged channel classes
# for the desktop portal. Every account and database lives under a temporary home.
set -euo pipefail
cd "$(dirname "$0")/../.."
out="$1"
base="$(mktemp -d)"
mkdir -p "$base"/{dist,server/target,build/tests,tests}
cp "$out"/Web/game/{channels,DKU-Online}.jar "$base/dist/"
cp "$out/dku-campus-1.0.0.jar" "$base/server/target/"
cp tests/cloud-browser.cjs "$base/tests/"
javac --release 17 -cp "$base/dist/channels.jar:$base/dist/DKU-Online.jar" -encoding UTF-8 -d "$base/build/tests" tests/*.java
cd "$base"
python3 - <<'PY'
from pathlib import Path
p=Path('tests/cloud-browser.cjs')
s=p.read_text()
assert '["dist/DKU-Online.jar", "build/tests"]' in s
p.write_text(s.replace('["dist/DKU-Online.jar", "build/tests"]','["dist/channels.jar", "dist/DKU-Online.jar", "build/tests"]'))
PY
JAVA_HOME="$out/Web/runtime" DKU_TEST_DESKTOP_PORTAL=1 DKU_EVIDENCE_DIR="$out/evidence/community" node tests/cloud-browser.cjs
