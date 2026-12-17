"""Flower Court. Build original reliefs once for both clients.
No engine-specific copies of the planting plan or change to the collision map.
All meshes are small palettes with baked vertex light, in metres.
"""
import json, struct, random
from math import pi,sin,cos
import numpy as np
from mesh import Mesh,pigment
import waterside

TAU=pi*2
cream='fff4ce'
honey='c99d57'
pine='203e40'
white='fffdf0'
bark='765039'
jade='457d6e'

class Sculpture(Mesh):
    def __init__(self):
        super().__init__({'a':0},1)
        self.tips,self.dyes,self.panels=[],[],[]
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
    def facet(self,points,cols,tri):
        """Small coloured facets share a single opaque GLB surface."""
        base=len(self.tips)
        self.tips.extend(points)
        self.dyes.extend(cols)
        self.panels.extend((base+a,base+b,base+c) for a,b,c in tri)

    def leaf(self,color,pos,angle,length,lift,width,twist=0):
        # Fold along an off-centre vein. Double winding keeps the paper-thin
        # silhouette readable from below as well as from the overhead camera.
        x,y,z=pos
        a,b=cos(angle),sin(angle)
        def pt(t,h,side):
            return (x+length*t*a-width*b*side,y+h+lift*t+side*twist,z+length*t*b+width*a*side)
        c=pigment(color)
        self.facet([pt(0,0,0),pt(.43,.22*width,-1),pt(.45,.82*width,0),pt(.53,0,1),pt(1,0,0)],
                   [c*.56,c*.91,c*1.19,c*.72,c*1.15],
                   [(0,2,1),(1,2,4),(0,3,2),(2,3,4),(0,1,2),(1,4,2),(0,2,3),(2,4,3)])

    def bough(self,pos,radius,height,shadows,mid,tip,angle,low=False):
        # A broken rim of overlapping pointed lobes. Close and distant
        # versions share the support points, light direction and crown height.
        x,y,z=pos
        n=6 if low else 14
        points=[(x-.07*radius,y-height*.87,z+.15*radius),(x+.07*radius,y+height,z-.12*radius)]
        colors=[pigment(shadows),pigment(tip)]
        faces=[]
        for i in range(n):
            u=angle+i*TAU/n
            a,b=cos(u),sin(u)
            scale=radius*(1+.139*sin(3*u+angle)+.102*cos(5*u))
            light=.85-.19*a+.104*b
            lip=.21*sin(5*u+angle)+(.129 if i%2 else -.179)
            middle=pigment(mid)
            dark=pigment(shadows)
            # Rounded shoulders above the rim, with hanging lobes below it.
            points.extend([(x+a*scale,y+height*lip,z+b*scale*.89),
                           (x+.713*a*scale,y+height*(.69+lip*.48),z+.664*b*scale)])
            colors.extend([(middle*.72+dark*.28)*light,(middle*.54+pigment(tip)*.46)*light])
            if not low:
                points.append((x+.694*a*scale,y+height*(-.54+lip*.73),z+.59*b*scale))
                colors.append((middle*.44+dark*.56)*light)
            j=2+i*(2 if low else 3)
            k=2+((i+1)%n)*(2 if low else 3)
            if low:faces.append((0,j,k))
            else:faces.extend([(0,j+2,k+2),(j+2,j,k),(j+2,k,k+2)])
            faces.extend([(j,k+1,k),(j,j+1,k+1),(1,k+1,j+1)])
        self.facet(points,colors,faces)

    def spray(self,point,color,r,phase):
        x,y,z=point
        for i in range(5):
            self.leaf(color,(x,y,z),phase+i*TAU/5,r,r*(.58+.24*sin(i*4+phase)),r*.341)
        self.leaf('edb853',(x,y+r*.19,z),phase,.23*r,.64*r,.26*r)

    def shade(self):
        if not self.v:
            return np.asarray(self.tips),np.clip(self.dyes,0,1),np.asarray(self.panels)
        v,f=self.finish()
        light=np.clip(v[:,3:6]@np.array([-.46,.79,.38]),0,1)[:,None]
        rgb=v[:,8:11]*(np.array([.54,.65,.78])+light*np.array([.58,.49,.34]))
        rgb+=np.maximum(0,v[:,4:5])**5*np.array([.036,.028,.014])
        points=v[:,:3]
        _,idx,inv=np.unique(np.round(points,3),axis=0,return_index=True,return_inverse=True)
        f=inv.reshape(-1)[f]
        f=f[(f[:,0]!=f[:,1]) & (f[:,1]!=f[:,2]) & (f[:,0]!=f[:,2])]
        points,rgb=points[idx],rgb[idx]
        if self.tips:
            f=np.vstack((f,np.asarray(self.panels)+len(points)))
            points=np.vstack((points,self.tips))
            rgb=np.vstack((rgb,self.dyes))
        return points,np.clip(rgb,0,1),f

# Camphor, weeping willow, flowering magnolia and young ginkgo.
GROVES=[
    ('203e3c','275849','387057','57894f','83a653','b9cb75'),
    ('244645','336653','4f835d','729d5e','96b968','bed783'),
    ('243e3c','345746','49765b','67965d','95b46d','bdd68b'),
    ('3d503c','516b40','738944','94a74c','b6bd5f','dbd175')]

def crown(seed,low,flowers=False,skyline=False,ridge=False):
    s=Sculpture()
    form=random.Random(81+seed)
    rnd=random.Random(73+seed)
    colors=('763f4f','aa5e6c','cd7886','ec929b','f4baba','ffe2cf') if flowers else GROVES[seed]
    lean=[.11,-.22,.17,-.065][seed]
    wood=['685343','615244','705543','716044'][seed]
    trunk=[(-.09,.38,.35,0,0),(.21,.237,.227,0,0),(1.48,.161,.18,lean,-.03),
           (2.21,.132,.146,lean*.46,.076),(3.33,.082,.096,-lean,.18),(4.41,.021,.04,.04,0)]
    s.skin('a',wood,[trunk[0],trunk[2],trunk[4]] if ridge else trunk,3 if ridge else (5 if low else 10))
    if not low:
        for i in range(9):
            a=i*TAU/9
            b=a+.069+.016*sin(i*6.02)
            strip=[]
            for h,rx,rz,offx,offz in trunk[:4]:
                strip.append([(offx+(rx+.003)*sin(u),h,offz+(rz+.004)*cos(u)) for u in (a,b)])
            s.panel('a','584335' if i%3 else '957556',strip)
        for i in range(7):
            u=i*2.399
            a,b=cos(u),sin(u)
            s.skin('a',('674a39','805d45','57493a')[i%3],[
                (.008,.126,.131,.418*a,.427*b),(.14,.107,.095,.232*a,.235*b),
                (.62+.31*sin(3*u),.04,.047,.176*a+.39*lean,.176*b)],5)
    # Low fern rosettes soften the root flare without billboard textures.
    if not low:
        for i in range(7):
            a=i*2.399
            x,z=.478*cos(a),.477*sin(a)
            for j in range(6):
                u=a+j*1.0472
                s.leaf(('33583c','487246','638b4b','8eaa62')[(i+j)%4],
                       (x,.018,z),u,.22+.11*sin(a+u),.175+.104*cos(3*a-u),.044)
    broad=(1.03,1.08,.97,.81)[seed]
    for i in range(13):
        h=i/12
        u=i*2.4+seed*.83+form.uniform(-.14,.14)
        reach=(1.47-.984*h+(form.random()-.5)*.32)*broad if i<12 else .18
        x,z=reach*cos(u),reach*sin(u)
        y=2.68+1.97*h+.33*form.random()+(.59*h if seed==3 else .0)
        r=form.uniform(.97,1.243)*broad
        depth=r*(.747 if seed!=1 else .683)
        if not ridge and (i<(4 if skyline else 7) or not low):
            s.skin('a',wood,[(1.47+h*1.29,.106,.115,lean*.76,.02),
                    (y-.42,.067,.063,x*.53-.08*sin(u),z*.56+.08*cos(u)),
                    (y,.031,.028,x,z)],3 if low else 5)
            if not low and i<7:
                s.reed('826047',(x*.49,y-.55,z*.49),(x+.42*cos(u+.79),y+.04,z+.42*sin(u+.79)),.032,4)
        j=1+int(h*2.16)
        if skyline:
            waterside.outline(s,x,y,z,r,depth,u,colors,j,seed,i,ridge)
            continue
        waterside.fronds(s,x,y,z,r,depth,u,colors,j,low,seed,i)
        s.bough((x,y,z),r*.43,depth*.461,colors[0],colors[j],colors[j+2],u,low)
        if low:
            if i%2==0:
                s.leaf(colors[j+2],(x+.75*r*cos(u),y,z+.68*r*sin(u)),u,.337,-.152,.18,.06)
            continue
        for side in (-1,1):
            a=u+side*.81
            s.bough((x+.407*r*cos(a),y+depth*.21,z+.412*r*sin(a)),r*.298,depth*.269,
                    colors[j-1],colors[j+1],colors[j+2],a,True)
        for k in range(14):
            a=u+2.4*k
            b=a+rnd.uniform(-.6,.6)
            top=k%3==1
            dist=(.38 if top else .81)*r
            X,Y,Z=x+dist*cos(a),y+depth*(.78 if top else .19),z+dist*sin(a)*.89
            tone=colors[min(5,j+(1 if top else 0)+rnd.randrange(2))]
            s.leaf(tone,(X,Y,Z),b,rnd.uniform(.225,.43),rnd.uniform(-.21,.22),.119,.063*cos(a))
            # Flecks of transmitted light on the edge that faces the path.
            if not top:
                base=(x+.897*r*cos(a),y+depth*(.12+.144*cos(3*a)),z+.792*r*sin(a))
                s.leaf(colors[j+1],base,b+.46,.218,-.193,.089,.026)
                s.leaf(colors[j],base,b-.47,.216,-.099,.077,-.051)
            if not top and k%2==1:
                # Lacy peripheral sprays break up the silhouette against the sky.
                tip=(x+.911*r*cos(a),y+depth*(.075+.236*cos(3*a)),z+.861*r*sin(a))
                for j2 in [-1,0,1]:
                    t=b+j2*.397
                    s.leaf(colors[min(5,j+1+(j2%2))],tip,t,.196+.087*cos(t),.172*sin(a+t),.054,.052*cos(t))
            if flowers and k%2==0:
                s.spray((X+.14*cos(b),Y+.084,Z+.14*sin(b)),rnd.choice(['fff4d9','efc4af','fff9ed']),rnd.uniform(.116,.184),b)
        if seed==1 and i<9:
            for k in range(5):
                a=u+k*.445-.89
                X,Y,Z=x+.89*r*cos(a),y+.171,z+.80*r*sin(a)
                drop=rnd.uniform(.63,1.42)
                for t in range(4):
                    pos=(X+.028*t*cos(a),Y-drop*.25*t,Z+.028*t*sin(a))
                    s.leaf(colors[j+1+t//2],pos,a+(-1)**t*.61,.105,-drop*.326,.052,.032)
    return s

def garden(seed,low=False):
    s=Sculpture()
    rnd=random.Random(1782+seed)
    petals=[('fff8df','f5c2aa','eea387'),('bec4ed','fbf2df','9cafe3'),('f8df9e','fff7da','eeb361')][seed]
    s.disk('375c40',0,.11,0,.218,.15,.196,4)
    for i in range(7):
        x=-.93+.31*i
        z=sin(4.9*i)*.21
        h=.217+.068*cos(i*2.81)
        s.bough((x,h,z),.544,.31,'1c3933','35674c','779752',i*.7,low)
        if low:continue
        for j in range(12):
            u=j*2.399+seed+i
            r=rnd.uniform(.21,.43)
            s.leaf(rnd.choice(['315f42','628746','466e44','83a35b','3d7958']),
                   (x+.236*cos(u),h,z+.263*sin(u)),u,r,rnd.uniform(.157,.422),.076,.046*sin(u*4))
        for j in range(3):
            u=i*2.4+2.09*j
            a=x+.275*cos(u)
            b=z+.256*sin(u)
            H=.614+rnd.uniform(-.08,.25)
            s.reed('4e7849',(x,h,z),(a,H,b),.013,4)
            s.leaf('84a559',(a,H-.17,b),u,.17,.11,.055)
            s.spray((a,H,b),petals[(i+j)%3],rnd.uniform(.062,.113),u)
    if low:
        for i in range(6):
            s.leaf(petals[i%3],(-1+.37*i,.52,.27*cos(i*2.4)),i,.113,.107,.09)
    return s

def lamp(low=False):
    s=Sculpture()
    # Keep the centre of the glass at y=3.02, where both engines put the halo.
    for mat,y,w,h,r in [('424e4b',.08,.25,.16,.218),(pine,.285,.192,.265,.119),
            (pine,1.507,.078,2.36,.058),(pine,2.588,.094,.22,.244),
            ('ffe5af',3.02,.195,.634,.23),(pine,3.375,.364,.077,.289),
            ('345b58',3.512,.308,.21,.077)]:
        s.disk(mat,0,y,0,w,h,r,6)
    if low:return s
    for y,w in [(.177,.207),(.426,.136),(2.462,.108),(2.68,.273),(3.35,.315),(3.612,.089)]:
        s.disk(honey,0,y,0,w,.043,n=8)
    for i in range(6):
        u=(i+.5)*TAU/6
        a,b=cos(u),sin(u)
        s.reed(pine,(.213*a,2.702,.213*b),(.249*a,3.354,.249*b),.018,4)
        s.reed('b58d52',(.317*a,3.414,.317*b),(.076*a,3.612,.076*b),.012,4)
    s.disk('ad8652',0,3.025,0,.233,.019,n=12)
    s.blob(honey,(0,3.699,0),(.077,.101,.077))
    return s

def medal(low=False):
    # Brass points lie over a single analytic stone and celadon inlay.
    s=Sculpture()
    for i in range(8):
        u=i*pi/4
        x,z=2.707*sin(u),2.707*cos(u)
        s.disk('d7b476',x,.016,z,.048,.009,n=4)
        if not low:s.disk('fff1be',x,.022,z,.027,.004,n=6)
    return s

def small(kind):
    if kind.startswith('bed'):return garden(int(kind[-1]),True)
    if kind=='lantern':return lamp(True)
    if kind=='seal':return medal(True)
    s=Sculpture()
    if kind=="shelf":
        s.blob(bark,(0,1.221,0),(1.545,1.13,.325),8,4,p=.21)
        for i in range(3):
            for j in range(5):
                s.blob([cream,"75be93",pine,"c29376","699db6"][(i+j)%5],(j*.557-1.131,.559+i*.712,.332),(.26,.279,.052),6,3,p=.27)
    return s

def flag():
    s=Sculpture()
    s.reed(pine,(-.122,3.65,0),(1.236,3.65,0),.033)
    s.disk(pine,0,1.874,0,.064,3.738,.043)
    s.disk('435753',0,.138,0,.196,.294,.138)
    for y,w in [(.301,.146),(3.561,.083),(3.713,.089)]:s.disk(honey,0,y,0,w,.051)
    s.blob(honey,(0,3.813,0),(.072,.117,.072))
    # The trailing edge bows in the breeze. A gold thread runs down each selvedge.
    def ribbon(u,v):
        return (.228+u*.888+.054*v,3.613-1.914*v+.109*v**5*cos(TAU*u),.07*sin(6*u+2*v)+.091*v*v)
    for left,right,c in [(0,.042,'d9b574'),(.042,.958,'24605c'),(.958,1,'d9b574')]:
        grid=[[ribbon(left+(right-left)*i/12,j/8) for i in range(13)] for j in range(9)]
        s.panel('a',c,grid)
        s.panel('a',c,grid[::-1])
    for sign in [-1,1]:
        for i in range(8):
            a=i*pi/4
            s.blob(cream if i%2==0 else honey,(.71+.161*sin(a),2.905+.161*cos(a),sign*.104),(.042,.118,.023),6,3,-a)
        s.blob(honey,(.71,2.905,sign*.132),(.074,.074,.042))
        for i,w in enumerate([.213,.146,.074]):
            s.reed('eed4a2',(.707-w,2.372-.102*i,.064+sign*.12),(.707+w,2.372-.102*i,.064+sign*.12),.012,4)
    for i in (0,1):
        x,y,z=ribbon(i,1)
        s.reed(honey,(x,y,z),(x,y-.14,z),.014)
        s.disk(honey,x,y-.18,z,.036,.113,.013,6)
    return s

def bunting():
    s=Sculpture()
    def cord(x):return (x,4.22+.022*x*x,0)
    for i in range(-10,10):
        s.reed('645442',cord(i*.806),cord((i+1)*.806),.012,4)
        x,y,_=cord((i+.5)*.806)
        drop=.113+.112*(i%3==0)
        s.reed('92734f',(x,y,0),(x,y-drop,0),.014,4)
        s.disk('ffedbd',x,y-drop-.114,0,.086,.212,.117,6)
        for d in [.018,.218]:s.disk(honey,x,y-drop-d,0,.115,.024,n=6)
    return s

def pot():
    s=Sculpture()
    s.disk('40615f',0,.26,0,.264,.531,.373)
    s.disk('8ba79a',0,.495,0,.384,.069)
    s.disk('bd9e68',0,.436,0,.368,.022)
    s.disk('484339',0,.531,0,.341,.027)
    for i in range(24):
        a=i*2.398
        length=.216+.175*(1+cos(4*a))
        s.leaf(['2c5848','406c52','659455','96b865'][i%4],(.073*cos(a),.53,.073*sin(a)),
               a,length,.814-length*.96,.105,.042)
        if i%4==0:
            x,z=.251*sin(a),.251*cos(a)
            y=1.142+.176*sin(3*a)
            s.reed('427451',(0,.528,0),(x,y,z),.014,5)
            s.spray((x,y,z),cream if i%8==0 else 'f1b795',.13,a)
    return s

def bench():
    s=Sculpture()
    for sign in (-1,1):
        for z in [-.237,.237]:s.reed(pine,(sign*.828,0,z),(sign*.828,.517,z),.052)
        s.reed(pine,(sign*.828,.472,-.237),(sign*.828,1.228,-.328),.061)
        s.blob(honey,(sign*.828,1.229,-.328),(.081,.082,.084))
    for y in [.79,1.064]:
        s.blob('996449',(0,y,-.311),(1.075,.117,.047),8,4,p=.24)
    for z in [-.186,.018,.222]:s.blob('b27a53',(0,.522,z),(1.06,.049,.098),8,4,p=.24)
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
    # Recess the inlay below the foot plane. A brass compass replaces the
    # floating blossom that could land between the subject and camera.
    s=Sculpture()
    s.disk(pine,0,.004,0,1.21,.008,n=48)
    s.torus('f9d090',0,.009,0,1.15,.009)
    s.torus('c78d50',0,.009,0,.53,.008)
    for i in range(16):
        a=TAU*i/16
        r=.79 if i%4==0 else .96
        s.reed(cream,(r*sin(a),.01,r*cos(a)),(1.08*sin(a),.01,1.08*cos(a)),.009)
    for i in range(8):
        a=TAU*i/8
        s.leaf('e2b875' if i%2 else '8ed2ab',(.12*sin(a),.012,.12*cos(a)),a,.61,.005,.104,.001)
    s.disk(honey,0,.013,0,.154,.009,n=20)
    return s

def reading_table():
    s=Sculpture()
    for dx in (-.975,.975):
        for dz in (-.42,.42):
            s.reed(bark,(dx,0,dz),(dx,.921,dz),.076)
            s.disk(honey,dx,.12,dz,.095,.152)
    s.blob('ab7350',(0,.903,0),(1.351,.119,.69),12,6,p=.172)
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

def memory_marker():
    """A flush brass-and-jade inlay: readable, but never a movement obstacle."""
    s=Sculpture()
    s.disk('1c5350',0,.018,0,.72,.036,n=32)
    s.torus(honey,0,.041,0,.57,.026,32)
    s.torus('f7e2a1',0,.052,0,.38,.012,28)
    for i in range(12):
        u=i*TAU/12
        r=.46 if i%3 else .49
        s.blob(cream,(r*sin(u),.066,r*cos(u)),(.032,.018,.052),5,2,-u)
    # An open magnolia leaf doubles as the observation mark.
    s.leaf('8fc69a',(-.12,.065,.09),-.58,.47,.035,.16,.022)
    s.leaf('f5d78e',(.09,.069,-.11),2.56,.39,.028,.135,-.018)
    s.blob('d46b54',(0,.082,0),(.054,.021,.054),7,3)
    return s

def make(path,source,data):
    raw=source.read_bytes()
    g=json.loads(raw[20:20+struct.unpack_from('<I',raw,12)[0]])
    rnd=random.Random(2207)
    objects={'desk':reading_table(),'shelf':case(),'bench':bench(),'orbit':portal(),'lantern':lamp(),'seal':medal(),'pennant':flag(),'cord':bunting(),'planter':pot(),'memory':memory_marker()}
    import nature
    objects.update(nature.props(Sculpture))
    objects['teaHall']=waterside.pavilion(Sculpture)
    objects['shoreIris']=waterside.iris_bank(Sculpture)
    objects['atriumTrim']=waterside.reveals(Sculpture)
    for i in range(3):objects['waterRose'+str(i)]=waterside.lotus(Sculpture,i)
    objects['blossom']=crown(2,False,True)
    objects['farblossom']=crown(2,True,True)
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
    # Frame the distant campus axis. Move ornamental trunks out of the
    # carriageway, retaining their scale and the full tree inventory.
    for group in layout['campus'].values():
        for row in group:
            if abs(row[0]-x)<3.82 and -29<row[2]-z<6:
                row[0]=round(x+(7.8 if row[0]>=x else -7.8),3)
    add('cord',x,z-9.72)
    for sign in (-1,1):
        for i in range(-4,6):
            tree(x+sign*(7.284+.61*sin(i)),z-6.4+i*5.06,1.265+.126*cos(i),[2,0,0,1,3][i%5])
            if i<-2:continue
            for j in range(2):
                add('bed'+str((i+j+sign)%3),x+sign*(5.364+.448*cos(i+j)),z+i*4.11+j*1.976,.932+rnd.random()*.272,sign*1.21)
        for distance in [-25.4,-10.21,-2.92,7.25,15.56]:
            add('lantern',x+sign*4.107,z+distance,.934)
        add('pennant',x+sign*3.743,z-6.474,.96,0 if sign<0 else pi)
    for kind,a,b,*turn in data['garden']:
        px=east+(a-u)/k
        pz=south+(b-v)/k
        yaw=turn[0]*pi*.5 if turn else 0
        if kind in ('FLOWER_BOX','HEDGE','HYDRANGEA'):
            add('bed'+str(rnd.randrange(3)),px,pz,.968,yaw,.384)
        fixture={'BICYCLE':'bicycle','RACK':'rack','PARCEL_SHELF':'parcel','BIN_PAIR':'bins','NOTICE':'posters','REEDS':'rushes'}.get(kind)
        if fixture:add(fixture,px,pz,1.,yaw)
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
    # Twelve low observation inlays connect environment art to actual content.
    # They are flush with the floor and therefore do not invent new collision.
    for i,item in enumerate(data.get('moments',{}).values()):
        a=east+(item['x']-u)/k
        b=south+(item['y']-v)/k
        add('memory',a,b,.88,TAU*i/12,y=.012)
    for sign in [-1,1]:
        for i in range(7):
            add('bed'+str(i%3),x+sign*(8.34+i*2.27),south-5.46,.94)
            if i%3==0:tree(x+sign*(10.85+i*2.679),south-16.348,1.672,i%4)
        for i in range(5):
            tree(x+sign*24.493,south-13.342-i*5.147,1.435,i%3)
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
    # One seamless surface for the full walkway. The custom joint shader
    # preserves sub-pixel gaps without exposing the low resolution atlas.
    floor=data['scenes']['campus']['boxes']
    floor['c5c1af']=[[x,.0005,z-16.32,6.94,.035,21.96]]
    floor['526e6a']=[[x+sign*3.606,.001,z-16.32,.272,.049,21.96] for sign in [-1,1]]
    floor['cca568']=[[x+sign*3.402,.01,z-16.32,.041,.024,21.96] for sign in [-1,1]]
    floor['d4cebc']=[[x,.001,z,5.92,.018,5.92]]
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
    nature.arrange(add,layout,x,z)
    # Lower-cost variants are only selected for adaptive and low quality.
    # All use the same model-space origins as the master meshes.
    for i in range(4):
        objects['horizon'+str(i)]=crown(i,True,skyline=True)
        objects['ridge'+str(i)]=crown(i,True,skyline=True,ridge=True)
    objects['ridgeblossom']=crown(2,True,flowers=True,skyline=True,ridge=True)
    objects['skyblossom']=crown(2,True,True,True)
    objects['farshoreIris']=waterside.iris_bank(Sculpture,True)
    for i in range(3):
        objects['farwaterRose'+str(i)]=waterside.lotus(Sculpture,i,True)
    from fieldwork import survey
    body=memoryview(raw)[28+struct.unpack_from('<I',raw,12)[0]:]
    survey(Sculpture,objects,add,data,layout['campus'],g,body,path.parent)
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
        if hasattr(mesh,'fans'):
            xyz,col,faces,uv=waterside.inject_fans(mesh,xyz,col,faces)
        assert len(xyz)<65536
        attrs=dict(POSITION=vec(xyz,'VEC3',5126,'<f4',True),COLOR_0=vec(np.round(255*np.c_[col,np.ones(len(col))]),'VEC4',5121,'u1'))
        if hasattr(mesh,'fans'):attrs['TEXCOORD_0']=vec(uv,'VEC2',5126,'<f4')
        doc['meshes'].append(dict(name=name,primitives=[dict(attributes=attrs,indices=vec(faces.reshape(-1),'SCALAR',5123,'<u2'))]))
        doc['nodes'].append(dict(name=name,mesh=i))
        doc['scenes'][0]['nodes'].append(i)
    doc['buffers']=[dict(byteLength=len(blob))]
    header=json.dumps(doc,separators=(',',':')).encode()
    header+=b' '*(-len(header)%4)
    path.write_bytes(struct.pack('<4s4I',b'glTF',2,28+len(header)+len(blob),len(header),0x4e4f534a)+header+struct.pack('<2I',len(blob),0x004e4942)+blob)
    print('Iris',len(objects),'sculpts,',sum(len(a) for a in layout['campus'].values()),'placements')
    return layout
