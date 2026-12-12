"""Validate and distribute only public source assets and exported runtime data."""
import csv, json, hashlib, shutil, sys, os, math
from collections import Counter
from pathlib import Path
root=Path(__file__).resolve().parents[2]
os.chdir(root)
out=Path(sys.argv[1] if len(sys.argv)>1 else 'shared/pack')
def digest(f):return hashlib.sha256(Path(f).read_bytes()).hexdigest()
def dump(f,d):Path(f).write_text(json.dumps(d,ensure_ascii=False,sort_keys=True,separators=(',',':')),encoding='utf8')
def tsv(file):return list(csv.DictReader(open('data/'+file+'.tsv',encoding='utf8'),delimiter='\t'))
d=json.loads((out/'campus.json').read_text())
t=d['targets'];sc=d['scenes']
assert digest('dku-online/assets/dku-campus.glb')==d['modelHash']
assert d['schemaVersion']==1 and len(d['doors'])==72 and len(sc)==25
d['shots']=[['01-south',1269.5,1188.73],['02-plaza',1269,981],['03-library',1088.88,848.14],['04-innovation',640.21,1001.18],['05-sports',1549.37,668.04],['06-residence',1359.18,534.72],['08-waterfront',480,592]]
d['community']='http://127.0.0.1:8080'
d['missing']=[]
for entry in tsv('campus-places'):
    target=next(v for v in t.values() if v['kind']=='PLACE' and v['title']==entry['place'])
    target.update(entry)
for entry in tsv('campus-resources'):
    target=t['resource:'+entry['id']]; target['resource']=entry
for entry in tsv('clubs'):
    key='club:'+entry['id']; target=t[key]; target['source_url']='https://docs.qq.com/sheet/DTGtNaE9VYWVabGpH?tab=BB08J2'
    for file in filter(None,entry['posters'].split(',')):
        if 'images/clubs/'+file not in target['photos']:d['missing'].append([key,'images/clubs/'+file])
for p in t.values():
    assert p['scene'] in sc or p['kind']=='RESOURCE'
    for k in p.get('doors',[])+p.get('locations',[]):assert k in t,k
    for a in p.get('photos',[]):
        dest=out/a;dest.parent.mkdir(exist_ok=True,parents=True);shutil.copyfile(a,dest)
    if p.get('art'):assert (out/(p['art']+'.png')).is_file()
    if p['scene']=='campus':
        assert abs(p['east']*d['scale']+d['origin'][0]-p['x'])<1e-6
        assert abs(-p['north']*d['scale']+d['origin'][1]-p['y'])<1e-6
for v in ['carefree.wav','dream-culture.wav']:shutil.copyfile('music/'+v,out/v)
shutil.copyfile('images/dku-emblem.png',out/'emblem.png')
d['legacy']={v.get('legacyId',k):k for k,v in t.items()}
masks={k:(out/(k+'.bin')).read_bytes() for k in sc}
def clear(k,v):
    i=round(v['y'])*sc[k]['w']+round(v['x'])
    return bool(masks[k][i//8]&(1<<(i%8)))
assert clear('campus',d['spawn'])
checks=[]
for door in d['doors']:
    assert door['javaClear'] and door['id'] in t
    checks.append([door['id'],clear('campus',door['outside']),clear(door['scene'],door['inside'])])
assert all(a and b for _,a,b in checks),[v for v in checks if not all(v)]
assert len(set(v[0] for v in checks))==72
dump(out/'campus.json',d)
server=Path('server/src/main/resources/geometry');server.mkdir(parents=True,exist_ok=True)
sdata={k:d[k] for k in ['schemaVersion','sourceCommit','modelHash','spawn','doors','gates']}
sdata['scenes']={k:{key:v[key] for key in ['w','h','rooms'] if key in v} for k,v in sc.items()}
sdata['actors']={v.get('legacyId',k):v['scene'] for k,v in t.items() if v['kind'] in ['CLUB','NPC']}
sdata['defaults']=json.loads((out/'defaults.json').read_text())
for k in sc:
    file=k+'.stand';shutil.copyfile(out/file,server/file)
    sdata['scenes'][k]['sha256']=digest(out/file)
dump(server/'index.json',sdata)
manifest={str(f.relative_to(out)):{'sha256':digest(f),'bytes':f.stat().st_size} for f in sorted(out.rglob('*')) if f.is_file() and f.suffix!='.stand' and f.name not in ['defaults.json','manifest.json']}
dump(out/'manifest.json',manifest)
print('Verified',len(manifest),'audit files',digest(out/'manifest.json'),Counter(v['kind'] for v in t.values()),len(d['missing']),'missing posters')
dump('migration/landings.json',checks);dump('migration/missing.json',d['missing'])
