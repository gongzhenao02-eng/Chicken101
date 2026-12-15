import * as T from 'three';
import {GLTFLoader} from '../vendor/GLTFLoader.js';
import {MeshoptDecoder} from '../vendor/meshopt_decoder.module.js';
import type {Motion} from './motion.mjs';
import type {Journal} from './save.mjs';
export async function view(canvas:HTMLCanvasElement,s:Motion,j:Journal){
  const r=new T.WebGLRenderer({canvas,antialias:true,alpha:false});
  r.outputColorSpace=T.SRGBColorSpace;
  r.toneMapping=T.ACESFilmicToneMapping;
  const world=new T.Scene(), cam=new T.OrthographicCamera(-1,1,1,-1,.1,1500);
  const key=new T.DirectionalLight(),ambient=new T.HemisphereLight(0xfff6dd,0x9cb5b7);
  key.position.set(90,180,65);
  world.add(ambient,key);
  await MeshoptDecoder.ready;
  MeshoptDecoder.useWorkers(2);
  const loader=new GLTFLoader().setMeshoptDecoder(MeshoptDecoder);
  const bytes=await fetch('../assets/dku-campus.glb').then(res=>res.arrayBuffer());
  if(crypto.subtle && Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',bytes)),b=>b.toString(16).padStart(2,'0')).join('')!==s.data.modelHash)throw Error('model hash');
  const model=(await loader.parseAsync(bytes,'')).scene;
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
  const tex=new T.TextureLoader(),avatars={};
  for(const id of Object.keys(s.data.avatars)){
    avatars[id]=await tex.loadAsync('pack/'+id+'.png');
    avatars[id].colorSpace=T.SRGBColorSpace;
  }
  const actor=new T.Sprite(new T.SpriteMaterial({map:avatars[j.avatar],alphaTest:.08,transparent:true}));
  actor.center.set(.5,.155);
  const shadow=new T.Mesh(new T.CircleGeometry(.94,32),new T.MeshBasicMaterial({color:0x143b44,transparent:true,opacity:.35}));
  shadow.rotation.x=-Math.PI/2;
  const ring=new T.Mesh(new T.RingGeometry(2.22,2.43,64),new T.MeshBasicMaterial({color:0xffce80,side:T.DoubleSide}));
  ring.rotation.x=-Math.PI/2;
  const furniture=new T.Group();
  world.add(actor,shadow,ring,furniture);
  const cube=new T.BoxGeometry(), m=new T.Matrix4();
  function release(){
    for(const part of furniture.children){part.material.dispose();part.dispose();}
    furniture.clear();
  }
  const focus=new T.Vector3(),follow=new T.Vector3(),offset=new T.Vector3();
  let scene='',time=0,light=-1,w=0,h=0,dpr=0;
  function draw(dt:number,moving:boolean,sitting=false){
    const [x,z]=s.world(s.x,s.y);
    follow.set(x,0,z);
    if(scene!==s.scene){
      scene=s.scene;
      model.visible=scene==='campus';
      release();
      for(const [color,boxes] of Object.entries(s.data.scenes[scene].boxes)){
        const mat=new T.MeshStandardMaterial({color:'#'+color,roughness:.85,emissive:color==='ffcb7b'?0x996422:0});
        const mesh=new T.InstancedMesh(cube,mat,boxes.length);
        boxes.forEach(([a,b,c,u,v,t],i)=>mesh.setMatrixAt(i,m.makeScale(u,v,t).setPosition(a,b,c)));
        furniture.add(mesh);
      }
      focus.copy(follow);offset.set(0,0,0);
    }
    if(w!==innerWidth||h!==innerHeight||dpr!==devicePixelRatio){
      w=innerWidth;h=innerHeight;dpr=devicePixelRatio;
      r.setPixelRatio(Math.min(2,dpr,Math.sqrt(4000000/(w*h))));
      r.setSize(w,h,false);
    }
    if(light!==j.sky){
      light=j.sky;
      const [sky,sun,n]=s.data.skies[light];
      world.background=new T.Color(sky);
      key.color.set(sun);key.intensity=n*2;
      ambient.intensity=n*1.85;
    }
    time+=dt;
    if(moving)offset.multiplyScalar(Math.exp(-dt*4));
    focus.lerp(follow,j.quiet?1:1-Math.exp(-dt*16));
    const half=(model.visible?42:26)/j.zoom;
    cam.top=half;cam.bottom=-half;cam.left=-half*w/h;cam.right=-cam.left;
    const angle=[.94,1.53,.64,.39][j.view];
    cam.position.copy(focus).add(offset);
    cam.position.y+=Math.sin(angle)*500;cam.position.z+=Math.cos(angle)*500;
    cam.lookAt(focus.clone().add(offset));cam.updateProjectionMatrix();
    actor.material.map=avatars[j.avatar];
    actor.position.set(x,.08+(moving&&!j.quiet?Math.abs(Math.sin(time*11))*.24:0),z);
    actor.scale.set(6.2,sitting?4.2:6.2,1);
    shadow.position.set(x,.05,z);
    const portal=s.data.targets['point:south-gate-space'];
    const [mx,mz]=s.world(portal.x,portal.y,'campus');
    ring.visible=model.visible;ring.position.set(mx,.21,mz);
    ring.scale.setScalar(j.quiet?1:1+.07*Math.sin(time*2));
    r.render(world,cam);
  }
  function zoom(k:number,x:number,y:number){
    const previous=j.zoom;
    j.zoom=T.MathUtils.clamp(j.zoom*k,.5,4);
    const diff=cam.top*(1-previous/j.zoom);
    offset.x+=diff*(x*2-w)/h;
    offset.z+=diff*(y*2/h-1)/Math.sin([.94,1.53,.64,.39][j.view]);
    offset.clampLength(0,cam.top*.6);
  }
  function dispose(){
    release();
    world.traverse(o=>{
      o.geometry?.dispose();
      for(const mat of [o.material].flat().filter(Boolean)){
        for(const val of Object.values(mat))if(val?.isTexture)val.dispose();
        mat.dispose();
      }
      if(o.isInstancedMesh)o.dispose();
    });
    for(const t of Object.values(avatars))t.dispose();
    r.dispose();
  }
  return {draw,zoom,dispose};
}
