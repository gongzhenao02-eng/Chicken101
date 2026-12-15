"""Verify that each packaged release keeps the two clients visually and structurally aligned."""
import sys, json, math, struct, zipfile
from pathlib import Path
import numpy as np

edition=sys.argv[1] if len(sys.argv)>1 else '24'
assert edition in ('24','25','26')
release=Path('build/native/release')
with zipfile.ZipFile(release/f'DKU-Web-{edition}.zip') as web, zipfile.ZipFile(release/f'DKU-Godot-{edition}-project.zip') as app:
    assert web.testzip() is None and app.testzip() is None
    assert {'Start-DKU.cjs','Start-DKU.txt','native/iris.mjs'}<=set(web.namelist())
    assert {'iris.gd','aura.gdshader','lacquer.gdshader','glow.gdshader','boards.gdshader','contact.gdshader'}<=set(app.namelist())
    assert web.read('native/pack/campus.json')==app.read('pack/campus.json')
    for name in ['iris','people05','cats05']:
        assert web.read('native/pack/'+name+'.bin')==app.read('pack/'+name+'.bin.bytes')
    data=json.loads(web.read('native/pack/campus.json'))
    assert data['contentRevision'].startswith(f'campus-{edition}-')
    assert set(data['iris'])==set(data['scenes'])

    if edition=='26':
        import hashlib
        for file, size in [('weave.png',[2048,2048]),('sunprint.png',[3072,2048])]:
            image=web.read('native/pack/'+file)
            assert image==app.read('pack/'+file+'.bytes')
            assert hashlib.sha256(image).hexdigest()==data['assets'][file]['sha256']
            assert data['assets'][file]['pixels']==size
        source=Path('shared/campus/surface.glsl').read_bytes()
        assert source in app.read('surface.gdshader') and source in web.read('native/surface.mjs')
        assert len(data['finishes'])==289 and len(data['scenes']['campus']['boxes']['638c89'])==sum(1 for d in data['doors'] if d['active'])
        assert all(len(item)==8 and -1<=item[1]<=11 for item in data['finishes'])
        assert sum(1 for x in data['finishes'] if x[1]==1 and x[4])==2
        assert 'locator.gdshader' in app.namelist()
        print('PASS surface shader, door landings, material table and texture parity')

    def model(name):
        blob=web.read('native/pack/'+name+'.bin')
        magic,version,length,head=struct.unpack_from('<4s3I',blob,0)
        assert magic==b'glTF' and version==2 and length==len(blob)
        return json.loads(blob[20:20+head]),blob[head+28:]

    iris,_=model('iris')
    keys={mesh['name'] for mesh in iris['meshes']}
    assert {'farbed0','farbed1','farbed2','farlantern','farseal','farshelf'}<=keys
    for room in data['iris'].values():
        for key,points in room.items():
            assert key in keys
            assert all(len(p)==5 and p[3]>0 and all(map(math.isfinite,p)) for p in points)
    assert sum(len(v) for k,v in data['iris']['campus'].items() if k.startswith('canopy'))>=2054

    cast,buf=model('people05')
    assert data['assets']['people05.bin']['bytes']<37_309_828
    assert data['cast']['people']['05-linyue']['style'][2:5]==['27373a','4c9682','2e3139']
    assert data['cast']['people']['06-wenche']['style'][2:5]==['efe7d7','cf765b','363638']
    names={node['name']:i for i,node in enumerate(cast['nodes'])}
    flowing=set()
    if edition!='24':
        assert len(cast['skins'][0]['joints'])==30 and 'HairTail' in names
        assert len(data['avatars'])==7 and len(data['cast']['people'])==112
        for identifier in [*data['avatars'],'magnolia']:
            assert web.read('native/pack/'+identifier+'.png')==app.read('pack/'+identifier+'.png.bytes')
    for mesh in cast['meshes']:
        attrs=mesh['primitives'][0]['attributes']
        def column(key,fmt,n):
            accessor=cast['accessors'][attrs[key]]
            start=cast['bufferViews'][accessor['bufferView']]['byteOffset']
            return np.frombuffer(buf,dtype=fmt,count=n*accessor['count'],offset=start).reshape(-1,n)
        joints=column('JOINTS_0','u1',4)[:,0]
        assert (column('WEIGHTS_0','u1',4).sum(axis=1)==255).all()
        xyz=column('POSITION','<f4',3)
        head=xyz[joints==names['Head']]
        eyes=xyz[joints==names['Eyes']]
        if edition!='24':
            # Tall buns, hats and long braids extend beyond the face itself.
            assert 1.73<xyz[:,1].max()<1.85
            assert .21<np.ptp(head[:,0])<.29
            assert .11<np.ptp(eyes[:,0])<.14
            assert 1.58<eyes[:,1].mean()<1.61
            assert np.min(abs(head[:,1]-1.469))<.0001   # chin
            if np.any((column('JOINTS_0','u1',4)==names['HairTail']) & (column('WEIGHTS_0','u1',4)>0)):
                flowing.add(mesh['name'][:4])
            continue
        assert 1.65<xyz[:,1].max()<1.76
        assert .30<np.ptp(head[:,0])<.42
        assert .085<np.ptp(eyes[:,0])<.15
        assert 1.50<eyes[:,1].mean()<1.58
        if mesh['name'].startswith(('C000','C004','C005')):
            assert head[:,1].max()/np.ptp(head[:,1])>7.1
    if edition!='24':
        assert {'C000','C001','C003'}<=flowing and len(flowing)>12, flowing
        assert 'HairTail' in data['cast']['clips']['walk']['keys']
    assert min(v[1] for v in data['cast']['clips']['idle']['keys']['Eyes#'])<.1
    assert len(data['cast']['clips']['wave']['keys']['HandR'])>=49
    print(f'PASS release {edition} parity:',len(keys),'sculpts,',len(data['iris']),'scenes,',len(cast['meshes']),'young-adult proportions, aura shader, precise skin weights and gestures')
