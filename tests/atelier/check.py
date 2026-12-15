"""Check the same visual contracts on the two independently packaged clients."""
import json, math, struct, zipfile
from pathlib import Path
import numpy as np

release=Path('build/native/release')
with zipfile.ZipFile(release/'DKU-Web-23.zip') as web,zipfile.ZipFile(release/'DKU-Godot-23-project.zip') as app:
    assert web.testzip() is None and app.testzip() is None
    assert {'Start-DKU.cjs','Start-DKU.txt','native/iris.mjs'}<=set(web.namelist())
    assert {'iris.gd','lacquer.gdshader','glow.gdshader','boards.gdshader','contact.gdshader'}<=set(app.namelist())
    assert web.read('native/pack/campus.json')==app.read('pack/campus.json')
    for name in ['iris','people05','cats05']:
        assert web.read('native/pack/'+name+'.bin')==app.read('pack/'+name+'.bin.bytes')
    d=json.loads(web.read('native/pack/campus.json'))
    assert d['contentRevision'].startswith('campus-23-')
    assert set(d['iris'])==set(d['scenes'])
    def model(name):
        blob=web.read('native/pack/'+name+'.bin')
        magic,version,length,head=struct.unpack_from('<4s3I',blob,0)
        assert magic==b'glTF' and version==2 and length==len(blob)
        return json.loads(blob[20:20+head]),blob[head+28:]
    iris,_=model('iris')
    keys={mesh['name'] for mesh in iris['meshes']}
    assert {'farbed0','farbed1','farbed2','farlantern','farseal','farshelf'}<=keys
    for sc,room in d['iris'].items():
        for key,points in room.items():
            assert key in keys
            assert all(len(p)==5 and p[3]>0 and all(map(math.isfinite,p)) for p in points)
    assert sum(len(v) for k,v in d['iris']['campus'].items() if k.startswith('canopy'))>=2054
    cast,buf=model('people05')
    assert d['assets']['people05.bin']['bytes']<37_309_828
    assert d['cast']['people']['05-linyue']['style'][2:5]==['27373a','4c9682','2e3139']
    assert d['cast']['people']['06-wenche']['style'][2:5]==['efe7d7','cf765b','363638']
    names={x['name']:i for i,x in enumerate(cast['nodes'])}
    for mesh in cast['meshes']:
        attrs=mesh['primitives'][0]['attributes']
        def column(key,fmt,n):
            a=cast['accessors'][attrs[key]]
            start=cast['bufferViews'][a['bufferView']]['byteOffset']
            return np.frombuffer(buf,dtype=fmt,count=n*a['count'],offset=start).reshape(-1,n)
        joints=column('JOINTS_0','u1',4)[:,0]
        assert (column('WEIGHTS_0','u1',4).sum(axis=1)==255).all()
        xyz=column('POSITION','<f4',3)
        head=xyz[joints==names['Head']]
        eyes=xyz[joints==names['Eyes']]
        assert 1.65<xyz[:,1].max()<1.76
        assert .30<np.ptp(head[:,0])<.42
        assert .085<np.ptp(eyes[:,0])<.15
        assert 1.50<eyes[:,1].mean()<1.58
        if mesh['name'].startswith(('C000','C004','C005')):
            assert head[:,1].max()/np.ptp(head[:,1])>7.1
    assert min(v[1] for v in d['cast']['clips']['idle']['keys']['Eyes#'])<.1
    assert len(d['cast']['clips']['wave']['keys']['HandR'])>=49
    print('PASS identical client assets,',len(keys),'sculpts,',len(d['iris']),'scenes,',len(cast['meshes']),'adult proportions, precise skin weights, blink and wave')
