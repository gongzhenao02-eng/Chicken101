import assert from 'node:assert/strict';
import fs from 'node:fs';
import {Motion} from '../../dku-online/native/motion.mjs';
import {progress} from '../../dku-online/native/tasks.mjs';
import {blank} from '../../dku-online/native/save.mjs';
const path='build/native/app/pack/',d=JSON.parse(fs.readFileSync(path+'campus.json'));
const s=new Motion(d,Object.fromEntries(Object.keys(d.scenes).map(k=>[k,fs.readFileSync(path+k+'.stand')])));
const all=Object.values(d.targets),clubs=all.filter(t=>t.kind==='CLUB'),npcs=all.filter(t=>t.kind==='NPC');
assert.equal(clubs.length,46);assert.equal(npcs.length,55);
let branches=0;
for(const p of npcs){
 if(p.silent){assert(d.cast.clips[p.idle]);continue;}
 assert(p.dialogue.length<=3);
 for(const n of p.dialogue){assert(d.words[n.localeKey]&&d.words[n.fallback]);branches++}
}
for(const t of clubs)assert(t.directory&&t.silent&&!t.live&&t.x===d.targets['point:clubs'].x&&t.profile);
assert(d.groupStudy.length===2);
const j=blank(s);j.progress.push('beyond-classroom');
progress(d,j,'talk:npc:ccte-reception');
for(const id of ['heart','heart','ai'])progress(d,j,'talk:club:'+id);
assert(!j.progress.includes('beyond-classroom/clubs:3')&&!j.stamps.length);
progress(d,j,'talk:club:acg');assert(j.progress.includes('beyond-classroom/clubs:3')&&!j.stamps.length);
let t=d.targets['npc:south-guard'];s.x=t.x-20;s.y=t.y;assert.equal(s.nearest(),t.id);s.x-=.1;assert.notEqual(s.nearest(),t.id);
assert.equal(s.nearest()==='club:heart',false);
console.log('PASS 46 directories / 0 permanent hosts, 55 assigned roles,',branches,'actions, guard range, group study, legacy quest');
