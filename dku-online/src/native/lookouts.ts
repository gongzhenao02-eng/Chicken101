// Only optical state lives here. Neither previewing a view nor advancing
// the reel touches a saved position, task, letter, time of day or waypoint.
const clamp=(v,a,b)=>Math.min(b,Math.max(a,v));
const lights=['','neutral','gold','night'];
export function framing(shot,air,pan,elevation,zoom,drift,aspect){
  const aim=[...shot.at],d=shot.eye.map((a,i)=>a-aim[i]);
  let reach=Math.hypot(...d),angle=Math.asin(d[1]/reach);
  const yaw=Math.atan2(d[0],d[2])+pan+drift;
  if(air){
    angle=clamp(.83+elevation,.61,1.27);
    reach=clamp(reach*1.48,79,147);
    aim[1]=3;
  }else angle=clamp(angle+elevation,Math.min(angle,Math.asin((1.08-aim[1])/reach)),.98);
  const fov=clamp((air?48:shot.fov)*clamp(1.37/aspect,1,1.54)/zoom,24,78);
  return {aim,yaw,angle,reach,fov};
}
export function gallery(s,j,ui){
  const shots=s.data.lookouts, art=document.createElement('section');
  art.id='lookouts';art.hidden=true;art.tabIndex=-1;
  document.body.append(art);
  let index=0,air=false,playing=false,clock=0,pan=0,pitch=0,zoom=1,light=0;
  let sheet=false,drag=null,clean=false;
  const itineraries=new Map();
  const reduced=matchMedia('(prefers-reduced-motion: reduce)');
  const lang=(zh,en)=>j.lang==='zh'?zh:en;
  const num=n=>String(n+1).padStart(2,'0');
  const local=pair=>lang(pair[0],pair[1]);
  const active=()=>!art.hidden;
  const create=(p,t,c='',value='')=>{
    const el=document.createElement(t);el.className=c;el.textContent=value;p.append(el);return el;
  };
  function control(p,key,text,fn,look=''){
    const b=create(p,'button',look,text);
    b.type='button';b.dataset.view=key;b.onclick=fn;return b;
  }
  function enter(i=0){
    if(active())return;
    if(!ui.allowed())return;
    ui.pause();itineraries.clear();index=i;air=playing=sheet=clean=false;light=0;art.hidden=false;
    art.setAttribute('aria-label',lang('水岸十六景','Sixteen views'));
    document.body.classList.add('inLookout');
    go(i);
  }
  function leave(walk=false){
    if(!active())return;
    art.hidden=true;art.replaceChildren();document.body.classList.remove('inLookout');
    s.sight=null;drag=null;playing=false;sheet=false;ui.resume(walk?shots[index].to:'');
  }
  function update(dt){
    if(!active())return;
    if(playing&&!sheet){
      clock+=dt;
      if(clock>=10){
        if(index===shots.length-1){playing=false;clock=0;render();}
        else go(index+1);
      }
    }
    const drift=playing&&!j.quiet&&!reduced.matches?Math.sin(clock*.62831853)*(air?.19:.048):0;
    s.sight={...framing(shots[index],air,pan,pitch,zoom,drift,innerWidth/innerHeight),light:lights[light],bed:shots[index].bed};
    if(playing&&!sheet)art.style.setProperty('--played',String(clock/10));
  }
  function reset(){
    clock=pan=pitch=0;zoom=1;drag=null;art.style.setProperty('--played','0');
  }
  function go(i){
    index=(i+shots.length)%shots.length;sheet=false;reset();render();update(0);
  }
  function jump(i){playing=false;clean=false;go(i);}
  function atlas(){
    sheet=!sheet;playing=false;clean=false;render();update(0);
  }
  function aerial(){air=!air;go(index);}
  function play(){
    playing=!playing;
    if(playing&&index===shots.length-1)go(0);
    else {clock=0;render();update(0);}
  }
  function plot(board,path,meters){
    if(!path.length)return;
    const canvas=create(board,'canvas','planLine');
    canvas.width=1700;canvas.height=1120;
    const ctx=canvas.getContext('2d');
    const xy=path.map(([a,b])=>{const [x,z]=s.world(a,b);return [850+2*x,560+2*z];});
    ctx.lineJoin=ctx.lineCap='round';
    for(const [width,ink] of [[14,'#fffaf0'],[8,'#c54e32']]){
      ctx.beginPath();
      for(const [x,y] of xy)ctx.lineTo(x,y);
      ctx.lineWidth=width;ctx.strokeStyle=ink;ctx.stroke();
    }
    const from=create(board,'span','startDot');
    from.style.left=xy[0][0]/17+'%';from.style.top=xy[0][1]/11.2+'%';
    create(board,'span','planLegend',lang('你在这里  ·  预计步行 ','You are here  ·  Walk ')+meters+' m');
  }
  function render(){
    art.replaceChildren();art.classList.toggle('quiet',clean);
    art.classList.toggle('sheet',sheet);art.classList.toggle('playing',playing);
    const shot=shots[index],hero=create(art,'div','shoreTitle');
    create(hero,'b','',lang('水 庭 手 记','DKU ONLINE'));
    create(hero,'span','','WATER COURT    /    16');
    const tools=create(art,'div','shoreTools');
    control(tools,'map',sheet?lang('回到镜头','Close atlas'):lang('十六景图','Atlas'),atlas);
    control(tools,'exit',lang('返回校园','Return'),()=>leave());
    if(!itineraries.has(index))itineraries.set(index,ui.plan(shot.to));
    const trip=itineraries.get(index),meters=trip?Math.ceil(trip.cost/s.data.meterScale):null;
    if(sheet){
      const page=create(art,'div','plate');
      const board=create(page,'div','chart');
      const map=create(board,'img');map.src='pack/atlas.png';map.alt=lang('校园北向图','Campus · north up');
      if(trip)plot(board,trip.points,meters);
      const catalog=create(page,'div','places');
      for(const [i,info] of shots.entries()){
        const name=local(info.title);
        const b=control(board,'pin-'+i,num(i),()=>jump(i),'pin');
        b.style.left=(info.pin[0]*100)+'%';b.style.top=(info.pin[1]*100)+'%';
        b.setAttribute('aria-label',name);
        const button=control(catalog,'point-'+i,'',()=>jump(i));
        for(const button32 of [b,button])button32.setAttribute('aria-current',String(index===i));
        create(button,'b','',num(i));create(button,'span','',name);
        if(j.progress.includes('moment/'+info.to))create(button,'i','','✓');
      }
      catalog.querySelector('[aria-current=true]').scrollIntoView({block:'nearest'});
    }else{
      const view=create(art,'div','shoreText');view.setAttribute('aria-live','polite');
      const over=create(view,'div','shoreKicker');
      create(over,'b','',num(index)+'  /  16');
      create(over,'span','',lang(shot.title[1].toUpperCase(),shot.title[0]));
      if(meters!==null)create(over,'span','meters','·  '+meters+' m');
      create(view,'h2','',local(shot.title));
      create(view,'p','',local(shot.note));
      const row=create(art,'div','shoreRow');
      const left=create(row,'div','shoreMain');
      control(left,'previous','‹',()=>jump(index-1),'small').ariaLabel=lang('上一景','Previous');
      control(left,'next','›',()=>jump(index+1),'small').ariaLabel=lang('下一景','Next');
      control(left,'tour',playing?lang('暂停','Pause'):lang('自动导览','Auto tour'),play,playing?'lit':'');
      control(left,'walk',lang('步行去这里','Walk here'),()=>leave(true),'lit');
      const right=create(row,'div','shoreOpt');
      control(right,'air',air?lang('原景','Original'):lang('鸟瞰','Aerial'),aerial);
      control(right,'light',lang(['随校园','日光','夕照','月夜'],['As set','Day','Dusk','Night'])[light],()=>{
        light=(light+1)%lights.length;render();update(0);
      });
      control(right,'photo',lang('留影','Photo'),ui.photo);
      control(right,'hide',lang('净屏','Hide UI'),()=>{clean=true;render();});
      create(art,'div','shoreTime');
    }
    art.focus({preventScroll:true});
  }
  function key(e){
    if(!active()||e.metaKey||e.ctrlKey||e.altKey)return false;
    if(e.code==='Tab'){
      const nodes=Array.from(art.querySelectorAll('button'));
      const k=nodes.indexOf(document.activeElement);
      if(clean){clean=false;render();}
      else nodes[(k<0?0:k+(e.shiftKey?-1:1)+nodes.length)%nodes.length].focus();
      return true;
    }
    if(e.target?.matches?.('button')&&['Enter','Space'].includes(e.code))return false;
    if(e.repeat)return true;
    if(e.code==='Escape'||e.code==='KeyO'){
      if(sheet)atlas();else if(clean){clean=false;render();}else leave();
    }else if(e.code==='KeyM')atlas();
    else if(!sheet){
      if(e.code==='ArrowRight')jump(index+1);
      if(e.code==='ArrowLeft')jump(index-1);
      if(e.code==='Space')play();
      if(e.code==='KeyT')aerial();
      if(e.code==='Home')go(index);
      if(e.code==='KeyH'){clean=!clean;render();}
      if(e.code==='KeyP'||e.code==='F2')ui.photo();
    }
    return true;
  }
  art.onpointerdown=e=>{
    if(sheet||e.target.closest('button')||!e.isPrimary)return;
    if(clean){clean=false;render();return;}
    if(playing){playing=false;render();}
    drag=[e.pointerId,e.clientX,e.clientY,pan,pitch];art.setPointerCapture(e.pointerId);
  };
  art.onpointermove=e=>{
    if(!drag||drag[0]!==e.pointerId)return;
    pan=clamp(drag[3]-(e.clientX-drag[1])/innerWidth*(air?5.2:.65),air?-Math.PI:-.29,air?Math.PI:.29);
    pitch=drag[4]+(e.clientY-drag[2])/innerHeight*(air?1:.52);update(0);
  };
  art.onpointerup=art.onlostpointercapture=art.onpointercancel=()=>drag=null;
  art.onwheel=e=>{
    if(sheet)return;
    e.preventDefault();zoom=clamp(zoom*Math.exp(-e.deltaY*.001),.78,1.6);update(0);
  };
  return {active,enter,leave,key,update,render};
}
