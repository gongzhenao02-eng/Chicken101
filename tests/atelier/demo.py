"""Photograph the unmodified, packaged Web edition with input events only."""
import sys, pathlib, subprocess, tempfile, zipfile, json, urllib.request, os, re
sys.path.insert(0,'tests/letters')
import capture as c
out=pathlib.Path('build/atelier/shots')
out.mkdir(exist_ok=True,parents=True)
c.out=out
def wait(test,steps=160):
    for i in range(steps):
        c.js("document.title=("+test+")?'ok':'loading'",.19)
        if c.title()==b'ok':return
    raise AssertionError((test,c.title()))

with tempfile.TemporaryDirectory() as root:
    with zipfile.ZipFile('build/native/release/DKU-Web-23.zip') as z:
        assert z.testzip() is None
        z.extractall(root)
    match=re.search(rb'loopbackPorts":\[([0-9]+)',pathlib.Path('/proc/1/cmdline').read_bytes())
    port=int(match.group(1)) if match else 4173
    env={**os.environ,'DKU_PORT':str(port)}
    proc=subprocess.Popen(['node','Start-DKU.cjs'],cwd=root,stdout=subprocess.PIPE,text=True,env=env)
    try:
        url='http://127.0.0.1:%d/native/'%port
        assert url in proc.stdout.readline()
        with urllib.request.urlopen(url+'view.mjs') as r:assert r.headers.get_content_type()=='text/javascript'
        c.size(1280,800)
        c.go(url)
        wait("document.querySelector('[data-lang=zh]')")
        c.click('[data-lang=zh]')
        wait("document.querySelector('[data-semantic=start]')")
        c.wait(5)
        c.shot('welcome-23')
        c.click('[data-semantic=start]')
        wait("document.getElementById('head').textContent.includes('离线包已校验')")
        c.js("""window.down=code=>window.dispatchEvent(new KeyboardEvent('keydown',{code,bubbles:true}));
        window.up=code=>window.dispatchEvent(new KeyboardEvent('keyup',{code,bubbles:true}));
        window.tap=code=>{down(code);up(code)};
        window.press=key=>Array.from(document.querySelectorAll("article button")).find(b=>b.textContent===CampusLocale.t(key)).click();
        window.pose=key=>{tap("F7");press(key)};
        tap('Escape');press('ui.action.settings');press('ui.copy.choose');""",.7)
        wait("document.querySelectorAll('dialog[data-page=choose] button[aria-pressed]').length===7")
        c.shot('portraits-23')
        c.click('article button[aria-pressed=true]')
        c.js("tap('Escape');press('ui.action.settings');document.querySelector('[data-semantic=climate]').click();",.65)
        c.js("if(!Array.from(document.querySelectorAll('article button')).some(b=>b.textContent===CampusLocale.t('pond.high')))document.title=document.querySelector('article').innerText;")
        c.js("document.querySelector('[data-pref=high]').click();document.querySelector('dialog #close').click();",.5)
        c.js("for(let i=0;i<6&&document.querySelector('dialog[open]');i++){document.querySelector('dialog #close').click()}",.8)
        wait("document.querySelector('#world').width>innerWidth")
        c.js("document.title=JSON.stringify([innerWidth,innerHeight,document.querySelector('#world').width,document.querySelector('#world').height]);")
        print('High buffer',c.title(),flush=True)
        c.shot('Atelier-Court-23')
        c.js("tap('KeyN')",.7)
        c.shot('lanterns-23')
        c.js("tap('KeyN')",.6)
        c.shot('night-23')
        c.js("tap('KeyN');tap('KeyN');pose('cast.wave');tap('KeyH')",1.05)
        c.shot('Qinghe-23')
        c.js("tap('KeyH');pose('ui.action.cancelPose');",.5)
        c.size(1152,720)
        c.js("tap('Escape');press('ui.action.settings');document.querySelector('[data-semantic=climate]').click();document.querySelector('[data-pref=dynamic]').click();",.7)
        for i in range(5):c.js("document.querySelector('dialog[open] #close')?.click()",.16)
        wait("!document.querySelector('dialog[open]')")
        c.record('Atelier-Walk-23',{
            12:"down('KeyD')",29:"up('KeyD');down('KeyS')",48:"up('KeyS')",
            57:"tap('F7')",70:"press('cast.wave');tap('KeyH')",
            113:"tap('KeyH');pose('ui.action.cancelPose');tap('KeyN')",
            122:"down('ShiftLeft');down('KeyW')",167:"up('KeyW');up('ShiftLeft')",
            180:"tap('KeyN')",202:"tap('KeyN');tap('KeyN');tap('Escape');press('ui.action.settings');press('ui.copy.choose');",
            225:"document.querySelectorAll('article button[aria-pressed]')[3].click()",
            235:"down('KeyS')",259:"up('KeyS')",269:"pose('cast.wave');tap('KeyH')"
        },21)
        c.js("tap('KeyH');pose('ui.action.cancelPose')",.6)
        for w,h in [(390,844),(844,390),(320,640)]:
            c.size(w,h)
            c.js("tap('Escape');press('ui.action.settings');press('ui.copy.choose');",.6)
            c.shot('small-'+str(w))
            for i in range(2):
                wait("document.querySelector('dialog').scrollWidth<=document.querySelector('dialog').clientWidth+1")
                c.click('#language',.4)
            for i in range(4):c.js("document.querySelector('dialog[open] #close')?.click()",.18)
            c.shot('walk-'+str(w))
        print('PASS local Node launcher, WebKit offline install, seven choices, quality, walk, narrow & landscape zh/en')
    finally:
        proc.terminate()
        proc.wait(timeout=10)
