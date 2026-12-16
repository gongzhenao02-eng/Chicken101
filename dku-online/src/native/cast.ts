import {overlay} from './travel.mjs';
import * as T from 'three';
import {GLTFLoader} from '../vendor/GLTFLoader.js';
import {contact} from './iris.mjs';
import {Stride,sample,wrap} from './stride.mjs';
export async function company(world,s,j){
  const spec=s.data.cast,lib={},people=new Map(),stride=new Stride(spec);
  const shadow=new T.PlaneGeometry(1.18,1.18),shade=contact(.38);
  const dye=new T.MeshLambertMaterial({vertexColors:true,side:T.DoubleSide,toneMapped:false});
  // Velvet rim on the silhouette, without another pass or a full-screen filter.
  const fill={value:.185};
  dye.onBeforeCompile=shader=>{
    shader.uniforms.irisFill=fill;
    shader.fragmentShader='uniform float irisFill;\n'+shader.fragmentShader.replace('#include <opaque_fragment>',`
      float rim=smoothstep(.45,.88,1.-abs(normal.z))*max(0.,dot(normal,vec3(.72,.69,0.)));
      float cool=1.-smoothstep(-.35,.42,dot(normal,vec3(-.51,.69,.52)));
      vec3 shade=mix(vec3(1.),vec3(.82,.89,1.02),cool);
      outgoingLight=(diffuseColor.rgb*irisFill+outgoingLight*.86)*shade+vec3(.14,.115,.075)*rim;
      #include <opaque_fragment>`);
  };
  const localDye=dye.clone();
  localDye.customProgramCacheKey=()=>'campus-local-depth';
  localDye.onBeforeCompile=(shader,renderer)=>{
    dye.onBeforeCompile(shader,renderer);
    // Match the local depth-only offset in pigment.gdshader.
    shader.vertexShader=shader.vertexShader.replace('#include <project_vertex>',
      '#include <project_vertex>\nif(projectionMatrix[3][3]>.5){mvPosition.z+=.62;gl_Position=projectionMatrix*mvPosition;}');
  };
  await Promise.all(['people05.bin','cats05.bin'].map(async filename=>{
    const res=await fetch('pack/'+filename);
    if(!res.ok)throw Error(filename);
    const src=await new GLTFLoader().parseAsync(await res.arrayBuffer(),'');
    src.scene.traverse(node=>{if(node.isSkinnedMesh)lib[node.name]=node;});
  }));
  const heights=new Map();
  for(const [base,len,y] of spec.ground)for(let i=0;i<len;i++)heights.set(base+i,y*.001);
  function ground(x,z){
    if(s.scene!=='campus')return 0;
    const a=Math.floor(4*x),b=Math.floor(4*z),f=4*x-a,g=4*z-b,i=a*8192+b;
    const row=n=>(heights.get(n)??.004)*(1-f)+(heights.get(n+8192)??.004)*f;
    return row(i)*(1-g)+row(i+1)*g;
  }
  function spawn(key,alias=key){
    const id=alias;
    const recipe=spec.people[id],cat=recipe.kind==='cat',src=lib[recipe.code+'0'];
    const pivot=new T.Group(),root=src.skeleton.bones[0].clone(true);
    const bones=src.skeleton.bones.map(b=>root.getObjectByName(b.name));
    const rig=new T.Skeleton(bones,src.skeleton.boneInverses);
    const mesh=new T.SkinnedMesh(src.geometry,key===j.avatar?localDye:dye);
    mesh.bind(rig,src.bindMatrix);mesh.frustumCulled=false;
    const spot=new T.Mesh(shadow,shade);
    spot.rotation.x=-Math.PI/2;spot.position.y=.032;
    spot.scale.set(cat?.77:.82,cat?1.38:.52,1);
    pivot.scale.setScalar(recipe.heightScale??1);
    // Layer 1 contains just the current local character and its contact shadow.
    if(key===j.avatar||key==='cat-0'){mesh.layers.enable(1);spot.layers.enable(1);}
    pivot.add(root,mesh,spot);world.add(pivot);
    const obj={pivot,mesh,rig,spot,id,cat,tier:0,last:'',age:0,mix:{},previous:{},seed:Number(recipe.code.slice(1))*.137,
      joints:Object.fromEntries(bones.map(b=>[b.name,b])),rest:Object.fromEntries(bones.map(b=>[b.name,b.position.clone()]))};
    people.set(key,obj);return obj;
  }
  function drop(id){
    const o=people.get(id);o.tag?.remove();o.halo?.geometry.dispose();o.halo?.material.dispose();world.remove(o.pivot);o.rig.dispose();people.delete(id);
  }
  function paint(o,name,p,dt,pixels){
    const recipe=spec.people[o.id],style=recipe.style,clips=o.cat?spec.catClips:spec.clips;
    const tier=Math.min(recipe.triangles.length-1,pixels>(o.tier===2?105:131)?2:pixels>(o.tier>0?24:32)?1:0);
    if(tier!==o.tier){o.tier=tier;o.mesh.geometry=lib[recipe.code+tier].geometry;}
    const keys=sample(clips[name],p);
    if(name==='idle')for(const [k,offset] of Object.entries(recipe.idlePose||{})){
      keys[k]=keys[k].map((v,i)=>v+offset[i]);
    }
    if(!o.cat&&['walk','run','idle','diagonal','slope','stairs','glide','skate','listen','wave','ask','point','door','finish'].includes(name)){
      const hold=style[7]==='CAMERA'?'holdCamera':['BOOK','PORTFOLIO','NOTES','TABLET','LAPTOP'].includes(style[7])?'holdBook':'';
      if(hold){
        const overlay=sample(clips[hold],p);
        const twoHands=hold==='holdCamera'&&!['wave','ask','point','door','finish'].includes(name);
        for(const k of ['ArmL','ForearmL','ArmR','ForearmR'])if(twoHands||k.endsWith('L'))keys[k]=overlay[k];
        if(overlay.HandL)keys.HandL=overlay.HandL;
      }
    }
    if(o.id===j.avatar&&!stride.demo&&/^(left|right)/.test(stride.requested)){
      const key=stride.requested,twist=sample(clips[key],stride.time/clips[key].seconds);
      for(const k of ['Head','Chest'])keys[k]=twist[k];
    }
    if(o.travel)overlay(keys,s.data.travelClips,o.travel,s.data.travel,sample,o.board);
    if(o.bank&&keys.Spine)keys.Spine[2]+=o.bank;
    if(o.last!==name){o.mix=o.previous;o.age=0;o.last=name;}
    o.age+=dt;
    const t=Math.min(1,o.age/(name==='run'?.18:name==='walk'?.12:.165));
    const fade=t*t*(3-2*t);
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
  const locals=Object.entries(spec.people).filter(([k])=>s.data.targets[k]);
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
    const oldYaw=stride.yaw;
    const {name,p}=stride.tick(x-px,z-pz,dt,moving&&!changed,sitting,s,id,s.focus,j.quiet,
      side=>!s.travel.vertical&&!s.travel.dash&&window.dispatchEvent(new CustomEvent('campus-footstep',{detail:side})));
    px=x;pz=z;
    const flight=s.closeup?0:s.travel.height;
    const lean=j.quiet||s.closeup||!moving?0:T.MathUtils.clamp(-wrap(stride.yaw-oldYaw)/Math.max(.001,dt)*.022,-.21,.21);
    obj.bank=(obj.bank||0)+(lean-(obj.bank||0))*(1-Math.exp(-dt*14));
    obj.travel=s.closeup?null:s.travel;obj.board=!s.stroll;
    obj.spot.position.y=.032+(s.closeup?0:s.travel.floor-flight)/obj.pivot.scale.y;
    obj.pivot.position.set(x,ground(x,z)+flight,z);obj.pivot.rotation.y=stride.yaw+(s.closeup?s.portraitYaw:0);
    paint(obj,name,p,changed?1:dt,pixels);
    const keep=new Set([id]);
    if(!obj.halo){
      obj.halo=new T.Mesh(new T.RingGeometry(.38,.44,36),new T.MeshBasicMaterial({color:0xffd592,side:T.DoubleSide}));
      obj.halo.rotation.x=-Math.PI/2;obj.halo.position.y=.04;obj.pivot.add(obj.halo);
    }
    obj.halo.visible=!!s.peers?.size;
    let index=0;
    for(const r of s.peers?.values()||[]){
      if(r.sceneId!==scene)continue;
      const k='peer-'+r.id,actor=people.get(k)||spawn(k,'01-qinghe');
      keep.add(k);
      const [a,b]=s.world(r.a,r.b);
      const offset=Math.hypot(x-a,z-b)<.7?.88*(index%2?-1:1):0;
      const [vx,vz,,vertical,dash,,land,,base]=r.travel;
      actor.travel={vertical,dash,land};actor.spot.position.y=.032+(base-r.lift)/actor.pivot.scale.y;
      actor.pivot.position.set(a+offset,ground(a,b)+r.lift,b);actor.pivot.rotation.y=r.yaw||0;
      const wave=r.wave&&!s.hidePeers;
      const act=wave?'wave':Math.hypot(vx,vz)>2?'run':r.walk?'walk':'idle';
      paint(actor,act,(stride.clock/spec.clips[act].seconds)%1,dt,pixels);
      if(!actor.tag){
        actor.tag=document.createElement('span');actor.tag.className='pondTag';document.body.append(actor.tag);
      }
      actor.tag.textContent='❧ '+(s.hidePeers?'':r.name)+(wave?' ✋':'');
      actor.tag.style.marginTop=-(index++%4)*24+'px';
    }
    const catShow=Object.hasOwn(spec.catClips,s.demo);
    obj.pivot.visible=!catShow;
    if(!catShow&&people.has('cat-0')){
      const cat=people.get('cat-0');cat.mesh.layers.disable(1);cat.spot.layers.disable(1);
    }
    if(catShow){
      const cat=people.get('cat-0')||spawn('cat-0');
      cat.mesh.layers.enable(1);cat.spot.layers.enable(1);
      keep.add('cat-0');cat.pivot.position.copy(obj.pivot.position);cat.pivot.rotation.y=.51+s.portraitYaw;
      paint(cat,s.demo,stride.clock/spec.catClips[s.demo].seconds%1,dt,160);
    }
    for(const [key,recipe] of locals){
      if(catShow&&key==='cat-0')continue;
      const pt=s.data.targets[key];
      if(!pt||pt.scene!==scene||pt.directory&&!pt.live)continue;
      let [a,b]=s.world(pt.live?.x??pt.x,pt.live?.y??pt.y);
      const d=Math.hypot(x-a,z-b);
      if(d>Math.max(25,Math.min(115,760/Math.max(pixels,1)*3.4)))continue;
      const o=people.get(key)||spawn(key),t=stride.clock+o.seed*7,active=key===s.focus;
      keep.add(key);
      let act=active?'ask':'idle',turn=d<10||active?Math.atan2(x-a,z-b):Math.sin(o.seed)*1.22;
      if(o.cat){
        act=stride.requested==='pet'&&d<8?'interact':j.quiet?'tail':['pace','turn','sit','stretch','tail','leave'][Math.floor(t/3)%6];

        if(['pace','leave'].includes(act)&&!j.quiet){
          const f=(t%3)/3*2*Math.PI,dx=Math.sin(f)*.52;
          if(s.clear(pt.x+dx*s.data.meterScale,pt.y)){a+=dx;turn=Math.cos(f)>0?Math.PI/2:-Math.PI/2;}
        }
      }else if(pt.idle)act=pt.idle;
      else if(recipe.role==='skater')act='skate';
      else if(o.last==='ask'||o.last==='finish'&&o.age<1.2)act='finish';
      o.pivot.position.set(a,ground(a,b),b);
      const diff=wrap(turn-o.pivot.rotation.y);
      o.pivot.rotation.y+=Math.sign(diff)*Math.min(Math.abs(diff),4*dt);
      const clip=(o.cat?spec.catClips:spec.clips)[act];
      paint(o,act,t/clip.seconds%1,dt,pixels);
    }
    for(const k of people.keys())if(!keep.has(k))drop(k);
  }
  return {update,stride,people,ground,fill,dispose(){
    for(const k of people.keys())drop(k);
    for(const node of Object.values(lib)){node.geometry.dispose();node.material.dispose();}
    shadow.dispose();shade.dispose();dye.dispose();localDye.dispose();
  }};
}
