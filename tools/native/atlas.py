"""A north-up survey plate for the two clients, traced from the campus geometry."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageChops

def plate(pack, rules):
    # Orthographic 850 x 560 m crop, with room at the edges for the numbered pins.
    w,h=1700,1120
    def project(x,z):
        return (round(w/2+x*2),round(h/2+z*2))
    def polygon(ring):
        return [project(x,-y) for x,y in ring]
    def layer(rings):
        plane=Image.new('1',(w,h))
        for loop in rings:
            cut=Image.new('1',(w,h))
            ImageDraw.Draw(cut).polygon(loop,fill=1)
            plane=ImageChops.logical_xor(plane,cut)
        return plane
    ink=Image.new('RGB',(w,h),'#1c555a')
    draw=ImageDraw.Draw(ink)
    for k in range(-h,w+h,23):
        draw.line((k,0,k-h,h),'#245e60',2)
    rows=[line.split('\t') for line in Path('data/campus-model/plans.tsv').read_text().splitlines() if line.startswith('G\t')]
    for kind,color in [('boundary','#d0dac1'),('forecourt','#e6ddbd'),('plaza','#e3d6ad'),('garden','#9fbea2'),
                       ('lawn','#93bb93'),('track','#c4775d'),('pitch','#79a983'),('tennis_north','#7e9a95'),
                       ('tennis_south','#7e9a95'),('basketball','#749798'),('water','#3d8989'),
                       ('boardwalk','#edc688'),('pavilion_deck','#f5e5c2'),('path','#ece3c1')]:
        for _,name,group,raw in rows:
            if kind!=group:continue
            rings=[polygon([tuple(map(float,s.split(','))) for s in r.split()]) for r in raw.split('|')]
            ink.paste(color,(0,0,w,h),layer(rings))
            for r in rings:draw.line(r+[r[0]],'#edd7a2' if kind=='boundary' else '#f5edd0',width=3)
    # Reference grid and the running lanes are independent of the station text.
    for x in range(50,w,100):
        for y in range(60,h,100):
            draw.line((x-3,y,x+3,y),'#edf1d8',2)
            draw.line((x,y-3,x,y+3),'#edf1d8',2)
    for i in range(4):
        draw.rounded_rectangle((project(273+i*1.8,-222+i*1.8),project(359-i*1.8,-57-i*1.8)),86-i*4,outline='#f5dfb0',width=1)
    for key,trees in rules['iris']['campus'].items():
        if not key.startswith('canopy'):continue
        for x,y,z,size,turn in trees:
            radius=round(6*size)
            a,b=project(x,z)
            for dx,dy,r,shade in [(2,3,radius+1,'#6d9684'),(0,0,radius,'#3f8274'),(-2,-2,radius*.68,'#68a088')]:
                draw.ellipse((a+dx-r,b+dy-r,a+dx+r,b+dy+r),shade)
    for row in sorted(rules['plans'],key=lambda r:r['height']):
        rings=row['rings']
        if row['name']=='Library':
            x,_,z=rules['library']['pivot']
            k=rules['library']['factor']
            rings=[[(x+(u-x)*k,-z+(v+z)*k)for u,v in r] for r in rings]
        roofs=[polygon(r)for r in rings]
        shadow=round(.65*row['height'])
        plane=layer(roofs)
        ink.paste('#678575',(shadow,shadow,shadow+w,shadow+h),plane)
        ink.paste('#9b8159',(3,6,3+w,6+h),plane)
        ink.paste('#fff4d7',(0,0,w,h),plane)
        for r in roofs:draw.line(r+[r[0]],'#986d53',width=2)
    # A brass north arrow and a 100 m survey bar.
    draw.polygon([(74,33),(54,102),(74,88),(94,102)],'#ffdd94')
    draw.polygon([(74,33),(74,88),(94,102)],'#cf9452')
    for i in range(4):
        draw.rectangle((54+i*50,h-42,104+i*50,h-35),fill='#f9d593' if i%2 else '#fff9e8')
    ink.save(pack/'atlas.png',compress_level=7)
    # Label centres are offset where neighbouring roofs would obscure a pin.
    pins=[(-204,-8),(-214,-67),(-278,15),(-93,-14),(-134,136),(-237,171),
          (164,221),(164,155),(164,100),(79,60),(233,53),(141,-30),
          (349,-5),(307,-123),(339,-224),(86,-166)]
    for shot,(x,z) in zip(rules['lookouts'],pins,strict=True):
        a,b=project(x,z)
        shot['pin']=[round(a/w,5),round(b/h,5)]
