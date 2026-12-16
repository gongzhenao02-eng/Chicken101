// 60 Hz, in metres. One network frame replays three of these same steps.
// Only input bits cross the wire. Resolve collisions through Motion's substeps.
export const JUMP=1,DASH=2,HALT=4;
export class Travel {
  vx=0;vz=0;height=0;vertical=0;dash=0;cooldown=0;land=0;buffer=0;floor=0;
  queued=0;config:any;scale:number;origin:any;
  constructor(data){
    this.config=data.travel;this.scale=data.meterScale;this.origin=data.spawn;
  }
  restore(a=[0,0,0,0,0,0,0,0,0]){
    [this.vx,this.vz,this.height,this.vertical,this.dash,this.cooldown,this.land,this.buffer,this.floor]=a;
  }
  request(bit:number){this.queued|=bit;}
  take(){const bits=this.queued;this.queued=0;return bits;}
  stop(){
    this.queued=this.buffer=this.vx=this.vz=this.dash=0;
  }
  reset(){this.stop();this.restore();}
  get moving(){return !!(this.vx||this.vz);}
  platform(x:number,y:number,scene:string){
    if(scene!=='campus')return 0;
    const a=(x-this.origin.x)/this.scale,b=(y-this.origin.y)/this.scale;
    if(a>0||a< -5||b>0||b< -12)return 0;
    let top=0;
    for(const [u,v,w,d,h] of this.config.platforms)if(Math.abs(a-u)<=w/2&&Math.abs(b-v)<=d/2)top=Math.max(top,h);
    return top;
  }
  canStep(x:number,y:number,scene:string){
    return this.platform(x,y,scene)<=this.height+(this.vertical===0?this.config.step:.001);
  }
  step(s,x:number,z:number,run:boolean,bits:number,stroll:boolean,network=false){
    const c=this.config,hz=s.data.motion.hz;
    if(bits&HALT){this.stop();x=z=bits=0;}
    if(this.cooldown>0)this.cooldown--;
    if(this.land>0)this.land--;
    if(bits&JUMP)this.buffer=c.jumpBuffer;
    const grounded=this.vertical===0;
    if(grounded&&this.buffer){
      this.vertical=c.launch;this.land=this.buffer=0;
    }else if(this.buffer)this.buffer--;
    const len=Math.hypot(x,z);
    if((bits&DASH)&&!this.cooldown&&len>0){
      const burst=stroll?c.dashSpeed:s.data.motion.run/this.scale;
      this.dash=c.dashTicks;this.cooldown=c.cooldown;
      this.vx=x*burst/len;this.vz=z*burst/len;
    }
    if(!this.dash){
      // Release a burst at running speed. Switching travel modes cannot
      // carry a board's velocity into the walking controller.
      const cap=s.data.cast.gaits.run,current=Math.hypot(this.vx,this.vz);
      if(stroll&&current>cap){this.vx*=cap/current;this.vz*=cap/current;}
      const pace=run?'run':'walk';
      const speed=(stroll?s.data.cast.gaits[pace]:s.data.motion[pace]/this.scale)/Math.max(1,len);
      const dx=x*speed-this.vx,dz=z*speed-this.vz;
      const rate=!grounded?c.airControl:!len?c.stop:this.vx*x+this.vz*z<0?c.turn:c.accel;
      const weight=stroll?Math.min(1,rate/hz/Math.max(1e-9,Math.hypot(dx,dz))):1;
      this.vx+=dx*weight;this.vz+=dz*weight;
    }
    if(this.vertical!==0){
      this.height+=(this.vertical-.5*c.gravity/hz)/hz;
      this.vertical-=c.gravity/hz;
    }
    const oldX=s.x,oldY=s.y,speed=Math.hypot(this.vx,this.vz);
    const event=speed?s.step(this.vx/speed,this.vz/speed,run||this.dash>0,speed*this.scale,network):'';
    if(event){this.reset();return event;}
    if(this.dash)this.dash--;
    if(Math.abs(s.x-oldX)<1e-9)this.vx=0;
    if(Math.abs(s.y-oldY)<1e-9)this.vz=0;
    if(!this.moving)this.dash=0;
    this.floor=this.platform(s.x,s.y,s.scene);
    if(this.height<=this.floor){
      if(this.vertical< -2.2)this.land=c.landTicks;
      this.height=this.floor;this.vertical=0;
    }else if(!this.vertical)this.vertical=-c.gravity/hz;
    return '';
  }
}

// Additional skeletal layers are sampled on top of the distance-matched gait.
export function overlay(keys,clips,t,c,sample,board=false){
  let pose='',p=0,weight=0;
  if(t.vertical){
    pose='jump';p=Math.max(0,Math.min(1,(1-t.vertical/c.launch)*.5));
    weight=Math.min(1,(p+.04)*8,Math.max(.4,(1-p)*8));
  }else if(t.land){
    pose='land';p=1-t.land/c.landTicks;weight=Math.sin(p*Math.PI);
  }else if(t.dash){
    pose='dash';p=1-t.dash/c.dashTicks;weight=Math.min(1,Math.sin(p*Math.PI)*1.55);
  }
  if(!pose)return;
  for(const [bone,target] of Object.entries(sample(clips[pose],p))){
    if(board&&/^(Thigh|Shin|Ankle|Hips)/.test(bone))continue;
    const prev=keys[bone]||[0,0,0];
    keys[bone]=prev.map((v,i)=>v+(target[i]-v)*weight);
  }
}
