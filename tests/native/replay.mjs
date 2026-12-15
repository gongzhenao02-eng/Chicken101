import fs from 'node:fs';
import assert from 'node:assert/strict';
import {Motion} from '../../dku-online/native/motion.mjs';
const root='dku-online/native/pack/';
const data=JSON.parse(fs.readFileSync(root+'campus.json'));
const grids=Object.fromEntries(Object.keys(data.scenes).map(k=>[k,fs.readFileSync(root+k+'.stand')]));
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
for(const {outside:p,dx,dy} of data.doors){
  for(let i=-4;i<=4;i++)for(let j=-2;j<=2;j++){
    const at=index(p.x+dx*j+i*dy,p.y+dy*j-i*dx);
    const u=at%w-p.x,v=Math.floor(at/w)-p.y;
    const offset=u*dx+v*dy+data.motion.plane;
    if(offset>0&&offset<=1&&Math.abs(u*dy-v*dx)<=data.motion.halfWidth)
      barriers.set(at,at-dx-w*dy);
  }
}
for(let i=0;i<total;i++){
  const at=queue[i];
  for(const next of [at-1,at+1,at+w,at-w]){
    if(prev[next]!==-1||barriers.get(at)===next||!sim.clear(next%w,Math.floor(next/w)))continue;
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
for(const d of data.doors){
  for(const [p,scene] of [[d.outside,'campus'],[d.inside,d.scene],[d.sill,'campus']]){
    const [e,s]=sim.world(p.x,p.y,scene);
    assert(Math.hypot(e-p.east,s+p.north)*data.meterScale<.05,d.id);
  }
  const {outside:p,dx,dy}=d;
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
    const steps=[...to(west.outside.x-4,west.outside.y),[1,0,5],[1,0,29],[0,-1,17],
      [1,0,4],[-1,0,4],[0,-1,1],[0,1,2],[0,1,4],[0,-1,5]];
    const events=execute(d.id,steps);
    assert.deepEqual(events.filter(x=>x.startsWith('door:')),[west.id,d.id,d.id,d.id]);
    continue;
  }
  assert(path,d.id);
  const events=execute(d.id,[...path,[-dx,-dy,n+5],[dx,dy,6]]);
  if(events.filter(x=>x.startsWith('door:')).join()!==[d.id,d.id].join())results.push([d.id,events,runs.at(-1).scene]);
}
assert.deepEqual(execute('portal',[[0,-1,38],[1,0,26],[-1,0,10]]),['point:south-gate-space','point:south-gate-space']);
execute('diagonal',[[1,1,120],[-1,1,50],[0,-1,85]]);
fs.writeFileSync('build/native/app/replay.json',JSON.stringify(runs));
console.log(total,'grid nodes;',runs.length,'replays;',results.length,'door errors',results.slice(0,6));
assert.equal(results.length,0);
