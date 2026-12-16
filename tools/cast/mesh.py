"""Original Water Court miniatures. Metres, Y up, +Z forward. Editable swept profiles.
The three tessellation tiers use one set of landmarks and the same bind pose.
"""
import numpy as np
from portrait import head, EYE
from wardrobe import tailor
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
    x[-1],z[-1]=x[0],z[0]
    row=np.arange(m-1)[:,None]*(n+1)+np.arange(n)
    tri=np.stack([row,row+1,row+n+1,row+1,row+n+2,row+n+1],2).reshape(-1,3)
    uv=np.stack(np.meshgrid(np.linspace(0,1,n+1),np.linspace(0,1,m)),2)
    return np.sign(x)*abs(x)**p,np.sign(z)*abs(z)**p,tri,uv
class Mesh:
    def __init__(self,bones,tier):
        self.tier=tier
        self.bones=list(bones)
        self.n=[5,9,17][tier]
        self.swatches=[];self.marks={};self.v=[];self.i=[];self.count=0
    def panel(self,b,c,grid,normal=(0,0,1),blend=None):
        """Open strips for eyelids, lapels and ribbons. No welded edge."""
        p=np.array(grid,dtype=float)
        rows,cols=p.shape[:2]
        idx=np.arange(rows*cols).reshape(rows,cols)[:-1,:-1].ravel()
        tris=idx[:,None]+np.array([0,1,cols,cols,1,cols+1])
        data=np.zeros((rows*cols,19))
        data[:,:3]=p.reshape(-1,3)
        data[:,3:6]=normal
        data[:,6:8]=.5
        data[:,8:11]=pigment(c)
        data[:,11]=self.bones.index(b)
        data[:,15]=1
        if blend:
            k,start,end=blend
            data[:,12]=self.bones.index(k)
            data[:,16]=np.clip((data[:,1]-start)/(end-start),0,1)
            data[:,15]-=data[:,16]
        self.swatches.append(c);self.v.append(data)
        self.i.append(tris.reshape(-1,3)+self.count)
        self.count+=len(data)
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
        self.swatches.append(c);self.v.append(np.concatenate([xyz,norm,uv,color,j,wt],2).reshape(-1,19))
        self.i.append(tri+self.count)
        self.count+=xyz.shape[0]*xyz.shape[1]
    def oval(self,b,c,center,r,n=None,m=None,p=1,slant=0):
        n=n or self.n;m=m or [3,5,8][self.tier]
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
    # Ground contact stays on the existing two 418 mm links. Author the
    # shoulders, skull and eye pivots directly in bind space, in metres.
    b.update(Hips=('Root',0,.918,0),Spine=('Hips',0,1.065,0),Chest=('Spine',0,1.252,0),
             Neck=('Chest',0,1.422,0),Head=('Neck',0,1.51,.007),Eyes=('Head',0,EYE,.111),
             Prop=('Chest',0,1.224,.145),Bag=('Chest',.156,1.04,.115),
             Charm=('Chest',0,1.37,.1),Board=('Root',0,0,0),Page=('Prop',.023,1.205,.174))
    for side,x in [('L',1),('R',-1)]:
        for name,parent,u,y,z in [('Shoulder','Chest',.085,1.395,0),('Arm','Shoulder'+side,.18,1.365,0),
                ('Forearm','Arm'+side,.214,1.10,0),('Hand','Forearm'+side,.215,.867,.025),
                ('Thigh','Hips',.091,.918,0),('Shin','Thigh'+side,.091,.5,0),
                ('Ankle','Shin'+side,.091,.082,0),('Toe','Ankle'+side,.091,.031,.125)]:
            b[name+side]=(parent,x*u,y,z)
    b['Device']=('HandR',-.215,.814,.063)
    b['HairTail']=('Head',0,1.592,-.071)
    return b

def human(a,t):
    m=Mesh(skeleton(),t)
    tailor(m,a,t,shade,pigment)
    head(m,a,t,shade,pigment)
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
        o('Head','c7b565',(sign*.067,.486,.42),(.035,.038,.016),7,4)
        o('Head','241e26',(sign*.067,.487,.431),(.022,.034,.012),7,4)
        if t:o('Head','fff4e4',(sign*.067,.5,.438),(.009,.009,.006),5,3)
        for h,z in [('Fore',.18),('Hind',-.18)]:
            o(h+side,fur,(x,.223,z),(.057,.124,.064))
            o(h+'Paw'+side,fur,(x,.099,z),(.039,.084,.042))
            o(h+'Paw'+side,patch,(x,.033,z+.026),(.049,.033,.066))
    o('Head','c67570',(0,.446,.445),(.021,.013,.011))
    for side in (-1,1):
        o('Head','f5988b',(.096*side,.445,.41),(.021,.009,.008),6,4)
        o('Head','fff9ec',(.059*side,.479,.442),(.003,.004,.003),5,3)
    for v in m.v:
        if int(v[0,11])==m.bones.index('Head'):
            v[:,:3]=[0,.44,.29]+(v[:,:3]-[0,.44,.29])*1.31
    r('Tail',fur,(0,.31,-.27),(0,.553,-.44),.037)
    r('Tip',fur,(0,.517,-.412),(0,.748,-.39),.032)
    o('Tip',patch,(0,.74,-.39),(.036,.057,.036))
    return m.finish()
