// Unit exercise of the real bootstrap with a minimal DOM. No pixel or browser claims.
import vm from 'node:vm';
import fs from 'node:fs';
import assert from 'node:assert/strict';
const source=fs.readFileSync('dku-online/design/language.js','utf8');
const {words}=JSON.parse(fs.readFileSync('dku-online/native/pack/campus.json'));
function fixture(mode,language,local=new Map(),hash=''){
  const document=new EventTarget();
  class Node extends EventTarget{
    constructor(tag){super();this.tag=tag;this.children=[];this.dataset={};}
    setAttribute(k,v){this[k]=v;}
    removeAttribute(k){delete this[k];}
    append(...n){this.children.push(...n);}
    prepend(n){this.children.unshift(n);}
    showModal(){this.open=true;}
    close(){this.open=false;}
    remove(){this.removed=true;}
    focus(){document.activeElement=this;}
  }
  Object.assign(document,{body:new Node('body'),documentElement:new Node('html'),
    currentScript:{dataset:{mode}},readyState:'loading',createElement:tag=>new Node(tag),
    createTextNode:data=>({data}),querySelector:()=>null,querySelectorAll:()=>[],getElementById:()=>null});
  const context={document,window:new EventTarget(),CustomEvent,setTimeout,URLSearchParams,
    navigator:{language},location:{hash},CampusWords:words,localStorage:{getItem:k=>local.get(k),setItem:(k,v)=>local.set(k,v)}};
  vm.runInNewContext(source,context);
  document.dispatchEvent(new Event('DOMContentLoaded'));
  return {document,L:context.CampusLocale,gate:document.body.children[0]};
}
for(const lang of ['en','zh']){
  const storage=new Map();
  const {L,document,gate}=fixture('native',lang,storage);
  assert(gate.open);assert.equal(document.activeElement.dataset.lang,lang);
  assert.equal(storage.size,0);
  gate.onkeydown({key:'ArrowLeft',target:document.activeElement,preventDefault(){}});
  assert.notEqual(document.activeElement.dataset.lang,lang);
  gate.onkeydown({key:'ArrowRight',target:document.activeElement,preventDefault(){}});
  document.activeElement.onclick();
  assert.equal(await L.ready,lang);
  assert(gate.removed);
  document.dispatchEvent(new Event('compositionstart'));
  L.toggle();
  assert.equal(L.state.lang,lang);
  document.dispatchEvent(new Event('compositionend'));
  await new Promise(resolve=>setTimeout(resolve,5));
  assert.notEqual(L.state.lang,lang);
  const next=fixture('native',lang,storage);
  assert(!next.gate);
  assert.equal(await next.L.ready,L.state.lang);
}
const deep=fixture('server','en',new Map(),'#event/31');
assert.equal(deep.gate.tag,'section');
assert.equal(await deep.L.ready,'en');
const unsafe=fixture('server','zh',new Map(),'#event/../../');
assert.equal(unsafe.gate.tag,'dialog');
console.log('PASS bootstrap model: cold zh/en, explicit choice, keyboard focus, IME defer, reload, public deep link, invalid path');
