"""V35. Surveyed details for the common Web / Godot scene.

Coordinates are east, up, south (metres). Use original pane vertices as
datums, never the map bounding boxes. Meshes here are visual; no door,
collision or route data is rewritten. See docs/fieldwork35.md for evidence.
"""
from functools import lru_cache
from math import atan2, cos, floor, hypot, pi, sin
import io
import numpy as np
from PIL import Image, ImageFilter
from mesh import pigment

LIMESTONE='ede9da'
FRAME='c4ced0'
STEEL='556774'
REVEAL='283e49'
CEDAR='aa6b44'
LIGHT='fff3d0'
CHILLI='c14334'
GOLD='eab947'
INK='1e3541'


@lru_cache(None)
def dye(c):
    return pigment(c)


def panel(s,c,a,b,d,e,gain=1):
    s.facet([a,b,d,e],[dye(c)*gain]*4,[(0,1,2),(0,2,3)])


def beam(s,c,x,y,z,w,h,d):
    """Folded trim with different values on its cap, soffit and returns."""
    a,b=x-w*.5,x+w*.5
    l,t=y-h*.5,y+h*.5
    u,v=z-d*.5,z+d*.5
    panel(s,c,(a,l,v),(b,l,v),(b,t,v),(a,t,v),.91)
    panel(s,c,(b,l,u),(a,l,u),(a,t,u),(b,t,u),.79)
    panel(s,c,(a,l,u),(a,l,v),(a,t,v),(a,t,u),.86)
    panel(s,c,(b,l,v),(b,l,u),(b,t,u),(b,t,v),.61)
    panel(s,c,(a,t,v),(b,t,v),(b,t,u),(a,t,u),1.07)
    panel(s,c,(a,l,u),(b,l,u),(b,l,v),(a,l,v),.43)


def facade(doc,buf):
    for node_id in doc['scenes'][0]['nodes']:
        node=doc['nodes'][node_id]
        if 'mesh' not in node:continue
        for p in doc['meshes'][node['mesh']]['primitives']:
            name=doc['materials'][p['material']]['name']
            residence=name.startswith('DKU Residence |') and ('glazing' in name or 'courtyard bay fold' in name)
            if not residence and name not in ('OC | blue glass','OC | cool glass'):continue
            assert not {'matrix','rotation'}.intersection(node)
            a=doc['accessors'][p['attributes']['POSITION']]
            v=doc['bufferViews'][a['bufferView']]
            xyz=np.ndarray((a['count'],3),'<f4',buf,v.get('byteOffset',0)+a.get('byteOffset',0),
                           (v.get('byteStride',12),4))
            yield name,xyz*node.get('scale',[1,1,1])+node.get('translation',[0,0,0])


def reveal(s,w,deep,low):
    # A four-sided outward return. The narrow vent sash stays on the glass
    # plane; a darker underside reads as a real recess from below.
    d=.62 if deep else .39
    x=w*.5
    for a,b,colour,k in [((-x,1.35),(x,1.35),STEEL,.6),
                          ((x,1.35),(x,-1.35),FRAME,.67),
                          ((x,-1.35),(-x,-1.35),FRAME,1.05),
                          ((-x,-1.35),(-x,1.35),FRAME,.83)]:
        panel(s,colour,(*a,.018),(*b,.018),(*b,d),(*a,d),k)
        f=(a[0]*1.09,a[1]*1.071)
        g=(b[0]*1.09,b[1]*1.071)
        panel(s,FRAME,(*a,d),(*b,d),(*g,d),(*f,d),.95)
        panel(s,'99a8ae',(*g,.016),(*f,.016),(*f,d),(*g,d),.84 if a[1]>0 else .5)
    if low:return
    beam(s,REVEAL,-.209*w,0,.073,.065,2.69,.108)
    beam(s,STEEL,-.353*w,.27,.085,.286*w,.062,.07)
    beam(s,'798d93',0,-1.313,d-.011,w+.04,.057,.109)
    beam(s,'f0eee1',0,1.419,d-.018,w*1.1,.042,.127)


def red_bay(s,w,h):
    # The projecting red pencil box, measured along the oblique face.
    for edge in (-1,1):
        x=(w*.5-.128)*edge
        beam(s,'922d26',x,h*.5,-.39,.48,h+.18,1.18)
        beam(s,'df4d38',x,h*.5,.244,.386,h+.34,.12)
        # Existing stainless V-struts carry the projection. Keep them clear.
        beam(s,'6c3533',x,-.134,-.31,.484,.16,1.08)
    for y in (0,h):
        beam(s,CHILLI,0,y,.01,w,.36,.68)
        beam(s,'f16b4a',0,y+.144,.35,w,.049,.056)
    n=max(1,round(h/4.28))
    for j in range(n):
        y=(j+.79)*h/n
        beam(s,'475c63',0,y,.031,w-.62,.084,.115)
        beam(s,'773835',0,(j+.022)*h/n,.118,w-.42,.14,.125)
    for j in (-1,0,1):
        beam(s,'425761',w*j*.222,h/2,.025,.068,h-.36,.147)
    for j in range(3):
        beam(s,STEEL,0,h+.2,-.19-j*.29,w-.3,.066,.134)


def residences(S,objects,add,doc,buf):
    serial=0
    for name,xyz in facade(doc,buf):
        if 'OC |' in name:continue
        if 'glazing' in name:
            for q in xyz.reshape(-1,4,3):
                dx,_,dz=q[1]-q[0]
                h=q[2,1]-q[1,1]
                w=hypot(dx,dz)
                if not (2.46<h<3.6 and 1.7<w<3.7 and q[0,1]>1):continue
                x,y,z=q.mean(axis=0)
                scale=h/2.7
                step=round(w/scale*8)
                deep=(round(y/3.5)+floor((x+z)/8))%3!=0 and z<-62
                tag='fieldReveal'+str(step)+('D' if deep else 'S')
                if tag not in objects:
                    for low in (False,True):
                        s=S()
                        reveal(s,step/8,deep,low)
                        objects[('far' if low else '')+tag]=s
                add(tag,float(x),float(z),float(scale),atan2(-dz,dx),float(y))
        else:
            for q in xyz.reshape(-1,16,3):
                if q[0,1]<3:continue
                dx,_,dz=q[2]-q[1]
                x,y,z=q[2:4].mean(axis=0)
                obj='fieldCantilever'+str(serial)
                serial+=1
                s=S()
                red_bay(s,float(np.linalg.norm(q[1]-q[0])),float(q[4,1]-y))
                objects[obj]=s
                add(obj,float(x),float(z),angle=atan2(dx,dz),y=float(y))


def path_mask(doc,buf,pack):
    """Trace the authored street image, including winding secondary paths.
    Map texel centres use the same north-up origin as the street UV set.
    A band of intermediate values represents distance to the pavement edge.
    """
    mat=next(m for m in doc['materials'] if m['name'].startswith('DKU Ground | Campus streets'))
    tex=mat['pbrMetallicRoughness']['baseColorTexture']['index']
    image=doc['images'][doc['textures'][tex]['source']]
    v=doc['bufferViews'][image['bufferView']]
    start=v.get('byteOffset',0)
    raw=Image.open(io.BytesIO(buf[start:start+v['byteLength']])).convert('RGB')
    assert raw.size==(3779,2969),raw.size
    m=4.66527/3
    crop=raw.transform((2560,1920),Image.Transform.AFFINE,
        (m,0,1889.496-1280*m,0,m,1484.598-960*m),Image.Resampling.BILINEAR)
    r,g,b=np.asarray(crop,dtype=np.int16).transpose(2,0,1)
    p=(r>157)&(g>151)&(b>126)&(g-r<13)&(r-b<48)&(b-r<21)&(r+g+b<751)
    mask=Image.fromarray(p.astype(np.uint8)*255)
    mask=mask.filter(ImageFilter.MedianFilter(3)).filter(ImageFilter.GaussianBlur(1.38))
    mask.save(pack/'paving35.png')


def field_portal(s,w,h,pier,low):
    """Limestone transfer beams break the long SC north curtain wall."""
    for j in (-1,1):
        x=j*(w-pier)*.5
        beam(s,LIMESTONE,x,h*.5,.61,pier,h,1.74)
        beam(s,STEEL,x-j*(pier*.5+.04),h*.5,.81,.12,h,1.29)
        if not low:
            n=round(h/.88)
            for k in range(n):
                y=(k+.5)*h/n
                beam(s,'a6a59f',x,y,1.487,pier,.022,.018)
            for k in (-1,1):
                beam(s,'b0b5b5',x+k*pier/6,h*.5,1.488,.019,h,.019)
    beam(s,LIMESTONE,0,h-.32,.61,w-2*pier,.64,1.74)
    beam(s,REVEAL,0,h-.695,.59,w-2*pier,.113,1.63)
    beam(s,FRAME,0,h+.029,.975,w+.09,.079,1.19)
    beam(s,'647580',0,.103,.729,w,.21,1.48)
    beam(s,FRAME,0,.219,1.3,w,.031,.43)
    if not low:
        # Staggered anchors and charcoal horizontal sun breakers.
        for k in range(1,round(w/2.4)):
            beam(s,'a09e95',-w*.5+k*w/round(w/2.4),h-.31,1.49,.026,.628,.022)
    for row in range(4):
        y=h*.185+row*h*.171
        beam(s,'455f6b',0,y,.545,w-2*pier,.152,.97)
        if not low:
            beam(s,'a2b7c2',0,y+.066,1.031,w-2*pier,.032,.057)
    if not low:
        n=round((w-2*pier)/2.53)
        for k in range(1,n):
            x=(k/n-.5)*(w-2*pier)
            beam(s,'3f5464',x,h*.5,.4,.061,h-.594,.66)


def shelter(s,low):
    # A curved blue-green wind shield on four ribs. Open front faces lane 8.
    span=6.5
    path=[(-.69,.13),(-.69,1.201)]
    for k in range(1,8):
        a=k*pi/14
        path.append((.17-.86*cos(a),1.201+.86*sin(a)))
    path.append((.672,2.061))
    for k,((z,y),(v,h)) in enumerate(zip(path,path[1:])):
        panel(s,'216473' if k<3 else '348e98',(-3.24,y,z),(3.24,y,z),(3.24,h,v),(-3.24,h,v),.79+.045*k)
    for x in (-3.25,-1.08,1.08,3.25):
        for (z,y),(v,h) in zip(path,path[1:]):
            s.reed(FRAME,(x,y,z),(x,h,v),.041,6)
        beam(s,FRAME,x,.1,-.038,.078,.105,1.391)
        if abs(x)>3:
            s.reed(LIMESTONE,(x,.1,.58),(x,2.06,.58),.036,7)
            s.reed(STEEL,(x,.86,-.68),(x,.86,.59),.033,7)
        for z in (-.48,.48):s.disk(INK,x,.059,z,.07,.11,n=6)
    for y,z in [(.455,-.115),(1.154,-.683),(2.062,.651)]:
        beam(s,FRAME,0,y,z,span,.059,.071)
    for j in range(-4,5):
        x=.68*j
        c='22568c' if abs(j)%3 else '266493'
        beam(s,c,x,.48,-.026,.51,.118,.452)
        beam(s,c,x,.695,-.236,.5,.405,.079)
        if not low:
            s.blob(c,(x,.891,-.246),(.244,.072,.043),8,4)
            beam(s,'548eb2',x,.53,.19,.487,.036,.063)
            s.reed(FRAME,(x,.112,-.49),(x,.441,-.067),.034)


def south_lobby(s):
    # Match the .21 landing and .06 walk. Return handrails have no centre post.
    for i in range(10):
        beam(s,('b5b5ad','b9bbb2','c1bfb4')[i%3],(i-4.5)*1.396,.209,-1.382,1.381,.026,2.746)
    beam(s,STEEL,0,.145,.023,14.02,.134,.09)
    beam(s,'dfd6be',0,.196,.068,14.041,.047,.158)
    for dx in (-6.78,6.78):
        for z,y in [(-1.91,.213),(-.28,.213),(.82,.063)]:
            s.disk(STEEL,dx,y+.034,z,.082,.068,n=9)
            s.reed(FRAME,(dx,y,z),(dx,y+.813,z),.036)
        for k in (.48,.815):
            s.reed(FRAME,(dx,k+.213,-2.09),(dx,k+.213,-.28),.034)
            s.reed(FRAME,(dx,k+.213,-.28),(dx,k+.063,.82),.034)
            s.reed(FRAME,(dx,k+.063,.82),(dx,k+.063,1.08),.034)
    beam(s,STEEL,0,3.132,.659,13.69,.211,.12)
    beam(s,'e1decd',0,3.229,.696,13.756,.067,.102)
    for i in range(25):
        x=(i-12)*.532
        beam(s,'927052',x,3.014,-.81,.491,.082,2.839)
        if i%4==0:s.disk(LIGHT,x,2.962,.046,.114,.034)
    for x in (-5.86,5.86):
        beam(s,STEEL,x,1.552,-1.824,.24,2.84,.24)
        beam(s,FRAME,x,.33,-1.824,.368,.232,.368)


def flood(s):
    s.disk('9eacaf',0,.267,0,.346,.534,n=8)
    s.disk('bec7c9',0,7.39,0,.189,13.91,.109,n=10)
    for y in (13.98,14.52,15.06):
        beam(s,STEEL,0,y,0,2.701,.067,.097)
        for i in range(-2,3):
            x=i*.547
            beam(s,'53656e',x,y,.116,.451,.411,.26)
            beam(s,'d6d9cf',x,y,.257,.41,.363,.078)
            beam(s,'fff6d1',x,y,.298,.344,.281,.025)


def athletics(S,objects,add):
    for key,w,h,pier in [('High',36.2,12.63,3.19),('Low',30.18,10.18,2.56)]:
        for low in (False,True):
            s=S()
            field_portal(s,w,h,pier,low)
            objects[('far' if low else '')+'fieldSC'+key]=s
    for x in (247.4,283.72,320.04,356.36):
        add('fieldSCHigh',x,-47.306,angle=pi,y=10.45)
    for x in (251.63,298.6,345.57):
        add('fieldSCLow',x,-47.302,angle=pi,y=.19)
    for low in (False,True):
        s=S()
        shelter(s,low)
        objects[('far' if low else '')+'fieldTeam']=s
    for z in (-173,-166.28,-159.56,-118,-111.28,-104.56):
        add('fieldTeam',364.45,z,angle=-pi/2)
    s=S()
    south_lobby(s)
    objects['fieldSCEntry']=s
    add('fieldSCEntry',339.41,-7.68)
    s=S()
    flood(s)
    objects['fieldBeam']=s
    for x,z in [(365,-80),(364,-200),(270,-199),(270,-85)]:
        add('fieldBeam',x,z,angle=atan2(317-x,-140-z))
    # Back fence with a low green windscreen. The access gap is left open.
    s=S()
    for x in (-3.01,0,3.01):
        s.reed('2b4c43',(x,0,0),(x,3.42,0),.049)
    beam(s,'416b56',0,.548,0,6.017,.977,.034)
    beam(s,'2c5747',0,3.343,0,6.026,.059,.063)
    for j in range(11):beam(s,'43685e',0,1.104+.202*j,0,6,.016,.016)
    for j in range(-14,15):beam(s,'43685e',j*.201,2.22,0,.017,2.37,.017)
    objects['fieldFence']=s
    for z in (-218,-211.98,-205.96,-195,-188.98,-91,-84.98,-74,-67.98):
        add('fieldFence',266.23,z,angle=pi/2)


def thresholds(S,objects,add,data,level):
    # Narrow perforated channel aligned with each existing landing.
    for low in (False,True):
        s=S()
        beam(s,STEEL,0,.002,0,4.34,.024,.163)
        for dz in (-.075,.075):beam(s,FRAME,0,.015,dz,4.34,.01,.024)
        if not low:
            for j in range(-28,29):
                beam(s,INK,j*.074,.015,0,.038,.007,.105)
            for dx in (-2.263,2.263):
                for j in (-1,0,1):s.disk(GOLD,dx+.047*j,.014,0,.019,.019,n=6)
        objects[('far' if low else '')+'fieldThreshold']=s
    for q in data['doors']:
        if not q['active']:continue
        dx,dz=q['normal']
        x,z=q['outside']['east']+dx*.89,-q['outside']['north']+dz*.89
        add('fieldThreshold',x,z,angle=atan2(dx,dz),y=level(x,z)+.009)


def timber(s,low):
    # Butt-jointed granite ends, shadow reveal, six individual teak boards.
    beam(s,'737d7a',0,.137,0,2.81,.247,.542)
    for x in (-1.28,1.28):
        beam(s,'b5b8b3',x,.195,0,.459,.382,.672)
    beam(s,REVEAL,0,.362,0,2.256,.118,.587)
    if low:beam(s,CEDAR,0,.461,0,3.122,.122,.709)
    else:
        for i in range(6):
            z=(i-2.5)*.121
            beam(s,('c38753','a76940','b67449')[i%3],0,.461,z,3.122,.102,.111)
            for x in (-1.22,1.22):s.disk('786451',x,.514,z,.012,.008,n=5)
    beam(s,'353e3e',0,.034,0,2.935,.056,.615)


def guard(s,seed,low):
    # Follow the lean of each existing tree species. Three legs and a tied
    # collar, white limewash stops below the start of the first branches.
    lean=[.11,-.22,.17,-.065][seed]
    s.skin('a','e2e1cf',[(.036,.353,.349,0,0),(.215,.252,.245,.004,0),
                          (1.171,.206,.211,lean*.751,-.024)],7 if low else 12)
    for i in range(3):
        a=2*pi*i/3+.53
        foot=(cos(a)*.932,.017,sin(a)*.932)
        top=(lean+cos(a)*.147,1.706,sin(a)*.147)
        s.reed('926947',foot,top,.061,5)
        if not low:
            s.disk('65513e',*foot,.081,.128,n=6)
            b=a+2*pi/3
            s.reed('7f5b43',(lean+cos(a)*.278,1.473,sin(a)*.278),
                   (lean+cos(b)*.278,1.473,sin(b)*.278),.045,6)
    s.disk('544631',lean,1.501,0,.235,.104,n=8)
    if not low:s.torus('af9975',lean,1.52,0,.239,.019,8)


def planters(S,objects,layout,put,data):
    approaches=[(q["outside"]["east"],-q["outside"]["north"]) for q in data["doors"] if q["active"]]
    for low in (False,True):
        for i in range(4):
            s=S()
            guard(s,i,low)
            objects[('far' if low else '')+'fieldBrace'+str(i)]=s
        s=S()
        # Four split covers surround an open soil well. Keep roots visible.
        for j in (-1,1):
            beam(s,'b5babe',j*.986,.066,0,.118,.13,2.08)
            beam(s,'cbd1c8',0,.066,j*.986,1.857,.13,.118)
            beam(s,'4e5b5e',j*.707,.044,0,.402,.062,1.826)
            beam(s,'4e5b5e',0,.044,j*.707,1.027,.062,.402)
            if not low:
                for a in range(-7,8):
                    beam(s,'263739',j*.707,.079,a*.119,.324,.014,.055)
                for a in range(-3,4):
                    beam(s,'263739',a*.119,.079,j*.707,.055,.014,.324)
        objects[('far' if low else '')+'fieldGrate']=s
        s=S()
        timber(s,low)
        objects[('far' if low else '')+'fieldTimber']=s
    # Frontages, quads and young avenue trees. Avoid uniform tree props
    # in the old woods and keep openings clear either side of the doors.
    for i in range(4):
        for x,_,z,k,r in layout['canopy'+str(i)]:
            plaza=(-55<x<-52 and -54<z<73) or (34<x<38.3 and 26<z<74)
            road=(-153<x<-118 and 0<z<93) or (125<x<204 and 0<z<149)
            court=(z<-60 and -320<x<261) or (224<x<377 and -8<z<13)
            if plaza:put('fieldGrate',x,z)
            if k<.56 or k>1.42:continue
            if any(hypot(x-a,z-b)<2.95 for a,b in approaches):continue
            if plaza or ((road or court) and sin(x*2.17-z*1.31)>.035):
                put('fieldBrace'+str(i),x,z,r,k)
    for x,z,yaw in [(-54.15,39.4,pi/2),(-54.08,47.73,pi/2),(-54.15,63.19,pi/2),
                    (-54.08,-38.72,pi/2),(-54.1,-46.25,pi/2),
                    (36.35,35.98,-pi/2),(36.35,42.31,-pi/2),(37.12,60.47,-pi/2),
                    (68.7,23.93,pi),(84.63,23.93,pi),(98.4,23.93,pi),
                    (148.8,-1.148,0),(166.6,-1.148,0),(180.74,-1.148,0),
                    (214.32,99.46,pi/2),(242.34,99.46,-pi/2),
                    (-150.19,71.46,pi/2),(-150.19,75.07,pi/2),(-223,68.12,pi),
                    (142.26,178.63,pi/2),(189.76,178.63,-pi/2),
                    (131.1,88.19,pi/2),(200.31,94.1,-pi/2)]:
        put('fieldTimber',x,z,yaw)


def parasol(s):
    # Stowed cobalt umbrella with alternating folds and a bronze latch.
    s.disk('455054',0,.088,0,.355,.156,n=12)
    s.disk('5b6464',0,1.422,0,.039,2.789,n=8)
    for j in range(12):
        a=j*pi/6
        b=a+pi/6
        def point(radius,height,t):return radius*cos(t),height,radius*sin(t)
        def pleat(t):
            r=.216 if round(t*6/pi)%2==0 else .135
            return [point(r,1.059-.142*(r>.2),t),point(r*.75,1.66,t),
                    point(.155,1.802,t),point(.11,2.376,t),point(.046,2.616,t)]
        left,right=pleat(a),pleat(b)
        for k in range(4):
            panel(s,'164880' if j%2 else '1e3a65',left[k],left[k+1],right[k+1],right[k])
    s.disk('142a45',0,1.69,0,.166,.071,n=12)
    s.disk('c7a16b',0,2.651,0,.041,.116,n=8)
    s.disk('435658',0,.744,0,.647,.071,n=18)
    s.disk('70847e',0,.782,0,.624,.019,n=18)
    for sign in (-1,1):
        x=sign*.924
        for dx in (-.19,.19):
            for dz in (-.18,.18):
                s.reed('314649',(x+dx,.018,dz),(x+dx*.82,.448,dz*.83),.022)
        beam(s,'475d5e',x,.448,0,.44,.056,.455)
        for n in range(-2,3):
            s.reed('435658',(x+sign*.19,.47,n*.092),(x+sign*.26,.829,n*.092),.021)
        beam(s,'4c625c',x+sign*.26,.834,0,.052,.054,.478)


def lifering(s):
    # Vertical orange lifebuoy, white straps and a smaller free rope loop.
    for j in range(40):
        a,b=j*pi/20,(j+1)*pi/20
        def end(t,r):return (r*cos(t),r*sin(t),.097)
        s.reed('fff3de' if j%10 in (2,3) else 'ff7b1e',end(a,.348),end(b,.348),.071,8)
        s.reed('f7cc85',end(a,.456+.041*sin(4*a)),end(b,.456+.041*sin(4*b)),.012,5)
    for x in (-.205,.205):beam(s,STEEL,x,.289,-.017,.058,.102,.302)
    s.reed('dea965',(.39,.133,.1),(.258,-.59,.117),.012)


def pool_steps(s):
    # The ribs end inside the pool. No invented through-route over water.
    for j in range(6):
        x=(j-2.5)*1.245
        length=[6.96,5.46,5.46,5.46,5.46,6.96][j]
        beam(s,'334750',x,.076,length/2,.703,.392,length)
        beam(s,'899597',x,.267,length/2,.718,.048,length+.014)
        beam(s,'dad8ca',x,.312,length/2,.678,.058,length+.021)
        for k in range(1,5):
            beam(s,'8c9596',x,.344,k*length/5,.671,.008,.019)
    beam(s,STEEL,0,.125,0,7.13,.248,.34)
    beam(s,'c7c9c5',0,.268,0,7.16,.069,.36)
    for i in range(4):beam(s,FRAME,0,.052+i*.061,-1.39+i*.359,7.16,.077,.353)


def academic(S,objects,put,add):
    s=S()
    parasol(s)
    objects['fieldCafe']=s
    for x,z in [(-148.58,32.47),(-148.04,44.02),(-148.43,56.94)]:
        put('fieldCafe',x,z,pi/2)
    s=S()
    pool_steps(s)
    objects['fieldSteps']=s
    for x in (-133.03,-121.66):add('fieldSteps',x,93.05,angle=-.158)
    s=S()
    lifering(s)
    objects['fieldBuoy']=s
    add('fieldBuoy',-208.77,-9.028,y=1.94)
    add('fieldBuoy',-191.41,-22.52,y=1.94,angle=pi)
    # Timber undercroft and round mullion shoes. Four metres of headroom.
    s=S()
    for j in range(12):
        beam(s,'996343' if j%3 else 'ac7b56',0,4.056,(j-5.5)*.309,5.03,.119,.295)
    beam(s,STEEL,0,4.118,-1.876,5.041,.221,.114)
    for x in (-1.117,1.117):
        s.disk('d4c2a4',x,3.982,-.67,.118,.072,n=10)
        s.disk(LIGHT,x,3.937,-.67,.08,.024,n=10)
    s.disk('8c9ca0',0,2.05,-1.283,.188,4.02,n=16)
    for y in (.142,3.861):s.disk('596d76',0,y,-1.283,.232,.18,n=16)
    objects['fieldSoffit']=s
    for i in range(12):
        add('fieldSoffit',-138.174+i*5.034,111.462)
    # Fold the head of each bay around the IB glazing. Keep the portal
    # between x=-157 and -141 unobstructed down to its original sill.
    s=S()
    for x in (-8.033,8.033):
        beam(s,'9b6947',x,11.845,0,.221,14.021,4.261)
        beam(s,LIMESTONE,x,11.845,-2.18,.382,14.021,.311)
    beam(s,'925937',0,18.883,0,16.351,.206,4.294)
    beam(s,LIMESTONE,0,19.163,-2.164,16.471,.638,.372)
    for k in range(-5,6):
        s.disk('fff0c4',k*1.387,18.721,-1.216,.113,.078,n=10)
    objects['fieldIB']=s
    add('fieldIB',-149.11,114.548)
    # A projecting thin canopy runs above the library's existing letter line.
    s=S()
    beam(s,'566e79',0,3.933,.79,9.493,.174,1.842)
    beam(s,'e3d1a3',0,3.96,1.732,9.506,.109,.075)
    for j in range(-13,14):
        beam(s,'956d4e' if j%3 else 'a97950',j*.346,3.836,.79,.315,.071,1.797)
        if j%5==0:s.disk(LIGHT,j*.346,3.784,1.16,.081,.053,n=8)
    for x in (-4.32,4.32):
        s.reed(STEEL,(x,3.96,1.512),(x,5.335,-.117),.031)
        s.disk('b39b70',x,3.988,1.518,.095,.122,n=8)
    objects['fieldLib']=s
    add('fieldLib',40.19,54.06,angle=-pi/2)
    # Long dark rill on the academic colonnade, with two narrow metal lips.
    s=S()
    for z in (-.145,.145):beam(s,'8f9d9c',0,.041,z,4,.052,.044)
    beam(s,'374543',0,.025,0,4,.035,.274)
    for j in range(41):
        s.blob(('536269','727673','475457','9b9e91')[j%4],((j-20)*.096,.065,.068*sin(j*4.46)),
               (.076,.031+.009*(j%3),.057),5,3)
    objects['fieldRill']=s
    for z in [-48,-44,-40,-36,-24,-20,-16,-12,-8,-4,0,4,8,12,16,20,24,28,32,36,48,52,56,60,64]:
        put('fieldRill',-62.148,z,pi/2)


def side_wings(S,objects,add,doc,buf):
    # Different, shallower profile on the smaller employee / faculty windows.
    # A unit-width sill is placed from the exact width and height of each pane.
    for low in (False,True):
        s=S()
        beam(s,'b3b7b1',0,-.021,.056,1.065,.047,.17)
        if not low:
            beam(s,STEEL,0,-.038,.132,1.062,.016,.051)
            beam(s,'e2e2d6',0,.007,.128,1.062,.015,.046)
        objects[('far' if low else '')+'fieldSill']=s
    for name,xyz in facade(doc,buf):
        if not name.startswith('OC |'):continue
        for q in xyz.reshape(-1,4,3):
            dx,dy,dz=q[1]-q[0]
            w=hypot(dx,dz)
            if not (1.12<w<3.66 and abs(dy)<.01 and 1.25<q[2,1]-q[0,1]<3.18):continue
            x,y,z=(q[0]+q[1])*.5
            if y<2.52:continue
            add('fieldSill',float(x),float(z),w,atan2(-dz,dx),float(y))


def porch(s):
    # Bronze soffit, narrow steel fascia, full reveal and return. The glass
    # sliding leaves remain owned by the game's existing door controller.
    beam(s,STEEL,0,3.257,.871,6.379,.224,2.43)
    beam(s,'d1cdbd',0,3.301,2.088,6.48,.172,.127)
    for i in range(-11,12):
        x=i*.268
        beam(s,'986340' if i%3 else 'a87046',x,3.151,.901,.243,.057,2.26)
        if abs(i) in (3,8):s.disk('ffedbb',x,3.113,1.416,.089,.055,n=8)
    for a in (-1,1):
        x=a*3.079
        beam(s,STEEL,x,1.57,.193,.168,3.14,.756)
        beam(s,FRAME,x,1.57,.559,.181,3.14,.092)
        beam(s,'909691',x,.168,.218,.241,.336,.859)
        s.reed('67747a',(x,3.47,-.063),(x,3.47,1.95),.041)
        s.reed('6f787d',(x,3.92,-.12),(x,3.47,1.834),.035)
        beam(s,'434f50',x,2.363,.696,.231,.489,.206)
        beam(s,'f1cd81',x,2.363,.807,.166,.36,.036)


def sign(s):
    # Indigo monolith. Geometric line map, without inventing building names.
    for x in (-.58,.58):
        beam(s,REVEAL,x,1,0,.092,1.958,.124)
        beam(s,'71817f',x,.075,0,.171,.137,.234)
    beam(s,'1a374d',0,1.17,0,1.239,1.578,.099)
    beam(s,'334b59',0,1.96,0,1.32,.064,.198)
    beam(s,GOLD,0,1.556,.058,1.02,.026,.018)
    for x,y,w,h in [(-.28,.981,.314,.223),(.121,1.358,.316,.19),
                    (-.323,1.319,.221,.138),(.334,.929,.177,.256),(.09,.684,.314,.082)]:
        beam(s,'789594',x,y,.058,w,h,.024)
    for a,b in [((-.49,1.177),(.474,1.177)),((-.053,.64),(-.053,1.436)),
                ((-.487,.712),(-.053,.892)),((.176,1.177),(.176,.868))]:
        s.reed('e4e7ce',(*a,.081),(*b,.081),.014)
    s.blob('e77d4c',(.15,1.182,.091),(.054,.054,.024),9,5)
    # Tiny three-gabled silhouette at the head.
    for i in (-1,0,1):
        for j in (-1,1):
            s.reed(LIGHT,(i*.169,1.856,.066),(i*.169+j*.076,1.706,.066),.014)


def avenue_lamp(s):
    s.disk('697374',0,.146,0,.15,.292,n=8)
    s.disk('d6dcda',0,3.227,0,.094,6.32,.063,n=10)
    s.reed(FRAME,(0,5.944,0),(0,5.944,1.249),.054)
    s.blob('c4cdcb',(0,5.941,1.371),(.194,.099,.357),9,5)
    s.blob('ffe7ac',(0,5.876,1.427),(.169,.059,.295),8,4)
    s.disk(STEEL,0,.52,0,.104,.096,n=10)


def hedge(s,low):
    beam(s,'939e92',0,.143,0,4.63,.274,.878)
    beam(s,'d0d2c5',0,.295,0,4.671,.072,.927)
    beam(s,'524331',0,.337,0,4.488,.043,.741)
    for i in range(-6,7):
        x=i*.335
        s.blob(['567044','536e3f','708452'][i%3],(x,.524+.035*sin(i*3.6),.036*cos(i)),
               (.378,.314,.358),6 if low else 8,3 if low else 4)
        if low:continue
        for j in range(3):
            a=2.399*i+j*5.61
            s.leaf('a5b362',(x,.722,.174*sin(i+a)),a,.223,.164,.064)
        if i%3==0:s.bloom(x,.698,.244,.065,'fff2c8',5)


def bicycle_roof(s):
    # Match the occupied width of the original bicycle rack, open both ends.
    for x in (-1.767,1.767):
        s.disk('647171',x,.188,-.951,.131,.376,n=8)
        beam(s,STEEL,x,1.246,-.951,.085,2.43,.084)
        s.reed('63777a',(x,1.727,-.951),(x,2.47,.872),.043)
        beam(s,'7e9193',x,2.427,.029,.091,.109,2.227)
    beam(s,STEEL,0,2.431,1.173,4.091,.124,.123)
    beam(s,'648085',0,2.429,-1.135,4.091,.134,.108)
    for j in range(-6,7):
        beam(s,'aec5c2' if j%3 else '94b3b6',j*.309,2.523,0,.283,.059,2.405)
    for j in (-1,1):
        beam(s,'354950',j*1.048,1.137,-.97,1.506,.075,.057)


def boundary(S,objects,add,put,data,layout):
    def register(key,fn):
        s=S()
        fn(s)
        objects['field'+key]=s
    register('Hood',porch)
    register('Sign',sign)
    register('Lamp',avenue_lamp)
    register('Bikes',bicycle_roof)
    for low in (True,False):
        s=S()
        hedge(s,low)
        objects[('far' if low else '')+'fieldHedge']=s
    for x,_,z,k,r in layout['rack']:
        if z<0:put('fieldBikes',x,z,r,k)
    chosen=('会议中心','员工中心','教师公寓','一期服务楼','二期服务楼','学生公寓','研究生中心','访客中心北门')
    for q in data['doors']:
        if not q['active'] or not q['title'].startswith(chosen):continue
        x,y,z=q['localAnchor']
        dx,dz=q['normal']
        size=.76 if q['title']=='教师公寓南翼南门' else (.922 if '公寓' in q['title'] else 1.)
        put('fieldHood',x,z,atan2(dx,dz),size)
    for x,z,a in [(155,196.66,.08),(176.8,196.66,-.08),(157.06,148.2,0),
                  (133.46,34.05,pi/2),(199.39,34.12,-pi/2),(37.4,78.81,-pi/2),
                  (-45.94,70.01,pi/2),(-144.21,86.12,0),(-158.91,-18.06,pi/2),
                  (-207.66,-84.85,-pi/2),(-226.4,172.37,pi/2),
                  (264.28,-48.21,0),(361.64,-59.73,pi),(355.32,-241.6,pi),
                  (220.22,-69.11,0),(79.65,-129.33,0),(-39.46,-157.66,pi/2),
                  (-355.1,-1.59,-pi/2),(125.06,-38.29,0),(262.82,87.18,pi/2)]:
        put('fieldSign',x,z,a)
    for x,z,a in [(146.45,174,0),(187.4,174,0),(140.8,152.3,0),(191.2,152.3,0),
                  (134.27,47.57,pi/2),(134.27,52.27,pi/2),(197.58,72.36,-pi/2),
                  (33.35,70.74,pi/2),(33.35,65.99,pi/2),(38.6,25.763,0),
                  (-47.28,56.9,-pi/2),(-47.28,-21.28,-pi/2),(-150.6,62.91,pi/2),
                  (145.13,1.94,0),(184.5,1.94,0),(238.24,86.92,0),(218.54,86.92,0),
                  (308.18,-49.55,0),(312.87,-49.55,0),(347.48,-49.55,0),
                  (199.29,-96.58,0),(194.63,-96.58,0),(64.45,-72.81,0),(229.07,-69.82,0),
                  (-22.83,-62.61,0),(-27.51,-62.61,0),(241.51,119.56,0),
                  (301.61,87.1,0),(306.32,87.1,0),(-113.54,-162.7,0),(-81.48,-162.7,0),
                  (-327.82,-87.4,0),(-274.44,-94.91,0),(-230.51,86.88,0),
                  (-223.42,-35.37,0),(-174.99,-86.71,0)]:
        put('fieldHedge',x,z,a)
    # Cantilever lamp heads look across the road from the verge.
    for x in (137.55,154.3,177.9,194.6):put('fieldLamp',x,169.41,0)
    for x in (223.16,251.21,279.7,309.18,345.16,374.57):put('fieldLamp',x,12.46,pi)
    for x in (-173.7,-140.8,-86.1,-29.7,33.8,115.41,201.61):put('fieldLamp',x,-55.33,pi)
    for z in (-228.9,-204.3,-176.9,-133.6,-94.7):put('fieldLamp',272.16,z,-pi/2)
    for z in (27.18,56.64,83.76):put('fieldLamp',-151.09,z,pi/2)
    s=S()
    s.disk('9a9d97',0,.09,0,.124,.18,n=9)
    s.disk(STEEL,0,.451,0,.091,.753,n=9)
    s.disk(GOLD,0,.717,0,.094,.104,n=9)
    s.disk(FRAME,0,.846,0,.096,.042,n=9)
    objects['fieldPost']=s
    for x,z in [(166.06,193.63),(166.06,176.99),(-148.18,90.98),(-91.14,77.5),
                (80.37,85.04),(228.87,115.78),(90.02,-57.06),(209.67,-61.56)]:
        for a in [-5.76,-3.69,3.69,5.76]:put('fieldPost',x+a,z)


def survey(S,objects,add,data,layout,doc,buf,pack):
    heights={base+i:y*.001 for base,n,y in data['cast']['ground'] for i in range(n)}
    def level(x,z):return heights.get(floor(x*4)*8192+floor(z*4),.007)
    def put(k,x,z,yaw=0,scale=1):
        add(k,x,z,scale,yaw,level(x,z))
    path_mask(doc,buf,pack)
    residences(S,objects,add,doc,buf)
    athletics(S,objects,add)
    side_wings(S,objects,add,doc,buf)
    thresholds(S,objects,add,data,level)
    planters(S,objects,layout,put,data)
    academic(S,objects,put,add)
    boundary(S,objects,add,put,data,layout)
    avenues(S,objects,put,add,data)
    print('Fieldwork:',sum(len(v) for k,v in layout.items() if k.startswith('field')),'instances')


# Viewpoints are in-game names. They do not purport to identify official
# pedestrian rights of way. The builder validates every stop on the exact
# outdoor navmesh and both clients replay the whole walk from the gate.
STOPS=[
    ('gate-mirror',166,195,'南门镜池','Gate mirror pool','沿中轴往北看，水池里的世界地图和双塔在一条线上。','Look north across the map in the pool towards the twin spires.'),
    ('book-walk',32,52,'图书馆西廊','Library west walk','从树池旁望向竖向遮阳片，向南绕行可到图书馆东门。','Look through the fins from the tree seats. Walk around to the east entrance.'),
    ('blue-terrace',-143,39,'蓝伞水岸','Blue parasol terrace','教学楼西侧，收拢的蓝伞沿湖岸排开。','Folded blue parasols line the lakeside west of the academic building.'),
    ('ib-rill',-129,88,'创新楼水阶','Innovation water court','沿池边看石阶与廊柱。石条在水中结束，过池请走西侧通道。','The stone ribs end in water. Use the crossing to the west.'),
    ('lotus-walk',-211.46,-36,'湖心亭栈道','Pavilion boardwalk','沿直桥往南看波浪屋顶，往北走向双侧亲水平台。','Face south for the arched roof or walk north to the two terraces.'),
    ('arch-walk',-50,48,'学术楼树廊','Academic tree walk','树池和石座旁是学术楼的长玻璃幕墙。','Look across the tree grates and benches to the long glass facade.'),
    ('athletics-rail',303,-54,'体育馆北窗带','Stadium north arcade','从跑道南弯望向浅色框架和横向百叶。','Look across the south bend towards the stone frames and sun breakers.'),
    ('team-bench',359,-114,'跑道替补席','Trackside shelter','蓝绿弧形顶棚位于东看台前，中央计时区留出通道。','Teal shelters face the track in front of the east stand.'),
    ('red-court',98,-101,'红框院落','Red bay courtyard','沿条纹铺地找红色玻璃凸窗，注意看下方的斜撑。','Follow the striped paving to a red bay with inclined supports.'),
    ('cycle-walk',196,-63,'宿舍车棚','Residence bicycle shelter','本科生宿舍南侧，小车棚和停车架靠近林荫路。','A covered bicycle rack by the tree-lined path south of the residences.'),
    ('staff-garden',316,90,'东区庭院','East courtyard','沿中间的步道，看看两座院落之间的石材窗台。','Look up at the sills along the lane between the two courtyards.'),
    ('moon-walk',-237,178,'观星小径','Observatory path','走到林间空地，回望天文台的穹顶。','Step out of the trees and look back at the observatory dome.'),
]


def walking_stops(rules):
    from unicodedata import normalize
    a,b=rules['scenes']['campus']['slice']
    cells=np.asarray(rules['nav']['tiles'][a:b])
    u,v,e,s=rules['anchor']
    scale=rules['meterScale']
    for slug,x,z,zh,en,desc,info in STOPS:
        goal=np.array([u+(x-e)*scale,v+(z-s)*scale])
        safe=np.clip(goal.round(),cells[:,:2],cells[:,2:])
        shift=((safe-goal)**2).sum(axis=1)
        assert shift.min()<(2.5*scale)**2,(slug,shift.min())
        px,py=safe[shift.argmin()]
        key='path:'+slug
        aliases=[zh,normalize('NFKC',en).lower().replace(' ','')]
        assert key not in rules['targets']
        rules['targets'][key]=dict(id=key,kind='LANDMARK',scene='campus',title=en,
            search=' '.join(aliases),x=float(px),y=float(py))
        rules['words']['target.'+key+'.title']=[zh,en]
        rules['words']['target.'+key+'.body']=[desc,info]
        rules['footways'].append([key,'LANDMARK','',aliases,[],''])


def glazing(s):
    # Porches where the surveyed shell only has a blank wall. A dark reveal
    # behind the existing brass trigger; no new opening or gameplay event.
    beam(s,'293f4a',0,1.457,.345,4.638,2.86,.173)
    for j in range(4):
        x=(j-1.5)*1.106
        for dx,c in [(-.529,'6a7d81'),(.529,'83979d')]:
            beam(s,c,x+dx,1.382,.49,.047,2.643,.117)
        for a,b,c,d in [(0.,1.192,'365f6d','284453'),(1.192,2.329,'728f9b','4a6979'),
                        (2.333,2.646,'9caeb6','77949c')]:
            y=a+.071
            t=b+.071
            s.facet([(x-.506,y,.476),(x+.506,y,.476),(x+.506,t,.476),(x-.506,t,.476)],
                    [dye(d),dye(d)*.93,dye(c),dye(c)*1.05],[(0,1,2),(0,2,3)])
        beam(s,FRAME,x,1.26,.489,1.027,.031,.018)
    for sign in (-1,1):
        x=sign*.146
        s.reed('ebdebd',(x,.805,.631),(x,1.616,.631),.022)
        for y in (.884,1.537):s.reed(STEEL,(x,y,.498),(x,y,.629),.018)
    beam(s,'aa9a78',0,2.819,.479,4.63,.126,.11)


def avenues(S,objects,put,add,data):
    # Straight sections on the north and south lawns from plans.tsv. A
    # slightly recessed longitudinal slot is on the pedestrian side.
    for low in (True,False):
        s=S()
        beam(s,'737c7d',0,.046,0,4.8,.086,.287)
        beam(s,'4d5857',0,.022,.204,4.8,.023,.093)
        n=1 if low else 5
        for j in range(n):
            x=(j-(n-1)/2)*4.8/n
            beam(s,'cccdc4' if j%2 else 'bbbfba',x,.096,0,4.8/n-.015,.047,.266)
            if not low:beam(s,'e2dfcc',x,.114,.112,.942,.017,.033)
        objects[('far' if low else '')+'fieldKerb']=s
    for sign,x in [(-1,136.24),(1,195.666)]:
        for start in (38.112,94.68):
            for i in range(10):add('fieldKerb',x,start+2.4+4.8*i,angle=sign*pi/2)
    for sign,z in [(-1,36.30),(1,87.31),(-1,92.582)]:
        for i in range(12):add('fieldKerb',139.53+4.8*i,z,angle=pi if sign<0 else 0)
    # Optical joints and flamed granite lozenges are inset in the community
    # square, never in the pool or its broad centre route.
    s=S()
    for j in (-1,1):
        for k in (-1,1):
            panel(s,'969e9b',(0,.021,j*.884),(k*.884,.021,0),
                  (k*1.254,.021,0),(0,.021,j*1.254),.94+.04*j*k)
            panel(s,'969e9b',(0,.021,j*1.254),(k*1.254,.021,0),
                  (k*.884,.021,0),(0,.021,j*.884),.94+.04*j*k)
    beam(s,'b9af92',0,.022,0,.513,.015,.513)
    objects['fieldStone']=s
    for i in range(9):
        for j in range(3):put('fieldStone',133.47+i*8.12,6.14+9.73*j)
    # Short inset stair run on the observatory approach. Keep the original
    # floor and clear entrance disc; no false elevated collision surface.
    s=S()
    for j in range(9):
        z=j*.443
        h=.026+(8-j)*.006
        beam(s,'bcbdb5' if j%2 else 'c7c8bd',0,h*.5,z,2.418,h,.429)
        beam(s,'e0ded2',0,h,z+.179,2.392,.012,.051)
        for side in (-1,1):
            beam(s,'778279',side*1.288,h+.032,z,.145,.129,.441)
    objects['fieldMeridian']=s
    add('fieldMeridian',-237,178.11)
    s=S()
    for h,w,c in [(.084,2.601,'656e68'),(.267,2.562,'d2d0c1'),(.496,2.565,'889297'),
                  (.542,2.578,'c6cccc'),(.841,2.559,'727b7c')]:
        s.torus(c,0,h,0,w,.039,56)
    for i in range(24):
        a=i*pi/12
        x,z=sin(a)*2.547,cos(a)*2.547
        s.reed('697475',(x,.237,z),(x,.528,z),.029,5)
        s.blob('e9e5d2',(x*1.008,.498,z*1.008),(.044,.044,.044),5,3)
    objects['fieldDome']=s
    add('fieldDome',-237,170.8)
    s=S()
    glazing(s)
    objects['fieldEntry']=s
    for door in data['doors']:
        if not door['active'] or not door['title'].startswith(('访客中心北门','一期服务楼','二期服务楼','研究生中心南门')):continue
        x,y,z=door['localAnchor']
        dx,dz=door['normal']
        put('fieldEntry',x+.21*dx,z+.21*dz,atan2(dx,dz))


def ground_contacts(brush,layout,w,h):
    # Contact marks are baked once into the existing shadow texture. Do not
    # project the upper-storey instanced window frames onto distant footpaths.
    for kind,width,depth,lift in [('fieldTeam',6.46,1.19,1.71),('fieldBikes',4.06,2.27,2.31),
            ('fieldTimber',3.04,.69,.43),('fieldHedge',4.58,.89,.71),('fieldCafe',1.41,1.29,1.51),
            ('fieldHood',6.3,2.34,3.21),('fieldLamp',.19,.19,5.76),('fieldSign',1.19,.216,1.78),
            ('fieldBeam',.32,.32,13.8),('fieldPost',.15,.15,.84),('fieldSCEntry',13.73,2.79,3.2)]:
        for x,_,z,k,a in layout[kind]:
            ca,sa=cos(a),sin(a)
            def corners(y):
                return [((x+k*(u*ca+v*sa-y*.48))*3.5+w*.5,
                         (z+k*(v*ca-u*sa-y*.325))*3.5+h*.5)
                        for u,v in [(-width/2,-depth/2),(width/2,-depth/2),(width/2,depth/2),(-width/2,depth/2)]]
            feet,top=corners(0),corners(lift)
            brush.polygon(top,fill=144)
            for j in range(4):brush.polygon([feet[j-1],feet[j],top[j],top[j-1]],fill=156)
            brush.polygon(feet,fill=223)
