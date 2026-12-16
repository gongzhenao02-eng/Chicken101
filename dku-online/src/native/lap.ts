// The centre line is sampled at uniform distance. Restrict the nearest
// search to a few adjacent samples so jumping across the oval can't count.
export const timeLabel=(ms:number)=>Math.floor(ms/60000)+':'+String(Math.floor(ms/1000)%60).padStart(2,'0')+'.'+String(Math.floor(ms/10)%100).padStart(2,'0');
export function bestTime(j){
  const result=j.progress.find(x=>/^lap31:[0-9]{1,12}$/.test(x));
  return result?Number(result.slice(6)):0;
}
export class Lap {
  active=false; at=0; travelled=0; started=-1; result=0;
  near(s){
    const gate=s.data.startLine;
    if(!gate||s.scene!=='campus')return false;
    const x=(s.x-gate.x)/s.data.meterScale,y=(s.y-gate.y)/s.data.meterScale;
    return Math.abs(x+.017*y)<=5.35&&Math.abs(y-.017*x)<=4;
  }
  sample(s){
    const path=s.data.startLine.path,n=path.length;
    let best=(5.6*s.data.meterScale)**2,delta=null;
    for(let step=-7;step<=7;step++){
      const [x,y]=path[(this.at+n+step)%n];
      const d=(s.x-x)**2+(s.y-y)**2;
      if(d<best){best=d;delta=step;}
    }
    return delta;
  }
  arm(s){
    if(!this.near(s))return false;
    this.at=0;
    const delta=this.sample(s);
    if(delta===null)return false;
    this.at=(delta+s.data.startLine.path.length)%s.data.startLine.path.length;
    this.active=true;this.travelled=0;this.started=-1;this.result=0;
    s.stroll=true;
    return true;
  }
  tick(s,j,ms,online=false){
    if(!this.active)return '';
    const path=s.data.startLine.path;
    const d=online||s.scene!=='campus'||!s.stroll?null:this.sample(s);
    if(d===null||Math.abs(d)>4){this.active=false;return 'trackFailed';}
    if(!d)return '';
    if(this.started<0)this.started=ms;
    this.at=(this.at+d+path.length)%path.length;
    this.travelled+=d;
    if(Math.abs(this.travelled)<path.length)return '';
    this.active=false;
    this.result=Math.max(1,Math.floor(ms-this.started));
    const best=bestTime(j);
    if(!best||this.result<best){
      const i=j.progress.indexOf('lap31:'+best);
      if(i>=0)j.progress[i]='lap31:'+this.result;
      else if(j.progress.length<500)j.progress.push('lap31:'+this.result);
    }
    return 'trackFinish';
  }
  status(s,tr,now){
    if(!this.active)return '';
    if(this.started<0)return tr('trackReady');
    return 'Z   ·   '+Math.floor(100*Math.abs(this.travelled)/s.data.startLine.path.length)+'%   ·   '+timeLabel(Math.floor((now-this.started)/100)*100);
  }
}
