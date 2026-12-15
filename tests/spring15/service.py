"""Private H2 upgrade and multi-user round trip. No external endpoint."""
from pathlib import Path
import tempfile,sys,uuid,json,os
from datetime import date,timedelta
sys.path.insert(0,'tests/letters')
import demo
def token():return str(uuid.uuid4())
out=Path('build/spring15')
def case(d):
    dev,o,r,z=d.dev,d.owner,d.reader,d.other
    st=d.state
    pub=st['photo'];priv=st['club'];room=st['room']
    join='channels/%s/join'%pub
    for client in (r,z):client.post(join,{},200)
    def claim(name,ch):
        request=dict(club=name,channel=ch,evidence='isolated test')
        z.post('organizations/claim',request,403 if ch==pub else 404)
        id=o.post('organizations/claim',request)['id']
        verdict=dict(id=id,approve=True,reason='fixture')
        r.post('organizations/review',verdict,403)
        dev.post('organizations/review',verdict)
        dev.post('organizations/review',verdict,409)
    claim('club:heart',pub);claim('club:ai',priv)
    assert len(o.call('organizations')['clubs'])==2
    manage='organizations/club:heart/manage'
    patch=dict(revision=1,action='edit',zh='隔离测试',en='fixture',reason='fixture')
    z.post(manage,patch,403);o.post(manage,patch);o.post(manage,patch,409)
    png='iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII='
    album=dict(action='album',revision=2,photos=[png,'AA=='],caption='test',license='fixture',reason='test',expires=d.at(3,'18:00'))
    o.post(manage,album,400)
    assert not o.call('organizations/club:heart/album')
    o.post(manage,dict(album,photos=[png],expires=d.at(-1,'18:00')),400)
    print('PASS invalid attachment rolls back entire upload and rejects expired license',flush=True)
    print('PASS two claims, approval scope, other member denied, stale edit',flush=True)
    def agenda(client):
        return client.call('agenda?from='+d.D+'&to='+str(date.fromisoformat(d.D)+timedelta(days=5)))
    base=dict(title='[Demo] 校园摄影散步',organizer='[Demo] Photo',participation='[Demo] Photo walk',
        place='湖心亭',gate='石桥',starts_at=d.at(1,'23:30'),ends_at=d.at(2,'00:30'),mode_name='LIMITED',capacity=1,waitlist=True,channel_id=pub,clientId=token())
    now=demo.datetime.now(demo.ZONE)
    event=dict(base,clientId=token(),title='[Demo] CCTE',place='Community Center E',gate='社区中心东楼南门',gate_id='door:community-center-e-south-2mh8w3',
        place_id='place:community-center-e',starts_at=(now-timedelta(minutes=2)).isoformat(),ends_at=(now+timedelta(minutes=15)).isoformat())
    active=o.post('events',event)['id']
    host=dict(event=active,club='club:heart',consent=True,revision=1)
    o.put('hosts',host,403);dev.put('hosts',host)
    assert any(h['event']==active and h['gate']==event['gate_id'] for h in d.guest.call('hosts')['hosts'])
    o.put('events/'+str(active),dict(event,revision=1,clientId=token(),place='Library',gate='图书馆东门',place_id='place:library',gate_id='door:library-east-1ujcrvu',reason='[Demo] rain'))
    assert not d.guest.call('hosts')['hosts']
    dev.put('hosts',host,409);dev.put('hosts',dict(host,revision=2))
    assert d.guest.call('hosts')['hosts'][0]['gate']=='door:library-east-1ujcrvu'
    print('PASS reviewed CCTE appearance expires on relocation, old revision refused, new gate rebound',flush=True)
    private=o.post('events',dict(base,title='restricted-fiction',channel_id=priv,members_only=True,clientId=token()))
    k='events/'+str(private['id'])
    d.guest.call(k,status=404);z.call(k,status=404)
    assert not z.call('events?q=restricted-fiction') and not any(x['id']==private['id'] for x in z.call('hosts')['events'])
    r.post('rooms/%s/entries'%room,dict(body='test',title='test',event=private['id'],clientId=token()),403)
    privateSeat=dict(action='join',revision=1,clientId=token())
    assert r.post(k+'/enrol',privateSeat)['state']=='IN'
    o.post('channels/%s/manage'%priv,dict(action='remove',account=st['ids']['reader'],reason='fixture'))
    r.call(k,status=404)
    assert not any(item['id']==private['id'] for item in agenda(r)['events'])
    assert o.post(k+'/enrol',dict(privateSeat,clientId=token()))['state']=='IN'
    r.post('organizations/club:ai/manage',patch,404)
    o.post('channels/%s/manage'%priv,dict(action='invite',account=st['ids']['reader']))
    assert r.call(k)['seat']=='LEFT'
    print('PASS former member loses access and releases restricted seat',flush=True)
    e=o.post('events',base);eid=e['id'];path='events/'+str(eid)
    assert o.post('events',base)['id']==eid
    r.put(path+'/save',dict(saved=True,note='private-note'))
    seat=dict(action='join',revision=1,clientId=token())
    assert r.post(path+'/enrol',seat)['state']=='IN'
    assert r.post(path+'/enrol',seat)['replayed']
    assert z.post(path+'/enrol',dict(seat,clientId=token()))['state']=='WAIT'
    assert 'private-note' not in str(agenda(o))
    assert next(x for x in agenda(r)['events'] if x['id']==eid)['gate']=='石桥'
    assert len(r.call('agenda?from='+str(date.fromisoformat(d.D)+timedelta(days=2))+'&to='+str(date.fromisoformat(d.D)+timedelta(days=3)))['events'])==1
    print('PASS event visibility, protected room, single identity retry, waitlist, cross-midnight, private note',flush=True)
    post='rooms/%d/entries'%room
    q=dict(title='[Demo] 器材',body='第一次参加需要自己带器材吗？',event=eid,clientId=token(),question=True)
    qid=r.post(post,q)['id'];assert r.post(post,q)['id']==qid
    reply=dict(body='[Demo] 这一次可以借用',clientId=token(),parent=qid)
    aid=o.post(post,reply)['id']
    question='entries/'+str(qid);answer='entries/'+str(aid)
    choose=dict(action='accept',answer=aid)
    r.post(question+'/action',choose)
    verify=dict(answer=aid,sourceKind='ORGANIZER',reason='test')
    z.put('guide/'+str(qid),verify,403);o.put('guide/'+str(qid),verify)
    r.post(question+'/action',choose)
    guides='discussions?filter=guide&event='+str(eid)
    assert len(z.call(guides))==1
    move=dict(base,place='Library',place_id='place:library',gate='图书馆东门',gate_id='door:library-east-1ujcrvu',revision=1,reason='[Demo] Change',clientId=token())
    r.put(path,move,403);o.put(path,move);o.put(path,dict(move,clientId=token()),409)
    assert not r.call(guides)
    assert r.call(question)['event']['gate_id']==move['gate_id']
    assert next(x for x in agenda(r)['events'] if x['id']==eid)['gate_id']==move['gate_id']
    assert len([x for x in agenda(z)['changes'] if x['event_id']==eid])==1
    assert r.call('events?q='+demo.parse.quote('图书馆东门'))[0]['id']==eid
    assert any(n['event_id']==eid for n in r.call('notices?filter=inbox'))
    assert r.call(path)['note']=='private-note'
    z.post(path+'/enrol',dict(seat,clientId=token()),409)
    print('PASS reply, repeat accept, verified answer, relocation invalidation, detail, room, search, calendar and notice',flush=True)
    report=dict(action='report',category='STALE',reason='[Demo] update')
    z.post(answer+'/action',report);z.post(answer+'/action',report)
    t=z.call('reports')[0];assert len(z.call('reports'))==1 and not o.call('reports')
    where='reports/%s/resolve'%t['id']
    for who,state in [(dev,'REVIEW'),(dev,'REJECTED'),(z,'APPEAL'),(dev,'RESOLVED')]:
        who.post(where,dict(state=state,reason='fixture'))
    r.put('blocks/'+str(st['ids']['owner']),dict(blocked=True))
    r.call(answer,status=404)
    r.put('blocks/'+str(st['ids']['owner']),dict(blocked=False))
    o.post(answer+'/action',dict(action='withdraw'));r.call(answer,status=410)
    print('PASS private receipt, deduplication, escalation, appeal, block and withdrawn link',flush=True)
    plan=dict(title='私密',starts_at='2028-02-29T23:30:00+08:00',ends_at='2028-03-01T00:00:00+08:00',clientId=token(),note='private')
    pid=r.post('agenda/plan',plan)['id'];assert r.post('agenda/plan',plan)['replayed']
    assert len(r.call('agenda?from=2028-02-29&to=2028-03-01')['plans'])==1
    assert not r.call('agenda?from=2028-03-01&to=2028-03-02')['plans']
    assert not o.call('agenda?from=2028-02-29&to=2028-03-01')['plans']
    alarm=dict(target='e:'+str(eid),revision=2,action='set',minutes=10)
    r.post('agenda/alarm',alarm)
    rev=agenda(r)['alarms'][0]['rev']
    for action in ('seen','later'):r.post('agenda/alarm',dict(alarm,rev=rev,action=action))
    r.post('agenda/alarm',dict(alarm,rev=rev,action='ack'),409)
    o.put(path,dict(move,revision=2,starts_at=d.at(1,'22:30'),clientId=token()))
    assert len(agenda(r)['alarms'])==1
    o.put(path,dict(move,revision=3,cancelled=True,clientId=token()))
    assert not agenda(r)['alarms'] and next(x for x in agenda(r)['events'] if x['id']==eid)['note']=='private-note'
    z.post(path+'/enrol',dict(seat,revision=4,clientId=token()),409)
    print('PASS leap day, exclusive midnight, snooze, two changes, cancellation, no ordinary reminder',flush=True)
    offer=dict(action='offer',revision=2,account=st['ids']['reader'],reason='fixture')
    o.post(manage,offer);r.post(manage,dict(offer,action='accept',revision=3))
    o.put(path,dict(move,revision=4,clientId=token()),403)
    o.post(manage,dict(patch,revision=4),403);r.post('organizations/club:ai/manage',patch,403)
    o.put('guide/'+str(qid),verify,403)
    r.post('channels/%d/leave'%pub,{},409)
    r.post(manage,dict(action='archive',revision=4,reason='test'))
    assert not d.guest.call('hosts')['hosts']
    d.stop();d.start();d.users()
    assert not agenda(d.reader)['alarms'] and d.reader.call(path)['cancelled']
    assert any(x['closed'] for x in d.reader.call('organizations')['clubs'])
    print('PASS handoff, old manager denied, final owner protected, archive and reboot',flush=True)

if __name__=='__main__':
    with tempfile.TemporaryDirectory() as tmp:
        d=demo.Demo(Path(tmp)/'db')
        try:
            demo.JAR=Path('build/journey/DKU-Journal-09.jar').resolve()
            d.start();d.users();d.seed();d.stop()
            demo.JAR=(out/'Campus-15.jar').resolve()
            d.start();d.users()
            case(d)
        except Exception:
            for line in d.log.read_text().splitlines():
                if 'Caused by:' in line or 'Exception:' in line:print(line[:200])
            raise
        finally:d.stop()
