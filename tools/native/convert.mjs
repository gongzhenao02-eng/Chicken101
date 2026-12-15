// Decode into a separate portable glTF 2.0 file. Keep mesh references shared.
import fs from 'node:fs';
import assert from 'node:assert/strict';
const src=fs.readFileSync('dku-online/assets/dku-campus.glb');
const out=process.argv[2];
const config=JSON.parse(fs.readFileSync(process.argv[3]));
const {MeshoptDecoder}=await import('../../dku-online/vendor/meshopt_decoder.module.js');
await MeshoptDecoder.ready;
assert.equal(src.toString('ascii',0,4),'glTF');
assert.equal(src.readUInt32LE(4),2);
assert.equal(src.readUInt32LE(8),src.length);
const end=20+src.readUInt32LE(12);
const g=JSON.parse(src.subarray(20,end)), bin=src.subarray(end+8);
const compressed='EXT_meshopt_compression', inst='EXT_mesh_gpu_instancing';
const decoded=g.bufferViews.map(v=>{
  const e=v.extensions?.[compressed];
  const b=e?Buffer.alloc(e.count*e.byteStride):bin.subarray(v.byteOffset||0,(v.byteOffset||0)+v.byteLength);
  if(e) MeshoptDecoder.decodeGltfBuffer(b,e.count,e.byteStride,bin.subarray(e.byteOffset,e.byteOffset+e.byteLength),e.mode,e.filter);
  assert.equal(b.length,v.byteLength);
  return b;
});
let size=0;
const chunks=[],views=[];
function add(bytes,stride){
  views.push({buffer:0,byteOffset:size,byteLength:bytes.length,...(stride?{byteStride:stride}:{})});
  chunks.push(bytes,Buffer.alloc((-bytes.length)&3));
  size+=(bytes.length+3)&~3;
  return views.length-1;
}
const dims={SCALAR:1,VEC2:2,VEC3:3,VEC4:4};
const types={5126:['readFloatLE',4,1],5122:['readInt16LE',2,32767],5123:['readUInt16LE',2,65535],5121:['readUInt8',1,255]};
const readers=g.accessors.map(a=>{
  const n=dims[a.type], [read,width,div]=types[a.componentType], data=decoded[a.bufferView];
  const stride=g.bufferViews[a.bufferView].byteStride||n*width, offset=a.byteOffset||0;
  assert(!a.sparse && offset+stride*(a.count-1)+n*width<=data.length);
  const value=(i,c)=>Math.max(a.normalized?-1:-Infinity,data[read](offset+i*stride+c*width)/(a.normalized?div:1));
  const dest=Buffer.alloc(a.count*n*(a.normalized?4:width));
  for(let i=0;i<a.count;i++){
    if(a.normalized) for(let c=0;c<n;c++)dest.writeFloatLE(value(i,c),4*(i*n+c));
    else data.copy(dest,i*n*width,offset+i*stride,offset+i*stride+n*width);
  }
  if(a.normalized){
    for(const key of ['min','max'])if(a[key])a[key]=a[key].map(x=>Math.max(-1,x/div));
    a.componentType=5126;
    delete a.normalized;
  }
  a.bufferView=add(dest); a.byteOffset=0;
  return i=>Array.from({length:n},(_,c)=>value(i,c));
});
for(const img of g.images)img.bufferView=add(decoded[img.bufferView]);
const report={nodes:g.nodes.length,meshes:g.meshes.length,images:g.images.length,materials:g.materials.length,instances:0,drawnPrimitives:0,triangles:0,drawnTriangles:0,groups:{},sourceBytes:src.length};
const counts=g.meshes.map(m=>m.primitives.reduce((s,p)=>{
  assert((p.mode??4)===4 && g.materials[p.material]);
  return s+g.accessors[p.indices??p.attributes.POSITION].count/3;
},0));
report.triangles=counts.reduce((x,y)=>x+y,0);
for(const [id,node] of [...g.nodes].entries()){
  const group=node.extras?.['Campus group']||'instances';
  report.groups[group]=(report.groups[group]||0)+1;
  assert(g.scenes[0].nodes.includes(id)&&!node.children);
  if(group===config.group){
    const {pivot,factor}=config;
    node.translation=node.translation.map((x,i)=>pivot[i]+(x-pivot[i])*factor);
    node.scale=(node.scale||[1,1,1]).map(x=>x*factor);
  }
  const attr=node.extensions?.[inst]?.attributes;
  const n=attr?g.accessors[attr.TRANSLATION].count:1;
  report.drawnPrimitives+=n*g.meshes[node.mesh].primitives.length;
  report.drawnTriangles+=n*counts[node.mesh];
  if(!attr)continue;
  node.children=[];
  for(let i=0;i<n;i++){
    const child={name:'instance_'+i,mesh:node.mesh};
    for(const [k,a] of Object.entries(attr)){
      assert.equal(n,g.accessors[a].count);
      child[k.toLowerCase()]=readers[a](i);
    }
    node.children.push(g.nodes.length);
    g.nodes.push(child);
  }
  report.instances+=n;
  delete node.mesh; delete node.extensions[inst];
}
g.bufferViews=views;g.buffers=[{byteLength:size}];
for(const key of ['extensionsRequired','extensionsUsed'])g[key]=g[key].filter(x=>![compressed,inst,'KHR_mesh_quantization'].includes(x));
assert.equal(g.extensionsRequired.length,0);
delete g.extensionsRequired;
const json=Buffer.from(JSON.stringify(g));
const header=Buffer.from(src.subarray(0,20)), padding=Buffer.alloc((-json.length)&3,32);
const binary=Buffer.from(src.subarray(end,end+8));
binary.writeUInt32LE(size);
header.writeUInt32LE(json.length+padding.length,12);
report.bytes=28+json.length+padding.length+size;
header.writeUInt32LE(report.bytes,8);
fs.writeFileSync(out,Buffer.concat([header,json,padding,binary,...chunks]));
console.log(JSON.stringify(report,null,2));
