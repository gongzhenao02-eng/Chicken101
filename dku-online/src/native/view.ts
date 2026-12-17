import {address} from './passage.mjs';
import {elements} from './elements.mjs';
import {architecture,court} from './iris.mjs';
import {surfaces} from './surface.mjs';
import {environment} from './climate.mjs';
import {thresholds} from './doors.mjs';
import {company} from './cast.mjs';
import * as T from 'three';
import {GLTFLoader} from '../vendor/GLTFLoader.js';
import {MeshoptDecoder} from '../vendor/meshopt_decoder.module.js';
import {shoreline} from './shore.mjs';
import type {Motion} from './motion.mjs';
import type {Journal} from './save.mjs';
export async function view(canvas:HTMLCanvasElement,s:Motion,j:Journal,orbit){
  const r=new T.WebGLRenderer({canvas,antialias:false,alpha:false});
  r.outputColorSpace=T.SRGBColorSpace;
  r.toneMapping=T.ACESFilmicToneMapping;r.toneMappingExposure=1.035;
  const world=new T.Scene(),ortho=new T.OrthographicCamera(-1,1,1,-1,.1,1500);
  const outdoor=elements(T);
  const air={...outdoor.fields,vapour28:{value:null},zenith:{value:new T.Vector3()},horizon:{value:new T.Vector3()},sunAxis:{value:new T.Vector3()}};
  const dome=new T.Mesh(new T.SphereGeometry(336,24,12),new T.ShaderMaterial({
    side:T.BackSide,depthWrite:false,toneMapped:false,uniforms:air,
    vertexShader:`varying vec3 direction;
    void main(){direction=position;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}`,
    fragmentShader:`varying vec3 direction;
    uniform vec4 sun28,cloud28,era28,walk28,eye28,cap28,rim28;
    uniform sampler2D vapour28;
    uniform vec3 zenith,horizon,sunAxis;
    // DKU_SHARED_HORIZON
    void main(){gl_FragColor=vec4(daylight(direction,zenith,horizon,sunAxis),1.);}`
  }));
  dome.renderOrder=20;
  world.add(dome);
  const chase=new T.PerspectiveCamera(48,1,.09,360);
  let cam=ortho,pull=0,distance=5.35;
  const frustum=new T.Frustum(),matrix=new T.Matrix4();
  const trail=new T.InstancedMesh(new T.OctahedronGeometry(.155,0),new T.MeshBasicMaterial({vertexColors:true,toneMapped:false}),2400);
  trail.frustumCulled=false;trail.count=0;world.add(trail);
  const routePalette=[0xffc65c,0x8fe0c4,0xffe7a3].map(c=>new T.Color(c));
  let drawn=null;
  function trace(){
    if(drawn===s.path)return;
    drawn=s.path;let n=0;
    const m=new T.Matrix4();
    for(let i=1;i<(drawn?.length||0)&&n<2400;i++){
      const [a,b]=drawn[i-1],[x,y]=drawn[i],len=Math.hypot(x-a,y-b);
      for(let j=0;j<len&&n<2400;j+=2.3){
        const [u,v]=s.world(a+j*(x-a)/len,b+j*(y-b)/len);
        trail.setMatrixAt(n,m.makeTranslation(u,(s.scene==='campus'?cast.ground(u,v):0)+.17,v));
        trail.setColorAt(n,routePalette[n%routePalette.length]);n++;
      }
    }
    trail.count=n;trail.instanceMatrix.needsUpdate=true;if(trail.instanceColor)trail.instanceColor.needsUpdate=true;
  }
  const key=new T.DirectionalLight(),fill=new T.DirectionalLight(0x9ad8c6,.22),ambient=new T.HemisphereLight(0xfff6dd,0x75969b);
  key.position.set(90,180,65);
  fill.position.set(-80,95,-65);world.add(ambient,key,fill);
  await MeshoptDecoder.ready;
  MeshoptDecoder.useWorkers(2);
  const loader=new GLTFLoader().setMeshoptDecoder(MeshoptDecoder);
  const bytes=await fetch('../assets/dku-campus.glb').then(res=>res.arrayBuffer());
  if(crypto.subtle && Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',bytes)),b=>b.toString(16).padStart(2,'0')).join('')!==s.data.modelHash)throw Error('model hash');
  const asset=await loader.parseAsync(bytes,''),model=asset.scene;
  MeshoptDecoder.useWorkers(0);
  const {factor,pivot,group}=s.data.library;
  const origin=new T.Vector3(...pivot);
  model.traverse(o=>{
    if(o.userData['Campus group']===group){
      o.position.sub(origin).multiplyScalar(factor).add(origin);
      o.scale.multiplyScalar(factor);
      o.updateMatrix();
    }
  });
  world.add(model);
  const climate=environment(T,model,s,j);let scale=0;
  const upgrade=shoreline(T,loader,world,model,s.data,outdoor.fields).catch(e=>{
    console.warn('Retaining original exterior',e);return ()=>{};
  });
  const botanicalGrain={value:null},focus35={value:new T.Vector4()};
  const [cast,flowers,finishes]=await Promise.all([company(world,s,j),court(world,s.data,botanicalGrain,outdoor.fields,focus35),surfaces(world,asset,s.data,r,outdoor.fields,focus35)]);
  const shore=await upgrade,cull=architecture(model,s.data.detailBands);
  if(shore.pool)shore.pool.material=finishes.basin();
  botanicalGrain.value=finishes.weave;air.vapour28.value=finishes.vapour;
  const doors=thresholds(world,s,cast);
  // Render the original skinned mesh against a single still illustration.
  // Keep the illustrated paving at the bottom even on ultrawide screens.
  for(const lamp of [key,ambient,fill])lamp.layers.enable(1);
  const garden=new T.Mesh(new T.PlaneGeometry(),new T.MeshBasicMaterial({toneMapped:false}));
  garden.layers.set(1);garden.visible=false;world.add(garden);
  let imageRatio=0,disposed=false;
  const painting=new T.TextureLoader().load('pack/magnolia.png',texture=>{
    if(disposed){texture.dispose();return;}
    texture.colorSpace=T.SRGBColorSpace;
    garden.material.map=texture;garden.material.needsUpdate=true;
    imageRatio=texture.image.width/texture.image.height;
  });
  const ring=new T.Mesh(new T.RingGeometry(2.22,2.43,64),new T.MeshBasicMaterial({color:0xffce80,side:T.DoubleSide}));
  ring.rotation.x=-Math.PI/2;
  const aura=new T.Group();
  for(const [inner,outer,color,opacity] of [[.64,.69,0xffd377,.72],[1.07,1.095,0x8ee0c5,.42]]){
    const mesh=new T.Mesh(new T.RingGeometry(inner,outer,64),new T.MeshBasicMaterial({color,transparent:true,opacity,depthWrite:false,side:T.DoubleSide,toneMapped:false}));
    mesh.rotation.x=-Math.PI/2;aura.add(mesh);
  }
  const motes=new T.InstancedMesh(new T.OctahedronGeometry(.052,0),new T.MeshBasicMaterial({vertexColors:true,transparent:true,opacity:.78,depthWrite:false,toneMapped:false,blending:T.AdditiveBlending}),48);
  motes.frustumCulled=false;motes.instanceMatrix.setUsage(T.DynamicDrawUsage);
  const streak=new T.Vector3();
  const motePalette=[0xffe5a6,0xa9efd3,0xffb7ad];
  for(let i=0;i<48;i++)motes.setColorAt(i,new T.Color(motePalette[i%3]));
  if(motes.instanceColor)motes.instanceColor.needsUpdate=true;
  const furniture=new T.Group();
  world.add(ring,aura,motes,furniture);
  const cube=new T.BoxGeometry(), m=new T.Matrix4();
  function release(){
    for(const part of furniture.children){part.material.dispose();part.dispose();}
    furniture.clear();
  }
  const aim=new T.Vector3(),focus=new T.Vector3(),follow=new T.Vector3(),offset=new T.Vector3();
  let scene='',time=0,light=-1,w=0,h=0,dpr=0;
  const weatherMotion=matchMedia('(prefers-reduced-motion: reduce)');
  let frozen=false,prior='';
  function draw(dt:number,moving:boolean,sitting=false){
    // A modal without an active conversation freezes its backdrop. Keep
    // the network/UI loop alive and invalidate the surface on resize.
    const pause=dt===0&&document.querySelector('dialog')?.open&&!s.focus&&!s.peers?.size;
    if(frozen&&pause&&w===innerWidth&&h===innerHeight&&dpr===devicePixelRatio&&scene===s.scene)return;
    frozen=pause;
    const [x,z]=s.world(s.x,s.y);
    const kitty=Object.hasOwn(s.data.cast.catClips,s.demo);
    const sight=s.sight,wide=j.view===1,third=!s.closeup&&!sight?.overview&&(j.view===4||!!sight);
    const swapped=third!==(cam===chase);
    cam=third?chase:ortho;
    const t=s.travel;
    const speed=Math.hypot(t.vx,t.vz);
    const dynamic=!j.quiet&&weatherMotion.matches===false;
    const rush=dynamic?Math.min(1.18,Math.max(0,(speed-1.45)/2.1)):0;
    pull+=((swapped||!dynamic)?1:1-Math.exp(-dt*5))*(rush-pull);
    const portrait=1-1/s.portraitZoom;
    const height=s.closeup?(kitty?.45:(.92+.85*portrait)*s.data.cast.people[j.avatar].heightScale):wide?0:third?1.42:1.18;
    follow.set(x,cast.ground(x,z)+height+(s.closeup?0:t.height*.33),z);
    if(swapped){focus.copy(follow);offset.setScalar(0);}
    if(scene!==s.scene){
      scene=s.scene;
      model.visible=scene==='campus';
      release();
      for(const [color,boxes] of Object.entries(s.data.scenes[scene].boxes)){
        const mat=finishes.furnishing(color,scene!=='campus');
        const mesh=new T.InstancedMesh(cube,mat,boxes.length);
        boxes.forEach(([a,b,c,u,v,t],i)=>mesh.setMatrixAt(i,m.makeScale(u,v,t).setPosition(a,b,c)));
        furniture.add(mesh);
      }
      focus.copy(follow);offset.set(0,0,0);
    }
    const weather=climate(dt);
    if(scale!==weather.scale||w!==innerWidth||h!==innerHeight||dpr!==devicePixelRatio){
      w=innerWidth;h=innerHeight;dpr=devicePixelRatio;
      scale=weather.scale;
      const px=Math.max(1,Math.min(2.5,dpr))*scale;
      // A single resize. setPixelRatio followed by setSize reallocates twice.
      const limit=scale>1.3?8294400:5760000*Math.min(1,scale*scale);
      r.setDrawingBufferSize(w,h,Math.min(px,Math.sqrt(limit/Math.max(1,w*h))));
    }
    const portraitSession=s.closeup&&s.portraitBackdrop&&imageRatio>0;
    const mode=portraitSession?'neutral':weather.mode;
    if(light!==mode){
      light=mode;cast.fill.value=light==='night'?.36:.185;
      const [sky,sun,n,x,z,zenith,horizon]=s.data.pond.modes[light];
      air.sunAxis.value.set(x,68,z);
      air.zenith.value.fromArray(new T.Color(zenith).convertLinearToSRGB().toArray());
      air.horizon.value.fromArray(new T.Color(horizon).convertLinearToSRGB().toArray());
      key.position.set(x,180,z);
      for(const m of weather.windows)m.emissive.setHex(light==='night'?0x623a14:0);
      world.background=new T.Color(sky);
      key.color.set(sun);key.intensity=n*2;
      fill.color.set(light==='night'?0x8198e7:light==='gold'?0xffb886:0x9ad8c6);fill.intensity=light==='night'?.31:.22;
      ambient.intensity=n*2.02+.36;
    }
    const daylight=weather.air;
    key.position.fromArray(daylight.sun).normalize().multiplyScalar(200);
    key.intensity=s.data.pond.modes[light][2]*2*(1-.61*daylight.sky[0]);
    time+=dt;
    outdoor.fields.touch33.value.z=Math.min(100,outdoor.fields.touch33.value.z+dt);
    if(s.closeup)offset.setScalar(0);
    if(moving||orbit.yaw!==orbit.goal||orbit.pitch!==orbit.tilt)offset.multiplyScalar(Math.exp(-dt*4));
    focus.lerp(follow,!dynamic||s.closeup?1:1-Math.exp(-dt*(speed>10?52:16)));
    if(third){
      focus.x+=(x-focus.x)*.26;
      focus.z+=(z-focus.z)*.26;
    }
    const lens=third?0:s.closeup?(kitty?.85:1.12/s.portraitZoom/(s.dress29?.factor??1)):Math.max(2.48,(model.visible?[s.stroll?5.9:21,42,19,5.8]:[s.stroll?5.8:16,26,13,5.5])[j.view]*(1+(j.view===1?0:.09*pull))/j.zoom);
    const snap=!dynamic||s.closeup||swapped||prior!==scene||dt===0;
    let half=snap?lens:ortho.top+(lens-ortho.top)*(1-Math.exp(-dt*12));
    if(Math.abs(lens-half)<.001)half=lens;
    prior=scene;
    const angle=sight?.angle??(s.closeup?.14:orbit.elevation(j.view)),yaw=sight?.yaw??(s.closeup?0:orbit.yaw);
    const sin=Math.sin(yaw),cos=Math.cos(yaw);
    let reach=500;
    aim.copy(focus);
    if(sight){
      aim.fromArray(sight.aim);
      reach=sight.reach;
      if(sight.overview){
        half=sight.span*.5;
        ortho.top=half;ortho.bottom=-half;ortho.left=-half*w/h;ortho.right=-ortho.left;
        ortho.far=2400;
      }
      chase.aspect=w/h;chase.fov=sight.fov;
      if(!sight.overview)half=reach*Math.tan(chase.fov*Math.PI/360);
    }else if(third){
      const wanted=T.MathUtils.clamp((5.35+pull*1.26)/Math.pow(j.zoom,.72),3.55,10);
      // Sweep the boom across the same stand grid as the player. Contract
      // immediately, then ease out after a corner to avoid camera pumping.
      const limit=orbit.boom(s,wanted,angle);
      distance=snap?limit:Math.min(limit,distance+(limit-distance)*(1-Math.exp(-dt*6)));
      reach=distance;
      // Reserve room for the dock when a wall draws the lens in. Keep
      // this correction out of the smoothed world-space follow target.
      aim.y-=.36*T.MathUtils.clamp((5.2-distance)/1.72,0,1);
      chase.aspect=w/h;chase.fov=48+pull*3.4;
      half=distance*Math.tan(chase.fov*Math.PI/360);
    }else{
      aim.add(offset);
      ortho.top=half;ortho.bottom=-half;ortho.left=-half*w/h;ortho.right=-ortho.left;
    }
    cam.position.set(sin*Math.cos(angle),Math.sin(angle),cos*Math.cos(angle)).multiplyScalar(reach).add(aim);
    cam.lookAt(aim);
    shore(third?cam.position:aim,model.visible,scale<.8);
    if(s.dress29&&s.closeup){
      cam.translateX(half*s.dress29.x/h);
      cam.translateY(-half*s.dress29.y/h);
    }
    cam.updateProjectionMatrix();cam.updateMatrixWorld();
    if(third)frustum.setFromProjectionMatrix(matrix.multiplyMatrices(cam.projectionMatrix,cam.matrixWorldInverse));
    cam.layers.set(portraitSession?1:0);
    garden.visible=portraitSession;
    if(portraitSession){
      const span=Math.max(half,cam.right/imageRatio);
      garden.scale.set(2*span*imageRatio,2*span,1);
      garden.quaternion.copy(cam.quaternion);
      garden.position.set(0,span-half,-3).applyQuaternion(cam.quaternion).add(aim);
    }else{
      if(model.visible)cull(aim.x,aim.y,aim.z,half*w/h,half,Math.sin(angle),Math.cos(angle),sin,cos,third?frustum:null,cam.position,
        sight||s.prefs?.quality==='high'?0:s.prefs?.quality==='low'?.76:1);
      flowers(s,j,aim,half*w/h,half,angle,dt,weather,yaw,sight?aim:follow,third?reach:0);
    }
    cast.update(x,z,dt,moving,sitting,h*1.92*Math.max(.4,Math.cos(angle))/(2*half),weather,flowers.props,cam);
    const floor=cast.ground(x,z);
    if(sight&&cast.people.has(j.avatar))cast.people.get(j.avatar).pivot.visible=false;
    finishes.update(x,floor+(s.closeup?0:t.height),z,cam,h,mode,portraitSession||!!sight,s.closeup||!!sight,half);
    aura.visible=model.visible&&!s.closeup&&!sight;aura.position.set(x,floor+t.floor+.045,z);aura.rotation.y=time*.12;
    aura.children[0].scale.setScalar(1+.035*Math.sin(time*2.1));aura.children[1].scale.setScalar(1+.06*Math.sin(time*1.35+.8));
    const land=dynamic&&t.land?Math.sin(Math.PI*t.land/t.config.landTicks):0;
    const push=dynamic&&t.dash?Math.sin(Math.PI*t.dash/t.config.dashTicks):0;
    aura.scale.setScalar(1+.38*land+.22*push);
    motes.visible=model.visible&&!j.quiet&&!s.closeup&&!sight&&half<24;
    if(motes.visible){
      for(let i=0;i<48;i++){
        const u=time*.34+i*2.399,rad=2.2+(i%9)*.31,sz=.55+.5*(i%7)/6;
        if(push&&i<14){
          const trail=push*(.08+.084*i),norm=Math.max(.01,speed);
          m.makeRotationY(Math.atan2(t.vx,t.vz)).scale(streak.set(.22,.22,2.3*push+.24));
          m.setPosition(x+Math.sin(i*2.4)*.5-t.vx/norm*trail,floor+t.height+.3+((i*7)%13)*.08,z+Math.cos(i*2.4)*.5-t.vz/norm*trail);
        }else m.makeScale(sz,sz,sz).setPosition(x+Math.sin(u*.73)*rad,floor+.45+(i*1.73%3.8)+.25*Math.sin(u*1.7),z+Math.cos(u*.59)*rad);
        motes.setMatrixAt(i,m);
      }
      motes.instanceMatrix.needsUpdate=true;
    }
    const portal=s.data.targets['point:south-gate-space'];
    const [mx,mz]=s.world(portal.x,portal.y,'campus');
    ring.visible=model.visible&&!sight;ring.position.set(mx,.21,mz);
    ring.scale.setScalar(j.quiet?1:1+.07*Math.sin(time*2));
    doors(dt);trace();trail.visible=!sight;
    dome.visible=third&&model.visible;
    if(dome.visible)dome.position.copy(cam.position);
    outdoor.update(daylight,cam,cast,t,moving);
    r.render(world,cam);
    if(s.bubble29&&!s.bubble29.hidden){
      const o=cast.people.get(j.avatar),b=s.bubble29;
      const v=o.pivot.position.clone();v.y+=1.86*o.pivot.scale.y;v.project(cam);
      b.style.left=T.MathUtils.clamp((1+v.x)*w/2,78,w-78)+'px';
      b.style.top=T.MathUtils.clamp((1-v.y)*h/2,62,h-10)+'px';
      b.style.visibility=Math.abs(v.z)>1?'hidden':'visible';
    }
    for(const o of cast.people.values())if(o.tag){
      const p=o.pivot.position.clone();p.y+=2.16;p.project(cam);
      o.tag.hidden=!!sight||portraitSession||Math.abs(p.x)>1||Math.abs(p.y)>1||Math.abs(p.z)>1;
      o.tag.style.left=(1+p.x)*50+'%';o.tag.style.top=(1-p.y)*50+'%';
    }
  }
  function zoom(k:number,x:number,y:number){
    if(s.closeup){
      if(!Object.hasOwn(s.data.cast.catClips,s.demo))s.portraitZoom=T.MathUtils.clamp(s.portraitZoom*k,1,3.2);
      return;
    }
    const previous=j.zoom;
    j.zoom=T.MathUtils.clamp(j.zoom*k,.5,4);
    if(j.view===4)return;
    const diff=cam.top*(1-previous/j.zoom);
    if(!diff)return;
    const dx=diff*(x*2-w)/h,dz=diff*(y*2/h-1)/Math.sin(orbit.elevation(j.view));
    offset.x+=dx*Math.cos(orbit.yaw)+dz*Math.sin(orbit.yaw);
    offset.z+=dz*Math.cos(orbit.yaw)-dx*Math.sin(orbit.yaw);
    offset.clampLength(0,cam.top*.6);
  }
  function dispose(){
    disposed=true;if(!garden.material.map)painting.dispose();
    cast.dispose();finishes.dispose();release();
    world.traverse(o=>{
      o.geometry?.dispose();if(o.isInstancedMesh)o.dispose();
      for(const mat of [o.material].flat().filter(Boolean)){
        for(const val of Object.values(mat))if(val?.isTexture)val.dispose();
        mat.dispose();
      }
    });

    r.dispose();
  }
  function pick(x,y){
    const bounds=canvas.getBoundingClientRect(),ray=new T.Raycaster();
    ray.setFromCamera(new T.Vector2(2*(x-bounds.left)/bounds.width-1,1-2*(y-bounds.top)/bounds.height),cam);
    return address(s.data,ray.ray.origin,ray.ray.direction);
  }
  // Re-render from the same 3D camera. No resampling of the gameplay bitmap.
  function print(){
    const old=r.getPixelRatio(),cap=Math.min(4096,r.capabilities.maxTextureSize);
    const dpi=Math.min(cap/Math.max(w,h),Math.sqrt(8294400/(w*h)));
    const photo=document.createElement('canvas');
    try{
      r.setDrawingBufferSize(w,h,dpi);
      r.render(world,cam);
      photo.width=canvas.width;photo.height=canvas.height;
      const ctx=photo.getContext('2d',{alpha:false});
      if(!ctx||!photo.width||r.getContext().isContextLost())return canvas;
      ctx.drawImage(canvas,0,0);return photo;
    }catch{return canvas;}
    finally{r.setDrawingBufferSize(w,h,old);r.render(world,cam);}
  }
  return {draw,zoom,dispose,cast,pick,print,water:(x,z,jet)=>outdoor.fields.touch33.value.set(x,z,0,jet?1:0),center:()=>offset.setScalar(0)};
}
