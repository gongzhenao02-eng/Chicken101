"""Small iteration build, only for the local studio."""
import json,sys
from pathlib import Path
sys.path.insert(0,'tools/cast')
from export05 import glb,tracks,roster

p=Path('build/portrait25/studio')
p.mkdir(exist_ok=True,parents=True)
d=json.loads(Path('build/native/public/campus.json').read_text())
cast=roster(d)
people={k:v for k,v in cast.items() if v['kind']=='player' or k in ('npc:south-guard','npc:library-librarian','cat-0')}
for cat,n in [(False,'people05'),(True,'cats05')]:
    glb(p/(n+'.bin'),{k:v for k,v in people.items() if (v['kind']=='cat')==cat},tracks(cat),cat)
print([v['triangles'] for v in people.values()])
(p/'test.json').write_text(json.dumps(dict(people=people,clips=tracks(),catClips=tracks(True))))
