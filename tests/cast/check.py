from pathlib import Path
import json
pack=Path('dku-online/native/pack')
d=json.loads((pack/'campus.json').read_text())
assert 'cast' in d and 'legacy' in d['avatars'],'No skeletal cast or legacy identity in the playable pack'
import collections,struct,hashlib,csv
from PIL import Image
spec=d['cast'];items=spec['people']
expected=set(d['avatars'])|{k for k,v in d['targets'].items() if v['kind'] in ('CLUB','NPC','CAT')}
assert set(items)==expected and len(items)==112
assert collections.Counter(v['kind'] for v in items.values())==dict(npc=55,club=46,cat=4,player=7)
assert sum(d['targets'][k]['scene']=='campus' for k,v in items.items() if v['kind']=='npc')==19
report=Path('build/cast');report.mkdir(exist_ok=True,parents=True)
idx=json.loads(Path('shared/cast/portraits/index.json').read_text())
with (report/'roster.tsv').open('w',encoding='utf-8-sig',newline='') as f:
    w=csv.writer(f,delimiter='\t')
    w.writerow(['ID','名称','English','类型','场景','x','y','职责','模型','远中近三角面','头像','调色及外形','旧ID'])
    for id,r in items.items():
        t=d['targets'].get(id,{})
        key='target.'+id+'.title' if t else 'ui.avatar.'+id
        face=(idx[id] if t else id)+'.png'
        im=Image.open(pack/face)
        assert im.size==(512,512) and im.mode=='RGBA' and im.getextrema()[3]==(0,255),face
        assert d['assets'][face]['bytes']<200000
        if t:assert idx[id]==r['code']
        if r['kind']=='player':
            lo,mid,hi=r['triangles']
            assert 1000<=lo<=3000 and 4000<=mid<=9000 and 12000<=hi<=24000
        w.writerow([id,*d['words'][key],r['kind'],t.get('scene','*'),t.get('x',''),t.get('y',''),r['role'],r['code'],r['triangles'],face,','.join(map(str,r['style'])),','.join(k for k,v in d['aliases'].items() if v==id)])
for file,k,rig in [('people05.bin','clips',29),('cats05.bin','catClips',14)]:
    raw=(pack/file).read_bytes()
    assert raw[:4]==b'glTF' and len(raw)==struct.unpack_from('<I',raw,8)[0]
    assert hashlib.sha256(raw).hexdigest()==d['assets'][file]['sha256']
    g=json.loads(raw[20:20+struct.unpack_from('<I',raw,12)[0]])
    assert len(g['skins'])==1 and len(g['skins'][0]['joints'])==rig
    if k=='catClips':assert {g['nodes'][i]['name'] for i in g['skins'][0]['joints']}=={'Root','Hips','Chest','Head','Tail','Tip','ForeL','ForePawL','ForeR','ForePawR','HindL','HindPawL','HindR','HindPawR'}
    assert {a['name'] for a in g['animations']}==set(spec[k])
    for mesh in g['meshes']:
        assert {'NORMAL','POSITION','JOINTS_0','WEIGHTS_0','TEXCOORD_0','COLOR_0'}<=mesh['primitives'][0]['attributes'].keys()
    for name,clip in spec[k].items():
        assert 'cast.'+name in d['words']
        assert all(len(v)==clip['frames']+1 for v in clip['keys'].values())
        assert {'loop','events','cancel','contact','priority'}<=clip.keys()
    print('PASS',file,len(g['meshes']),'skins/LOD choices,',rig,'bones,',len(g['animations']),'clips')
assert sum(r[1] for r in spec['ground'])>100000
print('PASS 7 player identities, 19 outside, 36 inside, 46 representatives, 4 cats, 112 transparent portraits and appearance aliases')
