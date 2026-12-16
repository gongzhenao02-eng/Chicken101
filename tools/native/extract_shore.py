"""Rebake optional additions from DKU-Complete-v2-exterior-audited.blend.

Run from the repo root with Blender 5.2, --background --factory-startup
--disable-autoexec <source> --python-exit-code 1 --python tools/native/extract_shore.py
No user script, image, embedded text, interior or lighting rig is exported.
"""
import gzip
import hashlib
import json
from pathlib import Path
import struct
import bpy
import numpy as np

folder = Path('shared/campus')
source = Path(bpy.data.filepath)
upgrades = {
    'WP | Roof, branching structure, and curtain wall': 'Canopy',
    'Phase 1 | Central Waterfront': 'Lotus',
    'Phase 1 | Pavilion Step Terrace': 'Terrace',
    'Water Pavilion | Recessed Terrace Lights': 'Lantern',
    'Phase 1 | Waterfront Seasonal Flowers': 'Marigold',
    'Phase 1 | North bank timber overlooks': 'Quay',
    'Academic Avenue | Library-side Tree Seats': 'Reading',
    'AB East Plaza | Banner streetlights': 'Pennant',
    'Academic Avenue | West entry jet basin': 'Courtyard',
    'Academic Quad | Middle Lawn Edge Lighting': 'LanternSouth',
    'Visitor Center | Arrival sign and grates': 'Arrival',
    'Visitor Center | Pergola Rafters and Joints': 'Pergola',
    'Sports Complex | East plaza fountain finish': 'Fountain',
    'Athletics | Football goal frames and nets': 'Pitch',
    'Athletics | North Tennis Court v2': 'NorthCourt',
    'Athletics | South Tennis Court Detail': 'SouthCourt',
    'Administration | West entry glazing and side canopy': 'Portico',
    'IB | North atrium curtain wall and soffit': 'Atrium',
    'IB | East laboratory portal detail': 'Laboratory',
    'CC | Projecting Hall Facade v2': 'Guest',
    'CC | North Return Cornice and Bays': 'Cornice',
    'CC | Pond Guest Wing Framed Bays': 'Wing',
    '15A | Splayed stainless courtyard supports': 'Colonnade',
    '15B | Red cube cassette cladding': 'Carmine',
    '15A | Red bay soffit and downlights': 'Soffit',
    'WDR | North gable curtain wall v2': 'Gable',
    'DKO | Five-meter dome': 'Observatory',
    'DKO | Lawn and stone path': 'Meridian',
    '05   /   Architectural revisions': 'Rails',
    '00   EXTERIOR   |   Gallery revisions': 'Gallery',
}
# Never put two versions of the same building or scene on top of one another.
replace = ['Branching arcade frames', 'Four scalloped roof bays', 'Glazed enclosure', 'Window muntins']
with open('dku-online/assets/dku-campus.glb','rb') as f:
    f.seek(12)
    length,_ = struct.unpack('<II',f.read(8))
    original = {x.get('name') for x in json.loads(f.read(length))['nodes']}
assert set(replace) <= original
assert all(name in bpy.data.collections for name in upgrades)
layers,counts = {},{}
def pigment(m):
    if not m:
        return [.5,.5,.5]
    name = m.name.lower()
    for word,colour in [('pink tip','ff7e9a'),('pink light','ffd2c4'),('pink outer','ef6488'),
                        ('leaf jade','338575'),('leaf cool','407970'),('leaf young','80ae63'),
                        ('seed yellow','ffb62f'),('curtain glazing','5397ab'),
                        ('white structural','fff5df'),('recessed cove','ffe599'),
                        ('spray','bbebf5'),('droplet','b2e1fb'),('water surface','57b9c2'),('cool reflective','399cb0'),
                        ('aerated white','b2eff2'),('zinc panel','678699')]:
        if word in name:
            return [(v/255)**2.2 for v in bytes.fromhex(colour)]
    c = m.diffuse_color
    if m.node_tree:
        shader = next((v for v in m.node_tree.nodes if v.type=='BSDF_PRINCIPLED'),None)
        if shader:
            c = shader.inputs['Base Color'].default_value
    return np.clip(c[:3],.012,.94)

def collect(o,zone):
    if o.type!='MESH' or o.name in original or o.hide_render:
        return
    if zone=='Terrace' and 'Young trees' in o.name:
        return  # replaced by wind-reactive trees in the base game
    if zone=='Marigold' and o.name.split(' | ')[1] not in ('01','03','05','07'):
        return
    if zone=='Gallery':
        prefix=o.name.split('  /')[0]
        if prefix not in ('CCT','IB','LIB','SPC'):
            return
        zone=prefix+'Trim'
    if zone=='Fountain' and ('Reflective water' in o.name or 'plumes' in o.name or 'droplets' in o.name):
        zone='Pool' if 'Reflective' in o.name else 'Spray'
    if zone=='Rails':
        zone+=o.name[:3]
    if zone=='Lotus' and 'coping' in o.name:
        zone='Coping'
    if zone in ('NorthCourt','SouthCourt','Pitch') and any(x in o.name.lower() for x in ('mesh','cutout','net grid','net plane')):
        return
    if zone=='Meridian' and any(x in o.name.lower() for x in ('lawn','turf','grass')):
        return
    mesh=o.data
    tri=mesh.loop_triangles
    if not tri:
        return
    counts[zone]=counts.get(zone,0)+1
    a=np.array(o.matrix_world,dtype=np.float64)[[0,2,1]]
    a[2]*=-1
    if zone=='LIBTrim':
        pivot=np.array([81.47814195100182,0,52.06012061423908])
        a*=.94
        a[:,3]+=pivot*.06
    def prop(seq,name,size,dtype):
        values=np.empty(len(seq)*size,dtype=dtype)
        seq.foreach_get(name,values)
        return values.reshape(-1,size)
    verts=prop(mesh.vertices,'co',3,'f')
    indices=prop(tri,'vertices',3,'i')
    if np.linalg.det(a[:,:3])<0:
        indices=indices[:,[2,1,0]]
    points=verts@a[:,:3].T+a[:,3]
    v=points[indices]
    n=np.cross(v[:,1]-v[:,0],v[:,2]-v[:,0])
    area=np.linalg.norm(n,axis=1)
    norm=n/np.maximum(area[:,None],1e-14)
    palette=np.array([pigment(m) for m in mesh.materials] or [[.4,.4,.4]])
    colours=palette[prop(tri,'material_index',1,'i')[:,0]]
    keep=area>1.e-7
    if zone=='Canopy' and ('glazing' in o.name.lower() or 'infills' in o.name.lower()) and 'Granite' not in o.name:
        zone='PavilionGlass'
    elif zone=='Canopy' and 'Raised standing' in o.name:
        zone='Seams'
    elif zone=='Canopy' and 'standing-seam roof sheets' in o.name:
        zone='Zinc'
    if zone in ('Lotus','Marigold'):
        # Fine plant details are culled in patches, never as a whole lake.
        cells=np.floor(v.mean(axis=1)[:,[0,2]]/34.).astype(int)
        for i,j in np.unique(cells,axis=0):
            use=keep & (cells[:,0]==i) & (cells[:,1]==j)
            if np.any(use):
                layers.setdefault(f'{zone}_{i}_{j}',[]).append((v[use],norm[use],colours[use]))
    elif np.any(keep):
        layers.setdefault(zone,[]).append((v[keep],norm[keep],colours[keep]))

for group,name in upgrades.items():
    for obj in sorted(bpy.data.collections[group].objects,key=lambda x:x.name):
        collect(obj,name)

glb=dict(asset=dict(version='2.0',generator='DKU Online · Waterfront study'),scene=0,
         scenes=[dict(nodes=[])],nodes=[],meshes=[],accessors=[],bufferViews=[],materials=[])
for name,opacity in [('Mineral',1),('TealGlass',.80),('Pearl',1)]:
    mat=dict(name=name,doubleSided=True,pbrMetallicRoughness=dict(
        baseColorFactor=[1,1,1,opacity],metallicFactor=.03,roughnessFactor=.67 if opacity==1 else .26))
    if opacity<1:
        mat['alphaMode']='BLEND'
    if name=='Pearl':
        mat['emissiveFactor']=[.64,.38,.09]
    glb['materials'].append(mat)
data=bytearray()
def stream(arr,kind,t,**extra):
    glb['accessors'].append(dict(bufferView=len(glb['bufferViews']),componentType=kind,
                             type=t,count=len(arr),**extra))
    glb['bufferViews'].append(dict(buffer=0,byteOffset=len(data),byteLength=arr.nbytes))
    data.extend(arr.tobytes())
    data.extend(bytes(-len(data)%4))
    return len(glb['accessors'])-1

budget={}
for key,parts in sorted(layers.items()):
    v,n,col=[np.concatenate(seq,axis=0) for seq in zip(*parts)]
    # Flat architectural facets preserve edges. Merge shared vertices inside
    # each material batch. Submillimetre rounding saves bytes in gzip.
    p=v.reshape(-1,3).round(4)
    normal=np.repeat(n.round(4),3,axis=0)
    c=np.repeat(col,3,axis=0)
    c*=(.81+.19*np.clip(p[:,1:2]*.9,0,1))
    colour=np.clip(c*255+.5,1,255).astype('u1')
    vertices=np.hstack([p,normal,colour]).astype('<f4')
    _,select,idx=np.unique(vertices.view('V36').ravel(),return_index=True,return_inverse=True)
    p=p[select].astype('<f4')
    normal=normal[select].astype('<f4')
    colour=np.column_stack([colour[select],np.full(len(select),255,'u1')])
    attr=dict(POSITION=stream(p,5126,'VEC3',min=p.min(0).tolist(),max=p.max(0).tolist()),
              NORMAL=stream(normal,5126,'VEC3'),COLOR_0=stream(colour,5121,'VEC4',normalized=True))
    small=len(p)<65535
    faces=stream(idx.astype('<u2' if small else '<u4'),5123 if small else 5125,'SCALAR')
    mat=1 if key=='PavilionGlass' else (2 if key=='Lantern' else 0)
    glb['scenes'][0]['nodes'].append(len(glb['nodes']))
    glb['nodes'].append(dict(name=key,mesh=len(glb['meshes'])))
    glb['meshes'].append(dict(name=key,primitives=[dict(attributes=attr,indices=faces,material=mat)]))
    budget[key]=len(v)
glb['buffers']=[dict(byteLength=len(data))]
head=json.dumps(glb,separators=(',',':')).encode()
head+=b' '*(-len(head)%4)
raw=struct.pack('<4sIII4s',b'glTF',2,28+len(head)+len(data),len(head),b'JSON')+head+struct.pack('<II',len(data),0x004e4942)+data
payload=gzip.compress(raw,compresslevel=6,mtime=0)
(folder/'shore.bin').write_bytes(payload)
digest=lambda b:hashlib.sha256(b).hexdigest()
manifest=dict(source=source.name,sourceHash=digest(source.read_bytes()),sha256=digest(payload),
              raw=len(raw),triangles=sum(budget.values()),batches=budget,objects=counts,replace=replace)
(folder/'shore.json').write_text(json.dumps(manifest,indent=2,ensure_ascii=False)+'\n')
print('Shore export',sum(counts.values()),len(budget),sum(budget.values()),len(payload),len(raw))
