import fs from 'node:fs';
import assert from 'node:assert/strict';
import {Motion} from '../../dku-online/native/motion.mjs';
import {Orbit} from '../../dku-online/native/orbit.mjs';
import {JUMP,DASH,HALT} from '../../dku-online/native/travel.mjs';
const root='dku-online/native/pack/',d=JSON.parse(fs.readFileSync(root+'campus.json'));
const grids=Object.fromEntries(Object.keys(d.scenes).map(k=>[k,fs.readFileSync(root+k+'.stand')]));
const s=new Motion(d,grids),t=s.travel,k=d.meterScale,rows=[];
s.stroll=true;
const north=()=>(d.spawn.y-s.y)/k;
function start(x,n){
  t.reset();s.x=d.spawn.x+x*k;s.y=d.spawn.y-n*k;s.scene='campus';
  assert(s.clear(s.x,s.y));rows.push([s.x,s.y]);
}
function drive(n,x=0,y=0,bits=0,run=true){
  for(let i=0;i<n;i++){
    const input=[x,y,run,i===0?bits:0,s.stroll];
    assert.equal(t.step(s,...input),'');
    assert(s.clear(s.x,s.y));
    rows.push([input,[s.x,s.y,t.vx,t.vz,t.height,t.vertical,t.dash,t.cooldown,t.land,t.buffer,t.floor]]);
  }
}
start(0,0);
drive(1,0,-1);assert(t.vz<0&&t.vz>-.4);
drive(20,0,-1);assert.equal(-t.vz,d.cast.gaits.run);
drive(8);assert(!t.moving);
drive(18,0,0,JUMP);assert(t.height>.9&&t.height<.92);
drive(2,0,0,JUMP);assert(t.vertical<0);
drive(18);assert.equal(t.height,0);assert(t.land>0);
drive(1,1,0,DASH);assert.equal(t.dash,12);
drive(1,-1,0,DASH);assert(t.vx>8&&t.cooldown===71);
drive(1,0,0,HALT);assert(!t.moving&&t.dash===0);
drive(70);assert.equal(t.cooldown,0);
drive(1,0,-1,DASH);assert(t.vz< -8);
start(-2.42,2);
drive(40,0,-1);assert.equal(t.height,.42);
drive(66,0,-1);assert(north()<=6.525&&north()>6.45&&t.height===0);
drive(45,0,-1,JUMP);assert(north()>8&&t.vertical===0);
start(-2.42,5.95);
drive(13,0,-1,DASH);assert(north()<=6.525);
drive(40,0,-1,JUMP);assert(north()>7.5);
start(0,0);
drive(33,0,0,JUMP);drive(7,0,0,JUMP);assert(t.vertical>0);
drive(40);
s.stroll=false;drive(1,0,-1,0,false);assert(Math.abs(north()*k-1.5)<.00001);
drive(1,0,0,HALT);assert(!t.moving);
const o=new Orbit();
assert.equal(o.boom({...s,clear:()=>false},6,.3),3.48);
assert.equal(o.boom({...s,clear:()=>true},6,.3),6);
o.drag(0,3000,1200,760,4);o.advance(.02,true);assert(Math.abs(o.elevation(4)-.075)<1e-9);
fs.writeFileSync('build/native/app/stride-test.json',JSON.stringify(rows));
console.log('PASS travel',rows.length-4,'ticks, acceleration, landing, buffering, dash lock, steps, beam, board, boom');
