import {registerHooks} from 'node:module';
import assert from 'node:assert/strict';
import {Orbit,stick,controls} from '../../dku-online/native/orbit.mjs';
registerHooks({resolve(specifier,ctx,next){
  if(specifier==='three')return {shortCircuit:true,url:new URL('../../dku-online/vendor/three.module.js',import.meta.url).href};
  return next(specifier,ctx);
}});
const T=await import('three');
const {architecture}=await import('../../dku-online/native/iris.mjs');
const close=(a,b)=>assert(Math.abs(a-b)<1e-6,a+' != '+b);
const orbit=new Orbit();
orbit.drag(500,0,1000,700,0);
orbit.advance(1/60,true);
close(orbit.yaw,-Math.PI/2);
close(orbit.intent(0,-1)[0],1);
orbit.drag(0,2000,1000,700,0);
orbit.advance(1/60,true);
close(orbit.elevation(0),.24);
orbit.drag(0,-2000,1000,700,0);
orbit.advance(1/60,true);
close(orbit.elevation(0),1.53);
orbit.yaw=Math.PI-.01;orbit.goal=-Math.PI+.01;orbit.advance(.02,false);
assert(Math.abs(orbit.yaw)>3.12);
orbit.reset();orbit.advance(.01,true);
assert.deepEqual(orbit.intent(0,-1),[0,-1]);
assert.equal(stick(.1,.05).x,0);
assert(stick(.36,0).x>0&&stick(.36,0).x<1);
assert(!stick(.98,0).run&&stick(1.1,0).run);
assert(stick(.98,0,true).run&&!stick(.83,0,true).run);

const scene=new T.Group();
for(let i=0;i<30;i++){
  const box=new T.Mesh(new T.BoxGeometry(1+i%6,4,2+i%8),new T.MeshBasicMaterial());
  box.position.set(14*Math.cos(i),i%9,14*Math.sin(i));
  scene.add(box);
}
scene.updateMatrixWorld(true);
const cull=architecture(scene);
const cam=new T.OrthographicCamera(-8,8,5,-5,.1,1500);
for(let i=0;i<72;i++){
  const yaw=orbit.yaw=i*Math.PI/36;
  const sin=Math.sin(yaw),cos=Math.cos(yaw);
  const tilt=orbit.elevation(i%4),s=Math.sin(tilt),c=Math.cos(tilt);
  cam.position.set(sin*c*500,s*500,cos*c*500);cam.lookAt(0,0,0);cam.updateMatrixWorld();
  cull(0,0,0,8,5,s,c,sin,cos);
  const planes=new T.Frustum().setFromProjectionMatrix(new T.Matrix4().multiplyMatrices(cam.projectionMatrix,cam.matrixWorldInverse));
  for(const box of scene.children){
    if(planes.intersectsBox(new T.Box3().setFromObject(box)))assert(box.visible,'premature culling');
  }
  assert(scene.children.some(o=>!o.visible));
  for(const [x,y] of [[1,0],[0,-1],[-1,1],[.2,.5]]){
    const [dx,dz]=orbit.intent(x,y);
    assert(Math.abs(dx)<=1&&Math.abs(dz)<=1);
    const screen=new T.Vector3(dx,0,dz).project(cam);
    const k=Math.max(1,Math.hypot(x,y));
    close(screen.x*8,x/k);close(screen.y*5,-y*s/k);
  }
}

// Feed the same pointer handlers as the canvas. No GPU or network needed.
const node=()=>({
  classList:{toggle(){},add(){},remove(){}},style:{removeProperty(){},setProperty(){}},
  focus(){},setAttribute(){},firstElementChild:{style:{}},setPointerCapture(){},hasPointerCapture(){return false;},
  getBoundingClientRect(){return {left:0,top:0,width:100,height:100};},clientWidth:1000,clientHeight:700
});
const pad=node(),canvas=node(),compass=node(),state={closeup:false,portraitYaw:0},j={view:0,lang:'zh',quiet:true,zoom:1};
globalThis.document={getElementById:()=>pad,createElement:()=>compass};
globalThis.matchMedia=()=>({matches:false});
let enabled=true,scale=1;
const ctrl=controls(canvas,{append(){}},state,j,()=>enabled,k=>scale*=k,()=>{});
const pointer=(pointerId,clientX,clientY)=>({pointerId,clientX,clientY,pointerType:'touch',button:0,preventDefault(){}});
pad.onpointerdown(pointer(1,50,50));pad.onpointermove(pointer(1,50,1));
canvas.onpointerdown(pointer(2,100,70));canvas.onpointermove(pointer(2,102,71));
close(ctrl.orbit.goal,0);
canvas.onpointermove(pointer(2,600,70));
const axis=ctrl.update(.016,true);
assert(axis.run);close(ctrl.orbit.intent(axis.x,axis.y)[0],1);
canvas.onpointerup(pointer(2,600,70));pad.onpointercancel(pointer(1,50,1));
assert.equal(ctrl.update(.016,true).y,0);
canvas.onpointerdown(pointer(3,20,20));canvas.onpointerdown(pointer(4,120,20));
canvas.onpointermove(pointer(4,220,20));close(scale,2);close(ctrl.orbit.goal,-Math.PI/2);
ctrl.clear();canvas.onpointermove(pointer(3,600,200));close(ctrl.orbit.goal,-Math.PI/2);
state.closeup=true;canvas.onpointerdown(pointer(5,10,10));canvas.onpointermove(pointer(5,110,10));
close(state.portraitYaw,1.2);close(ctrl.orbit.goal,-Math.PI/2);
state.closeup=false;compass.onclick();ctrl.update(.01,true);close(ctrl.orbit.yaw,0);
enabled=false;canvas.onpointerdown(pointer(6,10,10));canvas.onpointermove(pointer(6,450,10));
close(ctrl.orbit.goal,0);
console.log('PASS Three.js orbit: 72 headings, 4 lenses, 2160 box checks, stick, pinch, cancel, portrait, reset');

// Feed screen-space directions through the same world transform used by Pond.
const {Motion}=await import('../../dku-online/native/motion.mjs');
const {readFileSync}=await import('node:fs');
const root='dku-online/native/pack/';
const data=JSON.parse(readFileSync(root+'campus.json'));
const grids=Object.fromEntries(Object.keys(data.scenes).map(id=>[id,readFileSync(root+id+'.stand')]));
const sim=new Motion(data,grids);
let entries=0;
for(const d of data.doors.filter(d=>d.active)){
  for(let i=0;i<16;i++){
    const angle=i*Math.PI/8;
    orbit.yaw=angle;
    const [u,v]=[d.dx,d.dy];
    const [dx,dy]=orbit.intent(-u*Math.cos(angle)+v*Math.sin(angle),-u*Math.sin(angle)-v*Math.cos(angle));
    Object.assign(sim,{x:d.trigger.x+.65*u,y:d.trigger.y+.65*v,scene:'campus',lock:'',last:''});
    assert.equal(sim.step(dx,dy,true),d.id);
    assert.equal(sim.scene,d.scene);
    entries++;
  }
}
console.log('PASS',entries,'rotated door entries');

// Touch compatibility clicks may have detail=0. A toggle must never run twice.
const {travelDeck}=await import('../../dku-online/native/deck.mjs');
const items={},fired=[];
let flips=0;
document.createElement=()=>({...node(),dataset:{},lastChild:{},append(el){items[el.id]=el;}});
document.body={append(){}};
state.travel={request:bit=>fired.push(bit),vertical:0,cooldown:0,config:{cooldown:72}};
const sync=travelDeck(state,j,()=>flips++);
sync(true);
for(const key of ['jump','dash','lens']){
  items[key].onpointerdown?.(pointer(5,0,0));
  items[key].onclick({pointerType:'touch',detail:0});
}
assert.equal(flips,1);
assert.deepEqual(fired,[1,2]);
items.jump.onclick({detail:0,pointerType:''});
assert.deepEqual(fired,[1,2,1]);
sync(false);
items.lens.onclick({detail:1,pointerType:'mouse'});
assert.equal(flips,1);
console.log('PASS simultaneous stick and action inputs, single touch toggle, keyboard activation');
