// Exercise worker lifecycle against an in-memory Cache API, independent of a browser.
import vm from 'node:vm';
import fs from 'node:fs';
import assert from 'node:assert/strict';
const root='dku-online/native/',scope='https://local.invalid/demo/native/';
const registry=new Map(),events={};
const self={registration:{scope},clients:{claim:async()=>{}},location:new URL(scope),addEventListener:(k,f)=>events[k]=f};
const caches={open:async name=>{
  if(!registry.has(name)){
    const map=new Map();
    registry.set(name,{keys:async()=>[...map.keys()].map(url=>({url})),put:async(k,v)=>map.set(k,v),match:async k=>map.get(k)});
  }
  return registry.get(name);
},keys:async()=>[...registry.keys()],delete:async k=>registry.delete(k)};
let corrupt=false;
const fetch=async url=>{
  const name=new URL(url).pathname.slice('/demo/'.length);
  return new Response(corrupt&&name.endsWith('.glb')?'bad':fs.readFileSync('dku-online/'+name));
};
const code=fs.readFileSync(root+'sw.js','utf8');
const run=src=>vm.runInNewContext(src,{self,caches,URL,crypto,fetch});
function dispatch(k,data={}){
  let p;events[k]({...data,waitUntil:v=>p=v,respondWith:v=>p=v});return p;
}
run(code);
await dispatch('install');await dispatch('activate');
const [valid]=registry.keys();
assert((await registry.get(valid).keys()).length>50);
assert(await dispatch('fetch',{request:{method:'GET',mode:'navigate',url:scope+'?target=point:lake'}}));
assert.equal(dispatch('fetch',{request:{method:'GET',url:new URL('/campus/notices',scope).href}}),undefined);
corrupt=true;run(code.replace('const revision="','const revision="next'));
await assert.rejects(dispatch('install'));
assert.deepEqual([...registry.keys()],[valid]);
console.log('Offline manifest, subpath navigation, API exclusion, corrupt update rollback OK (worker simulation)');
