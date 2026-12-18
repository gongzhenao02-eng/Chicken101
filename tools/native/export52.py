"""Export the photographed additions, with or without the full campus build."""
import argparse
import json
import math
from pathlib import Path
import struct
import sys
import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1]/'cast'))
from bloom import Sculpture
from survey_parts52 import cloud, lawn_sign
import alignment52

# Mesh keys are stable in the game, Godot and Blender. Each optional
# close-up is translated to the origin without changing its scale.
SETS = {
    'North': ['NorthBasin','StillWater','Arcade'],
    'Field': ['Cloud','Note','52Lawn','52Graduate','52Single','52BedE','52BedW'],
    'Residence': ['C','CLeft','CRight'],
    'End': ['End','EndBed'],
    'Arcade': ['Return','Soffit','Lip0','Lip1','Lip2'],
    'Steps': ['Stairs'],
    'Recess': ['Shadow','Side']
}

def generate():
    layers = {}
    # These are overlays on existing planting in the game. The exported
    # file includes only the geometries made in this pass.
    flat = {key:[] for key in ('fwCloud','fwNote','fwSeatEdge','fw43SeatPlinth',
        'fwCloudWalk','v40Wetland','fwBorder0','fw43Root0','fw43Slot','fwLime')}
    flat.update({'canopy'+str(i):[] for i in range(7)})
    data = {'vegetation38':{}}
    def put(name,model,x,z,grade):
        assert name not in layers
        v,c,f = model.shade()
        centre = np.array([x,0,z])
        layers[name] = (v-centre,c,f,centre,0.,1.,grade)
    alignment52.install(Sculpture,put,flat,data)
    stone = Sculpture()
    cloud(stone)
    for name,model in [('fwCloud',stone),('fwNote',lawn_sign(Sculpture))]:
        x,y,z,k,yaw = flat[name][0]
        v,c,f = model.shade()
        layers[name] = (v,c,f,np.array([x,y,z]),yaw,k,24)
    return layers,data['alignment52']

def export(path,items,fronts,recenter=False):
    blob = bytearray()
    doc = dict(asset={'version':'2.0','generator':'DKU Online / survey 52'},
               scene=0, scenes=[dict(nodes=[])], nodes=[], meshes=[],
               materials=[], bufferViews=[], accessors=[])
    def view(values,kind,typ,fmt,position=False):
        arr = np.asarray(values,dtype=fmt)
        offset = len(blob)
        blob.extend(arr.tobytes())
        buf = dict(buffer=0,byteOffset=offset,byteLength=arr.nbytes,
                   target=34963 if kind=='SCALAR' else 34962)
        doc['bufferViews'].append(buf)
        blob.extend(bytes(-len(blob)%4))
        info = dict(bufferView=len(doc['bufferViews'])-1,
                    componentType=typ,count=len(arr),type=kind)
        if typ==5121:info['normalized']=True
        if position:info.update(min=arr.min(0).tolist(),max=arr.max(0).tolist())
        doc['accessors'].append(info)
        return len(doc['accessors'])-1

    origin = next(iter(items.values()))[3]*[1,0,1] if recenter else np.zeros(3)
    doc['scenes'][0]['extras'] = dict(originMetres=origin.tolist(),coordinateSystem='+X east, +Y up, +Z south')
    for i,(key,(v,c,f,base,yaw,scale,grade)) in enumerate(items.items()):
        assert np.isfinite(v).all() and 0<=f.min()<=f.max()<len(v)<65536
        spec = {'metallicFactor':.025,'roughnessFactor':.72}
        attr = {'POSITION':view(v,'VEC3',5126,'<f4',True)}
        if key=='fwCloud':
            # The game passes normals via COLOR_0. Convert to real normals
            # for standard PBR importers and keep the ivory colour neutral.
            n = 2*c-1
            n /= np.linalg.norm(n,axis=1)[:,None]
            attr['NORMAL'] = view(n,'VEC3',5126,'<f4')
            spec.update(baseColorFactor=[.88,.88,.84,1],roughnessFactor=.48)
        else:
            attr['COLOR_0'] = view(np.round(255*np.c_[c,np.ones(len(c))]),'VEC4',5121,'u1')
        if key=='fw52StillWater':spec.update(roughnessFactor=.15,metallicFactor=.23)
        doc['materials'].append(dict(name=key, doubleSided=True, pbrMetallicRoughness=spec))
        prim = dict(attributes=attr,indices=view(f.reshape(-1),'SCALAR',5123,'<u2'),material=i)
        doc['meshes'].append(dict(name=key,primitives=[prim]))
        extra = dict(centerMetres=base.tolist(), profile=grade)
        if key[4:] in fronts:extra.update(fronts[key[4:]])
        doc['nodes'].append(dict(name=key,mesh=i,translation=(base-origin).tolist(),extras=extra,
            rotation=[0,math.sin(yaw/2),0,math.cos(yaw/2)],scale=[scale]*3))
        doc['scenes'][0]['nodes'].append(i)
    doc['buffers'] = [dict(byteLength=len(blob))]
    h = json.dumps(doc,separators=(',',':'),allow_nan=False).encode()
    h += b' '*(-len(h)%4)
    path.parent.mkdir(exist_ok=True,parents=True)
    path.write_bytes(struct.pack('<4s4I',b'glTF',2,28+len(h)+len(blob),len(h),0x4e4f534a)
                     +h+struct.pack('<2I',len(blob),0x004e4942)+blob)

def main():
    opts = argparse.ArgumentParser(description=__doc__)
    opts.add_argument('destination',type=Path,nargs='?',default=Path('build/study52'))
    opts.add_argument('--split',action='store_true',help='also export seven recentered details')
    args = opts.parse_args()
    layers,meta = generate()
    export(args.destination/'DKU-V52.glb',layers,meta['fronts'])
    if args.split:
        seen = set()
        for name,labels in SETS.items():
            keys = [('fw' if s in ('Cloud','Note') or s.startswith('52') else 'fw52')+s for s in labels]
            assert not seen.intersection(keys)
            seen.update(keys)
            export(args.destination/('DKU-V52-'+name+'.glb'),
                   {k:layers[k] for k in keys},meta['fronts'],True)
        assert seen==set(layers)
    (args.destination/'alignment.json').write_text(json.dumps(meta,indent=2)+'\n')
    print(len(layers),'meshes,',sum(len(m[2]) for m in layers.values()),'triangles')

if __name__=='__main__':
    main()
