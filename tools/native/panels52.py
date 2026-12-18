"""Exterior panel schedule in metres, read from the public side.

A frame line is not evidence of a swinging leaf. Record the narrow side
windows and moving lights separately. Sliding tracks and handing are visual
estimates. A glazed bank does not add or remove a gameplay destination.
"""
from dataclasses import dataclass

SILVER='ced0ca'
CAP='dedfd8'
SEAL='31383a'
EDGE='666f72'
STEEL='adb7b9'
FILM='9aa9a9'
DARK='414747'
GLASS='617986'

@dataclass(frozen=True)
class Bank:
    pattern: str
    widths: tuple
    refs: tuple
    # F full-height fixed light, L/R pull on the indicated side, S track.
    def spans(self,w,offset=0):
        assert len(self.pattern)==len(self.widths)
        x=offset-w/2
        for role,q in zip(self.pattern,self.widths):
            size=w*q/sum(self.widths)
            yield role,x,size
            x+=size

BANKS={
    # These two fallback counts come from the existing game. They are
    # deliberately unreferenced and do not certify the real door count.
    'pair': Bank('RL',(1.,1.),()),
    'twoPairs': Bank('RLRL',(1.,1.,1.,1.),()),
    'west': Bank('FFSSRL',(1.40,.96,.96,1.,1.14,1.19),(4123,4127,4128)),
    'lake': Bank('FFSSFFRL',(1.,1.,.93,.93,1.,1.,1.07,1.07),(4042,4043,4048)),
    # Two pairs with an unbroken pane between them, one sidelight at each end.
    'academic': Bank('FRLFRLF',(.94,1.,1.,1.21,1.,1.,.94),(5028,5029,5031)),
    'pool': Bank('FRL',(1.51,1.,1.),(5034,5039,5040,5043)),
    # 4979 and 5019 show the two end pulls, four central sliding frames
    # and fixed panels. The old nine-panel IBTrim asset describes the
    # structural backing, not a row of nine identical entrance doors.
    'ibS': Bank('FRFSSSSFLF',(.95,1.,1.04,.88,.88,.88,.88,1.04,1.,.95),(4977,4979,4981)),
    'ibN': Bank('FRFSSSSFLF',(.95,1.,1.04,.88,.88,.88,.88,1.04,1.,.95),(5019,5020,5021)),
    'passage': Bank('RL',(1.,1.),(4993,5003,5004,5005,5006)),
    'dorm': Bank('RL',(1.,1.),(3818,3826,3903,3956)),
    'red': Bank('RL',(1.,1.),(3862,3864,3874,3875)),
    'court': Bank('FRLRLF',(1.18,1.,1.,1.,1.,1.18),(3717,3720)),
    'gym': Bank('FRLF',(.96,.94,.94,.96),(3705,3707)),
    'corner': Bank('FRLF',(1.01,1.,1.,1.01),(3772,3774)),
    'eastAB': Bank('RLFRL',(1.,1.,.829,1.,1.),(4959,4960,4962)),
    'island': Bank('RL',(1.,1.),(4959,4962)),
    'southAB': Bank('RLRL',(1.,1.,1.,1.),(4963,4965)),
    'foyer': Bank('RLRL',(1.,1.,1.,1.),(4025,4026)),
    'staff': Bank('RL',(1.,1.),(4013,4014)),
}

# Width, sill level, height to rail, head, setback and transverse offset.
# The same survey defines the glass in the facade and the independent metalwork.
FRONTS={
    'west':(6.031,.074,2.774,3.48,.608,0.),
    'lake':(6.859,.58,3.121,3.617,.481,0.),
    'academic':(6.98,.525,3.143,3.978,.381,-.785),
    'pool':(3.209,.528,3.115,3.907,.913,0.),
}

def front(add,key):
    glass(add,key,*FRONTS[key],hardware=False)

def joinery(add,key):
    width,base,h,top,d,offset=FRONTS[key]
    fittings(add,key,width,base,h,d,offset)
    for i,(role,x,w) in enumerate(BANKS[key].spans(width,offset)):
        u=x+w/2
        if key=='academic' and i in (3,6):
            for radius,depth,col in ((.15,.058,SILVER),(.135,.07,SEAL)):
                add.line(col,(u,base+1.334,d+depth),(u,base+1.334,d+depth+.008),radius,24)
        if key in ('lake','west'):
            for j in range(5):
                add(u+(j-2)*.115,base+.99,d+(.087 if role=='S' else .051),.056,.019,.011,CAP)
        if role in 'LR':
            side=x+w-.126 if role=='L' else x+.126
            for y in (base+.304,h-.32):
                add.line(STEEL,(side,y,d+.118),(side,y,d+.142),.019,10)

def metadata():
    return {k:dict(panels=b.pattern,manual=b.pattern.count('R')+b.pattern.count('L'),
                   track=b.pattern.count('S'),fixed=b.pattern.count('F'),photos=b.refs)
            for k,b in BANKS.items()}

def glass(add,key,width,base,h,top,depth,centre=0.,hardware=True):
    """A single recessed bank. Depth is outward from the wall datum."""
    panes=list(BANKS[key].spans(width,centre))
    add(centre,(top+base)/2,depth-.091,width+.045,top-base,.073,SEAL)
    add(centre,base+.008,depth+.033,width+.054,.037,.248,STEEL)
    add(centre,base+.032,depth+.148,width,.012,.033,EDGE)
    for k,(role,x,w) in enumerate(panes):
        u=x+.5*w
        fixed=role=='F'
        upper=top if fixed else h
        active=role=='S'
        d=depth+(.039 if active else 0.)
        add(u,(base+upper)/2,d,w-.012,upper-base-.007,.042,GLASS if fixed else '526c7c')
        add(x,(base+top)/2,depth+.017,.062,top-base,.136,SEAL)
        add(x,(base+top)/2,depth+.094,.041,top-base,.035,STEEL)
        if not fixed:
            for side in (-1,1):
                p=u+side*(w/2-.044)
                add(p,(base+h)/2,d+.069,.074,h-base-.018,.072,CAP)
                add(p-side*.039,(base+h)/2,d+.099,.013,h-base-.018,.025,SEAL)
            add(u,h-.054,d+.071,w-.021,.087,.079,CAP)
            add(u,base+.106,d+.061,w-.037,.178,.104,SILVER)
            add(u,base+.204,d+.089,w-.093,.022,.036,EDGE)
            if top-h>.119:
                add(u,(top+h)/2,depth,w-.041,top-h-.017,.042,GLASS)
                add(u,h+.042,d+.055,w,.095,.131,CAP)
        else:
            add(u,base+.059,d+.058,w,.065,.062,EDGE)
            if key in ('academic','west','lake'):
                add(u,h+.051,d+.033,w,.069,.088,EDGE)
        # A continuous frosted stripe is visible across both operating
        # and fixed panels. It must stop short of the vertical gaskets.
        gap=.085 if fixed else .202
        add(u,base+1.137,d+.038,w-gap,.123,.018,FILM)
        add(u,base+1.096,d+.048,(w-gap)*.46,.012,.01,'626f78')
        if key in ('west','lake','ibS','ibN'):
            for p in (-1,0,1):
                add(u+p*.082,base+1.158,d+.049,.053,.024,.012,'2d4350')
        if k==len(panes)-1:
            add(x+w,(base+top)/2,depth+.031,.108,top-base,.167,SEAL)
            add(x+w,(base+top)/2,depth+.129,.093,top-base,.038,CAP)
    add(centre,top,depth+.059,width+.099,.093,.141,CAP)
    if hardware:fittings(add,key,width,base,h,depth,centre)

def fittings(add,key,width,base,h,depth,centre=0.):
    panes=list(BANKS[key].spans(width,centre))
    slide=[(x,w) for role,x,w in panes if role=='S']
    if slide:
        left=slide[0][0]
        width_s=sum(w for x,w in slide)
        m=left+width_s/2
        add(m,h+.041,depth+.139,width_s+.046,.147,.159,SILVER)
        add(m,h-.049,depth+.137,width_s,.022,.123,SEAL)
        add(m,h+.03,depth+.237,.26,.066,.075,SEAL)
        add(m+.059,h+.031,depth+.279,.027,.011,.01,'73ae8c')
        add(m,base+.034,depth+.081,width_s,.014,.049,SEAL)
    for i,(role,x,w) in enumerate(panes):
        if role not in 'LR':continue
        direction=1 if role=='R' else -1
        side=x+w*.5-direction*(w*.5-.056)
        u=x+w*.5+direction*(w*.5-.139)
        for y in (base+.308,h-.323):
            add(side,y,depth+.119,.037,.171,.048,EDGE)
        add(x+w*.5,h-.14,depth+.122,.362,.083,.084,EDGE)
        add(x+w*.5,h-.137,depth+.17,.315,.057,.012,SILVER)
        # Long pulls occur only on the manual doors. Use two stand-offs
        # and a dark inner strip, without a second handle over the glass.
        lo,hi=(.315,2.181) if key in ('west','lake','pool','ibS','ibN','passage') else (.634,1.514)
        for y in (lo+.131,hi-.131):
            add(u,base+y,depth+.163,.054,.044,.136,STEEL)
        add(u,base+(lo+hi)/2,depth+.224,.046,hi-lo,.057,'eef0ea')
        add(u+.021,base+(lo+hi)/2,depth+.251,.012,hi-lo,.012,EDGE)
        if key in ('pool','red','dorm','passage','corner','gym','staff'):
            add(u-direction*.207,base+1.432,depth+.048,.15,.174,.02,'e5e2d4')
            add(u-direction*.207,base+1.415,depth+.066,.103,.072,.02,'36557a')
