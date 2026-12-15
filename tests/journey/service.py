"""Isolated V6 migration, event host consent and revocable, cross-account import."""
from pathlib import Path
import sys,json,uuid,tempfile,secrets,os
from datetime import datetime,timedelta
sys.path.insert(0,'tests/letters')
import demo
def key():return str(uuid.uuid4())
out=Path('build/journey')
with tempfile.TemporaryDirectory() as tmp:
    d=demo.Demo(Path(tmp)/'isolated')
    try:
        demo.JAR=Path(os.getenv('JOURNEY_BASE','build/doors/DKU-Journal-06.jar')).resolve()
        d.start();d.users();d.seed();d.stop()
        demo.JAR=(out/'DKU-Journal-09.jar').resolve()
        d.start();d.users()
        a=d.reader;b=d.other;uid=a.call('me')['id']
        assert not d.guest.call('hosts')['hosts']
        d.guest.call('player',status=401)
        gate='door:community-center-e-south-2mh8w3'
        now=datetime.now(demo.ZONE)
        for i in range(10):
            x={'title':'[Fixture] '+str(i),'organizer':'[Fixture]','participation':'[Fixture] test only','clientId':key(),
                'starts_at':(now-timedelta(minutes=2)).isoformat(),'ends_at':(now+timedelta(minutes=10)).isoformat(),
                'place':'Community Center E','gate':'社区中心东楼南门','gate_id':gate,'place_id':'place:community-center-e'}
            e=d.dev.post('events',x)
            c=dict(event=e['id'],revision=e['revision'],consent=True,club=['club:heart','club:ai','club:acg'][i%3])
            if i==0:a.put('hosts',c,403)
            d.dev.put('hosts',c)
        hosts=a.call('hosts')['hosts']
        assert len(hosts)==len({h['club'] for h in hosts})==2
        for h in hosts:
            d.dev.put('hosts',dict(event=h['event'],revision=1,club=h['club'],consent=False))
            assert h['event'] not in [v['event'] for v in a.call('hosts')['hosts']]
        print('PASS V6 upgrade, zero hosts, 10 same-gate events, deduplication, removal, role denial',flush=True)
        link=dict(player=key(),target=uid,proof=secrets.token_hex(32))
        a.post('player/bind',link);b.post('player/bind',dict(link,target=b.call('me')['id']),403)
        a.post('player/bind',dict(link,proof=secrets.token_hex(32)),403)
        plan='plan:'+key()
        def item(k,v='',choice='keep'):return dict(key=k,value=v,choice=choice)
        batch=dict(link,batch=key(),revision=a.call('player')['revision'],sourceVersion=2,items=[item('mark:club:heart'),item(plan,'A'),item('seen:npc:south-guard')])
        for bad in ['position','photo','message','draft','stamp:admin']:
            a.post('player/preview',dict(batch,items=[item(bad)]),400)
        b.post('player/preview',batch,403)
        assert a.post('player/preview',batch)['count']==3 and not a.call('player')['batches']
        r=a.post('player/apply',batch);assert r['count']==3 and a.post('player/apply',batch)['replayed']
        assert 'club:heart' in [v['target'] for v in a.call('library')['marks']]
        assert not b.call('player')['items']
        a.post('player/apply',dict(batch,batch=key()),409)
        new=dict(batch,revision=r['revision'],batch=key())
        assert a.post('player/preview',new)['count']==0
        for choice,n in [('keep',0),('both',1),('replace',1)]:
            assert a.post('player/preview',dict(new,items=[item(plan,'B',choice)]))['count']==n
        b2=d.login('reader')
        assert len(b2.call('player')['sessions'])>=2
        patch=dict(target=uid,revision=r['revision'],key=plan,value='B',remove=False)
        b2.put('player/item',patch);a.put('player/item',patch,409)
        a.put('library',dict(target='club:heart',saved=False))
        assert a.post('player/undo',dict(target=uid,batch=batch['batch']))==dict(restored=1,preserved=2)
        assert a.call('player/export')['items'][0]['item_value']=='B'
        latest=dict(new,revision=a.call('player')['revision'])
        assert a.post('player/preview',latest)['items'][0]['status']=='deleted'
        a.post('player/other-sessions',{});b2.call('me',status=401)
        a.post('player/unlink',link);a.post('player/apply',latest,403)
        d.stop();d.start();d.users()
        assert d.reader.call('player')['batches'][0]['undone'] and not d.other.call('player')['items']
        print('PASS A/B isolation, duplicates, wrong proof, cancel, retry, 3 choices, stale edit, tombstone, undo, export, revoke, reboot')
    except Exception:
        for line in d.log.read_text().splitlines():
            if 'Caused by:' in line or 'Exception:' in line:print(line[:160])
        raise
    finally:d.stop()
