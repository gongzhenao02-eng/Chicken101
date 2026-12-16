import assert from 'node:assert/strict';
import fs from 'node:fs';
import {createHash} from 'node:crypto';
import {gunzipSync} from 'node:zlib';
import {framing} from '../../dku-online/native/lookouts.mjs';
import {router} from '../../dku-online/native/route.mjs';
import {Motion} from '../../dku-online/native/motion.mjs';

const file=name=>fs.readFileSync('dku-online/native/pack/'+name);
const data=JSON.parse(file('campus.json'));
const s=new Motion(data,Object.fromEntries(Object.keys(data.scenes).map(id=>[id,new Uint8Array(file(id+'.stand'))])));
const {plan}=router(data);
assert.equal(data.lookouts.length,16);
const [landingX,landingZ]=s.world(490,572);
const tile=Math.floor(landingX*4)*8192+Math.floor(landingZ*4);
for(const offset of [0,1,8192,8193]){
  const height=data.cast.ground.find(([n,count])=>n<=tile+offset&&tile+offset<n+count)?.[2];
  assert(height>=204&&height<=220,'pavilion deck underfoot');
}
const targets=new Set(data.lookouts.map(q=>q.to));
assert.equal(targets.size,16);
for(const id in data.moments)assert(targets.has(id));
for(const shot of data.lookouts){
  assert(shot.pin.every(n=>n>0&&n<1));
  assert(plan(s,shot.to)?.points.length,shot.to);
  for(const aspect of [.46,1.6,2.2]){
    for(const air of [false,true]){
      for(const u of [-4,0,4]){
        const {aim,reach,angle,fov}=framing(shot,air,.28,u,1,.04,aspect);
        assert(aim[1]+reach*Math.sin(angle)>1,shot.to);
        assert(fov>=24&&fov<=78);
        assert(reach>0&&reach<180);
      }
    }
  }
  const {aim,reach,yaw,angle}=framing(shot,false,0,0,1,0,1.6);
  const reconstructed=[Math.sin(yaw)*Math.cos(angle),Math.sin(angle),Math.cos(yaw)*Math.cos(angle)].map((d,i)=>aim[i]+d*reach);
  assert(reconstructed.every((x,i)=>Math.abs(x-shot.eye[i])<1e-5),shot.to);
}
const packed=file('shore.bin'),raw=gunzipSync(packed);
assert.equal(raw.length,data.shore.raw);
assert.equal(createHash('sha256').update(packed).digest('hex'),data.assets['shore.bin'].sha256);
assert.equal(raw.toString('ascii',0,4),'glTF');
const gltf=JSON.parse(raw.toString('utf8',20,20+raw.readUInt32LE(12)));
assert.equal(gltf.meshes.flatMap(m=>m.primitives).reduce((n,p)=>n+gltf.accessors[p.indices].count/3,0),data.shore.triangles);
assert(data.shore.triangles<350000&&packed.length<8*1024**2);
assert.equal(file('atlas.png').readUInt32BE(16),1700);
console.log('PASS gallery frusta, 16 routed targets, atlas and compressed outdoor geometry');
