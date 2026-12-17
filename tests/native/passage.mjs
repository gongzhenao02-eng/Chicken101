import assert from 'node:assert/strict';
import {readFileSync,statSync} from 'node:fs';
import {Motion} from '../../dku-online/native/motion.mjs';
import {Passage,address} from '../../dku-online/native/passage.mjs';
import {router} from '../../dku-online/native/route.mjs';
import {find} from '../../dku-online/design/finder.js';
const root='dku-online/native/';
const read=n=>readFileSync(root+'pack/'+n);
const d=JSON.parse(read('campus.json'));
const s=new Motion(d,Object.fromEntries(Object.keys(d.scenes).map(k=>[k,new Uint8Array(read(k+'.stand'))])));
const nav=router(d),auto=new Passage(s);
const index=d.finder.concat(d.footways);
const queries=['湖心亭','学术楼','会议中心','创新楼','学术广场','图书馆','昆杜广场','社区中心','综合体育馆','博学大道','二期本科生公寓','足球场','访客中心','武大-杜克研究院','行政楼',
 'AB','CC','IB','LIB','CCT','SPC','VCT','WDR','ADB',...d.lookouts.flatMap(x=>x.title)];
for(const q of queries)assert(find(index,q).length,q);
assert.deepEqual(find(index,'CCT').slice(0,2).map(r=>r.id),['place:community-center-e','place:community-center-w']);
for(const code of ['1124','2008'])assert.equal(find(index,'LIB'+code)[0].id,'study:lib-'+code);
for(const [i,t] of d.lookouts.entries()){
  assert(d.targets[t.place],t.place);
  if(t.to.startsWith('door:'))assert(d.doors.find(k=>k.id===t.to)?.active);
  for(const q of t.title)assert(find(index,q).some(r=>r.id===t.place),q);
  assert(statSync(root+'gallery/'+String(i+1).padStart(2,'0')+'.webp').size>10000);
}
for(let i=0;i<4;i++)assert(statSync(root+'gallery/court'+i+'.webp').size>10000);
const ids=[...d.lookouts.map(x=>x.to),...d.footways.map(x=>x[0]),'place:library','place:innovation-building','place:community-center-e'];
assert.equal(ids.length,34);
for(const [id] of d.footways){
  for(const title of d.words['target.'+id+'.title'])assert(find(index,title).some(x=>x.id===id),title);
}
for(const id of ids){
  Object.assign(s,{x:d.spawn.x,y:d.spawn.y});
  const trip=nav.plan(s,id);
  assert(auto.start(trip),id);
  let result='';
  for(let frame=0;auto.route&&frame<20000;frame++){
    const {x,y}=s;
    result=auto.tick();
    assert.equal(s.scene,'campus');
    assert(Math.hypot(s.x-x,s.y-y)<=d.meterScale*3.65/d.motion.hz+.0001);
  }
  assert.equal(result,'arrived',id);
  const [x,y]=trip.points.at(-1);
  assert(Math.hypot(s.x-x,s.y-y)<.02,id);
}
assert(auto.start(nav.plan(s,{kind:'LANDMARK',x:d.spawn.x,y:d.spawn.y,scene:'campus'})));
auto.tick();auto.cancel();
const frozen=[s.x,s.y,s.scene];
auto.tick();assert.deepEqual([s.x,s.y,s.scene],frozen);
for(const i of [0,2,3,4,5,9,10,11,12,15]){
  const {eye:[x,y,z],at:[a,b,c],place}=d.lookouts[i];
  const l=Math.hypot(x-a,y-b,z-c);
  assert.equal(address(d,{x,y,z},{x:(a-x)/l,y:(b-y)/l,z:(c-z)/l}).place,place);
}
const downward={x:0,y:-1,z:0};
assert(address(d,{x:372,y:25,z:0},downward).jet);
assert(address(d,{x:-221,y:25,z:0},downward).water);
assert.equal(address(d,{x:0,y:100,z:0},{x:0,y:1,z:0}),null);
console.log('PASS bilingual searches including all walking stops, two room codes, 34 walks without warps, tap targets, hold, 20 lightweight plates');
