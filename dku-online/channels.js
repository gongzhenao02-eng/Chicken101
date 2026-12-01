'use strict';
const $=s=>document.querySelector(s);
const esc=x=>String(x??'').replace(/[&<>"']/g,s=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[s]));
const load=(k,d)=>{try{return JSON.parse(localStorage.getItem(k))??d}catch{return d}};
const save=(k,v)=>{try{localStorage.setItem(k,JSON.stringify(v));return true}catch{return false}};
const paths={menu:'M4 6h16M4 12h16M4 18h16',chevron:'m6 9 6 6 6-6',campus:'M2 10 12 4l10 6-10 6-10-6Zm4 3v5c4 3 8 3 12 0v-5m4-3v7',studio:'M9 10H5m2-2v4m7-2h.1m3 2h.1M5 6h14l2 9q.5 4-3 3l-3-3H9l-3 3q-3.5 1-3-3l2-9Z',study:'M12 6v14m0-14C9 3 5 3 2 4v14c4-1 7 0 10 2 3-2 6-3 10-2V4c-3-1-7-1-10 2Z',sports:'M8 17 4 21l-2-2 4-4m1 1C3 12 6 7 9 5q5-4 9 0t0 9q-4 5-9 3Zm1-9 7 8',hash:'M5 9h15M4 15h15m-9-12L7 21m10-18-3 18',voice:'M4 9h4l5-4v14l-5-4H4Zm12 0a4 4 0 0 1 0 6m3-9a8 8 0 0 1 0 12',chat:'M4 5h16v12H9l-5 4Z',people:'M15 19v-2q0-3-4-3H7q-4 0-4 3v2m18 0v-2q0-3-3-3m-6-6a3 3 0 1 1-6 0 3 3 0 0 1 6 0m4-3a3 3 0 0 1 0 6',pin:'m15 3 6 6-3 1-3 3v4l-2 2-8-8 2-2h4l3-3ZM9 15l-6 6',search:'M19 11a8 8 0 1 1-16 0 8 8 0 0 1 16 0m-2 6 4 4',home:'M3 10l9-7 9 7v10h-6v-6H9v6H3Z',user:'M20 21v-2c0-3-4-4-8-4s-8 1-8 4v2m12-13a4 4 0 1 1-8 0 4 4 0 0 1 8 0',send:'M22 3 9 16m13-13-6 19-5-9-9-5Z',reply:'M9 5l-5 6 5 5m-5-5h10q6 0 6 7',smile:'M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0M8 14q4 5 8 0M8 9h.01M16 9h.01',close:'m6 6 12 12M18 6 6 18',calendar:'M4 6h16v15H4V6Zm0 5h16M8 3v6m8-6v6',compass:'M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0M16 8l-2 6-6 2 2-6Z'};
const icon=n=>'<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="'+paths[n]+'"/></svg>';
const action=(ico,n,label,extra='')=>'<button type="button" class="iconbtn" data-action="'+n+'" aria-label="'+label+'" title="'+label+'" '+extra+'>'+icon(ico)+'</button>';
const profile={name:'DKU Student',interests:['Game dev','Table tennis'],...load('dku-profile-v1',{})};
const old={joined:[],messages:{},notes:[],...load('dku-runway-v1',{})};
const state={log:{},reactions:{},read:[],unreadDM:{},arrival:[],close:['mei','alex','sam'],dms:['alex','mei'],...load('quad-channels-v1',{})};
const students={
 alex:{name:'Alex Chen',short:'Alex',initials:'AC',color:'#c5adff',bg:'#443565',status:'Prototyping in Godot',tags:['Game dev','Design'],bio:'Trading playtests and building small co-op games.',online:true},
 mei:{name:'Mei Chen',short:'Mei',initials:'MC',color:'#93ddff',bg:'#254e65',status:'At the Library',tags:['Study groups','Music'],bio:'Quiet study sprints, then good coffee.',online:true},
 sam:{name:'Sam Wang',short:'Sam',initials:'SW',color:'#90ebbe',bg:'#25553f',status:'Up for a rally',tags:['Table tennis','Study groups'],bio:'Always up for casual doubles and a study sprint.',online:true},
 lin:{name:'Lin Qiao',short:'Lin',initials:'LQ',color:'#f1b8d7',bg:'#583b59',status:'Sketching by the water',tags:['Photography','Design'],bio:'Usually drawing outside between classes.',online:true},
 jamie:{name:'Jamie Wu',short:'Jamie',initials:'JW',color:'#ffd19f',bg:'#624a34',status:'Offline',tags:['Music','Design'],bio:'Looking for a jam group and curious about sound design.',online:false},
 host:{name:'Quad Host',initials:'Q',color:'#a2ddff',bg:'#254b63',status:'Community guide',tags:[],bio:'Sample community guide.',online:true,badge:'HOST'},
 me:{name:profile.name,initials:String(profile.name).trim().split(/\s+/).slice(0,2).map(s=>Array.from(s)[0]).join('').toUpperCase()||'ME',color:'#c7e7ff',bg:'#315572',status:'Local demo',tags:profile.interests,online:true}
};
const given=['Avery','Yue','Mina','Rui','Hana','Ethan','Yiran','Noah','Anika','Jun','Elena','Kai','Sora','Yifan','Lena','Jia','Nico','Rachel','Ren'];
const family=['Zhang','Liu','Park','Li','Singh','Kim','Zhao','Mori','Wen','Tan','Khan','Xu','Diaz','He','Lu','Sun','Patel','Zhou','Song'];
const interests=['Robotics','Film club','Sketching','Piano','Volunteering','Running','Debate','Campus tours','Astronomy','Creative writing','Basketball','Data Science','Botany'];
const friendIds=['mei','alex','sam','lin','jamie'];
for(let i=0;i<95;i++){
 const id='friend-'+String(i+1).padStart(2,'0'), first=given[i%19], last=family[((i%19)*7+Math.floor(i/19)*3)%19], tag=interests[(i*7+Math.floor(i/17))%interests.length];
 students[id]={name:first+' '+last,short:first,initials:first[0]+last[0],color:'#b6edff',bg:'#294e68',tags:[tag],bio:'Interested in '+tag.toLowerCase()+' and meeting other students.',online:i%4!==0,status:i%4!==0?'Around campus':'Away'};
 friendIds.push(id);
}
const friendSet=new Set(friendIds);
state.close=[...new Set(Array.isArray(state.close)?state.close:[])].filter(id=>friendSet.has(id)).slice(0,4);
state.arrival=[...new Set(Array.isArray(state.arrival)?state.arrival:[])].filter(id=>friendSet.has(id));
const isClose=id=>state.close.includes(id);
const shells={pearl:'Moon Pearl',lagoon:'Lagoon',reef:'Coral',opal:'Violet Opal'};
const defaultShells={mei:'pearl',alex:'lagoon',sam:'reef'};
const shellKeys=Object.keys(shells);
state.bubbleStyles=Object.fromEntries(Object.entries(state.bubbleStyles||{}).filter(([id,style])=>friendSet.has(id)&&shellKeys.includes(style)));
function bubbleStyle(id){
 if(!isClose(id))return '';
 if(state.bubbleStyles[id])return state.bubbleStyles[id];
 if(defaultShells[id])return defaultShells[id];
 const others=state.close.filter(v=>!defaultShells[v]&&!state.bubbleStyles[v]);
 const free=shellKeys.filter(style=>!state.close.some(v=>defaultShells[v]===style||state.bubbleStyles[v]===style));
 return (free.length?free:shellKeys)[Math.max(0,others.indexOf(id))%(free.length||shellKeys.length)];
}
function paintShells(){
 for(const el of document.querySelectorAll('#bubble-field [data-person]')){
  const style=bubbleStyle(el.dataset.person);
  if(style)el.dataset.shell=style;else delete el.dataset.shell;
 }
}
const portrait=(id,lazy=false)=>friendSet.has(id)?'<img class="reef-avatar" src="./assets/avatars/'+id+'.svg" alt="" decoding="async" '+(lazy?'loading="lazy"':'')+' width="84" height="84">':esc(who(id).initials);
const eventList=[
 {id:'lib',title:'Prototype playtest',place:'Library Game Studio',time:'Sat · 3:00 pm',body:'Bring a rough build, or come try one.'},
 {id:'gym',title:'Friday Rally Club',place:'Sports Complex · 4F',time:'Fri · 6:30 pm',body:'Casual doubles. No partner needed.'},
 {id:'water',title:'Sketch by the water',place:'Water Pavilion',time:'Sun · 4:00 pm',body:'Bring a notebook or camera.'},
 {id:'community',title:'Calculus sprint',place:'Community Center',time:'Thu · 7:00 pm',body:'45 minutes of focus, then a coffee break.'}
];
const ch=(id,name,topic)=>({id,name,topic});
const communities={
 campus:{name:'DKU Campus',tag:'THE QUAD / DKU ONLINE',icon:'campus',members:['host','mei','alex','sam','lin','jamie'],groups:[
 ['Campus',ch('general','general','Campus-wide hangout'),ch('announcements','announcements','Updates from around campus'),ch('introductions','introductions','Say hello to your classmates')],
 ['Get involved',ch('events','clubs-and-events','Meetups, clubs, and campus activities'),ch('study-buddies','study-buddies','Find someone to study with'),ch('campus-map','campus-map','Build the campus map together')],
 ['Voice rooms',{...ch('commons','The Commons','Casual campus voice room'),voice:true,seed:['mei','sam']}]]},
 studio:{name:'Game Studio',tag:'MAKERS / DKU ONLINE',icon:'studio',members:['alex','lin','jamie'],groups:[
 ['Studio',ch('showcase','showcase','Share what you’re making'),ch('playtesting','playtesting','Trade feedback on early builds'),ch('find-teammates','find-teammates','Meet your next collaborator')],
 ['Voice rooms',{...ch('studio-voice','Playtest Room','Talk through a build'),voice:true,seed:['alex']}]]},
 study:{name:'Study Hall',tag:'LEARNING / DKU ONLINE',icon:'study',members:['mei','sam','lin'],groups:[
 ['Study rooms',ch('study-lounge','study-lounge','Find a study buddy or ask a question'),ch('math-help','math-help','Calculus, statistics, and everything in between')],
 ['Voice rooms',{...ch('quiet','Quiet Study','Co-study without distractions'),voice:true,seed:[]}]]},
 sports:{name:'Sports & Outdoors',tag:'PLAY / DKU ONLINE',icon:'sports',members:['sam','lin','jamie'],groups:[
 ['Sports',ch('rally','rally-club','Find a table tennis partner'),ch('outdoors','outdoors','Get outside after class')],
 ['Voice rooms',{...ch('sideline','The Sideline','Hang out before a game'),voice:true,seed:[]}]]},
 dm:{name:'Direct Messages',tag:'INBOX / DKU ONLINE',icon:'chat',members:[],groups:[]}
};
const specific={
 general:[['host','10:02','Welcome to The Quad! Pick a channel, introduce yourself, or find something to do after class.',{'👋':5,'💙':3}],['mei','10:08','Anyone around the Library later? I’m doing a calculus sprint before dinner.',{'🙌':2}],['sam','10:11','I’ll be there around 5. Also looking for a doubles partner for Friday. 🏓',{'🏓':3}],['alex','10:15','If you’re working on a game, bring a rough build to the studio this weekend. We can trade playtests.',{'🎮':4},'lib'],['lin','10:17','I’ll bring a camera. See you there!']],
 announcements:[['host','09:00','This is the campus noticeboard. For event sign-ups, visit #clubs-and-events.',{'💙':3}]],
 introductions:[['lin','09:12','Hey! I’m Lin. I usually sketch at the Water Pavilion after class.',{'👋':2}]],
 'campus-map':[['lin','10:12','I’m collecting building reference photos for the campus map. Which spots should we add first?',{'✨':2}]],
 'study-buddies':[['mei','10:20','Looking for a calculus study buddy. I’ll bring a few practice questions.','', 'community']],
 showcase:[['alex','10:18','I’m testing a modular rocket builder. If you get stuck when attaching a part, tell me exactly where.',{'🚀':4}],['lin','10:24','Happy to try it and send notes on what’s confusing from a first-time player’s view.']],
 playtesting:[['alex','10:28','Saturday is open for early builds. Join below if you want a spot.',{'🎮':3},'lib']],
 'find-teammates':[['lin','10:30','Anybody need a UI illustrator for a weekend prototype?']],
 'study-lounge':[['mei','09:48','Sign up for a quick study sprint at the Community Center.',{'📚':3},'community']],
 'math-help':[['sam','10:01','Anyone want to compare notes on the Fundamental Theorem of Calculus?']],
 rally:[['sam','10:06','Two tables on Friday. Come solo and we’ll match partners.',{'🏓':5},'gym']],
 outdoors:[['lin','10:10','I’m heading to the Water Pavilion on Sunday if anyone wants to join.',{'🌿':2},'water']]
};
let server='campus', current='general', draft={}, replying=null, voiceRoom=null, muted=true, noticeTimer;
const url=new URLSearchParams(location.search);
if(url.get('embed')==='space' && window.parent!==window){
 document.body.classList.add('from-space');
 const group=[...window.DKUSpace.groups,...window.DKUSpace.projects].find(g=>g.id===url.get('group') && !g.room);
 if(group){
  server='orbit'; current='orbit-'+group.id;
  const topic=group.layer==='circle'?'Private circle chat':group.layer==='club'?'Club chat':'Project chat';
  communities.orbit={name:group.name,tag:'SPACE / DKU ONLINE',icon:'chat',members:[],groups:[['Chat',ch(current,group.name,topic)]]};
 }else{
  const entry=[...window.DKUSpace.projects,...window.DKUSpace.official,...window.DKUSpace.groups].find(g=>g.room && g.server===url.get('server') && g.room===url.get('room'));
  if(entry){server=entry.server;current=entry.room}
 }
}
const groupChannels=id=>communities[id].groups.flatMap(g=>g.slice(1));
const who=id=>students[id]||students.host;
const isDM=id=>id.startsWith('dm-');
const unreadDM=id=>Number(state.unreadDM[id])||0;
const inboxCount=()=>state.dms.reduce((count,id)=>count+unreadDM(id),0);
const firstDM=()=>state.dms.find(id=>unreadDM(id))||state.dms[0]||'alex';
const unreadText=count=>count+' unread '+(count===1?'message':'messages');
const shortCount=count=>count>99?'99+':String(count);
function markDMRead(room){
 if(!isDM(room))return false;
 const id=room.slice(3);
 if(!unreadDM(id))return false;
 delete state.unreadDM[id];
 return true;
}
const demoMessages={
 alex:['I’ve got a new Rocket Builder build ready. Want to try it?','I’ll be in the Game Studio this afternoon if you want to trade playtests.'],
 mei:['I found a good practice problem for the calculus sprint. Want me to send it?','I grabbed a table by the Library entrance.'],
 sam:['We have one open spot for Friday doubles. Want in?','I can bring an extra paddle if you need one.'],
 lin:['I took a few reference shots for the campus map today.','Want to sketch by the Water Pavilion this weekend?'],
 jamie:['I made a short sound loop for the prototype. Want to hear it?','Do you know anyone who wants to join a campus jam?']
};
let demoStep=0, returnToPeople=false;
function receiveDM(from,body){
 if(!friendSet.has(from)||!body.trim())return;
 const room='dm-'+from;
 if(!state.dms.includes(from))state.dms.push(from);
 (state.log[room]??=[]).push({id:'in-'+Date.now().toString(36)+'-'+Math.random().toString(36).slice(2,8),student:from,time:clock(),body:body.trim()});
 const seeing=current===room&&!$('#conversation').inert&&$('#conversation').getClientRects().length>0;
 if(!seeing)state.unreadDM[from]=unreadDM(from)+1;
 if(!seeing)state.arrival=[from,...state.arrival.filter(id=>id!==from)];
 remember();renderNavigation();renderBubbles(from);
 if(seeing)renderContent('end');
 note('Demo message from '+who(from).name);
}
function simulateDM(){
 const list=[...$('#bubble-field').querySelectorAll('[data-person]')];
 if(!list.length)return note('Search for a friend first.');
 const ids=list.map(b=>b.dataset.person);
 const queue=[...new Set(['alex','lin','jamie','friend-26','friend-48','friend-77','friend-95',...ids])].filter(id=>ids.includes(id));
 const from=queue[demoStep++%queue.length];
 const options=demoMessages[from]||['Hi! Want to catch up after class?','I’d love to tell you about what I’m working on.'];
 receiveDM(from,options[(state.log['dm-'+from]||[]).filter(m=>m.student===from).length%options.length]);
}
const info=id=>isDM(id)?{id,name:who(id.slice(3)).name,topic:'Direct message',dm:true}:groupChannels(server).find(c=>c.id===id)||{id,name:id,topic:''};
const sig=({voice,dm})=>voice?'voice':dm?'chat':'hash';
const getEvent=id=>eventList.find(e=>e.id===id);
const joined=id=>old.joined.includes(id);
const clock=()=>new Intl.DateTimeFormat('en',{hour:'2-digit',minute:'2-digit',hour12:false}).format(new Date());
function note(msg){$('#notice').textContent=msg;$('#notice').hidden=false;clearTimeout(noticeTimer);noticeTimer=setTimeout(()=>$('#notice').hidden=true,2300)}
function remember(){if(!save('quad-channels-v1',state))note('Storage unavailable. Changes last until this page closes.')}
function avatar(id,online=false){const p=who(id);return '<span class="avatar '+(online&&p.online?'online':'')+'" aria-hidden="true" style="--avatar-bg:'+p.bg+';--avatar-fg:'+p.color+'">'+portrait(id)+'</span>'}
function entries(id){
 const person=isDM(id)?id.slice(3):null;
 const rows=person?[[person,'09:45',({alex:'Hey! What are you building?',mei:'Hey! What are you studying right now?',sam:'Hi! Up for a table tennis rally?',lin:'Want to sketch at the pavilion?',jamie:'Hey! Want to chat about music?'})[person]||'Hey! Nice to see you on The Quad.']]:specific[id]||[];
 const imported=person?(old.messages[person]||[]).map((body,i)=>({id:'legacy-'+person+i,student:'me',time:'Earlier',body})):id==='general'?old.notes.filter(p=>p&&typeof p.text==='string').map((p,i)=>({id:'legacy-note-'+i,student:'me',time:'Earlier',body:p.text})):id==='events'?eventList.flatMap(e=>(old.messages[e.id]||[]).map((body,i)=>({id:'legacy-'+e.id+i,student:'me',time:'Earlier',body:e.title+': '+body}))):[];
 return [...rows.map(([student,time,body,react,event],i)=>({id:id+'-sample-'+i,student,time,body,react,event})),...imported,...(state.log[id]||[])];
}
function eventBtn(e){return '<button type="button" class="cta '+(joined(e.id)?'':'primary')+'" aria-pressed="'+joined(e.id)+'" data-event="'+e.id+'">'+(joined(e.id)?'✓ Going':'RSVP')+'</button>'}
function eventCard(id){const e=getEvent(id);return e?'<div class="event-card"><span><strong>'+e.title+'</strong><span class="caption">'+e.time+' · '+e.place+'</span></span>'+eventBtn(e)+'</div>':''}
function renderMessage(m){
 const a=who(m.student),counts={...(m.react||{})}, mine=state.reactions[m.id]||[];
 for(const e of mine) counts[e]=(counts[e]||0)+1;
 const reactions=Object.entries(counts).filter(([,n])=>n).map(([e,n])=>'<button type="button" class="reaction" data-react="'+esc(e)+'" data-message="'+esc(m.id)+'" aria-label="React '+esc(e)+'" aria-pressed="'+mine.includes(e)+'">'+esc(e)+' <span>'+n+'</span></button>').join('');
 const referenced=m.reply?entries(current).find(r=>r.id===m.reply):null;
 return '<article class="message" id="msg-'+esc(m.id)+'">'+avatar(m.student)+'<div>'+(referenced?'<div class="reply-ref">'+esc(who(referenced.student).name+' · '+referenced.body)+'</div>':'')+'<header><strong style="--author:'+a.color+'">'+esc(a.name)+'</strong>'+(a.badge?'<span class="badge">'+a.badge+'</span>':'')+'<time>'+esc(m.time)+'</time></header><p>'+esc(m.body)+'</p>'+eventCard(m.event)+(reactions?'<div class="reactions">'+reactions+'</div>':'')+'</div><div class="msg-tools">'+action('reply','reply','Reply to '+esc(a.name),'data-message="'+esc(m.id)+'"')+action('smile','emoji','Add reaction to '+esc(a.name),'data-message="'+esc(m.id)+'"')+'</div></article>';
}
const unreadIds=['announcements','events','showcase','rally'];
const isUnread=id=>isDM(id)?unreadDM(id.slice(3))>0:unreadIds.includes(id)&&!state.read.includes(id);
function renderNavigation(){
 const count=inboxCount(), badge=$('.workspace-count');
 badge.hidden=!count;badge.textContent=count?shortCount(count):'';
 if(count)badge.setAttribute('aria-label',unreadText(count));
 else badge.removeAttribute('aria-label');
 const groups=[['campus','DKU Campus'],['studio','Game Studio'],['study','Study Hall'],['sports','Sports & Outdoors']];
 const railItem=([id,title])=>{
  const currentGroup=server===id;
  const n=id==='dm'?inboxCount():groupChannels(id).filter(c=>isUnread(c.id)).length;
  return '<button type="button" class="railbtn '+id+'" data-server="'+id+'" aria-label="'+esc(title)+'" '+(n?'aria-describedby="group-unread-'+id+'"':'')+' aria-current="'+currentGroup+'"><span class="rail-icon">'+icon(communities[id].icon)+'</span><span class="rail-label">'+esc(title)+'</span>'+(n?'<span class="rail-unread" aria-hidden="true">'+n+'</span><span class="sr-only" id="group-unread-'+id+'">'+(id==='dm'?unreadText(n):n+' unread '+(n===1?'room':'rooms'))+'</span>':'')+'</button>';
 };
 $('#rail').innerHTML='<div class="rail-brand">THE QUAD</div><div class="rail-heading">Groups</div>'+groups.map(railItem).join('')+'<div class="rail-heading shortcuts">Shortcuts</div>'+railItem(['dm','Inbox']);
 $('#quick-groups').innerHTML=[['campus','DKU Campus'],['studio','Game Studio'],['study','Study Hall'],['sports','Sports & Outdoors'],['dm','Inbox']].map(([id,label])=>'<button type="button" data-server="'+id+'" aria-current="'+(server===id)+'">' +esc(label)+(id==='dm'&&inboxCount()?'<span class="inbox-count" aria-label="'+unreadText(inboxCount())+'">'+shortCount(inboxCount())+'</span>':'')+'</button>').join('');
 const c=communities[server];
 const rooms=groupChannels(server);
 const counts=server==='dm'?state.dms.length+' conversations':rooms.filter(o=>!o.voice).length+' text · '+rooms.filter(o=>o.voice).length+' voice';
 $('#server-head').innerHTML='<div class="server-label"><strong>'+esc(c.name)+'</strong><small>'+counts+'</small></div>'+action('close','close-panels','Close rooms').replace('class="iconbtn"','class="iconbtn mobile"');
 const channel=o=>{
  const active=o.id===current, unread=isUnread(o.id), count=o.dm?unreadDM(o.id.slice(3)):0, topic=o.dm?'Direct message':o.topic;
  return '<button type="button" class="channel-link '+(unread?'unread':'')+'" aria-label="'+esc(o.name)+'" aria-current="'+active+'" '+(unread?'aria-describedby="unread-'+o.id+'"':'')+' data-room="'+o.id+'"><span class="room-icon">'+icon(sig(o))+'</span><span class="room-caption"><span class="room-title">'+esc(o.name)+'</span><small>'+esc(topic)+'</small></span>'+(unread?'<span class="room-new" aria-hidden="true">'+(count?shortCount(count):'New')+'</span><span class="sr-only" id="unread-'+o.id+'">'+(count?unreadText(count):'Unread messages')+'</span>':'')+'</button>'+((o.voice&&o.seed.length)?'<div class="voice-row">'+avatar(o.seed[0],'online')+esc(who(o.seed[0]).short)+(o.seed.length>1?' +'+(o.seed.length-1):'')+'</div>':'');
 };
 const list=$('#channel-list');
 const closed=[...list.querySelectorAll('details:not([open])')].map(el=>el.dataset.group);
 list.innerHTML=server==='dm'?'<div class="member-group">Direct messages</div>'+state.dms.filter(id=>students[id]&&id!=='me').map(id=>channel({...info('dm-'+id),id:'dm-'+id})).join('')+'<button type="button" class="channel-link" data-room="discover">'+icon('people')+'<span>Find people</span></button>':c.groups.map(([title,...items],i)=>'<details data-group="'+i+'" '+(!closed.includes(String(i))||items.some(r=>r.id===current)?'open':'')+'><summary>'+icon('chevron')+esc(title==='Campus'?'Text rooms':title==='Get involved'?'Activities & study':title)+'<span class="room-count">'+items.length+'</span></summary>'+items.map(channel).join('')+'</details>').join('');
 $('#identity').innerHTML=avatar('me',true)+'<span class="me-name"><strong>'+esc(profile.name)+'</strong><small>Local preview</small></span><a class="iconbtn" href="./profile.html" title="My profile" aria-label="My profile">'+icon('user')+'</a>';
 $('#voice-bar').hidden=!voiceRoom;
 if(voiceRoom)$('#voice-bar').innerHTML='<div><strong>Voice preview</strong><br>'+esc(voiceRoom.name)+'</div>'+action('close','leave-voice','Leave voice preview');
}
function showWorkspace(area,{focus=false}={}){
 const body=document.body;
 body.dataset.workspace=area;
 if(area==='people')arrangeReef();
 for(const b of document.querySelectorAll('[data-workspace-select]'))b.setAttribute('aria-pressed',String(b.dataset.workspaceSelect===area));
 const panel=area==='people'?$('#people'):$('#conversation');
 const skip=$('.skip');
 skip.href='#'+panel.id;
 skip.textContent=area==='people'?'Skip to people':'Skip to conversation';
 if(focus)panel.focus({preventScroll:true});
}
let unreadOnly=false;
let lastFieldLayout='';
function arrangeReef(){
 const field=$('#bubble-field'), nodes=[...field.querySelectorAll('.bubble-person')], w=field.clientWidth;
 paintShells();
 if(!w)return;
 const key=[w,...state.close,'|',...state.arrival,'|',...nodes.map(n=>n.dataset.person+(n.classList.contains('bubble-unread')?'!':''))].join('/');
 if(lastFieldLayout===key)return;
 lastFieldLayout=key;
 if(!nodes.length){field.style.setProperty('--friend-depth','180px');return}
 const hash=str=>{let h=2166136261;for(const c of str)h=Math.imul(h^c.charCodeAt(0),16777619)>>>0;return h};
 const placed=[], byId=new Map(nodes.map(el=>[el.dataset.person,el]));
 const notices=[...new Set([...state.arrival,...friendIds])].filter(id=>byId.has(id)&&unreadDM(id)>0);
 const close=state.close.filter(id=>byId.has(id)&&!notices.includes(id));
 const rest=nodes.map(el=>el.dataset.person).filter(id=>!isClose(id)&&!notices.includes(id));
 for(const el of nodes){
  const id=el.dataset.person;
  el.classList.toggle('close-friend',isClose(id));
  el.classList.toggle('newest-unread',id===notices[0]);
 }
 // Reserve space for the whole button, its rim, badge and gentle drift.
 // Use the top edge for priority so larger close-friend portraits cannot overtake a sender.
 function place(id,minTop){
  const el=byId.get(id), half=el.offsetWidth/2+7, height=el.offsetHeight;
  const spread=Math.max(0,w-2*half);
  const seed=hash(id+'@surface'), preferred=half+spread*seed/4294967296;
  let random=hash('scatter/'+id);
  function sample(){
   random^=random<<13;random^=random>>>17;random^=random<<5;
   return (random>>>0)/4294967296;
  }
  let position;
  for(let band=minTop;!position;band+=24){
   let best=-Infinity;
   for(let j=0;j<48;j++){
    const x=j===0?preferred:half+sample()*spread, top=band+sample()*24;
    if(placed.some(p=>Math.abs(x-p.x)<half+p.half&&top<p.bottom+10&&top+height+10>p.top))continue;
    const score=sample()*.25-Math.abs(x-preferred)/Math.max(1,spread)-.012*(top-band);
    if(score>best){best=score;position={x,top}}
   }
  }
  const {x,top}=position;
  placed.push({x,half,top,bottom:top+height});
  el.style.setProperty('--reef-place-x',(x/w*100).toFixed(3)+'%');
  el.style.setProperty('--reef-place-y',(top+height/2).toFixed(2)+'px');
  el.style.setProperty('--drift',(seed%7-3)+'px');
  return top;
 }
 let surface=8;
 for(const id of notices)surface=place(id,surface)+15;
 for(const id of [...close,...rest])place(id,surface);
 const depth=Math.max(225,...placed.map(v=>v.bottom))+28;
 field.style.setProperty('--friend-depth',depth+'px');
}

function renderBubbles(popFrom){
 const q=($('#bubble-search').value||'').trim().toLowerCase();
 const ids=friendIds.filter(id=>{const p=who(id);return (!unreadOnly||unreadDM(id)>0)&&[p.name,p.bio,...p.tags].some(v=>v.toLowerCase().includes(q))});
 $('#reef-count').textContent=q?ids.length+' '+(ids.length===1?'match':'matches'):ids.length+' '+(ids.length===1?'friend':'friends');
 $('#people-panel').classList.toggle('search-matches',!!q);
 $('[data-action=reef-unread]').setAttribute('aria-pressed',String(unreadOnly));
 const unreadButton=$('[data-action=reef-unread]'), count=inboxCount();
 unreadButton.hidden=!count&&!unreadOnly;
 unreadButton.setAttribute('aria-label',unreadOnly?'Show all friends':'Show unread messages');
 unreadButton.querySelector('.ocean-unread-count').textContent=count?shortCount(count):'';
 const simulation=$('[data-action=demo-dm]');
 if(simulation)simulation.disabled=!ids.length;
 const field=$('#bubble-field'), existing=[...field.querySelectorAll('[data-person]')];
 if(ids.length&&existing.length===ids.length&&existing.every((el,i)=>el.dataset.person===ids[i])){
  for(const el of existing){
   const id=el.dataset.person,count=unreadDM(id), orb=el.querySelector('.bubble-orb');
   el.classList.remove('bubble-pop');
   el.classList.toggle('bubble-unread',count>0);
   let badge=orb.querySelector('.bubble-count');
   if(count){
    if(!badge){badge=document.createElement('span');badge.className='bubble-count';orb.append(badge)}
    badge.textContent=shortCount(count);
   }else badge?.remove();
   el.querySelector('.sr-only').textContent=(who(id).online?'Online sample':'Away sample')+(count?', '+unreadText(count):'');
   if(id===popFrom)el.classList.add('bubble-pop')
  }
  arrangeReef();return;
 }
 $('#bubble-field').innerHTML=ids.length?ids.map((id,i)=>{
  const p=who(id), unread=unreadDM(id);
  return '<button type="button" class="bubble-person'+(unread?' bubble-unread':'')+(id===popFrom?' bubble-pop':'')+'" data-person="'+id+'" data-slot="'+i+'" style="--orb-text:'+p.color+';--orb-bg:'+p.bg+'"><span class="bubble-orb" aria-hidden="true">'+portrait(id,i>=15)+(unread?'<span class="bubble-count">'+shortCount(unread)+'</span>':'')+'</span><strong>'+esc(p.name)+'</strong><span class="sr-only">'+(p.online?'Online sample':'Away sample')+(unread?', '+unreadText(unread):'')+'</span></button>';
 }).join(''):'<p class="panel-text">No sample people match.</p>';
 lastFieldLayout='';arrangeReef();
}
function mountPeople(){
 const demo=url.get('tab')==='people'&&url.get('demo')==='1';
 $('#people-panel').innerHTML='<div class="ocean-scene"><div class="ocean-utility"><div class="ocean-controls"><div class="ocean-search"><button type="button" class="iconbtn ocean-search-toggle" data-action="ocean-search" aria-label="Search friends" aria-controls="ocean-search-field" aria-expanded="false">'+icon('search')+'</button><div id="ocean-search-field" hidden><input type="search" id="bubble-search" class="search people-search" aria-label="Search people" placeholder="Find a friend"><button type="button" class="iconbtn" data-action="close-ocean-search" aria-label="Cancel search">'+icon('close')+'</button></div></div><span id="reef-count" class="sr-only" role="status"></span><div class="ocean-secondary">'+(demo?'<button type="button" class="cta demo-dm" data-action="demo-dm">Simulate DM</button>':'')+'<button type="button" class="iconbtn reef-unread" data-action="reef-unread" aria-label="Show unread messages" aria-pressed="false" hidden>'+icon('chat')+'<span class="ocean-unread-count"></span></button></div></div></div><div id="bubble-field" class="bubble-field" aria-label="Friends in the ocean"></div><div class="ocean-footer" aria-hidden="true"></div></div>';
 renderBubbles();
 new ResizeObserver(arrangeReef).observe($('#bubble-field'));
}
let searchScroll=0;
function oceanSearch(open){
 const box=$('#ocean-search-field'), btn=$('[data-action=ocean-search]'), input=$('#bubble-search');
 if(open){
  if(box.hidden)searchScroll=$('#people-panel').scrollTop;
  box.hidden=false;btn.setAttribute('aria-expanded','true');input.focus();
 }else{
  if(box.hidden)return;
  const hadQuery=!!input.value;
  input.value='';unreadOnly=false;box.hidden=true;btn.setAttribute('aria-expanded','false');renderBubbles();
  if(hadQuery)$('#people-panel').scrollTop=searchScroll;
  btn.focus({preventScroll:true});
 }
}
function renderHead(){
 const c=info(current);
 $('[data-action=return-people]').hidden=!(returnToPeople&&c.dm);
 $('#active-channel').innerHTML=icon(sig(c))+'<div class="room-path"><small>'+esc(communities[server].name)+'</small><strong>'+esc(c.name)+'</strong></div>'+(c.topic?'<span class="channel-topic">'+esc(c.topic)+'</span>':'');
 $('#tools').innerHTML=action('pin','pins','Pinned messages')+action('search','search','Search conversations');
}
function renderComposer(focus=false){
 const c=info(current), reply=replying?entries(current).find(m=>m.id===replying):null;
 if(c.voice){$('#composer').innerHTML='';return}
 $('#composer').innerHTML=(reply?'<div class="replying"><span>Replying to '+esc(who(reply.student).name)+'</span>'+action('close','cancel-reply','Cancel reply')+'</div>':'')+'<form id="chat-form" autocomplete="off"><input id="chat-input" name="message" required maxlength="640" aria-label="Message" placeholder="'+esc(c.dm?'Message '+c.name:'Message #'+c.name)+'" value="'+esc(draft[current]||'')+'"><button class="iconbtn send" title="Send message" aria-label="Send message">'+icon('send')+'</button></form><div class="typing">'+(current==='general'?'<span class="status-dot"></span> Sample chat · Messages stay on this device':'Local prototype · Messages are not sent to other students')+'</div>';
 if(focus)$('#chat-input')?.focus();
}
function renderContent(anchor='top'){
 const container=$('#content'), prev=container.scrollTop, c=info(current);
 if(c.voice){
  const active=voiceRoom?.id===c.id;
  container.innerHTML='<div class="stream"><section class="intro"><span class="sigil">'+icon('voice')+'</span><h1>'+esc(c.name)+'</h1><p>'+esc(c.topic)+'. This is a simulated voice room. No microphone access or audio calls.</p></section><div class="applist">'+[...c.seed,...(active?['me']:[])].map(id=>'<div class="card">'+avatar(id,true)+'<div><h3>'+esc(who(id).name)+'</h3><p>'+(id==='me'?(muted?'Muted in preview':'Unmuted in preview'):'Sample participant')+'</p></div></div>').join('')+'</div><div class="applist"><button type="button" class="cta primary" data-action="'+(active?'leave-voice':'join-voice')+'">'+(active?'Leave voice preview':'Join voice preview')+'</button>'+(active?'<button type="button" class="cta" data-action="mute-voice">'+(muted?'Unmute preview':'Mute preview')+'</button>':'')+'</div></div>';
 }else{
  const rows=entries(current);
  const header=current==='general'?'<section class="hero"><small>DKU Online · Student commons</small><h1>Welcome to The Quad</h1><p>Hang out, find your people, and see what’s happening across campus.</p></section>':'<section class="intro"><span class="sigil">'+icon(sig(c))+'</span><h1>'+esc((c.dm?'':'#')+c.name)+'</h1><p>'+esc(c.dm?'Private-message preview · Nothing leaves this device.':c.topic)+'</p></section>';
  container.innerHTML='<div class="stream">'+header+(current==='events'?'<div class="applist">'+eventList.map(e=>eventCard(e.id)).join('')+'</div>':'')+'<div class="date">'+(rows.some(m=>m.student!=='me')?'Today · Sample conversation':'Conversation')+'</div><div id="messages" role="log" aria-label="Messages">'+rows.map(renderMessage).join('')+'</div></div>';
 }
 container.scrollTop=anchor==='end'?container.scrollHeight:anchor==='preserve'?prev:0;
}
function all(){renderNavigation();renderHead();renderContent();renderComposer()}
function panels(which=''){
 document.body.classList.toggle('nav-open',which==='nav');
 $('.scrim').hidden=!which;
 for(const selector of ['#conversation','#people','.workspace-top','.workspace-switch','.skip'])$(selector).inert=!!which;
 $('[data-action=nav]').setAttribute('aria-expanded',String(which==='nav'));
}
function route(newServer,id,{keepRooms=false,fromPeople=false}={}){
 const switched=server!==newServer;
 const drawer=document.body.classList.contains('nav-open');
 showWorkspace('chat');
 if(switched)$('#channel-list').replaceChildren();
 server=newServer;current=id;replying=null;returnToPeople=fromPeople;
 if(!keepRooms&&!state.read.includes(id))state.read.push(id);
 const cleared=!keepRooms&&markDMRead(id);
 remember();panels(keepRooms?'nav':'');all();
 if(cleared)renderBubbles();
 if(!keepRooms&&isDM(id))$('#content').scrollTop=$('#content').scrollHeight;
 if(keepRooms){$('#rail [aria-current=true]')?.focus({preventScroll:true});return}
 if(drawer)$('#conversation').focus({preventScroll:true});
 else ($('#quick-groups [aria-current=true]')||$('#conversation'))?.focus({preventScroll:true});
}
function dm(id){const fromPeople=$('#people').getClientRects().length>0;if(!students[id]||['me','host'].includes(id))return;if(!state.dms.includes(id))state.dms.push(id);closeDialog();route('dm','dm-'+id,{fromPeople});$('#conversation').focus({preventScroll:true})}
function dialog(title,body){$('#dialog-title').textContent=title;$('#dialog-body').innerHTML=body;if(!$('#details').open)$('#details').showModal()}
function shellPicker(id){
 return '<fieldset class="shell-picker"><legend>Bubble style</legend>'+shellKeys.map(style=>'<button type="button" class="shell-choice" data-shell-for="'+id+'" data-shell-choice="'+style+'" data-shell="'+style+'" aria-pressed="'+(bubbleStyle(id)===style)+'" aria-label="'+shells[style]+'" title="'+shells[style]+'"><span class="shell-swatch" aria-hidden="true"></span></button>').join('')+'</fieldset>';
}
function personDialog(id){
 const p=who(id), close=isClose(id);
 dialog(p.name,'<div class="card">'+avatar(id,true)+'<div><h3>'+esc(p.status)+'</h3><p>'+esc(p.bio)+'</p><p class="chips">'+p.tags.map(esc).join(' · ')+'</p></div>'+(friendSet.has(id)?'<button class="cta primary" data-dm="'+id+'">Message</button>':'')+'</div>'+(friendSet.has(id)?'<div class="friend-actions"><button type="button" class="cta" data-close-toggle="'+id+'" aria-pressed="'+close+'">'+(close?'Remove from close friends':'Add to close friends')+'</button><small id="close-hint" role="status">'+state.close.length+'/4 spots</small></div>':'')+(close?shellPicker(id):''));
}
function closeDialog(){if($('#details').open)$('#details').close()}
function search(q){
 const term=q.trim().toLowerCase(), rows=[];
 if(term)for(const [s,b] of Object.entries(communities)){
  const ids=s==='dm'?state.dms.map(id=>'dm-'+id):b.groups.flatMap(g=>g.slice(1)).filter(o=>!o.voice).map(o=>o.id);
  for(const id of ids)for(const m of entries(id))if((m.body+' '+who(m.student).name).toLowerCase().includes(term))rows.push({s,id,m});
 }
 $('#search-results').innerHTML=term?(rows.length?rows.slice(0,30).map(({s,id,m})=>'<div class="card"><div><h3>'+esc(who(m.student).name)+' · '+esc(isDM(id)?'DM':'#'+groupChannels(s).find(c=>c.id===id).name)+'</h3><p>'+esc(m.body)+'</p></div><button type="button" class="cta" data-jump="'+s+'|'+id+'|'+esc(m.id)+'">Jump</button></div>').join(''):'<p>No matching messages.</p>'):'<p>Search sample and local messages across your channels and DMs.</p>';
}
function react(id,emoji){
 if(!entries(current).some(m=>m.id===id))return;
 const r=state.reactions[id]||[];
 state.reactions[id]=r.includes(emoji)?r.filter(e=>e!==emoji):[...r,emoji];
 remember();renderContent('preserve');
 const b=[...$('#content').querySelectorAll('[data-react]')].find(n=>n.dataset.react===emoji&&n.dataset.message===id);
 (b||document.getElementById('msg-'+id)?.querySelector('[data-action=emoji]'))?.focus({preventScroll:true});
}
$('[data-action=nav]').innerHTML=icon('menu')+'<span>Rooms</span>';
$('#details [data-action=close-dialog]').innerHTML=icon('close');
// Profile shortcuts keep their original activity-room and inbox destinations.
if(url.get('tab')==='events')current='events';
if(url.get('tab')==='chats'){
 server='dm';current='dm-'+firstDM();
 if(markDMRead(current))remember();
}
$('#home-icon').innerHTML=icon('campus');
for(const stop of document.querySelectorAll('[data-workspace-select]')){
 stop.querySelector('.switch-icon').innerHTML=icon(stop.dataset.workspaceSelect);
}
mountPeople();
all();
showWorkspace(url.get('tab')==='people'?'people':'chat');
document.addEventListener('click',e=>{
 const b=e.target.closest('button');if(!b)return;
 const d=b.dataset;
 if(d.workspaceSelect){
  const area=d.workspaceSelect;
  panels();
  showWorkspace(area);
  if(area==='chat'&&markDMRead(current)){remember();renderNavigation();renderBubbles();$('#content').scrollTop=$('#content').scrollHeight}
  return;
 }
 if(d.room==='discover'){panels();return showWorkspace('people',{focus:true})}
 if(d.server){const s=d.server;return route(s,s==='dm'?'dm-'+firstDM():groupChannels(s)[0].id,{keepRooms:document.body.classList.contains('nav-open')})}
 if(d.room)return route(server,d.room);
 if(d.dm)return dm(d.dm);
 if(d.shellChoice&&isClose(d.shellFor)&&shellKeys.includes(d.shellChoice)){
  state.bubbleStyles[d.shellFor]=d.shellChoice;remember();paintShells();
  for(const item of b.closest('.shell-picker').querySelectorAll('button'))item.setAttribute('aria-pressed',String(item===b));
  return;
 }
 if(d.closeToggle){
  const id=d.closeToggle;
  if(!friendSet.has(id))return;
  if(!isClose(id)&&state.close.length>=4){
   const note=$('#close-hint');if(note)note.textContent='Four close-friend spots are filled. Remove one to make room.';return;
  }
  state.close=isClose(id)?state.close.filter(v=>v!==id):[...state.close,id];
  remember();arrangeReef();personDialog(id);$('[data-close-toggle]')?.focus();return;
 }
 if(d.person)return personDialog(d.person);
 if(d.event){old.joined=joined(d.event)?old.joined.filter(id=>id!==d.event):[...old.joined,d.event];const ok=save('dku-runway-v1',old);document.querySelectorAll('[data-event="'+d.event+'"]').forEach(n=>{n.textContent=joined(d.event)?'✓ Going':'RSVP';n.setAttribute('aria-pressed',String(joined(d.event)));n.classList.toggle('primary',!joined(d.event))});return note(ok?(joined(d.event)?'Added to My plans':'Removed from My plans'):'RSVP changed for this session only')}
 if(d.react){closeDialog();return react(d.message,d.react)}
 if(d.jump){const [s,id,m]=d.jump.split('|');closeDialog();route(s,id);const el=document.getElementById('msg-'+m);el?.scrollIntoView({block:'center'});el?.querySelector('button')?.focus({preventScroll:true});return}
 switch(d.action){
  case 'return-people':{
   panels();showWorkspace('people');
   const sender=document.querySelector('#bubble-field [data-person="'+current.slice(3)+'"]');
   (sender||$('[data-action=ocean-search]')).focus();
   break;
  }
  case 'reef-unread':unreadOnly=!unreadOnly;$('#people-panel').scrollTop=0;renderBubbles();break;
  case 'ocean-search':oceanSearch($('#ocean-search-field').hidden);break;
  case 'close-ocean-search':oceanSearch(false);break;
  case 'demo-dm':simulateDM();break;
  case 'nav':{const open=!document.body.classList.contains('nav-open');panels(open?'nav':'');(open?$('#channel-list [aria-current=true]')||$('#rail [aria-current=true]'):b)?.focus();break}
  case 'close-panels':panels();if(markDMRead(current)){remember();renderNavigation();renderBubbles();$('#content').scrollTop=$('#content').scrollHeight}$('[data-action=nav]')?.focus();break;
  case 'close-dialog':closeDialog();break;
  case 'pins':{
   const rows=entries(current), first=['general','announcements','playtesting','rally'].includes(current)&&rows[0];
   dialog('Pinned messages',first?'<div class="card"><div><h3>'+esc(who(first.student).name)+'</h3><p>'+esc(first.body)+'</p></div><button class="cta" data-jump="'+server+'|'+current+'|'+esc(first.id)+'">Jump</button></div>':'<p>No pinned messages in this conversation.</p>');break
  }
  case 'search':dialog('Search conversations','<input type="search" id="search-messages" class="search" placeholder="Try calculus or playtest" aria-label="Search messages"><div id="search-results" class="applist"></div>');search('');$('#search-messages').focus();break;
  case 'reply':replying=d.message;renderComposer(true);break;
  case 'cancel-reply':replying=null;renderComposer(true);break;
  case 'emoji':dialog('Add a reaction','<div class="reactions">'+['💙','👋','🙌','🎮','🏓','✨'].map(emoji=>'<button type="button" class="reaction" data-message="'+esc(d.message)+'" data-react="'+emoji+'">'+emoji+'</button>').join('')+'</div>');break;
  case 'join-voice':voiceRoom=info(current);muted=true;renderNavigation();renderContent();note('Joined a simulated room. No microphone access.');break;
  case 'mute-voice':muted=!muted;renderContent();break;
  case 'leave-voice':voiceRoom=null;muted=true;renderNavigation();renderContent();note('Left voice preview');break;
 }
});
document.addEventListener('input',e=>{
 if(e.target.id==='chat-input')draft[current]=e.target.value;
 if(e.target.id==='bubble-search'){$('#people-panel').scrollTop=0;renderBubbles()}
 if(e.target.id==='search-messages')search(e.target.value);
});
document.addEventListener('submit',e=>{
 if(e.target.id!=='chat-form')return;
 e.preventDefault();
 const input=$('#chat-input'),body=input.value.trim();
 if(!body)return;
 const id=Date.now().toString(36)+Math.random().toString(36).slice(2,8);
 (state.log[current]??=[]).push({id,student:'me',time:clock(),body,reply:replying});remember();
 draft[current]='';replying=null;renderComposer(true);renderContent('end');
});
document.addEventListener('keydown',e=>{if(e.key==='Escape'&&!$('#details').open&&document.body.classList.contains('nav-open'))$('.scrim').click()});
matchMedia('(max-width: 970px)').addEventListener('change',()=>{panels();renderHead()});

document.addEventListener('animationend',e=>{if(e.animationName.startsWith('quad-orbit-')||e.animationName==='reef-pulse')e.target.closest('.bubble-person')?.classList.remove('bubble-pop')});

// The arc can also be dragged across; native buttons remain available for touch and keyboard.
const wheel=$('.workspace-switch');
const track=$('.wheel-track');
const stops=[...wheel.querySelectorAll('[data-workspace-select]')];
let wheelDrag=null;
function nearestStop(x,y){
 return stops.reduce((best,b)=>{
  const r=b.getBoundingClientRect(),d=Math.hypot(r.x+r.width/2-x,r.y+r.height/2-y);
  return !best||d<best.d?{b,d}:best;
 },null)?.b;
}
track.addEventListener('pointerdown',e=>{
 if(e.button!==0)return;
 track.setPointerCapture(e.pointerId);
 wheelDrag={id:e.pointerId,x:e.clientX,y:e.clientY,moved:false};
});
track.addEventListener('pointermove',e=>{
 if(!wheelDrag||e.pointerId!==wheelDrag.id)return;
 wheelDrag.moved ||= Math.hypot(e.clientX-wheelDrag.x,e.clientY-wheelDrag.y)>8;
 if(!wheelDrag.moved)return;
 const closest=nearestStop(e.clientX,e.clientY);
 for(const b of stops)b.classList.toggle('wheel-preview',b===closest);
});
for(const type of ['pointerup','pointercancel'])track.addEventListener(type,e=>{
 if(!wheelDrag||e.pointerId!==wheelDrag.id)return;
 const closest=wheelDrag.moved&&type==='pointerup'?nearestStop(e.clientX,e.clientY):null;
 wheelDrag=null;
 for(const b of stops)b.classList.remove('wheel-preview');
 if(closest){closest.click();closest.focus({preventScroll:true})}
});

document.addEventListener('keydown',e=>{
 if(e.key==='Escape'&&!$('#details').open&&document.body.dataset.workspace==='people'&&!$('#ocean-search-field').hidden){
  e.preventDefault();oceanSearch(false);
 }
});

wheel.addEventListener('keydown',e=>{
 if(!['ArrowLeft','ArrowRight','Home','End'].includes(e.key))return;
 const index=stops.indexOf(e.target.closest('button'));
 if(index<0)return;
 e.preventDefault();
 const next=e.key==='Home'?stops[0]:e.key==='End'?stops.at(-1):stops[(index+1)%stops.length];
 next.click();next.focus({preventScroll:true});
});
