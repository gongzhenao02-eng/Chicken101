"""Assemble isolated native roots. This builder never opens a user profile."""
import csv, hashlib, json, math, os, shutil, struct, subprocess
from pathlib import Path
os.chdir(Path(__file__).resolve().parents[2])
root = Path('build/native')
web = Path('dku-online/native')
app = root / 'app'
geo = Path('server/src/main/resources/geometry')
pack = root / 'public'
for path in (root, web, app, pack):
    path.mkdir(exist_ok=True, parents=True)

def read(p):
    return json.loads(Path(p).read_text())

def write(p, obj):
    p.write_text(json.dumps(obj, ensure_ascii=False, allow_nan=False, separators=(',', ':'))+'\n')

def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def rows(p):
    with open(p) as f:
        return list(csv.DictReader(f, delimiter='\t'))

def require(test, why):
    if not test:
        raise ValueError(why)

rules = read('shared/campus/rules.json')
props = dict(l.split('=',1) for l in Path('data/campus-model/library-paving.properties').read_text().splitlines() if '=' in l)
rules['library']['factor'] = float(props['library.scale'])
write(root/'lib.json', rules['library'])
model = Path('dku-online/assets/dku-campus.glb')
rules['modelHash'] = sha(model)
with open(root/'model.json','w') as report:
    subprocess.run(['node','tools/native/convert.mjs',str(app/'campus.bin'),str(root/'lib.json')],stdout=report,check=True)
data=read(geo/'index.json')
rules.update({k:data[k] for k in ('scenes','spawn','doors','gates')})
rules['geometryRevision']=data['sourceCommit']
require(data['modelHash']==rules['modelHash'],'wrong campus model')
for sc,info in rules['scenes'].items():
    path=geo/(sc+'.stand')
    require(sha(path)==info['sha256'] and path.stat().st_size==(info['w']*info['h']+7)//8,sc)
    shutil.copy(path,pack)
    info['floor']=0 if sc=='campus' else 1
    info['doors']=[]
    if sc!='campus':
        # Compact rows into runs for the indoor floor. This is a walking surface,
        # independent of decorative walls, furniture and building footprints.
        bits=path.read_bytes()
        runs=[]
        for y in range(info['h']):
            start=None
            for x in range(info['w']+1):
                i=y*info['w']+x
                if x<info['w'] and bits[i>>3] & (1<<(i&7)):
                    if start is None: start=x
                elif start is not None:
                    runs.append([(start+x-1)/2,y,x-start])
                    start=None
        info['runs']=runs
doors={}
for door in rules['doors']:
    key=door['id']
    require(key not in doors and abs(door['dx'])+abs(door['dy'])==1,key)
    doors[key]=door
    for sc in ('campus',door['scene']):
        rules['scenes'][sc]['doors'].append(key)
require(all(s['doors'] for s in rules['scenes'].values()),'orphan scene')
targets=read(geo.parent/'landmarks.json')
alias={k:v['aliasFor'] for k,v in targets.items() if 'aliasFor' in v}
for old,new in alias.items():
    del targets[old]
    require(new in targets,new)
for key,v in data['defaults'].items():
    k=alias.get(key,key)
    if k in targets and targets[k]['kind'] in ('NPC','CLUB'):
        targets[k]['text']=v['text']
for r in rows('migration/catalog.tsv'):
    k=r['id']
    if k.startswith('facility:'):
        targets[k]=dict(id=k,scene=r['scene'],kind='FACILITY',title=r['title'])
    if k.startswith(('cat-','seat:')):
        targets[k]=dict(id=k,scene=r['scene'],kind='CAT' if k.startswith('cat-') else 'SEAT',title=r['title'])
    if k in targets and r['x'] and targets[k]['kind'] in ('NPC','CLUB','CAT','POINT','SEAT','FACILITY'):
        targets[k].update(x=float(r['x']),y=float(r['y']))
for key,t in targets.items():
    require(t['id']==key and all(d in doors for d in t.get('doors',[])),key)
    if 'x' in t:
        require(t['scene'] in rules['scenes'] and math.isfinite(t['x']+t['y']),key)
require(all(k in targets for k in doors),'door target')
rules.update(targets=targets,aliases=alias,actions=read('design/actions.json'))
rules['missing']=[k for k,p in read('migration/missing.json') if not Path(p).is_file()]
rules['cameras']={}
for t in rows('migration/parity.tsv'):
    if t['stableId'].startswith('camera:'):
        rules['cameras'][t['stableId']]=list(map(float,t['触发条件'].split(','))) if ',' in t['触发条件'] else next(d['inside'] for d in doors.values() if d['scene']=='library' and d['dy']==1)
rules['plans']=[]
for l in Path('data/campus-model/plans.tsv').read_text().splitlines():
    if l.startswith('B\t'):
        _,group,name,height,outline=l.split('\t')[:5]
        rings=[[[float(v) for v in pt.split(',')] for pt in ring.split()] for ring in outline.split('|')]
        require(all(len(r)>=3 for r in rings),group)
        rules['plans'].append(dict(group=group,name=name,height=float(height),rings=rings,fill='evenodd'))
rules['furniture']=[]
for l in Path('data/campus-model/furniture.tsv').read_text().splitlines():
    kind,points=l.split('\t')
    pairs=[list(map(float,p.split(','))) for p in points.split()]
    rules['furniture'].append([kind,pairs])
import sys
sys.path.insert(0,str(Path('tools/doors').resolve()))
from registry import patch
patch(rules,targets)
from journey import apply as apply_journey
apply_journey(rules)
from scenery import make
make(rules)
rules['copy']=read('shared/campus/copy.json')
# Distances measured from the nearest edge of each authored detail's
# enclosing sphere. Never range-cull walls, roof shells, doors or glazing.
rules['detailBands']=[
    [56,['compact book stacks','reading tables','oak benches','lit office hints','utility fixtures','door frame and pulls','connection plates']],
    [78,['folded rooftop laps','flashing cover joints','panel joints','mortar joints','service louver fins','soffit planks','continuous floor drip trim','profiled sills','louver blades','panel seams']],
    [112,['mullion','metal window frames','extruded frames','transoms','stone corner returns','roof detail','coping joints']]
]
from moments import compile_moments
compile_moments(rules)
from promenade import compile_walks, compile_lanes
compile_walks(rules)
shore = read('shared/campus/shore.json')
layer = Path('shared/campus/shore.bin')
require(sha(layer)==shore['sha256'] and layer.stat().st_size<8*1024**2,'shore payload')
require(sum(shore['batches'].values())==shore['triangles']<350000,'shore geometry')
shutil.copy(layer,pack)
rules['shore']={k:shore[k] for k in ('replace','raw','triangles')}
rules['lookouts']=read('shared/campus/lookouts.json')
require(len(set(v['to'] for v in rules['lookouts']))==len(rules['lookouts'])==16,'atlas targets')
for shot in rules['lookouts']:
    require(shot.get('bed') in ('water','grass','path','sports'),'soundscape')
    require(shot['to'] in rules['moments'] or shot['to'] in rules['targets'],shot['to'])
    require(20<shot['fov']<65 and 1<math.dist(shot['eye'],shot['at'])<225,'framing')
for q,(id,reward,steps) in zip(rules['tasks'],read('shared/campus/steps.json'),strict=True):
    q.update(id=id,reward=reward,steps=steps)
rules['services']={'notices':'/campus/notices','events':'/campus/events','ask':'/campus/go/point:south-gate-space'}
from locale_catalog import compile_catalog
compile_catalog(rules)
from paths import compile_routes
compile_routes(rules)
from life import compile_life
compile_life(rules)
shutil.copy('dku-online/design/letters.png',pack)
shutil.copy('dku-online/design/watercourt.png',pack)
from pond import soundbank
soundbank(pack)
rules['pond']=read('shared/pond/landscape.json')
rules['audio']=[]
for p in sorted(Path('music').glob('*.wav')):
    shutil.copy(p,pack)
    rules['audio'].append(p.name)
import sys
sys.path.insert(0,str(Path('tools/cast').resolve()))
from export05 import compile_cast
rules['avatars']['legacy']='初代访客'
rules['cast']=compile_cast(rules,pack)
from ground import runs
rules['cast']['ground']=runs(app/'campus.bin',rules,layer)
from bloom import make
rules['iris']=make(pack/'iris.bin',app/'campus.bin',rules)
# Keep a legacy pole on the south bank of the Innovation basin.
for post in rules['iris']['campus']['lantern']:
    if -145<post[0]<-74 and 93<post[2]<109.5:post[2]=110.3
import finish
finish.build(app,pack,rules)
from atmosphere import bake
bake(pack,rules)
from waterside import garden
garden(pack,rules)
from waterside import destinations
destinations(pack,rules)
from fieldwork import walking_stops
walking_stops(rules)
from atlas import plate
plate(pack,rules)
from travel import compile_travel
compile_travel(rules)
compile_lanes(rules)
shutil.copy('shared/cast/magnolia.png',pack)
for p in Path('shared/cast/portraits').glob('*.png'):
    shutil.copy(p,pack)
rules['assets']={p.name:{'sha256':sha(p),'bytes':p.stat().st_size} for p in sorted(pack.iterdir()) if p.suffix in ('.stand','.wav','.png','.bin')}
for name,a in rules['assets'].items():
    if name.endswith('.png'):
        a['pixels']=struct.unpack('>II',(pack/name).read_bytes()[16:24])
rules['sourceHash']=hashlib.sha256(json.dumps(rules,sort_keys=True).encode()).hexdigest()
rules['contentRevision']='campus-26-'+rules['sourceHash'][:16]
from pond import publish
publish(rules)
write(pack/'campus.json',rules)
for out in (app,web):
    shutil.copytree(pack,out/'pack',dirs_exist_ok=True)
for file in ('fieldbook.gd','journal_data.gd','journal.tres'):
    shutil.copy(Path('godot')/file,app)
shutil.copytree('godot/native',app,dirs_exist_ok=True)
shutil.copytree('dku-online/src/native',web,dirs_exist_ok=True,ignore=shutil.ignore_patterns('*.ts'))
shutil.copytree('dku-online/design',web/'design',dirs_exist_ok=True,ignore=shutil.ignore_patterns('watercourt.png','letters.png'))
# Keep UI resources separate from the multiplayer simulation revision.
fonts=Path('shared/typography')
for name in ['CampusUI.otf','OFL.txt']:
    shutil.copyfile(fonts/name,web/'design'/name)
    shutil.copyfile(fonts/name,app/'pack'/(name+'.bytes' if name.endswith('otf') else name))
css=web/'design/language.css'
css.write_text(css.read_text().replace('url(watercourt.png)','url(../pack/watercourt.png)'))
css=web/'design/letters.css'
css.write_text(css.read_text().replace('url(letters.png)','url(../pack/letters.png)'))
for path in Path('dku-online/src/native').glob('*.ts'):
    subprocess.run(['node','--disable-warning=ExperimentalWarning','--input-type=module','-e',
        'import {stripTypeScriptTypes as strip} from "node:module";import fs from "node:fs";fs.writeFileSync(process.argv[2],strip(fs.readFileSync(process.argv[1],"utf8")));',
        path,web/(path.stem+'.mjs')],check=True)
finish.shaders(app,web)
print(rules['contentRevision'],len(doors),'doors',len(targets),'targets',len(rules['scenes']),'scenes')
# Only declared public inputs are part of the installation. Offline never
# intercepts authentication, API responses, profile or community requests.
inputs=[web/n for n in ['index.html','style.css','main.mjs','orbit.mjs','travel.mjs','deck.mjs','view.mjs','shore.mjs','lookouts.mjs','cast.mjs','doors.mjs','identity.mjs','route.mjs','passage.mjs','prints.mjs','stride.mjs','motion.mjs','lap.mjs','save.mjs','tasks.mjs','pond.mjs','climate.mjs','elements.mjs','atelier.mjs','iris.mjs','surface.mjs']]
inputs += sorted((web/'gallery').glob('*.webp'))
inputs += [web/'pack'/n for n in [*rules['assets'],'campus.json']]
inputs += [web/'design'/p.name for p in Path('dku-online/design').iterdir() if p.suffix in ('.css','.svg','.js')]
inputs += [web/'design'/name for name in ('CampusUI.otf','OFL.txt')]
inputs += [model]+[Path('dku-online/vendor')/n for n in ['three.module.js','three.core.min.js','GLTFLoader.js','BufferGeometryUtils.js','meshopt_decoder.module.js']]
files={Path(os.path.relpath(p,web)).as_posix():sha(p) for p in sorted(inputs)}
worker=Path('tools/native/worker.js').read_text()
revision=hashlib.sha256((json.dumps(files)+worker).encode()).hexdigest()
(web/'sw.js').write_text(f'const revision="{revision}", files={json.dumps(files)};\n'+worker)
write(root/'static.json',dict(files=files,bytes=sum(p.stat().st_size for p in inputs),revision=revision))
for t in rules['tasks']:
    require(all(i in targets for i in t['ids']),t)
