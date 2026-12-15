"""Flower Court. Build original reliefs once for both clients.
No engine-specific copies of the planting plan or change to the collision map.
All meshes are small palettes with baked vertex light, in metres.
"""
import json, struct, random
from math import pi,sin,cos
import numpy as np
from mesh import Mesh,pigment

TAU=pi*2
cream='fff4ce'
honey='ffbf4b'
pine='174f58'
shell='ffd29b'
rose='fa7783'
white='fffdf0'
bark='9a5842'
jade='308c7b'

class Sculpture(Mesh):
    def __init__(self):
        super().__init__({'a':0},1)
    def blob(self,c,pos,r,n=7,m=4,rot=0,p=1):
        self.oval('a',c,pos,r,n,m,p,rot)
    def reed(self,c,A,B,w,n=6):
        self.rod('a',c,A,B,w,n=n)
    def disk(self,c,x,y,z,w,h,r=None,n=12):
        self.skin('a',c,[(y-h*.5,.001,.001,x,z),(y-h*.47,w,w,x,z),
            (y+h*.47,r or w,r or w,x,z),(y+h*.5,.001,.001,x,z)],n)
    def bloom(self,x,y,z,r,c=white,n=5):
        for i in range(n):
            u=i*TAU/n
            self.blob(c,(x+r*.65*sin(u),y+r*.65*cos(u),z),(.48*r,.73*r,.38*r),5,2,-u)
        self.blob(honey,(x,y,z+.32*r),(.51*r,.51*r,.4*r),6,4)
    def torus(self,c,x,y,z,w,d,n=48):
        rings=[]
        for i in range(7):
            u=TAU*i/6
            rings.append((y+d*sin(u),w+d*cos(u),w+d*cos(u),x,z))
        self.skin('a',c,rings,n)
    def shade(self):
        v,f=self.finish()
        # Sky fill and peach rim baked over local curvature. Re-tint by weather at runtime.
        light=np.clip(v[:,3:6]@np.array([-.46,.79,.38]),0,1)[:,None]
        rgb=v[:,8:11]*(np.array([.58,.68,.82])+light*np.array([.66,.57,.43]))
        rgb+=np.maximum(0,v[:,4:5])**5*np.array([.085,.063,.035])
        # Merge the seams and tiny cap rings of the swept solids. Removing
        # the degenerate faces matters more than reducing silhouette quality.
        points=v[:,:3]
        _,idx,inv=np.unique(np.round(points,3),axis=0,return_index=True,return_inverse=True)
        f=inv.reshape(-1)[f]
        f=f[(f[:,0]!=f[:,1]) & (f[:,1]!=f[:,2]) & (f[:,0]!=f[:,2])]
        return points[idx],np.clip(rgb[idx],0,1),f

def crown(seed,low):
    s=Sculpture()
    rnd=random.Random(81+seed)
    colors=[('376658','398c64','62b761','9bd662','d8ed87'),('2e736c','3ca288','63c494','8cdb99','d1f499'),
            ('ac4757','df6576','f5979b','ffbdba','fff1d0'),('97512b','dc8638','ffab43','ffd36a','fff0a7')][seed]
    s.disk('81553e',0,1.55,0,.253,3.18,.154,n=7)
    if low:
        s.blob(colors[2],(0,3.58,0),(1.93,1.71,1.9),7,4)
        s.blob(colors[3],(.23,4.48,0),(1.45,1.12,1.38),6,4)
        return s
    for x,z in [(-1,.3),(.82,.5),(.09,-.76)]:
        s.reed(bark,(0,1.22,0),(x,2.95,z),.114)
    s.blob(colors[0],(0,3.24,0),(1.64,1.42,1.58),9,5)
    for i in range(14):
        u=i*2.4
        h=i/13
        x=(1.49-.93*h)*cos(u);z=(1.44-.95*h)*sin(u)
        r=rnd.uniform(.76,1.06)
        y=2.975+1.88*h+.29*rnd.random()
        s.blob(colors[1+int(h*2.85)],(x,y,z),(r,.94*r,r*.98),7,4)
        for j in range(2):
            a=u+.63-j*1.1
            s.blob(colors[2+int(h*2.25)],(x+.59*cos(a),y+.49*r,z+.61*sin(a)),(.312,.218,.32),5,3,a)
    for i in range(11):
        u=i*2.4
        s.blob(colors[4],(1.88*sin(u),3.69+.53*cos(3*u),1.88*cos(u)),(.127,.067,.079),4,3,u)
    return s

def small(kind):
    """A second, opaque mesh tier for garden furniture in aerial views."""
    s=Sculpture()
    if kind.startswith("bed"):
        s.blob("49a773",(0,.327,0),(1.32,.521,.839),7,4)
        c=[rose,"e0b8ff",honey][int(kind[-1])]
        for i in range(6):
            s.blob(cream if i%3==0 else c,(-.94+i*.381,.728,.317*cos(i*2.4)),(.167,.148,.168),4,2)
    if kind=="lantern":
        s.disk(pine,0,1.37,0,.153,2.74,.088,5)
        s.disk("ffdd80",0,3.02,0,.323,.694,.36,6)
        s.disk(jade,0,3.62,0,.517,.557,.045,6)
    if kind=="seal":
        for i,(c,w) in enumerate([(pine,2.935),(honey,2.89),(cream,2.748),("63bdab",2.444),(cream,1.128)]):
            s.disk(c,0,.003+i*.002,0,w,.003,n=28)
    if kind=="shelf":
        s.blob(bark,(0,1.221,0),(1.545,1.13,.325),8,4,p=.21)
        for i in range(3):
            for j in range(5):
                s.blob([cream,"75be93",pine,"c29376","699db6"][(i+j)%5],(j*.557-1.131,.559+i*.712,.332),(.26,.279,.052),6,3,p=.27)
    return s

def lamp():
    s=Sculpture()
    for mat,y,w,h,r in [(pine,.1,.32,.2,.295),(honey,.231,.278,.065,.265),(jade,.43,.245,.39,.154),
        (pine,1.53,.105,2.04,.073),(honey,.681,.176,.081,.131),(honey,2.298,.154,.075,.152),
        (pine,2.49,.14,.29,.388),(honey,2.656,.416,.066,.41),('ffdd80',3.02,.298,.68,.36),
        (pine,3.427,.532,.167,.388),(jade,3.682,.42,.36,.105),(honey,3.886,.12,.12,.082)]:
        s.disk(mat,0,y,0,w,h,r,8)
    for i in range(6):
        u=(i+.5)*TAU/6
        s.reed(pine,(.32*cos(u),2.688,.32*sin(u)),(.379*cos(u),3.39,.379*sin(u)),.029,4)
    s.blob('ffed9c',(0,4.026,0),(.132,.172,.132),8,5)
    s.bloom(0,2.5,.213,.132)
    return s

def garden(seed):
    rnd=random.Random(seed+2377)
    s=Sculpture()
    colors=[[white,rose,'ffae68'],['bba1ff',white,'ffa4c5'],['ffbe43',white,'fff681']][seed]
    s.blob('3a9b71',(0,.24,0),(1.31,.42,.822),9,5)
    for i in range(9):
        x=rnd.uniform(-1.09,1.09);z=rnd.uniform(-.46,.61)
        r=rnd.uniform(.21,.43)
        s.blob(rnd.choice(['79c95c','99d961','47ae6c','52b787']),(x,.378,z),(r,1.22*r,r),6,4,x)
        for j in range(2):
            s.blob('b8e77a' if j else '64c569',(x+j*.235,.493,z+.26),(.101,.318,.118),5,2,j*1.65-.826)
        if i<6:
            s.bloom(x,.51+rnd.random()*.427,z+.31,rnd.uniform(.084,.154),colors[i%3])
    return s

def medal():
    s=Sculpture()
    # Compass rose set flush in the arrival paving.
    for i,(c,r) in enumerate([(pine,2.933),(honey,2.893),(cream,2.822),('358b88',2.639),('5eaea0',2.452)]):
        s.disk(c,0,.0018+i*.0013,0,r,.002,n=72)
    for i in range(24):
        u=i*TAU/24
        s.blob(rose if i%3==0 else honey,(2.729*sin(u),.012,2.729*cos(u)),(.066,.004,.06),6,3)
        if i%3==0:
            for k in [-1,1]:
                a=u+.146*k
                s.reed('ffe2a0',(.92*sin(a),.007,.92*cos(a)),(2.35*sin(u),.007,2.35*cos(u)),.027,5)
        else:s.blob('c8f1cb',(1.91*sin(u),.008,1.91*cos(u)),(.079,.017,.079),5,3)
    s.disk('ffe0a1',0,.009,0,1.24,.002,n=56)
    s.disk('fff3ce',0,.011,0,1.149,.002,n=56)
    return s

def flag():
    s=Sculpture()
    s.reed(pine,(-.21,4.05,0),(1.49,4.05,0),.056)
    s.disk(pine,0,2.065,0,.085,4.12,.062)
    s.disk(honey,0,.22,0,.221,.44,.18)
    s.blob(honey,(0,4.27,0),(.136,.179,.135))
    s.blob('12667a',(.752,2.954,0),(.512,1.082,.058),8,6,p=.24)
    for x in [.344,1.159]:
        s.reed('f7c469',(x,1.94,.045),(x,4,.045),.021)
    for face in [1,-1]:s.bloom(.754,3.292,.093*face,.231)
    s.blob(honey,(.754,3.292,-.165),(.116,.116,.092))
    for i,w in enumerate([.245,.15,.076]):
        for face in [1,-1]:s.reed(shell,(.75-w,2.685-i*.18,.082*face),(.75+w,2.685-i*.18,.082*face),.021)
    for x in [.35,.755,1.16]:
        s.blob(honey,(x,1.86,.02),(.051,.137,.058))
    return s

def bunting():
    s=Sculpture()
    def cord(x):return (x,4.891+.026*x*x,0)
    for i in range(-10,10):
        a=cord(i*.82)
        z=cord((i+1)*.82)
        s.reed('995835',a,z,.019,4)
        x,y,_=cord((i+.5)*.82)
        if i%2:
            s.skin('a',[rose,honey,jade,cream,'8b94cb'][i%5],[(y-.625,.012,.009,x+.062,.083),(y-.055,.288,.038,x,0),(y,.272,.029,x,0)],4,.38)
        else:
            s.reed('875331',(x,y,0),(x,y-.198,0),.034,4)
            s.blob('fff3af',(x,y-.259,0),(.116,.166,.121))
    return s

def pot():
    s=Sculpture()
    s.disk('ba6952',0,.344,0,.312,.699,.45)
    s.disk('ffc984',0,.639,0,.481,.115)
    for i in range(11):
        a=i*2.398
        r=.251+.11*cos(3*a)
        s.blob('24926b' if i%2 else '74c46b',(r*cos(a),1.04+r*cos(2*a),r*sin(a)),(.183,.477,.24),7,4,-cos(a)*.79)
    s.bloom(.01,1.136,.38,.197)
    return s

def bench():
    s=Sculpture()
    for sign in (-1,1):
        for z in [-.237,.237]:s.reed(pine,(sign*.828,0,z),(sign*.828,.517,z),.052)
        s.reed(pine,(sign*.828,.472,-.237),(sign*.828,1.228,-.328),.061)
        s.blob(honey,(sign*.828,1.229,-.328),(.081,.082,.084))
    for y in [.79,1.064]:
        s.blob('bc7144',(0,y,-.311),(1.075,.117,.047),8,4,p=.24)
    for z in [-.186,.018,.222]:s.blob('e49859',(0,.522,z),(1.06,.049,.098),8,4,p=.24)
    return s

def case():
    s=Sculpture()
    for x in [-1.47,1.47]:
        s.blob(bark,(x,1.197,0),(.089,1.18,.339),6,4,p=.25)
        s.blob(honey,(x,2.433,0),(.123,.111,.11))
    for y in [0.161,.892,1.636,2.334]:s.blob('a8623f',(0,y,0),(1.573,.063,.354),8,4,p=.21)
    for i in range(3):
        for j in range(11):
            w=.188+.09*sin(i*13+j*27)
            x=(j-5)*.243
            y=.235+.733*i+w
            c=[jade,cream,'447a96','eaa26a',pine,'c06c60','97b671'][(i*5+j*2)%7]
            s.blob(c,(x,y,.012),(.109,w,.28),6,4,p=.23)
            s.reed(honey,(x-.078,y+w*.51,.283),(x+.078,y+w*.51,.283),.012,4)
    return s

def portal():
    s=Sculpture()
    s.disk(pine,0,.041,0,1.575,.081,n=40)
    s.disk(honey,0,.087,0,1.487,.016,n=40)
    s.disk(jade,0,.104,0,1.399,.017,n=40)
    s.torus('ffde93',0,.134,0,1.189,.028)
    for i in range(8):
        a=i*pi*.25
        s.blob(cream,(1.351*sin(a),.132,1.351*cos(a)),(.061,.027,.065),5,3)
    for i in range(5):
        u=i*TAU/5
        s.blob('b8fcdd',(.223*sin(u),3.526+.236*cos(u),0),(.131,.276,.111),7,4,-u)
    s.blob(honey,(0,3.516,.128),(.145,.163,.119))
    return s

def reading_table():
    s=Sculpture()
    for dx in (-.975,.975):
        for dz in (-.42,.42):
            s.reed(bark,(dx,0,dz),(dx,.921,dz),.076)
            s.disk(honey,dx,.12,dz,.095,.152)
    s.blob('c78458',(0,.903,0),(1.351,.119,.69),12,6,p=.172)
    s.blob('31716d',(-.395,1.024,.037),(.644,.027,.453),8,4,p=.218)
    for sign in [-1,1]:
        x=-.414+sign*.233
        s.blob(cream,(x,1.076,.08),(.229,.049,.349),8,4,-sign*.152,p=.32)
        for z in [.0,.097,.194]:s.reed('a26a4a',(x-.12,1.125,z),(x+.133,1.125,z),.01,4)
    s.disk(pine,.823,1.071,-.212,.177,.129)
    s.reed(honey,(.823,1.086,-.212),(.823,1.687,-.212),.022)
    s.disk('fbbe58',.823,1.637,-.212,.292,.39,.145)
    s.blob('fff1b7',(.823,1.471,-.212),(.135,.129,.135))
    return s

def make(path,source,data):
    raw=source.read_bytes()
    g=json.loads(raw[20:20+struct.unpack_from('<I',raw,12)[0]])
    rnd=random.Random(2207)
    objects={'desk':reading_table(),'shelf':case(),'bench':bench(),'orbit':portal(),'lantern':lamp(),'seal':medal(),'pennant':flag(),'cord':bunting(),'planter':pot()}
    for i in range(4):
        objects['canopy'+str(i)]=crown(i,False)
        objects['distant'+str(i)]=crown(i,True)
    for i in range(3):objects['bed'+str(i)]=garden(i)
    for key in ['bed0','bed1','bed2','lantern','seal','shelf']:
        objects['far'+key]=small(key)
    layout={'campus':{}}
    def add(k,x,z,scale=1,angle=0,y=0,room='campus'):
        layout.setdefault(room,{}).setdefault(k,[]).append([round(a,3) for a in (x,y,z,scale,angle)])
    def tree(x,z,scale,kind):
        add('canopy'+str(kind),x,z,scale,rnd.random()*TAU)
    for node in g['nodes']:
        for id in node.get('children',[]):
            spec=g['nodes'][id]
            names=[g['materials'][p['material']]['name'] for p in g['meshes'][spec['mesh']]['primitives']]
            if not all(n.startswith('Canopy') for n in names):continue
            x,y,z=spec['translation']
            tint=int(2.5+sin(x*.098)+cos(z*.083))%5
            tree(x,z,max(.59,min(2.31,y/2.77)),[0,1,0,1,3][tint] if rnd.random()>.112 else 2)
    u,v,east,south=data['anchor']
    k=data['meterScale']
    x=east+(data['spawn']['x']-u)/k
    z=south+(data['spawn']['y']-v)/k
    add('seal',x,z)
    add('cord',x,z-6.37)
    for sign in (-1,1):
        for i in range(-4,6):
            tree(x+sign*(8.247+.48*sin(i)),z-6.4+i*5.06,1.22+.153*cos(i),[2,0,3,1,2][i%5])
            for j in range(2):
                add('bed'+str((i+j+sign)%3),x+sign*(5.364+.448*cos(i+j)),z+i*4.11+j*1.976,.932+rnd.random()*.272,sign*1.21)
        for i in range(-3,3):
            add('lantern',x+sign*4.294,z-1.894+i*7.984,1.02)
        add('pennant',x+sign*3.632,z-5.021,1.136,0 if sign<0 else pi)
    for kind,a,b,*turn in data['garden']:
        px=east+(a-u)/k
        pz=south+(b-v)/k
        yaw=turn[0]*pi*.5 if turn else 0
        if kind in ('FLOWER_BOX','HEDGE','HYDRANGEA'):
            add('bed'+str(rnd.randrange(3)),px,pz,.968,yaw,.384)
        if kind=='BENCH':add('bench',px,pz,1,yaw)
        if kind in ('PATHLIGHT','STREETLIGHT','BOLLARD'):add('lantern',px,pz,.91)
    # Lamp posts and portals use the old coordinates. The collision source
    # and every door trigger are intentionally left untouched.
    for kind,pairs in data['furniture']:
        if kind in ('lamp','streetLamp'):
            xs,ns=zip(*pairs)
            add('lantern',sum(xs)/len(xs),-sum(ns)/len(ns),.93)
    for item in data['targets'].values():
        room=item.get('scene')
        if not room or 'x' not in item:continue
        a,b=item['x']/k,item['y']/k
        if room=='campus':
            a+=east-u/k
            b+=south-v/k
        if item['kind'] in ('POINT','FACILITY'):
            add('orbit',a,b,1,room=room)
        if room!='campus' and item['kind'] in ('NPC','SEAT'):
            add('planter',a-1.457,b-.571,.91,room=room)
            add('planter',a+1.457,b-.571,.91,room=room)
            if item['kind']=='SEAT':
                add('desk',a,b+1.293,.92,room=room)
            if room=='library' or item['kind']=='SEAT':
                for side in [-1,1]:add('shelf',a+side*1.65,b-2.69,.977,room=room)
            else:add('pennant',a-2.187,b-1.645,.77,room=room)
    for sign in [-1,1]:
        for i in range(7):
            add('bed'+str(i%3),x+sign*(8.34+i*2.27),south-5.46,.94)
            if i%3==0:tree(x+sign*(10.85+i*2.679),south-16.348,1.672,i%4)
        for i in range(5):
            tree(x+sign*24.493,south-13.342-i*5.147,1.435,i%3)
        for i in range(4):
            add('lantern',x+sign*3.576,z-12.122-i*3.237,.826)
        for i in range(10):
            add('bed'+str(i%3),x+sign*4.793,z-12.434-i*1.878,.92,sign*pi*.5)
    for j,door in enumerate(data['doors']):
        if not door['active']:continue
        p=door['sill']
        for sign in [-1,1]:
            dx,dy=door['dx'],door['dy']
            r=door['width']*.5/k+1.22
            a=east+(p['x']-u)/k+dy*sign*r+dx*.58
            b=south+(p['y']-v)/k-dx*sign*r+dy*.58
            add('planter',a,b,1.147)
    # Decorative bridge and tiled apron sit below the sole, with a thin
    # brass border. The original traversal masks remain authoritative.
    floor=data['scenes']['campus']['boxes']
    for i in range(32):
        for sign in [-1,1]:
            c=['ebc89b','f1d9ae','f5debc','e5c397'][(i*3+sign)%4]
            floor.setdefault(c,[]).append([x+sign*1.736,-.009,z-5.71-i*.686,3.458,.027,.674])
        for sign in [-1,1]:
            floor.setdefault('528680',[]).append([x+sign*3.611,-.009,z-5.71-i*.686,.243,.061,.673])
    for room,sc in data['scenes'].items():
        if room=='campus':continue
        # Replace hundreds of single-row boxes with continuous slabs. No
        # gaps are bridged. The boards still match the exact walkable cells.
        spans={}
        for a,h,b,w,t,q in sc['boxes'].get('ebdabc',[]):
            col=spans.setdefault((a,w),[])
            if col and abs(b-(col[-1][2]+col[-1][5]*.5+q*.5))<.004:
                col[-1][2]+=q*.5
                col[-1][5]+=q
            else:col.append([a,h,b,w,t,q])
        sc['boxes']['ebdabc']=[[round(n,4) for n in v] for run in spans.values() for v in run]

        # Dado and a trim on the non-walkable side of the north edge.
        # Continuous openings stay completely clear regardless of zoom.
        grid=np.zeros((int(sc['h']),int(sc['w'])),dtype=bool)
        for center,row,width in sc['runs']:
            left=round(center-(width-1)*.5)
            grid[row,left:left+width]=True
        north=grid & ~np.vstack((np.zeros((1,grid.shape[1]),dtype=bool),grid[:-1]))
        for row,edge in enumerate(north):
            if not edge.any():continue
            for left,right in np.flatnonzero(np.diff(np.r_[False,edge,False])).reshape(-1,2):
                if right-left<4:continue
                center=round((left+right-1)*.5/k,4)
                depth=round((row-.7)/k,4)
                width=round((right-left)/k,4)
                for material,h,t,q in [('226864',.418,.824,.157),('cf995f',.855,.075,.208),('fae4b4',.232,.051,.18)]:
                    sc['boxes'].setdefault(material,[]).append([center,h,depth,width,t,q])
                if width>8 and row>1:
                    add('planter',center-width/2+.58,depth+.29,.757,room=room)
                    add('planter',center+width/2-.58,depth+.29,.757,room=room)
    clear=[(east+(p['x']-u)/k,south+(p['y']-v)/k) for p in data['targets'].values()
           if p.get('scene')=='campus' and p.get('kind') in ('NPC','FACILITY','POINT') and 'x' in p]
    for kind,places in layout['campus'].items():
        if not kind.startswith('canopy'):continue
        for row in places:
            a,_,b,size,_=row
            if any((a-px)**2+(b-pz)**2<(size*1.95+.48)**2 for px,pz in clear):
                row[3]=min(size,.55)
    # GLB palettes. No image uploads, no per-frame tessellation.
    doc=dict(asset={'version':'2.0'},scene=0,scenes=[dict(nodes=[])],meshes=[],nodes=[],accessors=[],bufferViews=[])
    blob=bytearray()
    def vec(arr,t,ct,fmt,bounds=False):
        offset=len(blob)
        blob.extend(np.asarray(arr,dtype=fmt).tobytes())
        doc['bufferViews'].append(dict(buffer=0,byteOffset=offset,byteLength=len(blob)-offset))
        blob.extend(bytes(-len(blob)%4))
        item=dict(bufferView=len(doc['bufferViews'])-1,componentType=ct,count=len(arr),type=t)
        if ct==5121:item['normalized']=True
        if bounds:item.update(min=arr.min(0).tolist(),max=arr.max(0).tolist())
        doc['accessors'].append(item)
        return len(doc['accessors'])-1
    for i,(name,mesh) in enumerate(objects.items()):
        xyz,col,faces=mesh.shade()
        assert len(xyz)<65536
        attrs=dict(POSITION=vec(xyz,'VEC3',5126,'<f4',True),COLOR_0=vec(np.round(255*np.c_[col,np.ones(len(col))]),'VEC4',5121,'u1'))
        doc['meshes'].append(dict(name=name,primitives=[dict(attributes=attrs,indices=vec(faces.reshape(-1),'SCALAR',5123,'<u2'))]))
        doc['nodes'].append(dict(name=name,mesh=i))
        doc['scenes'][0]['nodes'].append(i)
    doc['buffers']=[dict(byteLength=len(blob))]
    header=json.dumps(doc,separators=(',',':')).encode()
    header+=b' '*(-len(header)%4)
    path.write_bytes(struct.pack('<4s4I',b'glTF',2,28+len(header)+len(blob),len(header),0x4e4f534a)+header+struct.pack('<2I',len(blob),0x004e4942)+blob)
    print('Iris',len(objects),'sculpts,',sum(len(a) for a in layout['campus'].values()),'placements')
    return layout
