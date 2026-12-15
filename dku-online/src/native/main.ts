import {progress} from './tasks.mjs';
import {Motion} from './motion.mjs';
import {blank,restore,persist,valid} from './save.mjs';
const L=window.CampusLocale;
const canvas=document.querySelector<HTMLCanvasElement>('#world')!;
const dialog=document.querySelector<HTMLDialogElement>('dialog[aria-labelledby=heading]')!,body=document.querySelector('article')!,head=document.querySelector('#head')!;
const output=document.querySelector('output')!;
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
  const grids=Object.fromEntries(await Promise.all(Object.entries(data.scenes).map(async ([id,info])=>{
    const bytes=await (await read(id+'.stand')).arrayBuffer();
    if(bytes.byteLength!==Math.ceil(info.w*info.h/8)||crypto.subtle&&await digest(bytes)!==info.sha256)throw Error(id);
    return [id,new Uint8Array(bytes)];
  })));
  const s=new Motion(data,grids);
  let recovered;
  try{recovered=restore(s,localStorage);}catch{recovered={j:blank(s),blocked:true};}
  const {j}=recovered;
  j.lang=L.state.lang;
  function apply(){Object.assign(s,{x:j.x,y:j.y,scene:j.scene,lock:j.last,last:j.last});}
  apply();
  const tr=(k:string)=>L.t((Object.hasOwn(data.copy,k)?'ui.copy.':'ui.action.')+k);
  const title=(id:string)=>L.t('target.'+id+'.title');
  const snapshot=new Map<string,any>();
  function capture(){
    if(!dialog.open)return;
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
  function clear(){keys.clear();moving=false;}
  function toast(str:string){output.textContent=str;clearTimeout(timer);timer=window.setTimeout(()=>output.textContent='',2800);}
  function save(){
    if(recovered.blocked)return;
    try{persist(s,j,localStorage);}catch{warning='error';recovered.blocked=true;}
  }
  function stop(){s.focus='';snapshot.delete("import");stack.length=0;dialog.close();clear();canvas.focus();save();}
  function back(){capture();stack.pop();if(stack.length)show(stack.pop()!);else stop();}
  const hud=journalOverlay(canvas,(message:string)=>action(data.actions[Number(message.split(' ')[1])-1].key),clear);
  const music=new Audio();music.loop=true;music.volume=.22;
  function sound(){
    if(!j.music){music.pause();return;}
    const src='pack/'+data.audio[Number(s.scene!=='campus')];
    if(music.getAttribute('src')!==src)music.src=src;
    music.play().catch(()=>{j.music=false;});
  }
  function button(label:string,fn:()=>void,row=false){
    const b=document.createElement('button');b.type='button';b.textContent=label;b.onclick=fn;
    if(row)b.className='row';body.append(b);return b;
  }
  function line(value:string){const p=document.createElement('p');p.textContent=value;body.append(p);}
  function menu(...ids:string[]){for(const k of ids)button(tr(k),()=>action(k));}
  function external(url:string){if(/^https:\/\//.test(url))window.open(url,'_blank','noopener,noreferrer');}
  function openLink(id:string){save();window.open('../'+data.links[id],'_blank','noopener,noreferrer');}
  function mark(id:string){j.marker=id;progress(data,j,'mark:'+id);stop();}
  function destination(){
    const t=data.targets[j.marker];
    if(!t)return;
    if(t.scene===s.scene)return t;
    if(s.scene!=='campus')return s.doors[s.last]?.inside;
    return data.doors.find(d=>d.scene===t.scene)?.outside;
  }
  function map(){
    const m=document.createElement('canvas'),info=data.scenes[s.scene];
    m.width=info.w;m.height=info.h;
    const ctx=m.getContext('2d')!,img=ctx.createImageData(m.width,m.height);
    for(let i=0;i<m.width*m.height;i++)img.data.set((grids[s.scene][i>>3]&(1<<(i&7)))?[217,235,221,255]:[42,94,95,255],i*4);
    ctx.putImageData(img,0,0);
    function dot(p,color,r){ctx.fillStyle=color;ctx.beginPath();ctx.arc(p.x,p.y,r,0,2*Math.PI);ctx.fill();}
    const a=Math.max(1,m.width/450);
    for(const id of info.doors)dot(s.doors[id][s.scene==='campus'?'outside':'inside'],'#ffb43c',2*a);
    if(destination())dot(destination(),'#b1403d',5*a);
    dot(s,'#04215f',4*a);body.append(m);
    if(j.marker)button(tr('remove'),()=>mark(''));
  }
  function list(filter:(t:any)=>boolean){
    const input=document.createElement('input');input.placeholder=tr('search');input.ariaLabel=input.placeholder;body.append(input);
    function update(){
      while(input.nextSibling)input.nextSibling.remove();
      const q=input.value.trim().toLowerCase();
      const rows=targets.filter(t=>filter(t)&&[t.search,t.id,t.title,t.keywords,t.resource?.summary,t.profile?.label].join(' ').toLowerCase().includes(q));
      if(!rows.length)line(tr('empty'));
      for(const t of rows)button(title(t.id),()=>show(t.id),true).dataset.semantic=t.id;
    }
    input.oninput=update;update();
  }
  function detail(t,repaint){
    if(data.cast.people[t.id]){
      const img=new Image();img.className='cast-face';img.src='pack/'+data.cast.people[t.id].code+'.png';img.alt=title(t.id);body.append(img);
    }
    if(!repaint&&near===t.id)progress(data,j,'talk:'+t.id);
    if(!repaint&&t.kind==='RESOURCE')progress(data,j,['resource:dining','resource:mail-center'].includes(t.id)?'read:mail':'read:'+t.id);
    if(t.id==='facility:library-booking')button(title('resource:room-booking'),()=>show('resource:room-booking'));
    if(!repaint&&!j.seen.includes(t.id))j.seen.push(t.id);
    if(!repaint&&t.kind==='NPC'&&s.scene==='library'&&near===t.id&&!j.stamps.includes('library-visitor'))j.stamps.push('library-visitor');
    if(data.missing.includes(t.id))line('〔 '+t.profile.label.slice(0,3).toUpperCase()+' 〕 '+tr('poster'));
    const description='target.'+t.id+'.body';
    if(Object.hasOwn(data.words,description))line(L.t(description));
    if(t.kind==='GATE')line(L.t('ui.state.unverified'));
    const url=t.resource?.url||t.source_url;
    if(url?.startsWith('https://'))button(t.id.startsWith('study:')||t.id==='resource:room-booking'?L.t('ui.action.booking'):tr('visit'),()=>external(url));
    if(t.resource?.email)line(t.resource.email);
    if('x'in t)button(tr('set'),()=>mark(t.id));
    button(tr(j.saved.includes(t.id)?'unstar':'star'),()=>{
      if(j.saved.includes(t.id))j.saved=j.saved.filter(id=>id!==t.id);else j.saved.push(t.id);
      progress(data,j,'bookmarks');save();show(t.id,true);
    });
    if(t.id==='point:south-gate-space')menu('space','forum');
    if(t.kind==='CLUB')menu('clubs');
    if(t.kind==='SEAT'&&near===t.id)button(tr('sit'),()=>{sitting=true;progress(data,j,'sit:'+s.scene);stop();});
    if(t.kind==='CAT'&&near===t.id)button(tr('pet'),()=>{s.gesture='pet';stop();toast(title(t.id)+' ♡');});
    if(t.id==='point:tower'&&near===t.id)button(tr('record'),()=>{progress(data,j,'observe:'+t.id);stop();});
    if(t.id==='point:lake'&&near===t.id)button(tr('record'),()=>{
      progress(data,j,'observe:'+t.id);const key=j.sky===2?'night-walk':'lake-observer';if(!j.stamps.includes(key))j.stamps.push(key);stop();toast(tr('passport'));
    });
    for(const id of t.doors||[])if(id!==t.id)button(title(id),()=>show(id),true);
    if(t.kind==='NPC'){
      const ids=[t.id,...Object.keys(data.aliases).filter(k=>data.aliases[k]===t.id)].map(k=>k.slice(4));
      for(const a of targets)if(a.resource?.npcs?.split('|').some(k=>ids.includes(k)))button(title(a.id),()=>show(a.id),true);
      menu('resources');
    }
  }
  function letters(k:string){
    const P=window.CampusPost;
    const selected=data.letters.guides.find(g=>g.slug===k);
    const {reading,controls}=P.layout(body,{current:selected?.slug,detail:!!selected,online:false,state:'offline',
      select:g=>g?show(g.slug):back()});
    const local=['127.0.0.1','localhost','[::1]'].includes(location.hostname);
    const endpoint=local&&location.protocol==='http:'?'http://127.0.0.1:8080/#notices':data.services.notices;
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
  function show(k:string,replace=false,repaint=false){
    if(!replace&&page!==k)capture();clear();page=k;if(!replace)stack.push(k);
    document.documentElement.lang=L.locale(j.lang);
    const target=data.targets[k];
    const mail=k==='news'||k.startsWith('guide.');
    dialog.classList.toggle('wc-native',mail);dialog.dataset.page=k;
    document.querySelector('h1')!.textContent=mail?L.t('letters.title'):target?title(k):tr(k);
    document.querySelector('#close')!.textContent=stack.length>1?'‹ '+tr('back'):'×';
    document.querySelector('#close')!.setAttribute('aria-label',tr('close'));
    body.replaceChildren();
    if(mail)letters(k);
    else if(target)detail(target,repaint);
    else switch(k){
      case 'boot':line(tr('help'));menu('start','language','choose','map','resources','community');break;
      case 'today':line(tr('help'));menu('go','news','sky','scene','picture','diary','studio','settings');break;
      case 'map':map();list(t=>'x'in t);break;
      case 'journal':menu('saved','diary','passport','tasks','choose');break;
      case 'saved':list(t=>j.saved.includes(t.id));break;
      case 'resources':menu('study','clubs');list(t=>['RESOURCE','PLACE'].includes(t.kind));break;
      case 'study':list(t=>t.id.startsWith('study:'));break;
      case 'clubs':list(t=>t.kind==='CLUB');break;
      case 'community':line(tr('online'));menu('space','forum','channels','profile','clubs','ask','events');break;
      case 'me':case 'settings':menu('choose','language','sky','scene','music','quiet','reset','profile','import');break;
      case 'studio':{
        line(L.t('ui.copy.movetip'));line(L.t(s.stroll?'ui.copy.modeWalk':'ui.copy.modeFast'));
        button(tr(s.stroll?'commute':'stroll'),()=>{s.stroll=!s.stroll;stop();toast(L.t(s.stroll?'ui.copy.modeWalk':'ui.copy.modeFast'));});
        button(tr(s.closeup?'returnView':'closeup'),()=>{s.closeup=!s.closeup;stop();});
        const preview=(key:string)=>{
          s.demo=key;s.closeup=!!key;
          if(camera)Object.assign(camera.cast.stride,{elapsed:0,yaw:0,requested:''});
          stop();
        };
        button(tr('cancelPose'),()=>preview(''));
        for(const pack of ['clips','catClips']){
          if(pack==='catClips')line(L.t('ui.copy.catMotion'));
          for(const key of Object.keys(data.cast[pack]))button(L.t('cast.'+key),()=>preview(key));
        }
        break;
      }
      case 'choose':
        for(const [id,name] of Object.entries(data.avatars)){
          const b=button(L.t('ui.avatar.'+id),()=>{j.avatar=id;stop();});
          const image=new Image();image.alt='';image.src='pack/'+id+'.png';b.prepend(image);
        }break;
      case 'passport':line(j.stamps.map(k=>data.stamps[k]?.[j.lang]||k).join('\n')||tr('empty'));break;
      case 'tasks':for(const task of data.tasks){line(task[j.lang]);
        const next=task.steps.find(([key])=>!j.progress.includes(task.id+'/'+key));
        if(!j.progress.includes(task.id))button(tr('accept'),()=>{j.progress.push(task.id);save();show(k,true);});
        else line(next?next[j.lang==='zh'?1:2]:tr('done'));
        for(const id of task.ids)button(title(id),()=>show(id));}break;
      case 'diary':{
        const note=document.createElement('input'),day=document.createElement('input');day.type='date';note.maxLength=240;
        note.placeholder=tr('note');note.ariaLabel=tr('note');day.ariaLabel=tr('today');body.append(day,note);
        button(tr('plan'),()=>{if(note.value.trim()&&j.plans.length<500){if(near.startsWith('seat:library-')||['facility:library-booking','npc:innovation-project'].includes(near))progress(data,j,'plan:study');
          j.plans.push((day.value+' '+note.value).trim());snapshot.delete(k);save();show(k,true);}});
        for(const [i,text] of j.plans.entries())button(text,()=>{j.plans[i]=text.startsWith('✓ ')?text.slice(2):'✓ '+text;save();show(k,true);},true);
        break;
      }
      case 'import':{
        const input=document.createElement('input');input.type='file';input.accept='.json';body.append(input);
        input.onchange=async()=>{
          try{
            const f=input.files![0];if(!f||f.size>2000000||recovered.blocked)throw Error();
            const v=JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(await f.arrayBuffer()));if(!valid(s,v))throw Error();
            line(L.t('ui.import.preview',{scene:v.scene==='campus'?tr('map'):title(v.last),avatar:L.t('ui.avatar.'+v.avatar),saved:v.saved.length,plans:v.plans.length}));
            button(tr('import'),()=>{Object.assign(j,v,{lang:L.state.lang});apply();stop();});
            input.disabled=true;
          }catch{line(tr('error'));}
        };break;
      }
      default:line(tr('locked'));
    }
    if(!dialog.open)dialog.showModal();
    dialog.scrollTop=0;
    recover();
  }
  function action(k:string){
    if(Object.hasOwn(data.services,k)){save();window.open(data.services[k],'_blank','noopener,noreferrer');return;}
    if(Object.hasOwn(data.links,k)){openLink(k);return;}
    switch(k){
      case 'language':L.toggle();break;
      case 'start':case 'go':stop();sound();break;
      case 'interact':if(near)show(near);break;
      case 'sky':j.sky=(j.sky+1)%4;stop();break;
      case 'scene':j.view=(j.view+1)%4;stop();break;
      case 'quiet':j.quiet=!j.quiet;stop();break;
      case 'music':j.music=!j.music;sound();stop();break;
      case 'reset':Object.assign(s,{x:data.spawn.x,y:data.spawn.y,scene:'campus',last:'',lock:'',portal:false});stop();sound();break;
      case 'picture':if(camera){stop();camera.draw(0,false);canvas.toBlob(blob=>{
        if(!blob)return;const a=document.createElement('a');a.href=URL.createObjectURL(blob);a.download='DKU-'+Date.now()+'.png';a.click();setTimeout(()=>URL.revokeObjectURL(a.href),1000);
      });}break;
      default:show(k);
    }
  }
  dialog.oncancel=e=>{e.preventDefault();back();};
  document.querySelector('#close')!.onclick=back;
  const shortcuts={F7:'studio',KeyQ:'interact',KeyB:'music',KeyN:'sky',Tab:'map',KeyR:'resources',F8:'scene',F2:'picture'};
  window.addEventListener('keydown',e=>{
    if(e.isComposing||e.keyCode===229||dialog.open||e.metaKey||e.altKey||e.ctrlKey)return;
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
  for(const b of document.querySelectorAll<HTMLButtonElement>('[data-move]')){
    b.onpointerdown=e=>{b.setPointerCapture(e.pointerId);keys.add(b.dataset.move!);};
    b.onlostpointercapture=()=>keys.delete(b.dataset.move!);
  }
  canvas.onwheel=e=>{e.preventDefault();camera?.zoom(Math.exp(-e.deltaY*.001),e.clientX,e.clientY);};
  const pointers=new Map<number,PointerEvent>();
  canvas.onpointerdown=e=>{pointers.set(e.pointerId,e);canvas.setPointerCapture(e.pointerId);};
  canvas.onlostpointercapture=e=>pointers.delete(e.pointerId);
  canvas.onpointermove=e=>{
    if(!pointers.has(e.pointerId))return;
    const other=[...pointers.values()].find(p=>p.pointerId!==e.pointerId);
    if(other){
      const dist=p=>Math.hypot(other.clientX-p.clientX,other.clientY-p.clientY);
      const old=dist(pointers.get(e.pointerId));if(old>1)camera?.zoom(dist(e)/old,(other.clientX+e.clientX)/2,(other.clientY+e.clientY)/2);
    }
    pointers.set(e.pointerId,e);
  };
  canvas.onwebglcontextlost=e=>{e.preventDefault();clear();save();paused=true;show('resources');};
  canvas.onwebglcontextrestored=()=>location.reload();
  const held=(a:string,b:string)=>Number(keys.has(a)||keys.has(b));
  let prev=performance.now(),acc=0,lastSave=0;
  function frame(now:number){
    const dt=Math.max(0,Math.min(.12,(now-prev)/1000));prev=now;
    const x=held('KeyD','ArrowRight')-held('KeyA','ArrowLeft'),y=held('KeyS','ArrowDown')-held('KeyW','ArrowUp');
    moving=!!(x||y)&&!dialog.open&&!paused&&!document.hidden&&!!camera;
    let advanced=0;
    if(moving){
      sitting=false;acc+=dt;
      while(acc>=1/60){
        acc-=1/60;advanced+=1/60;
        const event=s.step(x,y,!!held('ShiftLeft','ShiftRight'));
        if(event){progress(data,j,'enter:'+s.scene);save();if(event.startsWith('point:'))show('community');else sound();break;}
      }
    }else acc=0;
    if(now-lastSave>5000){save();lastSave=now;}
    near=s.nearest();
    hud.update((hidden||dialog.open?0:1)|(j.sky===2?2:0)|(near?4:0)|(j.lang==='en'?8:0)|(moving?16:0)|(j.quiet?32:0));
    const dest=destination();
    const info=[recovered.blocked?tr('error'):'',paused?tr('gpu'):loading?'DKU ONLINE …':'',s.scene==='campus'?'':tr('indoor'),
      near?('Q · '+title(near)):'',dest?L.t('ui.location.distance',{place:title(j.marker),meters:Math.round(Math.hypot(dest.x-s.x,dest.y-s.y)/data.meterScale)}):'',ready&&!moving&&!near?tr('offline'):''].filter(Boolean).join('\n');
    head.hidden=hidden||!info;if(head.textContent!==info)head.textContent=info;
    s.focus=dialog.open&&page===near?page:'';
    if(camera&&!paused&&!document.hidden&&(!moving||advanced>0))camera.draw(moving?advanced:dialog.open&&!s.focus?0:dt,moving,sitting);
    requestAnimationFrame(frame);
  }
  const switcher=document.querySelector<HTMLButtonElement>('#language')!;
  switcher.onclick=L.toggle;
  L.on(lang=>{
    j.lang=lang;document.title=L.t('ui.title');
    switcher.textContent=lang==='zh'?'English':'简体中文';
    switcher.title=tr('language');
    for(const [id,dir] of Object.entries({KeyW:'up',KeyS:'down',KeyA:'left',KeyD:'right'}))
      document.querySelector('[data-move="'+id+'"]')!.setAttribute('aria-label',L.t('ui.direction.'+dir));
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
  show(id||(location.hash==='#notices'?'news':'boot'));requestAnimationFrame(frame);
  if('serviceWorker'in navigator)navigator.serviceWorker.register('sw.js').then(()=>navigator.serviceWorker.ready).then(reg=>{
    const channel=new MessageChannel();
    channel.port1.onmessage=e=>{ready=e.data===true;channel.port1.close();};
    reg.active?.postMessage('check',[channel.port2]);
  }).catch(()=>{});
  try{camera=await (await import('./view.mjs')).view(canvas,s,j);}
  catch(err){console.error(err);paused=true;line(tr('gpu'));menu('map','resources');}
  loading=false;
}
start().catch(e=>{console.error(e);head.textContent=L.t('ui.state.packError');});
