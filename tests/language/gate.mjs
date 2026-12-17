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
for(const lang of ['en','zh','zh-Hant','es','fr','ar','ru','kk','de','ko','ja','pt']){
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
  const buttons=document.body.children[0].children[1].children;
  assert.deepEqual(buttons.map(b=>b.dataset.lang),['zh','zh-Hant','en','ja','ko','es','fr','de','pt','ru','kk','ar']);
  assert.equal(document.documentElement.dir,lang==='ar'?'rtl':'ltr');
  buttons.find(b=>b.dataset.lang!==lang).onclick();
  assert.equal(L.state.lang,lang);
  document.dispatchEvent(new Event('compositionend'));
  await new Promise(resolve=>setTimeout(resolve,5));
  assert.notEqual(L.state.lang,lang);
  const next=fixture('native',lang,storage);
  assert(!next.gate);
  assert.equal(await next.L.ready,L.state.lang);
}
const deep=fixture('server','en',new Map(),'#event/31');
assert.equal(deep.gate.className,'wj-switch');
assert.equal(await deep.L.ready,'en');
const unsafe=fixture('server','zh',new Map(),'#event/../../');
assert.equal(unsafe.gate.tag,'dialog');
console.log('PASS bootstrap model: 12 interface languages, explicit choice, keyboard focus, IME defer, reload, public deep link, invalid path');

const {tasks}=JSON.parse(fs.readFileSync('dku-online/native/pack/campus.json'));
for(const lang of ['es','fr','ar','ru','kk','de','ko','ja','pt']){
  const storage=new Map([['wj.lang',lang]]);
  const {L}=fixture('native','en',storage);
  const {L:profile}=fixture('profile','en',storage);
  assert.equal(profile.state.lang,lang);
  assert.notEqual(profile.text('Save profile'),'Save profile');
  for(const label of ['Return to starting point','Choose a JSON save file',...tasks.flatMap(q=>[q.en,...q.steps.map(step=>step[2])])]){
    assert.notEqual(L.text(label),label,lang+' '+label);
  }
  const preview=L.t('ui.import.preview',{scene:'MyScene',avatar:'MyAvatar',saved:7,plans:4});
  for(const value of ['MyScene','MyAvatar','7','4'])assert(preview.includes(value));
}
console.log('PASS profile preference, settings, quest steps and import placeholders');

// A matching UI word must never translate one row of an English directory.
for(const lang of ['zh','en','es','fr','ar','ru','kk','de','ko','ja','pt']){
  const {L}=fixture('native',lang,new Map([['wj.lang',lang]]));
  for(const [key,pair] of Object.entries(words)){
    if(/^(target|arrival|find|cast|stamp|guide|review)\./.test(key)){
      const vars=Object.fromEntries([...pair[1].matchAll(/\{(\w+)\}/g)].map(([,v])=>[v,'{'+v+'}']));
      assert.equal(L.t(key,vars),pair[lang==='zh'?0:1],lang+' '+key);
    }
  }
}
console.log('PASS consistent directory and collection languages');

for(const lang of ['zh','en','ar','ja','es','de','fr','ko','ru','kk','pt']){
  const storage=new Map([['wj.lang',lang]]);
  const {L}=fixture('native',lang,storage);
  const edition=lang==='zh'?'zh':'en';
  const saved=L.t('ui.action.language');
  L.withEdition(edition,()=>{
    assert.equal(L.t('ui.action.language'),words['ui.action.language'][edition==='zh'?0:1]);
    for(const key of ['ui.title','ui.copy.boot','atelier.title','atelier.card','portrait.court','portrait.legacy','letters.title','ui.copy.walks']){
      assert.doesNotMatch(L.t(key),/water court|水庭|水亭/i);
    }
  });
  assert.equal(L.t('ui.action.language'),saved);
  const legacy=fixture('public','zh',storage);
  assert.equal(legacy.L.state.lang,edition);
  assert.equal(storage.get('wj.lang'),lang);
}
console.log('PASS panel language isolation, generic labels and linked pages');

for(const system of ['zh-Hant','zh-TW','zh-HK','zh-MO']){
  const storage=new Map();
  const {document,L}=fixture('native',system,storage);
  assert.equal(document.activeElement.textContent,'繁體中文');
  document.activeElement.onclick();
  assert.equal(await L.ready,'zh-Hant');
  assert.equal(L.t('target.place:library.title'),'圖書館');
  assert.equal(L.text('Choose a JSON save file'),'選擇 JSON 存檔');
  assert.equal(L.script('校园漫游 · 宿舍'),'校園漫遊 · 宿舍');
  assert.equal(L.t('ui.action.language'),'切換語言');
  const profile=fixture('profile','en',storage);
  assert.equal(profile.L.text('My profile'),'個人資料');
}
console.log('PASS Traditional Chinese locale, catalog, settings and profile');
