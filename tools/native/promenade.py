"""Authored activity zones. Bake lanes against the same mask the player uses."""
from pathlib import Path
import json, math
import numpy as np

def compile_walks(data):
    walks=json.loads(Path('shared/campus/walks.json').read_text())
    used=set()
    for i,walk in enumerate(walks):
        ids=[]
        for slug,place,service,zh,en in walk.pop('stops'):
            key='moment:'+slug
            assert key not in used and place in data['targets'] and service in data['targets']
            used.add(key)
            ids.append(key)
            data['moments'][key].update(kind='VIEW',tour=i,story=[zh,en],place=place,service=service)
        walk['ids']=ids
    assert used==data['moments'].keys()
    data['walks']=walks
    data['roomCodes']={'AB':'place:academic-building','IB':'place:innovation-building',
                       'CCTE':'place:community-center-e','CCTW':'place:community-center-w',
                       'LIB':'place:library','SC':'place:sports-complex'}
    assert all(data['targets'][key].get('doors') for key in data['roomCodes'].values())

# East/west and north/south lanes only. Find the closest long, continuous
# strip to each seed, allowing for narrow paths and planted setbacks.
def compile_lanes(data):
    w,h=(data['scenes']['campus'][i] for i in ('w','h'))
    mask=np.unpackbits(np.frombuffer(Path('server/src/main/resources/geometry/campus.stand').read_bytes(),np.uint8),bitorder='little')[:h*w].reshape(h,w).copy()
    walkable=mask.copy()
    u,v,e,s=data['anchor']
    scale=data['meterScale']
    def exclude(x,y,r):
        a,b=round(x),round(y)
        mask[max(0,b-r):b+r+1,max(0,a-r):a+r+1]=0
    for door in data['doors']:
        p=door['trigger']
        exclude(p['x'],p['y'],6)
    for t in data['targets'].values():
        if t.get('scene')=='campus' and t['kind'] in ('CAT','POINT','NPC','FACILITY'):
            exclude(t['x'],t['y'],8 if t['kind']=='POINT' else 3)
    for key,items in data['iris']['campus'].items():
        if key.startswith('canopy') or key in ['bench','planter','posters','lantern','rack','parcel','bicycle','bicycleOchre','bins','vending','bed0','bed1','bed2']:
            for x,_,z,k,_ in items:exclude((x-e)*scale+u,(z-s)*scale+v,2 if key.startswith('canopy') else 3)
    # Stadium axes fitted to the pitch and running oval in plans.tsv.
    # Distance samples share a start line on the west straight, heading north.
    def lap(radius):
        curve=math.pi*radius
        perimeter=156+2*curve
        samples=[]
        for step in range(400):
            f=step*perimeter/400
            if f<39:x,z=-radius,-f
            elif f<39+curve:
                a=(f-39)/radius
                x,z=-radius*math.cos(a),-39-radius*math.sin(a)
            elif f<117+curve:x,z=radius,f-78-curve
            elif f<117+2*curve:
                a=(f-117-curve)/radius
                x,z=radius*math.cos(a),39+radius*math.sin(a)
            else:x,z=-radius,perimeter-f
            a=u+(317.09+x-.017*z-e)*scale
            b=v+(-140+z+.017*x-s)*scale
            assert walkable[round(b),round(a)],(radius,step)
            samples.append([round(a,4),round(b,4)])
        return samples,perimeter
    line,_=lap(40.21)
    data['startLine']=dict(id='track',scene='campus',kind='VIEW',x=line[0][0],y=line[0][1],path=line)
    spawn=data['spawn']
    for dx,dz,_,_,_ in data['travel']['platforms']:exclude(spawn['x']+scale*dx,spawn['y']+scale*dz,3)
    # Reserve the centre for the local avatar and its standard camera.
    mask[1120:1200,1268:1272]=0
    zones=[
        ('gate',1269,1166,'wwwb'),('square',1269,995,'wwb'),('library',1174,819,'wwwb'),
        ('academic',776,609,'wwww'),('west',691,731,'wwb'),('study',941,810,'ww'),
        ('community',1260,690,'wwbw'),('dining',1068,685,'www'),('court',510,599,'ww'),
        ('lake',609,786,'ww'),('lab',649,1004,'wwb'),('residence',1121,265,'wwb'),
        ('hall',1227,468,'wwb'),('track',1520,381,'rrrw'),('gym',1596,683,'rrw'),
        ('north',1693,177,'wb'),('visitor',1387,991,'ww'),('westgate',163,686,'wb'),
        ('hoops',330,932,'rr'),('stars',429,1072,'ww'),('garden',1272,855,'wb'),
        ('research',892,1032,'ww'),('tennis',1482,274,'rw'),('quad',483,475,'ww')]
    looks=['club:a-cappella','club:piano','club:jazz','club:acoustic-guitar','club:pop-music','club:folk-music','club:original-music']
    lanes=[]
    for zone,cx,cy,roles in zones:
        for index,role in enumerate(roles):
            if zone=='track' and role=='r':
                loop,metres=lap([37.77,40.21,41.43][index])
                lanes.append(dict(zone=zone,look=['club:badminton','npc:field_1','npc:sports_1'][index],
                                  role=role,loop=loop,length=round(metres*scale,3),speed=[3.54,3.26,3.7][index],
                                  modes=['mist','gold','neutral','noon']+(['night'] if index==0 else []),
                                  phase=[.013,.038,.087][index]))
                continue
            length={'b':100,'w':52,'r':82}[role]
            best=None
            for axis,plane,x,y in [(0,mask,cx,cy),(1,mask.T,cy,cx)]:
                for row in range(y-44,y+45):
                    start=x-length
                    line=plane[row,start:x+length]
                    ends=np.flatnonzero(np.diff(np.r_[0,line,0])).reshape(-1,2)
                    for left,right in ends:
                        left,right=int(left),int(right)
                        n=min(length,right-left-5)
                        if n<({'w':18,'b':44,'r':28}[role]):continue
                        a=max(left+2,min(length-n//2,right-n-3))+start
                        score=(row-y)**2+(a+n*.5-x)**2+.42*(length-n)**2
                        if best is None or score<best[0]:best=(score,axis,row,a,n)
            if best is None:continue
            _,axis,row,a,n=best
            plane=mask.T if axis else mask
            # Reserve space for each walker, including their turns.
            plane[row-2:row+3,a:a+n+1]=0
            x,y=(row,a) if axis else (a,row)
            if zone=='gate' and role=='b' and axis:
                # Stop on the paved apron rather than crossing the lawn.
                n=min(n,1224-y)
                if n<24:continue
            i=len(lanes)
            look=looks[i%len(looks)]
            if role=='r':look=['club:badminton','npc:field_1','npc:sports_1'][i%3]
            if role=='w' and index==1:look=['club:astronomy','club:ai','club:bakery'][i%3]
            speed={'w':1.44,'r':3.54,'b':3.9}[role]
            # One permanent walker, with additional traffic during class
            # changes, afternoon sports and the evening return to residences.
            modes=['neutral','noon','gold','mist','night']
            if index>0:
                modes=['neutral','noon','gold']
                if zone in ('hall','residence','north'):modes=['gold','night']
                elif role=='r':modes=['mist','gold']
                elif role=='b':modes=['mist','neutral','noon','gold']
                elif index>=2:modes=['noon']
            lanes.append(dict(zone=zone,look=look,role=role,x=x,y=y,dx=1-axis,dy=axis,
                              length=n,speed=speed,modes=modes,phase=round((.23+i*.381966)%1,5)))
    assert len(lanes)>=40 and all(any(t['zone']==key for t in lanes) for key,*_ in zones)
    print('Promenade',len(lanes),'lanes',len(zones),'zones')
    data['lanes']=lanes
    # One crank revolution. Solve the hip and knee against a pedal circle
    # using the campus rig's two 418 mm links. Keep the palms on the grips.
    poses={'Hips@':[0,.112,0],'Spine':[.32,0,0],'Chest':[.12,0,0],'Head':[-.36,0,0]}
    for side in 'LR':
        poses['Shoulder'+side]=[0,0,0]
        poses['Arm'+side]=[-.22,0,0]
        poses['Forearm'+side]=[-.51,0,0]
        poses['Hand'+side]=[.21,0,0]
        poses['Toe'+side]=[0,0,0]
    keys={k:[v]*33 for k,v in poses.items()}
    for side in 'LR':
        for i in range(33):
            angle=math.tau*i/32+(math.pi if side=='R' else 0)
            z=.052+.119*math.cos(angle)
            drop=.585-.119*math.sin(angle)
            bend=math.acos(math.hypot(drop,z)/.836)
            hip=-math.atan2(z,drop)-bend
            for bone,val in [('Thigh',hip),('Shin',2*bend),('Ankle',-hip-2*bend)]:
                keys.setdefault(bone+side,[]).append([round(val,5),0,0])
    data['cyclePose']={'frames':32,'keys':keys}
