"""Hand keyed gestures and analytic two-link gait. Values are absolute local rotations (XYZ) and deltas in metres."""
from math import sin,cos,pi,acos,atan2,hypot
TAU=2*pi
walk=1.44
run=2.48
names='idle start walk run slow brake left45 right45 left90 right90 left180 right180 diagonal reverse slope stairs door sitDown seated standUp read phone listen wave point photo pet blocked skate glide ask finish strap page glasses holdCamera holdBook stretchUp tidy leanWall rail vault five fiveL duo salute'.split()
cats='sit pace turn stretch tail interact leave'.split()

def description(k,cat):
    speed={'walk':1,'run':.70,'idle':4,'start':.12,'slow':.18,'brake':.16,'sitDown':.56,'standUp':.48,'door':.45,'glide':1.8,'skate':1.4,'pace':1.3,'leave':.85,'tail':3.3}
    speed.update(stretchUp=3.4,tidy=2.25,leanWall=4,rail=4,vault=.74,five=2.2,fiveL=2.2,duo=3.2)
    sec=speed.get(k,.44 if k[-1].isdigit() else 2.45)
    cycle=k in 'walk run idle diagonal reverse slope stairs seated read phone listen blocked skate glide pace tail sit holdCamera holdBook'.split()
    gait=k in ('walk','run','diagonal','reverse','slope','stairs','start','slow')
    contact=.32 if k=='run' else .5
    events=([['L',0],['R',.5]] if gait else {'photo':[['shutter',.51]],'pet':[['touch',.5]],'page':[['turnPage',.48]],'door':[['handle',.36]],'sitDown':[['seat',.9]]}.get(k,[]))
    marks={'L':[0,contact],'R':[.5,.5+contact]} if gait else ({'ForeL':[0,.5],'HindR':[0,.5],'ForeR':[.5,1],'HindL':[.5,1]} if k in ('pace','leave') else {})
    return dict(seconds=sec,loop=[0,1] if cycle else [],contact=marks,events=events,cancel=[0 if cycle else .1,1],priority=1 if k in ('idle','tail') else 2 if gait else 3,stride=run if k=='run' else walk if gait else 0)

def pose(k,p):
    q=TAU*p;u=sin(q);pulse=sin(pi*p)**2
    a={}
    def xyz(name,x=0,y=0,z=0):a[name]=[x,y,z]
    def move(name,x=0,y=0,z=0):a[name+'@']=[x,y,z]
    def scale(name,x,y,z):a[name+'#']=[x,y,z]
    scale('Board',.0001,.0001,.0001)
    scale('Device',*([1.0 if k=='phone' else .0001]*3))
    blink=min(1,abs(p-.726)*31) if k in ('idle','listen','finish','read') else 1
    scale('Eyes',1,.036+.964*blink*blink*(3-2*blink),1)
    xyz('ArmL',-.08,0,.09);xyz('ArmR',.06,0,-.09)
    xyz('ForearmL',-.12);xyz('ForearmR',-.16)
    xyz('Chest',.02+.022*u);xyz('Head',-.026*u,.065*u)
    if k=='idle':
        breathe=sin(q-.36)
        move('Chest',0,.005*breathe,.002*u)
        xyz('Spine',-.018*breathe,-.06+.045*u,-.036+.012*u)
        xyz('Chest',.022+.012*u,.026,.048)
        xyz('Head',-.049+.019*sin(q-.5),.112*sin(q-.62),.032*sin(q+.24))
        xyz('ThighL',-.082,.085,.015)
        xyz('ShinL',.122)
        xyz('AnkleL',-.04,.063,-.015)
        xyz('ThighR',.054,-.092,-.019)
        xyz('AnkleR',-.054,-.07,.019)
        for sign,side in [(1,'L'),(-1,'R')]:
            xyz('Arm'+side,sign*.019*cos(q),0,sign*(.098+.014*breathe))
            xyz('Forearm'+side,-.137+.016*sin(q-.7))
        xyz('Bag',.028*u,0,.041*sin(q-.86))
    if k in ['walk','run','diagonal','reverse','slope','stairs','start','slow','brake']:
        fast=k=='run'; span=.32 if fast else .5; length=run if fast else walk
        power={'start':p,'brake':1-p,'slow':1-.85*p}.get(k,1)
        if k=='reverse':length=-length*.7
        half=p%.5
        bounce=(-.124-.025*sin(pi*half/span)**2 if half<=span else -.124+.163*sin(pi*(half-span)/(.5-span))**2) if fast else (-.052-.035*cos(2*q))
        move('Hips',.008*u*power,bounce*power,0)
        xyz('Spine',.24 if fast else .17 if k=='slope' else .055,.082*cos(q),.027*u)
        xyz('Chest',0,-.20*cos(q),-.035*u);xyz('Head',(-.245 if fast else -.144)+.023*sin(2*q-.94),.079*cos(q-.54),.029*sin(q-.67))
        move('Head',0,.006*sin(2*q-.85),.006*u)
        xyz('Bag',-.136*sin(q-.53),.054*cos(q-.65),-.105*sin(q-.48));xyz('Charm',.04*u,0,.19*sin(q-.8))
        for h,side in [(0,'L'),(.5,'R')]:
            f=(p+h)%1;v=max(0,(f-span)/(1-span))
            z=(length*(span*.5-f) if f<=span else length*span*(-.5+v*v*(3-2*v)))*power
            lift=(.33 if fast else .126)*sin(pi*v)**1.4*power
            if k=='stairs':lift+=.112*sin(pi*v)
            if fast and f>span:lift+=.09*sin(v*pi)
            drop=.836+bounce*power-lift
            bend=acos(min(1,hypot(drop,z)/.836))
            theta=atan2(-z,drop)-bend
            xyz('Thigh'+side,theta,0,-.0105*u*power)
            xyz('Shin'+side,2*bend)
            xyz('Ankle'+side,-theta-2*bend+.38*sin(TAU*v)*sin(pi*v)*power)
            xyz('Toe'+side,-.17*sin(TAU*v)*power)
            sign=1 if h==0 else -1
            xyz('Shoulder'+side,.057*cos(TAU*f-.62)*power,0,sign*(.024+.035*cos(2*q)))
            xyz('Arm'+side,(.78 if fast else .43)*cos(TAU*f-.25)*power,0,sign*(.125+.036*sin(TAU*f)))
            xyz('Hand'+side,.23*sin(TAU*f-.67)*power,0,.092*sin(q-.91))
            xyz('Forearm'+side,-1.12 if fast else -.27+.089*cos(TAU*f))
    if k in ('skate','glide'):
        move('Hips',.012*u,.056+.021*u,0)
        scale('Board',1,1,1);move('Board',0,.147,0)
        xyz('Spine',.28,-.37,.03*u);xyz('Head',-.21,.31,0)
        for sign,side in [(1,'L'),(-1,'R')]:
            xyz('Thigh'+side,-.39-sign*.19+.035*u)
            xyz('Shin'+side,.84-.093*u)
            xyz('Ankle'+side,-.45+sign*.19+.058*u,-.45)
            xyz('Arm'+side,sign*.32,.04,sign*(.38+.1*u))
    if k[-1].isdigit():
        sign=1 if k.startswith('right') else -1
        f=sign*min(1,int(k[4 if sign<0 else 5:])/90)
        xyz('Head',0,f*.52*sin(pi*min(1,p*1.5)));xyz('Chest',0,f*.34*pulse)
        xyz('ThighL' if sign>0 else 'ThighR',-.28*pulse,f*.35*pulse)
        move('Hips',.037*f*pulse,-.032*pulse,0)
    if k in ['sitDown','seated','standUp','read']:
        f={'sitDown':p,'standUp':1-p}.get(k,1)
        move('Hips',0,-.37*f,-.144*f)
        for side in 'LR':
            xyz('Thigh'+side,-1.53*f);xyz('Shin'+side,1.57*f);xyz('Forearm'+side,-1.05*f)
        xyz('Chest',.22*f);xyz('Head',.33*f if k=='read' else -.09*f)
    if k in ['photo','holdCamera','holdBook','page','read','strap','phone']:
        f=min(1,pulse*2) if k=='photo' else 0
        for sign,side in [(1,'L'),(-1,'R')]:
            if k in ['strap','phone'] and sign>0:continue
            if k in ['holdBook','page'] and sign<0 and k!='page':continue
            if k in ('holdBook','page','read') and sign>0:
                xyz('Arm'+side,.19,-.179,.399)
                xyz('Forearm'+side,-1.767+.009*u,.221,-.176)
                xyz('Hand'+side,-.041,.166,-1.01)
            elif k=='strap':
                xyz('ArmR',-.191+.073*pulse,.239,-.088)
                xyz('ForearmR',-2.313+.082*u,0,.41)
            else:
                xyz('Arm'+side,.137-1.324*f,-sign*(.247-.038*f),sign*(.176-.339*f))
                xyz('Forearm'+side,-2.01+.018*u+.207*f,0,-sign*(.326-.143*f))
        move('Prop',0,.344*f,.061*f)
        if k=='page':xyz('Page',0,-1.28*pulse)
        if k=='phone':xyz('Head',.34,-.21)
    if k=='wave':
        lift=min(1,pulse*2.6)
        lift=lift*lift*(3-2*lift)
        xyz('Chest',-.048*lift,.18*lift,.09*lift)
        xyz('Head',-.056-.04*lift,.082*u,.074*lift+.019*sin(3*q-.52)*lift)
        xyz('ArmR',-.51*lift,0,-.12-.86*lift)
        xyz('ForearmR',-.19-.27*lift,0,(-1.95+.21*sin(3*q))*lift)
        xyz('HandR',.036,1.22*lift,(-.18+.38*sin(3*q-.91))*lift)
        move('Chest',0,.008*sin(3*q)*lift,0)
    if k in ('point','door','ask','finish','glasses'):
        xyz('ArmR',(-1.49 if k=='point' else -.95)*pulse,0,-.25*pulse)
        xyz('ForearmR',(-1.94 if k=='glasses' else -.64)*pulse,0,.31*pulse)
        xyz('Head',.13*pulse,-.39*pulse)
        if k=='glasses':
            w=min(1,pulse*1.6)
            xyz('ArmR',-1.32*w,.29*w,.09*w)
            xyz('ForearmR',-2.05*w,0,.32*w)
            xyz('Head',.115*w,-.12*w)
    if k=='listen':xyz('Head',.095*sin(2*q),.08*u,.1)
    if k=='blocked':xyz('Chest',-.05);xyz('ForearmR',-1.05);xyz('ForearmL',-1.13)
    if k=='pet':
        move('Hips',0,-.38*pulse,0);xyz('Spine',.83*pulse)
        for side in 'LR':
            xyz('Thigh'+side,-.98*pulse);xyz('Shin'+side,1.96*pulse);xyz('Ankle'+side,-.98*pulse)
        xyz('ArmR',-.91*pulse,0,-.14*u)
    if k in ['walk','diagonal','reverse','slope','stairs','run']:
        strength=1.42 if k=='run' else 1.
        xyz('HairTail',strength*(.078+.085*sin(2*q-.91)),.08*cos(q-.6),strength*.088*sin(q-.93))
    elif k=='idle':
        xyz('HairTail',.014*sin(q-.74),-.071*sin(q-.98),-.023*sin(q-.34))
    elif k=='wave':
        xyz('HairTail',.027*u,.065*u,-.085*pulse)
    if k in ('stretchUp','tidy','leanWall','rail','vault','five','fiveL','duo','salute'):
        t=min(1,pulse*2.4)
        t=t*t*(3-2*t)
        xyz('HairTail',.046*u,.09*u,-.085*pulse)
        xyz('Bag',-.09*sin(q-.48)*t,.07*t,.04*u)
        if k=='stretchUp':
            xyz('Spine',-.12*t,0,.13*u*t);xyz('Head',-.21*t,.13*u,.13*t)
            for side,sign in [('L',1),('R',-1)]:
                xyz('Arm'+side,-.25*t,0,sign*(.1+2.35*t))
                xyz('Forearm'+side,-.21,0,sign*1.16*t)
                xyz('Hand'+side,0,.92*t,sign*.24*t)
        if k=='tidy':
            xyz('Head',.38*t,-.25*t)
            xyz('ArmL',-.37*t,0,.38*t);xyz('ForearmL',-1.07*t,0,-1.68*t)
            xyz('ArmR',-.48*t,0,.43*t);xyz('ForearmR',-.46*t,0,(1.75+.19*sin(q*3))*t)
        if k=='leanWall':
            xyz('Chest',-.13*t,-.21*t,.09*t);xyz('Head',.1*t,.38*t,-.09*t)
            xyz('ThighR',-.54*t,-.12*t,-.09*t);xyz('ShinR',1.57*t);xyz('AnkleR',-.5*t)
            xyz('ArmR',.12,0,.18*t);xyz('ForearmR',-.68*t,0,1.49*t)
        if k=='rail':
            xyz('Spine',.26*t);xyz('Head',-.24*t,.33*u)
            for side,sign in [('L',1),('R',-1)]:
                xyz('Arm'+side,-.48*t,0,sign*.2);xyz('Forearm'+side,-1.05*t,0,-sign*.17)
                xyz('Hand'+side,.45*t)
        if k=='vault':
            xyz('Spine',.48*t,0,.21*t);xyz('Head',-.29*t);xyz('ArmL',.5*t,0,.22)
            xyz('ArmR',-.78*t,0,-.88*t);xyz('ThighR',-1.72*t,.34*t,-.23*t)
            xyz('ShinR',1.39*t);xyz('ThighL',-.59*t);xyz('ShinL',1.73*t)
        if k in ('five','fiveL'):
            side,sign=('R',-1) if k=='five' else ('L',1)
            meet=sin(pi*p)**8
            xyz('Head',-.04*t,.55*sign*t,.06*sign*t)
            xyz('Arm'+side,-.08*t,0,sign*(.09+1.52*t+.11*meet))
            xyz('Forearm'+side,-.04,0,sign*(1.44*t-.58*meet))
            xyz('Hand'+side,0,sign*1.43*t,sign*.41*t)
        if k=='duo':
            xyz('Head',-.04,.12*t,-.16*t);xyz('Spine',0,.14*t,.11*t)
            xyz('ArmL',-.41*t,0,1.11*t);xyz('ForearmL',-.18*t,0,2.39*t)
            xyz('HandL',0,-1.44*t,-.56*t)
        if k=='salute':
            xyz('Head',.075*t,.07*t,-.08*t)
            xyz('ArmR',-.68*t,0,-1.43*t);xyz('ForearmR',-.54*t,0,-2.16*t)
            xyz('HandR',0,.22*t,-.44*t)
    return a

def catpose(k,p):
    q=TAU*p;u=sin(q);f=sin(p*pi)**2
    a={'Tail':[.14*u,.52*u,0],'Tip':[.23*sin(q-.6),.29*cos(q),.21*u],'Head':[.08*u,.19*u,0]}
    if k in ('pace','leave'):
        for i,n in enumerate(['ForeL','ForeR','HindR','HindL']):
            v=sin(q+i*pi)
            a[n]=[.5*v,0,0];a[n[:-1]+'Paw'+n[-1]]=[-.39*min(v,0),0,0]
    if k=='sit':
        a.update({'Hips@':[0,-.125,0],'Chest':[-.28,0,0],'HindL':[-1.34,0,0],'HindR':[-1.34,0,0],'Tail':[1.34,.7,0]})
    if k=='turn':a['Hips']=[0,.84*f,0]
    if k=='stretch':
        a['Chest']=[.53*f,0,0];a['ForeL']=a['ForeR']=[-1.41*f,0,0]
    if k=='interact':a['Head']=[-.55*f,.18*u,.3*f]
    return a

def tracks(cat=False):
    result={}
    for k in cats if cat else names:
        n=100 if k=='run' else 96 if k=='idle' else 48 if k in ('wave','walk','diagonal','reverse','stairs','slope','glide','skate','listen','photo') else 32
        frames=[(catpose if cat else pose)(k,i/n) for i in range(n+1)]
        x=description(k,cat)
        x['frames']=n
        x['keys']={b:[[round(v,6) for v in f[b]] for f in frames] for b in frames[0]}
        result[k]=x
    return result
