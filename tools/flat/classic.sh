#!/bin/bash
# Compile main from the checked-in source delta. Only the opt-in community launcher
# prepends the feature code. Data, music, artwork and bridge code are shared.
set -euo pipefail
cd "$(dirname "$0")/../.."
build="$(mktemp -d)"
mkdir -p "$build"/{src,classes} build/flat/online
cp desktop/src/*.java "$build/src/"
(cd "$build/src" && patch -s -f -E -p1 < "$OLDPWD/tools/flat/main.diff")
cp build/flat/src/{CampusDepthMode,PlayerJournal}.java "$build/src/"
javac -encoding UTF-8 --release 17 -d "$build/classes" "$build/src/"*.java tools/flat/{Desktop25,FrameHost}.java
python3 - "$build/classes" <<'PY'
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import sys
classes=Path(sys.argv[1])
output=Path("build/flat/game/DKU-Online.jar")
with ZipFile(output) as channels,ZipFile("build/flat/online/channels.jar","w",ZIP_DEFLATED) as extras,ZipFile(output.with_suffix(".tmp"),"w",ZIP_DEFLATED) as main:
    for name in channels.namelist():
        if not name.endswith(".class"):main.writestr(channels.getinfo(name),channels.read(name))
        elif not (classes/name).is_file() or (classes/name).read_bytes()!=channels.read(name):extras.writestr(name,channels.read(name))
    for entry in sorted(classes.glob("*.class")):main.write(entry,entry.name)
    print(len(extras.namelist()),"online class files")
output.with_suffix(".tmp").replace(output)
PY
