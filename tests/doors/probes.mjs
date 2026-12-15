import {Motion} from '../../dku-online/native/motion.mjs';
import {blank,recoverDoors,valid,restore,mainKey,persist} from '../../dku-online/native/save.mjs';
import fs from 'node:fs';
import assert from 'node:assert/strict';
const pack='dku-online/native/pack/',d=JSON.parse(fs.readFileSync(pack+'campus.json'));
const grids=Object.fromEntries(Object.keys(d.scenes).map(k=>[k,fs.readFileSync(pack+k+'.stand')]));
const data=[],errors=[];
for(const a of d.doors){
 const {id,dx:u,dy:v}=a,s=new Motion(d,grids);
 const target=d.targets[id],replacement=s.doors[a.replacement]||a;
 assert.equal(target.x,replacement.outside.x);assert.equal(target.y,replacement.outside.y);
 assert.equal(d.words['target.'+id+'.title'][0],a.title);
 assert.equal(d.doorAliases[a.title],id);
 assert.equal(Math.hypot(u,v),1);
 assert(s.clear(a.outside.x,a.outside.y)&&s.clear(a.inside.x,a.inside.y,a.scene));
 const old={...blank(s),scene:a.scene,x:a.inside.x,y:a.inside.y,last:a.title,saved:[a.title],marker:id};
 const store=new Map([[mainKey,JSON.stringify(old)]]),storage={getItem:k=>store.get(k)||null,setItem:(k,v)=>store.set(k,v)};
 const {j,blocked}=restore(s,storage);assert(!blocked&&valid(s,j));
 assert.equal(j.last,replacement.id);assert.equal(j.marker,replacement.id);assert.deepEqual(j.saved,[id]);assert.deepEqual(recoverDoors(s,j),j);
 persist(Object.assign(s,{x:j.x,y:j.y,last:j.last,scene:j.scene}),j,storage);
 assert.deepEqual(JSON.parse(store.get(mainKey+'.bak')),old);
 assert.equal(restore(s,storage).j.last,replacement.id);
 for(const [tag,advance,lateral,run,offset] of [
  ['walk',1,0,false,0],['run',1,0,true,0],['diagonal',1,.35,true,0],
  ['graze',0,1,true,0],['stop',0,0,false,0],['away',-1,0,false,0],['edge',1,0,true,3.6]]){
    const sim=new Motion(d,grids);
    const x=a.trigger.x+u*.65-v*offset,y=a.trigger.y+v*.65+u*offset;
    Object.assign(sim,{x,y});
    const ax=-advance*u-lateral*v,ay=-advance*v+lateral*u;
    const got=sim.step(ax,ay,run),expected=a.active&&advance>0&&!offset?id:'';
    if(got!==expected)errors.push([a.no,tag,got,expected]);
    data.push({id,tag,x,y,ax,ay,run,expected});
 }
 if(a.active){
    const sim=new Motion(d,grids);sim.x=a.outside.x;sim.y=a.outside.y;
    const events=[];
    for(let i=0;i<6;i++){const event=sim.step(-u,-v,true);if(event){events.push(event);break;}}
    assert.deepEqual(events,[id],id);
 }
}
console.log('Directional cases',data.length,'failures',errors.length,errors.slice(0,9));
assert.deepEqual(errors,[]);
fs.writeFileSync('build/native/app/doors-test.json',JSON.stringify(data));
console.log('PASS 72 aliases, cold migration, idempotent read, original backup, protected bookmarks and correct door names');
// The observatory is only 5.6 game units deep. Continuous input can walk out the far door
// on a later physics tick. A single rendered client frame must stop at the first crossing.
for(const a of d.doors.slice(68,70)){
 const sim=new Motion(d,grids);sim.x=a.outside.x;sim.y=a.outside.y;
 const events=[];
 for(let i=0;i<6;i++){const e=sim.step(-a.dx,-a.dy,true);if(e)events.push(e);}
 assert.deepEqual(events,[a.id,d.doors.find(t=>t.scene===a.scene&&t.id!==a.id).id]);
}
