// The optional visual layer has no portals, spawns or network state.
export async function shoreline(T,loader,world,model,data){
  if(!data.shore||!globalThis.DecompressionStream)return ()=>{};
  const extra=await fetch('pack/shore.bin');
  if(!extra.ok)throw Error('Shore layer missing');
  const packed=await extra.arrayBuffer();
  if(crypto.subtle){
    const hash=Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',packed)),b=>b.toString(16).padStart(2,'0')).join('');
    if(hash!==data.assets['shore.bin'].sha256)throw Error('Shore layer checksum');
  }
  const stream=new Blob([packed]).stream().pipeThrough(new DecompressionStream('gzip'));
  const bytes=await new Response(stream).arrayBuffer();
  if(bytes.byteLength!==data.shore.raw)throw Error('Short exterior layer');
  const {scene}=await loader.parseAsync(bytes,'');
  const retire=[];
  model.traverse(o=>{
    if(data.shore.replace.includes(o.userData.name||o.name.replaceAll('_',' ')))retire.push(o);
  });
  if(retire.length!==data.shore.replace.length)throw Error('Pavilion name mismatch');
  const zones=[];
  scene.traverse(o=>{
    if(!o.isMesh)return;
    o.geometry.computeBoundingSphere();
    const {center,radius}=o.geometry.boundingSphere;
    const limit=/^(Canopy|PavilionGlass|Zinc)$/.test(o.name)?1000:/^(Lotus|Marigold|Seams)/.test(o.name)?58:135;
    zones.push({o,center,radius,limit});
  });
  // Remove retired meshes before the source culler takes its snapshot.
  for(const o of retire)o.removeFromParent();
  scene.name='Waterfront';
  world.add(scene);
  return (point,visible,eco)=>{
    scene.visible=visible;
    if(!visible)return;
    for(const {o,center,radius,limit} of zones){
      o.visible=point.distanceToSquared(center)<(radius+limit*(eco?.64:1))**2;
    }
  };
}
