from pathlib import Path
import sys,os,subprocess,tempfile,json,shutil
sys.path.insert(0,'tests/spring15')
from screen import demo,c,check
p=Path('build/pond')
demo.JAR=(p/'Campus-26.jar').resolve()
c.out=p/'shots'
c.out.mkdir(parents=True,exist_ok=True)
def run(d,tmp):
    d.start();d.users();d.seed()
    d.reader.post('channels/%s/join'%d.state['photo'],{})
    c.size(1120,800);c.go(d.origin+'/#channels',2)
    c.js("document.querySelector('[data-lang=zh]')?.click()",1)
    from screen import login
    login(d,'reader')
    c.go(d.origin+'/native/index.html',3)
    c.js("document.querySelector('[data-lang=zh]')?.click()")
    for _ in range(90):
        c.js("if(document.querySelector('[data-semantic=pond]'))document.title='loaded'",.35)
        if c.title()==b'loaded':break
    else:raise Exception(c.title())
    c.click('[data-semantic=pond]',1.4)
    check("!!document.querySelector('input[maxlength=\"12\"]')")
    subprocess.run(['node','tests/pond/path.mjs'],check=True)
    route=p/'path.json'
    # Inject direction inputs only. Both clients still consume authoritative snapshots.
    c.js('''window.trace=[];window.walk=[];const send=WebSocket.prototype.send;
    WebSocket.prototype.send=function(text){
      const m=JSON.parse(text);
      if(m.seq&&walk.length)[m.x,m.y]=walk.shift();
      if(m.ticket)this.addEventListener("message",e=>{const p=JSON.parse(e.data);if(p.self)trace.push([p.self.sceneId,p.upsert.length,p.gone.length]);});
      return send.call(this,JSON.stringify(m));
    }''')
    file=Path(tmp)/'invite'
    shutil.copy('tests/pond/together.gd','build/native/app/together.gd')
    env=dict(os.environ,TEST_CODE=str(file),TEST_ROUTE=str(route.resolve()),TEST_PASS=d.state['secret'],TEST_CHANNEL=str(d.state['photo']),TEST_ORIGIN=d.origin,HOME=tmp,XDG_DATA_HOME=tmp,XDG_CONFIG_HOME=tmp)
    proc=subprocess.Popen(['godot','--headless','--max-fps','48','--path','build/native/app','-s','together.gd'],env=env)
    try:
        for _ in range(120):
            if proc.poll()!=None:raise Exception('early exit')
            if file.exists() and file.stat().st_size:break
            c.wait(.25)
        code=file.read_text()
        c.js("{const field=document.querySelector('input[maxlength=\"12\"]');field.value="+json.dumps(code)+";field.nextElementSibling.click()}",1)
        check("!!document.querySelector('.pondTag')")
        check("document.querySelector('.pondTag')?.textContent.includes('✋')")
        c.shot('web-godot')
        c.js("window.dispatchEvent(new KeyboardEvent('keydown',{code:'KeyV'}))")
        c.wait(2.8)
        c.click('#pace',.2) # path.mjs records commute-speed inputs
        c.js('window.walk='+route.read_text())
        for _ in range(160):
            c.js("if(trace.at(-1)?.[0]==='library'&&document.querySelector('.pondTag'))document.title='reunion'",.18)
            if c.title()==b'reunion':break
        else:
            c.js("document.title=JSON.stringify([walk.length,trace.at(-1)])")
            raise AssertionError(c.title())
        check("trace.some(a=>a[2])&&trace.some(a=>a[0]==='library'&&a[1])")
        c.shot('together-library')
        for _ in range(320):
            if proc.poll()!=None:break
            c.wait(.13)
        assert proc.poll()==0
        check("!document.querySelector('.pondTag')")
        print('PASS WebKit sees Godot wave, departure, solo position retained')
    finally:
        if proc.poll()==None:proc.terminate();proc.wait()
with tempfile.TemporaryDirectory() as t:
    d=demo.Demo(Path(t)/'db')
    try:run(d,t)
    finally:d.stop()
