"""Developer to regular member in the same isolated WebKit view."""
from pathlib import Path
import sys,tempfile,json
sys.path.insert(0,'tests/letters')
import demo,capture as c
demo.JAR=Path('build/journey/DKU-Journal-09.jar').resolve()
def until(expr):
    for _ in range(45):
        c.js("document.title=("+expr+")?'Verified':'Waiting'",.25)
        if c.title()==b'Verified':return
    raise AssertionError(expr)
def login(user):
    c.click('#identity')
    until("!!document.getElementById('authForm').closest('dialog[open]')")
    c.js("{const f=document.getElementById('authForm');f.username.value='demo-"+user+"';f.password.value="+json.dumps(d.state['secret'])+";f.requestSubmit()}",1.6)
    until("!document.getElementById('authForm').closest('dialog[open]')")
with tempfile.TemporaryDirectory() as tmp:
    d=demo.Demo(Path(tmp)/'db')
    try:
        d.start();d.users()
        c.size(1280,800);c.go(d.origin+'/#notices',1.8);c.click('[data-lang=zh]',1)
        login('dev')
        c.route('work',1.5)
        edit="Array.from(document.querySelectorAll('button')).find(x=>x.textContent===CampusLocale.t('door.edit'))"
        until("!!"+edit)
        c.js(edit+".click()",1.4)
        until("!!document.querySelector('#entrance-review')")
        c.click('#identity',1.6)
        c.js("Array.from(document.querySelectorAll('button')).find(x=>x.textContent===CampusLocale.t('online.f058d2685')).click()",1.7)
        until("location.hash==='#today'")
        login('reader')
        c.js("history.back()",1.2)
        c.js("history.back()",1.2)
        c.route('work',1.2)
        c.js("fetch('/api/entrance-review').then(r=>window.reviewStatus=r.status)",.5)
        until("window.reviewStatus===403 && !document.querySelector('#entrance-review') && !"+edit)
        print("PASS WebKit developer to reader, history and direct work link, review API denied")
    finally:d.stop()
