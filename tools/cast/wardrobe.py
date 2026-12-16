"""Clothes and accessories for the South Gate cast. Y up, in metres."""
from math import pi,sin,cos,sqrt
import numpy as np

def tailor(m,a,t,shade,pigment):
    skin,hair,coat,accent,pants,cut,fit,prop,glasses=a['style']
    num=int(a['code'][1:])
    cream='fff4df'
    gold='e3af60'
    ink='212336'
    dark=shade(coat,.55)
    light=shade(coat,1.38)
    vest=fit in ('VEST','OVERALLS','RUNNER')
    smart=fit in ('BLAZER','COAT','CARDIGAN','UNIFORM')
    parka=fit=='HOODIE'
    loose=parka or fit=='VARSITY' or num in (1,4)
    pleat=fit=='SKIRT'
    wide=num in (1,3,4,5) or fit in ('OVERALLS','COAT')
    n=[6,14,24][t]
    trim=[4,8,13][t]
    neck=shade(skin,.9)
    m.skin('Neck',neck,[(1.378,.062,.056,0,-.004),(1.42,.044,.043,0,-.002),
          (1.473,.034,.037,0,.003),(1.516,.042,.042,0,.006)],[8,14,20][t])
    def oval(b,c,pt,rad,p=.55,angle=0):
        m.oval(b,c,pt,rad,trim,[3,4,6][t],p,angle)
    def wire(b,c,*points,r=.003):
        for f,g in zip(points,points[1:]):
            m.rod(b,c,f,g,r,n=[3,4,5][t])
    def shell(b,c,profile,blend=None,p=.86):
        m.skin(b,c,[(y,w,d,0,0) for y,w,d in profile],n,p,blend=blend)
    def edge(b,c,y,w,d,h=.01):
        shell(b,c,[(y-h,w,d),(y+h,w,d)])
    m.marks["legs"]=len(m.v)
    # Articulated, high-rise trousers. The two knee rows blend across a
    # continuous leg, eliminating the old overlapping upper and lower tubes.
    for side,s in [('L',1),('R',-1)]:
        leg='Thigh'+side
        shin='Shin'+side
        foot='Ankle'+side
        x=.091*s
        cloth=skin if pleat else pants
        end=.115 if wide else .159
        rad=.074 if wide else .055
        profile=[(.071,.037,.039,0),(.16,.039,.043,0),(.34,.055,.057,-.01),(.365,.054,.055,-.009),(.366,.053,.054,-.009),
                (.412,.05,.051,-.006),(.471,.046,.051,0),(.5,.049,.054,.002),(.547,.055,.061,.004),
                (.63,.048,.057,0),(.732,.039,.043,0),(.854,.015,.015,0)] if pleat else [
                (end,.04,.05,.002),(end+.005,rad,.016+rad,.002),(end+.042,rad+.004,.019+rad,0),
                (.333,rad-(.005 if num in (0,1) else 0),.015+rad,-.01),(.45,rad-.003,rad+.012,-.005),
                (.5,.072 if wide else .059,.083 if wide else .069,0),(.539,.074 if wide else .063,.081,.003),
                (.73,.082 if wide else .076,.089,.004),(.85,.083,.095,0),(.92,.081,.098,0),(.974,.06,.071,0)]
        if fit=='COAT':profile=profile[:-3]+[(.8,.067,.077,0),(.866,.053,.045,0),(.918,.021,.018,0)]
        m.skin(leg,cloth,[(y,w,d,x,z) for y,w,d,z in profile],n,.92,blend=(shin,.554,.453))
        v=m.v[-1]
        y=v[:,1]
        v[:,8:11]*=(.95+.105*np.cos((y-.5)*8)-.058*np.cos((y-.5)*62)+.037*s*v[:,3])[:,None]
        sock=shade(pants,.56) if pleat else cream
        socktop=.365 if pleat else .174
        if pleat:v[y<=.365,8:11]=pigment(sock)
        else:m.skin(shin,sock,[(.05,.039,.042,x,0),(socktop,.043,.046,x,0)],trim)
        if t:
            hem=socktop if pleat else end+.025
            rr=.058 if pleat else rad+.006
            m.skin(shin,shade(sock,1.3) if pleat else shade(pants,1.26),[(hem+d,rr,rr+(.003 if pleat else .015),x,-.009 if pleat else .001) for d in [-.015,.015]],n,.93)
        m.marks["foot"+side]=len(m.v)
        shoe=shade(pants,.45) if pleat or num==5 else ('e4dbca' if num in (0,3) else '30313c')
        sole=ink if pleat or num==5 else 'fff4de'
        m.skin(foot,sole,[(.002,.048,.125,x,.052),(.006,.058,.136,x,.052),(.025,.059,.137,x,.052),(.03,.057,.134,x,.052)],n,.64)
        m.skin(foot,shoe,[(.028,.057,.134,x,.052),(.051,.056,.132,x,.052),(.065,.055,.116,x,.038),
                         (.093,.05,.082,x,.006),(.114,.048,.063,x,-.003),(.117,.036,.052,x,-.003)],n,.75)
        if t:
            for k in range(1 if pleat or num==5 else 3):
                y=.085-.006*k
                z=.112+.015*k
                wire(foot,gold if pleat else cream,(x-.033,y-.008,z-.018),(x,y,z),(x+.033,y-.008,z-.018),r=.003)
            oval(foot,shade(accent,.86),(x+s*.054,.058,.035),(.004,.014,.053),.7)
        m.marks["sole"+side]=len(m.v)
    if pleat:
        # Fan-shaped pleats, with each half following the nearer thigh.
        sections=[(.57,.237,.196),(.584,.235,.193),(.621,.227,.188),(.785,.20,.164),(.898,.182,.138),(.976,.151,.11),(1.052,.136,.102)]
        m.skin('Hips',pants,[(y,w,d,0,0) for y,w,d in sections],[24,48,72][t])
        v=m.v[-1]
        wave=np.cos(v[:,6]*24*pi)
        v[:,[0,2]]*=1+(.069*wave*(1-v[:,7]))[:,None]
        v[:,8:11]*=(.91+.28*wave)[:,None]
        v[v[:,1]<.59,8:11]=pigment(shade(accent,.83))
        u=np.clip(v[:,0]*7+.5,0,1)
        amount=np.clip((.962-v[:,1])*3.29,0,1)
        v[:,12]=m.bones.index('ThighL')
        v[:,13]=m.bones.index('ThighR')
        v[:,15]=1-amount
        v[:,16]=u*amount
        v[:,17]=(1-u)*amount
    elif fit!='COAT':
        shell('Hips',pants,[(.832,.039,.062),(.878,.143,.084),(.927,.17,.102),(1.04,.144,.105),(1.061,.141,.107)])
        m.v[-1][:,8:11]*=.89
        edge('Hips',shade(pants,.58),1.031,.153,.11,.018)
        if t:oval('Hips',gold,(0,1.03,.114),(.022,.012,.004))
    m.marks["top"]=len(m.v)
    # The front panels and knit borders follow the same elliptical sections
    # as the main piece. This also keeps their weights identical in motion.
    root='Chest'
    hem=.813 if fit=='COAT' else .936 if smart and not loose else 1.044 if num in (1,2) else .995
    wa=.147 if not loose else .174
    wi=.17 if not loose else .188
    low=wa+.018 if hem>=.99 else .201
    front=[(hem,low,.13 if hem<.98 else .117),(hem+.028,low+.003,.132 if hem<.98 else .12),
           (1.087,wa,.11 if not loose else .12),(1.157,wa+.005,.106 if not loose else .118),
           (1.24,wi-.003,.123),(1.293,wi,.126),(1.354,.189,.104),
           (1.39,.178,.089),(1.413,.117,.082),(1.44,.055,.055)]
    blend=('Hips',1.25,.95)
    shell(root,coat,front,blend)
    v=m.v[-1]
    v[:,8:11]*=(.99-.20*np.exp(-((v[:,1]-1.104)/.062)**2)-.16*(v[:,1]>1.36))[:,None]
    def panel(c,profile,off=.004):
        grid=[]
        for y,l,r in profile:
            k=next((i for i in range(1,len(front)) if front[i][0]>=y),len(front)-1)
            lo,hi=front[k-1],front[k]
            u=(y-lo[0])/(hi[0]-lo[0])
            w,d=[a+u*(b-a) for a,b in zip(lo[1:],hi[1:])]
            def pt(x):return [x,y,d*max(.001,1-(abs(x)/w)**(2/.86))**.43+off]
            grid.append([pt(l+(r-l)*f) for f in ([0,.25,.5,.75,1] if t else [0,.5,1])])
        m.panel(root,c,grid,blend=blend)
    def bib(c,shape,off):panel(c,[(y,-w,w) for y,w in shape],off)
    def trimline(c,shape,r,off):panel(c,[(y,x-r,x+r) for y,x in shape],off)
    if parka:
        oval(root,shade(coat,.73),(0,1.365,-.091),(.214,.094,.126),.85)
        for s in (-1,1):
            oval(root,light,(.079*s,1.405,.04),(.086,.05,.078),.79,s*.36)
        bib(shade(accent,1.29),[(1.365,.002),(1.416,.057),(1.44,.045)],.01)
        if t:
            bib(light,[(1.038,.121),(1.103,.126),(1.168,.071)],.006)
            for s in [-1,1]:
                wire(root,cream,(s*.051,1.399,.109),(s*.039,1.315,.14),(s*.044,1.206+.02*s,.146))
                oval(root,gold,(s*.044,1.206+.02*s,.146),(.005,.013,.005))
    else:
        tall=fit=='COAT' or num==1
        top='35404c' if tall else cream
        if tall:
            shell('Neck',top,[(1.393,.081,.065),(1.452,.051,.054),(1.47,.047,.05)])
        shape=[(1.169,.003),(1.24,.04),(1.293,.059),(1.35,.072),(1.39,.076),(1.414,.072),(1.44,.05)]
        if a.get('atelier'):shape[-2:]=[(1.414,.062),(1.44,.042)]
        if loose or fit=='COAT':shape=[(hem,.053),(hem+.029,.05),(1.09,.039),(1.157,.033)]+shape[1:]
        if fit=='UNIFORM':shape=shape[2:]
        bib(top,shape,.013 if a.get('atelier') else (.011 if loose else .006))
        for s in (-1,1):
            def lapel(c,profile):panel(c,[(y,l*s,r*s) for y,l,r in profile],.011)
            if not tall and not loose and fit!='UNIFORM':
                lapel('fffdf0',[(1.339,.068,.07),(1.394,.009,.087),(1.434,.041,.062)])
            if smart and not loose and fit!='UNIFORM':
                lapel(light,[(1.15,.028,.033),(1.246,.04,.083),(1.306,.06,.129),
                             (1.32,.064,.101),(1.357,.067,.123),(1.421,.052,.087)])
            if t:
                trimline(accent if not loose else light,[(y,x*s) for y,x in shape],.004,.016 if a.get('atelier') else .012)
                if not loose and not tall and fit!='UNIFORM':
                    wire(root,shade(accent,.87),(0,1.391,.107),(.015*s,1.356,.125),(.041*s,1.313,.137),r=.009)
            if fit=='OVERALLS':
                trimline(pants,[(1.19,s*.078),(1.295,s*.097),(1.363,s*.11),(1.41,s*.098)],.018,.014)
        if fit=='UNIFORM':bib('2a3c50',[(1.293,.004),(1.35,.021),(1.405,.014),(1.435,.029)],.021)
        elif not loose and not tall:oval('Charm',accent,(0,1.378,.108),(.015,.019,.017))
        if t and smart and not loose:
            for y in (1.103,1.173):
                oval(root,gold,(0,y,.116),(.008,.008,.005))
        if fit=='OVERALLS':bib(pants,[(.999,.145),(1.083,.13),(1.156,.112),(1.24,.107)],.018)
    if t and (loose or vest):
        for c,w,h in [(shade(coat,.73),low+.006,.022),(cream if loose else accent,low+.007,.004)]:
            shell(root,c,[(hem+.024+d,w,.124+(.002 if h<.01 else 0)) for d in [-h,h]],blend)
    if t and num in (0,2,4,6):
        # Small leaf brooch and a pair of stitched chevrons on the upper arm.
        for dx in (-1,1):
            oval(root,cream if num!=2 else gold,(.107+dx*.008,1.308,.11),(.006,.014,.004),.81,dx*-.59)
        oval(root,gold,(.107,1.296,.11),(.005,.005,.004))
    if t and (smart or vest) and not loose:
        for s in (-1,1):
            panel(dark,[(1.071,s*.083,s*.128),(1.08,s*.083,s*.13)],.012)
    if a['role']=='duty' or fit=='UNIFORM':
        oval(root,gold,(-.112,1.319,.111),(.03,.017,.005))
        oval(root,cream,(-.112,1.319,.117),(.024,.011,.004))
    for side,s in [('L',1),('R',-1)]:
        arm='Arm'+side
        lower='Forearm'+side
        hand='Hand'+side
        c=cream if vest or fit=='VARSITY' or num==4 else coat
        rolled=vest or fit=='CARDIGAN' or num==2
        k=1.18 if loose or rolled else 1
        y0=1.057 if rolled else .889
        x=s*.215
        sleeve=[(y0,.038,.044,.214,.018 if not rolled else 0),(y0+.033,.048*k,.048*k,.214,.013 if not rolled else 0),
                (1.1,.048*k,.055*k,.214,0),(1.142,.047*k,.052*k,.207,0),
                (1.261,.051*k,.06*k,.19,0),(1.35,.057*k,.073*k,.171,0),
                (1.378,.051*k,.065*k,.159,0),(1.395,.04,.056,.145,0),
                (1.409,.021,.032,.125,0)]
        m.skin(arm,c,[(y,w,d,s*u,z) for y,w,d,u,z in sleeve],trim,.9,blend=(lower,1.16,1.055))
        cuff=shade(c,.85) if not loose else dark
        m.skin(lower,cuff,[(y0+d,.046*k,.049*k,x,.021 if not rolled else .002) for d in [-.019,.025]],trim,.84)
        if t and loose:
            m.skin(lower,accent,[(y0+d,.047*k,.05*k,x,.021) for d in [-.004,.005]],trim,.84)
        wrist=[(.834,.024,.026,x,.03),(.878,.026,.026,x,.024)]
        extension=[(1.01,.037,.041,x,.009),(1.071,.039,.04,x,0)] if rolled else [(.91,.028,.029,x,.02)]
        m.skin(lower,skin,wrist+extension,trim)
        if t and rolled and s==1:
            oval(lower,shade(accent,.52),(x,.91,.021),(.032,.012,.034))
            oval(lower,gold,(x+.032,.91,.021),(.005,.019,.018))
        m.skin(hand,skin,[(.755,.011,.026,x-.004*s,.035),(.788,.022,.039,x,.036),
                (.825,.025,.041,x,.034),(.857,.022,.028,x,.028),(.881,.021,.024,x,.026)],trim,.82)
        oval(hand,skin,(x-.013*s,.808,.07),(.014,.036,.013),.85,-s*.21)
        if t:
            for i in range(4):
                length=[.028,.036,.04,.037][i]
                oval(hand,skin,(x-.008*s,.778-length*.6,.009+.018*i),(.013,length,.0105),.83,-s*.16)
        else:oval(hand,skin,(x-.006*s,.766,.036),(.017,.042,.035),.8)
        if t and num in (0,2,4,6):
            for d in (0,.019):
                m.skin(arm,coat if vest or num==4 else accent,[(1.181+v+d,.054*k,.061*k,s*(.202-d*.1),0) for v in (-.004,.004)],trim,.9)
    if a['kind']=='player':
        oval('Device',ink,(-.215,.817,.073),(.039,.074,.009))
        oval('Device','8bc5bf',(-.215,.817,.083),(.035,.067,.003))
    if a['kind']=='player' or a['role']=='skater':
        oval('Board','326a68',(0,-.048,0),(.145,.029,.46),.5)
        for s in [-1,1]:
            m.rod('Board',ink,(-.141,-.087,.316*s),(.141,-.087,.316*s),.033,n=6)
            for x in [-.125,.125]:oval('Board','df884c',(x,-.086,.316*s),(.025,.058,.058))
    m.marks["gear"]=len(m.v)
    if prop in ('SATCHEL','TOTE'):
        leather=shade(accent,.51)
        for s in [-1,1]:
            path=[(-.125,1.421,.05),(-.091,1.375,.096),(-.037,1.29,.14),(.037,1.186,.126),(.105,1.09,.116),(.158,1.01,.109),(.175,.978,.134)]
            if a.get('atelier'):
                path=[(-.125,1.421,.05),(-.091,1.375,.119),(-.037,1.29,.158),(-.001,1.239,.157),(.037,1.186,.149),(.105,1.09,.143),(.158,1.01,.14),(.175,.978,.149)]
            m.panel('Chest',leather,[[(x+dx,y,z*s) for dx in (-.014,.014)] for x,y,z in path],(0,0,s))
            if t:m.panel('Chest',shade(accent,.89),[[(x+dx,y,(z+.002)*s) for dx in (.008,.011)] for x,y,z in path],(0,0,s))
        wire(root,leather,(-.125,1.424,.059),(-.125,1.424,-.059),r=.012)
        wire('Bag',leather,(.17,.975,.136),(.184,.97,-.137),r=.014)
        size=.119 if prop=='TOTE' else .082
        oval('Bag',leather,(.166,.954,.13),(.109,size+.005,.045),.36,-.09)
        oval('Bag',accent,(.166,.956,.14),(.104,size,.041),.34,-.09)
        oval('Bag',shade(accent,1.18),(.17,.978,.177),(.104,.05,.013),.47,-.09)
        oval('Bag',gold,(.167,.945,.193),(.015,.015,.006))
        if t:
            wire('Bag',cream,(.081,.946,.192),(.257,.93,.192),r=.0014)
            oval('Bag',leather,(.167,.945,.2),(.007,.006,.004))
    if prop=='CAMERA':
        for s in [-1,1]:
            wire(root,'603836',(s*.104,1.417,.052),(s*.096,1.316,.144),(s*.08,1.225,.183),r=.006)
        oval('Prop',ink,(0,1.21,.171),(.097,.064,.04),.39)
        oval('Prop','d0bea4',(0,1.255,.175),(.097,.018,.042),.44)
        for c,z,d in [('c19368',.21,.047),('282636',.225,.043),('285670',.27,.037),('132137',.28,.026)]:
            m.rod('Prop',c,(0,1.21,z),(0,1.21,z+.018),d,n=[8,12,18][t])
        oval('Prop',cream,(-.011,1.223,.301),(.006,.006,.002))
    if prop in ('BOOK','NOTES','TABLET','LAPTOP','PORTFOLIO','PHONE'):
        wide=prop in ('LAPTOP','PORTFOLIO')
        w,h=(.116,.145) if wide else (.085,.115) if prop!='PHONE' else (.041,.072)
        cover='914635' if num==5 else accent
        for b,c,z,r in [('Prop',shade(cover,.66),.147,.009),('Prop',cream,.16,.013),('Page',cover,.179,.006)]:
            oval(b,c,(w+.012,1.199,z),(w,h,r),.28,.074)
        wire('Page',shade(cover,.5),(.025,1.201-h,.187),(.009,1.199+h,.187),r=.004)
        if t:
            oval('Page',gold,(w+.009,1.229,.188),(.022,.022,.002),.95)
            wire('Page',cream,(w-.032,1.186,.187),(w+.055,1.192,.187))
    if prop=='BACKPACK' or a['role']=='sport':
        for s in [-1,1]:
            m.panel(root,'325453',[[(s*(x+dx),y,z) for dx in (-.016,.016)] for x,y,z in [(.153,1.095,-.094),(.154,1.153,.093),(.137,1.244,.116),(.124,1.34,.103),(.132,1.42,.065),(.13,1.418,-.112)]])
            oval(root,'ab9256',(s*.137,1.245,.1),(.017,.015,.008))
        oval(root,'295353',(0,1.225,-.156),(.153,.195,.089),.54)
        oval(root,'477f76',(0,1.168,-.239),(.129,.081,.028),.57)
        wire(root,gold,(-.107,1.203,-.266),(.107,1.203,-.266))
    if prop=='HEADPHONES':
        for s in [-1,1]:oval('Head',ink,(.109*s,1.561,0),(.024,.038,.036),.75)
        oval(root,accent,(0,1.396,-.07),(.103,.043,.059))
    if prop in ('RADIO','KEYS','COFFEE','BOTTLE','TAKEOUT','WATCH'):
        oval('Chest',ink,(-.137,1.098,.082),(.033,.055,.027))
        oval('Chest',accent,(-.137,1.12,.109),(.022,.011,.004))
