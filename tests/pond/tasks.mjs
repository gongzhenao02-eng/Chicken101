import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {progress} from '../../dku-online/native/tasks.mjs';
const d=JSON.parse(readFileSync('dku-online/native/pack/campus.json'));
for(const q of d.tasks){
  const j={saved:['club:heart','resource:library'],progress:[],stamps:[]};
  for(const [code] of [...q.steps].reverse()){
    if(code==='clubs:3'||code==='favorite:club')continue;
    progress(d,j,code);
    progress(d,j,code);
  }
  assert.deepEqual(j.stamps,[]);
  j.progress.push(q.id,'pause/'+q.id);progress(d,j,'accept');
  assert.deepEqual(j.stamps,[]);
  j.progress.splice(j.progress.indexOf('pause/'+q.id),1);
  progress(d,j,'accept');
  if(q.id==='beyond-classroom'){
    for(const id of ['heart','heart','acg'])progress(d,j,'talk:club:'+id);
    assert.deepEqual(j.stamps,[]);progress(d,j,'talk:club:ai');
  }
  assert.deepEqual(j.stamps,[q.reward]);
  const n=j.progress.length;
  progress(d,j,'accept');assert.equal(j.progress.length,n);assert.equal(j.stamps.length,1);
  const old={progress:[q.id],saved:[],stamps:[q.reward]};progress(d,old,'accept');assert.deepEqual(old.progress,[q.id]);
  console.log('PASS reverse, pause, duplicate and legacy completion',q.id);
}
