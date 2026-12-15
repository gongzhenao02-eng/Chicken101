"""Copy only renders of the project's 3D meshes. No manual image postprocessing."""
import json,shutil
from pathlib import Path
root=Path('build/cast')
cast=json.loads((root/'test.json').read_text())
dst=Path('shared/cast/portraits');dst.mkdir(exist_ok=True,parents=True)
for id,a in cast['people'].items():
    filename=(id if a['kind']=='player' else a['code'])+'.png'
    shutil.copyfile(root/(a['code']+'.png'),dst/filename)
lookup={id:a['code'] for id,a in cast['people'].items() if a['kind']!='player'}
d=json.loads(Path('dku-online/native/pack/campus.json').read_text())
lookup.update({old:lookup[key] for old,key in d['aliases'].items() if key in lookup})
(dst/'index.json').write_text(json.dumps(lookup,indent=2)+'\n')
(root/'shots').mkdir(exist_ok=True)
for k in ['front','side','back','campus','walk','wave','run']:
    shutil.copyfile(root/(k+'.png'),root/'shots'/('lineup-'+k+'.png'))
