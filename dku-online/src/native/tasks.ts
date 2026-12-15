import type {Journal} from './save.mjs';
export function study(t:any){
  return !!t.resource&&(t.resource.category==='学习与教务'||t.resource.places?.includes('Library'));
}
export function progress(data:any,j:Journal,event:string){
  const log=j.progress;
  const once=(k:string)=>{if(!log.includes(k)&&log.length<495)log.push(k);};
  if(event.startsWith('talk:club:')&&data.targets[event.slice(5)]?.kind==='CLUB')once('met/'+event.slice(5));
  if(data.tasks.some(q=>q.steps.some(([k])=>k===event)))once('v17/'+event);
  const clubs=[...new Set(log.filter(k=>k.startsWith('met/')&&data.targets[k.slice(4)]?.kind==='CLUB'))];
  for(const q of data.tasks){
    if(!log.includes(q.id)||log.includes('pause/'+q.id)||j.stamps.includes(q.reward))continue;
    for(const [code] of q.steps){
      const id=q.id+'/'+code;
      if(log.includes(id))continue;
      const ok=log.includes('v17/'+code)||(code==='clubs:3'&&clubs.length>=3)||
        (code==='favorite:club'&&clubs.some(k=>j.saved.includes(k.slice(4))))||
        (code==='favorite:study'&&j.saved.some(k=>study(data.targets[k])));
      if(!ok)break;
      once(id);
    }
    if(q.steps.every(([code])=>log.includes(q.id+'/'+code)))j.stamps.push(q.reward);
  }
}
