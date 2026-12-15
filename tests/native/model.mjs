// Node CPU import check. Decode and verify embedded image bytes with Pillow;
// substitute only the image adapter. There is no GL context in this test.
import {registerHooks} from 'node:module';
import fs from 'node:fs';
import {spawnSync} from 'node:child_process';
import assert from 'node:assert/strict';
import {MeshoptDecoder} from '../../dku-online/vendor/meshopt_decoder.module.js';
registerHooks({resolve(specifier,ctx,next){
  if(specifier==='three')return {shortCircuit:true,url:new URL('../../dku-online/vendor/three.module.js',import.meta.url).href};
  return next(specifier,ctx);
}});
globalThis.self=globalThis;
let decoded=0;
globalThis.createImageBitmap=async blob=>{
  const child=spawnSync('python3',['-c','import sys,io;from PIL import Image; im=Image.open(io.BytesIO(sys.stdin.buffer.read())); im.load();print(im.width,im.height)'],{input:Buffer.from(await blob.arrayBuffer())});
  assert.equal(child.status,0,child.stderr.toString());
  const [width,height]=child.stdout.toString().trim().split(' ').map(Number);
  decoded++;
  return {width,height};
};
const {GLTFLoader}=await import('../../dku-online/vendor/GLTFLoader.js');
const T=await import('three');
await MeshoptDecoder.ready;
let failed=0;
const manager=new T.LoadingManager();
manager.onError=()=>failed++;
const loader=new GLTFLoader(manager).setMeshoptDecoder(MeshoptDecoder);
const pack=JSON.parse(fs.readFileSync('build/native/public/campus.json'));
const report=JSON.parse(fs.readFileSync('build/native/model.json'));
async function inspect(path,source){
  const b=fs.readFileSync(path);
  const {scene}=await loader.parseAsync(b.buffer.slice(b.byteOffset,b.byteOffset+b.byteLength),'');
  const pivot=new T.Vector3(...pack.library.pivot);
  let meshes=0,triangles=0;
  scene.traverse(o=>{
    if(source&&o.userData['Campus group']===pack.library.group){
      o.position.sub(pivot).multiplyScalar(pack.library.factor).add(pivot);
      o.scale.multiplyScalar(pack.library.factor);
      o.updateMatrix();
    }
    if(!o.isMesh)return;
    const n=o.isInstancedMesh?o.count:1;
    meshes+=n;
    triangles+=n*(o.geometry.index?.count??o.geometry.attributes.position.count)/3;
  });
  const bounds=new T.Box3().setFromObject(scene,true);
  console.log(path,meshes,'primitive instances',triangles,'triangles',decoded,'cumulative images');
  assert.equal(meshes,report.drawnPrimitives);
  assert.equal(triangles,report.drawnTriangles);
  assert.equal(failed,0);
  return bounds;
}
const a=await inspect('dku-online/assets/dku-campus.glb',true);
const b=await inspect('build/native/app/campus.bin',false);
console.log('Bounds delta (m)',a.min.distanceTo(b.min),a.max.distanceTo(b.max));
assert(a.min.distanceTo(b.min)<.05&&a.max.distanceTo(b.max)<.05);
assert.equal(decoded,report.images*2);
