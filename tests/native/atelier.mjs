import {registerHooks} from 'node:module';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {validLook} from '../../dku-online/native/atelier.mjs';
import {Motion} from '../../dku-online/native/motion.mjs';

registerHooks({resolve(specifier,ctx,next){
  if(specifier==='three')return {shortCircuit:true,url:new URL('../../dku-online/vendor/three.module.js',import.meta.url).href};
  return next(specifier,ctx);
}});
globalThis.self=globalThis;
globalThis.fetch=async path=>new Response(readFileSync('dku-online/native/'+path));
const T=await import('three');
const {company}=await import('../../dku-online/native/cast.mjs');
const data=JSON.parse(readFileSync('build/native/public/campus.json')),d=data.cast.atelier;
const s=new Motion(data,Object.fromEntries(Object.keys(data.scenes).map(id=>[id,new Uint8Array(readFileSync('build/native/public/'+id+'.stand'))])));
const world=new T.Scene(),j={avatar:'01-qinghe',quiet:false},cast=await company(world,s,j);
Object.assign(s,{x:data.spawn.x,y:data.spawn.y,scene:'campus',stroll:true,looks29:{},portraitYaw:0,closeup:true,demo:'idle'});
function update(){
  cast.update(...s.world(s.x,s.y),.16,false,false,450);
  return cast.people.get(j.avatar);
}
assert(!validLook(d,null)&&!validLook(d,[1,2])&&!validLook(d,d.fields.map(f=>f.names.length)));
for(const id of Object.keys(d.defaults)){
  j.avatar=id;
  assert(validLook(d,d.defaults[id]));
  for(let m=0;m<d.moods.length;m++){
    s.mood29=m;
    const o=update();
    assert.equal(o.parts.face.geometry.name,'face'+Number(data.cast.people[id].code.slice(1))+'m'+m);
    for(const mesh of Object.values(o.parts)){
      assert.equal(mesh.skeleton,o.rig);assert(mesh.layers.isEnabled(1));
      assert(mesh.geometry.attributes.position.count>0);
    }
  }
}
const o=update();
const shader={vertexShader:T.ShaderLib.lambert.vertexShader,fragmentShader:T.ShaderLib.lambert.fragmentShader,uniforms:{}};
o.parts.face.material.onBeforeCompile(shader,{});
assert(shader.vertexShader.includes('transformed.z+=hem29')&&shader.vertexShader.includes('vColor.rgb*=2.*skin29'));
for(const group of d.sets)assert(validLook(d,group.look));
for(const [i,field] of d.fields.entries()){
  const look=s.looks29[j.avatar]=[...d.sets[1].look];
  for(let n=0;n<field.names.length;n++){
    look[i]=n;
    const {parts}=update();
    if([1,2].includes(i))continue;
    if(!n&&i>=6){assert(!parts[field.key]?.visible);continue;}
    assert(parts[field.key].visible);assert.equal(parts[field.key].geometry.name,(i===0&&look[7]?'capHair':field.key)+n);
  }
}
for(const pose of [...d.pairs,...d.actions]){
  s.demo=pose;s.pair29=d.pairs.includes(pose);update();
  assert.equal(cast.people.has('studio-partner'),s.pair29);
}
s.demo='';s.pair29=false;s.closeup=false;update();
assert(!cast.people.has('studio-partner'));
const {court}=await import('../../dku-online/native/iris.mjs');
const {props}=await court(new T.Scene(),data,{},{});
assert(props.bicycle&&props.saffron&&props.parasol);
const pedestrians=(rain,clock=1)=>{
  cast.update(...s.world(s.x,s.y),.08,false,false,450,{mode:'noon',scale:1,air:{sky:[0,rain],clock}},props);
  return [...cast.people.entries()].filter(([key])=>key.startsWith('ambient/')).map(([,obj])=>obj);
};
assert(pedestrians(0).some(o=>o.ride&&o.extra.geometry===props.bicycle));
const wet=pedestrians(1);
assert(wet.length>0&&wet.every(o=>o.rain&&!o.ride&&o.extra.visible));
assert(pedestrians(0,2).every(o=>o.ride||!o.extra?.visible));
s.prefs={crowds:false};assert.equal(pedestrians(1).length,0);
s.prefs.crowds=true;j.quiet=true;assert.equal(pedestrians(0).length,0);j.quiet=false;
console.log('PASS Three.js bicycle pose and prop, umbrella swap, reduced motion and quiet campus');
cast.dispose();
assert.equal(world.children.length,0);
console.log('PASS Three.js GLTF atelier, 49 faces, every slot, colours, pairs and teardown');

// Exercise the live dialog controller with a small DOM fixture. Rendering is tested separately.
const {atelier}=await import('../../dku-online/native/atelier.mjs');
class Element {
  constructor(tag){this.tag=tag;this.style={};this.children=[];}
  setAttribute(k,v){this[k]=v;}
  append(...items){this.children.push(...items);}
  replaceChildren(){this.children=[];}
  showModal(){this.open=true;}
  close(){this.open=false;}
  focus(){document.activeElement=this;}
  getBoundingClientRect(){return {width:412,height:591};}
  querySelector(selector){return this.querySelectorAll(selector)[0];}
  querySelectorAll(selector){
    return this.children.flatMap(item=>[
      ...(item.tag===selector||'.'+item.className===selector?[item]:[]),
      ...item.querySelectorAll(selector)
    ]);
  }
}
const memory=new Map();
Object.assign(globalThis,{
  innerWidth:1200,innerHeight:760,window:new EventTarget(),
  document:{body:new Element('body'),createElement:tag=>new Element(tag)},
  localStorage:{getItem:k=>memory.get(k),setItem:(k,v)=>memory.set(k,v)}
});
let local='guest';
Object.assign(s,{portraitZoom:1,portraitYaw:0,closeup:false,demo:''});j.lang='en';
const st=atelier(s,j,{t:k=>data.words[k][1],contentLocale:()=>j.lang,inLanguage:(lang,k)=>data.words[k][lang==='zh'?0:1],script:label=>label},()=>{},()=>null,msg=>assert.equal(msg,data.words["atelier.returnHint"][1]),()=>local);
const [dialog,bubble]=document.body.children;
const tap=label=>{
  const item=dialog.querySelectorAll('button').find(n=>n.textContent.trim().endsWith(label));
  assert(item,'No control '+label);item.onclick();
};
st.open();tap('Looks');tap('Campus casual');tap('Wear it');
assert.deepEqual(s.looks29[j.avatar],d.sets[0].look);
assert.equal(s.closeup,false);
st.open();tap('Looks');tap('Dawn relay');tap('Cancel');
assert.deepEqual(s.looks29[j.avatar],d.sets[0].look);
local='other';st.tick(.016,false);assert.deepEqual(s.looks29,{});
local='guest';st.tick(.016,false);assert.deepEqual(s.looks29[j.avatar],d.sets[0].look);
st.open(true);tap('Wink');st.tick(.05,false);
assert(s.mood29===2&&!bubble.hidden);
st.tick(3,false);assert(!s.mood29&&bubble.hidden);
st.open(true);tap('For two');tap('High five');
assert(s.pair29&&s.demo==='five'&&s.closeup);
console.log('PASS web controller, apply/cancel, owner isolation, timed expression, duet');
