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
  await Promise.all(['people05.bin','cats05.bin','atelier29.bin'].map(async filename=>{
    const res=await fetch('pack/'+filename);
    if(!res.ok)throw Error(filename);
    const src=await new GLTFLoader().parseAsync(await res.arrayBuffer(),'');
    src.scene.traverse(node=>{if(node.isSkinnedMesh){node.geometry.name=node.name;lib[node.name]=node;}});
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
  // Keep at most one extra screen of ambient walkers, detached from the
  // scene. Only a lane with the same identity may reclaim its old skeleton.
  const parked=new Map();
  function clearParked(){
    for(const o of parked.values())o.rig.dispose();
    parked.clear();
  }
  function retire(key){
    if(!key.startsWith('ambient/')){drop(key);return;}
    const o=people.get(key);
    world.remove(o.pivot);people.delete(key);parked.set(key,o);
    if(parked.size>10){
      const oldest=parked.keys().next().value;
      parked.get(oldest).rig.dispose();parked.delete(oldest);
    }
  }
  function laneActor(key,look){
    if(people.has(key))return people.get(key);
    if(!parked.has(key))return spawn(key,look);
    const o=parked.get(key);
    parked.delete(key);people.set(key,o);world.add(o.pivot);o.last='';
    return o;
  }
  function drop(id){
    const o=people.get(id);o.tag?.remove();o.halo?.geometry.dispose();o.halo?.material.dispose();world.remove(o.pivot);o.rig.dispose();people.delete(id);
  }
  // Shared colour buffers contain neutral tints and a separately weighted hem.
  // One local material is shared across all slots. No per-frame geometry edits.
  const fabric=localDye.clone(),skin={value:new T.Color()},tint={value:new T.Color()},flutter={value:0};
  fabric.customProgramCacheKey=()=>'watercourt-atelier29';
  fabric.onBeforeCompile=(sh,r)=>{
    localDye.onBeforeCompile(sh,r);
    Object.assign(sh.uniforms,{skin29:skin,hair29:tint,hem29:flutter});
    sh.vertexShader='uniform vec3 skin29,hair29;uniform float hem29;\n'+sh.vertexShader
      .replace('#include <color_vertex>',`#include <color_vertex>
        if(abs(uv.x-.25)<.01)vColor.rgb*=2.*skin29;
        if(abs(uv.x-.5)<.01)vColor.rgb*=2.5*hair29;`)
      .replace('#include <begin_vertex>',`#include <begin_vertex>
        transformed.z+=hem29*uv.y*sin(position.x*18.+position.z*7.);`);
  };
  function dress(o,moving,name){
    const {fields,defaults}=spec.atelier, look=s.looks29?.[o.id]||defaults[o.id],mood=s.mood29||0;
    flutter.value=j.quiet?0:(moving?.021:.004)*Math.sin(stride.clock*(moving?14:3));
    const stage=spec.atelier.props[s.demo]||'';
    const pattern=look.join('/')+'-'+mood+stage;
    if(o.pattern!==pattern){
      o.pattern=pattern;o.mesh.visible=false;
      o.parts??={};
      o.prop=['','SATCHEL','CAMERA','BOOK','SATCHEL','BACKPACK','PORTFOLIO'][look[8]];
      skin.value.set('#'+fields[2].colors[look[2]]);
      tint.value.set('#'+fields[1].colors[look[1]]);
      const names={stage,face:'face'+Number(spec.people[o.id].code.slice(1))+'m'+mood};
      for(const i of [0,3,4,5,6,7,8,9])names[fields[i].key]=fields[i].key+look[i];
      if(look[7])names.hair='capHair'+look[0];
      for(const [slot,id] of Object.entries(names)){
        let mesh=o.parts[slot];
        if(!lib[id]){if(mesh)mesh.visible=false;continue;}
        if(!mesh){
          mesh=o.parts[slot]=new T.SkinnedMesh(lib[id].geometry,fabric);
          mesh.bind(o.rig,o.mesh.bindMatrix);mesh.frustumCulled=false;mesh.layers.enable(1);
          o.pivot.add(mesh);
        }
        mesh.geometry=lib[id].geometry;mesh.visible=true;
      }
    }
    if(['BOOK','PORTFOLIO'].includes(o.prop))o.parts.gear.visible=['idle','page','walk','run','diagonal','stairs','slope','wave','read','listen','ask','holdBook'].includes(name);
  }
  // Two 418 mm links in bind space. Sampling never changes Travel or collision.
  function groundPose(o,keys){
    if(s.scene!=='campus')return;
    const u=s.data.meterScale,size=o.pivot.scale.y;
    const floor=(x,z)=>ground(px+x,pz+z)+s.travel.platform(s.x+x*u,s.y+z*u,s.scene);
    const base=floor(0,0),fx=Math.sin(stride.yaw),fz=Math.cos(stride.yaw);
    for(const side of ['L','R']){
      const hip=keys['Thigh'+side]||[0,0,0],knee=keys['Shin'+side]||[0,0,0],ankle=keys['Ankle'+side]||[0,0,0];
      const dz=-.418*(Math.sin(hip[0])+Math.sin(hip[0]+knee[0])),dx=side==='L'?.091:-.091;
      const down=.418*(Math.cos(hip[0])+Math.cos(hip[0]+knee[0]));
      const x=(fx*dz+fz*dx)*size,z=(fz*dz-fx*dx)*size;
      const dh=T.MathUtils.clamp((floor(x,z)-base)/size,-.12,.145);
      const slope=T.MathUtils.clamp((floor(x+fx*.16,z+fz*.16)-base)/size-dh,-.044,.044);
      if(Math.abs(dh)<.002&&Math.abs(slope)<.002)continue;
      const bend=Math.acos(Math.min(1,Math.hypot(down-dh,dz)/.836));
      hip[0]=-Math.atan2(dz,down-dh)-bend;knee[0]=2*bend;ankle[0]=-hip[0]-knee[0]-Math.atan2(slope,.16);
      keys['Thigh'+side]=hip;keys['Shin'+side]=knee;keys['Ankle'+side]=ankle;
    }
  }
  function paint(o,name,p,dt,pixels){
    const recipe=spec.people[o.id],style=recipe.style,clips=o.cat?spec.catClips:spec.clips;
    const tier=Math.min(recipe.triangles.length-1,pixels>(o.tier===2?105:131)?2:pixels>(o.tier>0?24:32)?1:0);
    if(tier!==o.tier){o.tier=tier;o.mesh.geometry=lib[recipe.code+tier].geometry;}
    let keys=sample(clips[name],p);
    if(name==='idle')for(const [k,offset] of Object.entries(recipe.idlePose||{})){
      keys[k]=keys[k].map((v,i)=>v+offset[i]);
    }
    if(!o.cat&&['walk','run','idle','diagonal','slope','stairs','glide','skate','listen','wave','ask','point','door','finish'].includes(name)){
      const prop=o.prop??style[7];
      const hold=prop==='CAMERA'?'holdCamera':['BOOK','PORTFOLIO','NOTES','TABLET','LAPTOP'].includes(prop)?'holdBook':'';
      if(hold){
        const overlay=sample(clips[hold],p);
        const twoHands=hold==='holdCamera'&&!['wave','ask','point','door','finish'].includes(name);
        for(const k of ['ArmL','ForearmL','ArmR','ForearmR'])if(twoHands||k.endsWith('L'))keys[k]=overlay[k];
        if(overlay.HandL)keys.HandL=overlay.HandL;
      }
    }
    if(o.ride)Object.assign(keys,sample(s.data.cyclePose,p));
    if(o.rain){
      keys.ShoulderR=[0,0,0];keys.ArmR=[-.08,0,0];keys.ForearmR=[-1.54,0,0];keys.HandR=[0,0,0];
    }
    if(o.id===j.avatar&&!stride.demo&&/^(left|right)/.test(stride.requested)){
      const key=stride.requested,twist=sample(clips[key],stride.time/clips[key].seconds);
      for(const k of ['Head','Chest'])keys[k]=twist[k];
    }
    if(o.travel)overlay(keys,s.data.travelClips,o.travel,s.data.travel,sample,o.board);
    if(o.bank&&keys.Spine)keys.Spine[2]+=o.bank;
    if(o.parts&&!s.closeup&&s.stroll){
      if(o.vaulting)keys=sample(clips.vault,(1-s.travel.vertical/s.travel.config.launch)*.5);
      else if(!s.travel.vertical&&['walk','diagonal','run','slope','stairs','idle'].includes(name)){
        const f=(stride.clock-o.liftOff)/.12;
        if(f<1&&name!=='idle'){
          const start=sample(clips.start,f);
          for(const k of ['Chest','Spine','ArmL','ArmR'])if(start[k])keys[k]=start[k].map((v,i)=>v*(1-f)+(keys[k]?.[i]||0)*f);
        }
        groundPose(o,keys);
      }
    }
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
  // Only nearby, visible local extras get skeletons. Their clock and paths
  // never enter the player simulation, target registry or peer collection.
  const projection=new T.Vector3();
  function promenade(keep,dt,pixels,weather,props,cam){
    if(!weather||!props||scene!=='campus'||s.closeup||s.prefs?.crowds===false||j.quiet||weather.still)return;
    const eco=weather.scale<.8,rain=weather.air.sky[1]>.18,time=weather.air.clock,k=s.data.meterScale;
    const radius=eco?29:56;
    let count=0;
    for(const [i,lane] of s.data.lanes.entries()){
      const {x,y,dx,dy,length,speed,role}=lane;
      if(!lane.modes.includes(weather.mode)||rain&&role!=='w')continue;
      const duration=length/(k*speed);
      let a,b,leg,yaw;
      if(lane.loop){
        const path=lane.loop;
        leg=(time+duration*lane.phase)%duration;
        const u=leg/duration*path.length,i=Math.floor(u);
        const p=path[i],q=path[(i+1)%path.length];
        [a,b]=s.world(p[0]+(q[0]-p[0])*(u-i),p[1]+(q[1]-p[1])*(u-i));
        yaw=Math.atan2(q[0]-p[0],q[1]-p[1]);
      }else{
        if(Math.abs(x+dx*length/2-s.x)>radius*k+dx*length/2||Math.abs(y+dy*length/2-s.y)>radius*k+dy*length/2)continue;
        const period=duration+1.8,u=(time+2*period*lane.phase)%(2*period),back=u>=period;
        leg=u%period;
        const q=Math.min(1,leg/duration),walk=length*(back?1-q:q);
        [a,b]=s.world(x+dx*walk,y+dy*walk);
        const turn=Math.min(1,Math.max(0,(leg-duration-.15)/1.5));
        yaw=Math.atan2(dx,dy)+Math.PI*((back?1:0)+turn*turn*(3-2*turn));
      }
      const d=Math.hypot(a-px,b-pz);
      if(d>radius||d<.95)continue;
      const h=ground(a,b);
      if(cam){
        projection.set(a,h+1,b).project(cam);
        if(projection.z>1||projection.z< -1||Math.abs(projection.x)>1.36||Math.abs(projection.y)>1.6)continue;
        if(d<5&&Math.abs(projection.x)<.25&&Math.abs(projection.y)<.64&&cam.position.distanceToSquared(projection.set(a,h+1,b))<cam.position.distanceToSquared(projection.set(px,1,pz)))continue;
      }
      const key='ambient/'+i,o=laneActor(key,lane.look);
      keep.add(key);
      o.pivot.position.set(a,h,b);
      o.pivot.rotation.y=yaw;
      o.ride=role==='b';o.rain=rain;
      const accessory=o.ride?'bicycle':rain?(i%2?'parasol':'saffron'):'';
      if(accessory){
        if(!o.extra){o.extra=new T.Mesh(props[accessory],dye);o.pivot.add(o.extra);}
        o.extra.geometry=props[accessory];o.extra.visible=true;
        if(o.ride){o.extra.rotation.y=-Math.PI/2;o.extra.position.z=.176;}
      }else if(o.extra)o.extra.visible=false;
      const act=leg>=duration?(role==='r'?'stretchUp':'idle'):role==='r'?'run':'walk';
      const phase=lane.loop?time*speed/(spec.clips.run.seconds*3.54):o.ride?Math.min(leg,duration)*1.34:leg>=duration?(leg-duration)/1.8:leg/spec.clips[act].seconds;
      if(o.last!==act||o.wet!==rain||d<12||time-o.stepped>(eco?.135:.069)){
        paint(o,act,phase%1,o.last?Math.max(dt,time-o.stepped):1,Math.min(pixels,eco?20:550/d));
        o.stepped=time;o.wet=rain;
      }
      if(++count>=(eco?4:10))break;
    }
  }
  function update(x,z,dt,moving,sitting,pixels,weather=null,props=null,cam=null){
    const changed=scene!==s.scene||id!==j.avatar;
    if(changed){
      clearParked();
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
    obj.pivot.rotation.x=s.closeup?0:T.MathUtils.clamp(-s.grade/.95,-.09,.09);
    if(!stride.wasMoving&&moving)obj.liftOff=stride.clock;
    const travel=s.travel,step=.12*s.data.meterScale;
    if(!travel.vertical||s.closeup||!s.stroll)obj.vaulting=false;
    else if(travel.vertical>0&&travel.platform(s.x+travel.vx*step,s.y+travel.vz*step,s.scene)>.28)obj.vaulting=true;
    const oldYaw=stride.yaw;
    let {name,p}=stride.tick(x-px,z-pz,dt,moving&&!changed,sitting,s,id,s.focus,j.quiet,
      side=>!s.travel.vertical&&!s.travel.dash&&window.dispatchEvent(new CustomEvent('campus-footstep',{detail:side})));
    if(s.shutter29&&s.demo){p=.5;dt=1;}
    px=x;pz=z;
    const flight=s.closeup?0:s.travel.height;
    const lean=j.quiet||s.closeup||!moving?0:T.MathUtils.clamp(-wrap(stride.yaw-oldYaw)/Math.max(.001,dt)*.022,-.21,.21);
    obj.bank=(obj.bank||0)+(lean-(obj.bank||0))*(1-Math.exp(-dt*14));
    obj.travel=s.closeup?null:s.travel;obj.board=!s.stroll;
    obj.spot.position.y=.032+(s.closeup?0:s.travel.floor-flight)/obj.pivot.scale.y;
    obj.pivot.position.set(x,ground(x,z)+flight,z);obj.pivot.rotation.y=stride.yaw+(s.closeup?s.portraitYaw:0);
    dress(obj,moving,name);
    paint(obj,name,p,changed?1:dt,pixels);
    const keep=new Set([id]);
    if(s.pair29&&s.closeup&&spec.atelier.pairs.includes(name)){
      const k='studio-partner',peer=people.get(k)||spawn(k,id==='04-xingran'?'05-linyue':'04-xingran');
      keep.add(k);peer.mesh.layers.enable(1);peer.spot.layers.enable(1);
      peer.pivot.scale.copy(obj.pivot.scale);peer.pivot.rotation.y=s.portraitYaw;
      const gap=(name==='five'?.575:name==='wave'?.367:.251)*obj.pivot.scale.x;
      const off=new T.Vector3(gap,0,0).applyAxisAngle(new T.Vector3(0,1,0),s.portraitYaw);
      peer.pivot.position.copy(obj.pivot.position).sub(off);
      obj.pivot.position.add(off);
      paint(peer,name==='five'?'fiveL':name==='duo'?'salute':'wave',p,peer.last?dt:1,pixels);
    }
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

        const roam=!active&&!j.quiet&&['pace','leave'].includes(act);
        const f=((t+3)%18)*Math.PI/3;
        const x0=o.roamX||0,z0=o.roamZ||0;
        const dx=(roam?1.56*Math.sin(f):0)-x0,dz=(roam?.816*(1-Math.cos(f)):0)-z0;
        const step=Math.min(1,Math.min(dt,.08)*2.42/Math.max(.00001,Math.hypot(dx,dz)));
        const nx=x0+dx*step,nz=z0+dz*step;
        if(s.clear((pt.live?.x??pt.x)+nx*s.data.meterScale,(pt.live?.y??pt.y)+nz*s.data.meterScale)){
          if((dx*dx+dz*dz)*step*step>.000001)turn=Math.atan2(dx,dz);
          o.roamX=nx;o.roamZ=nz;
        }
        a+=o.roamX||0;b+=o.roamZ||0;
      }else if(pt.idle)act=pt.idle;
      else if(recipe.role==='skater')act='skate';
      else if(o.last==='ask'||o.last==='finish'&&o.age<1.2)act='finish';
      o.pivot.position.set(a,ground(a,b),b);
      const diff=wrap(turn-o.pivot.rotation.y);
      o.pivot.rotation.y+=Math.sign(diff)*Math.min(Math.abs(diff),4*dt);
      const clip=(o.cat?spec.catClips:spec.clips)[act];
      paint(o,act,t/clip.seconds%1,dt,pixels);
    }
    promenade(keep,dt,pixels,weather,props,cam);
    for(const k of people.keys())if(!keep.has(k))retire(k);
  }
  return {update,stride,people,ground,fill,dispose(){
    clearParked();
    for(const k of people.keys())drop(k);
    for(const node of Object.values(lib)){node.geometry.dispose();node.material.dispose();}
    fabric.dispose();shadow.dispose();shade.dispose();dye.dispose();localDye.dispose();
  }};
}
