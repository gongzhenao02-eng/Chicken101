"""Tile the eroded walk mask into exact rectangles. Only overlapping edges connect."""
from pathlib import Path
import json,math,re
def compile_routes(d):
    tiles=[]
    joints=[]
    lookup=[bytes((n>>i)&1 for i in range(8)) for n in range(256)]
    for scene,info in d['scenes'].items():
        w,h=info['w'],info['h']
        bits=bytearray(b''.join(lookup[b] for b in Path('server/src/main/resources/geometry',scene+'.stand').read_bytes()))
        # Keep paths on the approach side of every automatic transition.
        for door in d['doors']:
            if not door['active'] or scene not in ['campus',door['scene']]:continue
            p=door['trigger' if scene=='campus' else 'inside']
            side=1 if scene=='campus' else -1
            dx=door['dx']*side;dy=door['dy']*side
            for a in range(-4,5):
                for b in range(-4,5):
                    x=round(p['x'])+a;y=round(p['y'])+b
                    u=x-p['x'];v=y-p['y']
                    if 0<=x<w and 0<=y<h and -.1>u*dx+v*dy and abs(u*dy-v*dx)<=3.5:bits[y*w+x]=0
        if scene=='campus':
            orbit=d['targets']['point:south-gate-space']
            for x in range(round(orbit['x'])-7,round(orbit['x'])+8):
                for y in range(round(orbit['y'])-5,round(orbit['y'])+6):bits[y*w+x]=0
        prev={}
        start=len(tiles)
        for y in range(h):
            row={}
            left=None
            for match in re.finditer(b'\x01+',bits[y*w:(y+1)*w]):
                x=match.start()
                while x<match.end():
                    end=min(match.end(),(x//20+1)*20)-1
                    k=(x,end)
                    if k in prev and y%20:
                        index=prev[k]
                        tiles[index][3]=y
                    else:
                        index=len(tiles);tiles.append([x,y,end,y])
                        for (l,r),up in prev.items():
                            if x<=r and end>=l:joints.append([up,index])
                    if left is not None and tiles[left][2]+1==x and not(prev.get(k)==index and tiles[left][1]<y):
                        joints.append([left,index])
                    left=index;row[k]=index;x=end+1
            prev=row
        info['slice']=[start,len(tiles)]
    d['nav']={'revision':9,'tiles':tiles,'edges':joints}
    d['terms']=json.loads(Path('shared/journey/terms.json').read_text())
    aliases=json.loads(Path('shared/language/targets.json').read_text())
    for k,t in d['targets'].items():
        t['names']=aliases[k]['aliases']
        if t['kind']=='RESOURCE':
            places=t['resource'].get('places','').split('|')
            t['anchor']=next((v['id'] for v in d['targets'].values() if v['kind']=='PLACE' and v['title'] in places),'')
    assert set(d['terms'])-set(d['targets'])=={'events'}
    print('Nav',len(tiles),'rectangles,',len(joints),'edges')
    import collections
    d['targets']['resource:eprint']['anchor']='door:library-east-1ujcrvu'
    d['targets']['resource:clubs']['anchor']='point:clubs'
    # A hinge is on the shared edge of the two eroded rectangles, so the
    # segments on either side stay entirely in one convex walkable region.
    coords=[[(a+c)/2,(b+e)/2] for a,b,c,e in tiles]
    arcs=[]
    for a,b in joints:
        x,y,l,r=tiles[a];X,Y,L,R=tiles[b]
        lo=max(x,X);hi=min(l,L);top=max(y,Y);bottom=min(r,R)
        assert (lo-hi==1 and top<=bottom) or (top-bottom==1 and lo<=hi)
        h=len(coords)
        coords.append([(lo+hi)/2,(top+bottom)/2])
        arcs.append([a,h]);arcs.append([h,b])
    ports=[]
    def attach(scene,p):
        a,b=d['scenes'][scene]['slice']
        x,y=p['x'],p['y']
        def dist(i):
            l,t,r,b=tiles[i]
            return max(l-x,0,x-r)**2+max(t-y,0,y-b)**2
        idx=min(range(a,b),key=dist)
        assert dist(idx)<10,(scene,p,dist(idx))
        pt=len(coords);coords.append([x,y]);arcs.append([idx,pt])
        return pt
    for door in d['doors']:
        if door['active']:
            a=attach('campus',door['outside'])
            b=attach(door['scene'],door['inside'])
            ports.append([a,b,door['id']])
    d['nav']=dict(revision=9,tiles=tiles,coords=coords,arcs=arcs,ports=ports)
    import unicodedata
    def norm(x):
        return re.sub(r'[\s\-·_:/’\'.,，。？?]+','',unicodedata.normalize('NFKC',x).lower())
    index=[]
    for key,t in [*d['targets'].items(),('events',dict(kind='event',names=[]))]:
        if t.get('retired') or t.get('silent') and not t.get('directory'):continue
        short,aliases,uses=d['terms'].get(key,['','',''])
        labels=d['words'].get('target.'+key+'.title',[]) + [t.get('title','')]
        names=aliases.split('|')+t.get('names',[])+[t.get('profile',{}).get('label',''),key.partition(':')[2]]
        row=[key,t['kind'],norm(short),list(dict.fromkeys(norm(n) for n in labels if n)),list(dict.fromkeys(norm(n) for n in names if n)),norm(uses+'|'+t.get('keywords',''))]
        index.append(row)
    # Keep tour labels, doors and services attached to the same bilingual entry.
    owners={'moment:'+s[0]:s[1] for a in json.loads(Path('shared/campus/walks.json').read_text()) for s in a['stops']}
    owners['moment:south-gate-first-light']='place:south-gate'
    extra={'place:sports-complex':['SPC'],'place:visitor-center':['VCT'],
           'place:administration-building':['ADB'],'place:community-center-e':['CCT'],
           'place:community-center-w':['CCT'],'place:undergraduate-student-residence-courtyard':['二期本科生公寓']}
    for shot in d['lookouts']:
        to=shot['to']
        owner=owners.get(to) or next(k for k,t in d['targets'].items() if k.startswith('place:') and to in t.get('doors',[]))
        shot['place']=owner
        extra.setdefault(owner,[]).extend(shot['title']+d['moments'].get(to,{}).get('title',[]))
    for row in index:
        if row[0] in extra:
            row[3]=list(dict.fromkeys(row[3]+[norm(q) for q in extra[row[0]]]))
    d['finder']=index
    Path('server/src/main/resources/static/journal/finder-index.json').write_text(json.dumps(index,ensure_ascii=False,indent=1)+'\n')
