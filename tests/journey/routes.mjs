import fs from 'node:fs';
import assert from 'node:assert/strict';
import os from 'node:os';
import {router} from '../../dku-online/src/native/route.ts';
import {find} from '../../dku-online/design/finder.js';
const base='build/native/app/pack/',d=JSON.parse(fs.readFileSync(base+'campus.json'));
const out='build/journey/';fs.mkdirSync(out,{recursive:true});
const gold=fs.readFileSync('shared/journey/gold.tsv','utf8').trim().split('\n').map(l=>l.split('\t'));
const rows=gold.map(([q,target])=>[q,target,...find(d.finder,q).slice(0,3).map(t=>t.id)]);
const misses=rows.filter(r=>!r.slice(2).includes(r[1]));
fs.writeFileSync(out+'queries.tsv','\ufeffquery\texpected\t1\t2\t3\n'+rows.map(r=>r.join('\t')).join('\n'));
console.log('Gold',gold.length,'Top1',rows.filter(r=>r[1]===r[2]).length,'Top3 misses',misses);
for(const q of ['zz','XQ','no such building xz','','不存在的天台教室'])assert.equal(find(d.finder,q).length,0);
const ten=Array(10).fill(d.finder).flat(),times=[];
for(let i=0;i<300;i++){
 const a=performance.now();find(ten,gold[i%gold.length][0]);times.push(performance.now()-a);
}
console.log(os.cpus()[0].model,process.version,'10x',ten.length,'300 queries P95 ms',times.sort((a,b)=>a-b)[284]);
const graph=router(d),origin={...d.spawn,scene:'campus'},cases=[],bad=[];
const masks=Object.fromEntries(Object.keys(d.scenes).map(k=>[k,fs.readFileSync(base+k+'.stand')]));
function check(plan,scene){
  if(!plan)return false;
  const {coords,ports}=d.nav;
  const portal=new Map(ports.flatMap(([a,b,k])=>[[a+','+b,d.targets[k].id],[b+','+a,'campus']]));
  const list=plan.all;
  for(let i=1;i<list.length;i++){
    const key=portal.get(list[i-1]+','+list[i]);
    if(key){scene=key==='campus'?key:d.doors.find(t=>t.id===key).scene;continue;}
    const [x,y]=coords[list[i-1]],[u,v]=coords[list[i]],n=Math.ceil(Math.hypot(u-x,v-y)*4);
    for(let j=0;j<=n;j++){
      const f=n?j/n:0,p=Math.round(x+(u-x)*f),q=Math.round(y+(v-y)*f),at=q*d.scenes[scene].w+p;
      if(!(masks[scene][at>>3]&(1<<(at&7))))return false;
    }
  }
  return true;
}
for(const t of d.doors){
 const expected=t.replacement||t.id,door=d.doors.find(x=>x.id===expected),a=graph.plan(origin,t.id),b=graph.plan({...door.outside,scene:'campus'},'place:south-gate');
 if(!a||a.goal!==expected||!check(a,'campus')||!check(b,'campus'))bad.push(t.no);
 cases.push([t.no,t.id,expected,Math.round(a?.cost),Math.round(b?.cost),a?.transfers.join(' > '),b?.transfers.join(' > ')]);
}
fs.writeFileSync(out+'routes.tsv','\ufeffno\tid\tdestination\tout\treturn\tvia\treturnVia\n'+cases.map(r=>r.join('\t')).join('\n'));
console.log('72 outbound + 72 returns, clearance or destination failures',bad);
for(const id of ['npc:library-it','npc:ccte-reception','point:clubs','resource:mail-center','club:heart','point:south-gate-space','place:water-pavilion']){
 const a=graph.plan(origin,id);assert(check(a,'campus'),id);
}
assert.equal(graph.plan(origin,'candidate:library-west'),null);
assert.equal(graph.plan(origin,'resource:eprint').goal,d.doors[14].id);
assert.equal(graph.plan({...d.doors[9].outside,scene:'campus'},'place:innovation-building').goal,d.doors[9].id);
assert.equal(graph.plan({...d.doors[14].inside,last:d.doors[14].id,scene:'library'},'place:library').inside,true);
assert.deepEqual(bad,[]);assert.deepEqual(misses,[]);
fs.writeFileSync('build/native/app/gold.json',JSON.stringify(gold));

// Reuse one target across different origins, then reverse a portal and change
// target. Check the nearest door against separate single-entrance searches.
const dorm='place:undergraduate-student-residence-courtyard';
const walk=[origin,...d.doors.filter(t=>t.active).filter((_,i)=>i%11===0).map(t=>({...t.outside,scene:'campus'}))];
const costs=walk.map(here=>graph.plan(here,dorm));
for(const [i,here] of walk.entries()){
 const costsByDoor=d.targets[dorm].doors.map(k=>graph.plan(here,k)?.cost??Infinity);
 assert(Math.abs(Math.min(...costsByDoor)-costs[i].cost)<1e-5);
 assert(check(costs[i],'campus'));
}
for(const door of d.doors.filter(t=>t.active).filter((_,i)=>i%7===0)){
 const here={...door.inside,scene:door.scene,last:door.id};
 const a=graph.plan(here,'place:south-gate');
 assert(check(a,here.scene)&&a.transfers.length>0);
 assert.equal(graph.plan(here,door.id).inside,true);
 assert(check(graph.plan(origin,'npc:library-it'),'campus'));
}
console.log('PASS route reuse, multi-entry minimum, room transfers and target changes');
