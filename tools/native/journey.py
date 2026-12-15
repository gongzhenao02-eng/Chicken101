"""Join the immutable cast IDs with reviewed short dialogue and directory data."""
import json,re,math
from pathlib import Path

def apply(d):
    base=Path('shared/journey')
    targets=d['targets']
    roles=json.loads((base/'roles.json').read_text())
    scripts=json.loads((base/'scripts.json').read_text())
    assert set(roles)=={k for k,t in targets.items() if t['kind']=='NPC'}
    for k,role in roles.items():
        t=targets[k]
        t.update(role)
        if role['duty']=='ambient':
            t['silent']=True
            continue
        branch=scripts[role['script']]
        t['dialogue']=[]
        for i,action in enumerate(branch):
            assert action in targets or action in ['today','clubs','map','space','group','events','ask','news','diary']
            t['dialogue'].append(dict(nodeId=k+'/'+str(i),condition='selected',localeKey='talk.'+role['script'],
                actionRef=action,next='return',onSuccess='open',fallback='talk.offline'))
        assert 1<=len(t['dialogue'])<=3
    anchor=targets['point:clubs']
    anchor.update(title='社团名录',doors=[d['doors'][52]['id']])
    for t in targets.values():
        if t['kind']=='CLUB':
            t.update(x=anchor['x'],y=anchor['y'],doors=anchor['doors'],directory=True,silent=True)
    d['groupStudy']=[]
    for k,t in targets.items():
        if not k.startswith('study:'):continue
        cap=re.search(r'(\d+)[–-](\d+)\s*人',t['resource']['summary'])
        if cap and int(cap[1])<=4<=int(cap[2]):d['groupStudy'].append(k)
    bits=Path('server/src/main/resources/geometry/campus.stand').read_bytes()
    w=d['scenes']['campus']['w']
    obstacles=[(p['outside']['x'],p['outside']['y']) for p in d['doors']]
    obstacles.extend((p['x'],p['y']) for p in targets.values() if p.get('scene')=='campus' and p['kind'] in ('NPC','POINT','CAT'))
    def clear(x,y):
        i=round(y)*w+round(x)
        return 0<=i<len(bits)*8 and bits[i>>3]&(1<<(i&7))
    for door in d['doors']:
        slots=door['slots']=[]
        if not door['active']:continue
        p=door['outside'];u,v=door['normal']
        for sign in [-1,1]:
            for a in range(12,26):
                x=round(p['x']+v*a*sign+u*6);y=round(p['y']-u*a*sign+v*6)
                if all(clear(x+i,y+j) for i in range(-3,4) for j in range(-3,4)) and all(math.hypot(x-i,y-j)>=10 for i,j in obstacles):
                    slots.append(dict(x=x,y=y))
                    obstacles.append((x,y))
                    break
