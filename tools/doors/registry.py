"""Build a versioned overlay on immutable geometry. Dimensions are game units unless marked."""
import math,json,copy,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).parent))
from measure import survey
ROOT=Path('server/src/main/resources')
MANIFEST=ROOT/'entrances06.json'
def read(p):return json.loads(Path(p).read_text())

# Field reports confirm a side or an absence, never a survey coordinate or permission.
closed={2:4,3:1,7:5,8:6,16:15,55:53}
field={1:'west',2:'absent',3:'absent',4:'east',5:'west',6:'east',7:'absent',8:'absent',
       9:'south',10:'north-pools',15:'east',16:'not-an-entrance',50:'south-west-segment',
       53:'south-pools',54:'north',55:'absent',66:'south-east-segment'}
hints={1:'hotelWest',4:'hotel',5:'abWest',6:'abEast',10:'ib',15:'lib',50:'cw',53:'cc',66:'sc'}
refs={1:[64,56],4:[36,64],5:[24,27,36],6:[25,26,28],9:[76,77,80],10:[81,82,83,84,86],11:[85],
      12:[65],14:[66,67],15:[20,23],16:[21,22],17:[5,6,7,8],20:[9],28:[29,30,31,32],50:[69,70,72],
      51:[70],53:[71,73],54:[73],57:[33],66:[47,48,49],70:[38],71:[35],72:[36,37]}
sources={1:['S04','S05'],5:['S06'],15:['S07','S08'],50:['S12'],53:['S03']}
def compile_registry(d,model):
    parts=survey(model,d)
    def part(prefix,which=0):
        return sorted([v for v in parts if v['node'].startswith(prefix)],key=lambda v:v['center'][0])[which]
    matches={6:part('AB',1),16:part('LIB',1),50:part('CC'),53:part('CC',1),57:part('AD'),58:part('VC'),66:part('SC')}
    a=d['anchor'];k=d['meterScale']
    def point(x,y):return dict(x=x,y=y,east=(x-a[0])/k+a[2],north=-((y-a[1])/k+a[3]))
    bits=(ROOT/'geometry/campus.stand').read_bytes()
    def free(x,y):
        i=math.floor(y+.5)*d['scenes']['campus']['w']+math.floor(x+.5)
        return bool(bits[i>>3]&(1<<(i&7)))
    catalog=read(ROOT/'landmarks.json')
    doors=copy.deepcopy(d['doors'])
    plans=read('shared/doors/plans.json')
    assert len(plans)==len(doors)==72
    for i,(t,p) in enumerate(zip(doors,plans,strict=True),1):
        assert t['id']==p['id']
        old=t['sill'];x,y=old['x'],old['y'];u,v=t['dx'],t['dy']
        hardware=matches.get(i)
        if hardware:
            mx,my=hardware['center']
            # Wall-normal projection keeps the old exterior outline for recessed bays.
            if i in [53,58,66]:x=mx
            if i==57:y=my
            # CCTW is on the western half of its bank, already within the hardware span.
        if i==10:
            axis=(-148.2-a[2])*k+a[0]
            assert abs(axis-x)<.05
            t['poolAxis']={'modelEast':-148.2,'modelNorth':-116.246,'scope':'approach-axis-only'}
        # The pre-eroded stand mask stops the player's centre before the wall.
        # Find the nearest viable contact line. Never carve a hole in the stand mask.
        offset=next(z/4 for z in range(12,29) if all(free(x+u*l/4,y+v*l/4) for l in range(z,29)))
        sill=point(x,y);approach=point(x+u*7,y+v*7)
        assert free(approach['x'],approach['y'])
        building=t['scene']
        t.update(no=i,revision=6,sceneId=building,buildingId='building:'+building,placeId=next(i for i,vv in catalog.items() if vv.get('kind')=='PLACE' and t['id'] in vv['doors']),legacyAliases=[t['title']],
                 plan=p['plan'],floor=1,normal=[u,v],width=6,widthScope='game opening, not surveyed',
                 worldSill=sill,sill=sill,localAnchor=[sill['east'],0,-sill['north']],
                 outside=approach,trigger=point(x+u*offset,y+v*offset),contactOffset=offset,
                 oldSill=old,oldOutside=t['outside'],active=i not in closed,
                 nav='retired' if i in closed else 'in-game',publicAccess='unknown',
                 purpose='legacy-link' if i in closed else 'game-only',
                 evidence=dict(field=field.get(i),observedOn=None,photos=refs.get(i,[]),sources=sources.get(i,[]),
                     level='F' if i in field else 'M' if hardware else 'G',scope='side/absence' if i in field else 'model-only' if hardware else 'configuration'),
                 model=hardware,oldError=round(math.hypot(mx-old['x'],my-old['y']),3) if hardware else None,
                 newError=round(math.hypot(mx-x,my-y),3) if hardware else None,
                 hint='door.'+hints[i] if i in hints else '',replacement=doors[closed[i]-1]['id'] if i in closed else '',
                 conflict='field-vs-legacy' if i in closed else 'ambiguous-bank' if i==6 else '',
                 review='retired' if i in closed else 'aligned' if i in (50,53,57,58,66) else 'pending')
    candidates=[]
    for name,scene,modelpart,evidence,why in [
        ('library-west','library',part('LIB'),'F/H/M · S09','西侧有门，尚缺室内对应落点及具体门组'),
        ('administration-north','administration-building',None,'P · S11/S15','一层学业指导，方向有依据，门洞未定位'),
        ('research-north',doors[11]['scene'],part('WDR'),'M','北侧门件，未确认入口用途'),
        ('academic-east-second','academic-building',part('AB'),'M','第二组东侧门轨，尚未核实与东门对应关系')]:
        c=dict(id='candidate:'+name,scene=scene,model=modelpart,evidence=evidence,note=why,active=False)
        c['placeId']=next(d['placeId'] for d in doors if d['scene']==scene)
        if name=='administration-north':
            c['association']=dict(service='academic-advising',floor=1,direction='north',sources=['S11','S15'],route=False)
        if modelpart:
            x,y=modelpart['center'];c['sill']=point(x,y)
            if name=='library-west':
                c['preview']=point(x-7,y);c['standable']=free(x-7,y)
        candidates.append(c)
    gates=[dict(id=name,kind='perimeter',mapPoint=pos,label='door.'+key) for name,key,pos in
           zip(['old-north','south','west'],['north','south','west'],d['gates'])]
    gates.append(dict(id='phase2-north',kind='perimeter',mapPoint=None,area='NW',faces='west',sources=['S04','F'],label='door.north'))
    return dict(revision=6,base=d['geometryRevision'],modelHash=d['modelHash'],doors=doors,candidates=candidates,
                gates=gates,parts=parts,photoScope='private reference only; camera direction is not a door normal',
                sources=read('shared/doors/sources.json'))
def patch(rules,targets):
    reg=read(MANIFEST)
    if rules['modelHash']!=reg['modelHash'] or rules['geometryRevision']!=reg['base']:raise ValueError('survey stale')
    doors={t['id']:t for t in reg['doors']}
    assert list(doors)==[t['id']for t in rules['doors']]
    rules['doors']=list(doors.values())
    rules['doorAliases']={n:t['id'] for t in doors.values() for n in t['legacyAliases'] if sum(v['title']==n for v in doors.values())==1}
    rules['perimeter']=reg['gates']
    for sc in rules['scenes'].values():sc['doors']=[i for i in sc['doors'] if doors[i]['active']]
    for key,t in targets.items():
        if key in doors:
            v=doors[key];route=doors[v['replacement']] if not v['active'] else v
            assert route['scene']==v['scene']
            t.update(x=route['outside']['x'],y=route['outside']['y'],doors=[route['id']],retired=not v['active'],hint=route['hint'])
        elif t.get('doors'):
            t['doors']=[i for i in t['doors'] if doors[i]['active']]
            if t['kind']=='PLACE' and t['doors']:
                pt=doors[t['doors'][0]]['outside'];t.update(x=pt['x'],y=pt['y'])
if __name__=='__main__':
    import hashlib
    d=read('shared/campus/rules.json');geo=read(ROOT/'geometry/index.json')
    d.update(doors=geo['doors'],scenes=geo['scenes'],gates=geo['gates'],geometryRevision=geo['sourceCommit'],modelHash=geo['modelHash'])
    assert hashlib.sha256(Path('dku-online/assets/dku-campus.glb').read_bytes()).hexdigest()==d['modelHash']
    obj=compile_registry(d,'build/native/app/campus.bin')
    content=json.dumps(obj,ensure_ascii=False,indent=1,allow_nan=False)+'\n'
    if '--write' in sys.argv:MANIFEST.write_text(content)
    else:assert json.loads(content)==read(MANIFEST),'unreviewed geometry drift'
    print('PASS 72 stable IDs;',sum(t['active']for t in obj['doors']),'active;',len(obj['candidates']),'preview only;',len(obj['parts']),'hardware groups')
