from pathlib import Path
import sys,tempfile,json,os
sys.path.insert(0,'tests/letters')
import demo,capture as c
demo.JAR=Path('build/journey/DKU-Journal-09.jar').resolve()
c.out=Path('build/journey/shots');c.out.mkdir(parents=True,exist_ok=True)
def until(expr):
    for _ in range(80):
        c.js("document.title=("+expr+")?'Done':'Wait'",.25)
        if c.title()==b'Done':return
    c.js("document.title=document.body.innerText.slice(0,155)",.6)
    raise AssertionError((expr,c.title()))
with tempfile.TemporaryDirectory() as tmp:
    d=demo.Demo(Path(tmp)/'db')
    try:
        d.start()
        d.guest.post('register',dict(username='demo-reader',nickname='Reader',password=d.state['secret']))
        c.size(1270,840);c.go(d.origin+'/#notices',1.7)
        c.click('[data-lang=zh]',1.1);c.click('#identity')
        c.js("const f=document.getElementById('authForm');f.username.value='demo-reader';f.password.value="+json.dumps(d.state['secret'])+";f.requestSubmit()",1.8)
        c.route("settings",1.6)
        until("!!document.querySelector('a[href*=mine]')")
        c.shot('settings-zh')
        c.go(d.origin+'/native/index.html#mine',1.5)
        c.js("document.querySelector('[data-lang=zh]')?.click()",1)
        until("!!document.querySelector('[data-mine=logout]')")
        c.js("const fields=document.querySelectorAll('.myCampus input');fields[0].value='Willow';fields[1].value="+json.dumps(d.state['secret'])+";document.querySelector('[data-mine=create]').click()",1)
        until("!!document.querySelector('[data-mine=bind]')")
        c.click('[data-mine=bind]',1.2)
        until("!!document.querySelector('[data-mine=preview]')")
        c.shot('my-campus-zh')
        c.size(390,844)
        c.click('#language',1)
        until("!!document.querySelector('[data-mine=preview]')")
        c.shot('my-campus-en-mobile')
        c.check("document.querySelector('dialog').scrollWidth<=document.querySelector('dialog').clientWidth+1")
        c.click('[data-mine=logout]',1)
        c.js('history.back()',1.2)
        c.check("!document.querySelector('[data-mine=unlink]') && !document.querySelector('#entrance-review')")
        print('PASS Spring UI settings, session, local creation and binding, language, logout back',flush=True)
    finally:d.stop()
