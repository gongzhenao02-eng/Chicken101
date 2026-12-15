import * as T from 'three';
import {GLTFLoader} from '../vendor/GLTFLoader.js';
import {Stride,sample,wrap} from './stride.mjs';
export async function company(world,s,j){
  const spec=s.data.cast,lib={},people=new Map(),stride=new Stride(spec);
  const shadow=new T.CircleGeometry(.31,24),shade=new T.MeshBasicMaterial({color:0x21333c,opacity:.32,transparent:true,depthWrite:false});
  const dye=new T.MeshStandardMaterial({roughness:.94,metalness:0,vertexColors:true,side:T.DoubleSide});
  for(const filename of ['people05.bin','cats05.bin']){
    const res=await fetch('pack/'+filename);
    if(!res.ok)throw Error(filename);
    const src=await new GLTFLoader().parseAsync(await res.arrayBuffer(),'');
    src.scene.traverse(node=>{if(node.isSkinnedMesh)lib[node.name]=node;});
  }
  const heights=new Map();
  for(const [base,len,y] of spec.ground)for(let i=0;i<len;i++)heights.set(base+i,y*.001);
  function ground(x,z){
    if(s.scene!=='campus')return 0;
    const a=Math.floor(4*x),b=Math.floor(4*z),f=4*x-a,g=4*z-b,i=a*8192+b;
    const row=n=>(heights.get(n)??.004)*(1-f)+(heights.get(n+8192)??.004)*f;
    return row(i)*(1-g)+row(i+1)*g;
  }
  function spawn(id){
    const recipe=spec.people[id],cat=recipe.kind==='cat',src=lib[recipe.code+'0'];
    const pivot=new T.Group(),root=src.skeleton.bones[0].clone(true);
    const bones=src.skeleton.bones.map(b=>root.getObjectByName(b.name));
    const rig=new T.Skeleton(bones,src.skeleton.boneInverses);
    const mesh=new T.SkinnedMesh(src.geometry,dye);
    mesh.bind(rig,src.bindMatrix);mesh.frustumCulled=false;
    const spot=new T.Mesh(shadow,shade);
    spot.rotation.x=-Math.PI/2;spot.position.y=.009;
    spot.scale.set(cat?.62:1.12,cat?1.12:.73,1);
    pivot.add(root,mesh,spot);world.add(pivot);
    const obj={pivot,mesh,rig,spot,id,cat,tier:0,last:'',age:0,mix:{},previous:{},seed:Number(recipe.code.slice(1))*.137,
      joints:Object.fromEntries(bones.map(b=>[b.name,b])),rest:Object.fromEntries(bones.map(b=>[b.name,b.position.clone()]))};
    people.set(id,obj);return obj;
  }
  function drop(id){
    const o=people.get(id);world.remove(o.pivot);o.rig.dispose();people.delete(id);
  }
  function paint(o,name,p,dt,pixels){
    const recipe=spec.people[o.id],style=recipe.style,clips=o.cat?spec.catClips:spec.clips;
    const tier=Math.min(recipe.triangles.length-1,pixels>(o.tier===2?105:131)?2:pixels>(o.tier>0?24:32)?1:0);
    if(tier!==o.tier){o.tier=tier;o.mesh.geometry=lib[recipe.code+tier].geometry;}
    const keys=sample(clips[name],p);
    if(!o.cat&&['walk','run','idle','diagonal','slope','stairs','glide','skate','listen'].includes(name)){
      const hold=style[7]==='CAMERA'?'holdCamera':['BOOK','PORTFOLIO','NOTES','TABLET','LAPTOP'].includes(style[7])?'holdBook':'';
      if(hold){
        const overlay=sample(clips[hold],p);
        for(const k of ['ArmL','ForearmL','ArmR','ForearmR'])if(hold==='holdCamera'||k.endsWith('L'))keys[k]=overlay[k];
      }
    }
    if(o.id===j.avatar&&!stride.demo&&/^(left|right)/.test(stride.requested)){
      const key=stride.requested,twist=sample(clips[key],stride.time/clips[key].seconds);
      for(const k of ['Head','Chest'])keys[k]=twist[k];
    }
    if(o.last!==name){o.mix=o.previous;o.age=0;o.last=name;}
    o.age+=dt;
    const fade=Math.min(1,o.age/(name==='run'?.18:name==='walk'?.12:.15));
    for(const joint of o.rig.bones){
      joint.position.copy(o.rest[joint.name]);joint.quaternion.identity();joint.scale.setScalar(1);
    }
    if(fade<1)for(const k of Object.keys(o.mix))if(!keys[k])keys[k]=k.endsWith('#')?[1,1,1]:[0,0,0];
    for(const k of Object.keys(keys)){
      const bone=o.joints[k.replace(/[@#]$/,'')];
      const from=o.mix[k]||(k.endsWith('#')?[1,1,1]:[0,0,0]);
      const v=keys[k]=fade<1?keys[k].map((x,i)=>from[i]+(x-from[i])*fade):keys[k];
      if(k.endsWith('@'))bone.position.add(new T.Vector3(...v));
      else if(k.endsWith('#'))bone.scale.set(...v);
      else bone.rotation.set(...v,'XYZ');
    }
    o.previous=keys;
  }
  let scene='',id='',px=0,pz=0;
  function update(x,z,dt,moving,sitting,pixels){
    const changed=scene!==s.scene||id!==j.avatar;
    if(changed){
      for(const k of people.keys())drop(k);
      if(scene&&scene!==s.scene)stride.play('door');
      id=j.avatar;scene=s.scene;px=x;pz=z;stride.phase=0;stride.wasMoving=false;
      spawn(id);
    }
    const obj=people.get(id);
    if(moving)s.demo='';
    stride.demo=s.demo||'';
    if(s.gesture){stride.play(s.gesture);s.gesture='';}
    const ax=.24*Math.sin(stride.yaw),az=.24*Math.cos(stride.yaw);
    s.grade=ground(x+ax,z+az)-ground(x-ax,z-az);
    obj.pivot.rotation.x=Math.max(-.14,Math.min(.14,-s.grade/.48));
    const {name,p}=stride.tick(x-px,z-pz,dt,moving&&!changed,sitting,s,id,s.focus,j.quiet,
      side=>window.dispatchEvent(new CustomEvent('campus-footstep',{detail:side})));
    px=x;pz=z;
    obj.pivot.position.set(x,ground(x,z),z);obj.pivot.rotation.y=stride.yaw;
    paint(obj,name,p,changed?1:dt,pixels);
    const keep=new Set([id]);
    const catShow=Object.hasOwn(spec.catClips,s.demo);
    obj.pivot.visible=!catShow;
    if(catShow){
      const cat=people.get('cat-0')||spawn('cat-0');
      keep.add('cat-0');cat.pivot.position.copy(obj.pivot.position);cat.pivot.rotation.y=.51;
      paint(cat,s.demo,stride.clock/spec.catClips[s.demo].seconds%1,dt,160);
    }
    for(const [key,recipe] of Object.entries(spec.people)){
      if(catShow&&key==='cat-0')continue;
      const pt=s.data.targets[key];
      if(!pt||pt.scene!==scene)continue;
      let [a,b]=s.world(pt.x,pt.y);
      const d=Math.hypot(x-a,z-b);
      if(d>Math.max(25,Math.min(115,760/Math.max(pixels,1)*2.4)))continue;
      const o=people.get(key)||spawn(key),t=stride.clock+o.seed*7,active=key===s.focus;
      keep.add(key);
      let act=active?'ask':'idle',turn=d<10||active?Math.atan2(x-a,z-b):Math.sin(o.seed)*1.22;
      if(o.cat){
        act=stride.requested==='pet'&&d<8?'interact':j.quiet?'tail':['pace','turn','sit','stretch','tail','leave'][Math.floor(t/3)%6];

        if(['pace','leave'].includes(act)&&!j.quiet){
          const f=(t%3)/3*2*Math.PI,dx=Math.sin(f)*.52;
          if(s.clear(pt.x+dx*s.data.meterScale,pt.y)){a+=dx;turn=Math.cos(f)>0?Math.PI/2:-Math.PI/2;}
        }
      }else if(recipe.role==='skater')act='skate';
      else if(o.last==='ask'||o.last==='finish'&&o.age<1.2)act='finish';
      o.pivot.position.set(a,ground(a,b),b);
      const diff=wrap(turn-o.pivot.rotation.y);
      o.pivot.rotation.y+=Math.sign(diff)*Math.min(Math.abs(diff),4*dt);
      const clip=(o.cat?spec.catClips:spec.clips)[act];
      paint(o,act,t/clip.seconds%1,dt,pixels);
    }
    for(const k of people.keys())if(!keep.has(k))drop(k);
  }
  return {update,stride,people,ground,dispose(){
    for(const k of people.keys())drop(k);
    for(const node of Object.values(lib)){node.geometry.dispose();node.material.dispose();}
    shadow.dispose();shade.dispose();dye.dispose();
  }};
}
