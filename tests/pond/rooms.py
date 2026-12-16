"""Authenticated loopback load. Delay and loss are applied above TCP at the sender."""
import sys,time,json,asyncio,tempfile,random,statistics,os
from pathlib import Path
import websockets
sys.path.insert(0,'tests/letters')
import demo
out=Path('build/pond')
demo.JAR=(out/'Campus-26.jar').resolve()
revision=json.load(open('server/src/main/resources/geometry/pond.json'))['contentRevision']
async def join(d,user,code=''):
    cfg=dict(channel=d.state['photo'],worldRevision=revision,protocolVersion=1,invite=code)
    ticket=user.post('pond/ticket',cfg)
    conn=await websockets.connect(d.origin.replace('http:','ws:')+'/api/pond/ws',origin=d.origin,proxy=None)
    await conn.send(json.dumps({'ticket':ticket['ticket']}))
    reply=json.loads(await conn.recv())
    assert reply['worldRevision']==revision
    return conn,reply
async def send(a,x=0,y=0,wave=False):
    c,m=a;m['seq']+=1
    msg=dict(epoch=m['epoch'],seq=m['seq'],x=x,y=y,run=False,wave=wave)
    data=json.dumps(msg);await c.send(data);return len(data)
async def check(d):
    d.guest.post('pond/ticket',{},401)
    d.reader.post('pond/ticket',dict(protocolVersion=1,worldRevision='old'),409)
    a=await join(d,d.owner);code=a[1]['roomId']
    d.other.post('pond/ticket',dict(protocolVersion=1,worldRevision=revision,invite=code),403)
    b=await join(d,d.reader,code)
    assert len(b[1]['upsert'])==1
    await send(a,1,0,True)
    async def until(conn,valid):
        for _ in range(16):
            msg=json.loads(await conn.recv())
            if valid(msg):return msg
        raise AssertionError('state not received')
    seen=await until(b[0],lambda x:any(p['wave'] for p in x['upsert']))
    assert abs(seen['upsert'][0]['x']-a[1]['self']['x'])<=4.501
    async def drive(act,x=0,y=0):
        # Both players stay present for the full flight and landing.
        await send(b)
        ws,m=a
        m['seq']+=1
        await ws.send(json.dumps(dict(epoch=m['epoch'],seq=m['seq'],x=x,y=y,run=True,stroll=True,act=act,wave=False,point='')))
        # After checking the first airborne upsert below, drain the observer
        # on every step. Otherwise the block assertion reads old movement
        # snapshots and may exhaust its 16-frame budget before 'gone'.
        player=until(ws,lambda v:v['seq']==m['seq'])
        if act==1:return (await player)['self']
        mine,other=await asyncio.gather(player,until(b[0],lambda v:v['seq']==b[1]['seq']))
        return mine['self']
    jump=await drive(1,0,-1)
    assert 0<jump['travel'][2]<.35 and jump['travel'][3]>0
    airborne=await until(b[0],lambda v:any(r['travel'][2]>0 for r in v['upsert']))
    assert airborne['upsert'][0]['id']==jump['id']
    burst=await drive(2,0,-1)
    assert burst['travel'][4]==10 and burst['travel'][5]==70
    retry=await drive(2,1,0)
    assert retry['travel'][4]==7 and retry['travel'][5]==67
    assert abs(burst['x']-retry['x'])<.0001 and retry['y']<burst['y']
    halted=await drive(4)
    assert halted['travel'][4]==0 and halted['travel'][0:2]==[0,0]
    for i in range(11):landed=await drive(0)
    assert landed['travel'][2]==0 and landed['travel'][3]==0
    print("PASS server jump, peer lift, directional burst, cooldown, halt and landing",flush=True)
    d.reader.put('blocks/'+str(d.state['ids']['owner']),dict(blocked=True))
    await until(a[0],lambda x:x['gone'])
    await until(b[0],lambda x:x['gone'])
    d.reader.put('blocks/'+str(d.state['ids']['owner']),dict(blocked=False))
    await until(a[0],lambda x:x['upsert'])
    new=await join(d,d.reader,code)
    assert new[1]['epoch']!=b[1]['epoch']
    await asyncio.wait_for(b[0].wait_closed(),2)
    d.reader.post('channels/%s/leave'%d.state['photo'],{})
    await asyncio.wait_for(new[0].wait_closed(),2)
    await a[0].close()
    d.reader.post('channels/%s/join'%d.state['photo'],{})
    print('PASS guest, version, invite eligibility, motion bound, wave, two-way block, replace, membership revocation',flush=True)
async def run(d,clients):
    data=[]
    for count in [2,10,30]:
      for lag in [.08,.18,.35]:
        peers=[];rng=random.Random(101);start={};samples=[];visible=[];ticks=[];stats=[0,0,0]
        for user in clients[:count]:
            peers.append(await join(d,user,peers[0][1]['roomId'] if peers else ''))
        async def receive(i):
            async for text in peers[i][0]:
                stats[1]+=len(text);p=json.loads(text)
                if i==1:
                    ticks.append([p['serverTick'],time.monotonic()])
                    for r in p['upsert']:
                        if r['id']==peers[0][1]['self']['id']:
                            seq=round((r['x']-peers[0][1]['self']['x'])/.09)
                            if ('peer',seq) in start:
                                visible.append(round((time.monotonic()-start.pop(('peer',seq)))*1000,2))
                    for r in p['upsert']:
                        if r['id']==peers[0][1]['self']['id'] and r['wave'] and start.get('wave'):
                            samples.append(round((time.monotonic()-start.pop('wave'))*1000,2))
                if i==0 and p['seq'] in start:
                    a=start.pop(p['seq']);samples.append(round((time.monotonic()-a)*1000,2))
        jobs=[asyncio.create_task(receive(i)) for i in range(count)]
        t=time.monotonic()
        async def batch(k):
            born=time.monotonic()
            await asyncio.sleep(lag)
            for i,a in enumerate(peers):
                if rng.random()<.03 and k!=6:stats[2]+=1;continue
                if i==0:
                    start[a[1]['seq']+1]=born
                    start[('peer',a[1]['seq']+1)]=born
                    if k==6:start['wave']=born
                stats[0]+=await send(a,.02 if i==0 else (1 if k%20<10 else -1),0,k==6 and i==0)
        tasks=[]
        for k in range(65):
            tasks.append(asyncio.create_task(batch(k)));await asyncio.sleep(.05)
        await asyncio.gather(*tasks);await asyncio.sleep(.32)
        for j in jobs:j.cancel()
        seconds=time.monotonic()-t
        await asyncio.gather(*(a[0].close() for a in peers))
        assert len(samples)>14 and 'wave' not in start
        assert len(visible)>12,(len(visible),count,lag)
        intervals=[round((b[1]-a[1])*1000,2) for a,b in zip(ticks,ticks[1:])]
        row=dict(peer_position_ms=visible,peer_p95=sorted(visible)[int(.95*len(visible))],receive_interval_ms=intervals,users=count,lag_ms=round(lag*1000),drops=stats[2],payload_Bps_per_client=round(sum(stats[:2])/seconds/count),ack_and_wave_ms=samples,p95=sorted(samples)[int(.95*len(samples))],rssKiB=int(next(x for x in Path('/proc/%d/status'%d.server.pid).read_text().splitlines() if x.startswith('VmRSS')).split()[1]))
        print('PASS',count,row['lag_ms'],row['p95'],row['peer_p95'],row['payload_Bps_per_client'],flush=True)
        data.append(row);(out/('load-final.json' if 'final' in sys.argv else 'load.json')).write_text(json.dumps(data,indent=1))
def main(d):
    d.start();d.users();d.seed();d.reader.post('channels/%s/join'%d.state['photo'],{})
    asyncio.run(check(d))
    if 'load' not in sys.argv:return
    time.sleep(61)
    for i in range(26):
        d.guest.post('register',dict(username='demo-pond'+str(i),nickname='Test '+str(i),password=d.state['secret']))
    time.sleep(61)
    clients=[d.owner,d.reader,d.dev,d.other]+[d.login('pond'+str(i)) for i in range(26)]
    for c in clients[2:]:c.post('channels/%s/join'%d.state['photo'],{})
    asyncio.run(run(d,clients))
if __name__=='__main__':
 with tempfile.TemporaryDirectory() as tmp:
    d=demo.Demo(Path(tmp)/'db')
    try:main(d)
    finally:
        d.stop()
        if d.log.exists():
            for line in d.log.read_text().splitlines():
                if 'Caused by:' in line:print(line[:115])
