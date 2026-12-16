// Camera angles are local presentation state. Pond only sees the resulting
// world-space intent. Positive yaw places the camera east of its target.
const presets=[.532,1.53,.79,.307,.255];
const wrap=(a:number)=>Math.atan2(Math.sin(a),Math.cos(a));
const clamp=(x:number,lo:number,hi:number)=>Math.max(lo,Math.min(x,hi));
export class Orbit {
  yaw=0;goal=0;tilt=0;pitch=0;
  drag(dx:number,dy:number,width:number,height:number,view:number){
    this.goal=wrap(this.goal-Math.PI*dx/Math.max(1,Math.min(width,height*1.65)));
    const base=presets[view];
    this.pitch=clamp(this.pitch-dy*1.25/Math.max(1,height),(view===4?.075:.24)-base,(view===4?1.26:1.53)-base);
  }
  reset(){this.goal=this.pitch=0;}
  advance(dt:number,quiet:boolean){
    const weight=quiet?1:1-Math.exp(-32*dt);
    const d=wrap(this.goal-this.yaw);
    this.yaw=Math.abs(d)<.0002||quiet?this.goal:wrap(this.yaw+d*weight);
    this.tilt=Math.abs(this.pitch-this.tilt)<.0002||quiet?this.pitch:this.tilt+(this.pitch-this.tilt)*weight;
  }
  elevation(view:number){return clamp(presets[view]+this.tilt,view===4?.075:.24,view===4?1.26:1.53);}
  boom(s,wanted:number,angle:number){
    const step=s.data.meterScale*Math.cos(angle);
    const dx=step*Math.sin(this.yaw),dy=step*Math.cos(this.yaw);
    for(let d=.35;d<wanted;d+=.2){
      if(!s.clear(s.x+dx*d,s.y+dy*d))return Math.max(3.48,d-.25);
    }
    return wanted;
  }
  intent(x:number,y:number){
    // Normalise before rotation: even a diagonal must fit the server's [-1,1] axes.
    const k=1/Math.max(1,Math.hypot(x,y)),c=Math.cos(this.yaw),s=Math.sin(this.yaw);
    return [clamp((c*x+s*y)*k,-1,1),clamp((c*y-s*x)*k,-1,1)];
  }
}

export function stick(x:number,y:number,wasRunning=false){
  const r=Math.hypot(x,y);
  if(r<=.14)return {x:0,y:0,run:false};
  const gain=Math.min(1,(r-.14)/.53)/r;
  // Require a deliberate pull inwards to drop out of a sprint.
  return {x:x*gain,y:y*gain,run:r>=(wasRunning ? .90 : 1.05)};
}

export function controls(canvas,field,s,j,enabled,zoom,center){
  const orbit=new Orbit(),pad=document.getElementById('pad')!;
  const compass=document.createElement('button');
  compass.id='compass';compass.type='button';compass.setAttribute('aria-keyshortcuts','Home');
  compass.innerHTML='<span aria-hidden="true">N</span>';
  compass.onclick=()=>{reset();canvas.focus({preventScroll:true});};
  field.append(compass);
  const pointers=new Map<number,{x:number,y:number,started:boolean}>();
  let owner=-1,centerX=0,centerY=0,radius=1,axis=stick(0,0);
  const quiet=matchMedia('(prefers-reduced-motion: reduce)');
  const release=(node,id)=>{if(node.hasPointerCapture(id))node.releasePointerCapture(id);};
  function stopStick(){
    const id=owner;owner=-1;axis=stick(0,0);
    if(id!==-1)release(pad,id);
    pad.style.removeProperty('--knob');pad.classList.remove('running');
  }
  function clear(){
    for(const id of pointers.keys())release(canvas,id);
    pointers.clear();stopStick();canvas.classList.remove('looking');
  }
  function reset(){clear();orbit.reset();center();j.zoom=1;}
  function moveStick(e){
    const x=(e.clientX-centerX)/radius,y=(e.clientY-centerY)/radius;
    const scale=radius*.76/Math.max(1,Math.hypot(x,y));
    axis=stick(x,y,axis.run);
    pad.style.setProperty('--knob','translate('+x*scale+'px,'+y*scale+'px)');
    pad.classList.toggle('running',axis.run);
  }
  pad.onpointerdown=e=>{
    if(!enabled()||owner!==-1||e.button!==0)return;
    const box=pad.getBoundingClientRect();
    centerX=box.left+box.width/2;centerY=box.top+box.height/2;radius=box.width*.44;
    owner=e.pointerId;pad.setPointerCapture(owner);moveStick(e);e.preventDefault();
  };
  pad.onpointermove=e=>{if(e.pointerId===owner)moveStick(e);};
  pad.onpointerup=pad.onpointercancel=pad.onlostpointercapture=e=>{if(e.pointerId===owner)stopStick();};
  canvas.onwheel=e=>{if(enabled()){e.preventDefault();zoom(Math.exp(-e.deltaY*.001),e.clientX,e.clientY);}};
  canvas.onpointerdown=e=>{
    if(!enabled()||e.button!==0||pointers.size>=2)return;
    canvas.focus({preventScroll:true});
    pointers.set(e.pointerId,{x:e.clientX,y:e.clientY,started:false});
    canvas.setPointerCapture(e.pointerId);
  };
  canvas.onpointerup=canvas.onpointercancel=canvas.onlostpointercapture=e=>{
    if(!pointers.delete(e.pointerId))return;
    for(const p of pointers.values())p.started=false;
    if(!pointers.size)canvas.classList.remove('looking');
  };
  canvas.onpointermove=e=>{
    const p=pointers.get(e.pointerId);
    if(!p||!enabled())return;
    const dx=e.clientX-p.x,dy=e.clientY-p.y;
    if(pointers.size===2){
      const other=[...pointers.values()].find(v=>v!==p)!;
      const old=Math.hypot(other.x-p.x,other.y-p.y),now=Math.hypot(other.x-e.clientX,other.y-e.clientY);
      if(old>4&&now>4)zoom(now/old,(other.x+e.clientX)/2,(other.y+e.clientY)/2);
    }else{
      if(!p.started&&dx*dx+dy*dy<(e.pointerType==='touch'?25:9))return;
      p.started=true;canvas.classList.add('looking');
      if(s.closeup)s.portraitYaw+=dx*.012;
      else orbit.drag(dx,dy,canvas.clientWidth,canvas.clientHeight,j.view);
    }
    p.x=e.clientX;p.y=e.clientY;
  };
  let lastLang='',lastYaw=NaN;
  function update(dt,visible){
    if(!visible&&owner!==-1)stopStick();
    if(enabled()&&!s.closeup)orbit.advance(dt,j.quiet||quiet.matches);
    compass.hidden=s.closeup;
    pad.hidden=!visible;
    if(j.lang!==lastLang){
      lastLang=j.lang;
      compass.title=j.lang==='zh'?'拖动画面转向 · 点此朝北复位 (Home)':'Drag to look around · Reset north (Home)';
      compass.setAttribute('aria-label',compass.title);
      pad.setAttribute('aria-label',j.lang==='zh'?'拖动移动，推到底奔跑':'Drag to move, push to the edge to run');
    }
    if(lastYaw!==orbit.yaw){
      lastYaw=orbit.yaw;
      (compass.firstElementChild as HTMLElement).style.transform='rotate('+lastYaw+'rad)';
    }
    return axis;
  }
  return {orbit,update,clear,reset};
}
