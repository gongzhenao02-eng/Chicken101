import fs from 'node:fs';
import assert from 'node:assert/strict';
await import('../../dku-online/design/language.js');
const L=globalThis.CampusLocale;
const {targets,words,aliases}=JSON.parse(fs.readFileSync('dku-online/native/pack/campus.json'));
const data=new Map();
const storage={getItem:k=>data.get(k),setItem:(k,v)=>data.set(k,v)};
assert.equal(L.suggest('zh-Hant'),'zh');
assert.equal(L.suggest('fr-FR'),'en');
let p=L.preference(storage,'en');
assert.equal(p.read(0),null);
p.choose('zh');
assert.equal(p.identify(42,'en'),'en');
assert.equal(p.lang,'zh');
p.choose('en');
assert.equal(p.identify(42,'zh'),null);
p.identify(0);assert.equal(p.lang,'zh');
p.identify(7);p.choose('zh');p.identify(0);
assert.equal(p.read(7),'zh');
assert.equal(p.read(42),'en');
assert.equal(p.identify(42,'en'),null);
assert.throws(()=>p.choose('xx'));
p=L.preference(storage,'en');
p.identify(42,'zh',true);assert.equal(p.lang,'zh');
p.identify(0);assert.equal(p.lang,'zh');
data.clear();assert.equal(p.read(0),null);
const denied=L.preference({getItem(){throw Error()},setItem(){throw Error()}},'en');
denied.choose('zh');assert.equal(denied.lang,'zh');
assert.equal(L.intent('#event/33'),'#event/33');
for(const bad of ['#event/../../','//outside','#map/http://test','#event/abc%0a'])assert.equal(L.intent(bad),null);
const door='door:library-east-1ujcrvu';
assert.equal(L.target('?target='+encodeURIComponent(door),targets,aliases),door);
assert.equal(L.target('?target=__proto__',targets,aliases),null);
assert.equal(L.target('?target=door:no',targets,aliases),null);
for(const [id,names] of Object.entries({
 'place:library':['LIB','图书馆','Library'],
 'place:academic-building':['AB','学术楼','Academic Building'],
 'place:community-center-e':['CCTE','Community Center East','社区中心东楼'],
 'point:clubs':['社团集合点','Club meeting point']
}))for(const name of names)assert(targets[id].search.includes(name.toLowerCase()),name);
assert(!targets['point:clubs'].search.includes('ccte'));
assert.equal(Object.values(targets).filter(t=>t.kind==='GATE'&&t.search.includes('ccte')).length,3);
for(const [n,k,answer] of [[0,'zero','You have no unread notifications.'],[1,'one','You have one unread notification.'],[2,'other','You have 2 unread notifications.']])
 assert.equal(L.format(words,'en','notice.unread.'+k,{count:n}),answer);
assert.throws(()=>L.format(words,'zh','notice.unread.other'));
assert.throws(()=>L.format(words,'zh','bad.key'));
for(const tz of ['America/New_York','Asia/Shanghai','Europe/Paris']){
 process.env.TZ=tz;
 assert.match(L.campusDate('2026-03-31T16:05:00Z','en'),/Apr 1, 2026.*00:05/);
 assert.match(L.campusDate('2026-03-08T07:10:00Z','en'),/15:10/);
}
const n={fields:{title:'读书',body:'原文 & {id}',original_language:'zh',alternate_title:'Reading',alternate_body:'A'.repeat(4500)}};
assert.equal(L.noticeText(words,'zh',n,'body'),'原文 & {id}');
assert.equal(L.noticeText(words,'en',n,'body').length,4500);
delete n.fields.alternate_title;
assert.equal(L.noticeText(words,'en',n,'body'),n.fields.body);
assert.equal(L.noticeText(words,'en',{...n,state:'WITHDRAWN'},'body'),'');
assert.equal(L.noticeText(words,'en',{...n,category:'CHANGE',event_title:'My event',cancelled:true},'title'),'My event · Cancelled');
console.log('PASS language preference, isolation, conflict, failed storage, routes, campus search, plurals, Shanghai dates and authored variants');
