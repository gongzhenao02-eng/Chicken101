import assert from 'node:assert/strict';
import fs from 'node:fs';
import {sample,Stride,wrap} from '../../dku-online/native/stride.mjs';
import {Motion} from '../../dku-online/native/motion.mjs';
const path='dku-online/native/pack/',d=JSON.parse(fs.readFileSync(path+'campus.json'));
const grids=Object.fromEntries(Object.keys(d.scenes).map(k=>[k,fs.readFileSync(path+k+'.stand')]));
const dirs=[[0,1],[1,1],[1,0],[1,-1],[0,-1],[-1,-1],[-1,0],[-1,1]];
const s=new Motion(d,grids);
s.stroll=true;
const q=(a,n)=>a.sort((a,b)=>a-b)[Math.floor((a.length-1)*n)];
// Bind-space ankle transform. Support is the sole centre directly below the ankle.
function foot(keys,side){
  const [x,y,z]=keys['Hips@'],[hip,,roll]=keys['Thigh'+side],knee=keys['Shin'+side][0];
  const drop=.418*(Math.cos(hip)+Math.cos(hip+knee));
  return [x+Math.sin(roll)*drop,y+.836-Math.cos(roll)*drop,z-.418*(Math.sin(hip)+Math.sin(hip+knee))];
}
// Check the distance advanced by a quarter cycle for every playable rig.
for(const [id,recipe] of Object.entries(d.cast.people)){
  if(recipe.kind!=='player')continue;
  for(const running of [true,false]){
    const clip=d.cast.clips[running?'run':'walk'];
    const step=new Stride(d.cast);
    for(let i=0;i<12;i++)step.tick(0,clip.stride*recipe.heightScale/48,1/60,true,false,{stroll:true,running},id,'',false);
    assert(Math.abs(step.phase-.25)<1e-6,'scaled stride '+id);
  }
}
const report=[];
for(const field of [false,true])for(const fps of [30,60,120])for(const running of [false,true]){
  let drift=[],height=[],worst=[0],stops=0;
  const name=running?'run':'walk',clip=d.cast.clips[name];
  for(const [vx,vy] of dirs){
    let cycle=new Stride(d.cast),last={},root=0,active=0;
    s.scene='campus';s.x=field?1589:d.spawn.x;s.y=field?464:d.spawn.y;s.portal=false;s.lock='';s.running=running;
    cycle.yaw=Math.atan2(vx,vy);
    for(let i=1;i<=10*fps;i++){
      const x=s.x,y=s.y;
      const count=Math.floor(i*60/fps)-Math.floor((i-1)*60/fps);
      for(let n=0;n<count;n++)s.step(vx,vy,running);
      if(!count)continue;
      const dx=(s.x-x)/d.meterScale,dz=(s.y-y)/d.meterScale,delta=Math.hypot(dx,dz);
      const row=cycle.tick(dx,dz,count/60,true,false,s,'01-qinghe','',false);
      if(!delta){assert.equal(row.name,'blocked');stops++;last={};continue;}
      if(Math.abs(delta-count*d.cast.gaits[name]/60)>1e-4){last={};continue;}
      root+=delta;active++;
      const keys=sample(d.cast.clips[row.name],row.p);
      for(const [side,[lo,hi]] of Object.entries(clip.contact)){
        if(row.p<lo||row.p>=hi){delete last[side];continue;}
        const pos=foot(keys,side).map(v=>v*d.cast.people['01-qinghe'].heightScale);pos[2]+=root;
        height.push(pos[1]);
        if(!last[side])last[side]=pos;
        const err=100*Math.hypot(pos[0]-last[side][0],pos[2]-last[side][2])/.284;
        drift.push(err);
        if(err>worst[0])worst=[err,vx,vy,i,side,row.p];
      }
    }
    assert(active>0);assert(cycle.contacts<40);if(field)assert.equal(active,Math.min(60,fps)*10);
  }
  const result={field,name,fps,samples:drift.length,median:q(drift,.5),p95:q(drift,.95),worst,minY:q(height,0),maxY:q(height,1),stops};
  report.push(result);
  console.log(JSON.stringify(result,(k,v)=>typeof v==='number'?+v.toFixed(4):v));
}
for(const x of report)assert(x.median<=5);
assert.equal(Math.abs(wrap(Math.PI*2-.1))<.11,true);
const test=new Stride(d.cast);
for(let i=0;i<120;i++)assert.equal(test.tick(0,0,1/60,true,false,s,'legacy','',false).name,'blocked');
assert.equal(test.contacts,0);
for(let i=0;i<120;i++)test.tick(0,1.44/60,1/60,true,false,{stroll:true,running:false},'legacy','',false);
assert.equal(test.contacts,4);
for(const run of [true,false]){
  const m=new Motion(d,grids);m.step(1,0,run);
  assert(Math.abs(m.x-d.spawn.x-(run?135:90)/60)<1e-6);
}
console.log("PASS 96 ten-second fixed-step routes (48 unobstructed), contacts across loops, blocked stance, old speed, shortest arc");
