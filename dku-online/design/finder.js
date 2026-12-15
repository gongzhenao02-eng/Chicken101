// Public, precompiled catalog only. Restricted results never enter this index.
export const fold=q=>q.normalize('NFKC').toLowerCase().replace(/[\s\-·_:/’'.,，。？?]+/gu,'');
function near(a,b){
  if(a.length>b.length)return near(b,a);
  if(a.length<5||b.length-a.length>1)return false;
  let i=0;
  while(i<a.length&&a[i]===b[i])i++;
  if(a.length!==b.length)return a.slice(i)===b.slice(i+1);
  return a.slice(i+1)===b.slice(i+1)||(a[i]===b[i+1]&&a[i+1]===b[i]&&a.slice(i+2)===b.slice(i+2));
}
export function find(index,text){
  let q=fold(text);if(!q||q.length>120)return [];
  let room=false;
  if(/^(ab|ib|lib|ccte|cctw)\d{3,5}$/.test(q)&&!['lib1124','lib2008'].includes(q)){
    q=q.replace(/\d+$/,'');room=true;
  }
  const short=/^[a-z]{1,2}$/.test(q),rows=[];
  for(const [id,kind,abbr,names,aliases,use] of index){
    const score=abbr===q?0:names.includes(q)?1:aliases.includes(q)?2:short?9:
      names.some(n=>n.includes(q))?3:aliases.some(n=>n.includes(q))?4:
      use.includes(q)?5:q.length>=5&&q.length<32&&[...names,...aliases].some(n=>near(q,n))?6:9;
    if(score===9)continue;
    const reason=room?'room':['short','name','alias','name','alias','use','fuzzy'][score];
    rows.push({id,kind,score,reason,photo:id==='resource:clubs'&&['摄影社','photographyclub'].includes(q)});
  }
  return rows.sort((a,b)=>a.score-b.score||Number(b.kind==='PLACE')-Number(a.kind==='PLACE')||(a.id<b.id?-1:a.id>b.id?1:0));
}
