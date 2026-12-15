import hashlib, tempfile, sys, zipfile
from pathlib import Path
sys.path.insert(0,'tools/native')
from visitor import convert,write_copy

with tempfile.TemporaryDirectory() as temp:
    folder=Path(temp)
    z=folder/'visitor.zip'
    out=folder/'copy.json'
    def build(role='VISITOR',schema=1,bad_hash=False,unexpected=False,door='',legacy=False):
        with zipfile.ZipFile(z,'w') as f:
            files={'save.properties':b'mapVersion=dku-registered-model-v36\nx=1269.5\ny=1188.73\navatar=03-zhenshu\n',
                   'companion.properties':f'role={role}\nschemaVersion={schema}\nfavorite.resource\\:it-help=\\u6D4B\\u8BD5\ndoor={door}\nx=242.2\ny=53.2\n'.encode()}
            if legacy:files["save.properties"]=files["save.properties"].replace(b"03-zhenshu",b"legacy")
            manifest=f'format=DKU25-1\nrole={role}\n'
            for k,v in files.items():
                f.writestr(k,v)
                manifest+=k+'='+('bad' if bad_hash else hashlib.sha256(v).hexdigest())+'\n'
            f.writestr('manifest.properties',manifest)
            if unexpected:f.writestr('../x','bad')
    build()
    old=z.read_bytes()
    save,report=convert(z)
    assert '测试' in save['plans'][0] and save['saved']==['resource:it-help']
    assert write_copy(out,save)=='created' and write_copy(out,save)=='unchanged'
    assert z.read_bytes()==old
    build(legacy=True)
    assert convert(z)[0]['avatar']=='legacy'
    build(door='door:library-east-1ujcrvu')
    assert convert(z)[0]['scene']=='library'
    try:write_copy(out,convert(z)[0])
    except ValueError:pass
    else:raise AssertionError('conflict')
    for kw in [dict(role='PLAYER'),dict(schema=8),dict(bad_hash=True),dict(unexpected=True),dict(door='bad')]:
        build(**kw)
        try:convert(z)
        except ValueError:continue
        raise AssertionError(kw)
    print('Visitor v36/v1: preview, unchanged source, collisions, re-run, indoor, owner, hash, schema and path OK')
