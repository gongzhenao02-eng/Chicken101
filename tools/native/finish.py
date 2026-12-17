"""Compile the campus finish data and a deterministic, tileable packed detail map."""
from pathlib import Path
import json,struct,re
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

def classify(m):
    name=m['name'].lower()
    finish=m.get('extras',{}).get('DKU facade finish')
    if name.startswith('canopy') or name.endswith(('water','pool surface')):return -1
    if name=='aerial' or name.startswith(('dku ground | campus streets','dku ground | south gate drive')):return 1
    if 'soft meadow' in name:return 2
    if finish=='thermal-granite' or 'flamed granite' in name:return 3
    if finish in ('bedded-limestone','honed-limestone') or 'ashlar' in name or 'limestone' in name:return 4
    if finish in ('brushed-metal','powder-coat') or 'stainless' in name or 'satin' in name:return 5
    if 'timber' in name or 'oak veneer' in name:return 6
    if 'roof' in name:return 7
    if 'emissiveFactor' in m:return 8
    if name.startswith('dku residence | warm shade through glazing'):return 9
    if re.search(r'glass|glazing|glazed|curtain|sky pane|bay pane|\bpane [0-9]|clear doors|vestibule clear|spandrel|housing_room',name) and not re.search('behind|frame|through',name):return 9
    if 'boxwood' in name:return 10
    if 'concrete' in name or 'facade panels' in name:return 11
    return 0

def recipe(m):
    p=m['pbrMetallicRoughness']
    tex=p.get('baseColorTexture')
    col=[round(v**(1/2.2),5) for v in p.get('baseColorFactor',[1,1,1])[:3]]
    if 'emissiveFactor' in m:col=m['emissiveFactor']
    return [m['name'],classify(m),int(tex is not None),int((tex or {}).get('texCoord',0)),int('normalTexture' in m),*col]

def detail(path):
    # The channels encode mineral aggregate, woven grain and turf. They are
    # scalar fields, sampled in world metres independently of the ortho atlas.
    side=2048
    rng=np.random.default_rng(2603)
    def noise(w,h=None):
        h=h or w
        source=rng.standard_normal(size=(h,w),dtype=np.float32)
        def roll(field,n,axis):
            t=np.arange(side,dtype=np.float32)*(n/side)
            idx=t.astype(np.int32)
            t-=idx
            u=t*t*(3-2*t)
            if axis==0:u=u[:,None]
            return field.take(idx,axis)*(1-u)+field.take((idx+1)%n,axis)*u
        return roll(roll(source,w,1),h,0)
    rock=0.20*noise(11)+.23*noise(39)+.22*noise(128)+.47*noise(497)+.37*noise(997)
    rock+=.31*noise(2048)
    # Quartz inclusions and pits, with a fine lit lip.
    grain=noise(692)
    pits=grain>1.21
    rock-=.88*pits
    rock+=.29*np.roll(pits,(1,-1),axis=(0,1))+.68*(grain<-1.51)
    fines=noise(73,17)*.35+noise(14,93)*.33+noise(18,312)*.51+noise(88,1353)*.32
    turf=noise(18)*.36+noise(85)*.26+noise(436,256)*.31+noise(1008,560)*.52
    # Overlapping blade tips, gently inclined towards the prevailing wind.
    bins=rng.random((side,side),dtype=np.float32)
    for i in range(10):
        tip=np.roll(bins,(i,-int(i*.55)),axis=(0,1))
        turf+=(tip>.968)*(.18+i*.108)-(tip<.024)*(.79-i*.074)
    fields=np.stack([rock,fines,turf],axis=2)
    # Sixteen levels per channel keep storage low. Hardware interpolation
    # and trilinear mip sampling provide intermediate values.
    levels=np.clip(np.rint(7.5+fields*3.6),0,15).astype('uint8')
    Image.fromarray(levels*17).save(path,compress_level=6)

def penumbra(path,g,buf,layout):
    # Fixed orthographic sunlight projection, baked only onto the ground.
    # Use roof triangles instead of rectangular building envelopes so courts
    # and recesses remain bright. No extra shadow-map pass during gameplay.
    w,h=3072,2048
    def array(i):
        a=g['accessors'][i]
        v=g['bufferViews'][a['bufferView']]
        n=3 if a['type']=='VEC3' else 1
        tp=np.dtype({5126:'<f4',5125:'<u4',5123:'<u2',5121:'u1'}[a['componentType']])
        return np.ndarray((a['count'],n),tp,buf,v.get('byteOffset',0)+a.get('byteOffset',0),(v.get('byteStride',tp.itemsize*n),tp.itemsize))
    canvas=Image.new('L',(w,h))
    draw=ImageDraw.Draw(canvas)
    for i in g['scenes'][0]['nodes']:
        node=g['nodes'][i]
        if 'mesh' not in node or 'rotation' in node or 'matrix' in node:continue
        for prim in g['meshes'][node['mesh']]['primitives']:
            pos=array(prim['attributes']['POSITION'])*node.get('scale',[1,1,1])+node.get('translation',[0,0,0])
            # convert.mjs has already applied the library pivot and scale.
            if np.max(pos[:,1])<2.4:continue
            ids=array(prim['indices']).reshape(-1,3) if 'indices' in prim else np.arange(len(pos)).reshape(-1,3)
            projected=(pos[:,[0,2]]-pos[:,1:2]*[.48,.325])*3.5+[w*.5,h*.5]
            tri=projected[ids]
            a=tri[:,1]-tri[:,0]
            b=tri[:,2]-tri[:,0]
            keep=(np.abs(a[:,0]*b[:,1]-a[:,1]*b[:,0])>1.45)&(np.max(pos[ids,1],axis=1)>2.)
            for t in tri[keep]:draw.polygon(t.ravel().tolist(),fill=235)
    foliage=Image.new('L',(w,h))
    brush=ImageDraw.Draw(foliage)
    from fieldwork import ground_contacts
    ground_contacts(brush,layout,w,h)
    for kind,trees in layout.items():
        if kind in ('lantern','pennant') or kind.startswith('bed'):
            for x,y,z,size,heading in trees:
                u=x*3.5+w*.5
                v=z*3.5+h*.5
                if kind.startswith('bed'):
                    dx,dz=3.29*size*np.cos(heading),-3.29*size*np.sin(heading)
                    brush.line((u-dx,v-dz,u+dx,v+dz),fill=159,width=5)
                else:
                    brush.line((u,v,u-5.73*size,v-3.86*size),fill=198,width=2)
            continue
        if not kind.startswith('canopy'):continue
        for x,y,z,size,heading in trees:
            for a in range(11):
                angle=heading+a*2.399
                u=(x+size*(1.48*np.cos(angle)-1.79))*3.5+w*.5
                v=(z+size*(1.31*np.sin(angle)-1.32))*3.5+h*.5
                r=size*(2.86+.66*(a%4))
                brush.ellipse((u-r,v-r*.85,u+r,v+r*.85),fill=154+23*(a%5))
    low=canvas.filter(ImageFilter.GaussianBlur(5.8))
    edge=canvas.filter(ImageFilter.GaussianBlur(1.18))
    leaves=foliage.filter(ImageFilter.GaussianBlur(.84))
    # A fourth channel encodes the union of fixed pools of lantern light.
    # No moving light sources, runtime loop over lamps or extra texture reads.
    pools=np.zeros((h,w),dtype=np.uint8)
    for x,y,z,size,heading in layout['lantern']:
        u=x*3.5+w*.5
        v=z*3.5+h*.5
        r=max(2.0,12.35*size)
        a,b=max(0,int(u-r)),min(w,int(u+r+1))
        c,d=max(0,int(v-r)),min(h,int(v+r+1))
        if b<=a or d<=c:continue
        yy,xx=np.ogrid[c:d,a:b]
        glow=np.maximum(0,1-((yy-v)**2+(xx-u)**2)/r**2)**2
        pools[c:d,a:b]=np.maximum(pools[c:d,a:b],np.rint(255*glow).astype('uint8'))
    Image.merge('RGBA',(edge,low,leaves,Image.fromarray(128+pools//2))).save(path,compress_level=5)

def landings(rules):
    # Visual only. A single batch of entrance mosaics follows the registry,
    # below the sliding thresholds. Higher steps retain their original tops.
    stones=[]
    for door in rules['doors']:
        if not door['active']:continue
        anchor=door['outside']
        x=anchor['east']-.48*door['dx']
        z=-anchor['north']-.48*door['dy']
        stones.append([round(x,5),.023,round(z,5),4.54,.016,4.54])
    rules['scenes']['campus']['boxes']['638c89']=stones

def build(app,pack,rules):
    raw=(app/'campus.bin').read_bytes()
    n=struct.unpack_from('<I',raw,12)[0]
    gltf=json.loads(raw[20:20+n])
    recipes=[recipe(m) for m in gltf['materials']]
    rules['finishes']=recipes
    detail(pack/'weave.png')
    penumbra(pack/'sunprint.png',gltf,memoryview(raw)[28+n:],rules['iris']['campus'])
    landings(rules)
    print('Surface profiles',len(recipes),'materials, 2048 detail and 3072 x 2048 baked light')

def shaders(app,web):
    for key,name in [('grove','lacquer'),('rain','rain')]:
        common=Path('shared/campus/'+key+'.glsl').read_text()
        tag='// DKU_SHARED_'+key.upper()
        for target in (app/(name+'.gdshader'),web/'iris.mjs'):
            template=target.read_text()
            assert template.count(tag)==1
            target.write_text(template.replace(tag,common))
    for key in ('glass','jet','eave'):
        include=Path('shared/campus/'+key+'.glsl').read_text()
        tag='// DKU_SHARED_'+key.upper()
        for target in (app/(key+'.gdshader'),web/'shore.mjs'):
            template=target.read_text()
            assert template.count(tag)==1
            target.write_text(template.replace(tag,include))
    sky=Path('shared/campus/horizon.glsl').read_text()
    for target in (app/'horizon.gdshader',web/'view.mjs'):
        template=target.read_text()
        assert template.count('// DKU_SHARED_HORIZON')==1
        target.write_text(template.replace('// DKU_SHARED_HORIZON',sky))
    common=Path('shared/campus/elements.glsl').read_text()+'\n'+Path('shared/campus/surface.glsl').read_text()
    for target in (app/'surface.gdshader',web/'surface.mjs'):
        template=target.read_text()
        assert template.count('// DKU_SHARED_SURFACE')==1
        target.write_text(template.replace('// DKU_SHARED_SURFACE',common))

if __name__=='__main__':
    path=Path('build/native')
    d=json.loads((path/'public/campus.json').read_text())
    target=Path('build/clear26/design')
    target.mkdir(parents=True,exist_ok=True)
    build(path/'app',target,d)
    (target/'finishes.json').write_text(json.dumps(d['finishes']))
