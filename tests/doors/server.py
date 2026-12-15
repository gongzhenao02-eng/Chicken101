"""Run WebKit and Spring against a private copy of the V5 schema, then reopen the same DB twice."""
from pathlib import Path
import os,json,sys,uuid,tempfile,shutil
sys.path.insert(0,'tests/letters')
import demo,capture as c
out=Path('build/doors')
c.out=out/'shots';c.out.mkdir(parents=True,exist_ok=True)
with tempfile.TemporaryDirectory() as tmp:
    d=demo.Demo(Path(tmp)/'trial')
    try:
        demo.JAR=Path(os.environ.get('DOOR_BASE_JAR','build/cast/DKU-Journal-05.jar')).resolve()
        d.start();d.users();d.seed();d.stop()
        demo.JAR=(out/'DKU-Journal-06.jar').resolve()
        d.start();d.users()
        path='entrance-review'
        for client,code in [(d.guest,401),(d.reader,403),(d.owner,403)]:
            client.call(path,status=code)
            client.post(path+'/draft',{},code)
            client.post(path+'/publish',{},code)
        result=d.dev.call(path);r=result['registry'];doors=r['doors']
        assert len(doors)==72 and len(r['candidates'])==4
        items=d.guest.call('landmarks')
        for a in doors:
            dest=items[a['id']]
            assert dest['retired']!=a['active'] and (a['id'] in items[a['placeId']]['doors'])==a['active']
            assert dest['x']==items[a['replacement']]['x'] if dest['retired'] else dest['x']==a['outside']['x']
        a=doors[65]
        change=dict(id=a['id'],x=a['sill']['x'],y=a['sill']['y'],angle=90,scene=a['scene'],revision=6,prior=0,source='F + SC',observedOn='')
        def send(code=200,**kw):
            return d.dev.post(path+'/draft',dict({'requestId':str(uuid.uuid4()),**change},**kw),code)
        req=str(uuid.uuid4())
        first=send(requestId=req)
        assert first['state']=='DRAFT' and send(requestId=req)==first
        send(409,requestId=req,angle=120)
        assert send()['state']=='CONFLICT'
        assert send(revision=5)['state']=='CONFLICT'
        last=d.dev.call(path)['history'][0]['seq']
        assert send(source='',prior=last)['state']=='HOLD'
        last=d.dev.call(path)['history'][0]['seq']
        assert send(y=a['sill']['y']-10,prior=last)['state']=='HOLD'
        send(400,scene='library');send(400,x=-999)
        d.dev.post(path+'/publish',{},409)
        assert d.guest.call('landmarks')==items
        d.stop();d.start();d.users()
        assert len(d.dev.call(path)['history'])==5
        print('PASS V5 upgrade and repeated boot, reject guest/member/owner, stale draft preserved, blocked and missing-source holds, no publication',flush=True)
        c.size(1260,880);c.go(d.origin+'/#notices',1.5);c.click('[data-lang=zh]',1)
        c.route('map/'+doors[15]['id'],1.1)
        c.check("!!document.querySelector('.door.active')")
        c.shot('journal-retired')
        c.click('#identity')
        c.js("const f=document.getElementById('authForm');f.username.value='demo-dev';f.password.value="+json.dumps(d.state['secret'])+";f.requestSubmit()",1.8)
        c.route('work',1.6)
        c.js("Array.from(document.querySelectorAll('button')).find(x=>x.textContent===CampusLocale.t('door.edit')).click()",2)
        c.shot('review-zh')
        assert r['candidates'][1]['association']['route'] is False
        for key in ['library-west','administration-north','research-north','academic-east-second','sports-complex-south-ribwp8']:
            candidate=('door:' if key.startswith('sports-') else 'candidate:')+key
            c.js("{const pick=document.querySelectorAll('#entrance-review select')[1];pick.value="+json.dumps(candidate)+";pick.dispatchEvent(new Event('change'))}",.45)
            c.check("document.querySelectorAll('#entrance-review select')[1].value==="+json.dumps(candidate))
            if key!= 'sports-complex-south-ribwp8':c.shot('preview-'+key)
        c.check("document.querySelectorAll('#entrance-review canvas').length===2")
        c.js("window.box06=document.querySelector('#entrance-review');window.info06=box06.querySelector('p').textContent;box06.querySelector('canvas').dispatchEvent(new KeyboardEvent('keydown',{key:'ArrowRight'}))")
        c.check("info06!==box06.querySelector('p').textContent")
        c.js("Array.from(box06.querySelectorAll('button')).find(x=>x.textContent===CampusLocale.t('review.undo')).click()")
        c.check("info06===box06.querySelector('p').textContent")
        c.js("box06.querySelector('textarea').value='F + SC';box06.querySelector('.primary').click()",1)
        c.check("box06.querySelector('output').textContent===CampusLocale.t('review.saved')")
        c.js("box06.close()")
        c.size(390,844);c.js("CampusLocale.toggle()",1.5)
        c.js("Array.from(document.querySelectorAll('button')).find(x=>x.textContent===CampusLocale.t('door.edit')).click()",1.5)
        c.check("!!document.querySelector('#entrance-review[open]')")
        c.shot('review-en-mobile')
        print('PASS WebKit door redirect, editor, undo and save through authenticated workbench',flush=True)
        d.checks()
    except Exception:
        for l in d.log.read_text().splitlines():
            if 'Caused by:' in l or 'Exception:' in l: print(l[:135])
        raise
    finally:d.stop()
