"""Small place-specific meshes made from the campus palette, in metres."""
from math import sin, cos, pi
from mesh import pigment

TAU=2*pi
INK='233d46'
BRASS='ca9c58'
IVORY='fff1c7'
RED='c15339'
JADE='347565'
SILVER='9aafaf'

def props(S):
    def box(s,c,x,y,z,w,h,d):
        s.blob(c,(x,y,z),(w*.5,h*.5,d*.5),8,4,p=.114)
    def cycle(c):
        s=S()
        for side in [-1,1]:
            x=.541*side
            for i in range(24):
                a,b=TAU*i/24,TAU*(i+1)/24
                def rim(u,r=.334):return (x+r*cos(u),.356+r*sin(u),0)
                s.reed('22313c',rim(a),rim(b),.027,5)
                s.reed(SILVER,rim(a,.311),rim(b,.311),.008,4)
                if i%2==0:s.reed('adc5c6',(x,.356,0),rim(a,.311),.005,3)
            s.blob(BRASS,(x,.356,0),(.046,.044,.065))
        points=[(-.541,.356,0),(-.053,.343,0),(-.149,.844,0),(.363,.832,0),(.541,.356,0),(.304,1.027,0)]
        for a,b in [(0,1),(0,2),(1,2),(1,3),(2,3),(3,4),(3,5)]:s.reed(c,points[a],points[b],.029)
        s.reed(SILVER,points[2],(-.177,.952,0),.022)
        s.blob('703f30',(-.176,.955,0),(.139,.049,.085),8,4,p=.59)
        s.reed(INK,(.302,1.035,-.223),(.302,1.035,.223),.021)
        for side in [-1,1]:
            s.reed('935431',(.302,1.036,side*.213),(.203,1.082,side*.243),.024)
            s.reed(SILVER,points[1],(-.05+side*.089,.343+.09*side,.073*side),.012)
            box(s,INK,-.05+side*.089,.343+.09*side,.097*side,.092,.027,.086)
        s.blob(IVORY,(.438,.884,0),(.069,.051,.049))
        box(s,BRASS,.585,.826,0,.247,.046,.274)
        for j in range(4):
            box(s,'bb8050',.585,.861+.048*j,0,.263+j*.017,.025,.297+.014*j)
        return s
    def rack():
        s=S()
        for z in [-.21,.21]:s.reed(INK,(-1.13,.052,z),(1.13,.052,z),.034)
        for x in [-.99,-.53,-.07,.39,.85]:
            for z in [-.21,.21]:s.reed(SILVER,(x,0,z),(x,.408,z*.67),.027)
            s.reed(SILVER,(x,.408,-.141),(x,.408,.141),.027)
        return s
    def booth(name):
        s=S()
        if name=='bins':
            for i,c in enumerate(['286886',JADE]):
                x=i*.609-.305
                box(s,INK,x,.475,0,.562,.903,.46)
                box(s,c,x,.573,.224,.506,.632,.064)
                box(s,'779592',x,.967,0,.569,.106,.48)
                box(s,'182f38',x,.802,.257,.346,.131,.041)
                s.bloom(x,.491,.268,.082,'d7e5c4')
            return s
        if name=='parcel':
            box(s,INK,0,1.,0,2.49,1.99,.528)
            for i in range(6):
                for j in range(5):
                    x,y=i*.404-1.01,j*.368+.258
                    box(s,['5c8b88','b9d0bd','ded6ad','7aa19c'][(i*2+j)%4],x,y,.27,.386,.344,.084)
                    box(s,INK,x+.119,y,.317,.05,.03,.023)
            box(s,BRASS,0,2.03,0,2.59,.094,.649)
            return s
        if name=='vending':
            box(s,JADE,0,.944,0,1.178,1.88,.732)
            box(s,IVORY,0,1.232,.359,.991,1.089,.072)
            for i in range(5):
                for j in range(3):
                    x,y=-.36+i*.177,.894+j*.304
                    s.disk([RED,'65996e','f2b349','537c9a'][i*j%4],x,y,.432,.047,.189)
                    s.disk(SILVER,x,y+.093,.432,.049,.024)
                    box(s,INK,x,y-.108,.427,.177,.035,.141)
                    box(s,IVORY,x,y-.139,.468,.082,.023,.031)
            box(s,INK,-.103,.321,.365,.599,.206,.062)
            box(s,BRASS,.362,.466,.369,.15,.281,.066)
            box(s,'f1c45e',0,1.89,0,1.19,.072,.793)
            return s
        for sign in [-1,1]:
            x=sign*.764
            s.reed(INK,(x,0,0),(x,2.108,0),.064)
            s.disk(BRASS,x,.092,0,.087,.173)
            s.blob(BRASS,(x,2.141,0),(.085,.086,.085))
        box(s,INK,0,1.384,0,1.516,1.164,.102)
        for y in [.829,1.963]:box(s,BRASS,0,y,0,1.77,.047,.178)
        # Three pinned programmes: a concert, a life drawing and a book reading.
        for j,c in enumerate(['f6d58d','dedfcc','60a8a0']):
            x=j*.443-.443
            y=1.375+.067*sin(j*7)
            box(s,c,x,y,.059,.393,.739,.016)
            s.blob(RED,(x,y+.303,.084),(.023,.024,.016))
            for i in range(3):box(s,INK,x-.022*i,y-.13-i*.068,.081,.294-i*.044,.014,.008)
            if j==1:
                s.bloom(x,y+.108,.086,.102,'bd5735',6)
            else:
                for i in range(5):box(s,[JADE,RED,IVORY][j],x-.113+.055*i,y+.075,.079,.036,.21+.115*cos(i*1.32),.018)
        return s
    def grove(wide=False):
        s=S()
        for j in range(38):
            a=j*2.399
            x,z=(.24+.82*(j%11)/10)*cos(a),(.21+.14*sin(a*3))*sin(a)
            for k in range(4):
                u=a+k*1.568
                s.leaf(['457454','628c4e','7f9d4c','b4b465'][(j+k)%4],(x,.003,z),u,.106+.17*sin(u*.5)**2,(.176+.17*(.5+.5*cos(u*7)))*(.88 if not wide else 1.84),.019+.014*(k%2),.014)
            if j%4==1:
                h=.684+.148*cos(3.*a) if wide else .35+.08*sin(a)
                s.reed('7d9854',(x,0,z),(x+.103,h,z),.009,3)
                s.reed('93623e' if wide else 'e3d590',(x+.103,h,z),(x+.129,h+.135,z),.027 if wide else .016,4)
        return s
    def mulch(autumn):
        s=S()
        for i in range(62 if autumn else 31):
            u=i*2.399
            v=sin(3.65*i+.618)
            x,z=1.32*cos(u)*v,1.15*sin(u)
            c=['e6a13d','d9b256','bc672b','936035','f9c441'] if autumn else ['ffdfd2','f5c8c1','ffe7d9','f0bbad','f6d8be']
            size=.119 if autumn else .081
            s.leaf(c[i%5],(x,.005+(i%6)*.001,z),u+2.35*v,size+.025*v,.012+.008*v,.048 if autumn else .039,.006)
        return s
    def twigs(low=False,ridge=False):
        s=S()
        s.skin('a','6c5041',[(-.07,.294,.284,0,0),(.19,.229,.221,0,0),(1.35,.152,.164,.11,.012),(2.42,.11,.112,-.085,.043),(4.22,.048,.054,.235,0),(5.6,.01,.012,.119,.09)],6 if low else 9)
        for i in range(13):
            a=i*2.4
            length=1.89-1.17*i/13+.138*sin(4*a)
            p=(.054,1.54+i*.219,.03)
            if ridge:
                # One tapered main branch per fork, keeping the winter silhouette.
                s.skin('a','624c42',[(p[1],.075,.075,p[0],p[2]),
                    (p[1]+.81,.047,.047,p[0]+.46*length*cos(a),p[2]+.46*length*sin(a)),
                    (p[1]+1.86,.012,.012,p[0]+.924*length*cos(a+.17),p[2]+.961*length*sin(a+.17))],3)
                continue
            for j in range(3):
                h=.624+.121*sin(4*a+j*3.)
                q=(p[0]+length*(.388-j*.07)*cos(a+.19*j),p[1]+h,p[2]+length*(.38-j*.056)*sin(a+.19*j))
                s.reed('624c42',p,q,[.075,.052,.027][j],3 if low else 6)
                if not low or j==1:
                    for sign in [-1,1]:
                        u=a+sign*(.852+.161*sin(i*4+j*2))
                        tip=(q[0]+.55*cos(u),q[1]+h*.62,q[2]+.45*sin(u))
                        s.reed('78594b',q,tip,.024 if j<2 else .016,3)
                        if low:continue
                        for m in [-1,1]:
                            v=u+.57*m
                            end=(tip[0]+.241*cos(v),tip[1]+.324+.143*sin(a),tip[2]+.266*sin(v))
                            s.reed('73564d',tip,end,.012,3)
                            if j%2==0:s.blob('ad6e47',end,(.025,.054,.022),4,2)
                p=q
        return s
    def duck():
        s=S()
        s.blob('a58a64',(0,.089,0),(.198,.153,.363),10,6)
        s.blob('633e37',(0,.129,.174),(.179,.159,.192))
        s.blob('d4b382',(0,.173,-.254),(.132,.076,.218))
        s.disk(IVORY,0,.252,.218,.097,.065)
        s.blob('185440',(0,.352,.241),(.131,.147,.139),10,6)
        s.blob('e2a43d',(0,.316,.385),(.085,.035,.115))
        for side in [-1,1]:
            s.blob(INK,(side*.115,.382,.297),(.021,.023,.024))
            s.blob('d9cab0',(side*.162,.162,-.075),(.062,.093,.239),8,4)
            s.blob('25568a',(side*.189,.156,-.166),(.038,.067,.117))
        return s
    def wings(insect):
        s=S()
        s.blob(INK,(0,0,0),(.017,.015,.091) if insect else (.074,.078,.228))
        if not insect:
            s.blob('e5ddc3',(0,-.031,.056),(.071,.065,.153))
            s.blob('323e49',(0,.045,.187),(.084,.087,.094))
            s.blob(BRASS,(0,.048,.283),(.034,.028,.059))
        for sign in [-1,1]:
            if insect:
                for z in [-.032,.051]:
                    s.blob(INK,(sign*.072,.018,z),(.082,.008,.056),8,2,sign*.31)
                    s.blob('ffbc4d' if z>0 else 'ef8441',(sign*.068,.026,z),(.065,.014,.047),8,2,sign*.31)
                    s.blob(IVORY,(sign*.106,.047,z+.016),(.012,.013,.013),5,2)
                s.reed(INK,(.0,0,.061),(.032*sign,.05,.104),.004,3)
            else:
                s.leaf(INK,(.0,.028,.086),sign*.01+(pi if sign<0 else 0),.497,.084,.115,.028)
                for j in range(5):
                    s.leaf(['243d4a','455d68'][j%2],(sign*(.099+.062*j),.044+.01*j,.051),-1.57+sign*(.72+j*.096),.231+.109*j/4,.032,.048,.011)
                s.leaf(INK,(.0,0,-.077),-1.57+sign*.24,.275,.056,.056)
        return s
    def umbrella(fabric,edge):
        s=S()
        s.reed(INK,(-.217,1.04,.231),(-.217,2.232,.231),.014)
        s.blob(BRASS,(-.217,2.235,.231),(.038,.062,.038))
        s.reed(BRASS,(-.217,1.04,.231),(-.217,1.04,.178),.024)
        for i in range(10):
            angle=TAU*i/10
            def pt(t,r,y):
                a=angle+TAU*t/10
                return (-.217+r*sin(a),y,.231+r*cos(a))
            for k in range(4):
                a,b=k/4,(k+1)/4
                def profile(t):
                    lip=sin(pi*t)
                    return [pt(t,0,2.218),pt(t,.36,2.165),pt(t,.653,2.01),pt(t,.697-.027*lip,1.951+.044*lip)]
                l,r=profile(a),profile(b)
                for j in range(3):
                    c=pigment(edge if j==2 else fabric)*(.91+.13*sin(angle)+.058*(i%2))
                    s.facet([l[j],r[j],l[j+1],r[j+1]],[c*1.03,c,c*.93,c*.91],[(0,1,2),(1,3,2),(2,1,0),(2,3,1)])
            s.reed(IVORY,pt(0,0,2.22),pt(0,.36,2.168),.005,4)
            s.reed(IVORY,pt(0,.36,2.168),pt(0,.654,2.012),.005,4)
            s.blob(BRASS,pt(0,.697,1.95),(.018,.018,.018),5,3)
        return s
    return {'parasol':umbrella('278b87','fff1cc'),'saffron':umbrella('ed9140','ffdd86'),'ginkgo':mulch(True),'petals':mulch(False),'bicycle':cycle('348479'),'bicycleOchre':cycle(RED),'rack':rack(),'bins':booth('bins'),
            'vending':booth('vending'),'parcel':booth('parcel'),'posters':booth('posters'),
            'grass':grove(),'rushes':grove(True),'bare':twigs(),'farbare':twigs(True),'ridgebare':twigs(True,True),
            'duck':duck(),'bird':wings(False),'butterfly':wings(True)}

def arrange(add,layout,x,z):
    # South gate margins, leaving both the centre and the low training lane clear.
    for i in range(12):
        k=(-1)**i
        for season in ['petals','ginkgo']:
            add(season,x+k*(3.51+.071*cos(i*3)),z+.942-2.17*i,.922,i*.358,.032)
    add('posters',x+4.69,z-5.437,.974,-.623)
    add('rack',x-4.94,z-4.813,1.,1.571)
    add('bicycle',x-4.66,z-4.206,1.015,-.283)
    add('bicycleOchre',x-4.93,z-5.243,.94,.14)
    add('bins',x+4.8,z-11.726,.97,-.81)
    add('vending',x-5.223,z-14.571,1.,1.01)
    for i in range(12):
        sign=(-1)**i
        add('butterfly',x+sign*(3.24+.75*sin(3.45*i)),z-1.58-1.614*i,.73+.185*sin(4*i),i*1.78,.83+.237*sin(i))
    for px,pz in [(x,z-41.),(-196.,-62.),(-186.,8.),(122.,51.)]:
        for i in range(6):
            add('bird',px+2.77*i,pz+sin(i*4)*7.68,1.+.237*cos(i*2),.83,10.284+i*.69+sin(i*2.8)*1.19)
    for px,pz,heading in [(-197.,10.,1.1),(-190.,4.,2.84),(-194.,-37.,.2),(-193.,-57.,1.79),(-160.,95.4,1.)]:
        for i in range(3):
            add('duck',px-i*.836,pz+.497*i,1.12 if not i else .824,heading+.416*i,.043)
    for px,pz in [(-229,10),(-171,32),(-182,-9),(-203,-43),(-198,-59),(-169,94)]:
        add('rushes',px,pz,1.118,.455)
    for kind,rows in list(layout['campus'].items()):
        if not kind.startswith('canopy'):continue
        for i,(a,b,c,k,u) in enumerate(rows):
            if i%4==1 or abs(a-x)<9.3 and abs(c-z)<34:
                add('grass',a+.539*cos(u),c+.739*sin(u),.903+k*.126,u)
