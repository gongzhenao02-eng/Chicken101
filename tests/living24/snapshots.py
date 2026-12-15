"""Capture the functional Living Campus surfaces from the packaged Web client."""
import json, os, pathlib, re, subprocess, sys, tempfile, urllib.request, zipfile

sys.path.insert(0,'tests/letters')
import capture as c

out=pathlib.Path('build/art24/stage3')
out.mkdir(parents=True,exist_ok=True)
c.out=out

def wait(test,steps=160):
    for _ in range(steps):
        c.js("document.title=("+test+")?'ok':'loading'",.18)
        if c.title()==b'ok':return
    raise AssertionError((test,c.title()))

package=os.environ.get('LIVING_PACKAGE','build/native/release/DKU-Web-24.zip')
with tempfile.TemporaryDirectory() as root:
    with zipfile.ZipFile(package) as z:
        assert z.testzip() is None
        z.extractall(root)
    match=re.search(rb'loopbackPorts":\[([0-9]+)',pathlib.Path('/proc/1/cmdline').read_bytes())
    port=int(match.group(1)) if match else 4173
    env={**os.environ,'DKU_PORT':str(port)}
    process=subprocess.Popen(['node','Start-DKU.cjs'],cwd=root,stdout=subprocess.PIPE,text=True,env=env)
    try:
        url='http://127.0.0.1:%d/native/'%port
        assert url in process.stdout.readline()
        with urllib.request.urlopen(url+'main.mjs') as response:assert response.headers.get_content_type()=='text/javascript'
        c.size(1280,800);c.go(url)
        wait("document.querySelector('[data-lang=zh]')")
        c.click('[data-lang=zh]')
        wait("document.querySelector('[data-semantic=start]')")
        c.click('[data-semantic=start]')
        wait("!document.querySelector('#fieldbook').hidden && document.querySelector('#world').width>innerWidth")
        c.js("window.tap=code=>{window.dispatchEvent(new KeyboardEvent('keydown',{code,bubbles:true}));window.dispatchEvent(new KeyboardEvent('keyup',{code,bubbles:true}))};tap('Escape')",.7)
        wait("document.querySelector('dialog[data-page=today]')?.open")
        c.shot('05-today')
        c.js("Array.from(document.querySelectorAll('article button')).find(b=>b.textContent===CampusLocale.t('ui.action.tasks')).click()",.6)
        wait("document.querySelector('dialog[data-page=tasks]')?.open")
        c.shot('06-journeys')
        c.js("document.querySelector('#close').click();document.querySelector('#close').click()",.5)
        c.js("tap('KeyM')",.6)
        wait("document.querySelector('dialog[data-page=map]')?.open")
        c.shot('07-map')
        c.js("while(document.querySelector('dialog[open]'))document.querySelector('#close').click();document.querySelector('#fieldbook [data-action=community]').click()",.7)
        wait("document.querySelector('dialog[data-page=community]')?.open")
        c.shot('08-community')
        c.size(390,844)
        c.shot('09-community-mobile')
        c.js("document.querySelector('#close').click();tap('Escape')",.6)
        wait("document.querySelector('dialog[data-page=today]')?.open")
        c.shot('10-today-mobile')
        print('PASS today, journeys, route map and community at desktop and mobile sizes')
    finally:
        process.terminate();process.wait(timeout=10)
