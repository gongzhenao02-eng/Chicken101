// A ray through the existing campus footprints. An inner courtyard is an opening,
// even on a roof. Points are converted exactly once from east/north to east/south.
export function address(data,o,v){
  let limit=v.y<-.00001?(0.14-o.y)/v.y:Infinity;
  const floor=limit;
  let place='';
  for(const p of data.plans){
    const [cx,cz,k]=p.transform, x=(o.x-cx)/k, y=(cz-o.z)/k, u=v.x/k, w=-v.z/k;
    const roof=(p.height-o.y)/v.y;
    const rx=x+u*roof,ry=y+w*roof;
    let inside=false;
    for(const loop of p.rings){
      let [a,b]=loop.at(-1);
      for(const [c,d] of loop){
        const dx=c-a,dy=d-b,den=u*dy-w*dx;
        if(Math.abs(den)>1e-9){
          const t=((a-x)*dy-(b-y)*dx)/den, edge=((a-x)*w-(b-y)*u)/den;
          const h=o.y+t*v.y;
          if(t>.01&&t<limit&&edge>=0&&edge<=1&&h>=0&&h<=p.height){place=p.place;limit=t;}
        }
        if((b>ry)!==(d>ry)&&rx<a+(ry-b)*dx/dy)inside=!inside;
        a=c;b=d;
      }
    }
    if(inside&&roof>.01&&roof<limit){limit=roof;place=p.place;}
  }
  if(place)return {place};
  if(!(floor>0&&floor<1600))return null;
  const x=o.x+floor*v.x,z=o.z+floor*v.z;
  const row=data.banks[Math.round(z)]||[],jet=x>=364&&x<=380&&z>=-4.2&&z<=3.5;
  if(jet||row.filter(a=>x>=a-.5).length%2)return {water:true,x,z,jet};
  const [u,b,e,q]=data.anchor;
  return {kind:'LANDMARK',scene:'campus',x:u+(x-e)*data.meterScale,y:b+(z-q)*data.meterScale};
}

// Advance one 60 Hz simulation tick, testing the same substeps and thresholds
// as manual input. The route never writes a position or invokes an entrance.
export class Passage {
  route=null; cursor=0; stalled=0;changed=null;
  s;
  constructor(s){this.s=s;}
  start(route){
    this.cancel();
    if(!route?.points.length||this.s.scene!=='campus'||this.s.travel.vertical)return false;
    this.s.travel.stop();this.route=route;this.cursor=0;this.stalled=0;this.changed?.(true);return true;
  }
  cancel(){
    if(this.route){this.s.travel.stop();this.changed?.(false);}
    this.route=null;
  }
  tick(){
    if(!this.route)return '';
    const s=this.s,hz=s.data.motion.hz,k=s.data.meterScale;
    while(this.cursor<this.route.points.length){
      const [x,y]=this.route.points[this.cursor],u=x-s.x,v=y-s.y,n=Math.hypot(u,v);
      if(n<.018){this.cursor++;continue;}
      const speed=Math.min(3.65*k,n*hz),a=u/n,b=v/n;
      const ox=s.x,oy=s.y;
      s.travel.vx=a*speed/k;s.travel.vz=b*speed/k;
      s.step(a,b,false,speed,true,true);
      s.travel.height=s.travel.floor=s.travel.platform(s.x,s.y,s.scene);
      if(s.travel.cooldown>0)s.travel.cooldown--;
      if(s.travel.land>0)s.travel.land--;
      this.stalled=Math.hypot(s.x-ox,s.y-oy)<.0001?this.stalled+1:0;
      if(this.stalled<5)return '';
      this.cancel();return 'blocked';
    }
    this.cancel();return 'arrived';
  }
}

export function compass(s,j,open,pilot){
  const tray=document.createElement('div'),map=document.createElement('button'),toggle=document.createElement('button'),stop=document.createElement('button');
  tray.id='shoreDial';tray.hidden=true;
  const image=new Image(),paper=document.createElement('canvas');
  image.src='pack/atlas.png';paper.width=paper.height=256;
  const ctx=paper.getContext('2d');
  map.append(paper);map.onclick=open;stop.onclick=()=>pilot.cancel();stop.hidden=true;
  pilot.changed=active=>{stop.hidden=!active;};
  tray.append(map,toggle,stop);document.body.append(tray);
  let prev=-Infinity,language='',lastRoute,lastCursor=-1,px=NaN,pz=NaN,heading=NaN;
  toggle.onclick=()=>{map.hidden=!map.hidden;prev=-Infinity;language='';};
  return (visible,route,active,yaw,now,cursor=0)=>{
    if(tray.hidden===visible)tray.hidden=!visible;
    if(stop.hidden===active)stop.hidden=!active;
    if(!visible||now-prev<90)return;
    prev=now;
    const locale=window.CampusLocale;
    if(language!==locale.state.lang){
      language=locale.state.lang;
      const text=locale.text;
      stop.textContent=text('Stop walk');
      toggle.textContent=map.hidden?text('Mini map'):'−';
      toggle.ariaLabel=map.hidden?toggle.textContent:text('Fold map');
      map.ariaLabel=text('Open campus map');
    }
    if(map.hidden||!image.naturalWidth)return;
    const [x,z]=s.world(s.x,s.y);
    if(x===px&&z===pz&&yaw===heading&&lastRoute===route&&lastCursor===cursor)return;
    px=x;pz=z;heading=yaw;lastRoute=route;lastCursor=cursor;
    ctx.fillStyle='#0f4146';ctx.fillRect(0,0,256,256);
    ctx.drawImage(image,-722-2*x,-432-2*z);
    if(route?.length){
      ctx.lineCap=ctx.lineJoin='round';ctx.beginPath();ctx.moveTo(128,128);
      for(let i=cursor;i<route.length;i++){
        const [a,b]=route[i];
        const [m,n]=s.world(a,b);
        ctx.lineTo(128+2*(m-x),128+2*(n-z));
      }
      ctx.strokeStyle='#fff2cd';ctx.lineWidth=10;ctx.stroke();
      ctx.strokeStyle='#bc502f';ctx.lineWidth=6;ctx.stroke();
    }
    ctx.save();ctx.translate(128,128);ctx.rotate(-yaw);
    ctx.beginPath();ctx.moveTo(0,-22);ctx.lineTo(14,15);ctx.lineTo(0,10);ctx.lineTo(-14,15);ctx.closePath();
    ctx.strokeStyle='white';ctx.lineWidth=6;ctx.stroke();ctx.fillStyle='#103e53';ctx.fill();ctx.restore();
    ctx.font='bold 20px sans-serif';ctx.fillStyle='#0c414a';ctx.fillText('N',120,29);
  };
}
