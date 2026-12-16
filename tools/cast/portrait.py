"""South Gate cast. All facial features share the same chin and eye landmarks.
Dimensions are in metres, +Z is forward. Only the lids and iris blink.
"""
from math import pi,sin,cos,sqrt,exp
import numpy as np

EYE=1.59
H='Head'
E='Eyes'

def head(m,a,t,shade,pigment):
    skin,hair,coat,accent,_,cut,fit,prop,glasses=a['style']
    mood=a.get("mood",0)
    num=int(a['code'][1:])
    strong=num in (4,5) or (num>6 and cut in ('CROP','CAP','SIDE_PART','UNIFORM_CAP'))
    # Soft, continuous jaw, asymmetric forelock and small projecting nose.
    width=(1.04 if strong else .987)+.012*(num%3-1)
    jaw=(1.077 if strong else [1,.967,1.047,.947][num%4])
    skin=shade(skin,1.095)
    ink='291e30' if num!=3 else '403454'
    eye=['29766c','944b34','93602a','5958a0','396365','597388','347f82'][num%7]
    milk='fff9ed'
    n=64 if "mood" in a else [12,24,44][t]
    def oval(c,pt,rad,angle=0,b=H,big=False,p=1):
        seg,rows=([(4,3),(7,4),(11,6)],[(8,4),(12,6),(20,9)])[int(big)][t]
        m.oval(b,c,pt,rad,seg,rows,p,angle)
    def rod(c,start,end,r,b=H):
        m.rod(b,c,start,end,r,n=[3,4,6][t])
    face=[(1.469,.005,.009,.069),(1.477,.028*jaw,.036,.05),
          (1.494,.052*jaw,.064,.032),(1.522,.072*jaw,.085,.018),
          (1.546,.084,.103,.005),(1.566,.091,.107,.002),
          (1.59,.092,.11,0),(1.619,.094,.109,-.001),
          (1.654,.091,.102,-.002),(1.682,.081,.088,-.003),
          (1.711,.055,.064,-.004),(1.726,.01,.019,-.004)]
    m.skin(H,skin,[(y,w*width,d,0,z) for y,w,d,z in face],n,.91)
    v=m.v[-1]
    x,y,z=v[:,:3].T
    # A soft gradient on the cheeks is baked into vertex colours, so it
    # follows profile turns and never looks like a pair of raised stickers.
    warm=np.exp(-((abs(x)-.053)/.022)**2-((y-1.562)/.017)**2)*(z>.045)
    if mood in (1,2,4):warm*=1.42
    v[:,8:11]*=np.array([1.06,1.045,1.09])+warm[:,None]*[.10,-.37,-.29]
    v[:,8:11]*=(1-.16*np.clip((y-1.59)*18,0,1)-.10*np.clip((1.51-y)*30,0,1))[:,None]
    def at(x,y,offset=0):
        j=next((i for i in range(1,len(face)) if face[i][0]>=y),len(face)-1)
        low,high=face[j-1],face[j]
        u=(y-low[0])/(high[0]-low[0])
        w,d,z=(p+u*(q-p) for p,q in zip(low[1:],high[1:]))
        return (x,y,z+d*max(.001,1-abs(x/(w*width))**(2/.91))**(.91/2)+offset)
    def band(b,c,points,offset):
        m.panel(b,c,[[at(x,y-h,offset),at(x,y+h,offset)] for x,y,h in points])
    for sign in [-1,1]:
        oval(skin,(sign*.091,1.563,.002),(.014,.026,.017),-.1*sign)
        if t:
            oval(shade(skin,.72),(sign*.096,1.564,.014),(.008,.016,.006))
            if num in (1,2,3,5) or (num>6 and num%4==1 and not strong):
                oval('f7c876',(sign*.1,1.541,.013),(.004,.006,.004))
                if num==1:oval('ffdbc2',(sign*.1,1.527,.013),(.004,.01,.004))
        gap=.038+.00075*(num%3)
        center=sign*gap
        slope=[.0023,.004,-.0006,.0008,.0007,.003,.002][num%7]
        h=[.0134,.011,.014,.012,.0102,.0098,.0124][num%7]
        h*=[1,.86,1,1.23,.94,.76,.92][mood]
        radius=.0188 if strong else .0205
        steps=[6,10,16][t]
        ts=[i*2/steps-1 for i in range(steps+1)]
        def lid(u):return EYE+slope*u+h*.86*(1-u*u)**.84
        def lower(u):return EYE+slope*u-h*.64*(1-u*u)**.87
        def ex(u):return center+sign*u*radius
        if mood==1 or (mood==2 and sign==1):
            band(E,ink,[(ex(u),EYE+.005*(1-u*u)+.001*u,.0022*(1-.78*u*u)) for u in ts],.0026)
            band(H,shade(skin,.7),[(ex(u),EYE-.007+.002*u*u,.0008*(1-u*u)) for u in ts],.0019)
        else:
            m.panel(E,'fff4e4',[[at(ex(u),lower(u),.0011),at(ex(u),lid(u),.0011)] for u in ts])
            # Clip the layered iris to the almond, including upper lash shadow.
            for col,r,dy,depth in [(ink,.0106,.001,.0021),(eye,.0091,0,.0026),
                                  (ink,.0061,.002,.0031)]:
                disc=[]
                for u in ts:
                    dx=u*r-.0015
                    curve=sqrt(max(0,1-u*u))*r
                    low=max(lower(dx/radius)+.0001,EYE+dy-curve)
                    high=min(lid(dx/radius)-.0001,EYE+dy+curve)
                    disc.append([at(center+sign*dx,low,depth),at(center+sign*dx,high,depth)])
                m.panel(E,col,disc)
            band(E,ink,[(ex(u),lid(u),.0005+(.00095 if strong else .00185)*(u+1)**.65) for u in ts]+
                 [(ex(1.088 if strong else 1.23),EYE+slope+.005,.00008)],.0038)
            band(E,shade(ink,1.7),[(ex(u),lower(u),.00024+.0005*(u+1)/2) for u in ts[steps//2:]],.002)
            oval('ffffff',at(center-.0045,EYE+.004,.0047),(.0032,.00325,.0015),b=E)
            if t:
                oval('ffedba',at(center+.003,EYE-.004,.004),(.0017,.0013,.0008),b=E)
                if not strong:band(E,ink,[(ex(.81),lid(.81),.0015),(ex(1.11),EYE+.01,.00009)],.0039)
                band(H,shade(skin,.62),[(ex(u),lid(u)+.005,.00054*(1-u*u)) for u in ts],.0012)
            if 'mood' in a:
                band(E,'f8d59d',[(center+u*.006,EYE-.0055+.0022*u*u,.00083*(1-u*u)) for u in ts],.0037)
                oval('ffffff',at(center-.0007,EYE+.0052,.0047),(.0011,.0012,.0007),b=E)
        brow=.003 if strong else .00192
        slant=[-.001,.003,-.003,-.002,.002,.004][num%6]
        slant+=[0,-.002,.003*sign,-.001,-.005,.006,.006*sign][mood]
        band(H,shade(hair,.58),[(ex(u),EYE+[0,.001,.002*sign,.007,.004,-.004,.004*sign][mood]+(.02 if strong else .024)+(.0027 if strong else .005)*(1-u*u)+slant*u,brow*w)
             for u,w in [(-1,.27),(-.85,.93),(-.3,1),(.53,.78),(1,.45),(1.28,.02)]],.0022)
        if glasses:
            count=[10,16,26][t]
            path=[]
            for i in range(count+1):
                theta=i*2*pi/count
                path.append([(center+(.029+d)*cos(theta),EYE+.0002+(.023+d)*sin(theta),.121-.004*sign*cos(theta)) for d in [-.00145,.00145]])
            m.panel(H,'372b35',path)
            rod('392939',(sign*.067,EYE+.007,.118),(sign*.098,EYE+.003,.003),.0018)
            if t:oval('f2cd89',(sign*.069,EYE+.006,.12),(.0026,.002,.002))
    if glasses:rod('45333b',(-.013,EYE+.005,.123),(.013,EYE+.005,.123),.0016)
    # Nose bridge, tip and lower lip use a shallow swept surface.
    nose=[(1.541,.001,.001),(1.545,.006,.004),(1.551,.008,.0095),(1.563,.0055,.005),(1.588,.004,.0005)]
    m.skin(H,skin,[(y,w,d*.69,0,at(0,y)[2]+d*.33-.0006) for y,w,d in nose],[6,10,16][t])
    m.v[-1][:,8:11]*=[1.08,.985,1.02]
    if t:oval(shade(skin,.69),(.003,1.546,.113),(.002,.00083,.0008),-.08)
    lift=[.0035,.002,.004,.0018,.002,.0032][num%6]
    if mood:lift=[0,.007,.005,.001,-.002,-.003,.0003][mood]
    lip='823f43' if int(skin[:2],16)>176 else '642f37'
    smile=[(-1,.2),(-.72,.87),(-.29,1),(0,.84),(.31,1),(.77,.85),(1,.03)]
    if mood in (1,3):
        oval('77343b',at(0,1.516,.002),(.014 if mood==1 else .007,.005 if mood==1 else .008,.002))
        if mood==1:band(H,milk,[(.012*u,1.518+.002*u*u,.00155*(1-u*u)) for u,w in smile],.0043)
    band(H,lip,[((.017 if num%2 else .0158)*u,1.516+lift*u*u+(.0016 if num%3==1 else .00045)*u,(.0013 if strong else .00166)*w) for u,w in smile],.0022)
    if t:
        band(H,shade(skin,.88) if strong else ('ba695a' if num==1 else 'e69180'),[(.011*u,1.513+.001*u*u,.00175*(1-u*u)) for u,w in smile],.0018)
        if num in (2,5):
            for sign in (-1,1):
                for u,dy in [(.034,.004),(.044,-.001),(.058,.005),(.05,.008)]:
                    oval(shade(skin,.54),at(sign*u,1.562+dy,.00086),(.00135,.0013,.0008))
    start=len(m.v)
    m.marks["hair"]=start
    coiffure(m,num,t,cut,hair,coat,accent,shade,pigment,oval,rod)
    if cut in ('BOB','BRAID','PONYTAIL','LONG','HALF_BUN'):
        for part in m.v[start:]:
            weight=np.clip((1.591-part[:,1])*3.1,0,.93)
            part[:,12]=m.bones.index('HairTail')
            part[:,15]=1-weight
            part[:,16]=weight

def coiffure(m,num,t,cut,hair,coat,accent,shade,pigment,oval,rod):
    bob=cut=='BOB'
    long=cut in ('HALF_BUN','LONG')
    short=cut in ('CURLS','SIDE_PART','CAP','CROP','UNIFORM_CAP','HEADBAND')
    hat=cut in ('CAP','UNIFORM_CAP')
    bun=cut in ('BUN','CURL_BUN','HALF_BUN','PONYTAIL')
    flip=-1 if num in (1,3,5) or (num>6 and num%2) else 1
    base=shade(hair,.71)
    glint=shade(hair,1.49)
    def lock(c,profile,streak=False,back=False):
        # Each row follows the sweep of a whole lock. A band of reflected
        # colour follows the bend, with a thinner broken line at portrait LOD.
        if t==2:
            rows=np.asarray([profile[0],*profile,profile[-1]])
            smooth=(9*(rows[1:-2]+rows[2:-1])-rows[:-3]-rows[3:])/16
            profile=[p for pair in zip(profile,smooth) for p in pair]+[profile[-1]]
        m.skin(H,c,[(y,w,d,x,z) for y,x,z,w,d in profile],[4,7,10][t],.94)
        v=m.v[-1]
        x,y,z=v[:,:3].T
        band=np.exp(-((y-(1.682-abs(x)*.35))/.019)**2)[:,None]
        v[:,8:11]*=.76+.36*v[:,7,None]+(.69 if streak else .28)*band
        if getattr(m,'illustrated',False):
            # Uneven glints broken into three tapered, curved silk filaments.
            for j,dx in enumerate([-.48,-.23,.38]):
                ribbon=[]
                for i,(h,x,z,w,d) in enumerate(profile):
                    f=i/(len(profile)-1)
                    u=dx+.09*sin(f*4+j)
                    r=.028*sin(pi*f)**2*(1+.49*sin(f*7))
                    ribbon.append([(x+w*l,h,z+(d*sqrt(1-l*l)+.0011)*(-1 if back else 1)) for l in [u-r,u+r]])
                m.panel(H,shade(hair,[.53,1.82,1.47][j]),ribbon,(0,0,-1 if back else 1))
        if streak and t==2:
            ribbon=[]
            for i,(h,x,z,w,d) in enumerate(profile):
                k=sin(pi*i/(len(profile)-1))
                ribbon.append([(x+w*dx*k,h,z+(d+.0006)*(-1 if back else 1)) for dx in [-.037,.065]])
            m.panel(H,glint,ribbon,(0,0,-1 if back else 1))
    # Shaped cap covers the crown and nape but leaves the forehead open.
    skull=[(1.515,.05,.061,0,-.045),(1.552,.092,.097,0,-.024),
           (1.608,.107,.117,0,-.012),(1.661,.107,.119,0,-.009),
           (1.701,.096,.107,0,-.008),(1.731,.07,.081,0,-.01),
           (1.744,.04,.049,.005*flip,-.012),(1.75,.001,.001,.007*flip,-.014)]
    m.skin(H,hair,skull,[12,24,36][t])
    cap=m.v[-1]
    x,y,z=cap[:,:3].T
    lift=np.clip((z-.008)*12,0,1)
    y+=np.maximum(1.672-y,0)*lift*.953
    y+=lift*.009*np.sin(x*72)*np.clip((1.69-y)*29,0,1)
    cap[:,8:11]*=(.61+.53*cap[:,7]+.18*np.exp(-((y-1.688)/.017)**2))[:,None]
    # Nape, side layers and loose locks at the temples.
    bottom=1.416 if bob else 1.27 if long else 1.539
    if long or bob:
        m.skin(H,base,[(bottom,.075,.04,0,-.078),(bottom+.035,.111,.064,0,-.071),
              (1.564,.111,.094,0,-.053),(1.66,.104,.079,0,-.061),(1.71,.058,.045,0,-.044)],[9,16,24][t])
        for i in (range(-2,3) if t else ()):
            u=i*.5
            tip=bottom+.018*sin(i*2.2)-.019
            lock(shade(hair,.82+.16*(i%2)),[(tip,.089*u+.01,-.093+.056*u*u,.002,.003),
                 (tip+.061,.095*u,-.126+.068*u*u,.038,.026),(1.586,.088*u,-.136+.052*u*u,.04,.022),
                 (1.687,.076*u,-.106+.032*u*u,.032,.02),(1.735,.038*u,-.046,.015,.011)],False,True)
    for s in [-1,1]:
        root=s*flip
        tip=(1.438 if bob else 1.364 if long else 1.556 if short else 1.5)+.012*s
        lock(shade(hair,.94 if s==1 else 1.09),[
             (tip,.082*root,.066,.001,.001),(tip+.025,.094*root,.056,.011,.016),
             (1.593,.096*root,.038,.014 if short else .022,.041),
             (1.658,.091*root,.035,.021,.05),(1.715,.058*root,.03,.027,.047),
             (1.741,.018*root,-.002,.016,.033)],True)
        if bob or long:
            lock(glint if num==3 else hair,[(tip-.014,.11*root,.012,.001,.002),
                (tip+.029,.116*root,.008,.012,.029),(1.574,.106*root,-.014,.016,.058),
                (1.67,.091*root,-.012,.021,.062),(1.721,.047*root,-.024,.01,.039)])
        if not short and t:
            lock(shade(hair,1.21),[(tip+.017,.071*root,.092,.0004,.0005),
                (1.582,.079*root,.074,.003,.004),(1.64,.083*root,.063,.007,.013),
                (1.69,.069*root,.062,.011,.019)],False)
    part=.042 if cut not in ('HALF_BUN','BRAID','BUN') else .002
    bangs=[(-.089,1.587,.018,-.067),(-.071,1.599,.025,-.037),(-.049,1.613,.023,-.014),
           (-.014,1.622,.016,.001),(.083,1.598,.022,.067),(.069,1.616,.017,.046)]
    if cut in ('CROP','HEADBAND','CAP','UNIFORM_CAP','BRAID'):
        bangs=[(-.087,1.618,.02,-.063),(-.065,1.647,.031,-.029),(.086,1.618,.022,.069),(.056,1.647,.035,.03)]
    if cut=='CURLS':
        bangs=[(-.085+i*.033,1.618+.013*sin(i*3.4),.026,-.078+i*.03+.017*sin(i)) for i in range(6)]
    if num==3:bangs=[(-.085,1.57,.014,-.074),(-.066,1.622,.024,-.049),(-.032,1.622,.023,-.021),(.008,1.607,.015,-.003),(.078,1.584,.023,.066),(.048,1.626,.024,.041)]
    for i,(tip,low,w,mid) in enumerate(bangs):
        if not t and i in (1,3):continue
        if hat:continue
        if num==5 and i<4:low+=.011
        shift=part+(mid-part)*.41
        end=1.742+.008*sin(i*1.4)
        if cut=='CURLS':end+=.012
        def row(u,x,d,r):
            z=.126-.065*max(0,(u-.49)/.51)**1.4-5.8*x*x
            return (low+(end-low)*u,flip*x,z+.003*(i%3),r*w,d)
        lock(shade(hair,.92+.11*(i%4)),[row(0,tip,.0009,.034),row(.25,(tip+mid)*.5,.012,.54),
             row(.52,mid,.018,1),row(.78,shift,.022,1.07),row(.93,shift*.93,.024,.76),
             row(1,shift*.85,.012,.18)],i%2==1)
    if cut=='CURLS':
        for i in range(10 if t else 5):
            u=i*pi*.763
            oval(shade(hair,.87+.16*(i%3)),(.078*cos(u),1.695+.017*sin(5*u),.082*sin(u)-.008),
                 (.035,.039,.038),u)
    if bun:
        oval(accent,(.013,1.728,-.081),(.058,.027,.051),-.25)
        if cut=='PONYTAIL':
            lock(hair,[(1.319,.032,-.174,.002,.002),(1.42,.026,-.198,.039,.034),
                      (1.58,.017,-.185,.057,.056),(1.729,.01,-.133,.05,.051),(1.756,.01,-.079,.019,.021)])
        else:
            oval(hair,(.016,1.763,-.072),(.064,.059,.067),-.46,big=True)
            if cut=='CURL_BUN' or t==2:
                for i in range(6):
                    u=i*pi/3
                    oval(shade(hair,1+.23*(i%2)),(.016+.047*cos(u),1.769+.035*sin(u),-.054),(.025,.032,.043),u)
            if num==2:
                for dx in (-1,1):oval('e9ad4c',(.046*dx,1.738,.005),(.031,.012,.009),.42*dx)
    if cut=='BRAID':
        for i in range(12):
            x=-.096-.02*sin(i*.31)+.009*(-1)**i
            r=.032-.0011*i
            oval(shade(hair,.84+.26*(i%2)),(x,1.556-i*.029,-.032+.19*min(1,i/7)),
                 (r,.038,r),.48*(-1)**i)
        oval('de9860',(-.089,1.21,.155),(.019,.018,.022))
        oval(hair,(-.082,1.17,.155),(.018,.047,.022),.28)
    if hat or cut=='HEADBAND':
        oval(accent,(0,1.646,-.006),(.121,.018,.146),big=True,p=.64)
        if hat:
            oval(coat,(0,1.708,-.005),(.123,.077,.151),big=True,p=.81)
            oval(shade(coat,.83),(0,1.647,.103),(.098,.008,.093),big=True)
            oval(accent,(0,1.694,.148),(.017,.021,.003))
    elif num in (0,6) or (num>6 and num%7==0):
        x=.077*flip
        for i in range(5 if t else 0):
            q=i*pi*.4
            oval('fff6dd' if num==0 else accent,(x+.011*sin(q),1.644+.011*cos(q),.127-.005*sin(q)*flip),
                 (.006,.01,.004),-q)
        if t:
            oval('db9b39',(x,1.644,.132),(.006,.006,.004))
            oval('61b495',(x-.01*flip,1.662,.123),(.005,.015,.005),.69*flip)
            oval('79be99',(x+.014*flip,1.661,.118),(.005,.014,.005),-.67*flip)
        else:oval('fff6e7',(x,1.644,.126),(.015,.015,.008))
    elif num==3:
        for k in range(2):
            rod('fff0b5',(.071,1.63+.011*k,.125),(.102,1.649+.011*k,.111),.0025)
