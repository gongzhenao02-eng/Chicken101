"""Original Water Court miniatures. Metres, Y up, +Z forward. Editable swept profiles.
The three tessellation tiers use one set of landmarks and the same bind pose.
"""
import numpy as np
from math import sin,cos,pi
from functools import lru_cache

@lru_cache(None)
def pigment(hex):
    return np.array([int(hex[i:i+2],16)/255 for i in (0,2,4)])**2.2
def shade(c,f):
    return ''.join('%02x'%min(255,int(x)) for x in (pigment(c)*f)**(1/2.2)*255)

@lru_cache(None)
def rings(n,m,p):
    t=np.arange(n+1)*2*pi/n
    x,z=np.sin(t),np.cos(t)
    row=np.arange(m-1)[:,None]*(n+1)+np.arange(n)
    tri=np.stack([row,row+1,row+n+1,row+1,row+n+2,row+n+1],2).reshape(-1,3)
    uv=np.stack(np.meshgrid(np.linspace(0,1,n+1),np.linspace(0,1,m)),2)
    return np.sign(x)*abs(x)**p,np.sign(z)*abs(z)**p,tri,uv
class Mesh:
    def __init__(self,bones,tier):
        self.tier=tier
        self.bones=list(bones)
        self.n=[5,9,21][tier]
        self.v=[];self.i=[];self.count=0
    def skin(self,b,c,sections,n=None,p=1,rot=None,blend=None):
        n=n or self.n
        y,w,d,x,z=np.asarray(sections).T[:,:,None]
        a,bz,tri,uv=rings(n,len(y),p)
        xyz=np.stack([x+w*a,np.broadcast_to(y,(len(y),n+1)),z+d*bz],2)
        if rot is not None:
            center,m=rot
            xyz=(xyz-center)@m.T+center
        # Smooth normals across the cylindrical seam.
        v=xyz[:,:-1]
        du=np.roll(v,-1,axis=1)-np.roll(v,1,axis=1)
        dv=v[np.minimum(np.arange(len(v))+1,len(v)-1)]-v[np.maximum(np.arange(len(v))-1,0)]
        norm=np.cross(du,dv)
        norm/=np.maximum(np.linalg.norm(norm,axis=2,keepdims=True),1e-10)
        norm=np.concatenate([norm,norm[:,:1]],1)
        color=pigment(c)*np.clip(.93+.09*norm[:,:,1:2]+.055*uv[:,:,1:2],.7,1.12)
        j=np.zeros((*xyz.shape[:2],4));wt=j.copy()
        j[:,:,0]=self.bones.index(b);wt[:,:,0]=1
        if blend:
            k,start,end=blend
            j[:,:,1]=self.bones.index(k)
            wt[:,:,1]=np.clip((xyz[:,:,1]-start)/(end-start),0,1)
            wt[:,:,0]=1-wt[:,:,1]
        self.v.append(np.concatenate([xyz,norm,uv,color,j,wt],2).reshape(-1,19))
        self.i.append(tri+self.count)
        self.count+=xyz.shape[0]*xyz.shape[1]
    def oval(self,b,c,center,r,n=None,m=None,p=1,slant=0):
        n=n or self.n;m=m or [3,5,11][self.tier]
        x,y,z=center;w,h,d=r
        sec=[]
        for i in range(m+1):
            a=pi*(i/m-.5)
            t=max(.001,cos(a))**p
            sec.append((y+h*np.sign(sin(a))*abs(sin(a))**p,w*t,d*t,x,z))
        mat=np.array([[cos(slant),-sin(slant),0],[sin(slant),cos(slant),0],[0,0,1]])
        self.skin(b,c,sec,n,p,(np.array(center),mat) if slant else None)
    def rod(self,b,c,start,end,r,w=None,n=None):
        a=np.asarray(start);e=np.asarray(end)
        mid=(a+e)*.5
        axis=(e-a)/np.linalg.norm(e-a)
        u=np.cross(axis,[0,0,1] if abs(axis[2])<.98 else [1,0,0]);u/=np.linalg.norm(u)
        mat=np.stack([u,axis,np.cross(u,axis)],1)
        h=np.linalg.norm(e-a)*.5
        self.skin(b,c,[(mid[1]+v,r*t,(w or r)*t,mid[0],mid[2]) for v,t in ((-h,.03),(-h*.94,1),(h*.94,1),(h,.03))],n or [4,5,7][self.tier],1,(mid,mat))
    def finish(self):
        return np.concatenate(self.v),np.concatenate(self.i)

def skeleton(cat=False):
    b={'Root':(None,0,0,0)}
    if cat:
        b.update(Hips=('Root',0,.29,-.16),Chest=('Hips',0,.31,.16),Head=('Chest',0,.44,.29),Tail=('Hips',0,.34,-.3),Tip=('Tail',0,.53,-.43))
        for h,z,parent in [('Fore',.18,'Chest'),('Hind',-.18,'Hips')]:
            for side,x in [('L',.09),('R',-.09)]:
                b[h+side]=(parent,x,.28,z)
                b[h+'Paw'+side]=(h+side,x,.13,z)
        return b
    b.update(Hips=('Root',0,.918,0),Spine=('Hips',0,1.06,0),Chest=('Spine',0,1.27,0),Neck=('Chest',0,1.461,0),
             Head=('Neck',0,1.528,0),Eyes=('Head',0,1.628,.109),Prop=('Chest',0,1.275,.165),Bag=('Chest',0,1.32,0),Charm=('Chest',0,1.36,.135),Board=('Root',0,0,0),Page=('Prop',0,1.28,.192))
    for side,x in [('L',1),('R',-1)]:
        for name,parent,u,y,z in [('Shoulder','Chest',.117,1.398,0),('Arm','Shoulder'+side,.208,1.376,0),('Forearm','Arm'+side,.251,1.116,0),('Hand','Forearm'+side,.255,.88,.026),
            ('Thigh','Hips',.097,.918,0),('Shin','Thigh'+side,.097,.5,0),('Ankle','Shin'+side,.097,.082,0),('Toe','Ankle'+side,.097,.031,.125)]:
            b[name+side]=(parent,x*u,y,z)
    b['Device']=('HandR',-.255,.845,.067)
    return b

def human(a,t):
    m=Mesh(skeleton(),t)
    o,r=m.oval,m.rod
    skin,hair,coat,accent,pants,cut,fit,prop,glasses=a['style']
    role=a['role']
    cream='fff1d6';ink='242235';brass='f4bd63';white='fffaf1'
    vest=fit in ('VEST','OVERALLS','RUNNER')
    cropped=fit in ('VEST','RUNNER','HOODIE')
    dark=shade(coat,.55)
    fine=[4,6,14][t]
    def patch(b,c,center,rad,p=.34,slant=0):
        o(b,c,center,rad,fine if t==0 else [0,8,17][t],[3,4,9][t],p,slant)
    def body(b,c,*profile,blend=None):
        m.skin(b,c,[(y,x,z,0,0) for y,x,z in profile],int(m.n*1.3),.86,blend=blend)
    # Legs, pressed hems, sneakers and separate forefoot.
    for side,sign in [('L',1),('R',-1)]:
        x=.097*sign;leg='Thigh'+side;shin='Shin'+side;foot='Ankle'+side
        calf=skin if fit=='SKIRT' else pants
        m.skin(leg,skin if fit=="SKIRT" else pants,[(.46,.055,.063,x,0),(.53,.069,.071,x,0),(.70,.081,.095,x,0),(.87,.085,.086,x,0),(.96,.054,.056,x,0)],blend=(shin,.55,.46))
        m.skin(shin,calf,[(.1,.052,.055,x,0),(.17,.057,.061,x,0),(.355,.069,.076,x,-.009),(.452,.064,.065,x,0),(.53,.067,.071,x,0)],blend=(leg,.452,.55))
        if t:
            patch(shin,cream if fit=='SKIRT' else shade(pants,1.18),(x,.16,0),(.061,.029,.066))
        patch(foot,shade(ink,1.25),(x,.059,.044),(.072,.052,.137),.57)
        patch(foot,cream,(x,.024,.044),(.074,.023,.142))
        if t:
            patch(foot,accent,(x,.089,.062),(.055,.018,.048),.65)
            for z in [.052,.078]:r(foot,white,(x-.038,.106,z),(x+.038,.106,z),.004)
    if fit=='SKIRT':
        body('Hips',pants,(.59,.238,.198),(.655,.23,.195),(.92,.182,.146),(1.04,.15,.109))
        if t:body('Hips',accent,(.642,.234,.2),(.658,.232,.199))
    else:o('Hips',pants,(0,.925,0),(.167,.115,.105),p=.65)
    body('Chest',coat,(.905 if cropped else .813,.207,.157),(.93,.201,.156),(.99,.188,.147),(1.096,.151,.111),(1.26,.188,.131),(1.38,.207,.117),(1.43,.136,.09),(1.45,.07,.062),blend=('Hips',1.28,.92))
    body('Neck',skin,(1.402,.065,.058),(1.56,.055,.052))
    if fit=='HOODIE':o('Chest',shade(coat,1.14),(0,1.376,-.084),(.215,.109,.127))
    if t:
        r('Chest',shade(coat,1.22),(-.179,.963,.088),(.179,.963,.088),.008)
        for x in [-.13,.13]:
            r('Chest',shade(coat,1.19),(x,1.366,.111),(x*.82,1.133,.097),.004)
        patch('Chest',cream,(0,1.362,.094),(.062,.08,.032),.7)
        for sign in [-1,1]:
            patch('Chest',cream if vest else shade(coat,1.25),(.063*sign,1.39,.104),(.037,.062,.018),.48,-sign*.64)
            if fit!='HOODIE':
                patch('Spine',dark,(sign*.112,1.029,.101),(.046,.009,.011),.35,sign*.18)
        r('Chest',dark,(0,1.045,.12),(0,1.337,.134),.006)
        for y in [1.12,1.21,1.303]:o('Chest',brass,(0,y,.135),(.009,.009,.008),fine,4)
    for side,sign in [('L',1),('R',-1)]:
        arm='Arm'+side;lower='Forearm'+side;hand='Hand'+side
        c=cream if vest else coat
        x=sign*.252
        m.skin(arm,c,[(1.067,.047,.052,x,0),(1.135,.065,.069,x,0),(1.32,.074,.078,.219*sign,0),(1.392,.063,.067,.202*sign,0),(1.44,.018,.035,.188*sign,0)],blend=(lower,1.17,1.08))
        m.skin(lower,c,[(.91,.044,.051,x,.023),(.99,.052,.056,x,.015),(1.085,.061,.065,x,0),(1.147,.054,.055,x,0)],blend=(arm,1.07,1.15))
        patch(lower,shade(c,.76),(x,.938,.02),(.051,.025,.054))
        o(hand,skin,(x,.848,.033),(.042,.084,.049),p=.84)
        if t:o(hand,skin,(x-sign*.031,.853,.066),(.019,.04,.022),fine,4)
    for side,sign in [('L',1),('R',-1)]:
        o('Arm'+side,cream if vest else coat,(sign*.202,1.366,0),(.076,.079,.081))
    if a['kind']=='player':
        patch('Device',ink,(-.255,.845,.076),(.043,.082,.01))
        patch('Device','79abae',(-.255,.845,.087),(.037,.075,.004))
    # Jaw, cheek planes, ear, eye whites and iris all have independent volumes.
    head='Head';brow=shade(hair,.44)
    m.skin(head,skin,[(1.494,.024,.044,0,.033),(1.512,.067,.078,0,.027),(1.56,.1,.104,0,.014),(1.619,.117,.115,0,.003),(1.686,.118,.12,0,-.004),(1.744,.095,.094,0,-.008),(1.77,.04,.054,0,-.008)],m.n*2,.93)
    number=int(a['code'][1:])
    spacing=.045+.002*(number%5)
    for sign in [-1,1]:
        o(head,skin,(sign*.11,1.596,0),(.027,.036,.025),fine,4)
        if t:
            x=sign*spacing
            o('Eyes',white,(x,1.617,.11),(.024,.014,.009),8,5)
            o('Eyes',ink,(x,1.617,.117),(.0115,.014,.006),8,5)
            o('Eyes',white,(x-.003,1.621,.123),(.0035,.0035,.002),6,3)
            r('Eyes',brow,(x-.022,1.629,.117),(x+.022,1.629,.113),.003)
            r(head,brow,(sign*.028,1.652,.12),(sign*.075,1.652+.002*(number%4),.096),.005)
            if glasses:
                for k in [-1,1]:
                    r(head,ink,(x-.039,1.617+k*.026,.135),(x+.039,1.617+k*.026,.135),.004)
                    r(head,ink,(x+k*.039,1.591,.135),(x+k*.039,1.643,.135),.004)
                r(head,ink,(sign*.088,1.625,.136),(sign*.122,1.621,.009),.004)
    if t:
        if glasses:r(head,ink,(-.013,1.627,.135),(.013,1.627,.135),.004)
        o(head,shade(skin,.98),(0,1.589,.119),(.011,.019,.011),fine,5)
        for sign in [-1,1]:r(head,'944944',(0,1.545,.116),(sign*.026,1.553,.113),.0036)
    # Sculpted crown, forehead part and asymmetric locks.
    o(head,hair,(0,1.727,-.011),(.142,.087,.147),m.n+3)
    o(head,hair,(0,1.645,-.074),(.136,.142,.092))
    for sign in [-1,1]:
        o(head,hair,(sign*.113,1.656,-.001),(.026,.067,.073),fine,5)
    if cut in ('BOB','HALF_BUN','LONG'):
        end={'BOB':1.484,'HALF_BUN':1.409,'LONG':1.344}[cut]
        for i in range(-3,4):
            a0=i*.572
            x=.129*sin(a0)
            o(head,shade(hair,1+.105*cos(4*i)),(x,(end+1.718)/2,-.124*cos(a0)),(.05,(1.73-end)/2,.057),fine,[3,6,9][t],.76,-.12*sin(a0))
    if cut in ('CURL_BUN','BUN','HALF_BUN','PONYTAIL'):
        o(head,hair,(.023,1.774,-.112),(.092,.082,.086))
        if cut=='PONYTAIL':o(head,hair,(0,1.599,-.174),(.069,.173,.061))
        if cut=='CURL_BUN':
            for i in range(7):o(head,shade(hair,1.12),(.081*sin(i*1.7),1.79+.057*cos(i*1.7),-.1-.01*i),(.048,.048,.042),fine,5)
    if cut=='BRAID':
        for i in range(9):
            o(head,shade(hair,1.1 if i%2 else .93),(-.117-.016*sin(i*2.8),1.593-i*.031,-.048+.025*i),(.044-i*.002,.045,.038),fine,5)
        patch(head,accent,(-.118,1.332,.16),(.03,.014,.028))
    if cut=='CURLS':
        for i in range(15 if t else 7):
            v=i*2.4
            o(head,shade(hair,.86+.24*(i%3)),(.109*sin(v),1.703+.037*sin(v*4),.097*cos(v)),(.048,.053,.044),fine,5)
    else:
        for i in range([2,4,6][t]):
            o(head,shade(hair,1+.09*i),(-.093+.022*i,1.707+.008*i,.081+.006*i),(.029,.09,.027),fine,6,.9,-.85)
    if cut in ('CAP','UNIFORM_CAP','HEADBAND'):
        patch(head,accent,(0,1.692,0),(.15,.02,.154),.77)
        if cut!='HEADBAND':
            patch(head,coat,(0,1.756,-.003),(.158,.062,.16),.65)
            patch(head,dark,(0,1.697,.115),(.137,.013,.101))
    if t and cut not in ('CAP','UNIFORM_CAP','HEADBAND','CURLS'):
        for i in range(3):
            o(head,shade(hair,1.55),(-.074+.018*i,1.723+.008*i,.125+.002*i),(.004,.042,.004),6,4,.94,-.87)
    if a['code'] in ('C000','C006'):
        for i in [-1,1]:o(head,'94cc83' if i>0 else '42ae8d',(.115+i*.012,1.689+.013*i,.097),(.016,.039,.013),fine,5,.94,-.75+.67*i)
        o(head,brass,(.112,1.681,.11),(.012,.012,.012),fine,4)
    if a['code']=='C006':
        for sign in [-1,1]:
            patch(head,'299991',(.134+sign*.017,1.676,.069),(.024,.038,.014),.64,sign*.57)
    if a['kind']!='player':
        # Individual glass enamel pins and variations in the hair part, keeping the roster pigments.
        tone=['bc644c','de9855','f8cf71','6a9362','41a39a','41709c','8465a4','b96589'][number%8]
        if t:
            patch('Chest',tone,(.109,1.323,.122),(.021,.024,.012),.63,.15*(number%3))
            r('Chest',cream,(.1,1.317,.135),(.114,1.332,.135),.004)
            if number%3==1:o(head,tone,(.117,1.673,.078),(.013,.029,.012),8,5,.81,-.52)
            if number%3==2:
                for x in [-.12,.12]:o(head,brass,(x,1.566,.014),(.01,.016,.01),6,4)
    if role=='duty' or fit=='UNIFORM':
        patch('Chest',brass,(-.1,1.31,.121),(.035,.046,.01))
        patch('Chest',white,(-.1,1.31,.132),(.029,.023,.004))
    if prop in ('SATCHEL','TOTE'):
        leather=shade(accent,.58)
        r('Chest',leather,(-.148,1.443,-.086),(-.148,1.443,.086),.019,.016)
        for z in (1,-1):
            path=[(-.148,1.443,z*.086),(-.105,1.378,z*.128),(.011,1.241,z*.144),(.114,1.103,z*.128),(.173,1.012,z*.129)]
            for va,vb in zip(path,path[1:]):r('Chest',leather,va,vb,.019,.012)
        r('Bag',leather,(.173,1.01,-.13),(.19,1.01,.117),.018,.014)
        patch('Bag',accent,(.176,.97,.152),(.126,.106,.064))
        patch('Bag',shade(accent,1.23),(.176,1.007,.211),(.118,.046,.015))
        patch('Bag',brass,(.176,.968,.225),(.02,.023,.009))
        if cut=='HALF_BUN':
            for i in range(5):
                v=2*pi*i/5
                r('Charm',brass,(0,1.335,.149),(.024*sin(v),1.335+.024*cos(v),.149),.006)
    elif prop=='CAMERA':
        for x in [-1,1]:r('Chest',ink,(x*.12,1.41,.072),(x*.09,1.278,.174),.008)
        patch('Prop',ink,(0,1.275,.18),(.112,.072,.044))
        r('Prop',accent,(0,1.275,.2),(0,1.275,.248),.058,n=12)
        r('Prop','193741',(0,1.275,.239),(0,1.275,.263),.046,n=12)
        patch('Prop',cream,(-.073,1.315,.224),(.023,.012,.006))
    elif prop in ('BOOK','NOTES','PORTFOLIO','LAPTOP','TABLET','PHONE'):
        folio=prop in ('PORTFOLIO','LAPTOP')
        x=.116 if folio else .072
        w,h=(.153,.175) if folio else (.106,.129)
        cover='99442f' if folio else accent
        patch('Prop',cover,(x,1.216,.165),(w,h,.034))
        patch('Prop',cream,(x,1.216,.169),(w-.005,h-.008,.029))
        patch('Page',cover,(x,1.216,.201),(w,h,.007))
        r('Page',shade(cover,.55),(x+w*.59,1.21-h,.21),(x+w*.59,1.21+h,.21),.006)
    if prop=='BACKPACK' or role=='sport':
        for sign in [-1,1]:
            r('Chest','286963',(sign*.151,1.42,.104),(sign*.134,1.035,.124),.022)
            r('Chest','286963',(sign*.15,1.421,.108),(sign*.15,1.421,-.15),.024)
        patch('Chest','287d75',(0,1.218,-.17),(.173,.212,.088))
        patch('Chest','45988a',(0,1.149,-.248),(.148,.09,.025))
        r('Chest',brass,(-.105,1.196,-.279),(.105,1.196,-.279),.004)
    if a['kind']=='player' or role=='skater':
        patch('Board','326a68',(0,-.048,0),(.165,.029,.482))
        for sign in [-1,1]:
            r('Board',ink,(-.179,-.087,.323*sign),(.179,-.087,.323*sign),.054,n=8)
            for x in [-.164,.164]:o('Board','df884c',(x,-.086,.323*sign),(.031,.061,.062),fine,4)
    return m.finish()

def feline(a,t):
    m=Mesh(skeleton(True),t)
    o,r=m.oval,m.rod
    fur,patch=a['style']
    o('Hips',fur,(0,.292,-.05),(.158,.142,.289))
    o('Chest',fur,(0,.308,.15),(.151,.145,.171))
    o('Chest',patch,(0,.31,.221),(.108,.12,.088))
    o('Head',fur,(0,.464,.299),(.157,.143,.143))
    for sign,side in [(-1,'R'),(1,'L')]:
        x=.093*sign
        m.skin('Head',fur,[(.52,.076,.052,x,.3),(.57,.061,.043,x,.303),(.667,.004,.01,x*1.4,.287)])
        o('Head','db907f',(x,.573,.339),(.026,.038,.011),5,4)
        o('Head',patch,(.037*sign,.422,.419),(.048,.039,.032),7,4)
        o('Head','c7b565',(sign*.067,.486,.42),(.027,.032,.013),7,4)
        o('Head','241e26',(sign*.067,.487,.431),(.014,.028,.007),7,4)
        if t:o('Head','fff4e4',(sign*.067,.5,.438),(.006,.006,.003),5,3)
        for h,z in [('Fore',.18),('Hind',-.18)]:
            o(h+side,fur,(x,.223,z),(.057,.124,.064))
            o(h+'Paw'+side,fur,(x,.099,z),(.039,.084,.042))
            o(h+'Paw'+side,patch,(x,.033,z+.026),(.049,.033,.066))
    o('Head','c67570',(0,.446,.445),(.021,.013,.011))
    r('Tail',fur,(0,.31,-.27),(0,.553,-.44),.037)
    r('Tip',fur,(0,.517,-.412),(0,.748,-.39),.032)
    o('Tip',patch,(0,.74,-.39),(.036,.057,.036))
    return m.finish()
