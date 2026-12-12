#!/bin/bash
# Test the unmodified legacy window suite separately. This derived suite checks all four V1 modes.
set -eu
cd "$(dirname "$0")/../.."
out="$1"
mkdir -p build/flat/tests "$out"
work="$(mktemp -d)"
python3 - <<'PY'
from pathlib import Path
p=Path('tests/PlayerEntryWindowTest.java').read_text()
a=p.index('            keys.get(KeyEvent.VK_F8')
b=p.index('        } catch (ReflectiveOperationException failure)',a)
p=p[:a]+'''            for(var mode: new CampusDepthMode[]{CampusDepthMode.FLAT,CampusDepthMode.SUBTLE,CampusDepthMode.ENHANCED,CampusDepthMode.OBLIQUE}){
                keys.get(KeyEvent.VK_F8+"_pressed").actionPerformed(null);actions.invoke(game);
                keys.get(KeyEvent.VK_F8+"_released").actionPerformed(null);
                LocalPlayerTest.check(companion(game).journal.depthMode==mode && player(game).design()==PlayableAvatar.QINGHE.design, "Planar mode or avatar changed");
            }
            System.out.println("PASS V1: F8 cycles four planar views with the original avatar");
'''+p[b:]
Path('build/flat/PlayerEntryWindowTest.java').write_text(p)
PY
jar=build/flat/online/channels.jar:build/flat/game/DKU-Online.jar
javac --release 17 -encoding UTF-8 -cp "$jar" -d build/flat/tests tests/*.java
javac --release 17 -encoding UTF-8 -cp "$jar":build/flat/tests -d build/flat/tests build/flat/PlayerEntryWindowTest.java
for test in PlayerEntryWindowTest BuildingEntranceTest GateWalkTest ChannelEntryTest CampusCommunityTest LocalPlayerTest CompanionSystemsTest CharacterArtTest ResourceDirectoryTest StudySpacesTest GardenArtTest LibraryPavingTest; do
 echo "$test"
 java -Duser.home="$work" -Xmx900m -cp "$jar":build/flat/tests "$test" "$out"
 echo status=$?
done
