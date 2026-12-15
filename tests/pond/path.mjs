// Repurpose the verified grid trace into 50 ms normalized inputs, without sending positions.
import fs from 'node:fs';
import assert from 'node:assert/strict';
import {Motion} from '../../dku-online/native/motion.mjs';
const root='dku-online/native/pack/',d=JSON.parse(fs.readFileSync(root+'campus.json'));
const masks=Object.fromEntries(Object.keys(d.scenes).map(k=>[k,fs.readFileSync(root+k+'.stand')]));
const runs=JSON.parse(fs.readFileSync('build/native/app/replay.json'));
const r=runs.find(x=>x.id===d.doors[14].id),s=new Motion(d,masks),inputs=[];
route:for(const [x,y,n] of r.moves){
  for(let left=n;left>0;left-=4){
    const a=[x*Math.min(left,4)/4.5,y*Math.min(left,4)/4.5];
    inputs.push(a);
    for(let i=0;i<3;i++)if(s.step(...a,false))break route;
  }
}
assert.equal(s.scene,'library');
console.log(inputs.length,'normalized steps to library');
fs.mkdirSync('build/pond',{recursive:true});
fs.writeFileSync('build/pond/path.json',JSON.stringify(inputs));
