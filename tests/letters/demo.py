"""Explicit loopback-only demo. Never accepts a remote endpoint or existing application database."""
from pathlib import Path
from datetime import datetime,timedelta,timezone
from urllib import request,parse,error
from http.cookiejar import CookieJar
import json,os,sys,time,subprocess,tempfile,uuid,shutil,contextlib,socket
from zoneinfo import ZoneInfo
ZONE=ZoneInfo("Asia/Shanghai")
HERE=Path(__file__).resolve().parent
JAR=HERE/'DKU-Journal-04.jar'
if not JAR.exists():JAR=HERE.parents[1]/'build/letters/DKU-Journal-04.jar'
HOME=JAR.parent/'watercourt-demo-04'
PREFIX='[Demo only] '
class Client:
    def __init__(self,origin):
        assert origin.startswith('http://127.0.0.1:')
        self.origin=origin
        self.web=request.build_opener(request.ProxyHandler({}),request.HTTPCookieProcessor(CookieJar()))
    def call(self,path,data=None,method='GET',status=200):
        headers={}
        if method!='GET':
            headers['X-CSRF-TOKEN']=self.call('me')['csrf']
            headers['Content-Type']='application/json'
        if path=='login':
            headers['Content-Type']='application/x-www-form-urlencoded'
            payload=parse.urlencode(data).encode()
        else:payload=None if data is None else json.dumps(data,ensure_ascii=False).encode()
        url=self.origin+('/' if path in ['login','logout'] else '/api/')+path
        try:r=self.web.open(request.Request(url,payload,headers,method=method),timeout=12)
        except error.HTTPError as e:r=e
        b=r.read()
        if r.status!=status:raise AssertionError((method,path,r.status,status,b[:220]))
        return json.loads(b) if b and status<400 else None
    def post(self,p,b,status=200):return self.call(p,b,'POST',status)
    def put(self,p,b,status=200):return self.call(p,b,'PUT',status)

class Demo:
    def __init__(self,home):
        self.home=home
        self.file=home/'batch04.json'
        if not home.exists():
            home.mkdir(mode=0o700)
            self.state={'batch':'letters04','D':str(datetime.now(ZONE).date()),'secret':uuid.uuid4().hex,'ids':{}}
            self.commit()
        else:
            self.state=json.loads(self.file.read_text())
            assert self.state['batch']=='letters04'
        self.D=self.state['D']
        self.log=home/'local.log'
        self.server=None
    def commit(self):
        t=self.file.with_suffix('.tmp')
        t.write_text(json.dumps(self.state));t.chmod(0o600);t.replace(self.file)
    def start(self):
        with socket.socket() as sock:
            sock.bind(('127.0.0.1',0));port=sock.getsockname()[1]
        self.origin=f'http://127.0.0.1:{port}'
        self.cmd=['java','-jar',str(JAR),'--campus.letters-demo=true','--server.address=127.0.0.1','--server.port='+str(port),
             '--spring.datasource.url=jdbc:h2:file:./batch04;DATABASE_TO_LOWER=TRUE;WRITE_DELAY=0']
        with self.log.open('a') as out:
            self.server=subprocess.Popen(self.cmd,cwd=self.home,stdout=out,stderr=subprocess.STDOUT)
        self.guest=Client(self.origin)
        for i in range(200):
            if self.server.poll() is not None:raise RuntimeError('Demo did not start. Check local.log')
            time.sleep(.12)
            try:self.guest.call('me');break
            except (OSError,AssertionError):continue
        else:raise TimeoutError('No response from isolated server')
        return self
    def stop(self):
        if self.server and self.server.poll() is None:
            self.server.terminate();self.server.wait(timeout=20)
    def login(self,user):
        c=Client(self.origin)
        c.post('login',{'username':'demo-'+user,'password':self.state['secret']},204)
        return c
    def users(self):
        st=self.state
        for user,nick in [('dev','演示摄影小组'),('owner','演示组织者'),('reader','演示读者'),('other','演示访客')]:
            if user not in st['ids']:
                res=self.guest.post('register',{'username':'demo-'+user,'nickname':nick,'password':st['secret']})
                st['ids'][user]=res['id'];self.commit()
        if not st.get('promoted'):
            self.stop()
            with self.log.open('a') as out:
                subprocess.run(self.cmd+['--promote-developer','--account=demo-dev'],cwd=self.home,stdout=out,stderr=subprocess.STDOUT,check=True)
            st['promoted']=True;self.commit();self.start()
        self.dev,self.owner,self.reader,self.other=[self.login(u) for u in ('dev','owner','reader','other')]
    def token(self,key):
        return str(uuid.uuid5(uuid.NAMESPACE_URL,'watercourt-04/'+self.D+'/'+key))
    def at(self,days,hour):
        return (datetime.fromisoformat(self.D+'T'+hour).replace(tzinfo=ZONE)+timedelta(days=days)).isoformat()
    def seed(self):
        s=self.state
        if 'room' not in s:
            for key,public in [('photo',True),('club',False)]:
                if key in s:continue
                c=self.dev.post('channels',{'name':PREFIX+('演示摄影小组' if public else '本周社团桌'),'owner':s['ids']['owner'],'public':public})
                s[key]=c['id'];self.commit()
            self.owner.post(f"channels/{s['club']}/manage",{'action':'invite','account':s['ids']['reader']})
            s['room']=next(x['id'] for x in self.owner.call('channels/'+str(s['photo']))['rooms'] if x['kind']=='TOPIC')
            self.commit()
        event={'title':PREFIX+'傍晚的校园摄影散步','organizer':PREFIX+'演示摄影小组','participation':'演示内容 · 非真实活动 / Demo only',
            'starts_at':self.at(1,'17:10'),'ends_at':self.at(1,'17:50'),'place':'湖心亭','gate':'石桥','clientId':self.token('event')}
        e=self.owner.post('events',event)
        s['event']=e['id']
        route='events/'+str(e['id'])
        if 'topic' not in s:
            t=self.owner.post(f"rooms/{s['room']}/entries",{'clientId':self.token('topic'),'event':e['id'],'title':PREFIX+'问组织者','body':'演示内容 · 非真实活动 / Demo only'})
            s['topic']=t['id'];self.commit()
        def notice(key,title,english,body,alternate,**kw):
            if key in s:return
            n={'title':PREFIX+title,'alternate_title':PREFIX+english,'stage':'PUBLISHED','original_language':'zh',
                'body':body,'alternate_body':alternate,'clientId':self.token(key),**kw}
            item=(self.owner if key=='D03' else self.dev).post('desk/notices',n)
            s[key]=item['id'];self.commit()
        notice('D01','傍晚的校园摄影散步','Campus photo walk',
            '17:10，在湖心亭石桥一侧集合。带一部手机，试着拍下水面、玻璃和一扇亮起来的窗。17:50 结束。',
            'Meet by the stone bridge at the Water Pavilion at 17:10. Bring your phone and look for reflections, glass and a lit window. We finish at 17:50.',
            event_id=e['id'])
        date=self.at(3,'15:00')[:10]
        notice('D03','本周社团桌 · 你的第一场活动','Club desk · Your first event',
            date+' 15:00–16:00（校园时间）\n在社区中心东楼查看三种参与方式，旁听、提问、了解报名流程。选一个你感兴趣的方向，把问题留在频道里。',
            date+' 15:00–16:00 (campus time)\nAt Community Center East, explore three ways to get involved. Sit in, ask a question or learn about sign-up. Leave a question in the channel.',
            place_id='place:community-center-e',channel_id=s['club'])
        if not s.get('saved'):
            self.reader.put(route+'/save',{'saved':True,'note':'带上相机'})
            self.reader.put('library',{'target':'event:'+str(e['id']),'subscribe':True,'saved':True})
            s['saved']=True;self.commit()
        print('D01 + channel-only D03 initialized for',self.D,flush=True)
    def rain(self):
        s=self.state
        route='events/'+str(s['event'])
        event=self.owner.call(route)
        if s.get('D02'):return
        if event['revision']!=1 and event['gate_id']!='door:library-east-1ujcrvu':raise RuntimeError('Event changed independently')
        move=dict(event,revision=1,place='图书馆',gate='图书馆东门',place_id='place:library',gate_id='door:library-east-1ujcrvu',
                  reason='演示内容 · 非真实活动 / Demo only · 雨天改在图书馆东门见。',clientId=self.token('rain'))
        e=self.owner.put(route,move)
        assert e['revision']==self.owner.put(route,move)['revision']==2
        s['D02']='notice:event-'+str(e['id']);self.commit()
        print('D02 same event revision 2, replayed once',flush=True)
    def withdraw(self):
        s=self.state
        if not s.get('withdrawn'):
            self.owner.post('desk/notices',{'id':s['D03'],'channel_id':s['club'],'stage':'WITHDRAWN','revision':1,'clientId':self.token('withdraw')})
            s['withdrawn']=True;self.commit()
    def checks(self):
        s=self.state
        assert len(self.guest.call('notices'))==1 and len(self.reader.call('notices'))==2
        assert len(self.reader.call('events'))==1
        assert self.reader.call('notices/unread-count')==2
        assert self.owner.call('notices/'+s['D03']) and self.dev.call('notices/'+s['D03'])
        for c in [self.guest,self.other]:
            c.call('notices/'+s['D03'],status=404)
            assert c.call('notices?q=Club%20desk')==[]
        self.reader.post('desk/notices',{'title':'no','body':'no','stage':'PUBLISHED'},403)
        self.other.put('events/'+str(s['event']),{},403)
        self.guest.put('notices/'+s['D01']+'/read',{'version':1},401)
        print('PASS guest, nonmember, member, organizer and developer boundaries')
        original=self.reader.call('notices/'+s['D01'])
        self.rain();self.rain()
        assert self.reader.call('notices/'+s['D01'])['changed_at']==original['changed_at']
        assert len(self.reader.call('notices?filter=inbox'))==1
        note='notices/'+s['D02']
        n=self.reader.call(note)
        assert n['revision']==2 and n['old_gate']=='石桥' and n['gate_id']=='door:library-east-1ujcrvu'
        assert self.reader.call('notices')[0]['id']==s['D02']
        event=self.reader.call('events/'+str(s['event']))
        assert event['note']=='带上相机' and len(event['history'])==1
        assert not self.other.call('events/'+str(s['event'])).get('note')
        self.reader.put(note+'/read',{'version':1},409)
        self.reader.put(note+'/read',{'version':2,'confirm':True},409)
        for c in (self.reader,self.login('reader')):c.put(note+'/read',{'version':2,'seen':True})
        assert self.reader.call('notices/unread-count')==2 and self.reader.call(note)['seen']
        assert not self.other.call(note)['seen']
        print('PASS same ID, original time, one correction, private note, stale revision rejection and per-user read receipts')
        self.withdraw()
        for c in [self.reader,self.guest,self.owner,self.dev]:
            c.call('notices/'+s['D03'],status=404)
            assert c.call('notices?q=Club%20desk')==[]
        self.seed()
        assert len(self.reader.call('notices'))==2
        for name,kw in [('expired',dict(starts_at=self.at(-3,'10:00'),expires_at=self.at(-2,'10:00'))),('future',dict(starts_at=self.at(8,'10:00'))),('draft',dict(stage='DRAFT')),('ack',dict(needs_ack=True))]:
            n=self.dev.post('desk/notices',dict({'title':name,'body':'test','stage':'PUBLISHED'},**kw))
            route='notices/'+n['id']
            if name=='ack':
                self.reader.put(route+'/read',{'version':1,'seen':True})
                assert self.reader.call(route)['confirmed']==False
                self.reader.put(route+'/read',{'version':1,'confirm':True})
                assert self.reader.call(route)['confirmed']==True
            else:
                assert self.guest.call('notices?filter=unread&source=PLATFORM')[0]['id']==s['D01']
                if name=='expired':assert self.guest.call('notices?filter=archive')[0]['state']=='ARCHIVED'
                else:self.guest.call(route,status=404)
        print('PASS withdrawn hidden from search and links after repeat init, expiration, archive, drafts, scheduling and separate acknowledgement')
        self.reader.post('logout',{},204)
        assert self.reader.call('me')['id']==0
        print('PASS logout')
if __name__=='__main__':
    import argparse
    ap=argparse.ArgumentParser()
    ap.add_argument('mode',choices=['test','open','rain','withdraw','reset'])
    mode=ap.parse_args().mode
    if mode=='reset':
        if HOME.exists():
            if HOME.is_symlink() or json.loads((HOME/'batch04.json').read_text()).get('batch')!='letters04':raise ValueError('Not a demo directory')
            HOME.rename(HOME.with_name(HOME.name+'-retired-'+uuid.uuid4().hex[:8]))
        print('Isolated batch retired. No application data touched.')
        sys.exit()
    with contextlib.ExitStack() as stack:
        d=Demo(Path(stack.enter_context(tempfile.TemporaryDirectory()))/'batch' if mode=='test' else HOME)
        stack.callback(d.stop)
        d.start()
        if mode=='test':
            assert d.guest.call('notices')==[] and d.guest.call('events')==[]
            print('PASS clean production schema, no fake events or notices')
        d.users();d.seed()
        if mode=='test':
            day=d.D
            d.stop();d=Demo(d.home);stack.callback(d.stop);d.start();d.users();d.seed()
            assert d.D==day
            d.checks()
        else:
            if mode=='rain':d.rain()
            if mode=='withdraw':d.withdraw()
            print('Demo only ·',d.origin+'/#notices','\nAccount demo-reader · local test password',d.state['secret'],flush=True)
            try:d.server.wait()
            except KeyboardInterrupt:pass
