"""Export the built V35 summer exterior for inspection in a glTF editor.

Run after tools/native/build.py. Preserve instancing through shared glTF
mesh references. No renderer-specific water, characters or gameplay logic.
"""
import gzip
import json
import math
from pathlib import Path
import struct
import sys


def load(path):
    raw = Path(path).read_bytes()
    if raw.startswith(b'\x1f\x8b'):
        raw = gzip.decompress(raw)
    magic, version, length, size, kind = struct.unpack_from('<4sIII4s', raw)
    assert (magic, version, length, kind) == (b'glTF', 2, len(raw), b'JSON')
    doc = json.loads(raw[20:20+size])
    binary = bytearray(raw[28+size:])
    assert len(doc['buffers']) == 1 and len(binary) % 4 == 0
    return doc, binary


def append_meshes(scene, data, path, vertex_material=None):
    doc, binary = load(path)
    assert not doc.get('textures') and not doc.get('extensionsRequired')
    meshes, accessors, views, materials = (len(scene[key]) for key in
                                          ('meshes','accessors','bufferViews','materials'))
    for view in doc['bufferViews']:
        view['byteOffset'] = len(data) + view.get('byteOffset', 0)
    for a in doc['accessors']:
        assert 'sparse' not in a
        a['bufferView'] += views
    for mesh in doc['meshes']:
        for part in mesh['primitives']:
            part['attributes'] = {k: v+accessors for k,v in part['attributes'].items()}
            part['indices'] += accessors
            if 'material' in part:
                part['material'] += materials
            else:
                assert vertex_material is not None
                part['material'] = vertex_material
    for key in ('bufferViews','accessors','materials','meshes'):
        scene[key].extend(doc.get(key, []))
    data.extend(binary)
    return doc, meshes


def export(path):
    pack = Path('build/native/public')
    rules = json.loads((pack/'campus.json').read_bytes())
    scene, data = load('build/native/app/campus.bin')
    nodes = scene['nodes']
    roots = scene['scenes'][scene['scene']]['nodes']
    def keep(idx):
        node = nodes[idx]
        if node['name'] in rules['shore']['replace']:
            return False
        if 'children' in node:
            return any(keep(i) for i in node['children'])
        parts = scene['meshes'][node['mesh']]['primitives']
        return not all(scene['materials'][p['material']]['name'].lower().startswith('canopy')
                       for p in parts)
    roots[:] = [i for i in roots if keep(i)]
    def group(name, items):
        start = len(nodes)
        nodes.extend(items)
        if len(nodes) == start:
            return
        roots.append(len(nodes))
        nodes.append(dict(name=name, children=list(range(start,len(nodes)))))
    shore, base = append_meshes(scene, data, 'shared/campus/shore.bin')
    group('DKU Waterfront', [dict(n,mesh=n['mesh']+base) for n in shore['nodes']
                             if not n['name'].startswith('Lotus_') and n['name']!='Spray'])
    color = len(scene['materials'])
    scene['materials'].append(dict(name='V35 painted surfaces',doubleSided=True,
        pbrMetallicRoughness=dict(metallicFactor=0,roughnessFactor=.72)))
    iris, base = append_meshes(scene, data, pack/'iris.bin', color)
    ids = {m['name']:base+i for i,m in enumerate(iris['meshes'])}
    total = 0
    for name, rows in rules['iris']['campus'].items():
        if name in ('bird','butterfly','duck','petals','ginkgo'):
            continue
        idx = ids[name.replace('canopy','distant')]
        group('DKU '+name, [dict(name=f'{name}.{i:04}',mesh=idx,translation=[x,y,z],
            rotation=[0,math.sin(r/2),0,math.cos(r/2)],scale=[k]*3)
            for i,(x,y,z,k,r) in enumerate(rows)])
        if name.startswith('field'):
            total += len(rows)
    scene['buffers'][0]['byteLength'] = len(data)
    scene['asset']['generator'] = 'Chicken101 / fieldwork35 / '+rules['contentRevision']
    scene['scenes'][0]['name'] = 'DKU | Summer exterior'
    meta = json.dumps(scene,separators=(',',':'),allow_nan=False).encode()
    meta += b' '*(-len(meta)%4)
    with path.open('wb') as f:
        f.write(struct.pack('<4sIII4s',b'glTF',2,28+len(meta)+len(data),len(meta),b'JSON'))
        f.write(meta)
        f.write(struct.pack('<I4s',len(data),b'BIN\0'))
        f.write(data)
    print(path, path.stat().st_size, 'bytes,', total, 'fieldwork instances')


if __name__ == '__main__':
    export(Path(sys.argv[1] if len(sys.argv)>1 else 'build/native/DKU-Campus-35.glb'))
