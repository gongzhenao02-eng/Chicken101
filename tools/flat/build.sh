#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
target="$PWD/build/flat"
mkdir -p "$target"/{site,game,classes,src}
java tools/Build.java
# Keep the baseline runnable. Restrict only the candidate display selector to planar modes.
sed 's/return values()\[(ordinal() + 1) % values().length\];/return this == OBLIQUE || this == PEDESTRIAN ? FLAT : values()[ordinal() + 1];/' desktop/src/CampusDepthMode.java >"$target/src/CampusDepthMode.java"
sed 's/journal.depthMode = CampusDepthMode.valueOf(p.getProperty("depthMode",journal.depthMode.name()))/journal.depthMode = CampusDepthMode.valueOf(p.getProperty("depthMode",journal.depthMode.name())).mapProjection()/' desktop/src/PlayerJournal.java >"$target/src/PlayerJournal.java"
javac --release 17 -encoding UTF-8 -cp dist/DKU-Online.jar -d "$target/classes" "$target"/src/*.java tools/flat/{Desktop25,FrameHost}.java
python3 tools/flat/bundle.py
bash tools/flat/classic.sh
