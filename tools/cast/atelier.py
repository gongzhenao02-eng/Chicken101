"""Water Court atelier. Small interchangeable skinned glTF pieces, shared by both clients.
The second UV stores a free hem weight. The first marks skin, hair or fixed fabric.
"""
from math import cos, sin, tau
import numpy as np
from mesh import Mesh,skeleton,pigment,shade
from portrait import head,EYE
from wardrobe import tailor

def pairs(names):
    return [n.split('/') for n in names.split('|')]

def design(actors):
    parts=[
        ('hair','发型/Hair','栀子短发/Gardenia|斜辫/Side braid|卷髻/Curly bun|半扎/Half up|短卷/Curls|侧分/Side part|高马尾/Ponytail|长直发/Long layers'),
        ('colour','发色/Tint','栗茶/Chestnut|墨棕/Espresso|铜叶/Copper|藤萝/Wisteria|乌木/Ebony|琥珀/Honey|茶褐/Mocha|蓝黑/Midnight|银灰/Silver'),
        ('skin','肤色/Skin','杏仁/Almond|褐糖/Caramel|浅蜜/Honey|麦芽/Malt|赤陶/Terracotta|暖沙/Sand|桃花/Peach|可可/Cocoa|深棕/Umber'),
        ('top','上衣/Top','湖绿背心/Jade vest|梅色西装/Plum jacket|苔绿开衫/Moss cardigan|淡紫卫衣/Lilac hoodie|深绿西装/Pine jacket|象牙长衣/Ivory coat|青碧开衫/Lagoon knit|蓝白校队服/DKU varsity|弦乐社礼服/Ensemble|日出跑团/Sunrise club'),
        ('legs','下装/Bottom','藏青长裤/Navy twill|莓色宽裤/Mulberry|紫褐褶裙/Plum pleats|沙色长裤/Khaki|炭黑宽裤/Charcoal|岩灰长裤/Slate|深蓝褶裙/Indigo pleats'),
        ('foot','鞋履/Shoes','奶油球鞋/Cream trainers|梅色板鞋/Berry skate|金扣皮鞋/Gold buckle|紫藤跑鞋/Lilac runners|墨绿球鞋/Pine trainers|黑色皮鞋/Black derby|深蓝皮鞋/Navy loafers'),
        ('lens','眼镜/Frames','无/None|金丝圆框/Gold wire|墨色方框/Ink frames'),
        ('hat','帽子/Hat','无/None|莓果贝雷/Berry beret|蓝白棒球帽/DKU cap|湖蓝贝雷/Lake beret'),
        ('gear','随身物/Carry','无/None|暖橙挎包/Satchel|胶片相机/Film camera|手账/Journal|湖蓝挎包/Blue bag|双肩包/Backpack|作品夹/Folio'),
        ('pin','院徽/Pin','无/None|理科星轨/Science|艺术音符/Arts|人文银杏/Humanities|水庭白鹭/Heron')]
    fields=[dict(key=k,label=l.split('/'),names=pairs(n)) for k,l,n in parts]
    fields[1]['colors']=[a['style'][1] for a in actors.values()]+['293752','a7a3b2']
    fields[2]['colors']=[a['style'][0] for a in actors.values()]+['915736','673e32']
    defaults={k:[min(i,5) if i!=6 else 0,i,i,i,i,i,2 if i==4 else 0,0,i+1 if i<6 else 1,0] for i,k in enumerate(actors)}
    return dict(fields=fields,defaults=defaults,
        sets=[dict(name=n.split('/'),look=v) for n,v in [
          ('水庭来信 / Water Court',[1,7,7,7,6,0,1,0,1,4]),
          ('弦月四重奏 / Moon quartet',[7,1,2,8,2,5,0,1,0,2]),
          ('晨光接力 / Dawn relay',[6,2,3,9,4,3,0,2,5,1]),
          ('银杏放映室 / Film society',[5,0,8,5,3,1,1,0,2,3]),
          ('夏日写生 / Summer sketch',[0,8,0,0,1,0,0,3,6,4])]],
        moods=pairs('平静/Calm|灿笑/Delight|眨眼/Wink|惊讶/Wow|害羞/Shy|认真/Focus|好奇/Curious'),
        faces=['','^  ^','; )','!','...','> <','?'],
        actions=['wave','tidy','stretchUp','salute','phone','leanWall','rail','seated'],
        pairs=['five','wave','duo'],reactions=['idle','stretchUp','salute','ask','tidy','listen','point'])

def collection(roster):
    actors={k:a for k,a in roster.items() if a['kind']=='player'}
    data=design(actors)
    pieces={}
    def put(key,m,indices=None,skin=None,hair=None):
        # Retain open-ribbon markers until seam welding in the GLB writer.
        vs,fs=[],[]
        off=0
        starts=np.cumsum([0]+[len(v) for v in m.v])
        for i in range(len(m.v)) if indices is None else sorted(indices):
            col=m.swatches[i]
            v=m.v[i].copy()
            x,y,z=v[:,:3].T
            tag=0.
            if skin and col in {skin,shade(skin,.9),shade(skin,1.095),shade(shade(skin,1.095),.72),shade(shade(skin,1.095),.69),shade(shade(skin,1.095),.62),shade(shade(skin,1.095),.54),shade(shade(skin,1.095),.88)}:
                tag=.25
                v[:,8:11]*=.5/pigment(skin)
            if hair and np.std(pigment(col)/pigment(hair))<.16 and max(pigment(col)/pigment(hair))<2.2:
                tag=.5
                v[:,8:11]*=.4/pigment(hair)
            edge=np.zeros(len(v))
            if key.startswith('legs') and key[-1] in '26':
                edge=np.clip((.91-y)/.22,0,1)*np.clip((y-.48)*14,0,1)
            if key=='top5':edge=np.clip((1.05-y)/.235,0,1)*np.clip((.211-abs(x))*35,0,1)
            if key.startswith(('top','legs')) and tag==0 and len(v)>70:
                # Folds gathered at waist, elbows and knee. Keep seam coordinates aligned.
                w=np.exp(-((y-1.10)/.072)**2)+np.exp(-((y-.48)/.064)**2)
                v[:,8:11]*=(1+w*.105*np.sin(110*y+15*x+13*z))[:,None]
            vs.append(np.c_[v,np.full(len(v),tag),edge])
            fs.append(m.i[i]-starts[i]+off)
            off+=len(v)
        assert vs,key
        pieces[key]=dict(code=key,kind='player',piece=(np.concatenate(vs),np.concatenate(fs)))
    def new():return Mesh(skeleton(),2)
    for i,a in enumerate(actors.values()):
        for mood in range(len(data['moods'])):
            m=new()
            m.illustrated=True
            style=a['style'][:]
            style[8]=False
            head(m,dict(a,style=style,mood=mood),2,shade,pigment)
            put('face%dm%d'%(i,mood),m,range(m.marks['hair']),style[0])
            if mood==0 and i<6:put('hair%d'%i,m,range(m.marks['hair'],len(m.v)),hair=style[1])
    for i,cut in enumerate(('PONYTAIL','LONG'),6):
        m=new()
        m.illustrated=True
        a=next(iter(actors.values()))
        style=a['style'][:];style[5]=cut
        head(m,dict(a,style=style),2,shade,pigment)
        put('hair%d'%i,m,range(m.marks['hair'],len(m.v)),hair=style[1])
    # A fitted under-cap version prevents front locks and high buns protruding.
    # Keep side strands and the low ponytail. Vertices remain on the same bones.
    for i in range(8):
        v,f=pieces['hair%d'%i]['piece']
        v=v.copy()
        x,y,z=v[:,:3].T
        height=np.maximum(y-1.626,0)
        blend=np.clip(height/.035,0,1)
        scale=np.minimum(1,.104/np.maximum(np.hypot(x,z*.88),.001))
        x*=1-blend*(1-scale)
        z*=1-blend*(1-scale)
        y-=height*.36*blend
        key='capHair%d'%i
        pieces[key]=dict(code=key,kind='player',piece=(v,f.copy()))
    garments=list(actors.values())
    for i,(color,trim,fit) in enumerate([('173d74','f8cb67','VARSITY'),('802742','f6c87a','BLAZER'),('e25c38','fff0c0','RUNNER')]):
        style=garments[3]['style'][:]
        style[2:4]=[color,trim];style[6]=fit
        garments.append(dict(garments[3],style=style))
    for i,a in enumerate(garments):
        m=new()
        tailor(m,dict(a,atelier=True),2,shade,pigment)
        cuts=m.marks
        shoes=set()
        for s in 'LR':shoes.update(range(cuts['foot'+s],cuts['sole'+s]))
        if i<7:
            put('legs%d'%i,m,set(range(cuts['legs'],cuts['top']))-shoes,a['style'][0])
            put('foot%d'%i,m,shoes)
            if i<6:put('gear%d'%(i+1),m,range(cuts['gear'],len(m.v)))
        top=set(range(cuts['legs']))|set(range(cuts['top'],cuts['gear']))
        first=len(m.v)
        if i>=7:
            emblem(m,i)
        put('top%d'%i,m,top|set(range(first,len(m.v))),a['style'][0])
    for key,count in [('lens',2),('hat',3),('pin',4)]:
        for i in range(1,count+1):
            m=new()
            accessory(m,key,i)
            put(key+str(i),m)
    for k in ['bench','rail','wall']:put('prop'+k,stage(k))
    data['props']={'rail':'proprail','leanWall':'propwall','seated':'propbench','read':'propbench'}
    return pieces,data

def line(m,b,c,points,r):
    for x,y in zip(points,points[1:]):m.rod(b,c,x,y,r,n=6)

def emblem(m,i):
    # A piping stripe, enamel buttons and a raised, double-stitched letter.
    b='Chest'
    for s in (-1,1):
        arm='ArmL' if s>0 else 'ArmR'
        if i==8:continue
        for h,c,w in [(1.203,'fff2d9',.012),(1.229,'e9b256',.005)]:
            m.skin(arm,c,[(y,.062,.072,s*(.207-(y-1.142)*.143),0) for y in (h-w,h+w)],13,.9)
    letter=[(-.016,-.021),(-.016,.021),(.004,.021),(.015,.012),(.015,-.012),(.004,-.021),(-.016,-.021)]
    if i==8:letter=[(-.009,-.02),(-.009,.018),(.013,.022),(.013,-.015)]
    if i==9:letter=[(-.02,-.018),(.018,.019),(-.011,.013),(.007,-.011),(.022,.005)]
    for z,r,col in [(0,.0058,'dea24f'),(.003,.0032,'fff4d6')]:
        line(m,b,col,[(-.108+x,1.282+y,.112+x*.61+z) for x,y in letter],r)
    if i==8:
        for x,y in [(-.118,1.262),(-.096,1.267)]:m.oval(b,'fff4d6',(x,y,.12),(.008,.005,.006),9,5)
        return
    for j in range(3):
        m.oval(b,'efc57c',(-.062,1.143+.05*j,.124),(.006,.006,.004),9,4)

def accessory(m,k,i):
    gold='f5c678'
    b='Head'
    if k=='hat':
        col=['','9f3451','153e70','247a80'][i]
        if i==2:
            m.skin(b,col,[(1.654,.122,.132,0,0),(1.70,.118,.129,0,0),(1.749,.091,.103,0,0),(1.778,.046,.055,0,0),(1.782,.009,.01,0,0)],36)
            m.oval(b,col,(0,1.656,.117),(.119,.009,.09),32,7,.78)
            line(m,b,'fff6db',[(-.012,1.67,.134),(-.012,1.705,.131),(.005,1.705,.131),(.014,1.697,.133),(.014,1.678,.134),(.005,1.67,.134),(-.012,1.67,.134)],.003)
        else:
            m.oval(b,col,(.012,1.737,-.013),(.152,.067,.152),42,14,.87,-.18)
            m.oval(b,shade(col,.75),(.002,1.699,-.006),(.132,.023,.136),42,9,.78,-.09)
            m.rod(b,col,(.019,1.792,0),(.023,1.817,0),.008)
            for j in range(3):
                m.oval(b,gold,(.068+j*.012,1.721+j*.009,.148-j*.007),(.006,.006,.005),10,5)
        return
    if k=='lens':
        c=gold if i==1 else '2e2231'
        for s in [-1,1]:
            points=[]
            for j in range(33):
                a=j*tau/32
                p=1 if i==1 else .61
                x=np.sign(cos(a))*abs(cos(a))**p
                y=np.sign(sin(a))*abs(sin(a))**p
                points.append((s*(.039+.032*x),EYE+.025*y,.125-.006*x))
            line(m,b,c,points,.00135 if i==1 else .002)
            line(m,b,c,[(s*.071,EYE,.119),(s*.103,EYE+.002,.003)],.002)
            m.oval(b,gold,(s*.071,EYE,.121),(.004,.003,.003),10,6)
        line(m,b,c,[(-.009,EYE+.005,.131),(0,EYE+.008,.133),(.009,EYE+.005,.131)],.0016)
        return
    b='Chest'
    def pt(x,y,d=0):return (.112+x,1.309+y,.12-.66*x+d)
    m.oval(b,'17334d',pt(0,0),(.025,.026,.009),22,8)
    line(m,b,gold,[pt(.023*cos(tau*j/24),.023*sin(tau*j/24),.012) for j in range(25)],.0019)
    if i==1:
        for s in [-1,1]:
            line(m,b,'9feeec',[pt(.016*cos(j*tau/18),.006*sin(j*tau/18)+s*.009*cos(j*tau/18),.014) for j in range(19)],.0014)
    if i==2:
        line(m,b,'fff0ce',[pt(-.007,-.006,.015),pt(-.007,.01,.015),pt(.01,.014,.015),pt(.01,-.004,.015)],.0022)
        for x in [-.01,.006]:m.oval(b,gold,pt(x,-.006,.015),(.005,.004,.003),9,4)
    if i==3:
        for j in range(-3,4):
            line(m,b,gold,[pt(0,-.014,.014),pt(j*.004,.012-.001*j*j,.014)],.002)
    if i==4:
        line(m,b,'ffefd6',[pt(x,y,.014) for x,y in [(-.016,.01),(-.004,.004),(0,-.006),(.008,.008),(.016,.011)]],.0026)
    m.oval(b,gold,pt(0,-.024,.014),(.003,.006,.003),10,4)

def stage(kind):
    """Props in portrait space. No change to the campus collision or navigation layers."""
    m=Mesh(skeleton(),2)
    def block(x,y,z,w,h,d,c):
        m.skin('Root',c,[(y+h*u,w*r*.5,d*r*.5,x,z) for u,r in
            [(-.5,.02),(-.498,.98),(-.43,1),(.43,1),(.498,.98),(.5,.02)]],16,.18)
    def reed(a,b,r,c):m.rod('Root',c,a,b,r,n=9)
    def petal(x,y,z,r,c,angle):
        m.oval('Root',c,(x,y,z),(r*.46,r,r*.31),9,6,1,angle)
    steel='24505a'
    gold='e6ae5d'
    wood='99502f'
    cherry='cb8150'
    if kind=='bench':
        for s in [-1,1]:
            x=s*.643
            for z in (-.36,.077):block(x,.225,z,.065,.45,.062,steel)
            block(x,.43,-.137,.077,.08,.55,steel)
            block(x,.66,-.385,.065,.52,.061,steel)
            block(x,.644,-.134,.08,.045,.55,wood)
            reed((x,.46,.09),(x,.655,.09),.026,steel)
            petal(x,.543,.116,.019,gold,0)
        for i in range(5):block(0,.455,.052-.095*i,1.33,.037,.089,[wood,cherry][i%2])
        for i in range(3):
            block(0,.64+.102*i,-.35,1.41,.091,.049,[wood,cherry][i%2])
            for x in [-.632,.632]:petal(x,.64+.102*i,-.319,.011,gold,0)
    if kind=='rail':
        for x in [-.81,.81]:
            block(x,.54,.514,.095,1.08,.084,steel)
            for y in [.045,.93,1.098]:block(x,y,.514,.122,.043,.115,gold)
            m.oval('Root',gold,(x,1.15,.514),(.057,.055,.057),14,8)
        for y in [.205,.831,.966]:block(0,y,.514,1.67,.041,.049,steel)
        block(0,1.005,.514,1.65,.066,.094,wood)
        for i in range(7):
            x=(i-3)*.219
            block(x,.517,.514,.018,.618,.019,steel)
            for s in [-1,1]:
                line(m,'Root',gold,[(x,.44,.513),(x+s*.087,.64,.513),(x,.74,.513)],.009)
    if kind=='wall':
        block(0,.98,-.253,1.43,1.96,.172,'dfcfb3')
        for i in range(21):
            y=.048+i*.094
            for k in range(6):
                x=-.716+(k-.5*(i%2))*.287
                l=max(x,-.716)
                r=min(x+.281,.716)
                if r>l:block((l+r)/2,y,-.161,r-l,.09,.021,['eacfb3','eac3a5','dbad91','e5b997'][(k*5+i*3+i//2)%4])
        block(0,1.975,-.238,1.54,.059,.257,steel)
        for i in range(9):
            x=-.68+.167*i
            t=1.973
            for j in range([5,8,4,2,1,2,4,7,6][i]):
                end=x+.038*cos(i+j*1.7)
                reed((x,t,-.115),(end,t-.086,-.114),.006,'36634a')
                for s in [-1,1]:
                    petal(x+.032*s,t-.047,-.094,.058,['56865c','3c7250','7b9a45'][(i+j+s)%3],s*.72)
                x=end;t-=.086
    return m
