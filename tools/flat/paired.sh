#!/bin/bash
# Repeat the library route with event processing between frames, including the normal cache worker.
set -eu
cd "$(dirname "$0")/../.."
main="$1"; out="$2"
work="$(mktemp -d)"
mkdir -p "$work/tools" "$work/dist" "$out/evidence/paired/"{main,v1}
cp "$main/dist/DKU-Online.jar" "$work/dist/"
python3 - "$main" "$work" <<'PY'
import pathlib,sys
p=pathlib.Path('tools/CampusWalkSurvey.java')
s=(pathlib.Path(sys.argv[1])/p).read_text()
# Keep the 88-step movement and timings exactly as in the original route.
s=s[:s.index('        still("01-south"')]+s[s.index('        var d=door("Library");'):]
s=s[:s.index('        Files.createDirectories(out.resolve("fence"))')]+s[s.index('        Collections.sort(times);'):]
s=s.replace('for(pass=-2;', 'for(pass=-1;').replace('            tick++;','''            // Pump pending events after measuring. This lets the normal renderer fill its cache.
            var pending=Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
            SwingUtilities.invokeLater(()->pending.exit());
            pending.enter();
            // Switching between the two comparison windows can clear held keys.
            key(key,true);
            tick++;''')
(pathlib.Path(sys.argv[2])/p).write_text(s)
PY
for version in main v1;do
 app="$main/dist/DKU-Online.jar"
 [ "$version" = v1 ] && app="$out/Web/game/DKU-Online.jar"
 bash tools/flat/survey.sh "$work" "$out/evidence/paired/$version" "$app" 1920 >"$out/evidence/paired/$version.log" 2>&1 &
 if [ "$version" = main ];then a=$!;else b=$!;fi
done
status=0; wait "$a" || status=1;wait "$b" || status=1; test "$status" = 0
cat "$out/evidence/paired/"*/timing.txt
