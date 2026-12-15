"""Shared boxes are in engine metres. Positions are centres, then XYZ sizes."""
from pathlib import Path

def make(d):
    k=d['meterScale']
    x0,y0,e,s=d['anchor']
    wood,brass,ink,jade,leaf,paper='ad684b','ffcb7b','173e4a','4ae4c0','448b71','fff4d6'
    for scene,info in d['scenes'].items():
        outside=scene=='campus'
        batches={}
        def box(x,y,z,w,h,b,color):
            batches.setdefault(color,[]).append([round(i,4) for i in (x,y,z,w,h,b)])
        def pos(a,b):
            return ((a-x0)/k+e,(b-y0)/k+s) if outside else (a/k,b/k)
        if not outside:
            box(info['w']/2/k,-.3,info['h']/2/k,info['w']/k,.3,info['h']/k,'385063')
            for a,b,width in info['runs']:
                box(a/k,-.08,b/k,width/k,.16,1/k,'ebdabc')
            for room in info.get('rooms',[]):
                for loop in room['bounds']:
                    for (u,v),(a,b) in zip(loop,loop[1:]):
                        # Low border leaves passage and room labels unobstructed.
                        box((a+u)/2/k,.015,(b+v)/2/k,max(.1,abs(a-u)/k),.03,max(.1,abs(b-v)/k),wood)
        for door in d['doors']:
            if not outside and door['scene']!=scene: continue
            p=door['outside' if outside else 'inside']
            x,z=pos(p['x'],p['y'])
            for side in (-1.75,1.75):
                box(x+side*door['dy'],1.3,z+side*door['dx'],.14,2.6,.14,ink)
            box(x,2.62,z,.16+3.5*abs(door['dy']),.15,.16+3.5*abs(door['dx']),jade)
        for t in d['targets'].values():
            if t.get('scene')!=scene or t['kind'] not in ['SEAT','NPC','CLUB','CAT','POINT','FACILITY']:continue
            x,z=pos(t['x'],t['y'])
            if t['kind']=='SEAT':
                box(x,.33,z,1,.65,.9,wood)
                box(x,.75,z-.42,1,.75,.1,leaf)
            elif t['kind'] in ['POINT','FACILITY']:
                box(x,.07,z,3,.14,3,brass)
                box(x,.16,z,2.7,.06,2.7,ink)
                box(x,1.8,z,.42,1.25,.42,jade)
        if outside:
            # Walkable south apron extends beyond the photogrammetry cut. Keep all collision cells intact.
            sx,sz=pos(d['spawn']['x'],d['spawn']['y'])
            box(sx,-.18,sz+12,240,.31,56,'879f92')
            for i in range(-25,26):
                for j in range(-4,15):
                    box(sx+i*2,-.026,sz+j*1.3,1.988,.05,1.286,['bdc3ae','bbc2ac','c5c7b5'][(i+j)%3])
            for x in [-3.5,3.5]:
                box(sx+x,-.006,sz+6.5,.11,.014,24.5,'dfc28a')
                box(sx+x+.13,-.006,sz+6.5,.05,.014,24.5,'758b7c')
            for kind,pairs in d['furniture']:
                xs,ns=zip(*pairs)
                x,z=sum(xs)/len(xs),-sum(ns)/len(ns)
                if kind in ('lamp','streetLamp','deckLight'):
                    h=3 if kind!='deckLight' else .38
                    box(x,h/2,z,.09,h,.09,ink)
                    box(x,h,z,.42,.25,.42,brass)
                if kind in ('bench','fence','net'):
                    box(x,.5,z,max(.12,max(xs)-min(xs)),.18,max(.12,max(ns)-min(ns)),wood)
            d['garden']=[]
            for line in Path('data/campus-model/garden-scenes.tsv').read_text().splitlines():
                if not line or line.startswith('#'): continue
                kind,*args=line.split()
                if kind=='@':
                    if args[0]=='door':
                        name=next(p['name'] for p in d['plans'] if p['group']==args[1])
                        origin=next(t['sill'] for t in d['doors'] if t['dy']==1 and t['building']==name)
                        u,v=origin['x'],origin['y']
                    else: u,v=map(float,args)
                    continue
                for arg in args:
                    a,b,*rot=map(float,arg.split(','))
                    x,z=pos(u+a,v+b)
                    d['garden'].append([kind,u+a,v+b,*rot])
                    if kind in ('FLOWER_BOX','HEDGE','HYDRANGEA','BENCH','STOOL','TABLE'):
                        w,l=(.68,2.2) if rot and rot[0]%2 else (2.2,.68)
                        box(x,.34,z,w,.55,l,wood)
                        if kind in ('FLOWER_BOX','HEDGE','HYDRANGEA'):
                            box(x,.8,z,w,.52,l,leaf)
                            for off in (-.31,.0,.31):box(x+w*off,1.1,z+l*off,.3,.2,.3,'f8aa95')
                    elif kind in ('SIGNPOST','MAP_CASE','NOTICE','PATHLIGHT','STREETLIGHT','BOLLARD'):
                        box(x,.69,z,.12,1.38,.12,ink)
                        box(x,1.43,z,1.2 if kind in ('SIGNPOST','MAP_CASE','NOTICE') else .26,.52,.24,brass)
        info['boxes']=batches
