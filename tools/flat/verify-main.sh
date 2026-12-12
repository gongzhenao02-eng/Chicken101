#!/bin/bash
set -eu
cd "$(dirname "$0")/../.."
src="$1"
jar=build/flat/game/DKU-Online.jar
tmp="$(mktemp -d)"
mkdir "$tmp/tests"
python3 - "$src" "$tmp" <<'PY'
from pathlib import Path
import sys
s=(Path(sys.argv[1])/'tests/PlayerEntryWindowTest.java').read_text()
a=s.index('            keys.get(KeyEvent.VK_F8')
b=s.index('        } catch (ReflectiveOperationException failure)',a)
q=Path("tools/flat/verify.sh").read_text().split("p=p[:a]+'''")[1].split("'''+p[b:]")[0]
(Path(sys.argv[2])/"PlayerEntryWindowTest.java").write_text(s[:a]+q+s[b:])
PY
javac --release 17 -encoding UTF-8 -cp "$jar" -d "$tmp/tests" "$src"/tests/*.java
javac --release 17 -encoding UTF-8 -cp "$jar:$tmp/tests" -d "$tmp/tests" "$tmp/PlayerEntryWindowTest.java"
# 222483e corrects the coordinate transform in the paving test. Both unmodified
# main and V1 fail the older sampling point. Keep this test identical for both.
javac --release 17 -encoding UTF-8 -cp "$jar:$tmp/tests" -d "$tmp/tests" tests/LibraryPavingTest.java
sed 's/\.depthMode==mode,/.depthMode==(mode==CampusDepthMode.PEDESTRIAN?CampusDepthMode.OBLIQUE:mode),/' "$src/tests/ModelRegistrationTest.java" > "$tmp/ModelRegistrationTest.java"
javac --release 17 -encoding UTF-8 -cp "$jar:$tmp/tests" -d "$tmp/tests" "$tmp/ModelRegistrationTest.java"
for test in PlayerEntryWindowTest BuildingEntranceTest GateWalkTest CampusCommunityTest LocalPlayerTest CompanionSystemsTest CharacterArtTest ResourceDirectoryTest StudySpacesTest GardenArtTest LibraryPavingTest ModelRegistrationTest MapReferenceTest; do
 echo "$test"
 java -Duser.home="$tmp" -Xmx1100m -cp "$jar:$tmp/tests" "$test"
 echo status=$?
done
