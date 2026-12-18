"""V52. Inferred, non-interactive facade fits for the December walk.
Store the station, panel roles and evidence once, including the two paired
angles. One visible rail does not prove a second working leaf.
"""
from math import cos, sin, radians
from survey_parts52 import Plane, curtain, ALU, EDGE, IVORY, LAMPS, box, quad, joints, stairs, hedge
from panels52 import glass, SEAL, CAP, STEEL, GLASS
import north52

# local datum, public normal, reference numbers, manual, fixed, cabinet
SITES={
    'End':((129.64,-172.68),(0,-1),(3838,),2,0,1),
    'C':((229.78,-153.74),(0,1),(3867,3868),2,0,0),
    'Graduate':((13.61,-85.33),(0,-1),(3971,),2,0,0),
    'Single':((24.428,-85.33),(0,-1),(3967,3968,3970),1,0,0),
    'Return':((-64.07,122.24),(1,0),(4091,4092),2,0,0),
    'Stairs':((-156.634,-27.624),(0,1),(5047,),0,0,0),
    'Shadow':((-153.57,-55.65),(-1,0),(5054,),1,0,0)
}

def heights(grid):
    # Tread tops in metres, quantised at the existing 25 cm sample spacing.
    for key,width,rise,steps,start,run in [('Graduate',3.31,.114,2,1.43,.331),
                                           ('Stairs',1.96,.131,4,1.186,.313)]:
        (x,z),(_,nz)=SITES[key][:2]
        for i in range(round((x-width/2)*4),round((x+width/2)*4)+1):
            for j in range(1,round((start+steps*run)*4)+1):
                n=max(0,steps-int(max(0,j/4-start)/run))
                if n:grid[i*8192+round(z*4)+j*nz]=round(n*rise*1000)

def court_end(a):
    # 3838. A white pair with its own closer on each leaf and a separate
    # fire-hydrant cabinet. The smaller panel has no threshold or push bar.
    joints(a,0,.018,.237,7.33,4.33,.373,'3f4343',6,8)
    for i in range(7):
        a(0,.094+i*.704,.248,7.321,.018,.015,'222727')
    for i in range(9):a((i-4)*.91,2.176,.25,.017,4.322,.017,'272b2b')
    for u,w,base,top in ((0,1.74,.069,2.637),(2.18,.856,.127,2.514)):
        a(u,(base+top)/2,.279,w+.097,top-base+.059,.079,'262928')
        a(u,(base+top)/2,.328,w+.061,top-base+.03,.046,'b9b9b0')
        a(u,(base+top)/2,.356,w,top-base,.023,'595b59')
    for q in (-1,1):
        a(.432*q,1.356,.38,.849,2.541,.042,'e6e5dc')
        a(.432*q,2.546,.442,.273,.073,.073,STEEL)
        a.line('858882',(.398*q,2.515,.493),(.74*q,2.611,.432),.016)
        for y in (.398,1.269,2.231):
            a(.858*q,y,.418,.037,.131,.037,'a3a49d')
    a(-.071,1.219,.415,.077,.236,.024,'666b68')
    a.line('a7aba4',(-.071,1.235,.487),(-.238,1.235,.487),.026)
    a.line('7f8480',(-.071,1.235,.421),(-.071,1.235,.496),.027)
    a(0,.064,.389,1.843,.032,.31,ALU)
    a(2.18,1.326,.381,.827,2.363,.038,'e1e1da')
    a.line('666861',(2.527,1.243,.389),(2.527,1.243,.43),.035,10)
    # Red equipment label separate from the room plate.
    # Physical metal hatch stencil. Outlines are geometry, with no text atlas.
    font={'F':('111','100','110','100','100'),'I':('111','010','010','010','111'),
          'R':('110','101','110','101','101'),'E':('111','100','110','100','111'),
          'H':('101','101','111','101','101'),'Y':('101','101','010','010','010'),
          'D':('110','101','101','101','110'),'A':('010','101','111','101','101'),
          'N':('101','111','111','111','101'),'T':('111','010','010','010','010')}
    for k,letter in enumerate('FIRE HYDRANT'):
        if letter==' ':continue
        for row,line in enumerate(font[letter]):
            for col,on in enumerate(line):
                if on=='1':a(2.18+((k-5.5)*4+col-1)*.009,1.927-row*.009,.406,.009,.009,.007,'844a40')
    glyphs=(
        ((0,9,2,8),(0,6,2,5),(0,1,2,4),(3,9,4,7),(6,10,6,7),(9,9,8,7),(3,0,3,6),(3,6,9,6),(9,6,9,0),(3,4,9,4),(3,2,9,2),(9,0,7,0)),
        ((1,8,2,5),(9,8,7,6),(5,10,5,6),(5,6,4,3),(4,3,0,0),(5,6,6,3),(6,3,10,0)),
        ((2,10,2,0),(0,7,4,7),(2,7,0,3),(2,7,4,4),(4,6,7,10),(7,10,10,6),(5,6,9,6),(7,6,7,1),(5,4,9,4),(4,1,10,1)))
    for k,glyph in enumerate(glyphs):
        for x,y,X,Y in glyph:
            p=2.18+(k-1)*.141-.043
            a.line('903928',(p+x*.009,1.754+y*.009,.405),(p+X*.009,1.754+Y*.009,.405),.005,5)
    a(-1.27,2.159,.261,.256,.156,.027,'b5b7b2')
    a(-1.27,2.177,.283,.17,.037,.019,'545754')
    # Two blank limestone fins flank a narrow vertical glass ribbon.
    top=19.06
    curtain(a,-.248,.853,.884,1,[4.248,8.011,11.88,15.44,top])
    for q in (-1,1):
        u=-.248+q*2.717
        joints(a,u,4.23,1.705,4.59,top-4.23,1.966,'dcd8d0',19,3)
        a(u,4.213,.978,4.59,.045,1.417,'847f73')
        for k in range(9):a(u,4.172,.176+k*.173,4.556,.027,.033,'68665d')
        a(-.248+q*.44,11.644,.973,.047,14.794,1.289,'aca99f')
    a(0,.039,2.676,2.83,.074,5.391,'c9c6bd')
    for i in range(7):a(0,.077,.457+i*.737,2.83,.007,.012,'878176')
    for u in (-1.402,1.402):a(u,.074,2.701,.014,.014,5.283,'8d897d')

def directory(a,u,d):
    # The C in 3867 belongs to the building name, beside the glazed door.
    a(u,.065,d,.834,.126,.237,'74766e')
    a(u,.9,d,.728,1.728,.135,'918a79')
    a(u,1.688,d+.075,.734,.025,.024,'bdb9ac')
    a(u+.351,.876,d+.076,.022,1.697,.023,'394f67')
    for y in (1.31,1.409):a(u-.232,y,d+.082,.093,.021,.017,'172f5d')
    a(u-.273,1.357,d+.082,.021,.103,.017,'172f5d')
    for k in range(6):
        a(u-.119+.044*k,1.358,d+.081,.031,.049,.019,'243f69')
        a(u+.219,1.456-k*.113,d+.081,.08,.074,.022,'2a4265')
        a(u+.219,1.456-k*.113,d+.095,.023,.019,.01,'918a79')
    for k in range(3):
        a(u-.058,1.17-k*.032,d+.078,.36-.061*k,.012,.011,'294865')
    a(u-.053,1.599,d+.081,.545,.016,.014,'59605d')

def residence(a):
    # Southern face of 15C. The red lounge already exists on the right.
    # Keep the display glazing either side of the doorway unbroken.
    curtain(a,0,.195,8.56,7,[.087,3.531,4.178],'565d5d')
    glass(a,'pair',2.175,.108,2.921,3.589,.421)
    for q in (-1,1):
        u=q*.414
        a(u,1.667,.485,.252,.353,.013,'ecece3')
        a(u,1.794,.497,.179,.041,.013,'5d7489')
        for k in range(5):a(u,1.721-.039*k,.499,.163-.029*(k%3),.008,.012,'74746f')
        a(1.13*q,1.836,.506,.069,3.511,.116,CAP)
    a(0,.061,1.146,2.571,.041,1.539,'373c3b')
    for k in range(13):a(0,.086,.656+k*.095,2.482,.009,.022,'555650')
    a(0,4.18,.392,8.652,.156,.888,'817c74')
    for u in (-2.12,0,2.12):
        a(u,4.102,.602,.175,.094,.152,'414140')
        a(u,4.048,.606,.138,.017,.116,LAMPS)
    # The planting pockets end before the clear glass and the notice board.
    directory(a,1.58,3.95)
    # Low angled plant label and the smaller pale board at the jamb, 3867.
    leaning_board(a,1.333,.075,.49,.753,-.092,True)
    a.line('806953',(-2.032,.045,3.316),(-2.032,.509,3.316),.019)
    def sign(l,b,w,h,c,off):
        quad(a.s,c,[a.p(-2.032+x,.512+y,3.316-.39*y+off) for x,y in
               [(l,b),(l+w,b),(l+w,b+h),(l,b+h)]],1.,True)
    sign(-.199,-.126,.398,.252,'c0bfb7',0)
    sign(-.187,-.114,.374,.228,'8f928c',.004)
    for i in range(5):sign(-.126,.063-i*.031,.268-.028*(i%3),.009,'555e5d',.008)
    a(1.34,1.387,.34,.185,.441,.181,'323a38')
    a(1.34,1.48,.441,.119,.078,.039,'557689')
    for u in (-1.627,2.037):
        a(u,.154,2.652,.077,.268,4.128,'c4beb0')
    for i in range(8):a(0,.042,.64+i*.743,3.224,.016,.019,'8a8479')
    for u in (-1.084,-.006,1.084):a(u,.039,3.248,.014,.014,5.932,'918a7f')
    a(0,.023,3.36,3.22,.035,6.378,'c7c3ba')
    a.line('e1dfd0',(2.006,.038,3.214),(2.006,4.393,3.214),.057,12)
    a(1.664,4.295,3.214,.717,.08,.103,'afaead')
    a(1.437,4.249,3.214,.273,.087,.164,'d9d7cc')
    a(1.437,4.198,3.214,.236,.022,.132,LAMPS)

def graduate(a):
    # 3968–3975. The two hydraulically closed leaves are in the dark
    # recess, not in the surrounding regular rows of low classroom windows.
    x0=-12.46
    spans=10
    pitch=3.606
    end=x0+spans*pitch
    for side,left,right in [(-1,x0,-1.732),(1,1.732,end)]:
        u=(left+right)*.5
        joints(a,u,.012,.986,right-left,4.383,.994,'505353',6,round((right-left)/1.116))
        for j in range(1,6):
            a(u,.731*j,.997,right-left,.015,.013,'363835')
        a(u,4.213,1.003,right-left,.142,.039,'373d3e')
        a(u,.263,1.028,right-left,.482,.129,'505052')
    for k in (-2,-1,1,2,3,4,5,6):
        u=k*pitch
        if u-1.<x0 or u+1.>end:continue
        a(u,2.293,1.012,1.707,3.103,.065,'333739')
        curtain(a,u,1.089,1.519,1,[.781,1.745,3.782],'848e8f')
        a(u,.759,1.164,1.704,.075,.313,EDGE)
        a(u,1.774,1.264,1.471,.051,.111,'b9b9b5')
        a(u,1.916,1.254,.084,.156,.037,'656d6c')
    curtain(a,0,.241,3.411,3,[.212,3.131,4.211])
    glass(a,'dorm',2.12,.233,2.927,3.269,.397)
    for q in (-1,1):
        a(q*1.64,2.209,.658,.164,4.231,.966,'393e41')
        for i in range(1,6):a(q*1.64,.732*i,1.143,.159,.013,.009,'232727')
    a(0,3.265,.693,3.362,.155,1.343,'b6b8b1')
    a(0,3.174,1.161,3.328,.042,.215,'595e5e')
    a(0,3.16,1.121,1.438,.031,.103,LAMPS)
    stairs(a,0,3.31,.114,2,1.43,.331,[])
    a(0,.033,3.232,3.391,.051,5.256,'c6c3bc')
    for j in range(5):a(0,.063,2.453+j*.737,3.391,.009,.019,'787977')
    for u in (-.868,.868):a(u,.062,3.867,.017,.01,3.91,'898984')
    # White mullion fins with offset paired jambs and darker spandrels.
    # They cover the original punched casings at the same storey levels.
    mid=(x0+end)/2
    for y in (4.457,8.99,13.53,18.07,22.61):
        a(mid,y,.625,end-x0,.532,1.583,'e1dfd8')
        a(mid,y-.276,1.239,end-x0,.061,.347,'8b9091')
    for k in range(spans):
        u=x0+(k+.5)*pitch
        a(u,13.51,.387,pitch,17.84,.215,'666d72')
        for j in range(4):
            y=4.51+j*4.54
            a(u-.911,y+2.246,.601,1.42,4.168,.196,'858883')
            curtain(a,u+.674,.721,1.728,1,[y+.207,y+1.294,y+3.912,y+4.231],ALU)
            a(u+.674,y+.75,.842,1.692,1.057,.081,'505965')
            a(u+.674,y+3.937,.862,1.725,.076,.146,'575c63')
            a(u+.674,y+3.91,.977,1.495,.023,.274,'4d555a')
        a(u-pitch/2,13.568,1.031,.363,18.176,.911,IVORY)
        if k%2==0:a(u-1.431,13.599,.942,.193,18.21,.784,'dddcd5')
        a(u-.343,13.558,.741,.128,18.158,.522,EDGE)
    a(end,13.568,1.031,.364,18.176,.911,IVORY)
    for u in (-2.177,2.177):
        a(u*.804,.127,3.215,.109,.219,3.514,'797c72')
    # Two narrow red equipment signs between the two independent walks.
    for u in (-7.467,-5.715):
        a(u,.536,3.811,.033,.902,.031,'807c75')
        a(u,.924,3.829,.586,.411,.032,'922326')
        a(u,.924,3.855,.543,.367,.026,'b02b29')
        a(u-.141,.938,3.881,.148,.041,.009,CAP)
        a(u-.141,.871,3.881,.046,.158,.009,CAP)
        for i in range(4):a(u+.088,.993-.045*i,3.886,.156-i*.016,.01,.009,CAP)
    # White light standard to the left of the recess.
    a.line('e0e0d6',(-2.17,.023,4.2),(-2.17,5.27,4.2),.064,12)
    a(-2.17,.113,4.2,.208,.195,.202,'abaca1')
    a(-2.426,5.147,4.2,.588,.079,.082,'c0c1bb')
    a(-2.725,5.134,4.2,.292,.105,.197,'d4d4cc')
    a(-2.725,5.065,4.2,.249,.035,.163,LAMPS)
    # Short red pipe group visible through the low planting in 3970.
    for u in (-7.38,-6.56,-5.81):
        a.s.disk('9f2925',*a.p(u,.387,3.747),.079,.75,n=10)
        a.s.disk('c3352c',*a.p(u,.74,3.747),.104,.102,n=10)
        a.line('b0352e',(u-.19,.652,3.747),(u+.19,.652,3.747),.084,10)
        a(u,.822,3.747,.147,.062,.118,'a53029')

def single(a):
    # In 3970 the single leaf with a notice and the paired recessed door
    # share one frame of the photograph, separated by exactly two windows.
    a(0,1.433,1.022,1.409,2.806,.139,'343936')
    a(0,1.41,1.119,1.184,2.602,.067,'536977')
    for q in (-1,1):
        a(.656*q,1.528,1.156,.074,2.911,.117,STEEL)
        a(.543*q,1.413,1.187,.08,2.651,.086,CAP)
    a(0,2.71,1.18,1.213,.119,.08,ALU)
    a(0,.174,1.211,1.212,.152,.066,STEEL)
    a(0,1.391,1.169,1.021,.156,.021,'a9b8b6')
    a(0,1.814,1.176,.41,.368,.033,'d7d7ce')
    for k in range(6):a(0,1.911-k*.042,1.199,.297-.058*(k%2),.012,.013,'565f63')
    a(-.411,1.348,1.319,.037,.963,.049,'e4e6df')
    for h in (.957,1.723):a(-.411,h,1.262,.049,.055,.121,ALU)
    a(0,3.244,1.503,1.98,.168,1.224,'adb4b3')
    a(0,3.147,1.737,1.931,.027,.726,SEAL)
    a(0,3.117,1.565,.153,.022,.144,LAMPS)
    a(0,.052,3.164,1.761,.103,4.613,'c4bfb4')
    for i in range(6):a(0,.108,1.584+.677*i,1.756,.011,.018,'8e897c')
    a(0,.108,3.131,.012,.011,4.527,'8c897c')

def open_pair(a):
    # 4088, 4091 and 4092 show the same open pair at the end of a timber
    # soffit. This is a different construction from 5004's sill and rail.
    a(0,1.567,.158,2.558,3.12,.128,'493d36')
    a(0,.097,.682,2.544,.082,1.479,'53544f')
    # A recessed back wall and the steep diagonal rail seen through glass.
    for i in range(10):
        a(.492+i*.054,.24+i*.134,.241,.978,.121,.072,'56625f')
        a(.492+i*.054,.287+i*.134,.284,.976,.021,.019,'979386')
    for j in range(5):
        u=-.686+j*.409
        a(u,.471+j*.266,.289,.025,.753,.042,'8a928c')
    a.line('b8b6a5',(-.81,.764,.31),(1.16,2.018,.31),.024)
    for q in (-1,1):
        a(q*1.242,1.612,.33,.109,3.122,.222,STEEL)
        a(q*1.205,1.612,.46,.033,3.122,.071,SEAL)
        for y in (.355,2.621):a(q*1.189,y,.484,.073,.167,.086,ALU)
        # Both leaves turn about their outside stiles. Do not leave a
        # second closed pair of pale frames spanning the same opening.
        angle=radians(54 if q<0 else 66)
        ex,_,ez=a.p(q*1.188,0,.463)
        leaf=Plane(a.s,ex,ez,cos(angle),-q*sin(angle))
        u=-q*.576
        leaf(u,1.546,0,1.124,2.773,.04,GLASS)
        for p in (-.047,-1.103):
            leaf(p*q,1.552,0,.089,2.826,.112,CAP)
            leaf((p-.043)*q,1.552,.056,.018,2.803,.018,SEAL)
        for h,t in ((.24,.204),(2.903,.129)):leaf(u,h,0,1.151,t,.117,'ced0cd')
        for v in (-1,1):
            leaf(u,1.298,v*.043,.966,.112,.018,'a7b5b2')
            for h in (.664,2.135):leaf(-.958*q,h,.112*v,.055,.042,.158,STEEL)
            leaf(-.958*q,1.4,v*.182,.047,1.685,.057,'ebeee9')
            if q==1:
                leaf(u,1.569,v*.072,.423,.312,.023,IVORY)
                leaf(u,1.569,v*.098,.387,.282,.019,'223f5f')
                for i in range(3):leaf(u,1.62-i*.05,v*.112,.212+i*.024,.012,.012,CAP)
        leaf(-.303*q,2.817,.105,.276,.095,.077,ALU)
        a.s.reed(STEEL,a.p(q*.88,2.977,.523),leaf.p(-.383*q,2.921,.12),.019)
    a(0,2.998,.369,2.573,.117,.203,CAP)
    curtain(a,0,.268,2.597,2,[3.071,4.012])
    a(0,3.276,.419,.387,.151,.083,'317659')
    for i in (-1,0,1):a(.069*i,3.274,.477,.032,.057,.034,'cbede2')

def canopy(s):
    # Column centres register with the seven structural cylinders in IB.
    # Wrap a jointed metal skin around the western face of each sleeve.
    a=Plane(s,-64.07,122.24,1,0)
    for i in range(39):
        a(-10.49,4.055,.083+.155*i,32.93,.073,.154,
          ('97664a','9b6b50','95674a','946446','9a6f4f')[i%5])
        a(-10.49,4.007,.151+.155*i,32.93,.017,.009,'754530')
    for j in range(7):
        z=118.36+4.94*j
        for r,h,y,c in ((.346,3.981,2.,'b7b6aa'),(.371,.097,.105,'777c7c'),
                        (.367,.028,.168,'979b94'),(.356,.037,3.982,'6e6f68')):
            s.reed(c,(-61.9,y-h*.5,z),(-61.9,y+h*.5,z),r,n=32)
        for dx in (1.065,3.839):
            s.disk('493a31',-64.07+dx,4.01,z,.113,.046,n=14)
            s.disk('ffedc6',-64.07+dx,3.988,z,.088,.029,n=14)
    for j in range(3):
        zz=121.41+10.444*j
        box(s,'434438',-57.814,.055,zz,1.24,.093,7.829)
        for d in (-1,1):box(s,'a09c90',-57.792+d*.661,.118,zz,.084,.23,7.851)
        for k in range(6):
            v=zz+(k-2.5)*1.304
            box(s,'9c9687',-56.939,.31,v,.512,.621,1.297)
            box(s,'c1bbaa',-56.959,.63,v,.561,.072,1.298)
            box(s,'6c685e',-57.229,.584,v,.049,.012,1.3)

def leaning_board(a, x, base, depth, height, lean, wood=False):
    # Separate, rounded nose and tail, curled ends, maple edge, twin
    # trucks and four small wheels. Both objects are on the paving.
    def p(u,t,z=0):
        curve=max(0,abs(t-.5)-.335)
        return x+u+t*lean,base+height*t,depth+(1-t)*.244+.934*curve*curve+z
    profile=[(0,.002),(.011,.047),(.037,.083),(.073,.098),
             (.11,.103),(.24,.102),(.42,.094),(.57,.094),(.81,.102),
             (.92,.098),(.96,.086),(.984,.059),(1.,.002)]
    shades=['5488a3','4e8aa5','387694','477fa4','5b8daf','689bb4',
            'acbfcc','739cb8','557898','456d89','395777','304860']
    for k,((v,w),(t,r)) in enumerate(zip(profile,profile[1:])):
        vtx=[(-w,v),(w,v),(r,t),(-r,t)]
        for z,c in [(-.012,'353937'),(.004,'caa574' if wood else shades[k])]:
            quad(a.s,c,[a.p(*p(u,y,z)) for u,y in vtx],1.,True)
        for sign in (-1,1):
            quad(a.s,'ad8052',[a.p(*p(sign*u,y,z)) for u,y,z in
                 [(w,v,-.012),(r,t,-.012),(r,t,.004),(w,v,.004)]],.87,True)
    if not wood:
        for j in range(10):
            l=-.09+.018*j
            y=.53+.039*sin(j*.93)
            quad(a.s,'c5d1d2',[a.p(*p(l+u,y+t,.0055)) for u,t in
                 [(0,0),(.018,-.012),(.018,.071),(.0,.085)]],1.,True)
    for y in (.157,.834):
        a.line('64696a',p(0,y,.009),p(0,y,.064),.024,8)
        a.line('a8aa9f',p(-.122,y,.067),p(.122,y,.067),.01,8)
        for q in (-1,1):
            a.line('25282b',p(.086*q,y,.067),p(.124*q,y,.067),.034,13)
            a.line('adb0a6',p(.124*q,y,.067),p(.126*q,y,.067),.011,9)
            for h in (-.021,.021):a.line('cbcbc4',p(.028*q,y+h),p(.028*q,y+h,.01),.006,6)

def slot(a):
    # 5046–48. Short stairs beside the large framed window facing the
    # pavilion. The hinge line is hidden by the pier. Keep it unclassified.
    # Layered thresholds lead into the short flight and end before the
    # through path. A shallow grille is visible under the stone risers.
    a(0,.053,2.623,1.883,.051,.166,'5e5a55')
    for i in range(39):a((i-19)*.048,.082,2.623,.019,.011,.162,'a9a698')
    for q in (-1,1):
        u=q*1.669
        joints(a,u,.013,2.33,1.365,11.887,2.447,'d4cbbb',17,1)
        a(q*.994,5.865,1.291,.027,11.746,2.024,'a19b91')
        for i in range(16):
            a(u,.705+.699*i,2.338,1.368,.017,.014,'958a7c')
            a(q*.982,.705+.699*i,1.396,.017,.014,1.886,'908a7c')
    curtain(a,0,.469,1.999,1,[.52,3.241,5.099,8.483,11.765],STEEL)
    a(-.592,1.653,.678,.397,2.216,.251,'393a36')
    for i in range(7):a(-.601,2.354-i*.111,.825,.21+i%2*.054,.036,.013,'888e82')
    a(-.598,2.429,.83,.252,.072,.014,'2a5887')
    a(.138,1.907,.781,.071,2.733,.131,'8d9291')
    a(0,.563,.847,1.937,.092,.234,'a3a29e')
    stairs(a,0,1.96,.131,4,1.186,.313,[])
    # Keep the grating free of rail feet and provide a short mid-post.
    for u in (-.855,.855):
        a.line('727775',(u,1.385,.83),(u,1.385,1.222),.029)
        a.line('727775',(u,1.385,1.222),(u,.861,2.459),.032)
        for y,d in ((1.385,1.195),(.944,2.273)):
            a.line(STEEL,(u,y-.084,d),(u*1.157,y-.084,d),.028)
            a.line(STEEL,(u,y-.111,d),(u,y+.009,d),.023)
            a.line(ALU,(u*1.14,y-.084,d),(u*1.16,y-.084,d),.066,10)
    # 5047. The board leans against the left jamb, clear of the rail.
    leaning_board(a,-1.614,.039,2.342,.916,.183)
    a.s.disk('8c8981',*a.p(-1.932,.036,2.619),.119,.023,n=16)
    a.s.disk('aea79a',*a.p(-1.932,.051,2.619),.093,.012,n=16)
    for u in (-.614,.612):
        a(u,.041,4.561,.183,.019,3.661,'cabda9')
        for k in range(4):a(u,.052,2.789+k*.914,.177,.005,.013,'676860')
    # Alternating yellow and violet ground cover below the existing rail.
    a(-6.327,.051,3.956,8.337,.073,.446,'463d32')
    for i in range(84):
        u=-2.225-.099*i
        col=('957131','bd9a32','d7b82d') if i//17%3==0 else (
            ('2f2932','45323f','614756') if i//17%3==1 else ('27263d','373653','52497a'))
        for k in range(3):
            v=3.828+k*.133+.023*cos(i)
            h=.144+.028*sin(3.47*i+k)
            a.s.blob(col[(i+k)%3],a.p(u,h,v),(.082,.069,.097),5,3)
            a.s.blob(col[2],a.p(u+.034,h+.068,v),(.026,.023,.028),4,2)
    # Vertical stone reveal at the edge of the deep window and the high cap.
    a(0,11.668,1.086,4.743,.349,2.61,'d0c9b9')
    a(0,11.48,1.066,1.986,.048,2.462,'686c6c')
    for k in range(4):a(0,.562-.131*k,1.303+.313*k,.333,.006,.156,'817565')

def recess(a):
    # 5053–54. Left stile and pull visible, right side occluded. Continue
    # the dark glazed return up to the pier without inventing a second pull.
    joints(a,.24,.025,.681,4.76,4.362,.584,'484c4e',7,5)
    for i in range(1,7):a(.24,.648*i,.694,4.76,.017,.022,'32363a')
    curtain(a,.428,.862,2.214,2,[.109,2.62,3.568],CAP)
    a(-.127,1.344,.988,1.062,2.449,.069,'485f68')
    for u in (-.625,.374):a(u,1.342,1.046,.099,2.423,.096,CAP)
    for y,h in ((.224,.196),(2.517,.113)):a(-.121,y,1.047,1.025,h,.108,CAP)
    a(-.129,1.253,1.031,.873,.111,.023,'a0b1b0')
    a(.238,1.361,1.193,.041,1.571,.058,'dddeda')
    for y in (.699,2.016):a(.237,y,1.123,.045,.053,.16,STEEL)
    a(-.458,2.419,1.107,.313,.068,.074,ALU)
    a(-.861,1.341,.734,.095,.26,.079,SEAL)
    a(-.861,1.395,.779,.083,.02,.011,'6cbca1')
    a(.14,4.064,.963,4.631,1.048,1.973,'747775')
    a(.14,3.463,.912,4.618,.076,1.97,'3f4547')
    a(.327,.071,1.577,2.348,.119,1.944,'a69f90')
    for u in (-.618,.026,.628,1.172):a(u,.135,1.592,.012,.01,1.828,'706e67')
    # The landing reaches the dry junction in front of the projecting pier.
    a(-.32,.028,3.767,1.936,.044,2.44,'b9b5ab')
    for u in (-.79,-.32,.15):a(u,.052,3.767,.012,.005,2.421,'898579')
    for i in range(4):a(-.32,.053,2.58+i*.599,1.919,.005,.013,'858579')
    # The foreground stone blade sits proud of the right-hand return.
    joints(a,1.554,.021,2.429,1.418,6.014,1.96,'d4d2ca',10,1)
    a(1.554,.107,2.493,1.423,.191,.143,'a59f97')
    curtain(a,3.529,.578,2.488,2,[.093,2.916,5.327,8.368,11.375])
    for u in (2.347,4.741):a(u,5.799,1.192,.132,11.492,1.427,'d1cec4')
    # The projecting corner of the original high bay is 1.3 m forward.
    # Bring the complete glazed strip to that plane to avoid dangling rails.
    curtain(a,3.52,1.784,2.31,2,[.106,2.771,5.445,7.495,9.45,11.526])
    a(3.512,11.641,.91,3.258,.307,2.849,IVORY)
    a(1.554,6.122,1.235,1.429,.257,2.412,IVORY)

def plants(S,put,flat,data):
    # Three pre-existing hedge modules and their roots used to cross the
    # new walk to the left-hand leaf in 3968. Move the end of the border
    # back to the far side of the path, including the buried metal edging.
    for name in ('fwBorder0','fw43Root0','fw43Slot'):
        for p in flat[name]:
            if not -88.67 < p[2] < -87.12:continue
            if 20.2 < p[0] < 25.96:p[0]-=5.1
            elif 31.6 < p[0] < 35.1:p[0]-=28.7
    for name,x,z,n,w,h in [
            ('CLeft',226.77,-151.83,2.332,2.362,.743),('CRight',233.68,-151.82,2.418,2.421,.591),
            ('BedE',19.539,-87.869,7.374,2.794,.306),('BedW',5.868,-87.84,11.591,2.819,.343),
            ('Side',-157.49,-58.21,5.228,1.752,.883),('EndBed',133.55,-174.676,4.241,3.122,.471)]:
        s=S()
        hedge(s,(x-n/2,z),(x+n/2,z),w,h,5200+int(x*3))
        put('fw52'+name,s,x,z,51)
    for j in range(3):
        v=121.41+j*10.444
        s=S()
        hedge(s,(-57.802,v-3.86),(-57.802,v+3.86),1.216,.38,4088+j)
        put('fw52Lip'+str(j),s,-57.78,v,51)
    # Replant the tree beside 15C within the bed. Retain the family, align
    # its collision with the new trunk, and keep the right notice visible.
    for p in flat['canopy0']:
        if abs(p[0]-232.56)<.1 and abs(p[2]+151.55)<.1:
            p[0],p[2],p[3]=233.722,-151.619,.798
    for x,z,k in [(17.89,-87.97,1.064),(8.79,-87.98,1.09),(.92,-87.85,1.084)]:
        flat['canopy4'].append([x,0,z,k,.728])
        flat['fwLime'].append([x,0,z,k,.728])
    data['vegetation38']['crownCounts']=[len(flat['canopy'+str(i)]) for i in range(7)]

def install(S,put,flat,data):
    north52.lawn(S,put,flat)
    north52.mirror(S,put,flat)
    details={}
    for key,build in [('End',court_end),('C',residence),('Graduate',graduate),
                      ('Single',single),('Return',open_pair),('Stairs',slot),('Shadow',recess)]:
        (x,z),normal,refs,manual,fixed,cabinet=SITES[key]
        s=S()
        build(Plane(s,x,z,*normal))
        name='fw52'+key
        put(name,s,x,z,38)
        details[key]=dict(mesh=name,axis=[x,z],normal=normal,refs=refs,manual=manual,
                          cabinet=cabinet,placement='inferred',partial=key in ('Stairs','Shadow'))
    s=S()
    canopy(s)
    put('fw52Soffit',s,-61.4,132.81,24)
    plants(S,put,flat,data)
    assert all(len(rows)==1 for name,rows in flat.items() if name.startswith('fw52')), 'Duplicate facade batch'
    data['alignment52']=dict(fronts=details,stones=north52.STONES,bench=north52.SEAT,
                             notice=north52.SIGN,basin=north52.BASIN,
                             standpoints=[[-276.,-84.],[34.,-91.]])
