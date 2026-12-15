import {me,el,link,row,button,api,date,say,input} from '../ui.js';
import {nav,box,day,hh,local,shift,stamp,formatDay,options,library,toggle,atlas,placeName,threadLine} from './tools.js';
import {calendarText} from './ical.js';
const en=()=>CampusLocale.state.lang==='en';
export const L=k=>CampusLocale.t('campus.'+k);
const pick=a=>a[Number(en())],btn=(k,fn)=>button(L(k),fn),P=t=>el('p',t),H=t=>el('h2',t),hint=t=>el('small',t);
const outside=(label,href)=>Object.assign(el('a',label,'action'),{href,target:'_blank',rel:'noopener noreferrer'});
const walk=id=>outside('↗ '+L('go'),'/native/index.html?target='+encodeURIComponent(id));
const title=id=>CampusLocale.t('target.'+id+'.title');
const today=()=>day(new Date().toISOString());
const submit=(f,label,fn)=>{
 const b=el('button',label,'primary');b.type='submit';f.append(b);
 f.onsubmit=async e=>{e.preventDefault();if(b.disabled)return;b.disabled=true;try{await fn(Object.fromEntries(new FormData(f)));}catch(x){say(x.message);}finally{b.disabled=false;}};
};
export function dock(){
 const a=box('leafStrip');
 for(const [k,id] of [['guide','services'],['study','study'],['agenda','agenda'],['directory','search?kind=CLUB'],['mine','following'],['desk','organize'],['moderate','reports']])a.append(nav(L(k),id));
 a.prepend(Object.assign(el('a','✧ '+L('orbit'),'action'),{href:'/social.html?tab=space'}));
 return a;
}
function hero(name,lead){
 const a=box('lifeHero',hint('DKU   /   '+L('clock')),el('h1',name),P(lead));
 return a;
}
async function guides(view,ctx){
 const url='/journal/services.json';
 let items,offline=false;
 try{
   const response=await fetch(url);
   if(!response.ok)throw Error();
   items=await response.clone().json();
   if('caches' in window)await caches.open('public-guide-15').then(c=>c.put(url,response)).catch(()=>{});
 }catch{
   const saved='caches' in window&&await caches.match(url,{cacheName:'public-guide-15'});
   if(!saved)throw Error(L('offline'));
   items=await saved.json();offline=true;
 }
 const lib=offline?{marks:[]}:await library(),at=ctx.id||'resource:study-spaces',g=items[at];
 if(!g)throw Error(L('empty'));
 const a=box('lifeCard'),b=box('lifeCard directoryList'),wrap=box('lifeCols',a,b);
 view.append(hero(L('guide'),L('intent')),wrap);
 const q=input(b,L('lookup'),'q','','search');
 const list=box('list');b.append(list);
 function show(){
   list.replaceChildren();
   const sorted=Object.entries(items).sort(([,x],[,y])=>Number(y.featured)-Number(x.featured));
   for(const [key,v] of sorted)if([key,...v.title,...v.purpose].join(' ').toLowerCase().includes(q.value.trim().toLowerCase()))
     list.append(nav(pick(v.title),'services/'+key,key===at?'action primary':'action'));
   if(!list.children.length)list.append(P(L('empty')));
 }
 q.oninput=show;show();
 const status=CampusLocale.t('life.'+g.status);
 a.append(hint('№ '+String(Object.keys(items).indexOf(at)+1).padStart(2,'0')+'   /   56  ·  '+status),H(pick(g.title)),P(pick(g.purpose)));
 const steps=el('ol');for(const x of pick(g.steps))steps.append(el('li',x));a.append(steps);
 const fast=outside('↗ '+new URL(g.url).hostname,g.url);
 if(at==='resource:study-spaces')a.append(nav(L('study'),'study','action primary'));else fast.classList.add('primary');
 if(offline)a.append(P(L('offline')),walk(g.anchor||at));
 else a.append(row(fast,walk(g.anchor||at),toggle(ctx,at,lib.marks.some(x=>x.target===at))),nav(L('ask'),'ask?place='+at));
 a.append(P(L('info')+g.checked+' · v'+g.version),hint(CampusLocale.t('life.unknown')));
 if(g.status!=='public'||Date.now()-Date.parse(g.checked)>90*86400000)a.append(P(L('stale')));
 a.append(row(outside(L('src')+' · '+new URL(g.source).hostname,g.source),
   button(L('copy'),async()=>{await navigator.clipboard.writeText(g.url);say(L('copied'));}),
   button(L('fix'),ctx.guarded(async()=>{const reason=prompt(L('reason'));if(reason){await api('feedback','PUT',{target:at,version:g.version,reason});say(L('sent'));}}))));
}
const places=[
 ['study:lib-open-tables','3F / 4F','quiet',0,0],
 ['study:lib-1124','1F','group',2,4],
 ['study:lib-2008','2F','group',4,6]
];
async function study(view,ctx){
 const lib=await library(),bundle=box('lifeCard'),cards=box('studyRow'),comparison=box('lifeCard');
 view.append(hero(L('study'),L('scope')),bundle,cards,comparison);
 const quiet=L('quiet'),group=L('group'),all=L('all');
 const strip=box('lifeFilter');bundle.append(strip);
 const use=options(strip,L('need'),'use',[['',all],['quiet',quiet],['group',group]]);
 const floor=options(strip,L('floor'),'floor',[['',all],...places.map(r=>[r[1],r[1]])]);
 const more=el('details');more.append(el('summary',L('more')));strip.append(more);
 const n=input(more,L('count'),'count','','number');n.min=1;n.max=30;
 const keep=input(more,L('keep'),'unknown',true,'checkbox');
 const key='life.study.'+(me.id||0);let old={};
 try{old=JSON.parse(sessionStorage.getItem(key)||'{}');}catch{}
 use.value=old.use||'';floor.value=old.floor||'';n.value=old.n||'';keep.checked=old.keep!==false;
 const checked=new Set(old.ids||[]);
 const cap=r=>r[3]?r[3]+'–'+r[4]:L('unknown'),type=r=>r[3]?'EMS':L('openSeat');
 function render(){
   cards.replaceChildren();comparison.replaceChildren();
   for(const r of places){
    const [id,loc,kind,lo,hi]=r;
    if(use.value&&kind!==use.value||floor.value&&floor.value!==loc||!lo&&!keep.checked||lo&&n.value&&(n.value<lo||n.value>hi))continue;
    const c=box('lifeCard',hint(loc+' · '+(lo?group:quiet)),H(title(id)),P(L('cap')+'  '+cap(r)+'   /   '+type(r)));
    const boxCheck=input(c,L('compare'),'compare',checked.has(id),'checkbox');
    boxCheck.onchange=()=>{if(boxCheck.checked)checked.add(id);else checked.delete(id);render();};
    c.append(row(toggle(ctx,id,lib.marks.some(x=>x.target===id)),walk('door:library-east-1ujcrvu')),nav(L('plan'),'agenda?space='+id,'action primary'));
    const url=lo?'https://dukekunshan.emscloudservice.com/web/BrowseForSpace.aspx':'https://library.dukekunshan.edu.cn/library-spaces/';
    c.append(outside('↗ '+new URL(url).hostname,url));cards.append(c);
   }
   if(!cards.children.length)cards.append(P(L('empty')));
   comparison.hidden=!checked.size;
   if(checked.size){
    comparison.append(H(L('compare')+'   '+checked.size+' / 3'));
    const table=el('table');comparison.append(table);
    for(const [label,value] of [[L('study'),r=>title(r[0])],[L('floor'),r=>r[1]],[L('cap'),cap],[L('method'),type]]){
     const tr=el('tr');tr.append(el('th',label));
     for(const r of places.filter(r=>checked.has(r[0])))tr.append(el('td',value(r)));table.append(tr);
    }
    comparison.append(button(L('clear'),()=>{checked.clear();render();}));
   }
   try{sessionStorage.setItem(key,JSON.stringify({use:use.value,floor:floor.value,n:n.value,keep:keep.checked,ids:[...checked]}));}catch{}
 }
 strip.oninput=render;render();
 view.append(row(nav(L('guide'),'services/resource:study-spaces'),outside('Library · library.dukekunshan.edu.cn','https://library.dukekunshan.edu.cn/library-spaces/')));
}
function download(text,file,type){
 const url=URL.createObjectURL(new Blob([text],{type}));
 const a=Object.assign(el('a'),{href:url,download:file});a.click();setTimeout(()=>URL.revokeObjectURL(url),30000);
}
function alarmForm(side,item){
 const minutes=input(side,L('alert'),'minutes',15,'number');minutes.min=0;minutes.max=10080;
 side.append(btn('set',async()=>{await api('agenda/alarm','POST',{target:item.target_key,revision:item.revision,action:'set',minutes:+minutes.value});say(L('savedAlarm'));}));
}
function conflicts(all,item){
 const end=x=>x.ends_at?Date.parse(x.ends_at):Date.parse(x.starts_at)+1;
 return all.filter(x=>x!==item&&!x.cancelled&&!item.cancelled&&end(x)>Date.parse(item.starts_at)&&end(item)>Date.parse(x.starts_at));
}
const guestKey='dku.agenda15.guest';
async function agenda(view,ctx){
 const requested=ctx.id||today(),active=/^\d{4}-\d\d-\d\d$/.test(requested)?requested:today();
 const month=active.slice(0,7)+'-01',from=shift(month,-(new Date(month).getUTCDay()+6)%7),to=shift(from,42);
 let data={plans:[],events:[],changes:[],alarms:[],settings:{}};
 if(me.id)data=await api('agenda?from='+from+'&to='+to);
 else try{data.plans=JSON.parse(localStorage.getItem(guestKey)||'[]');}catch{}
 const all=[...data.plans,...data.events].sort((a,b)=>Date.parse(a.starts_at)-Date.parse(b.starts_at));
 const listFor=d=>all.filter(x=>day(x.starts_at)<=d&&(x.ends_at?Date.parse(x.ends_at)>Date.parse(d+'T00:00:00+08:00'):day(x.starts_at)===d));
 const calendar=box('lifeCard'),stream=box('lifeCard'),side=box('lifeCard'),grid=box('agendaGrid',calendar,stream,side);
 view.append(hero(L('agenda'),me.id?L('notify'):L('guest')),grid);
 const monthAfter=shift(month,32).slice(0,7)+'-01';
 calendar.append(row(nav('‹','agenda/'+shift(month,-1)),H(month.slice(0,7)),nav('›','agenda/'+monthAfter)),nav(L('today'),'agenda/'+today()));
 const days=box('lifeDays');calendar.append(days);
 for(const name of (en()?['Mo','Tu','We','Th','Fr','Sa','Su']:L('week').split('')))days.append(hint(name));
 const save=async x=>{
   if(me.id)return api('agenda/plan','POST',{...x,clientId:x.clientId||crypto.randomUUID()});
   const items=data.plans.filter(y=>y.id!==x.id);
   if(!x.removed){const id=x.id||crypto.randomUUID();items.push({...x,id,target_key:'p:'+id,revision:(x.revision||0)+1});}
   localStorage.setItem(guestKey,JSON.stringify(items));
 };
 async function move(x,d){
   if(!x||!x.target_key.startsWith('p:'))return;
   const delta=Date.parse(d)-Date.parse(day(x.starts_at));
   await save({...x,starts_at:new Date(Date.parse(x.starts_at)+delta).toISOString(),ends_at:new Date(Date.parse(x.ends_at)+delta).toISOString()});
   if(active===d)await ctx.render();else location.hash='agenda/'+d;
 }
 for(let i=0;i<42;i++){
   const d=shift(from,i),a=nav(d.slice(8),'agenda/'+d,'dayCell');
   if(d===active)a.setAttribute('aria-current','date');
   if(listFor(d).length)a.classList.add('marked');
   if(d.slice(0,7)!==month.slice(0,7))a.classList.add('dim');
   if(Math.floor(i/7)!==Math.floor((Date.parse(active)-Date.parse(from))/604800000))a.classList.add('away');
   a.ondragover=e=>e.preventDefault();a.ondrop=e=>{e.preventDefault();move(data.plans.find(x=>x.target_key===e.dataTransfer.getData('text/plain')),d).catch(x=>say(x.message));};days.append(a);
 }
 const chosen=new Set();
 function edit(item){
   const f=el('form');f.dataset.editPlan=item?.target_key||'';delete side.dataset.selectedPlan;side.replaceChildren(H(L('plan')),f);
   const space=places.find(r=>r[0]===ctx.params.space)?.[0]||'';
   input(f,L('title'),'title',item?.title||(space?title(space):'')).required=true;
   input(f,L('day'),'all_day',item?.all_day,'checkbox');
   input(f,L('start'),'start',local(item?.starts_at)||active+'T09:00','datetime-local').required=true;
   input(f,L('end'),'end',local(item?.ends_at)||active+'T10:00','datetime-local').required=true;
   input(f,L('note'),'note',item?.note,'textarea');
   const tokens=new Map();
   submit(f,L('save'),async d=>{
     const at=v=>stamp(d.all_day?v.slice(0,10)+'T00:00':v);
     let end=at(d.end);const start=at(d.start);
     if(d.all_day&&end===start)end=stamp(shift(d.start.slice(0,10),1)+'T00:00');
     if(!(Date.parse(end)>Date.parse(start))||!d.title.trim())throw Error(L('invalid'));
     const key=JSON.stringify(d);
     if(!tokens.has(key))tokens.set(key,crypto.randomUUID());
     await save({...item,clientId:tokens.get(key),title:d.title,all_day:!!d.all_day,starts_at:start,ends_at:end,note:d.note,target:item?.target||space});
     if(active===day(start)&&!space)await ctx.render();else location.hash='agenda/'+day(start);
   });
   if(item)side.append(btn('remove',async()=>{if(confirm(L('remove')+' · '+item.title)){await save({...item,removed:true});await ctx.render();}}));
 }
 function inspect(x){
   side.dataset.selectedPlan=x.target_key;
   side.replaceChildren(H(x.title),P(formatDay(day(x.starts_at))+' · '+(x.all_day?L('dayLabel'):hh(x.starts_at)+(x.ends_at?' → '+local(x.ends_at).replace('T',' '):''))));
   if(x.note)side.append(P(x.note));
   if(x.reason)side.append(P(x.reason));
   if(x.target_key.startsWith('p:')){const b=btn('edit',()=>edit(x));b.dataset.editItem='';side.append(row(b,btn('next',()=>move(x,shift(day(x.starts_at),1)))));}
   else side.append(nav(L('details'),'event/'+x.id));
   if(x.gate_id||x.target)side.append(walk(x.gate_id||x.target));
   for(const y of conflicts(all,x))side.append(button(L('clash')+' · '+y.title,()=>inspect(y)));
   if(me.id&&!x.cancelled&&Date.parse(x.ends_at||x.starts_at)>Date.now())alarmForm(side,x);
 }
 const add=btn('plan',()=>edit());add.dataset.newPlan='';stream.append(hint(L('clock')),H(formatDay(active)),add);
 for(const c of data.changes)stream.append(box('change15',nav((c.kind==='PROMOTION'?L('IN'):L('change'))+' · '+c.title+' · '+c.gate,'event/'+c.event_id),
     btn('seen',async()=>{await api('agenda/alarm','POST',{action:'read',event:c.event_id,revision:c.version});await ctx.render();})));
 for(const alarm of data.alarms){
   const due=Date.parse(alarm.fire_at)<=Date.parse(data.now);
   const node=box('change15',P((due&&!data.quiet&&!alarm.seen?'◉ ':'◷ ')+alarm.title+' · '+local(alarm.fire_at).replace('T',' ')));
   for(const action of ['seen','later','ack','cancel'])node.append(button(action==='cancel'?L('remove'):L(action),async()=>{
    await api('agenda/alarm','POST',{action,target:alarm.target,rev:alarm.rev});await ctx.render();
   }));
   stream.append(node);
 }
 const items=listFor(active);
 for(const x of items){
   const plan=x.target_key.startsWith('p:'),state=x.cancelled?L('CANCELLED'):plan?L('plan'):x.state&&x.state!=='LEFT'?L(x.state):L('star');
   const line=box('agendaLine',hint((x.all_day?'◯':hh(x.starts_at))+' · '+state+(x.saved?' ★':'')+(conflicts(all,x).length?' ⚠':'')),button(x.title,()=>inspect(x)));
   line.querySelector('button').dataset.selectPlan=x.target_key;
   if(x.gate)line.append(x.gate_id?nav(x.gate,'map/'+x.gate_id):P(x.gate));
   if(plan){line.draggable=true;line.ondragstart=e=>e.dataTransfer.setData('text/plain',x.target_key);}
   const check=input(line,L('export'),'export',false,'checkbox');
   check.onchange=()=>check.checked?chosen.add(x):chosen.delete(x);
   stream.append(line);
 }
 if(!items.length)stream.append(P(L('none')));
 if(!items.length||ctx.params.space)edit();else inspect(items.find(x=>!x.cancelled&&Date.parse(x.ends_at||x.starts_at)>Date.now())||items[0]);
 stream.append(button('↓ .ics',()=>{if(!chosen.size)throw Error(L('select'));download(calendarText([...chosen],me.id||'guest'),'campus.ics','text/calendar;charset=utf-8');}),
   hint(L('ical')));
 if(me.id){
   const f=el('form'),prefs=el('details');prefs.append(el('summary',L('quietHours')),f);calendar.append(prefs);
   for(const part of ['start','end']){const n=input(f,L(part),'q'+part,data.settings['quiet_'+part],'number');n.min=0;n.max=23;}
   submit(f,L('save'),async d=>{await api('agenda/alarm','POST',{action:'quiet',start:d.qstart,end:d.qend});await ctx.render();});
   prefs.append(hint(L('inapp')));
   const timer=setInterval(()=>{if(ctx.valid()&&!document.hidden&&!view.querySelector('form:focus-within')&&!chosen.size)ctx.render();},60000);ctx.dispose(()=>clearInterval(timer));
 }
}
export async function editEvent(f,add,channels,record,ctx){
 const linked=record.channel_id??ctx.params.channel;
 const list=channels.map(x=>[x.id,x.name]);
 if(me.role==='DEVELOPER'||ctx.id&&!record.channel_id)list.unshift(['',L('platform')]);
 const ch=options(f,L('channel'),'channel_id',list,linked??list[0]?.[0]);
 const scope=add(L('member'),'members_only',record.members_only,'checkbox');
 if(ctx.id){ch.disabled=true;scope.disabled=true;}
 const mode=options(f,L('mode'),'mode_name',[['DROPIN',L('walkin')],['EXTERNAL',L('outside')],['LIMITED',L('limit')]],record.mode_name||'DROPIN');
 const cap=add(L('seats'),'capacity',record.capacity,'number'),wait=add(L('queue'),'waitlist',record.waitlist,'checkbox');
 cap.min=1;cap.max=10000;
 function refresh(){
   cap.required=mode.value==='LIMITED';
   cap.parentNode.hidden=wait.parentNode.hidden=!cap.required;
   f.elements.signup_url.required=mode.value==='EXTERNAL';
   f.elements.signup_url.parentNode.hidden=!f.elements.signup_url.required;
   if(!f.elements.signup_url.required)f.elements.signup_url.value='';
 }
 mode.addEventListener('change',refresh);
 add(L('introZh'),'intro_zh',record.intro_zh,'textarea');
 add(L('introEn'),'intro_en',record.intro_en,'textarea');
 add(L('contact'),'contact',record.contact);
 add(L('access'),'access_note',record.access_note);
 add(L('url'),'online_url',record.online_url,'url');
 const file=add(L('cover'),'art','','file');file.accept='image/jpeg,image/png';
 add(L('alt'),'caption',record.cover_alt);add(L('license'),'license','');
 const preview=el('div','','change15');
 const who=options(f,L('preview'),'preview',[['guest',L('visitor')],['member',L('viewer')]]);
 f.append(preview);
 function render(){
   refresh();
   preview.textContent=who.value==='guest'&&scope.checked?L('member'):[ch.selectedOptions[0]?.textContent,mode.selectedOptions[0].textContent,f.elements[en()?'intro_en':'intro_zh'].value,f.elements.gate.value||L('gate')].filter(Boolean).join(' · ');
 }
 f.addEventListener('change',render);queueMicrotask(render);
}
async function imageBytes(file){
 if(!['image/jpeg','image/png'].includes(file.type)||file.size>3145728)throw Error(L('file'));
 const img=new Image(),url=URL.createObjectURL(file);
 try{
  img.src=url;await img.decode();
  if(img.naturalHeight>4096||img.naturalWidth>4096)throw Error('4096 px');
  const c=el('canvas');c.width=img.naturalWidth;c.height=img.naturalHeight;
  c.getContext('2d').drawImage(img,0,0);return c.toDataURL(file.type,.9).split(',')[1];
 }finally{URL.revokeObjectURL(url);}
}
export async function eventFields(f,values){
 const file=f.elements.art.files[0];
 delete values.art;delete values.preview;
 if(file)values.cover=await imageBytes(file);
 if(!values.gate?.trim())values.gate=L('gate');
 return values;
}
export async function eventTools(e,body,side,ctx){
 const intro=en()?e.intro_en||e.intro_zh:e.intro_zh||e.intro_en;
 if(e.cover_alt)body.prepend(Object.assign(el('img','','album15'),{src:'/api/events/'+e.id+'/cover',alt:e.cover_alt}));
 body.append(H(e.place+' · '+e.gate));
 if(intro)body.append(P(intro));
 if(e.contact)body.append(P(e.contact));
 body.append(hint(L('access')+' · '+(e.access_note||L('unknown'))));
 if(!e.cancelled&&e.online_url)body.append(outside(new URL(e.online_url).hostname,e.online_url));
 if(e.channel_id)body.append(nav(L('channel'),'channel/'+e.channel_id));
 if(e.gate_id)body.append(walk(e.gate_id));
 const a=box('change15',hint(L('notify')));
 if(e.mode_name==='LIMITED'){
  a.prepend(H(e.cancelled?L('CANCELLED'):e.ended?L('ended'):e.seat==='NONE'?L(e.availability):L(e.seat)));
  if(!e.ended&&!e.cancelled){
    const actions=['IN','WAIT'].includes(e.seat)?['confirm','leave']:e.availability==='full'&&!e.waitlist?[]:['join'];
    for(const op of actions){
      const clientId=crypto.randomUUID();
      a.append(button(op==='join'&&e.availability==='full'?L('queueUp'):L(op),async()=>{
        if(!me.id){ctx.login();return;}
        await api('events/'+e.id+'/enrol','POST',{revision:e.revision,clientId,action:op});await ctx.render();
      },op==='join'?'primary':''));
    }
  }
 }else if(e.signup_url)a.append(P('↗ '+new URL(e.signup_url).hostname+' · '+L('external')));
 a.append(nav(L('agenda'),'agenda/'+day(e.starts_at)));side.prepend(a);
 if(me.id&&!e.ended&&!e.cancelled){
  const d=day(e.starts_at),mine=await api('agenda?from='+d+'&to='+shift(day(e.ends_at||e.starts_at),1));
  for(const v of conflicts([...mine.plans,...mine.events].filter(x=>x.target_key!=='e:'+e.id),e))a.append(nav('⚠ '+v.title,'agenda/'+d));
 }
}
export async function club(view,ctx){
 const {clubs}=await api('organizations'),c=clubs.find(x=>x.club===ctx.id);
 const panel=box('lifeCard'),top=box('clubSeal',el('b',ctx.id.slice(5,8).toUpperCase()),hint(c?L('managed'):L('project')));
 panel.append(top,H(title(ctx.id)));
 if(c){
   if(c.closed)panel.append(H(L('closed')));
   const about=en()?c.about_en:c.about_zh;
   if(about)panel.append(P(about));
   if(c.channel_id){
    const id=c.channel_id,events=(await api('events?channel='+id)).sort((a,b)=>Date.parse(a.starts_at)-Date.parse(b.starts_at));
    const next=events.find(x=>!x.cancelled&&Date.parse(x.ends_at||x.starts_at)>Date.now());
    if(next&&!c.closed)panel.append(H(L('upcoming')),nav(next.title+' · '+date(next.starts_at),'event/'+next.id));
    panel.append(nav(L('discussion'),'channel/'+id));
    if(!c.closed){
     const lib=await library();panel.append(toggle(ctx,'channel:'+id,lib.subscriptions.some(x=>x.target==='channel:'+id),true),nav(L('ask'),'ask?channel='+id+'&place='+ctx.id));
    }
    const past=el('details');past.append(el('summary',L('history')));
    for(const e of events)past.append(nav(e.title+' · '+date(e.starts_at),'event/'+e.id));
    if(events.length)panel.append(past);
   }
   for(const photo of await api('organizations/'+ctx.id+'/album')){
     panel.append(Object.assign(el('img','','album15'),{alt:photo.caption,src:'/api/organizations/picture/'+photo.id}),hint(photo.license_note+' · '+day(photo.expires_at)));
   }
 }else panel.append(P(L('unclaimed')),walk('point:clubs'));
 panel.append(nav(L('desk'),'organize?club='+ctx.id));view.prepend(panel);
}
async function organize(view,ctx){
 view.append(hero(L('desk'),L('first')));
 if(!me.id){view.append(button(L('login'),()=>ctx.login()));return;}
 const [data,channels,items]=await Promise.all([api('organizations'),api('channels'),atlas()]);
 const mine=channels.filter(c=>c.owner_id===me.id&&!c.archived);
 const form=box('lifeCard'),desk=box('studyRow'),publish=box('lifeCard',H(L('publish'))),answer=box('lifeCard',H(L('questions'))),review=box('lifeCard',H(L('expires')));
 desk.append(publish,answer,review);view.append(desk,form);
 if(mine.length||me.role==='DEVELOPER')publish.append(nav(L('notice'),'notice-edit'),nav(L('event'),'event-edit'),nav(L('drafts'),'desk'));
 for(const q of await api('discussions?filter=open'))if(mine.some(x=>x.id===q.channel_id)||me.role==='DEVELOPER')threadLine(answer,q);
 for(const g of await api('discussions?filter=guide'))if((mine.some(x=>x.id===g.channel_id)||me.role==='DEVELOPER')&&Date.parse(g.due_at)<Date.now()+1209600000)threadLine(review,g);
 if(mine.length){
  const f=el('form');form.append(H(L('claim')),f);
  options(f,L('directory'),'club',Object.values(items).filter(v=>v.kind==='CLUB').map(v=>[v.id,placeName(v)]),ctx.params.club);
  options(f,L('channel'),'channel',mine.map(x=>[x.id,x.name]));
  input(f,L('proof'),'evidence').required=true;
  submit(f,L('submit'),async d=>{await api('organizations/claim','POST',d);await ctx.render();});
 }
 for(const req of data.requests){
  const line=box('change15',P(title(req.club)+' · #'+req.channel_id+' · '+req.evidence));
  if(me.role==='DEVELOPER')for(const approve of [true,false])line.append(button(approve?L('approve'):L('REJECTED'),async()=>{
    const reason=prompt(L('reason'));if(reason){await api('organizations/review','POST',{id:req.id,approve,reason});await ctx.render();}
  }));
  form.append(line);
 }
 for(const c of data.clubs.filter(c=>!c.closed&&(c.managing||c.offered||me.role==='DEVELOPER'))){
  const section=box('lifeCard',H(title(c.club)));view.append(section);
  const send=async(action,extra={})=>{
   const reason=prompt(L('reason'));if(!reason)return;
   await api('organizations/'+c.club+'/manage','POST',{action,revision:c.revision,reason,...extra});await ctx.render();
  };
  if(c.offered)section.append(button(L('accept'),()=>send('accept')));
  if(!c.managing&&me.role!=='DEVELOPER')continue;
  const members=await api('channels/'+c.channel_id);
  section.append(row(nav(L('event'),'event-edit?channel='+c.channel_id),nav(L('view'),'place/'+c.club)));
  const f=el('form');section.append(f);
  input(f,L('introZh'),'zh',c.about_zh,'textarea');
  input(f,L('introEn'),'en',c.about_en,'textarea');
  const prev=P('');f.oninput=()=>prev.textContent=f.elements[en()?'en':'zh'].value;f.append(prev);
  submit(f,L('save'),d=>send('edit',d));
  const gallery=el('details'),album=el('form');gallery.append(el('summary',L('album')),album);section.append(gallery);
  const files=input(album,L('photos'),'photos','','file');files.multiple=true;files.accept='image/png,image/jpeg';
  input(album,L('alt'),'caption').required=true;input(album,L('license'),'license').required=true;
  input(album,L('expiry'),'expires','','datetime-local').required=true;
  submit(album,L('submit'),async d=>{
    if(!files.files.length||files.files.length>4)throw Error('1–4');
    await send('album',{...d,expires:stamp(d.expires),photos:await Promise.all([...files.files].map(imageBytes))});
  });
  const next=options(section,L('successor'),'person',members.members.filter(x=>!x.removed&&x.id!==members.owner_id).map(x=>[x.id,x.nickname+' #'+x.id]));
  section.append(row(button(L('offer'),()=>send('offer',{account:next.value})),button(L('revoke'),()=>send('revoke')),
  button(L('archive'),()=>confirm(L('sure'))&&send('archive'))));
  if(me.role==='DEVELOPER')section.append(button(L('recover'),()=>send('recover',{account:next.value})));
 }
}
export async function report(id){
 const choices=['HARASSMENT','IMPERSONATION','DIRECTIONS','STALE','PRIVACY','SPAM','OTHER'];
 const index=prompt(choices.map((k,i)=>(i+1)+' · '+L(k)).join('\n'),'7');
 if(!index||!choices[+index-1])return;
 const reason=prompt(L('reason'));if(!reason)return;
 await api('entries/'+id+'/action','POST',{action:'report',category:choices[+index-1],reason});
 const receipt=(await api('reports')).find(x=>x.mine&&x.entry_id===id);
 say(L('receipt')+' #'+receipt?.id);
}
async function reports(view,ctx){
 view.append(hero(L('moderate'),L('review')));
 for(const t of await api('reports')){
  const card=box('lifeCard',hint('#'+t.id+' · '+L(t.category)+' · '+L(t.status)),P(t.reason),nav(L('original'),'entry/'+t.entry_id));
  const actions=t.mine?(['REJECTED','RESOLVED'].includes(t.status)?['APPEAL']:[]):['OPEN','REVIEW','APPEAL'].includes(t.status)?['REVIEW','RESOLVED','REJECTED']:[];
  for(const state of actions)card.append(button(L(state),async()=>{const reason=prompt(L('reason'));if(reason){await api('reports/'+t.id+'/resolve','POST',{state,revision:t.revision,reason});await ctx.render();}}));
  view.append(card);
 }
 for(const b of await api('blocks'))view.append(row(P(b.nickname),button(L('unblock'),async()=>{await api('blocks/'+b.id,'PUT',{blocked:false});await ctx.render();})));
}
async function following(view,ctx){
 view.append(hero(L('mine'),L('notify')),nav(L('channels'),'channels'));
 const lib=await library();
 for(const s of lib.subscriptions)view.append(row(nav(s.label,s.target==='platform'?'notices':s.target.replace(':','/')),toggle(ctx,s.target,true,true)));
 if(!lib.subscriptions.length)view.append(P(L('none')));
}
export async function life(view,ctx){
 watchLanguage(view,ctx);view.append(dock());
 if(!me.id&&['reports','following'].includes(ctx.type)){view.append(button(L('login'),()=>ctx.login()));return;}
 await ({services:guides,study,agenda,organize,reports,following})[ctx.type](view,ctx);
}

// Bind the dynamic parts of the life pages, including the selected date and editor.
// Keep input values in this render only. Never put signed-in drafts in Web Storage.
function watchLanguage(view,ctx){
 const owner=me.id,lang=CampusLocale.state.lang;
 const refresh=async()=>{
  if(!ctx.valid()||owner!==me.id||lang===CampusLocale.state.lang||!view.isConnected)return;
  const fields=root=>Array.from(root.querySelectorAll('input[name],select[name],textarea[name]'));
  const draft=fields(view).map(x=>({name:x.name,type:x.type,value:x.value,checked:x.checked,files:x.files}));
  const details=[...view.querySelectorAll('details')].map(x=>x.open);
  const editing=view.querySelector('[data-edit-plan]')?.dataset.editPlan;
  const selected=view.querySelector('[data-selected-plan]')?.dataset.selectedPlan;
  const y=window.scrollY;
  await ctx.render();
  if(owner!==me.id||location.hash.slice(1)!==ctx.current)return;
  const target=document.querySelector('#page');
  if(editing!==undefined||selected!==undefined){
    const key=editing??selected;
    const list=Array.from(target.querySelectorAll('[data-select-plan]'));
    if(key)list.find(x=>x.dataset.selectPlan===key)?.click();
    if(editing!==undefined)target.querySelector(key?'[data-edit-item]':'[data-new-plan]')?.click();
  }
  const current=fields(target);
  if(current.length!==draft.length||!current.every((x,i)=>x.name===draft[i].name&&x.type===draft[i].type))return;
  current.forEach((x,i)=>{
    const d=draft[i];
    if(x.type==='file'){if(d.files?.length)x.files=d.files;}
    else if(x.type==='checkbox'){x.checked=d.checked;if(x.name==='export')x.dispatchEvent(new Event('change'));}
    else if(x.name!=='title'||d.value)x.value=d.value;
  });
  target.querySelectorAll('details').forEach((x,i)=>x.open=details[i]||false);
  target.querySelector('.directoryList input[type=search]')?.dispatchEvent(new Event('input'));
  window.scrollTo(0,y);
 };
 window.addEventListener('campus-language',refresh);
 ctx.dispose(()=>window.removeEventListener('campus-language',refresh));
}
