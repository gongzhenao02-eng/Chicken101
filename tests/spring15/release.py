"""Smoke-test the delivered plain loopback server without fixture flags."""
from pathlib import Path
import tempfile,subprocess,urllib.request as http,time,json,socket,zipfile
out=Path('build/spring15')
jar=(out/'Campus-15.jar').resolve()
with zipfile.ZipFile(jar) as j, zipfile.ZipFile('build/native/release/DKU-Web-15.zip') as w:
    assert not j.testzip() and not w.testzip()
    for path in w.namelist():
        if path.startswith(('native/','vendor/','assets/')):
            assert w.read(path)==j.read('BOOT-INF/classes/static/'+path),path
    print('PASS combined distribution matches web bundle',flush=True)
with tempfile.TemporaryDirectory() as tmp:
    with socket.socket() as sock:
        sock.bind(('127.0.0.1',0))
        port=sock.getsockname()[1]
    p=subprocess.Popen(['java','-jar',str(jar),'--server.port='+str(port)],cwd=tmp,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
    try:
        def get(k):
            with http.urlopen('http://127.0.0.1:'+str(port)+k,timeout=10) as r:
                assert r.status==200
                return r.read()
        for i in range(120):
            if p.poll() is not None:raise RuntimeError('Server quit')
            try:get('/');break
            except OSError:time.sleep(.5)
        assert not json.loads(get('/api/hosts'))['hosts']
        assert not json.loads(get('/api/me')).get('id')
        for path in ['/social.html','/social-live.js','/social-live.css','/rooms.html','/journal/life.js','/journal/services.json','/journal/language/finder.js','/native/index.html','/native/main.mjs','/native/route.mjs','/native/design/finder.js','/vendor/GLTFLoader.js']:
            assert len(get(path))>100
        d=json.loads(get('/native/pack/campus.json'))
        assert d['finder']==json.loads(get('/journal/finder-index.json'))
        print('PASS clean loopback boot, guest, zero hosts, web modules, identical journal search')
    finally:
        p.terminate();p.wait(25)
