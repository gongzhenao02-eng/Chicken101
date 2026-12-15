// Gait uses post-collision distance. Translation belongs exclusively to Motion.
export const wrap=(x:number)=>Math.atan2(Math.sin(x),Math.cos(x));
export function sample(clip,p:number){
  const frame=Math.min(1,Math.max(0,p))*clip.frames,i=Math.min(clip.frames-1,Math.floor(frame)),f=frame-i;
  const result={};
  for(const [k,arr] of Object.entries(clip.keys)){
    const a=arr[i],b=arr[i+1];result[k]=a.map((x,n)=>x+(b[n]-x)*f);
  }
  return result;
}
export class Stride{
  phase=0;yaw=0;clock=0;elapsed=0;time=0;requested='';playing='idle';demo='';contacts=0;resting=false;wasMoving=false;
  spec:any;
  constructor(spec:any){this.spec=spec;}
  play(k:string){this.requested=k;this.time=0;}
  tick(dx:number,dz:number,dt:number,wants:boolean,seat:boolean,s,avatar:string,focus:string,quiet:boolean,step=(side)=>{}){
    const distance=Math.hypot(dx,dz),clips=this.spec.clips;
    this.clock+=dt;
    let name='idle';
    if(seat!==this.resting){this.play(seat?'sitDown':'standUp');this.resting=seat;}
    if(distance>1e-6){
      const angle=wrap(Math.atan2(dx,dz)-this.yaw),abs=Math.abs(angle);
      if(abs>.65&&!/^(left|right)/.test(this.requested))this.play((angle>0?'right':'left')+(abs>2.35?'180':abs>1.16?'90':'45'));
      this.yaw+=Math.sign(angle)*Math.min(abs,dt*(abs>2.35?9:15));
      name=s.stroll?(s.running?'run':Math.abs(dx*dz)>1e-6?'diagonal':'walk'):(s.running?'skate':'glide');
      if(s.stroll&&!s.running&&Math.abs(s.grade)>.025)name=Math.abs(s.grade)>.115?'stairs':'slope';
      const a=this.phase;
      this.phase=(a+(s.stroll?distance/(clips[name].stride*(this.spec.people[avatar]?.heightScale??1)):dt/clips[name].seconds))%1;
      if(s.stroll)for(const [side,k] of clips[name].events){
        if((a<k&&this.phase>=k)||(this.phase<a&&(k>a||k<=this.phase))){this.contacts++;step(side);}
      }
      if(!/^(left|right|door)/.test(this.requested))this.requested='';
    }else if(wants&&dt>0){name='blocked';this.requested='';}
    else if(seat)name='seated';
    else if(this.spec.people[focus])name='listen';
    else if(this.wasMoving&&!this.requested)this.play('brake');
    if(this.requested){
      this.time+=dt;
      if(this.time>=clips[this.requested].seconds)this.requested='';
      else if(distance===0||this.requested==='door')name=this.requested;
    }
    if(name==='idle'&&!quiet&&this.clock%14>11.55)name=({'01-qinghe':'strap','03-zhenshu':'page','05-linyue':'glasses'})[avatar]||name;
    if(this.demo&&clips[this.demo])name=this.demo;
    if(this.playing!==name)this.elapsed=0;
    this.elapsed+=dt;
    let p=(this.elapsed/clips[name].seconds)%1;
    if(!this.demo&&['run','walk','diagonal','slope','stairs','skate','glide'].includes(name))p=this.phase;
    if(this.requested===name)p=this.time/clips[name].seconds;
    this.playing=name;this.wasMoving=distance>1e-6;
    return {name,p};
  }
}
