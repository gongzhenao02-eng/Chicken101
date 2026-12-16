"""Compile twelve bilingual campus observations onto verified walkable cells."""
import json, math
from pathlib import Path

def _bits(path):
    return Path(path).read_bytes()

def _clear(bits, scene, x, y):
    ix,iy=round(x),round(y)
    if ix<0 or iy<0 or ix>=scene['w'] or iy>=scene['h']:
        return False
    i=iy*scene['w']+ix
    return bool(bits[i>>3] & 1<<(i&7))

def compile_moments(rules, geometry='server/src/main/resources/geometry'):
    source=json.loads(Path('shared/campus/moments.json').read_text())
    targets=rules['targets']
    scene=rules['scenes']['campus']
    bits=_bits(Path(geometry)/'campus.stand')
    interactive=[(t['x'],t['y']) for t in targets.values()
                 if t.get('scene')=='campus' and 'x' in t and
                 t.get('kind') in ('NPC','CAT','POINT','SEAT','CLUB','FACILITY')]
    occupied=[]
    moments={}
    for raw in source:
        anchor=targets.get(raw['anchor'])
        if not anchor or anchor.get('scene')!='campus' or 'x' not in anchor:
            raise ValueError('moment anchor '+raw['id'])
        want=(anchor['x']+raw['offset'][0],anchor['y']+raw['offset'][1])
        candidates=[]
        # Deterministic rings keep the authored location whenever it is safe,
        # then look for the nearest clear patch without altering collision.
        for radius in range(0,115):
            count=max(1,8*radius)
            for i in range(count):
                a=math.tau*i/count
                x=want[0]+radius*math.cos(a)
                y=want[1]+radius*math.sin(a)
                if not _clear(bits,scene,x,y):continue
                # Interaction discs may not overlap. Original services always
                # retain their complete 20-unit reach and views remain unique.
                if any((x-a)**2+(y-b)**2<52**2 for a,b in occupied):continue
                if any((x-a)**2+(y-b)**2<46**2 for a,b in interactive):continue
                candidates.append(((x-want[0])**2+(y-want[1])**2,x,y))
            if candidates:break
        if not candidates:raise ValueError('no clear moment '+raw['id'])
        _,x,y=min(candidates)
        # Publish integer grid coordinates so Python, JavaScript and Godot
        # cannot disagree on half-cell rounding at an interaction point.
        x,y=round(x),round(y)
        item={k:v for k,v in raw.items() if k not in ('anchor','offset')}
        item.update(scene='campus',x=x,y=y,radius=24)
        if item['id'] in moments or len(item['title'])!=2 or len(item['details'])!=3:
            raise ValueError('invalid moment '+item['id'])
        moments[item['id']]=item
        occupied.append((x,y))
    if len(moments)!=12:raise ValueError('twelve moments required')
    rules['moments']=moments
    rules['stamps']['campus-observer']={'zh':'校园十二景','en':'Twelve Campus Views'}
    return moments
