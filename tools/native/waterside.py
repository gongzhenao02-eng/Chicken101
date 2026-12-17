"""V33. Hand-built render geometry in campus metres, with no collision edits."""
from math import cos, sin, pi, sqrt
import random
import numpy as np
from PIL import Image, ImageDraw
from mesh import pigment

TAU=pi*2

def leaf_field(path):
    # Coverage, relative irradiance, reflected rim. Stems share the same
    # coordinate space as their leaves so no detail floats away in the wind.
    art=Image.new('RGB',(1024,1024))
    ink=ImageDraw.Draw(art)
    rnd=random.Random(213)
    def leaf(x,y,a,l,w,key):
        dx,dy=cos(a),sin(a)
        def pt(t,h):
            return (int(x+l*t*dx-h*w*dy),int(y+l*t*dy+h*w*dx))
        for side in [-1,1]:
            ink.polygon([pt(0,0),pt(.26,side*.81),pt(.51,side),pt(.76,side*.6),pt(1,.13),pt(.52,.08)],
                        (255,min(255,key+side*15),rnd.randint(40,145)))
        ink.line([pt(0,0),pt(.52,.08),pt(.91,.12)],(255,min(255,key+41),164),2)
    def twig(x,y,ang,length,width,level):
        ax,ay=x,y
        count=9 if level==2 else 7
        for k in range(1,count+1):
            ang+=rnd.uniform(-.20,.20)
            bx=ax+length/count*cos(ang)
            by=ay+length/count*sin(ang)
            ink.line((ax,ay,bx,by),(255,73,31),max(2,int(width*(1-.81*k/count))))
            if k>=2:
                for side in [-1,1]:
                    a=ang+side*rnd.uniform(.59,1.36)
                    if level>0 and k<count:
                        twig(bx,by,a,length*(.6-.33*k/count)*rnd.uniform(.67,1.07),width*.46,level-1)
                    else:
                        l=rnd.uniform(21,53)
                        leaf(bx,by,a,l,l*rnd.uniform(.125,.219),rnd.randint(70,211))
            ax,ay=bx,by
    twig(516,906,-1.58,673,14,2)
    for i in range(2):
        twig(510,740,-2.15+i*1.19,342+76*sin(1.1*i),8,1)
    art.resize((512,512),Image.Resampling.LANCZOS).save(path)

def outline(mesh,x,y,z,r,h,angle,colors,band,seed,idx,ridge=False):
    # Use the same cluster centres as the full-detail crown. At long range
    # only the outline, upper light and dark underside span enough pixels.
    if ridge:r,h=r*1.12,h*1.12
    outer=[(x,y-.7*h,z),(x,y+h*.76,z)]
    shades=[pigment(colors[0]),pigment(colors[band+2])]
    faces=[]
    for k in range(4):
        a=angle+k*TAU/4
        outer.append((x+.8*r*cos(a),y+.15*h*sin(3*a),z+.76*r*sin(a)))
        shades.append(pigment(colors[band+1])*(.91+.14*sin(a)-.19*cos(a)))
        j,n=k+2,(k+1)%4+2
        faces.extend([(0,j,n),(1,n,j)])
    mesh.facet(outer,shades,faces)
    # All 13 clumps remain at the same heights. At the skyline the cutout
    # fans are narrower than a pixel. Widen their solid core a little instead.
    if not ridge:fronds(mesh,x,y,z,r,h,angle,colors,band,True,seed,idx,True)

def fronds(mesh,x,y,z,r,h,angle,colors,band,low,seed,idx,skyline=False):
    """Cutout branch fans on a solid inner canopy. Identical outer rim at both LODs."""
    if not hasattr(mesh,'fans'):mesh.fans=[]
    rnd=random.Random(711*seed+idx)
    for i in ((0,3,6) if skyline else range(8 if low else 18)):
        a=angle+TAU*i/5+.56*sin(i*4.01)
        dx,dz=cos(a),sin(a)
        rise=(.53+.39*rnd.random()) if i%2==0 else (-.76+.52*rnd.random())
        if seed==1 and i%2:rise=-1.12
        vx,vz=1.05*r*dx,1.05*r*dz
        if i>=5:
            a+=.77
            dx,dz=cos(a),sin(a)
            vx,vz=.918*r*dx,.918*r*dz
            rise=.1+1.09*sin(i*1.3)
        if i in (5,6,7,14,15,16,17):
            a=angle+TAU*(i-5)/3+.334*idx
            dx,dz=cos(a),sin(a)
            vx,vz=.674*r*dx,.674*r*dz
            rise=-1.07-.093*sin(3.2*i+idx)
        w=(.89 if skyline else .735 if low else .692)*r
        p=(x+dx*r*.13,y+h*(.1 if rise>=0 else -.08),z+dz*r*.13)
        # Opposed roll angles present leaf-bearing surfaces at street and aerial scales.
        roll=.808*sin(i*2.16+angle)
        def corner(k,t):
            return (p[0]+t*vx-k*w*dz,p[1]+t*h*rise+k*w*roll,p[2]+t*vz+k*w*dx)
        tone=pigment(colors[min(5,band+int(rise>0)+(i%3==0))])*(.91+.34*rnd.random())
        mesh.fans.append(([corner(-1,0),corner(1,0),corner(1,1),corner(-1,1)],tone))

def inject_fans(mesh,xyz,col,faces):
    fans=mesh.fans
    # Coordinates for cut-outs are positive. Opaque cores, bark and roots use zero.
    uv=np.zeros((len(xyz)+4*len(fans),2),'f')
    uv[len(xyz):]=np.tile([[.01,.99],[.99,.99],[.99,.01],[.01,.01]],(len(fans),1))
    extra=np.asarray([q for q,tone in fans]).reshape(-1,3)
    tint=np.vstack([np.array([tone*.58,tone*.74,tone*1.41,tone*1.24]) for q,tone in fans])
    first=np.arange(len(fans))[:,None]*4+len(xyz)
    tris=first+np.array([0,1,2,0,2,3,2,1,0,3,2,0])
    return np.vstack([xyz,extra]),np.clip(np.vstack([col,tint]),0,1),np.vstack([faces,tris.reshape(-1,3)]),uv

def pavilion(S):
    """The four existing bays are the datum. Fittings sit inside the glass line."""
    s=S()
    def beam(c,x,y,z,w,h,l):
        d,e,f=w/2,h/2,l/2
        pts=[(x+a*d,y+b*e,z+k*f) for b in [-1,1] for a,k in [(-1,-1),(-1,1),(1,1),(1,-1)]]
        for face,shade in [([0,3,2,1],.62),([4,5,6,7],1.03),([0,1,5,4],.82),
                           ([1,2,6,5],.97),([2,3,7,6],.76),([3,0,4,7],.88)]:
            # Exterior and underside remain legible through the glass.
            s.facet([pts[j] for j in face],[pigment(c)*shade]*4,[(0,1,2),(0,2,3),(2,1,0),(3,2,0)])
    brass='c2924d'
    wood='ac693b'
    ink='2f4544'
    beam('80533e',0,.558,0,20.93,.075,11.77)
    for i in range(40):
        beam(('b58259','c38b59','be8251')[i%3],(i-19.5)*.519,.599,0,.509,.016,11.67)
    for bay in range(4):
        x=(bay-1.5)*5.255
        for k in range(-11,12):
            h=4.42+.827*(k/11)**2
            beam(('b66b39','d6a364','9d5d35')[k%3],x+.224*k,h,0,.154,.108,11.81)
        for side in (-1,1):
            for t in (-1,0,1):
                z=side*(3.97+.04*sin(bay))
                a=x+t*1.05
                b=3.32+.16*cos(7*bay+t)
                s.reed(ink,(a,b,z),(a,4.84,z),.013,5)
                s.disk(brass,a,b+.117,z,.071,.17,n=9)
                s.blob('fff2b5',(a,b-.05,z),(.18,.215,.18),12,7)
                s.torus('e7b55d',a,b-.052,z,.186,.012,16)
            beam('744333',x,1.35,z,3.58,.091,1.03)
            beam('e9af6a',x,1.392,z,3.65,.036,1.062)
            for leg in (-1,1):
                beam(ink,x+1.51*leg,.962,z,.09,.738,.897)
                for offset in [-.64,.64]:
                    xx=x+leg*.87
                    zz=z+offset
                    beam('b58451',xx,1.02,zz,.49,.061,.46)
                    beam('9a6437',xx,1.31,zz+.214*(1 if offset>0 else -1),.49,.342,.046)
                    for delta in [-.18,.18]:
                        beam(ink,xx+delta,.804,zz,.036,.421,.335)
            for j in range(5):
                beam(('f5e7c4','42636a','945133','eed798','436858')[j],x-.6,1.43+.036*j,z,.41,.034,.28)
            beam('608279',x+.83,1.49,z,.14,.164,.14)
        for a in [-1,1]:
            # Brushed brass handrail inboard of the mullions
            beam('d7b070',x,1.046,a*5.73,5.25,.042,.068)
            for k in [-2,0,2]:
                beam('9b7b54',x+k, .810,a*5.73,.03,.48,.03)
    for x in [-9.45,9.45]:
        for z in [-2.5,2.5]:
            s.disk('9f6743',x,.91,z,.275,.598,.418,12)
            for k in range(24):
                a=2.4*k
                s.leaf(['4f7955','699151','395940','85a042'][k%4],(x,1.17,z),a,.47+.16*sin(k),.46+.93*(k%5)/4,.116,.15)
    return s

def lotus(S,seed,low=False):
    s=S()
    rng=random.Random(19+seed)
    # Heart-shaped waxed pads with a low radial ridge and a cupped edge.
    for i in range(12):
        a=2.4*i+seed
        x,z=.395*sqrt(i)*cos(a),.352*sqrt(i)*sin(a)
        size=rng.uniform(.165,.343)
        h=.075+rng.random()**3*.124
        center=(x,h,z)
        c=pigment(rng.choice(['3b7961','3d7660','458662','5a945d','709956','61895b']))
        tips=[center];cols=[c*.55];faces=[]
        edge_count=6 if low else 16
        for j in range(edge_count+1):
            b=a+j*(5.824/edge_count)
            r=size*(.94+.061*sin(5*b))
            tips.append((x+r*cos(b),h+.031+.053*sin(b+a)+.018*cos(4*b),z+r*sin(b)))
            cols.append(c*(.99+.178*sin(4*b)+.113*cos(7*b)))
            if j:faces.extend([(0,j,j+1),(0,j+1,j)])
        s.facet(tips,cols,faces)
        if not low and i%4==0:
            for j in range(1,16,3):s.reed('8cab67',center,tips[j],.0027,3)
    for j in range(2 if seed else 1):
        x,z=(-.52,.25) if j else (.14,-.24)
        y=.31+.174*seed+.156*j
        s.reed('597a44',(x,-.045,z),(x+.065,y,z),.009,4)
        x+=.065
        for k in range(7 if low else 21):
            t=k*2.4
            dx,dz=cos(t),sin(t)
            layer=k//7
            length=.166-.044*layer
            lift=.107+.045*layer
            def pt(w,l):
                return (x+dx*length*l-w*dz,y+lift*l*l,z+dz*length*l+w*dx)
            pts=[pt(0,0),pt(-.051,.53),pt(.0,.48),pt(.051,.53),pt(0,1)]
            s.facet(pts,[pigment(c) for c in ['eea158','ffe3dc','fff6ed','ffd5d7','ed7896' if seed else 'fff9ee']],
                    [(0,1,2),(2,3,0),(1,4,2),(2,4,3),(2,1,0),(0,3,2),(2,4,1),(3,4,2)])
        if not low:s.blob('ffbd48',(x,y+.066,z),(.042,.034,.042),7,3)
    return s

def garden(pack,rules):
    leaf_field(pack/'branches.png')
    m=rules['iris']['campus']
    m['teaHall']=[[-200.09,0,-15.78,1.,0]]
    m['atriumTrim']=[[-149.12,0,116.452,1.,0]]
    m['shoreIris']=[]
    for j,(x,z) in enumerate([(-211.7,-7.8),(-209.1,-7.8),(-207.6,-7.7),(-201.8,-7.8),(-199.4,-7.6),
                               (-195.1,-7.7),(-192.5,-7.7),(-189.4,-7.7),(-215.3,-12.1),(-215.7,-10.5),
                               (-218.6,-14.5),(-219.8,-15.5),(-213.2,-27.1),(-206.8,-26.6),(-197.4,-30.2),
                               (-143.2,93.6),(-142.,93.64),(-139.87,93.57),(-128.53,93.61),(-137.94,93.71),
                               (-115.91,93.62),(-123.25,109.13),(-132.,109.19),(-143.2,109.02),(-151.2,109.22),
                               (-164.84,93.62),(-184.46,93.62),(-189.76,93.72),(-182.31,109.23)]):
        m['shoreIris'].append([x,0,z,.89+.26*sin(j*11),j*2.398])
    for k in range(3):m['waterRose'+str(k)]=[]
    field=np.asarray(Image.open(pack/'estuary.png'))[:,:,2]
    rnd=random.Random(88016)
    # Recess from both deck and rock. Keep the central reflection clear.
    def scatter(x,z,scale):
        a,b=round(1280+x*3),round(960+z*3)
        if field[b-4:b+5,a-4:a+5].min()<120:return
        if -213.1<x<-187.3 and -24.6<z<-7.0:return
        if any((x-X)**2+(z-Z)**2<3.41 for X,Z in coords):return
        coords.append((x,z))
        k=rnd.choice([0,0,1,1,2])
        m['waterRose'+str(k)].append([round(x,3),0.,round(z,3),round(scale,3),round(rnd.random()*6.28,3)])
    coords=[]
    for x,z in [(-218.,-10.),(-216.,-14.),(-213.,-18.),(-219.,10.),(-207.,3.),(-187.,-7.),
                (-214.,-32.),(-219.,-41.),(-193.,-37.),(-225.,21.),(-257.,-71.),(-165.,-69.)]:
        for j in range(13):
            a=rnd.gauss(x,3.87);b=rnd.gauss(z,3.12)
            if abs((a+228)+(b-12.3))<3.81 and b>-10:continue
            scatter(a,b,rnd.uniform(.68,1.18))


def destinations(pack,rules):
    """Semantic links only. Never rescale a source footprint or alter collision."""
    import re
    sites={t['title']:k for k,t in rules['targets'].items() if k.startswith('place:')}
    sites['DKU Landmark Tower']='point:tower'
    for body in rules['plans']:
        name=re.sub(r' (IV|I{1,3})$','',body['name'])
        body['place']=sites[name]
        # Model-space bounds for a cheap broad phase. Library uses the same
        # pivot and factor on both the visible model and the pick ray.
        x,y,z=rules['library']['pivot'] if name=='Library' else (0,0,0)
        k=rules['library']['factor'] if name=='Library' else 1
        body['transform']=[x*(1-k),z*(1-k),k]
        points=np.asarray([p for ring in body['rings'] for p in ring])
        body['bounds']=[*points.min(0),*points.max(0)]
    water=np.asarray(Image.open(pack/'estuary.png'))[::3,2::3,2]>128
    rules['banks']={}
    for i,row in enumerate(water):
        edges=np.flatnonzero(np.diff(np.r_[False,row,False]))
        if len(edges):rules['banks'][i-320]=(edges-426).tolist()
    # Game meeting points on existing outdoor paths, not surveyed entrances.
    # Reference: 2023 DKU Campus Map, Academic Quad and Academic Avenue.
    u,v,e,b=rules['anchor']
    scale=rules['meterScale']
    rules['footways']=[]
    for slug,x,z,title,names,body in [
        ('academic-quad',-13,-11,['学术广场','Academic Quad'],['学术广场','academicquad'],
         ['从学术楼和图书馆之间的草坪北段看两侧的教学楼。','Look across the north lawn between the Academic Building and the Library.']),
        ('academic-avenue-west',101,9,['博学大道 · 西段','Academic Avenue · West'],['博学大道','academicavenue','academicavenuewest','博学大道西段'],
         ['在图书馆北侧选一个会合点，沿路往东是昆杜广场。','Meet north of the library. Continue east towards Duke Kunshan Square.']),
        ('academic-avenue-east',260,8,['博学大道 · 东段','Academic Avenue · East'],['博学大道','academicavenue','academicavenueeast','博学大道东段'],
         ['在体育馆南侧停步，向西看这条路通往校园中心。','Pause south of the Sports Complex and face west towards the centre of campus.'])]:
        key='path:'+slug
        rules['targets'][key]=dict(id=key,kind='LANDMARK',scene='campus',title=title[1],search=' '.join(names),x=u+(x-e)*scale,y=v+(z-b)*scale,
            source_url='https://newstatic.dukekunshan.edu.cn/dkumain/wp-content/uploads/mainsite/2023/10/Duke-Kunshan-University-Campus-Map-2023.pdf')
        rules['words']['target.'+key+'.title']=title
        rules['words']['target.'+key+'.body']=body
        rules['footways'].append([key,'LANDMARK','',names,[],''])


def iris_bank(S,low=False):
    # Bent swords have an actual keel and a tapered tip. White and purple iris
    # standards rise above them. A single drawing call serves the entire bank.
    s=S()
    rnd=random.Random(608)
    for shoot in range(6):
        a=shoot*2.4
        x=cos(a)*sqrt(shoot)*.324
        z=sin(a)*sqrt(shoot)*.248
        for j in range(13):
            b=j*2.4+a
            dx,dz=cos(b),sin(b)
            h=rnd.uniform(.31,.78)
            stretch=rnd.uniform(.24,.54)
            if low:
                if j%2==0:
                    start=(x-dz*.052,.01,z+dx*.052)
                    end=(x+dz*.052,.01,z-dx*.052)
                    tip=(x+dx*stretch,h*.77,z+dz*stretch)
                    s.facet([start,end,tip],[pigment(c) for c in ('385427','52863e','aac76d')],[(0,1,2),(2,1,0)])
                continue
            pts=[];cols=[];tri=[]
            for t in (0,.3,.65,.86,1.):
                x1=x+dx*t**1.76*stretch
                z1=z+dz*t**1.76*stretch
                y=-.015+h*(t-.081*t*t-.21*t**6)
                w=.033*(1.-t**3)
                for off in (-1,0,1):
                    pts.append((x1+dz*off*w,y+.51*w*(1-abs(off)),z1-dx*off*w))
                    cols.append(pigment(['2a643f','56813f','679548','80a245'][(j+shoot)%4])*(.49+1.64*t)*(.91+off*.24))
                k=len(pts)-6
                if t>0:
                    for v in (k,k+1):tri.extend([(v,v+3,v+1),(v+1,v+3,v+4),(v+1,v+3,v),(v+4,v+3,v+1)])
            s.facet(pts,cols,tri)
        y=rnd.uniform(.51,.77)
        if low:
            s.reed('6e9244',(x,.01,z),(x,y,z),.012,3)
            for j in range(2):
                s.leaf('ebedff' if shoot%2==0 else 'b49aed',(x,y,z),j*pi+a,.119,.056,.055,.035)
            if shoot%2==0:s.reed('9c5f37',(x+.19,.01,z),(x+.14,.96,z+.08),.021,3)
            continue
        s.reed('6e9244',(x,.01,z),(x,y,z),.008,5)
        for j in range(3):
            b=j*TAU/3+a
            c='ebedff' if shoot%2==0 else 'b49aed'
            s.leaf(c,(x,y,z),b,.097,-.03,.047,.052)
            s.leaf('ebd8ff',(x,y,z),b+1.,.039,.095,.031,.012)
            s.leaf('ffca56',(x,y+.024,z),b,.051,.009,.013,.016)
        if shoot%2==0:
            s.reed('96743a',(x+.19,.01,z),(x+.14,.76,z+.08),.007,4)
            s.disk('9c5f37',x+.14,.858,z+.08,.025,.197,.022,7)
            s.disk('e8c074',x+.14,.987,z+.08,.009,.07,n=6)
    return s


def reveals(S):
    # The datum is the EXISTING north atrium glazing. Narrow bronze trims sit
    # on its original 16.28 m bay. Nothing extends into the ground-floor door.
    s=S()
    for i in range(25):
        x=(i-12)*.676
        for k in range(3):
            y=4.89+k*3.71
            s.reed('2b4f5c',(x,y,0),(x,y+3.71,0),.047,6)
            s.reed('c79655',(x,y,-.064),(x,y+3.71,-.064),.019,5)
            for side in [-1,1]:
                s.reed('42606b',(x,y+.13,-.07),(x+.107*side,y+.13,.025),.022,4)
    for j in range(4):
        y=4.87+3.71*j
        s.reed('3d514f',(-8.11,y,0),(8.11,y,0),.072,8)
        s.reed('e6c994',(-8.11,y-.03,-.071),(8.11,y-.03,-.071),.022,5)
    for j in range(51):
        x=(j-25)*.323
        s.reed(['88502e','b87c48','c18454'][j%3],(x,4.81,-.05),(x,4.81,-.64),.076,6)
        if j%5==0:s.disk('fff2b6',x,4.72,-.42,.083,.035,n=8)
    return s
