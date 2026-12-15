"""Whole-application restore using four generated identities on two loopback-only H2 copies."""
from pathlib import Path
import tempfile,sys,subprocess,hashlib,os
sys.path.insert(0,'tests/letters')
import demo
demo.JAR=Path('build/pond/Campus-26.jar').resolve()
with tempfile.TemporaryDirectory() as path:
    root=Path(path)
    old=demo.Demo(root/'source');new=demo.Demo(root/'new')
    try:
        old.start();old.users();old.seed()
        a=old.reader.call('me')
        old.stop()
        def origin():return hashlib.sha256((old.home/'batch04.mv.db').read_bytes()).digest()
        before=origin()
        f=root/'private'
        for cmd,db in [('export',old),('restore',new)]:
            subprocess.run(['bash','tools/db/run.sh',cmd,f,db.home/'batch04'],check=True,env={**os.environ,'DKU_DB_PASSWORD':''})
        assert origin()==before and a['csrf'].encode() not in f.read_bytes() and old.state['secret'].encode() not in f.read_bytes()
        new.state=old.state;new.commit()
        new.start();new.users()
        assert new.reader.call('me')['id']==a['id']
        assert new.dev.call('me')['role']=='DEVELOPER'
        private='channels/'+str(new.state['club'])
        new.owner.call(private)
        new.other.call(private,status=404)
        assert new.guest.call('me')['id']==0
        assert origin()==before
        print('PASS four logins after restore, private channel denial, no CSRF or plaintext test password, source byte-identical')
    finally:
        new.stop();old.stop()
