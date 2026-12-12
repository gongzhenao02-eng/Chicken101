#!/bin/bash
set -eu
cd "$(dirname "$0")/../.."
out="$1"; tmp=$(mktemp -d)
dest="$out/evidence/targets"
mkdir -p "$dest"
javac --release 17 -encoding UTF-8 -cp "$out/Web/game/DKU-Online.jar" -d "$tmp" tools/flat/CatalogTest.java
capture(){
  java -Djava.awt.headless=true -Duser.home="$tmp/$1" -cp "$2:$tmp" CatalogTest "$dest/$1.tsv"
  cmp "$dest/main.tsv" "$dest/$1.tsv"
  echo "$1 identical"
}
capture main "$out/rollback/main/DKU-Online.jar"
capture desktop "$out/DKU Online 2.5D.app/Contents/app/DKU-Online.jar"
capture web "$out/Web/game/DKU-Online.jar"
capture godot "$out/Godot/DKU Online 2.5D.app/Contents/Resources/campus/game/DKU-Online.jar"
capture online "$out/Web/game/channels.jar:$out/Web/game/DKU-Online.jar"
python3 - "$dest/main.tsv" <<'PY'
import sys,csv,json
d=json.load(open("shared/pack/campus.json"))["targets"]
rows={v["id"]:v for v in csv.DictReader(open(sys.argv[1]),delimiter="\t")}
assert d.keys()==rows.keys(),d.keys()^rows.keys()
for k,r in rows.items():
    v=d[k]
    for key in ["title","kind","scene"]:assert r[key]==(v[key] or ""),(k,key)
    for key in ["x","y"]:
        if key in v:assert abs(float(r[key])-v[key])<1e-7,(k,key)
        else: assert not r[key]
    for key in ["doors","locations"]:assert r[key]==",".join(v.get(key,[])),(k,key)
print("PASS",len(rows),"IDs, titles, scenes, positions, ordered doors and resource links")
PY
