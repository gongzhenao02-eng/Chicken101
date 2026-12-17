"""Cross-check the shipped landscape and the authoritative navigation data."""
import csv
from hashlib import sha256
import json
from pathlib import Path
import struct
from zipfile import ZipFile
import numpy as np
from PIL import Image

root=Path('build/native')
pack=root/'public'
release=root/'release'
d=json.loads((pack/'campus.json').read_bytes())
sync=json.loads(Path('server/src/main/resources/geometry/pond.json').read_bytes())
assert d['contentRevision']==sync['contentRevision']
assert d['travel']==sync['travel'] and d['spawn']==sync['spawn']
assert {t['id'] for t in d['doors'] if t['active']}=={t['id'] for t in sync['doors']}
assert len(d['doors'])==len(d['doorAliases'])
assert set(d['scenes'])==set(sync['scenes'])==set(d['iris'])
assert all(row['scene'] in d['scenes'] for row in d['targets'].values() if row.get('scene'))
assert all(set(task['ids'])<=d['targets'].keys() for task in d['tasks'])
with Path('migration/parity.tsv').open(encoding='utf-8-sig', newline='') as f:
    baseline = [row['stableId'] for row in csv.DictReader(f, delimiter='\t')]
assert len(baseline) == len(set(baseline)), 'Duplicate migration identifiers'
legacy_targets = {
    key for key in baseline
    if not key.startswith(('key:', 'flow:', 'camera:', 'avatars:', 'stamps:', 'quests:'))
    and not key.endswith('.jpg')
}
assert legacy_targets <= d['targets'].keys(), sorted(legacy_targets - d['targets'].keys())
for door in d['doors']:
    if not door['active']:
        assert door['replacement'] in {x['id'] for x in sync['doors']}, door['id']
print('PASS migrated targets', len(legacy_targets), 'and replacement entrances')
assert all((pack/key).stat().st_size==entry['bytes'] for key,entry in d['assets'].items())
with ZipFile(release/'DKU-Web-26.zip') as web, ZipFile(release/'DKU-Godot-26-project.zip') as game:
    for name,entry in d['assets'].items():
        dest='pack/'+name+('.bytes' if name.endswith(('.bin','.png','.wav')) else '')
        raw=web.read('native/pack/'+name)
        assert sha256(raw).hexdigest()==entry['sha256'] and game.read(dest)==raw,name
    sky=Path('shared/campus/horizon.glsl').read_bytes()
    assert sky in web.read('native/view.mjs') and sky in game.read('horizon.gdshader')
    assert not any(b'// DKU_SHARED_' in src for src in
        [web.read('native/view.mjs'),game.read('horizon.gdshader'),game.read('surface.gdshader'),web.read('native/surface.mjs')])
print('PASS two-client asset digests',len(d['assets']),'and scene, doorway, task, spawn and server revision checks')
# The arrival axis must not be obstructed by trunks or a raised decorative step.
x,z=d['spawn']['east'],-d['spawn']['north']
flora=d['iris']['campus']
trees=[row for k,rows in flora.items() if k.startswith('canopy') for row in rows]
assert not any(abs(a-x)<3.76 and -28.96<b-z<5.96 for a,_,b,*_ in trees)
floor=d['scenes']['campus']['boxes']
assert len(floor['c5c1af'])==len(floor['d4cebc'])==1
for key in ['c5c1af','526e6a','cca568','d4cebc']:
    assert all(0<t[1]+t[4]/2<.031 for t in floor[key])
assert len(floor['966648'])==len(d['travel']['platforms'])
for cap,(dx,dz,w,l,y) in zip(floor['966648'],d['travel']['platforms'],strict=True):
    assert np.allclose(cap,[x+dx,y-.026,z+dz,w,.052,l])
shadow=np.asarray(Image.open(pack/'sunprint.png'))
assert shadow.shape==(2048,3072,4) and shadow[:,:,3].min()>=128
for a,_,b,k,_ in flora['lantern']:
    u,v=round(a*3.5+1536),round(b*3.5+1024)
    if 0<=u<3072 and 0<=v<2048:assert shadow[v,u,3]>230
raw=(pack/'iris.bin').read_bytes()
size=struct.unpack_from('<I',raw,12)[0]
g=json.loads(raw[20:20+size])
meshes={m['name']:m['primitives'][0] for m in g['meshes']}
for i in range(4):
    near,far=[meshes[t+str(i)] for t in ('canopy','distant')]
    def bounds(obj):
        pos=g['accessors'][obj['attributes']['POSITION']]
        return np.array([pos['min'],pos['max']])
    assert np.max(np.abs(bounds(near)-bounds(far)))<.55
    assert g['accessors'][far['indices']]['count']<g['accessors'][near['indices']]['count']*.20
    skyline=meshes['horizon'+str(i)]
    assert g['accessors'][skyline['indices']]['count']<g['accessors'][far['indices']]['count']*.5
for name in ('shoreIris','waterRose0','waterRose1','waterRose2'):
    detail,proxy=(g['accessors'][meshes[k]['indices']]['count'] for k in (name,'far'+name))
    assert proxy<detail*.4, (name,detail,proxy)
print('PASS clear main path, aligned steps, near/far silhouettes and baked lamp range across',len(trees),'trees')

# Sample the full swim path, not just the nominal placement point.
field=np.asarray(Image.open(pack/'estuary.png'))
assert field.shape==(1920,2560,3) and np.max(field[:,:,0])>90
assert Image.open(pack/'vapour.png').size==(512,512)
for k in ('duck','bird','butterfly','rack','posters','vending','bins','parcel','bicycle','grass','rushes','petals','ginkgo'):
    assert k in meshes and flora[k],k
for k in ['blossom','bare','farbare','farblossom']:assert k in meshes
for a,_,b,k,turn in flora['duck']:
    for r in (0.,.866,1.25):
        for u in np.linspace(0,2*np.pi,49):
            ix=round(1280+3*(a+k*r*np.cos(u)))
            iy=round(960+3*(b+k*r*np.sin(u)))
            assert field[iy,ix,2]>115,(a,b,r,ix,iy)
with ZipFile(release/'DKU-Web-26.zip') as web, ZipFile(release/'DKU-Godot-26-project.zip') as game:
    for src,ts,gd in [('elements','surface','surface'),('grove','iris','lacquer'),('rain','iris','rain')]:
        shared=Path('shared/campus/'+src+'.glsl').read_bytes()
        assert shared in web.read('native/'+ts+'.mjs') and shared in game.read(gd+'.gdshader')
print('PASS 3D props, shared shaders and',len(flora['duck']),'waterfowl paths')

# V35. Compare the baked field layer with authoritative geometry, not only
# screenshots. In particular, disabled doors must never receive a threshold.
survey={k:rows for k,rows in flora.items() if k.startswith('field')}
assert sum(len(v) for k,v in survey.items() if k.startswith('fieldReveal'))==2634
assert sum(len(v) for k,v in survey.items() if k.startswith('fieldCantilever'))==9
assert len(survey['fieldSill'])==1619
for key,rows in survey.items():
    assert key in meshes and np.isfinite(rows).all() and min(row[3] for row in rows)>0,key
    assert not any(abs(a-x)<3.76 and -28.96<b-z<5.96 for a,_,b,*_ in rows),key
for i in range(4):
    planted={(a,b,k,r) for a,_,b,k,r in flora['canopy'+str(i)]}
    assert all((a,b,k,r) in planted for a,_,b,k,r in survey['fieldBrace'+str(i)])
active=[q for q in d['doors'] if q['active']]
for q,(a,_,b,_,r) in zip(active,survey['fieldThreshold'],strict=True):
    dx,dz=q['normal']
    assert np.allclose([a,b,np.sin(r),np.cos(r)],
        [q['outside']['east']+.89*dx,-q['outside']['north']+.89*dz,dx,dz],atol=.0006),q['id']
mask=np.asarray(Image.open(pack/'paving35.png'))
assert mask.shape==(1920,2560) and mask.min()==0 and mask.max()==255
start,end=d['scenes']['campus']['slice']
cells=d['nav']['tiles'][start:end]
stops={k for k,*_ in d['footways'] if k.startswith('path:')}
assert len(stops)==15 and {'path:academic-quad','path:academic-avenue-west','path:academic-avenue-east'} <= stops
for k in stops:
    dest=d['targets'][k]
    assert dest['scene']=='campus' and any(
        a<=dest['x']<=b and c<=dest['y']<=e for a,c,b,e in cells),k
print('PASS fieldwork',sum(map(len,survey.values())),'placements,',len(active),'landings,',
      len(stops),'walkable destinations, tree alignment, gate clearance and paving')
