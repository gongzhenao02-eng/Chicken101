"""Two player-view matches. +X east, -Z north, all offsets in metres.

The mini-map gives the observer, not the object position. The asset groups
are on the photographed side of the path. Dimensions come from paving,
bench legs and nearby storey heights, not a measured architectural survey.
"""
import math
from survey_parts52 import box, tile, quad, tone, Plane

# The last bench faces the sculpture. Keep the clear circulation strip at Z=-96.
STONES=(6.24,-102.37)
SEAT=(10.53,-93.77)
SIGN=(10.04,-97.94)
BASIN=(-281.66,-72.25)
# A 48 cm paving module. The clear path around the short edge connects
# the west lane with the bridge walk. The north pool starts at X=-274.
W,D=10.08,5.28
CHAIRS=[(-1.9,-93.72,.32),(-4.16,-93.74,-.27),(-7.4,-93.81,.28),(-9.3,-93.76,-.22)]
REEDS=[(-265.44,-78.46),(-261.89,-78.31),(-235.92,-81.29)]

def surfaces(lawn,street,uv):
    def rect(x,z,a,c,g=0):
        lawn.rectangle((uv(x,z),uv(a,c)),g)
        street.rectangle((uv(x,z),uv(a,c)),0)
    rect(-25.3,-114.4,26.22,-97.75,255)
    rect(-25.3,-97.67,27.21,-89.77)
    rect(-9.2,-89.75,38.48,-85.18,255)
    rect(23.55,-90.14,25.32,-85.21)
    rect(25.42,-91.75,39.23,-88.88)
    rect(26.48,-89.3,32.356,-86.699,255)
    rect(35.49,-97.73,38.91,-89.66,255)
    rect(32.16,-97.71,36.11,-83.12)
    rect(25.42,-88.86,26.49,-85.24)
    rect(26.48,-86.62,32.15,-84.1,255)
    rect(-303.8,-83.41,-275.24,-53.11)
    rect(-288.3,-74.65,-287.,-66.2)
    rect(-311.9,-56.2,-298.,-52.3,255)
    rect(-285.6,-56.2,-274.56,-52.3,255)
    rect(-302.78,-82.45,-297.96,-71.54,255)
    rect(-305.89,-69.04,-299.16,-65.03,255)
    rect(-294.33,-81.612,-288.64,-76.45,255)
    rect(11.99,-90.41,15.4,-85.29)
    rect(-286.5,-79.85,-275.1,-61.55)
    rect(127.97,-178.77,131.67,-171.97)
    rect(228.07,-153.81,231.4,-146.15)
    rect(-163.05,-56.83,-153.1,-51.6)
    rect(-172.11,-27.88,-152.5,-24.15)

def walkgrid(mask,x,z):
    # Radius erosion in metres, as used by the stand mask in both clients.
    def solid(cx,cz,rx,rz):
        mask[((abs(x-cx)-rx).clip(0)**2+(abs(z-cz)-rz).clip(0)**2)<.79**2]=0
    solid(*BASIN,W*.5+.32,D*.5+.31)
    solid(*SEAT,1.94,.38)
    solid(*SIGN,.144,.128)
    solid(.92,-87.85,.19,.19)
    solid(-164.755,-23.894,6.183,.04)
    # Pier and the dry stone approach. The adjacent water stays closed.
    mask[(abs(x+157.58)<.44)&(z>-56.28)&(z<-53.09)]=1
    solid(-155.78,-54.096,.353,.705)
    for u in (-.855,.855):solid(-156.634+u,-25.999,.035,.668)
    # Use the clear strip between the rails. The coarse stand grid
    # otherwise rounds the two eroded side bands into the same cell.
    mask[(abs(x+156.634)<.23)&(z>-26.69)&(z<-23.31)]=1
    for cx,cz,_ in CHAIRS:solid(cx,cz,.442,.455)
    for u in (-3.031,-8.377):solid(u,-93.683,.352,.337)
    for cx,cz,rx,rz in [(6.1,-102.42,3.72,1.19),(6.5,-101.95,2.08,1.727),
                        (1.83,-103.1,.52,.44),(10.06,-102.99,.532,.334)]:
        solid(cx,cz,rx,rz)
    # Set the signage, the IB column line and the two planted returns
    # back from the walking line. No new teleport or interior destination.
    solid(231.36,-149.79,.36,.11)
    for i in range(3):solid(-57.64,121.41+i*10.444,.89,3.95)
    for j in range(7):solid(-61.9,118.36+4.94*j,.263,.263)
    solid(-63.95,122.24,.84,1.22)
    for cx,cz,rx,rz in [(9.977,-87.56,1.906,1.15),(19.534,-87.56,3.51,1.15),
                        (226.77,-151.83,1.17,1.29),(233.68,-151.82,1.26,1.23)]:
        solid(cx,cz,rx,rz)

def atlas(draw,pt):
    # Put the two landmarks on the same north-up map the player sees.
    x,z=BASIN
    draw.rectangle([pt(x-W/2,z-D/2),pt(x+W/2,z+D/2)],fill='#5c938e',outline='#aa9a75',width=2)
    for j in range(-3,4):draw.line([pt(x+j-1,z+1.8),pt(x+j+1,z-1.8)],'#cee2d2',1)
    x,z=STONES
    for u,v,r in ((-3,0,.94),(-1,-.38,1.39),(1.32,.3,1.11),(2.97,-.25,.86)):
        draw.ellipse([pt(x+u-r,z+v-r),pt(x+u+r,z+v+r)],fill='#fefbf2',outline='#799784')
    draw.line([pt(SEAT[0]-1.84,SEAT[1]),pt(SEAT[0]+1.84,SEAT[1])],'#9d7557',2)

def bench(s,x,z):
    # 3973. Long slats follow the length of the bench. Three folded
    # stainless shoes leave a shadow gap below both ends of the top.
    for u in (-1.62,0,1.62):
        box(s,'747773',x+u,.235,z,.088,.388,.691)
        box(s,'bcc2bc',x+u,.234,z+.342,.056,.366,.024)
        box(s,'c7c6bd',x+u,.054,z,.157,.032,.843)
        box(s,'454643',x+u,.391,z,.192,.045,.69)
        for v in (-.39,.39):s.disk('61625e',x+u,.079,z+v,.023,.017,n=8)
    for k in range(9):
        v=z+(k-4)*.093
        col=('965736','a36440','945237','83492d')[k%4]
        box(s,col,x,.458,v,3.967,.104,.078)
        box(s,'b57950',x,.507,v+.035,3.967,.007,.009)
        for u in (-1.62,0,1.62):s.disk('694c38',x+u,.511,v,.007,.003,n=6)
    for v in (-.263,.263):box(s,'423f3b',x,.372,z+v,3.86,.067,.046)

def chair(s,x,z,ang,i):
    # Blue slatted lawn chairs in 3969. None crosses the pedestrian lane.
    a=Plane(s,x,z,math.sin(ang),math.cos(ang))
    c=('3884a7','2076a0','4886ae','207490')[i]
    for k in range(6):
        v=k*.099-.288
        a(0,.338+v*.188,v,.592,.054,.085,c)
    for q in (-1,1):
        a(q*.321,.492,.049,.128,.047,.749,c)
        for u in (-.21,.221):
            a(q*.287,.243,u,.068,.465,.072,c)
        a.line('235073',(q*.252,.398,.284),(q*.252,.074,-.44),.042,5)
    b=Plane(s,x,z,math.sin(ang),math.cos(ang))
    for k in range(-3,4):
        t=.863-.013*k*k
        lo,hi=.279,t
        z0=-.251
        for d in (-.018,.018):
            quad(s,c,[b.p(k*.085+v,y,z0-(y-lo)*.384+d) for v,y in
                    ((-.037,lo),(.037,lo),(.037,hi),(-.037,hi))],1.,True)
    a(0,.712,-.44,.674,.062,.059,'246681')

def lawn(S,put,flat):
    # Reuse a single sculpture. Its former anchor was behind the observer,
    # between the residence and the east end of the graduate building.
    flat['fwCloud'][:]=[[STONES[0],.012,STONES[1],1.177,0.]]
    flat['fwNote'][:]=[[SIGN[0],.034,SIGN[1],1.09,-.158]]
    flat['fwSeatEdge'][:]=[r for r in flat['fwSeatEdge'] if not (abs(r[0]-28)<.11 and -86<r[2]<-85)]
    for r in flat['fw43SeatPlinth']:
        if abs(r[0]-28)<.11 and -86<r[2]<-85:r[0],r[2]=SEAT[0],SEAT[1]+.48
    flat['fwCloudWalk'][:]=[[SEAT[0]+(i-1.5)*3,.009,SEAT[1],1.,0.] for i in range(4)]
    s=S()
    bench(s,*SEAT)
    for k,(x,z,a) in enumerate(CHAIRS):chair(s,x,z,a,k)
    # 3969, light open-frame tables and two groups of Adirondack chairs.
    for x in (-3.031,-8.377):
        z=-93.683
        for i in range(6):
            box(s,'e3e4da',x,.461,z+(i-2.5)*.102,.681,.041,.094)
        for q in (-1,1):
            for v in (-1,1):box(s,'cdcec6',x+q*.294,.228,z+v*.266,.033,.445,.033)
            for h in (.091,.413):
                box(s,'d9d8d1',x+q*.294,h,z,.032,.034,.55)
                box(s,'d1d3ce',x,h,z+.266*q,.596,.034,.031)
    for x in (1.88,6.563,9.722):
        box(s,'737770',x,.09,-98.23,.214,.158,.19)
        box(s,'a1aaa7',x,.181,-98.265,.237,.045,.236)
        box(s,'e5d8b2',x,.187,-98.313,.186,.045,.138)
    # Keep the linear drain flush with the pavers. Contact shadows are
    # baked from the relocated coordinates in ground41.
    for j in range(27):
        x=14.712-j*1.21
        box(s,'757973',x,.021,-97.45,1.209,.036,.087)
        box(s,'3b4542',x,.041,-97.45,1.18,.009,.037)
    # Paver-edge kerbs and a separate planted island. Do not stamp a
    # rectangular patch of grass through the path to the paired doors.
    for l,r in [(-.012,11.849),(15.645,23.37),(26.335,32.15)]:
        box(s,'aaa99c',(r+l)/2,.072,-89.454,r-l,.131,.096)
        box(s,'656b62',(r+l)/2,.035,-89.544,r-l,.042,.037)
        for i in range(round((r-l)/1.29)):
            box(s,'8b877b',l+.518+i*1.29,.138,-89.454,.014,.006,.097)
    for u in (23.479,25.384):
        box(s,'bdb9ab',u,.097,-87.725,.093,.172,3.553)
    put('fw52Lawn',s,11,-94,24)

def mirror(S,put,flat):
    # 4147–4150. A tapered outer wall, narrow coping, a single depressed
    # mirror and staggered triangular precast fins. The joints remain open.
    x,z=BASIN
    for row in flat['v40Wetland']:
        if row[2]==-79 and row[0] in (-291,-284,-277):
            u,v=REEDS[(-291,-284,-277).index(row[0])]
            row[:]=[u,-.067,v,.775,(u-v)*.03]
    s=S()
    box(s,'485553',x,.16,z,W-.128,.316,D-.128)
    for side in (-1,1):
        for axis in (0,1):
            width,depth=(W,D) if axis==0 else (D,W)
            def p(u,y,d):
                return (x+u,y,z+side*(depth/2+d)) if not axis else (x+side*(depth/2+d),y,z+u)
            def part(u,y,d,w,h,t,c):
                box(s,c,*p(u,y,d),w if not axis else t,h,t if not axis else w)
            part(0,.337,-.094,width,.667,.21,'8f8b81')
            n=10 if not axis else 5
            for k in range(n):
                l=width*(k/n-.5)
                r=l+width/n-.013
                def pt(u,y,d):return p(u*(1+2*d/width),y,d)
                quad(s,('bab2a4','c3bcae','beb9ad')[k%3],
                     [pt(l,.021,.351),pt(r,.021,.351),pt(r,.611,.019),pt(l,.611,.019)],1.,True)
                part((l+r)/2,.653,-.101,r-l,.085,.306,'d3cbb9')
                part((l+r)/2,.605,.036,r-l,.019,.035,'7c786d')
                part((l+r)/2,.014,.379,r-l,.026,.078,'68685f')
    for i in range(9):
        for j in range(5):
            u=x+(i-4)*1.062
            v=z+(j-2)*.934
            # Taper the reflective triangles toward the centre of the
            # composition. Each fin has a vertical return above water.
            direction=(-1 if i<4 else 1) * (-1 if j%2 else 1)
            points=[(u-.512*direction,.621,v-.437),(u+.512*direction,.503,v-.437),
                    (u-.512*direction,.592,v+.437)]
            c=['b2b0a5','c9c1b2','b8b6aa','c5c1b4'][(i+3*j)%4]
            s.facet(points,[tone(c,g) for g in (1.02,.88,1.)],[(0,1,2),(0,2,1)])
            for k in range(3):
                a,b=points[k],points[(k+1)%3]
                quad(s,'716f67',[a,b,(b[0],.372,b[2]),(a[0],.372,a[2])],.88,True)
            a,b=points[1],points[2]
            s.reed('dbd5bf',a,b,.009,5)
    put('fw52NorthBasin',s,x,z,24)
    s=S()
    tile(s,'587e82',x,.433,z,W-.35,D-.35)
    put('fw52StillWater',s,x,z,30)
    s=S()
    # A raised lip, steel joints, vertical blades and an extended bench
    # terminate the pergola. Keep the service bay in the centre clear.
    for u in (-286.73,-278.03):
        for j in range(4):
            v=u+.209*(j-1.5)
            for a in (-60.49,-57.16):
                box(s,'d6d6c9',v,1.99,a,.069,3.98,.088)
                box(s,'94958d',v,.183,a,.108,.366,.109)
            box(s,'eae8d7',v,3.946,-58.82,.072,.131,3.547)
    for u in (-284.54,-280.15):
        for i in range(46):
            a=u+(i-22.5)*.094
            box(s,'815338',a,.383,-61.593,.084,.123,.461)
            box(s,'77482f',a,.271,-61.804,.084,.165,.036)
        box(s,'a19c8d',u,.15,-61.534,4.323,.28,.419)
    for i in range(8):
        u=x-5.21+i*1.451
        for v in (z-3.223,z+3.222):
            box(s,'655f55',u,.031,v,1.424,.02,.116)
            for j in range(21):
                box(s,'95948c',u+.067*(j-10),.045,v,.032,.012,.113)
    for j in range(2):
        v=-66.518+j*.169
        box(s,'88867c',x,.038,v,10.601,.037,.027)
    for k in range(7):
        u=-286.8+k*1.684
        box(s,'88857a',u,.037,-65.57,.012,.027,5.847)
    # Outer row of downlights and two brushed-steel handrails at the
    # accessible end of the gridded canopy (4146 and 4151).
    for u in (-286.76,-282.37,-277.98):
        for v in (-60.477,-57.182):
            box(s,'e0d5b6',u,3.401,v,.104,.248,.192)
            box(s,'8c8b82',u,3.582,v,.176,.051,.205)
    for u,v in ((-278.245,-57.398),(-278.25,-60.356)):
        for i in (-.22,.711):
            s.reed('9f9f95',(u+i,.045,v),(u+i,.941,v),.031,8)
            s.disk('858781',u+i,.078,v,.073,.021,n=10)
        s.reed('bcc2be',(u-.379,.941,v),(u+.799,.941,v),.034,9)
    put('fw52Arcade',s,x,-65,24)
