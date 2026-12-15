import type {Journal} from './save.mjs';
export function study(t:any){
  return !!t.resource&&(t.resource.category==='学习与教务'||t.resource.places?.includes('Library'));
}
export function progress(data:any,j:Journal,event:string){
  for(const q of data.tasks){
    if(!j.progress.includes(q.id)||j.stamps.includes(q.reward))continue;
    const step=q.steps.findIndex(([code])=>!j.progress.includes(q.id+'/'+code));
    if(step<0)continue;
    const code=q.steps[step][0];
    const seen=()=>j.progress.filter(k=>k.startsWith('met/')).map(k=>k.slice(4));
    if(code==='clubs:3'&&event.startsWith('talk:club:')){
      const key='met/'+event.slice(5);if(!j.progress.includes(key))j.progress.push(key);
    }
    const held=k=>k==='favorite:club'?seen().some(id=>j.saved.includes(id)):
      k==='favorite:study'&&j.saved.some(id=>study(data.targets[id]));
    if(code===event||held(code)||(code==='clubs:3'&&seen().length>=3)){
      j.progress.push(q.id+'/'+code);
      if(step+1===q.steps.length)j.stamps.push(q.reward);
      else if(held(q.steps[step+1][0]))j.progress.push(q.id+'/'+q.steps[step+1][0]);
    }
  }
}
