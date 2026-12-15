import {readFileSync as read} from 'node:fs';
import {runInNewContext} from 'node:vm';
import assert from 'node:assert/strict';
const src=read('server/src/main/resources/static/review.js','utf8');
const parse=runInNewContext('('+src.slice(src.indexOf('function parseNotes'),src.indexOf('export async function openReview'))+')',{T:k=>k});
const {doors}=JSON.parse(read('server/src/main/resources/entrances06.json'));
const id=doors[0].id, line='01｜楼名｜'+id+'｜1｜2｜3｜G｜';
const short='01　楼名　['+id+']　｜现状　｜朝向与公开地标　｜日期　｜补充';
for(const invalid of [short,line+'待核',line.replace(id,doors[1].id)+'已改',short+'\n说明\n'+short+'\n重复',line+'a'.repeat(601)])
  assert.throws(()=>parse(invalid,doors));
for(const valid of [line+'已改',short+'\r\n已改',short.replace('现状','已改')])
  assert.equal(parse(valid,doors).get(id),'已改');
for(const p of process.argv.slice(2)){
  const ids=Array.from(parse(read(p,'utf8'),doors).keys(),key=>doors.find(x=>x.id===key).no);
  console.log('Read nonempty rows',ids.join(','));
}
console.log('PASS numbered TXT, placeholders, duplicate, mismatched ID and length checks');
