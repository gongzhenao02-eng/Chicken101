import assert from 'node:assert/strict';
import fs from 'node:fs';
import {Lap,bestTime,timeLabel} from '../../dku-online/native/lap.mjs';
import {router} from '../../dku-online/native/route.mjs';
import {blank,valid} from '../../dku-online/native/save.mjs';
import {Motion} from '../../dku-online/native/motion.mjs';

const data=JSON.parse(fs.readFileSync('dku-online/native/pack/campus.json'));
const grids=Object.fromEntries(Object.keys(data.scenes).map(id=>[id,new Uint8Array(fs.readFileSync('dku-online/native/pack/'+id+'.stand'))]));
const s=new Motion(data,grids);
assert.equal(Object.keys(data.moments).length,12);
assert.deepEqual(data.stamps['campus-observer'],{zh:'校园十二景',en:'Twelve Campus Views'});
const cells=new Set(),{plan}=router(data);
assert(plan(s,'track')?.points.length);
const lap=new Lap(),journal=blank(s),path=data.startLine.path;
assert(valid(s,{...journal,marker:'track'}));
assert(!lap.arm(s));
const visit=i=>{[s.x,s.y]=path[(path.length+i)%path.length];};
for(const direction of [1,-1]){
  visit(0);assert(lap.arm(s));
  for(let i=1;i<=path.length;i++){
    visit(i*direction);
    assert.equal(lap.tick(s,journal,i*(direction===1?300:250)),i===path.length?'trackFinish':'');
  }
}
assert.equal(bestTime(journal),99750);
assert.equal(timeLabel(bestTime(journal)),'1:39.75');
assert.equal(journal.progress.length,1);
visit(0);lap.arm(s);visit(120);assert.equal(lap.tick(s,journal,1000),'trackFailed');
visit(0);lap.arm(s);s.stroll=false;assert.equal(lap.tick(s,journal,1000),'trackFailed');
visit(0);lap.arm(s);
for(let i=1;i<=500;i++){visit(i%2);assert.equal(lap.tick(s,journal,i*100),'');}
assert.equal(lap.travelled,0);
Object.assign(s,{x:data.spawn.x,y:data.spawn.y});
console.log('PASS west start, both lap directions, record replacement, board, jump and backtracking');
assert.deepEqual(data.walks.map(r=>r.ids.length),[4,5,3]);
assert.deepEqual(new Set(data.walks.flatMap(r=>r.ids)),new Set(Object.keys(data.moments)));
for(const room of Object.values(data.roomCodes))assert(plan(s,room)?.points.length,room);
for(const id of Object.keys(data.moments)){
  assert(valid(s,{...blank(s),marker:id}));
  const trip=plan(s,id);
  assert(trip?.points.length&&trip.cost>0,id);
}
assert(!valid(s,{...blank(s),marker:'moment:invented'}));
assert.equal(new Set(data.lanes.map(l=>l.zone)).size,24);
for(const lane of data.lanes){
  assert(data.cast.people[lane.look]);
  if(lane.loop){
    for(const [i,[x,y]] of lane.loop.entries()){
      const [a,b]=lane.loop[(i+1)%lane.loop.length];
      for(let j=0;j<=8;j++)assert(s.clear(x+(a-x)*j/8,y+(b-y)*j/8),lane.zone+' '+i);
    }
  }else for(let i=0;i<=lane.length;i++)assert(s.clear(lane.x+i*lane.dx,lane.y+i*lane.dy),lane.zone);
}
console.log('PASS solo navigation, save marker, 6 building prefixes and '+data.lanes.length+' clear paths');
for(const [id,m] of Object.entries(data.moments)){
  assert.equal(m.id,id);assert.equal(m.scene,'campus');assert.equal(m.title.length,2);assert.equal(m.details.length,3);
  assert(s.clear(m.x,m.y,'campus'),id+' must be walkable');
  assert(!cells.has(m.x+','+m.y),id+' must be unique');cells.add(m.x+','+m.y);
  Object.assign(s,{scene:'campus',x:m.x,y:m.y});assert.equal(s.nearest(),id,id+' must be interactable');
}
console.log('PASS 12 bilingual campus views are clear and interactable');
// Follow the actual oval using only an analogue direction and run input.
for(const direction of [1,-1]){
  const run=new Motion(data,grids),timeTrial=new Lap(),record=blank(run);
  [run.x,run.y]=path[0];
  assert(timeTrial.arm(run));
  let outcome='';
  for(let frame=0;frame<9500&&!outcome;frame++){
    const [x,y]=path[(timeTrial.at+5*direction+path.length)%path.length];
    const dx=x-run.x,dy=y-run.y,n=Math.hypot(dx,dy);
    assert.equal(run.travel.step(run,dx/n,dy/n,true,0,run.stroll),'');
    outcome=timeTrial.tick(run,record,frame*1000/60);
    assert(run.clear(run.x,run.y));
  }
  assert.equal(outcome,'trackFinish');
  console.log('PASS running under travel physics',direction,timeLabel(timeTrial.result));
}
