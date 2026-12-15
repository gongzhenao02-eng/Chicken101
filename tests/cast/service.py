"""Validate the Spring resource paths with private local fixtures and a clean WebKit session."""
import sys,json
from pathlib import Path
sys.path.insert(0,'tests/letters')
import demo,capture as c,tempfile
demo.JAR=Path('build/cast/DKU-Journal-05.jar').resolve()
c.out=Path('build/cast/shots')
c.out.mkdir(exist_ok=True,parents=True)
with tempfile.TemporaryDirectory() as tmp:
    d=demo.Demo(Path(tmp)/'batch')
    try:
        d.start()
        assert d.guest.call('events')==[] and d.guest.call('notices')==[]
        d.users()
        items=d.dev.call('official?edit=true')
        keys=[v['id'] for v in items if v['id'].startswith('npc:')]
        assert keys
        c.go(d.origin+'/#notices',1.4)
        c.click('[data-lang=zh]',1)
        c.check("document.querySelectorAll('.wc-guides a').length===3")
        c.route('place/npc:south-guard',1.2)
        c.check("document.querySelector('img[src*=cast]')?.naturalWidth===512")
        c.shot('journal-npc')
        c.click('#identity')
        c.js("const form=document.getElementById('authForm');form.username.value='demo-dev';form.password.value="+json.dumps(d.state['secret'])+";form.requestSubmit()",1.6)
        c.route('settings',1)
        c.js("document.querySelector('.avatars').scrollIntoView({block:'center'})",1)
        c.check("document.querySelectorAll('.avatars img').length===6 && Array.from(document.querySelectorAll('.avatars img')).every(i=>i.naturalWidth===512)")
        c.route('work/'+keys[0],1.3)
        c.js("document.querySelector('img[src*=cast]')?.scrollIntoView({block:'center'})",.8)
        c.check("document.querySelector('img[src*=cast]')?.naturalWidth===512")
        print('PASS authenticated settings with six portraits, public NPC, protected workbench, letters')
        d.seed();d.checks()
    finally:d.stop()
