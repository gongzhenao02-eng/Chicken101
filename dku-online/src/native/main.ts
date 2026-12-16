import {prints} from './prints.mjs';
import {Passage,compass} from './passage.mjs';
import {gallery} from './lookouts.mjs';
import {atelier,postcard} from './atelier.mjs';
import {travelDeck} from './deck.mjs';
import {JUMP,DASH} from './travel.mjs';
import {controls} from './orbit.mjs';
import {climate} from './climate.mjs';
import {pond} from './pond.mjs';
import {router} from './route.mjs';
import {Lap,bestTime,timeLabel} from './lap.mjs';
import {find,fold} from './design/finder.js';
import {identity,notebook} from './identity.mjs';
import {progress} from './tasks.mjs';
import {Motion} from './motion.mjs';
import {recoverDoors,blank,restore,persist,valid} from './save.mjs';
const L=window.CampusLocale;
const canvas=document.querySelector<HTMLCanvasElement>('#world')!;
const dialog=document.querySelector<HTMLDialogElement>('dialog[aria-labelledby=heading]')!,body=document.querySelector('article')!,head=document.querySelector('#head')!;
const output=document.querySelector('output')!;
const sceneMeta=document.querySelector<HTMLElement>('#sceneMeta')!,sceneKicker=document.querySelector('#sceneKicker')!,sceneTitle=document.querySelector('#sceneTitle')!,sceneNote=document.querySelector('#sceneNote')!;
const contextMission=document.querySelector<HTMLButtonElement>('#contextMission')!,missionLabel=document.querySelector('#missionLabel')!,missionValue=document.querySelector('#missionValue')!;
const read=async (p:string)=>{const r=await fetch('pack/'+p);if(!r.ok)throw Error(p);return r;};
function digest(bytes:ArrayBuffer){
  return crypto.subtle.digest('SHA-256',bytes).then(h=>Array.from(new Uint8Array(h),b=>b.toString(16).padStart(2,'0')).join(''));
}
async function start(){
  await L.ready;
  head.textContent=L.t('ui.state.loading');
  document.title=L.t('ui.title');
  const data=await (await read('campus.json')).json();
  if(data.schemaVersion!==2)throw Error('schemaVersion');
  for(const [id] of data.footways){
    for(const field of ['title','body']){
      const key='target.'+id+'.'+field;
      window.CampusWords[key]=data.words[key];
    }
  }
  const lite=new URLSearchParams(location.search).get('album')==='1';
  const grids=Object.fromEntries(await Promise.all(Object.entries(data.scenes).map(async ([id,info])=>{
    const bytes=await (await read(id+'.stand')).arrayBuffer();
    if(bytes.byteLength!==Math.ceil(info.w*info.h/8)||crypto.subtle&&await digest(bytes)!==info.sha256)throw Error(id);
    return [id,new Uint8Array(bytes)];
  })));
  const s=new Motion(data,grids);
  s.stroll=true;
  let recovered;
  try{recovered=restore(s,localStorage);}catch{recovered={j:blank(s),blocked:true};}
  const {j}=recovered;
  j.lang=L.state.lang;
  let lap:Lap;
  function apply(){
    lap=new Lap();
    s.travel.reset();
    Object.assign(s,{x:j.x,y:j.y,scene:j.scene,lock:j.last,last:j.last});
    s.travel.height=s.travel.floor=s.travel.platform(s.x,s.y,s.scene);
  }
  apply();
  const tr=(k:string)=>L.t((Object.hasOwn(data.copy,k)?'ui.copy.':'ui.action.')+k);
  const local=(value:[string,string])=>value[j.lang==='zh'?0:1];
  const title=(id:string)=>id==='track'?tr('track'):data.moments?.[id]?local(data.moments[id].title):L.t('target.'+id+'.title');
  const snapshot=new Map<string,any>();
  function capture(){
    if(!dialog.open||page==='mine')return;
    const fields=Array.from(body.querySelectorAll('input'));
    const key=Array.from(body.querySelectorAll('[data-semantic]')).find(el=>el.getBoundingClientRect().bottom>dialog.getBoundingClientRect().top+65)?.dataset.semantic;
    snapshot.set(page,{key,fields:fields.map(input=>({input,value:input.value,selection:[input.selectionStart,input.selectionEnd]}))});
  }
  function recover(){
    const saved=snapshot.get(page);if(!saved)return;
    const fields=Array.from(body.querySelectorAll('input'));
    for(const [i,field] of saved.fields.entries()){
      const input=fields[i];if(!input||field.input.type!==input.type)continue;
      if(input.type==='file'){input.replaceWith(field.input);continue;}
      input.value=field.value;
      input.dispatchEvent(new Event('input'));
      if(field.selection[0]!==null)input.setSelectionRange(...field.selection);
    }
    const node=Array.from(body.querySelectorAll('[data-semantic]')).find(el=>el.dataset.semantic===saved.key);
    if(node)node.scrollIntoView({block:'nearest'});
  }
  const targets=Object.values(data.targets);
  let camera,near='',sitting=false,hidden=false,loading=true,paused=false,moving=false,ready=false,warning='',page='',timer=0;
  const keys=new Set<string>(),stack:string[]=[];
  const pilot=new Passage(s);
  let steering;
  function clear(){pilot.cancel();keys.clear();s.travel.stop();moving=false;steering?.clear();}
  function toast(str:string){output.textContent=str;clearTimeout(timer);timer=window.setTimeout(()=>output.textContent='',2800);}
  function activate(id){
    link.leave();snapshot.clear();stack.length=0;source=null;changed=null;tag='';near='';sitting=false;s.portal=false;
    recovered=restore(s,notebook(id));Object.assign(j,recovered.j,{lang:L.state.lang});apply();
    warning=recovered.blocked?'error':'';
  }
  const account=identity({body,s,j,save,activate,show,stop,toast,title,warning:()=>recovered.blocked});
  const link=pond(s,j,{button,line,show,stop,toast,body,title,arrive:()=>{progress(data,j,'enter:'+s.scene);save();sound();}});
  function save(){
    if(recovered.blocked)return;
    try{persist(s,j,account.storage());}catch{warning='error';recovered.blocked=true;}
  }
  function stop(){account.hide();s.focus='';snapshot.delete("import");stack.length=0;dialog.close();hosts();clear();canvas.focus();save();}
  function back(){capture();stack.pop();if(stack.length)show(stack.pop()!);else stop();}
  const studio=atelier(s,j,L,stop,()=>camera?.cast?.stride,toast,account.id);
  const album=prints(data.lookouts,j,{
    language:()=>L.toggle(),detail:id=>{scenes.leave();show(id);},
    canEnter:()=>!loading&&!paused&&camera&&s.scene==='campus',
    enter:i=>scenes.enter(i)
  });
  const scenes=gallery(s,j,{
    album:album.open,
    allowed(){
      if(!camera||paused||loading||s.scene!=='campus'||lap.active||link.active()||s.closeup||studio.active()){
        const msg=tr(!camera||paused||loading?'shoreWait':'shoreBusy');
        if(dialog.open){line(msg);body.lastElementChild.scrollIntoView({block:'nearest'});}else toast(msg);
        return false;
      }
      return true;
    },
    plan(id){return navigation.plan(s,id);},
    pause(){stop();sound();},
    resume(id){clear();if(id)mark(id);else canvas.focus();},
    pick,card(id){scenes.leave();show(id);},walk(id){scenes.leave();walk(id);},
    lang:()=>L.toggle(),
    photo(hd=false){
      camera.draw(0,false);
      const sheet=hd?camera.print():canvas;
      sheet.toBlob(blob=>{
        if(!blob)return;
        const a=document.createElement('a');a.href=URL.createObjectURL(blob);
        a.download='DKU-Water-Court-'+sheet.width+'x'+sheet.height+'-'+Date.now()+'.png';a.click();setTimeout(()=>URL.revokeObjectURL(a.href),3000);
      });
    }
  });
  const hud=journalOverlay(canvas,(message:string)=>action(data.actions[Number(message.split(' ')[1])-1].key),clear);
  const music=new Audio();music.loop=true;music.volume=.22;
  const season=climate(s,j,music,dialog,{body,button,show,toast,sound});
  // Keep the avatar and travel toggle in the existing HUD's focus order.
  const field=document.getElementById('fieldbook')!,badge=field.querySelector<HTMLImageElement>('[data-action=me] img')!;
  const pace=document.createElement('button');
  pace.id='pace';pace.type='button';pace.setAttribute('aria-keyshortcuts','F');
  field.append(pace);
  let shownBadge='',shownPace='';
  function switchPace(){
    s.travel.stop();s.stroll=!s.stroll;canvas.focus({preventScroll:true});
    toast(L.t(s.stroll?'ui.copy.modeWalk':'ui.copy.modeFast'));
  }
  pace.onclick=switchPace;
  let overview=0;
  function toggleLens(){
    if(s.closeup||dialog.open)return;
    if(j.view===4)j.view=overview;
    else{overview=j.view;j.view=4;}
    j.zoom=1;steering.orbit.tilt=steering.orbit.pitch=0;
    camera?.center();canvas.focus({preventScroll:true});save();
  }
  const deck=travelDeck(s,j,toggleLens);
  function insignia(){
    if(shownBadge!==j.avatar){
      shownBadge=j.avatar;badge.src='pack/'+j.avatar+'.png';
    }
    const key=j.lang+Number(s.stroll);
    if(shownPace!==key){
      shownPace=key;
      pace.textContent=j.lang==='zh'?(s.stroll?'步行':'滑板'):(s.stroll?'Walk':'Board');
      pace.title=tr(s.stroll?'commute':'stroll')+' · F';
      pace.setAttribute('aria-label',pace.title);
      pace.setAttribute('aria-pressed',String(!s.stroll));
    }
  }
  const returns=new Map();
  function sound(){
    if(!j.music){music.pause();return;}
    const src='pack/'+data.audio[s.prefs?.track==='auto'?Number(s.scene!=='campus'):Number(s.prefs?.track==='dream')];
    if(music.getAttribute('src')!==src)music.src=src;
    music.play().catch(()=>{j.music=false;});
  }
  function button(label:string,fn:()=>void,row=false){
    const b=document.createElement('button');b.type='button';b.textContent=label;b.onclick=fn;
    if(row)b.className='row';body.append(b);return b;
  }
  function line(value:string){const p=document.createElement('p');p.textContent=value;body.append(p);}
  function feature(label:string,note:string,fn:()=>void,tone:string){
    const b=button(label,fn);b.className='arrival-card '+tone;
    const small=document.createElement('small');small.textContent=note;b.append(small);return b;
  }
  function card(kind:string,label:string,note=''){
    const section=document.createElement('section');section.className='campus-card '+kind;
    const h=document.createElement('h2');h.textContent=label;section.append(h);
    if(note){const p=document.createElement('p');p.textContent=note;section.append(p);}
    body.append(section);return section;
  }
  function cardButton(parent:HTMLElement,label:string,fn:()=>void,primary=false){
    const b=button(label,fn);b.className=primary?'card-action primary':'card-action';parent.append(b);return b;
  }
  function taskDone(task){return task.steps.filter(([key])=>j.progress.includes(task.id+'/'+key)).length;}
  function currentTask(){return data.tasks.find(q=>j.progress.includes(q.id)&&!j.stamps.includes(q.reward))||data.tasks.find(q=>!j.stamps.includes(q.reward));}
  function menu(...ids:string[]){for(const k of ids)button(tr(k),()=>action(k));}
  function external(url:string){if(/^https:\/\//.test(url))window.open(url,'_blank','noopener,noreferrer');}
  function openLink(id:string){
    save();
    const journal=feed&&({channels:'channels',profile:'profile',world:'map'})[id];
    window.open(journal?'/#'+journal:'../'+data.links[id],'_blank','noopener,noreferrer');
  }
  const navigation=router(data),F=k=>L.t('find.'+k);
  const ribbon=document.createElement('div');ribbon.setAttribute('role','navigation');ribbon.id='wayfinder';ribbon.hidden=true;document.body.append(ribbon);
  let trip=null,tag='',origin=[0,0],recheck=0,collapsed=false,source=null,changed=null;
  const dial=compass(s,j,()=>show('map'),pilot);
  function walk(id){
    if(!camera||s.scene!=='campus'||link.active()||lap.active||s.closeup||paused||studio.active()||s.travel.vertical)return toast(tr('shoreBusy'));
    const plan=navigation.plan(s,id);
    if(!plan?.points.length)return toast(F('none'));
    if(typeof id==='string')mark(id);else stop();
    pilot.start(plan);
    sitting=false;
  }
  function pick(x,y,double=false){
    if(!camera||paused||s.scene!=='campus'||s.closeup||studio.active()||dialog.open||lap.active||link.active())return;
    const hit=camera.pick(x,y);
    if(!hit)return;
    if(hit.place){
      if(scenes.active())scenes.leave();
      show(hit.place);return;
    }
    if(hit.water){
      if(!j.quiet&&!matchMedia('(prefers-reduced-motion: reduce)').matches)camera.water(hit.x,hit.z,hit.jet);
      return;
    }
    if(double&&!scenes.active()&&s.clear(hit.x,hit.y))walk(hit);
  }
  let pointer=null,lastTap=null;
  canvas.addEventListener('pointerdown',e=>{
    pointer=e.isPrimary&&e.button===0?[e.clientX,e.clientY,e.pointerId]:null;
  });
  canvas.addEventListener('pointermove',e=>{
    if(pointer&&Math.hypot(e.clientX-pointer[0],e.clientY-pointer[1])>6){pointer=null;lastTap=null;}
  });
  canvas.addEventListener('pointercancel',()=>{pointer=null;lastTap=null;});
  canvas.addEventListener('pointerup',e=>{
    if(!pointer||pointer[2]!==e.pointerId)return;
    const now=performance.now();
    const twice=lastTap&&now-lastTap[2]<390&&Math.hypot(e.clientX-lastTap[0],e.clientY-lastTap[1])<18;
    lastTap=twice?null:[e.clientX,e.clientY,now];pointer=null;
    pick(e.clientX,e.clientY,twice);
  });
  function mark(id:string,event=null){
    source=event;changed=null;
    if(id===data.doors[14].id)progress(data,j,'mark:place:library');
    j.marker=id;progress(data,j,'mark:'+id);tag='';stop();
  }
  function updateTrip(){
    const now=performance.now(),k=account.id()+'|'+s.scene+'|'+j.marker+'|'+s.last;
    if(tag!==k||j.marker&&now>recheck&&Math.hypot(origin[0]-s.x,origin[1]-s.y)>7){
      recheck=now+400;tag=k;origin=[s.x,s.y];
      trip=j.marker?navigation.plan(s,j.marker):null;
      s.path=trip?.points||[];
    }
    return trip;
  }
  function destination(){
    const t=updateTrip(),p=t?.points.at(-1);
    return p?{x:p[0],y:p[1]}:null;
  }
  function guide(){
    ribbon.hidden=hidden||dialog.open||!j.marker;
    if(ribbon.hidden)return;
    let text=F('none');
    if(trip){
      const next=trip.points.find(p=>Math.hypot(p[0]-s.x,p[1]-s.y)>7);
      const dx=next?next[0]-s.x:0,dy=next?next[1]-s.y:0;
      const dir=Math.abs(dx)>Math.abs(dy)?dx>0?'east':'west':dy>0?'south':'north';
      const dest=trip.via?title(trip.via):title(j.marker);
      text=(trip.inside?F('inside'):next?F(dir)+'  ·  '+Math.ceil(trip.cost/data.meterScale)+' m':F('arrive'))+'  /  '+dest;
    }
    const signature=[j.lang,text,collapsed,changed?.revision,source?.id,j.marker].join('|');
    if(ribbon.dataset.key===signature)return;
    ribbon.dataset.key=signature;ribbon.replaceChildren();
    function item(label,fn){const b=document.createElement('button');b.textContent=label;b.onclick=fn;ribbon.append(b);}
    item(collapsed?'⌖ '+title(j.marker):F('route')+'   '+text,()=>{collapsed=!collapsed;});
    if(!collapsed){
      item(tr('map'),()=>show('map'));
      if(source)item(F('back'),()=>show('events'));
      if(changed)item(F('switch'),()=>mark(changed.gate_id||changed.place_id,changed));
      item(tr('remove'),()=>mark(''));
    }
  }
  let metaKey='';
  function context(){
    sceneMeta.hidden=hidden||dialog.open;
    if(sceneMeta.hidden)return;
    const task=currentTask(),done=task?taskDone(task):0;
    const route=updateTrip(),meters=route?Math.ceil(route.cost/data.meterScale):0;
    const modes={neutral:['花庭日光','Garden daylight'],mist:['雾色清晨','Misty morning'],gold:['金色傍晚','Golden hour'],night:['星灯夜游','Lantern night'],noon:['晴朗正午','Bright noon']};
    const mode=(modes[s.prefs.mode]||modes.neutral)[j.lang==='zh'?0:1];
    const place=near?title(near):s.scene==='campus'?(j.lang==='zh'?'花庭中轴':'Garden axis'):(data.targets[s.last]?title(s.last):tr('indoor'));
    const next=task?.steps.find(([key])=>!j.progress.includes(task.id+'/'+key));
    const note=route?(j.lang==='zh'?'前往 ':'To ')+title(j.marker)+' · '+meters+' m':near?s.prefs.bind+' · '+title(near):next?.[j.lang==='zh'?1:2]||tr('done');
    const signature=[j.lang,s.prefs.mode,place,note,task?.id,done,feed?1:0].join('|');
    if(signature===metaKey)return;
    metaKey=signature;
    sceneKicker.textContent=(feed?(j.lang==='zh'?'校园在线':'CAMPUS LIVE'):(j.lang==='zh'?'离线探索':'SOLO EXPLORATION'))+'  ·  '+mode;
    sceneTitle.textContent=place;sceneNote.textContent=note;
    missionLabel.textContent=task?task[j.lang]:(j.lang==='zh'?'探索完成':'Journey complete');
    missionValue.textContent=task?done+' / '+task.steps.length:'✓';
    contextMission.title=j.lang==='zh'?'打开任务手记':'Open missions';
    contextMission.style.setProperty('--mission-progress',task?100*done/task.steps.length+'%':'100%');
  }
  function map(){
    updateTrip();
    const summary=card('map-card',s.scene==='campus'?(j.lang==='zh'?'校园地图':'Campus map'):tr('indoor'),j.marker?(j.lang==='zh'?'当前目的地：':'Destination: ')+title(j.marker)+(trip?' · '+Math.ceil(trip.cost/data.meterScale)+' m':''):(j.lang==='zh'?'选择地点后会生成步行路线':'Choose a place to create a walking route'));
    if(j.marker)cardButton(summary,tr('remove'),()=>mark(''));
    const m=document.createElement('canvas'),info=data.scenes[s.scene];
    m.width=info.w;m.height=info.h;
    const ctx=m.getContext('2d')!,img=ctx.createImageData(m.width,m.height);
    for(let i=0;i<m.width*m.height;i++)img.data.set((grids[s.scene][i>>3]&(1<<(i&7)))?[217,235,221,255]:[42,94,95,255],i*4);
    ctx.putImageData(img,0,0);
    function dot(p,color,r){ctx.fillStyle=color;ctx.beginPath();ctx.arc(p.x,p.y,r,0,2*Math.PI);ctx.fill();}
    const a=Math.max(1,m.width/450);
    for(const id of info.doors)dot(s.doors[id][s.scene==='campus'?'outside':'inside'],'#ffb43c',2*a);
    if(s.scene==='campus'){
      const views=Object.values<any>(data.moments);
      for(const v of views){dot(v,'#123b40',5.3*a);dot(v,collected(v.id)?'#66dbb6':'#fff4af',4*a);}
      m.style.cursor='pointer';
      m.onclick=e=>{
        const r=m.getBoundingClientRect();
        let best=16,hit='';
        for(const v of views){
          const distance=Math.hypot(e.clientX-r.left-v.x*r.width/m.width,e.clientY-r.top-v.y*r.height/m.height);
          if(distance<best){best=distance;hit=v.id;}
        }
        if(hit)show(hit);
      };
    }
    if(s.path.length){
      ctx.beginPath();ctx.strokeStyle='#0e5867';ctx.lineWidth=2.2*a;ctx.lineJoin='round';
      for(const [x,y] of s.path)ctx.lineTo(x,y);
      ctx.stroke();ctx.strokeStyle='#ffc85e';ctx.lineWidth=1.15*a;ctx.stroke();
    }
    if(destination())dot(destination(),'#b1403d',5*a);
    dot(s,'#04215f',4*a);body.append(m);
    const legend=document.createElement('div');legend.className='map-legend';
    for(const [color,label] of [['navy',j.lang==='zh'?'你的位置':'You'],['gold',j.lang==='zh'?'入口':'Entrance'],['coral',j.lang==='zh'?'目的地':'Destination'],['sage',j.lang==='zh'?'校园景点':'Campus view']]){const span=document.createElement('span');span.className=color;span.textContent=label;legend.append(span);}
    body.append(legend);
    if(s.scene==='campus')for(const gate of data.perimeter)if(gate.mapPoint)line(L.t(gate.label));
    if(j.marker)line(F(trip?'route':'none')+' · '+F('unknown')+(trip?.via?' · '+F('via')+' '+title(trip.via):''));
    if(j.marker)button(tr('remove'),()=>mark(''));
  }
  function list(filter:(t:any)=>boolean,includeHistory=false){
    const input=document.createElement('input');input.placeholder=tr('search');input.ariaLabel=input.placeholder;input.maxLength=120;body.append(input);
    input.className='finder';input.autocomplete='off';
    const key='dku.find9.'+account.id();
    let history=[];
    try{history=JSON.parse(localStorage.getItem(key)||'[]').filter(v=>typeof v==='string').slice(0,6);}catch{}
    const global=['map','boot','resources'].includes(page);
    if(global)input.placeholder+='   ·   AB1087 / IB1046';
    function update(more=false){
      while(input.nextSibling)input.nextSibling.remove();
      const q=input.value.trim();
      if(!q&&global&&history.length){
        for(const old of history)button('↺ '+old,()=>{input.value=old;update();});
        button(F('clear'),()=>{history=[];try{localStorage.removeItem(key);}catch{}update();});
      }
      if(!q&&page==='boot')return;
      if(!q){
        for(const t of targets)if((includeHistory||!t.retired&&t.duty!=='ambient')&&filter(t))
          button(title(t.id),()=>show(t.id),true).dataset.semantic=t.id;
        return;
      }
      const code=global&&q.toUpperCase().match(/^([A-Z]{2,4})[ -]*([0-9]{3,4})$/);
      const room=code&&data.roomCodes[code[1]];
      if(room){
        const hint=card('map-card',code[1]+code[2]+'   ·   '+title(room),tr('roomNote'));
        const study='study:lib-'+code[2];
        if(room==='place:library'&&data.targets[study])cardButton(hint,title(study),()=>show(study),true).dataset.semantic=study;
        cardButton(hint,tr('walkHere'),()=>mark(room),true).dataset.semantic='room';
        const guide=room==='place:library'?'resource:floor-plan':'resource:official-campus-map';
        cardButton(hint,title(guide),()=>show(guide)).dataset.semantic=guide;
        cardButton(hint,title(room),()=>show(room)).dataset.semantic=room;
        return;
      }
      const results=find([...data.finder,...data.footways],q).filter(r=>global||r.id!=='events'&&filter(data.targets[r.id]));
      if(global&&feed)for(const e of feed.events){
        if(fold(e.title+' '+e.organizer).includes(fold(q)))results.unshift({id:'events',event:e,reason:'event'});
      }
      if(!results.length){line(tr('empty'));return;}
      if(!feed)line(F('offline'));
      for(const row of results.slice(0,more?undefined:2)){
        const {id,reason,event}=row,t=data.targets[id];
        const label=event?event.title+' · '+event.organizer:id==='events'?L.t('talk.today'):title(id);
        const status=event?L.t('talk.online'):id==='events'?tr('events'):t.kind==='GATE'?F('door'):t.directory?tr('clubs'):F('catalog');
        const b=button(label,()=>{
          try{localStorage.setItem(key,JSON.stringify([q,...history.filter(a=>a!==q)].slice(0,6)));}catch{}
          if(id==='events'){show(event?'events':'daily');refreshEvents();}else show(id);
        },true);
        b.dataset.semantic=id;
        const note=document.createElement('small');note.textContent=F(row.photo?'photo':reason)+'   ·   '+status;b.append(note);
        if(reason==='fuzzy')b.title=F('fuzzy')+' '+label;
      }
      if(!more&&results.length>2)button(F('all')+'  '+(results.length-2),()=>update(true));
    }
    input.oninput=()=>update();update();
  }
  let feed=null,feedTime=0,waiting=false;
  function hosts(){
    const wanted=new Map();
    if(feed)for(const h of feed.hosts){
      const door=s.doors[h.gate],place=door?.slots[h.slot];
      if(door?.active&&place&&data.targets[h.club]?.directory)wanted.set(h.club,place);
    }
    for(const t of targets)if(t.directory){
      if(wanted.has(t.id))t.live=wanted.get(t.id);
      else if(!dialog.open||page!==t.id)delete t.live;
    }
  }
  async function refreshEvents(){
    if(waiting)return;
    waiting=true;
    try{
      const res=await fetch('/api/hosts',{credentials:'omit',cache:'no-store',signal:AbortSignal.timeout(5000)});
      if(!res.ok)throw Error();
      const v=await res.json();if(!Array.isArray(v.events)||!Array.isArray(v.hosts))throw Error();
      feed=v;feedTime=Date.now();
      if(source){
        const e=v.events.find(x=>x.id===source.id);
        if(!e){source=null;changed=null;j.marker='';save();toast(F('expired'));}
        else changed=(e.gate_id||e.place_id)!==j.marker&&data.targets[e.gate_id||e.place_id]?e:null;
      }
    }catch{feed=null;}
    waiting=false;hosts();
    if(dialog.open&&['events','daily'].includes(page))show(page,true,true);
    else if(dialog.open&&page.startsWith('club:')&&!body.querySelector('.question:focus'))show(page,true,true);
  }
  setInterval(()=>{if(!document.hidden)refreshEvents();},30000);
  window.addEventListener('offline',()=>{feed=null;hosts();});
  function talk(t,repeat){
    const msg=L.t('talk.'+t.script);
    line((j.progress.some(x=>x.endsWith('/talk:'+t.id))?L.t('talk.done')+' ':repeat?L.t('talk.again')+' ':'')+msg);
    body.lastChild.className='reply';
    if(!feed)line(L.t('talk.offline'));
    for(const node of t.dialogue){
      const a=node.actionRef;
      button(data.targets[a]?title(a):a==='group'||a==='today'||a==='map'?L.t('talk.'+(a==='map'?'space':a)):tr(a),()=>{
        if(a==='today'||a==='events'){show(a==='today'?'daily':'events');refreshEvents();}
        else if(a==='group')show('group');
        else if(a==='space')action(a);
        else show(a);
      },true).dataset.semantic=node.nodeId;
    }
    button(L.t('talk.leave'),stop);
  }
  function activities(id=''){
    if(!feed){line(L.t('talk.offline'));button(L.t('talk.refresh'),refreshEvents);return;}
    const events=feed.events.filter(e=>(!id||e.club_id===id)&&(page!=='daily'||Date.parse(e.starts_at)<Date.parse(feed.today)));
    if(!events.length&&!id)line(L.t('talk.empty'));
    for(const e of events){
      if(Date.parse(e.ends_at||e.starts_at)<=Date.parse(feed.now)+Date.now()-feedTime){line(L.t('talk.expired'));continue;}
      line(e.title+' · '+e.organizer+' · '+new Date(e.starts_at).toLocaleString(j.lang,{timeZone:'Asia/Shanghai'}));
      if(e.participation)line(L.t('talk.ongoing')+' · '+e.participation);
      if(!id&&data.targets[e.club_id])button(title(e.club_id),()=>show(e.club_id));
      const key=e.gate_id||e.place_id;
      if(data.targets[key]){button(title(key),()=>show(key));button(F('walk'),()=>mark(key,e));}
    }
  }
  function dashboard(){
    const task=currentTask(),done=task?taskDone(task):0,next=task?.steps.find(([key])=>!j.progress.includes(task.id+'/'+key));
    const date=new Intl.DateTimeFormat(j.lang,{month:'long',day:'numeric',weekday:'long',timeZone:'Asia/Shanghai'}).format(new Date());
    const hero=card('today-card',j.lang==='zh'?'今天，从校园里开始':'Start in the campus today',date);
    const lead=document.createElement('strong');lead.textContent=task?task[j.lang]:(j.lang==='zh'?'所有探索任务已完成':'All journeys complete');hero.append(lead);
    const sub=document.createElement('span');sub.textContent=next?.[j.lang==='zh'?1:2]||tr('done');hero.append(sub);
    const bar=document.createElement('i');bar.style.setProperty('--progress',task?100*done/task.steps.length+'%':'100%');hero.append(bar);
    cardButton(hero,tr('go'),()=>action('go'),true);cardButton(hero,tr('tasks'),()=>show('tasks'));
    const grid=document.createElement('section');grid.className='campus-grid';body.append(grid);
    const add=(label,note,key,tone)=>grid.append(feature(label,note,()=>key==='picture'?action(key):show(key),tone));
    add(tr('news'),feed?(j.lang==='zh'?'校园公告与实时更新':'Notices and live updates'):(j.lang==='zh'?'离线校园指南可阅读':'Offline campus guides'),'news','sun');
    add(tr('track'),bestTime(j)?tr('trackBest')+' · '+timeLabel(bestTime(j)):'Z  ·  '+title('place:soccer-field'),'track','water');
    add(tr('map'),j.marker?(j.lang==='zh'?'继续前往 ':'Continue to ')+title(j.marker):(j.lang==='zh'?'寻找建筑与服务':'Find buildings and services'),'map','water');
    add(tr('community'),feed?(j.lang==='zh'?'活动服务在线':'Live events available'):(j.lang==='zh'?'浏览社团与本机内容':'Browse clubs and local content'),'community','violet');
    const views=Object.keys(data.moments).filter(id=>j.progress.includes('moment/'+id)).length;
    add(tr('moments'),(j.lang==='zh'?'已收录 ':'Collected ')+views+' / 12','moments','sun');
    add(tr('picture'),j.lang==='zh'?'保存当前校园画面':'Save the current campus view','picture','coral');
    const tools=document.createElement('div');tools.className='dashboard-tools';body.append(tools);
    for(const key of ['sky','scene','diary','studio','settings'])tools.append(button(tr(key),()=>action(key)));
  }
  function taskBoard(){
    const total=data.tasks.reduce((n,q)=>n+q.steps.length,0),complete=data.tasks.reduce((n,q)=>n+taskDone(q),0);
    const overview=card('mission-overview',j.lang==='zh'?'探索进度':'Journey progress',(j.lang==='zh'?'完成 ':'Completed ')+complete+' / '+total);
    const meter=document.createElement('i');meter.style.setProperty('--progress',100*complete/total+'%');overview.append(meter);
    for(const task of data.tasks){
      const done=taskDone(task),accepted=j.progress.includes(task.id),finished=j.stamps.includes(task.reward),pause='pause/'+task.id,paused=j.progress.includes(pause);
      const panel=card('mission-card'+(finished?' complete':''),task[j.lang],finished?tr('done'):(j.lang==='zh'?'已完成 ':'Completed ')+done+' / '+task.steps.length);
      const meter=document.createElement('i');meter.style.setProperty('--progress',100*done/task.steps.length+'%');panel.append(meter);
      const next=task.steps.find(([key])=>!j.progress.includes(task.id+'/'+key));
      if(next){const p=document.createElement('strong');p.textContent=next[j.lang==='zh'?1:2];panel.append(p);}
      if(!accepted)cardButton(panel,tr('accept'),()=>{j.progress.push(task.id);progress(data,j,'accept');save();show('tasks',true);},true);
      else if(!finished)cardButton(panel,L.t(paused?'pond.continue':'pond.pause'),()=>{if(paused)j.progress.splice(j.progress.indexOf(pause),1);else j.progress.push(pause);progress(data,j,'accept');save();show('tasks',true);},!paused);
      const links=document.createElement('nav');links.className='mission-links';panel.append(links);
      for(const id of task.ids)links.append(cardButton(links,title(id),()=>show(id)));
    }
  }
  function communityBoard(){
    const hero=card('community-card',feed?(j.lang==='zh'?'校园脉搏已连接':'Campus pulse connected'):(j.lang==='zh'?'离线社区入口':'Community in solo mode'),feed?(j.lang==='zh'?'活动、社团值班与同行空间正在同步':'Events, club desks and co-presence are syncing'):(j.lang==='zh'?'仍可浏览社团资料、保存问题与打开本机旧帖':'Browse clubs, save questions and open local posts'));
    if(feed)cardButton(hero,j.lang==='zh'?'打开在线校园':'Open live campus',()=>window.open('/#channels','_blank','noopener,noreferrer'),true);
    const grid=document.createElement('section');grid.className='campus-grid community-grid';body.append(grid);
    for(const [key,tone,note] of [['events','sun',j.lang==='zh'?'今天发生什么':'What is happening today'],['clubs','water',j.lang==='zh'?'找到组织与负责人':'Find groups and organizers'],['channels','violet',j.lang==='zh'?'进入话题频道':'Enter topic channels'],['profile','coral',j.lang==='zh'?'管理个人身份':'Manage your identity']])grid.append(feature(tr(key),note,()=>action(key),tone));
    const tools=document.createElement('div');tools.className='dashboard-tools';body.append(tools);for(const key of ['space','forum','ask'])tools.append(button(tr(key),()=>action(key)));
  }
  function detail(t,repaint){
    const repeat=j.seen.includes(t.id);
    const viewIndex=data.lookouts.findIndex(a=>a.place===t.id||a.to===t.id);
    if(viewIndex>=0){
      const view=data.lookouts[viewIndex];
      const chip=card('map-card',local(view.title),local(view.note));
      cardButton(chip,local(['原景环绕','Orbit view']),()=>scenes.enter(viewIndex,true),true);
      cardButton(chip,local(['去取景点','Viewpoint route']),()=>mark(view.to));
      if(t.id==='place:library')cardButton(chip,tr('study'),()=>show('study'));
    }
    if(s.scene==='campus'&&t.scene==='campus'&&'x'in t&&!t.retired&&['LANDMARK','PLACE','POINT','GATE'].includes(t.kind)&&!link.active()&&!lap.active){
      const plan=navigation.plan(s,t.id);
      if(plan?.points.length){
        const destination=plan.goal?title(plan.goal):title(t.id);
        button(local(['辅助步行 · ','Auto walk · '])+destination+'   '+Math.ceil(plan.cost/data.meterScale)+' m',()=>walk(t.id),true).dataset.semantic='pilot';
      }
    }
    if(t.guide){
      const g=t.guide;
      line(g.purpose[j.lang==='en'?1:0]);
      g.steps[j.lang==='en'?1:0].forEach((step,i)=>line((i+1)+' · '+step));
      line(L.t('life.sourceDate')+' '+g.checked+' · '+L.t('life.'+g.status)+' · '+new URL(g.url).hostname);
      line(L.t('life.unknown'));
      if(feed)button(L.t('life.visit'),()=>window.open('/#services/'+t.id,'_blank','noopener,noreferrer'));
    }
    if(t.directory&&feed)button(L.t('life.link'),()=>window.open('/#place/'+t.id,'_blank','noopener,noreferrer'));
    if(t.id.startsWith('study:')){
      line(new URL(t.resource.url).hostname);
      button(L.t('life.private'),()=>{if(!j.plans.includes(title(t.id))&&j.plans.length<500){j.plans.push(title(t.id));progress(data,j,'plan:study');save();show('diary');}});
    }
    if(data.cast.people[t.id]&&!t.directory){
      const img=new Image();img.className='cast-face';img.src='pack/'+data.cast.people[t.id].code+'.png';img.alt=title(t.id);body.append(img);
    }
    if(!repaint&&near===t.id)progress(data,j,'talk:'+t.id);
    if(t.kind==='RESOURCE')button(L.t('pond.read'),()=>{
      progress(data,j,['resource:dining','resource:mail-center'].includes(t.id)?'read:mail':'read:'+t.id);
      save();show('tasks');
    }).dataset.semantic='confirm-read';
    if(t.id==='npc:south-guard'){
      line(L.t('pond.choices'));line(L.t('pond.help'));button(L.t('pond.short'),()=>show('resource:library'));
    }
    if(t.id==='facility:library-booking')button(title('resource:room-booking'),()=>show('resource:room-booking'));
    if(!repaint&&!j.seen.includes(t.id))j.seen.push(t.id);
    if(!repaint&&t.kind==='NPC'&&s.scene==='library'&&near===t.id&&!j.stamps.includes('library-visitor'))j.stamps.push('library-visitor');
    if(t.dialogue){
      talk(t,repeat);
      const tools=document.createElement('div');tools.className='service-tools';body.append(tools);
      tools.append(button(tr('set'),()=>mark(t.id)),button(tr(j.saved.includes(t.id)?'unstar':'star'),()=>{
        if(j.saved.includes(t.id))j.saved=j.saved.filter(k=>k!==t.id);else j.saved.push(t.id);
        progress(data,j,'bookmarks');save();show(t.id,true,true);
      }));
      return;
    }
    if(t.anchor){line(F('route')+' · '+title(t.anchor));button(F('walk'),()=>mark(t.id));}
    if(t.directory){
      if(!repaint)progress(data,j,'talk:'+t.id);
      const seal=document.createElement('span');seal.textContent=t.profile.label.slice(0,3).toUpperCase();seal.className='directorySeal';body.append(seal);
      line(L.t('talk.query'));activities(t.id);
      const q=document.createElement('input');q.className='question';q.maxLength=240;q.value=L.t('talk.draft');q.ariaLabel=q.value;body.append(q);
      button(L.t('talk.keep'),()=>{const note=('✉ '+t.profile.label+' · '+q.value.trim()).slice(0,240);if(!q.value.trim()||j.plans.length>=500)return;
        if(!j.plans.includes(note))j.plans.push(note);save();toast(L.t('talk.kept'));});
    }
    if(t.id==='point:clubs'||t.id==='place:community-center-e')menu('clubs','events');
    if(!t.directory&&data.missing.includes(t.id))line('〔 '+t.profile.label.slice(0,3).toUpperCase()+' 〕 '+tr('poster'));
    const description='target.'+t.id+'.body';
    if(!t.guide&&Object.hasOwn(data.words,description))line(L.t(description));
    if(t.kind==='GATE'){line(L.t(t.retired?'door.retired':'door.game'));if(t.hint&&!t.retired)line(L.t(t.hint));}
    const url=t.resource?.url||t.source_url;
    if(url?.startsWith('https://'))button(t.id.startsWith('study:')||t.id==='resource:room-booking'?L.t('ui.action.booking'):tr('visit'),()=>external(url));
    if(t.resource?.email)line(t.resource.email);
    if('x'in t&&!t.retired)button(tr('set'),()=>mark(t.id));
    button(tr(j.saved.includes(t.id)?'unstar':'star'),()=>{
      if(j.saved.includes(t.id))j.saved=j.saved.filter(id=>id!==t.id);else j.saved.push(t.id);
      progress(data,j,'bookmarks');save();show(t.id,true);
    });
    if(t.id==='point:south-gate-space')menu('space','forum');
    if(t.kind==='CLUB')menu('clubs');
    if(t.id==='place:soccer-field')menu('track');
    if(t.kind==='SEAT'&&near===t.id)button(tr('sit'),()=>{sitting=true;progress(data,j,'sit:'+s.scene);stop();});
    if(t.kind==='CAT'&&near===t.id)button(tr('pet'),()=>{s.gesture='pet';stop();toast(title(t.id)+' ♡');});
    if(t.id==='point:tower'&&near===t.id)button(tr('record'),()=>{progress(data,j,'observe:'+t.id);stop();});
    if(t.id==='point:lake'&&near===t.id){
      button(tr('record'),()=>show('diary'));
      button(L.t('pond.skip'),()=>{
      progress(data,j,'observe:'+t.id);const key=j.sky===2?'night-walk':'lake-observer';if(!j.stamps.includes(key))j.stamps.push(key);stop();toast(tr('passport'));
    });}
    for(const id of t.doors||[])if(id!==t.id)button(title(id),()=>show(id),true);
  }
  function letters(k:string){
    const P=window.CampusPost;
    const selected=data.letters.guides.find(g=>g.slug===k);
    const {reading,controls}=P.layout(body,{current:selected?.slug,detail:!!selected,online:false,state:'offline',
      select:g=>g?show(g.slug):back()});
    const local=['127.0.0.1','localhost','[::1]'].includes(location.hostname);
    const endpoint=feed?'/#notices':local&&location.protocol==='http:'?'http://127.0.0.1:8080/#notices':data.services.notices;
    const online=P.link('wc-clear',endpoint,P.word('span','','letters.open'));
    online.target='_blank';online.rel='noopener noreferrer';
    controls.append(online);
    P.guide(reading,selected||data.letters.guides[0],a=>{
      const b=document.createElement('button');
      b.onclick=()=>{
        if(a.id.startsWith('door:')){
          j.marker=a.id;progress(data,j,'mark:'+a.id);save();show('map');
        }else if(a.id==='events'){
          show('clubs');body.prepend(P.word('p','','letters.localClubs'));
        }else if(a.id==='space')openLink('space');
        else show(a.id);
      };
      return b;
    });
  }
  function lapPage(){
    const best=bestTime(j);
    const course=card('mission-overview',title('place:soccer-field'),tr('trackGuide'));
    if(best)line(tr('trackBest')+'    '+timeLabel(best));
    if(lap.result)line(tr('trackFinish')+'    '+timeLabel(lap.result));
    if(lap.active){
      cardButton(course,tr('go'),stop,true);
      cardButton(course,tr('trackEnd'),()=>{lap.active=false;stop();});
    }else if(link.active())line(tr('trackSolo'));
    else if(lap.near(s))cardButton(course,tr('trackStart'),()=>{
      if(!link.active()&&lap.arm(s)){
        if(j.marker==='track'){j.marker='';tag='';}
        stop();
      }
    },true).dataset.semantic='trackStart';
    else cardButton(course,tr('walkHere'),()=>mark('track'),true).dataset.semantic='trackGo';
    for(const id of ['place:soccer-field','resource:sports-hours'])button(title(id),()=>show(id));
  }
  const collected=(id:string)=>j.progress.includes('moment/'+id);
  function nextView(route:any,start=''){
    const ids:string[]=route.ids,at=ids.indexOf(start)+1;
    return ids.slice(at).concat(ids.slice(0,at)).find(id=>!collected(id));
  }
  function plate(parent:HTMLElement,route:any){
    const i=data.letters.art.indexOf(route.art),art=document.createElement('div');
    art.className='walk-art';art.style.backgroundPosition=(i%2)*100+'% '+Math.floor(i/2)*50+'%';
    parent.prepend(art);
  }
  function walks(){
    const total=Object.keys(data.moments).filter(collected).length;
    const overview=card('mission-overview',tr('walks'),total+' / 12');
    const meter=document.createElement('i');meter.style.setProperty('--progress',100*total/12+'%');overview.append(meter);
    const grid=document.createElement('div');grid.className='walk-index';body.append(grid);
    for(const route of data.walks){
      const col=card('walk-column',local(route.name),local(route.intro));
      grid.append(col);plate(col,route);
      const first=nextView(route),n=route.ids.filter(collected).length;
      cardButton(col,n+' / '+route.ids.length+'   ·   '+tr(first?'nextView':'observed'),()=>first?mark(first):show(route.ids[0]),true);
      route.ids.forEach((id:string,i:number)=>{
        const key=collected(id)?'✓':String(i+1).padStart(2,'0');
        cardButton(col,key+'    '+title(id),()=>show(id)).dataset.semantic=id;
      });
    }
  }
  function momentDetail(m:any){
    const found=collected(m.id),here=s.nearest()===m.id,route=data.walks[m.tour];
    const grid=document.createElement('div');grid.className='walk-index spread';body.append(grid);
    const left=card('walk-column',local(route.name)+'   ·   '+(route.ids.indexOf(m.id)+1)+' / '+route.ids.length,local(here||found?m.story:m.subtitle));
    plate(left,route);
    const desc=document.createElement('p');desc.textContent=local(m.body);left.append(desc);
    const right=card('walk-column',found?'✓  '+tr('observed'):tr(here?'walkField':'walkNear'));
    grid.append(left,right);
    for(const note of m.details){
      const p=document.createElement('p');p.textContent='•  '+local(note);right.append(p);
    }
    if(!found&&here)cardButton(right,tr('observe'),()=>{
      if(s.nearest()!==m.id||collected(m.id))return;
      if(recovered.blocked||j.progress.length>=500||j.stamps.length>=500){
        const error=document.createElement('p');error.role='alert';error.textContent=tr('walkFull');right.append(error);return;
      }
      j.progress.push('moment/'+m.id);
      if(Object.keys(data.moments).every(collected)&&!j.stamps.includes('campus-observer'))j.stamps.push('campus-observer');
      if(j.marker===m.id){j.marker='';tag='';}
      save();show(m.id,true);
    },true).dataset.semantic='observe';
    if(found){
      const next=nextView(route,m.id);
      if(next)cardButton(right,tr('nextView')+'   ·   '+title(next),()=>mark(next),true).dataset.semantic='nextView';
      else{const p=document.createElement('p');p.textContent=tr('walkComplete');right.append(p);}
    }
    if(!here)cardButton(right,tr('walkHere'),()=>mark(m.id),!found).dataset.semantic='walkHere';
    else cardButton(right,'P    '+L.t('atelier.card'),()=>{stop();postcard(canvas,s,j,L,camera);});
    for(const id of [m.service,m.place])cardButton(right,title(id),()=>show(id));
    const view=data.lookouts.findIndex(q=>q.to===m.id);
    if(view>=0)cardButton(right,tr('lookouts'),()=>scenes.enter(view));
    if(stack.at(-2)!=='moments')cardButton(right,tr('walks'),()=>show('moments',true));
  }
  function show(k:string,replace=false,repaint=false){
    if(dialog.open&&!replace&&page!==k)returns.set(page,[...body.querySelectorAll('button,input,a')].indexOf(document.activeElement));
    if(page==='mine')account.hide();
    if(!replace&&page!==k)capture();clear();page=k;if(!replace)stack.push(k);
    document.documentElement.lang=L.locale(j.lang);
    const target=data.targets[k];
    const moment=data.moments?.[k];
    const mail=k==='news'||k.startsWith('guide.');
    hosts();dialog.classList.toggle('wc-native',mail);dialog.dataset.page=k;
    document.querySelector('h1')!.textContent=mail?L.t('letters.title'):k==='mine'?L.t('mine.title'):target||moment?title(k):k==='climate'?L.t('pond.scene'):k==='pond'?L.t('pond.play'):k==='group'?L.t('talk.group'):k==='daily'?L.t('talk.today'):tr(k);
    document.querySelector('#close')!.textContent=stack.length>1?'‹ '+tr('back'):'×';
    document.querySelector('#close')!.setAttribute('aria-label',tr('close'));
    body.replaceChildren();
    if(['boot','journal','settings','me'].includes(k))button(L.t('mine.title'),()=>show('mine')).dataset.semantic='mine';
    if(mail)letters(k);
    else if(target)detail(target,repaint);
    else if(moment)momentDetail(moment);
    else switch(k){
      case 'mine':account.render();break;
      case 'climate':season.menu();break;
      case 'pond':link.menu();break;
      case 'boot':{
        const cover=document.createElement('section');
        cover.className='arrival';
        const text=document.createElement('strong');text.textContent='DKU Online';
        const chips=document.createElement('span');chips.textContent='LIVING CAMPUS   ·   33';
        const subtitle=document.createElement('em');subtitle.textContent=j.lang==='zh'?'把校园变成一场可以行走的信息体验':'A campus guide you can actually walk through';
        cover.append(chips,text,subtitle);
        for(const id of [j.avatar==='03-zhenshu'?'05-linyue':'03-zhenshu',j.avatar==='04-xingran'?'02-moning':'04-xingran',j.avatar]){
          const img=new Image();img.alt='';img.src='pack/'+id+'.png';cover.append(img);
        }
        body.prepend(cover);
        button(tr('start'),()=>action('start')).dataset.semantic='start';
        button('O    '+tr('lookouts'),()=>action('lookouts')).dataset.semantic='lookouts';
        button(local(['四季图集 · 轻量','Seasons · Lite']),()=>album.open()).dataset.semantic='album';
        const grid=document.createElement('section');grid.className='arrival-grid';body.append(grid);
        const insert=(label,note,key,tone)=>{const b=feature(label,note,()=>show(key),tone);grid.append(b);};
        insert(tr('today'),j.lang==='zh'?'任务、公告与今日节奏':'Missions, notices and your day','today','sun');
        insert(tr('map'),j.lang==='zh'?'路线、地点与实时方向':'Routes, places and live guidance','map','water');
        insert(tr('walks'),j.lang==='zh'?'三条路线，十二封校园来信':'Three walks and twelve letters','moments','sun');
        insert(tr('community'),feed?(j.lang==='zh'?'活动与同行空间已连接':'Events and co-presence are connected'):(j.lang==='zh'?'离线探索仍可完整使用':'Solo exploration remains available'),'community','violet');
        line(tr('help'));
        line(j.lang==='zh'?'拖动转向，双指缩放，罗盘回正。摇杆推到底或按 Shift 奔跑。空格跳跃，C 冲刺，T 切换视角。试试南门左侧的台阶和矮栏。':'Drag to look, pinch to zoom, tap the compass to reset. Run with the outer stick or Shift. Space jumps, C dashes, T switches views. Try the low hurdles left of South Gate.');
        menu('language','choose','resources');list(()=>true);break;
      }
      case 'today':dashboard();break;
      case 'daily':case 'events':activities();break;
      case 'group':line(L.t(data.groupStudy.length?'talk.confirm':'talk.offline'));for(const id of data.groupStudy)button(title(id),()=>show(id));button(title('resource:room-booking'),()=>show('resource:room-booking'));break;
      case 'track':lapPage();break;
      case 'map':map();menu('lookouts','moments','track','space');list(t=>'x'in t);break;
      case 'journal':if(feed)button(L.t('life.clock'),()=>window.open('/#agenda','_blank','noopener,noreferrer'));menu('moments','saved','diary','passport','tasks','choose');break;
      case 'moments':walks();break;
      case 'saved':list(t=>j.saved.includes(t.id),true);break;
      case 'resources':if(feed)button(L.t('life.visit'),()=>window.open('/#services','_blank','noopener,noreferrer'));menu('study','clubs');list(t=>['RESOURCE','PLACE'].includes(t.kind));break;
      case 'study':list(t=>t.id.startsWith('study:'));break;
      case 'clubs':list(t=>t.kind==='CLUB');break;
      case 'community':communityBoard();break;
      case 'me':case 'settings':button(L.t('pond.scene'),()=>show('climate')).dataset.semantic='climate';menu('choose','language','sky','scene','music','quiet','reset','profile','import');break;
      case 'studio':{
        button('U    '+L.t('atelier.title'),()=>studio.open(false));
        button('Y    '+L.t('atelier.wheel'),()=>studio.open(true));
        button('P    '+L.t('atelier.card'),()=>{stop();postcard(canvas,s,j,L,camera);});
        line(L.t('atelier.photoHint'));
        line(L.t('portrait.controls'));
        line(L.t('ui.copy.movetip'));line(L.t(s.stroll?'ui.copy.modeWalk':'ui.copy.modeFast'));
        button(tr(s.stroll?'commute':'stroll'),()=>{s.stroll=!s.stroll;stop();toast(L.t(s.stroll?'ui.copy.modeWalk':'ui.copy.modeFast'));});
        button(tr(s.closeup?'returnView':'closeup'),()=>{s.pair29=false;s.mood29=0;s.closeup=!s.closeup;if(!s.closeup)s.demo='';s.portraitZoom=1;s.portraitYaw=0;stop();});
        const preview=(key:string)=>{
          s.pair29=false;s.mood29=0;s.demo=key;s.closeup=!!key;s.portraitYaw=0;s.portraitZoom=1;
          if(camera)Object.assign(camera.cast.stride,{elapsed:0,yaw:0,requested:''});
          stop();
        };
        button(L.t(s.portraitBackdrop?'portrait.real':'portrait.court'),()=>{
          s.portraitBackdrop=!s.portraitBackdrop;
          if(!s.closeup)preview('idle');else stop();
        }).dataset.backdrop='toggle';
        button(tr('cancelPose'),()=>preview(''));
        for(const pack of ['clips','catClips']){
          if(pack==='catClips')line(L.t('ui.copy.catMotion'));
          for(const key of Object.keys(data.cast[pack]))button(L.t('cast.'+key),()=>preview(key));
        }
        break;
      }
      case 'choose':
        button('U    '+L.t('atelier.title'),()=>studio.open(false));
        for(const id of Object.keys(data.avatars)){
          const b=button(L.t('ui.avatar.'+id),()=>{j.avatar=id;s.portraitYaw=0;s.portraitZoom=1;stop();});
          b.dataset.avatar=id;
          const note=document.createElement('small');note.textContent=L.t('portrait.'+id);b.append(note);
          const image=new Image();image.alt='';image.src='pack/'+id+'.png';b.prepend(image);b.setAttribute('aria-pressed',String(j.avatar===id));
        }break;
      case 'passport':menu('moments','tasks');for(const q of data.tasks)if(j.stamps.includes(q.reward))line('❧ '+q[j.lang]+' · '+q.steps.map(x=>x[j.lang==='zh'?1:2]).join(' → '));line(j.stamps.map(k=>data.stamps[k]?.[j.lang]||k).join('\n')||tr('empty'));break;
      case 'tasks':taskBoard();break;
      case 'diary':{
        const note=document.createElement('input'),day=document.createElement('input');day.type='date';note.maxLength=240;
        note.placeholder=tr('note');note.ariaLabel=tr('note');day.ariaLabel=tr('today');body.append(day,note);
        button(tr('plan'),()=>{if(note.value.trim()&&j.plans.length<500){if(near.startsWith('seat:library-')||['facility:library-booking','npc:innovation-project'].includes(near))progress(data,j,'plan:study');
          if(near==='point:lake'){progress(data,j,'observe:point:lake');const stamp=j.sky===2?'night-walk':'lake-observer';if(!j.stamps.includes(stamp))j.stamps.push(stamp);}
          j.plans.push((day.value+' '+note.value).trim());snapshot.delete(k);save();show(k,true);}});
        for(const [i,text] of j.plans.entries())button(text,()=>{j.plans[i]=text.startsWith('✓ ')?text.slice(2):'✓ '+text;save();show(k,true);},true);
        break;
      }
      case 'import':{
        if(account.id()!=='guest'){line(L.t('mine.private'));break;}
        const input=document.createElement('input');input.type='file';input.accept='.json';body.append(input);
        input.onchange=async()=>{
          try{
            const f=input.files![0];if(!f||f.size>2000000||recovered.blocked)throw Error();
            const v=recoverDoors(s,JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(await f.arrayBuffer())));if(!valid(s,v))throw Error();
            line(L.t('ui.import.preview',{scene:v.scene==='campus'?tr('map'):title(v.last),avatar:L.t('ui.avatar.'+v.avatar),saved:v.saved.length,plans:v.plans.length}));
            button(tr('import'),()=>{Object.assign(j,v,{lang:L.state.lang});apply();stop();});
            input.disabled=true;
          }catch{line(tr('error'));}
        };break;
      }
      default:line(tr('locked'));
    }
    if(['today','community','boot','settings'].includes(k))button(L.t('pond.play'),()=>show('pond')).dataset.semantic='pond';
    if(k==='pond')document.querySelector('#heading').textContent=L.t('pond.play');
    if(!dialog.open)dialog.showModal();
    dialog.scrollTop=0;
    if(k!=='climate')recover();
    if(!repaint&&!body.contains(document.activeElement)){
      const target=body.querySelectorAll('button,input,a')[returns.get(k)]||body.querySelector('button,input,a')||document.querySelector('#close');
      target.focus({preventScroll:true});if(returns.has(k))target.scrollIntoView({block:'nearest'});
    }
  }
  function action(k:string){
    if(k==='events'){show(k);refreshEvents();return;}
    if(Object.hasOwn(data.services,k)){save();window.open(feed?'/#'+k:data.services[k],'_blank','noopener,noreferrer');return;}
    if(Object.hasOwn(data.links,k)){openLink(k);return;}
    switch(k){
      case 'lookouts':if(paused)album.open();else scenes.enter();break;
      case 'language':L.toggle();break;
      case 'start':case 'go':stop();sound();break;
      case 'interact':if(near)show(near);break;
      case 'sky':s.prefs.mode='legacy';season.apply();j.sky=(j.sky+1)%4;stop();break;
      case 'scene':steering.orbit.tilt=steering.orbit.pitch=0;j.view=(j.view+1)%5;stop();break;
      case 'quiet':j.quiet=!j.quiet;stop();break;
      case 'music':j.music=!j.music;sound();stop();break;
      case 'reset':s.travel.reset();steering.reset();Object.assign(s,{x:data.spawn.x,y:data.spawn.y,scene:'campus',last:'',lock:'',portal:false});stop();sound();break;
      case 'picture':if(camera){stop();camera.draw(0,false);canvas.toBlob(blob=>{
        if(!blob)return;const a=document.createElement('a');a.href=URL.createObjectURL(blob);a.download='DKU-'+Date.now()+'.png';a.click();setTimeout(()=>URL.revokeObjectURL(a.href),1000);
      });}break;
      default:show(k);
    }
  }
  dialog.oncancel=e=>{e.preventDefault();back();};
  document.querySelector('#close')!.onclick=back;
  const shortcuts={KeyO:'lookouts',F7:'studio',KeyM:'map',KeyI:'moments',KeyZ:'track',KeyB:'music',KeyN:'sky',Tab:'map',KeyR:'resources',F8:'scene',F2:'picture'};
  window.addEventListener('keydown',e=>{
    if(scenes.active()){if(scenes.key(e))e.preventDefault();return;}
    if(studio.active()||e.isComposing||e.keyCode===229||dialog.open||e.metaKey||e.altKey||e.ctrlKey)return;
    if(e.target?.matches?.('input,textarea,select,[contenteditable]')||e.code==='Tab'&&(e.target!==canvas||e.shiftKey))return;
    if(pilot.route){pilot.cancel();if(e.code==='Escape')return;}
    if(e.code==='Key'+s.prefs.bind){if(!e.repeat)action('interact');return;}
    if(e.code==='KeyP'){if(!e.repeat)postcard(canvas,s,j,L,camera);return;}
    if(e.code==='KeyU'||e.code==='KeyY'){if(!e.repeat)studio.open(e.code==='KeyY');return;}
    if(e.code==='Space'||e.code==='KeyC'){
      if(e.target?.matches?.('button'))return;
      e.preventDefault();
      if(!e.repeat&&camera&&!s.closeup)s.travel.request(e.code==='Space'?JUMP:DASH);
      return;
    }
    if(e.code==='KeyT'){if(!e.repeat)toggleLens();return;}
    if(e.code==='Home'&&!s.closeup){e.preventDefault();if(!e.repeat)steering.reset();return;}
    if(e.code==='KeyF'&&!e.repeat){switchPace();return;}
    if(e.code==='KeyV'&&!e.repeat){link.wave();return;}
    if(e.code in shortcuts){e.preventDefault();if(!e.repeat)action(shortcuts[e.code]);return;}
    if(e.code==='F6'){e.preventDefault();hud.focus();}
    if(e.code==='KeyH'&&!e.repeat)hidden=!hidden;
    if(e.code==='Escape')show('today');
    keys.add(e.code);
  });
  window.addEventListener('keyup',e=>keys.delete(e.code));
  window.addEventListener('blur',clear);
  document.addEventListener('visibilitychange',()=>{clear();prev=performance.now();if(document.hidden)save();});
  window.addEventListener('pagehide',e=>{save();if(!e.persisted)camera?.dispose();});
  steering=controls(canvas,field,s,j,()=>!!camera&&!paused&&!scenes.active()&&!studio.active()&&!dialog.open&&!document.hidden,
    (k,x,y)=>camera.zoom(k,x,y),()=>camera?.center());
  window.addEventListener('resize',clear);
  canvas.onwebglcontextlost=e=>{e.preventDefault();scenes.leave();clear();save();paused=true;show('resources');};
  canvas.onwebglcontextrestored=()=>location.reload();
  const held=(a:string,b:string)=>Number(keys.has(a)||keys.has(b));
  let stamps=j.stamps.length;
  let prev=performance.now(),acc=0,lastSave=0;
  function frame(now:number){
    const dt=Math.max(0,Math.min(.12,(now-prev)/1000));prev=now;
    if(album.active()){acc=0;requestAnimationFrame(frame);return;}
    if(scenes.active()){
      acc=0;moving=false;
      if(!document.hidden){scenes.update(dt);season.tick();camera?.draw(dt,false,sitting);}
      requestAnimationFrame(frame);return;
    }
    studio.tick(dt,hidden||dialog.open);
    const stick=steering.update(dt,!studio.active()&&!hidden&&!dialog.open);
    const keyX=held('KeyD','ArrowRight')-held('KeyA','ArrowLeft'),keyY=held('KeyS','ArrowDown')-held('KeyW','ArrowUp');
    let [x,y]=keyX||keyY?steering.orbit.intent(keyX,keyY):steering.orbit.intent(stick.x,stick.y);
    const running=!!held('ShiftLeft','ShiftRight')||(!keyX&&!keyY&&stick.run);
    const active=!studio.active()&&!dialog.open&&!paused&&!document.hidden&&!!camera;
    if(!active||x||y||s.travel.queued||lap.active||link.active())pilot.cancel();
    if(!x&&!y&&(s.travel.queued&DASH)&&!s.travel.cooldown)[x,y]=steering.orbit.intent(0,-1);
    moving=active&&!!(x||y||s.travel.moving);
    if(moving||s.travel.queued)sitting=false;
    if(moving&&s.closeup){s.pair29=false;s.mood29=0;s.closeup=false;s.portraitZoom=1;s.portraitYaw=0;s.demo='';}
    let advanced=0;
    const online=link.update(dt,active?x:0,active?y:0,running,!active);
    if(online){acc=0;advanced=dt;}
    else if(active){
      acc+=dt;
      while(acc>=1/60){
        acc-=1/60;advanced+=1/60;
        if(pilot.route){
          const result=pilot.tick();
          if(result)toast(result==='arrived'?local(['已到达 · 自由探索','Arrived · explore freely']):local(['前方有阻挡，已停下','Path interrupted · stopped']));
          continue;
        }
        const event=s.travel.step(s,x,y,running,s.travel.take(),s.stroll);
        if(event){acc=0;progress(data,j,'enter:'+s.scene);save();if(event.startsWith('point:'))show('community');else sound();break;}
      }
    }else acc=0;
    moving=active&&!!(x||y||s.travel.moving);
    if(now-lastSave>5000){save();lastSave=now;}
    if(j.stamps.length>stamps){
      toast('❧  '+L.t('pond.earned')+' · '+L.t('stamp.'+j.stamps.at(-1)));
      if(!j.quiet&&!matchMedia('(prefers-reduced-motion: reduce)').matches)output.animate([{scale:'1.22',opacity:0},{scale:'.95',opacity:1},{scale:'1'}],{duration:450});
    }
    stamps=j.stamps.length;
    const lapEvent=lap.tick(s,j,now,online||link.active());
    if(lapEvent){
      toast(tr(lapEvent)+(lap.result?'   '+timeLabel(lap.result):''));
      if(lap.result)save();
    }
    near=s.nearest()||(!lap.active&&lap.near(s)?'track':'');
    season.tick();
    insignia();
    deck(active&&!hidden&&!s.closeup);
    hud.update((hidden||studio.active()||dialog.open?0:1)|(j.sky===2?2:0)|(near?4:0)|(j.lang==='en'?8:0)|(moving?16:0)|(j.quiet?32:0));
    updateTrip();guide();context();
    const trace=pilot.route?pilot.route.points.slice(pilot.cursor):s.path;
    dial(active&&!hidden&&!s.closeup&&s.scene==='campus',trace,!!pilot.route,steering.orbit.yaw,now);
    const info=[link.active()?L.t('pond.play')+' · '+s.peers.size:'',recovered.blocked?tr('error'):'',paused?tr('gpu'):loading?'DKU ONLINE …':'',s.scene==='campus'?'':tr('indoor'),
      near?(s.prefs.bind+' · '+title(near)):'',lap.status(s,tr,now),ready&&!moving&&!near&&!lap.active?tr('offline'):''].filter(Boolean).join('\n');
    head.hidden=hidden||studio.active()||!info;if(head.textContent!==info)head.textContent=info;
    s.focus=dialog.open&&page===near?page:'';
    if(camera&&!paused&&!document.hidden&&(!moving||advanced>0))camera.draw(moving?advanced:dialog.open&&!s.focus?0:dt,moving,sitting);
    requestAnimationFrame(frame);
  }
  const switcher=document.querySelector<HTMLButtonElement>('#language')!;
  switcher.onclick=L.toggle;
  L.on(lang=>{
    j.lang=lang;document.title=L.t('ui.title');if(scenes.active())scenes.render();
    switcher.textContent=lang==='zh'?'English':'简体中文';
    switcher.title=tr('language');
    if(dialog.open){
      capture();
      if(page==='import'&&body.querySelector('input:disabled')){
        document.querySelector('h1')!.textContent=tr('import');
        document.querySelector('#close')!.textContent=stack.length>1?'‹ '+tr('back'):'×';
        for(const b of body.querySelectorAll('button'))b.textContent=tr('import');
      }else show(page,true,true);
      save();
    }
  });
  const id=L.target(location.search,data.targets,data.aliases);
  contextMission.onclick=()=>show('tasks');
  show(id||(location.hash==='#mine'?'mine':location.hash==='#notices'?'news':'boot'));requestAnimationFrame(frame);
  if(lite){loading=false;paused=true;album.open();refreshEvents();return;}
  if('serviceWorker'in navigator)navigator.serviceWorker.register('sw.js').then(()=>navigator.serviceWorker.ready).then(reg=>{
    const channel=new MessageChannel();
    channel.port1.onmessage=e=>{ready=e.data===true;channel.port1.close();};
    reg.active?.postMessage('check',[channel.port2]);
  }).catch(()=>{});
  try{camera=await (await import('./view.mjs')).view(canvas,s,j,steering.orbit);}
  catch(err){console.error(err);paused=true;line(tr('gpu'));button(local(['打开四季图集','Open gallery']),()=>album.open());menu('map','resources');}
  loading=false;refreshEvents();
}
start().catch(e=>{console.error(e);head.textContent=L.t('ui.state.packError');});
