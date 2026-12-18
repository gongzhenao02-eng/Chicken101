"""Check standalone and split studio files without starting either client."""
from pathlib import Path
import json
import struct
import sys
import tempfile
import subprocess
import numpy as np

project = Path(__file__).resolve().parents[2]
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run([sys.executable,str(project/'tools/native/export52.py'),tmp,'--split'],check=True)
    files = sorted(Path(tmp).glob('*.glb'))
    assert len(files)==8
    centres = {}
    for file in files:
        buf = file.read_bytes()
        magic,version,size,n,kind = struct.unpack_from('<4s4I',buf)
        assert magic==b'glTF' and version==2 and size==len(buf) and kind==0x4e4f534a
        g = json.loads(buf[20:20+n])
        assert len(buf)-28-n==g['buffers'][0]['byteLength']
        o = g['scenes'][0]['extras']['originMetres']
        def read(i,typ):
            a = g['accessors'][i]
            b = g['bufferViews'][a['bufferView']]
            return np.frombuffer(buf,typ,b['byteLength']//np.dtype(typ).itemsize,28+n+b['byteOffset'])
        for node in g['nodes']:
            name = node['name']
            prim, = g['meshes'][node['mesh']]['primitives']
            xyz = read(prim['attributes']['POSITION'],'<f4').reshape(-1,3)
            indices = read(prim['indices'],'<u2')
            assert len(indices)%3==0 and indices.max()<len(xyz) and np.isfinite(xyz).all()
            if name=='fwCloud':
                norm = read(prim['attributes']['NORMAL'],'<f4').reshape(-1,3)
                assert xyz.shape==norm.shape and np.allclose(np.linalg.norm(norm,axis=1),1)
            delta = np.array(node['translation'])+o
            assert np.allclose(delta,node['extras']['centerMetres'])
            centres.setdefault(name,[]).append(delta)
    assert len(centres)==23
    for key,values in centres.items():
        assert len(values)==2 and np.allclose(*values),key
print('PASS 23 independent meshes, 8 glTF containers, seven reversible local origins')
