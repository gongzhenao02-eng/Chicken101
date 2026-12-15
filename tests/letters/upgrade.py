"""Pass a pre-04 Spring Boot jar. Create only a temporary H2 database."""
import demo,sys,tempfile,hashlib
from pathlib import Path
old=Path(sys.argv[1]).resolve()
new=demo.JAR
assert old.exists() and new.exists() and old!=new
print("Previous jar SHA256",hashlib.sha256(old.read_bytes()).hexdigest())
with tempfile.TemporaryDirectory() as home:
    d=demo.Demo(Path(home)/"upgrade")
    try:
        demo.JAR=old
        d.start()
        d.users()
        created=d.dev.post("desk/notices",{"title":"Existing bulletin","body":"Keep this text","stage":"PUBLISHED"})
        uri="notices/"+created["id"]
        d.reader.put(uri+"/read",{"version":1,"seen":True})
        before=d.reader.call(uri)
        assert before["seen"]
        d.stop()
        demo.JAR=new
        d.start()
        d.users()
        after=d.reader.call(uri)
        for key in ["id","revision","changed_at","seen","fields"]:
            assert before[key]==after[key],key
        assert not d.other.call(uri)["seen"]
        assert d.reader.call("notices/unread-count")==0 and d.other.call("notices/unread-count")==1
        assert len(d.guest.call("notices"))==1 and d.guest.call("events")==[]
        print("PASS old H2 account, announcement, ID, fields, revision, time and per-reader state preserved without demo rows")
    finally:
        d.stop()
