import {Motion} from '../../dku-online/native/motion.mjs';
import {blank,valid,restore,persist,mainKey} from '../../dku-online/native/save.mjs';
import fs from 'node:fs';
import assert from 'node:assert/strict';
const root='dku-online/native/pack/';
const d=JSON.parse(fs.readFileSync(root+'campus.json'));
const s=new Motion(d,Object.fromEntries(Object.keys(d.scenes).map(k=>[k,fs.readFileSync(root+k+'.stand')])));
const store=new Map(),storage={getItem:k=>store.get(k)??null,setItem:(k,v)=>store.set(k,v)};
const j=blank(s);
assert(valid(s,j));
for(const invalid of [{version:3},{owner:'PLAYER'},{token:'secret'},{x:-10},{scene:'library'},{lang:'fr'},{seen:['constructor']},{saved:[{}]},{plans:['a'.repeat(514)]},{zoom:0},{avatar:'../'}]){
  assert(!valid(s,{...j,...invalid}));
}
j.plans.push('test');j.saved.push('resource:it-help');
persist(s,j,storage);
const door=d.doors.find(d=>d.scene==='library');
Object.assign(s,{x:door.inside.x,y:door.inside.y,scene:door.scene,last:door.id});
persist(s,j,storage);
assert.deepEqual(restore(s,storage).j,j);
assert.throws(()=>persist(s,j,{getItem:storage.getItem,setItem:()=>{throw Error('full');}}));
assert.deepEqual(restore(s,storage).j,j);
store.set(mainKey,'{');
assert.equal(restore(s,storage).j.scene,'campus');
assert(restore(s,storage).blocked);
assert.throws(()=>persist(s,j,storage));
assert.equal(store.get(mainKey),'{');
store.set(mainKey,'{"version":99}');
assert(restore(s,storage).blocked);
assert.equal(restore(s,storage).j.saved.length,0);
console.log('Web guest persistence, write failure, recovery, future schema, malformed and owner refusal OK');
const {progress}=await import('../../dku-online/native/tasks.mjs');
const q=blank(s);
q.progress=d.tasks.map(t=>t.id);
q.saved.push('resource:library','club:heart');
const events=['talk:npc:south-guard','mark:place:library','enter:library','talk:npc:library-it','read:resource:it-help','observe:point:tower',
  'talk:npc:library-librarian','sit:library','talk:facility:library-booking','read:resource:room-booking','talk:npc:innovation-project','plan:study',
  'talk:npc:ccte-reception','talk:club:heart','talk:club:heart','talk:club:acg','talk:club:ai','talk:npc:cctw-services','read:mail','observe:point:lake'];
for(const e of events)progress(d,q,e);
assert.deepEqual(q.stamps,['first-footsteps','study-explorer','beyond-classroom']);
assert(valid(s,q));
fs.writeFileSync('build/native/app/tasks-test.json',JSON.stringify({events,progress:q.progress,stamps:q.stamps}));
console.log('3 quest rewards, held bookmarks and duplicate club dialogue OK');
