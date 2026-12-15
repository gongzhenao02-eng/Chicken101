import fs from 'node:fs';
import assert from 'node:assert/strict';
import {Motion} from '../../dku-online/native/motion.mjs';
const root='dku-online/native/pack/';
const data=JSON.parse(fs.readFileSync(root+'campus.json'));
const grids=Object.fromEntries(Object.keys(data.scenes).map(k=>[k,fs.readFileSync(root+k+'.stand')]));
const active=data.doors.filter(d=>d.active);
const retired=data.doors.filter(d=>!d.active);
assert.equal(active.length+retired.length,72);
assert.deepEqual(retired.map(d=>d.no),[2,3,7,8,16,55]);
const sim=new Motion(data,grids);
const {w,h}=data.scenes.campus;
const index=(x,y)=>Math.round(y)*w+Math.round(x);
const start=index(sim.x,sim.y);
const prev=new Int32Array(w*h).fill(-1),queue=new Int32Array(w*h);
queue[0]=start;prev[start]=start;
let total=1;
// Block only inward crossings while finding approach routes. Sideways travel
// along a narrow doorway remains legal. Integer paths are then physically replayed.
const barriers=new Map();
for(const {trigger:p,dx,dy} of active){
  for(let i=-4;i<=4;i++)for(let j=-2;j<=2;j++){
    const at=index(p.x+dx*j+i*dy,p.y+dy*j-i*dx);
    const u=at%w-p.x,v=Math.floor(at/w)-p.y;
    const offset=u*dx+v*dy+data.motion.plane;
    if(offset>0&&offset<=1&&Math.abs(u*dy-v*dx)<=data.motion.halfWidth)
      barriers.set(at,at-dx-w*dy);
  }
}
const orbit=data.targets['point:south-gate-space'];
for(let i=0;i<total;i++){
  const at=queue[i];
  for(const next of [at-1,at+1,at+w,at-w]){
    if(prev[next]!==-1||barriers.get(at)===next||!sim.clear(next%w,Math.floor(next/w)))continue;
    // No scripted route should open a modal and lose part of the physics step.
    if(Math.abs(next%w-orbit.x)<8&&Math.abs(Math.floor(next/w)-orbit.y)<6)continue;
    prev[next]=at;queue[total++]=next;
  }
}
const runs=[],results=[];
const to=(x,y)=>{
  let at=index(x,y),path=[];
  if(!(prev[at]>=0))throw Error('no path '+[x,y]);
  while(at!==start){
    const step=at-prev[at],dx=Math.abs(step)===1?step:0,dy=dx?0:step/w;
    const last=path.at(-1);
    if(last&&last[0]===dx&&last[1]===dy)last[2]++;
    else path.push([dx,dy,1]);
    at=prev[at];
  }
  return [[Math.round(sim.x)-sim.x,Math.round(sim.y)-sim.y,1],...path.reverse()];
};
function execute(id,moves){
  const s=new Motion(data,grids),events=[];
  for(const [dx,dy,n] of moves)for(let i=0;i<n;i++){
    const e=s.step(dx/1.5,dy/1.5);
    if(e)events.push(e);
    assert(s.clear(s.x,s.y),id);
  }
  runs.push({id,moves,events,x:s.x,y:s.y,scene:s.scene});
  return events;
}
for(const d of active){
  for(const [p,scene] of [[d.outside,'campus'],[d.inside,d.scene],[d.sill,'campus']]){
    const [e,s]=sim.world(p.x,p.y,scene);
    assert(Math.hypot(e-p.east,s+p.north)*data.meterScale<.05,d.id);
  }
  const {trigger:p,dx,dy}=d;
  let path,n;
  for(const shift of [0,1,-1,2,-2]){
    for(n=4;n>=1;n--){
      try{path=to(p.x+n*dx+shift*dy,p.y+n*dy-shift*dx);break;}catch{}
    }
    if(path)break;
  }
  if(!path&&d.scene==='water-pavilion'&&dy===-1){
    // The standing mask separates the north deck from the shore. Walk through
    // the west entrance and turn around on the deck; never carve into water.
    const west=data.doors.find(g=>g.scene===d.scene&&g.dx===-1);
    const steps=[...to(west.outside.x-4,west.outside.y),[1,0,9],[1,0,29],[0,-1,17],
      [1,0,4],[-1,0,4],[0,-1,1],[0,1,6],[0,1,4],[0,-1,5]];
    const events=execute(d.id,steps);
    assert.deepEqual(events.filter(x=>x.startsWith('door:')),[west.id,d.id,d.id,d.id]);
    continue;
  }
  assert(path,d.id);
  const events=execute(d.id,[...path,[-dx,-dy,n+5],[dx,dy,6]]);
  if(events.filter(x=>x.startsWith('door:')).join()!==[d.id,d.id].join())results.push([d.id,events,runs.at(-1).scene]);
}
assert.deepEqual(execute('axis',[[0,-1,65]]),[]);
assert.deepEqual(execute('portal',[[0,-1,38],[1,0,26],[-1,0,10]]),['point:south-gate-space','point:south-gate-space']);
assert.deepEqual(execute("portal-south",[[0,-1,30],[1,0,14],[0,-1,10]]),["point:south-gate-space"]);
assert.deepEqual(execute("portal-north",[[0,-1,50],[1,0,14],[0,1,16]]),["point:south-gate-space"]);
execute('diagonal',[[1,1,120],[-1,1,50],[0,-1,85]]);
// Find another exit in each multi-door interior. Start at the first
// physical crossing of the earlier route, then walk along free grid edges.
if(results.length)console.error("same-door",results);
const failures=[],isolated=[];
let alternate=0;
for(const first of active){
  const exits=active.filter(d=>d.scene===first.scene&&d.id!==first.id);
  if(!exits.length){isolated.push({id:first.id,reason:'single operational entrance'});continue;}
  const route=runs.find(r=>r.id===first.id), s=new Motion(data,grids), path=[];
  reached:for(const [x,y,n] of route.moves){
    for(let i=0;i<n;i++){
      const event=s.step(x/1.5,y/1.5);
      if(event===first.id&&s.scene===first.scene){
        path.push([x,y,i+1]);break reached;
      }
    }
    path.push([x,y,n]);
  }
  assert.equal(s.scene,first.scene);
  const {w,h}=data.scenes[s.scene],at=(x,y)=>Math.round(y)*w+Math.round(x);
  const root=at(s.x,s.y),queue=[root],prev=new Int32Array(w*h).fill(-1);
  prev[root]=root;
  const barriers=new Map();
  for(const {inside:p,dx,dy} of exits){
    for(let i=-4;i<=4;i++)for(let j=-2;j<=2;j++){
      const a=at(p.x+dx*j+i*dy,p.y+dy*j-i*dx),u=a%w-p.x,v=Math.floor(a/w)-p.y;
      const before=-u*dx-v*dy+data.motion.plane;
      if(before>0&&before<=1&&Math.abs(u*dy-v*dx)<=data.motion.halfWidth)barriers.set(a,a+dx+dy*w);
    }
  }
  for(let i=0;i<queue.length;i++)for(const b of [queue[i]+1,queue[i]-1,queue[i]+w,queue[i]-w]){
    if(prev[b]!==-1||barriers.get(queue[i])===b||!s.clear(b%w,Math.floor(b/w)))continue;
    prev[b]=queue[i];queue.push(b);
  }
  const candidates=exits.map(d=>({d,goal:at(d.inside.x-2*d.dx,d.inside.y-2*d.dy)}));
  const pick=candidates.find(c=>prev[c.goal]>=0);
  if(!pick){
    // Independent component audit without doorway restrictions. An unreachable
    // alternate landing remains an explicit migration gap, never a pass.
    const connected=new Set([root]);
    for(const cell of connected)for(const b of [cell+1,cell-1,cell+w,cell-w]){
      if(!connected.has(b)&&s.clear(b%w,Math.floor(b/w)))connected.add(b);
    }
    if(exits.some(d=>connected.has(at(d.inside.x,d.inside.y))))failures.push(first.id);
    else isolated.push({id:first.id,component:connected.size});
    continue;
  }
  const {goal,d}=pick,segments=[];
  for(let b=goal;b!==root;b=prev[b]){
    const diff=b-prev[b],x=Math.abs(diff)===1?diff:0,y=x?0:diff/w;
    const last=segments.at(-1);
    if(last&&last[0]===x&&last[1]===y)last[2]++;
    else segments.push([x,y,1]);
  }
  path.push([Math.round(s.x)-s.x,Math.round(s.y)-s.y,1],...segments.reverse(),[d.dx,d.dy,4]);
  const actual=execute('alt:'+first.id,path).filter(x=>x.startsWith('door:'));
  if(actual.at(-1)!==d.id||runs.at(-1).scene!=='campus')failures.push([first.id,actual]);
  else alternate++;
}
fs.writeFileSync('build/native/isolated.json',JSON.stringify(isolated,null,2));
console.log(isolated.length,'stand components without another exit');
for(const d of retired){
  const repl=active.find(q=>q.id===d.replacement);
  assert(repl&&repl.scene===d.scene);
  assert(!data.scenes.campus.doors.includes(d.id)&&!data.scenes[d.scene].doors.includes(d.id));
  assert.equal(data.targets[d.id].x,repl.outside.x);
}
assert.equal(alternate+isolated.length+retired.length,data.doors.length);
console.log(alternate,'alternate exits;',failures.length,'failures',failures.slice(0,3));
assert.equal(failures.length,0);
fs.writeFileSync('build/native/app/replay.json',JSON.stringify(runs));
console.log(total,'grid nodes;',runs.length,'replays;',results.length,'door errors',results.slice(0,6));
assert.equal(results.length,0);
