"""Build deterministic fields from the same model space as the walkable campus."""
from pathlib import Path
from math import pi, sin, cos
import numpy as np
from PIL import Image, ImageDraw, ImageChops, ImageFilter

def basin_field(pack, data):
    # One cell covers 1/3 metre. Red and green keep skyline heights in metres
    # (0..32) for buildings and foliage, blue is shoreline distance and coverage.
    w,h=2560,1920
    def pixel(x,y):return (w*.5+3*x,h*.5-3*y)
    def path(row):return [pixel(*map(float,v.split(','))) for v in row.split()]
    def mask(rings):
        m=Image.new('1',(w,h))
        for r in rings:
            layer=Image.new('1',(w,h))
            ImageDraw.Draw(layer).polygon(r,fill=1)
            m=ImageChops.logical_xor(m,layer)
        return m
    roofs=Image.new('L',(w,h))
    for zone in sorted(data['plans'],key=lambda a:a['height']):
        polys=[]
        for ring in zone['rings']:
            if zone['name']=='Library':
                px,_,pz=data['library']['pivot']
                scale=data['library']['factor']
                ring=[(px+(x-px)*scale,-pz+(y+pz)*scale) for x,y in ring]
            polys.append([pixel(x,y) for x,y in ring])
        roofs.paste(round(zone['height']*255/32),(0,0,w,h),mask(polys))
    crowns=Image.new('L',(w,h))
    brush=ImageDraw.Draw(crowns)
    for key,trees in data['iris']['campus'].items():
        if not key.startswith('canopy'):continue
        for x,_,z,size,turn in trees:
            for j in range(8):
                a=j*2.399+turn
                u,v=pixel(x+size*1.26*cos(a),-z+size*1.14*sin(a))
                radius=3.36*size*(1.+.14*sin(a*7))
                brush.ellipse((u-radius,v-radius,u+radius,v+radius),fill=round(8*size*(3.4+.73*sin(2*a))))
            u,v=pixel(x,-z)
            brush.ellipse((u-4*size,v-4*size,u+4*size,v+4*size),fill=round(8*size*5.17))
    water=Image.new('L',(w,h))
    # Preserve the measured podium and timber walkways through the two ponds.
    rows=[v.split('\t') for v in Path('data/campus-model/plans.tsv').read_text().splitlines() if v.startswith('G\t')]
    for k,tone in [('water',255),('boardwalk',0),('pavilion_deck',0)]:
        for _,name,kind,loops in rows:
            if kind==k:water.paste(tone,(0,0,w,h),mask([path(r) for r in loops.split('|')]))
    brush=ImageDraw.Draw(water)
    for x,right in [(-190.2,-152.2),(-144.6,-74.)]:
        brush.rectangle((pixel(x,-93),pixel(right,-109.5)),fill=255)
    for width,points in [(3.16,[(-211.45,20.9),(-211.45,86.35)]),(4.6,[(-238.2,21.9),(-154.8,21.9)]),
                     (4.4,[(-211.3,15.7),(-216.6,15.7),(-216.6,21.9)]),(5,[(-196.2,21.8),(-196.2,28.1)])]:
        brush.line([pixel(*p) for p in points],fill=0,width=round(3*width),joint='curve')
    # 0 is dry, 0.5 is the bank, the rest encodes depth for the turquoise shelf.
    shore=ImageChops.multiply(water,Image.blend(Image.new('L',(w,h),128),water.filter(ImageFilter.GaussianBlur(10)),.92))
    Image.merge('RGB',(roofs,crowns,shore)).save(pack/'estuary.png')
    print("Weather field",w,h,"basins",sum(row[2]=='water' for row in rows)+2)

def vapour(pack):
    # Seamless value noise, turbulent erosion and wavelets. No network data
    # or time-dependent build inputs. Reused by both renderers.
    n=512
    rng=np.random.default_rng(2806)
    def noise(m):
        a=rng.standard_normal((m,m))
        t=np.arange(n)*m/n
        i=t.astype(int)
        f=t-i
        f=f*f*(3.-2.*f)
        a=a[:,i]*(1.-f)+a[:,(i+1)%m]*f
        return a[i]*(1.-f[:,None])+a[(i+1)%m]*f[:,None]
    soft=sum(noise(4<<j)*(.568**j) for j in range(7))
    torn=sum(abs(noise(8<<j))*(.54**j) for j in range(6))
    chop=noise(42)+noise(108)*.61+noise(211)*.24
    field=np.stack([(a-a.mean())/a.std() for a in [soft,torn,chop]],axis=2)
    Image.fromarray(np.clip(128+field*44,0,255).astype('uint8')).save(pack/'vapour.png')

def bake(pack, data):
    basin_field(pack,data)
    vapour(pack)
