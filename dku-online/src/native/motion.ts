import {Travel} from './travel.mjs';
type Point={x:number,y:number};
type Door={id:string,dx:number,dy:number,trigger:Point,width:number,inside:Point,outside:Point,scene:string};
type Data={anchor:number[],meterScale:number,bounds:number[],spawn:Point,scenes:Record<string,{w:number,h:number,doors:string[]}>,doors:Door[],motion:Record<string,number>,portal:number[],targets:Record<string,Point & {id:string,scene:string,kind:string}>,moments:Record<string,Point & {id:string,scene:string,radius:number}>};
export class Motion {
  sight=null;
  travel:Travel;
  private nearby=new Map<string,any[]>();
  private views:Data['moments'][string][];
  data:Data; grids:Record<string,Uint8Array>; doors:Record<string,Door>;
  stroll=false;running=false;closeup=false;focus='';demo='';gesture='';
  portraitYaw=0;portraitZoom=1;portraitBackdrop=true;
  scene='campus'; x:number; y:number; lock=''; last=''; portal=false; facing=[0,1];
  constructor(data:Data,grids:Record<string,Uint8Array>){
    this.travel=new Travel(data);
    this.data=data;this.grids=grids;this.x=data.spawn.x;this.y=data.spawn.y;
    this.doors=Object.fromEntries(data.doors.map(d=>[d.id,d]));
    this.views=Object.values(data.moments||{});
    for(const t of Object.values(data.targets)){
      if(!t.scene||!['NPC','CAT','POINT','SEAT','CLUB','FACILITY'].includes(t.kind))continue;
      if(!this.nearby.has(t.scene))this.nearby.set(t.scene,[]);
      this.nearby.get(t.scene)!.push(t);
    }
  }
  world(x:number,y:number,scene=this.scene){
    const [u,v,e,s]=this.data.anchor,k=this.data.meterScale;
    return scene==='campus'?[(x-u)/k+e,(y-v)/k+s]:[x/k,y/k];
  }
  clear(x:number,y:number,scene=this.scene){
    const m=this.data.scenes[scene];
    if(!m||!Number.isFinite(x+y)||x<0||y<0||x>m.w-1||y>m.h-1)return false;
    if(scene==='campus'&&(x>this.data.bounds[0]||y>this.data.bounds[1]))return false;
    const i=Math.round(y)*m.w+Math.round(x);
    return !!(this.grids[scene][i>>3]&(1<<(i&7)));
  }
  nearest(){
    let best='',distance=Infinity;
    for(const t of this.nearby.get(this.scene)??[]){
      if(t.silent&&!t.live)continue;
      const dx=(t.live?.x??t.x)-this.x,dy=(t.live?.y??t.y)-this.y;
      const r=dx*dx+dy*dy,limit=t.kind==='CAT'?this.data.motion.cat:this.data.motion.reach;
      if(r<distance&&r<=limit*limit){
        best=t.id;distance=r;
      }
    }
    for(const m of this.views){
      if(m.scene!==this.scene)continue;
      const dx=m.x-this.x,dy=m.y-this.y,r=dx*dx+dy*dy;
      if(r<distance&&r<=m.radius*m.radius){best=m.id;distance=r;}
    }
    return best;
  }
  step(ax:number,ay:number,run=false,rate=0,network=false,assist=false){
    const c=this.data.motion, length=Math.hypot(ax,ay);
    if(!length)return '';
    this.facing=[ax/length,ay/length];
    this.running=run;
    const speed=(rate||(this.stroll?this.data.meterScale*this.data.cast.gaits[run?"run":"walk"]:(run?c.run:c.walk)))/c.hz, n=Math.ceil(speed/c.substep);
    const dx=ax*speed/Math.max(1,length)/n,dy=ay*speed/Math.max(1,length)/n;
    const outside=this.scene==='campus';
    for(let i=0;i<n;i++){
      for(const id of this.data.scenes[this.scene].doors){
        const door=this.doors[id], p=outside?door.trigger:door.inside;
        const u=this.x-p.x,v=this.y-p.y;
        if(id===this.lock){
          if(u*u+v*v>=c.release*c.release)this.lock='';
          else continue;
        }
        if(Math.abs(u)>5||Math.abs(v)>5)continue;
        const side=outside?1:-1;
        const a=(u*door.dx+v*door.dy)*side,b=(dx*door.dx+dy*door.dy)*side;
        if(a<=-c.plane||a+b> -c.plane||b>=0)continue;
        const f=(-c.plane-a)/b;
        const cx=u+dx*f,cy=v+dy*f;
        if(Math.abs(cx*door.dy-cy*door.dx)>door.width/2||!this.clear(p.x+cx,p.y+cy))continue;
        const dest=outside?door.inside:door.outside,to=outside?door.scene:'campus';
        if(!this.clear(dest.x,dest.y,to))continue;
        if(assist)return '';
        this.x=dest.x;this.y=dest.y;this.scene=to;this.lock=id;this.last=id;
        return id;
      }
      if(this.clear(this.x+dx,this.y)&&(!rate||this.travel.canStep(this.x+dx,this.y,this.scene)))this.x+=dx;
      if(this.clear(this.x,this.y+dy)&&(!rate||this.travel.canStep(this.x,this.y+dy,this.scene)))this.y+=dy;
      if(outside&&!network){
        const p=this.data.targets['point:south-gate-space'],[a,b,extra]=this.data.portal;
        const margin=c.radius+(this.portal?extra:0);
        const inside=((this.x-p.x)/(a+margin))**2+((this.y-p.y)/(b+margin))**2<=1;
        const trigger=inside&&!this.portal;
        this.portal=inside;
        if(trigger)return p.id;
      }
    }
    return '';
  }
}
