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
            if not door['active'] or (not outside and door['scene']!=scene): continue
            # Main frame remains at the wall, approach is a separate navigation target.
            p=door['sill' if outside else 'inside']
            x,z=pos(p['x'],p['y'])
            if outside:
                # Leave original glazing/hardware exposed. A stone threshold and brass inlay
                # mark the same usable span as the collision sweep.
                for dist,col,w in [(1.4,'a39c85',2.8),(2.58,'cfa775',.16)]:
                    box(x+door['dx']*dist/k,.038 if w>1 else .082,z+door['dy']*dist/k,
                        (w*abs(door['dx'])+door['width']*abs(door['dy']))/k,.072,
                        (w*abs(door['dy'])+door['width']*abs(door['dx']))/k,col)
                if door['scene']=='duke-kunshan-observatory' or (door['model'] and door['no']!=6):continue
            for side in (-door['width']/2/k,door['width']/2/k):
                box(x+side*door['dy'],1.3,z+side*door['dx'],.14,2.6,.14,ink)
            box(x,2.62,z,.16+door['width']/k*abs(door['dy']),.15,.16+door['width']/k*abs(door['dx']),jade)
        for t in d['targets'].values():
            if t.get('scene')!=scene or t['kind'] not in ['SEAT','NPC','CLUB','CAT','POINT','FACILITY']:continue
            x,z=pos(t['x'],t['y'])
            if t['kind']=='SEAT':
                box(x,.33,z,1,.65,.9,wood)
                box(x,.75,z-.42,1,.75,.1,leaf)
        if outside:
            # Walkable south apron extends beyond the photogrammetry cut. Keep all collision cells intact.
            sx,sz=pos(d['spawn']['x'],d['spawn']['y'])
            box(sx,-.18,sz+12,240,.31,56,'879f92')
            box(sx,-.026,sz+6.5,102,.05,24.7,'bdc3ae')
            for x in [-3.5,3.5]:
                box(sx+x,-.006,sz+6.5,.11,.014,24.5,'dfc28a')
                box(sx+x-(.13 if x>0 else -.13),-.006,sz+6.5,.05,.014,24.5,'758b7c')
            for kind,pairs in d['furniture']:
                xs,ns=zip(*pairs)
                x,z=sum(xs)/len(xs),-sum(ns)/len(ns)
                if kind=='deckLight':
                    h=.38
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
                    # Legacy garden offsets were authored before the IB basins.
                    # Keep the movable stool on the north bank, off the water.
                    if kind=='STOOL' and -145<x<-74 and 93<z<109.5:
                        z=91.85
                        b=round((z-s)*k+y0-v,4)
                    d['garden'].append([kind,u+a,v+b,*rot])
                    if kind in ('FLOWER_BOX','HEDGE','HYDRANGEA','STOOL','TABLE'):
                        w,l=(.68,2.2) if rot and rot[0]%2 else (2.2,.68)
                        box(x,.34,z,w,.55,l,wood)
                    elif kind in ('SIGNPOST','MAP_CASE'):
                        box(x,.69,z,.12,1.38,.12,ink)
                        box(x,1.406,z,1.22,.589,.118,'264947')
                        for cap in [1.105,1.707]:
                            box(x,cap,z,1.29,.034,.171,'bc9b65')
                        box(x,.221,z,.208,.442,.198,'536a63')
        info['boxes']=batches
