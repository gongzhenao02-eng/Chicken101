import type {Motion} from './motion.mjs';
export const mainKey='dku.native.v2.guest';
export function blank(s:Motion){
  return {version:2,owner:'guest',scene:'campus',x:s.data.spawn.x,y:s.data.spawn.y,last:'',avatar:'01-qinghe',lang:'zh',
    sky:0,zoom:1,view:4,quiet:false,music:false,marker:'',progress:[] as string[],saved:[] as string[],seen:[] as string[],
    plans:[] as string[],stamps:[] as string[]};
}
export type Journal=ReturnType<typeof blank>;
export function valid(s:Motion,v:Journal){
  const schema=blank(s);
  return !!v && Object.keys(v).length===Object.keys(schema).length &&
    Object.entries(schema).every(([k,val])=>typeof v[k]===typeof val) &&
    v.version===2 && v.owner==='guest' && ['zh','en'].includes(v.lang) && Object.hasOwn(s.data.avatars,v.avatar) &&
    Number.isInteger(v.view)&&v.view>=0&&v.view<=4&&Number.isInteger(v.sky)&&v.sky>=0&&v.sky<=3 && v.zoom>=.5 && v.zoom<=4 &&
    Object.hasOwn(s.data.scenes,v.scene) && s.clear(v.x,v.y,v.scene) &&
    (!v.last?v.scene==='campus':Object.hasOwn(s.doors,v.last)&&(v.scene==='campus'||v.scene===s.doors[v.last].scene)) &&
    (!v.marker||v.marker==='track'||Object.hasOwn(s.data.targets,v.marker)||Object.hasOwn(s.data.moments||{},v.marker)) &&
    [v.progress,v.plans,v.seen,v.saved,v.stamps].every(a=>Array.isArray(a)&&a.length<=500&&a.every(i=>typeof i==='string'&&i.length<=512)) &&
    [...v.saved,...v.seen].every(id=>Object.hasOwn(s.data.targets,id));
}
// Resolve old labels before validation, but only relocate a valid save. Bookmarks retain identity.
export function recoverDoors(s,v){
  if(!v||v.version!==2||v.owner!=='guest')return v;
  const names=s.data.doorAliases,alias=id=>typeof id==='string'&&Object.hasOwn(names,id)?names[id]:id;
  const j={...v,last:alias(v.last),marker:alias(v.marker)};
  for(const field of ['saved','seen'])if(Array.isArray(v[field]))j[field]=v[field].map(alias);
  if(!valid(s,j))return j;
  const prior=s.doors[j.last];
  if(prior?.replacement){
    const target=s.doors[prior.replacement];
    j.last=target.id;
    if(j.scene!=='campus'){j.x=target.inside.x;j.y=target.inside.y;}
  }
  if(s.doors[j.marker]?.replacement)j.marker=s.doors[j.marker].replacement;
  return j;
}
export function restore(s:Motion,storage:Storage){
  let blocked=false;
  for(const key of [mainKey,mainKey+'.bak']){
    try{
      const raw=storage.getItem(key);
      if(raw===null)continue;
      if(raw.length>2000000)throw Error('oversize');
      const j=recoverDoors(s,JSON.parse(raw));
      if(j?.version>2)return {j:blank(s),blocked:true};
      if(valid(s,j))return {j,blocked};
      blocked=true;
    } catch { blocked=true; }
  }
  return {j:blank(s),blocked};
}
export function persist(s:Motion,j:Journal,storage:Storage){
  Object.assign(j,{scene:s.scene,x:s.x,y:s.y,last:s.last});
  if(!valid(s,j))throw Error('journal');
  const old=storage.getItem(mainKey);
  if(old!==null){
    if(!valid(s,recoverDoors(s,JSON.parse(old))))throw Error('readonly');
    storage.setItem(mainKey+'.bak',old);
  }
  storage.setItem(mainKey,JSON.stringify(j));
}
