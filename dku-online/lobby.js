'use strict';
const $=s=>document.querySelector(s);
const safe=t=>String(t??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const read=(key,fallback)=>{try{return JSON.parse(localStorage.getItem(key))??fallback}catch{return fallback}};
const save=(key,value)=>{try{localStorage.setItem(key,JSON.stringify(value));return true}catch{return false}};
const interestOptions=['Game dev','Study groups','Table tennis','Photography','Design','Music'];
const profileDefaults={name:'DKU Student',bio:'',interests:['Game dev','Table tennis']};
let profile={...profileDefaults,...read('dku-profile-v1',{})};
let state={joined:[],liked:{},notes:[],messages:{},replies:{},...read('dku-runway-v1',{})};
const events=[
 {id:'lib',color:'Game dev',title:'Prototype playtest',place:'Library Game Studio',time:'Sat · 3:00 pm',body:'Bring something unfinished, or volunteer to play a classmate’s build.'},
 {id:'gym',color:'Table tennis',title:'Friday Rally Club',place:'Sports Complex · 4F',time:'Fri · 6:30 pm',body:'A casual doubles session. Come with a partner or find one here.'},
 {id:'water',color:'Photography',title:'Sketch by the water',place:'Water Pavilion',time:'Sun · 4:00 pm',body:'Slow down by the water with your notebook or camera.'},
 {id:'community',color:'Study groups',title:'Calculus sprint',place:'Community Center',time:'Thu · 7:00 pm',body:'A 45-minute focus sprint followed by a coffee break.'}
];
const people=[
 {id:'alex',name:'Alex',initials:'AL',topics:['Game dev','Design'],bio:'Trading playtests and building small co-op games.',greet:'Hey! What are you working on?'},
 {id:'mei',name:'Mei',initials:'MC',topics:['Study groups','Music'],bio:'Quiet study sprints, then good coffee.',greet:'What topic are you working on right now?'},
 {id:'sam',name:'Sam',initials:'SW',topics:['Table tennis','Study groups'],bio:'Always up for casual doubles and a study sprint.',greet:'Hi! Up for some table tennis?'},
 {id:'lin',name:'Lin',initials:'LQ',topics:['Photography','Design'],bio:'Usually sketching outside between classes.',greet:'Want to draw by the pavilion together?'}
];
const examplePosts=[
 {id:'pt',by:'Game Studio',text:'We’re swapping playtests this weekend. Bring a rough build or come try one. We’ll have space for solo devs and small teams.',tag:'Projects',time:'2h ago',initials:'GS'},
 {id:'tt',by:'Friday Rally Club',text:'Anyone up for casual doubles after class? No partner needed. Meet us in the Sports Complex.',tag:'Campus life',time:'4h ago',initials:'FR'},
 {id:'cl',by:'Mei',text:'I’m starting a quiet calculus study sprint at the Community Center. Bring one question you got stuck on.',tag:'Study',time:'Yesterday',initials:'MC'}
];
const screen=$('#screen'), modal=$('#lobby-dialog');
const page=document.body.dataset.page;
const requested=new URLSearchParams(location.search).get('tab');
let feedFilter='All posts',activePost=null;
let tab=['feed','people','events','chats'].includes(requested)?requested:'feed', matchesOnly=false, query='', currentChat=null, toastTimer;
const byId=id=>events.find(e=>e.id===id)||people.find(p=>p.id===id);
const nameOf=t=>t.title??t.name;
function notice(msg){const node=$('#notice');node.textContent=msg;node.hidden=false;clearTimeout(toastTimer);toastTimer=setTimeout(()=>node.hidden=true,3000)}
function writeState(msg){const ok=save('dku-runway-v1',state);if(msg||!ok)notice(ok?msg:'Browser storage is unavailable. Changes will last only until this page closes.')}
function frame(html,cls=''){return '<article class="card '+cls+'">'+html+'</article>'}
function eventCard(e){
 const joined=state.joined.includes(e.id);
 return frame('<p class="eyebrow">'+e.color+'</p><h3>'+e.title+'</h3><p class="muted">'+e.time+' · '+e.place+'</p><p>'+e.body+'</p><div class="actions"><button data-join="'+e.id+'" aria-pressed="'+joined+'">'+(joined?'✓ Joined · leave':'Join demo')+'</button><button data-chat="'+e.id+'">Group chat</button></div>');
}
function peopleCards(){
 const q=query.toLowerCase();
 const list=people.filter(p=>(!matchesOnly||p.topics.some(t=>profile.interests.includes(t)))&&[p.name,p.bio,...p.topics].join(' ').toLowerCase().includes(q));
 $('#people-list').innerHTML=list.length?list.map(p=>frame('<div class="person-head"><span class="avatar">'+p.initials+'</span><div><h3>'+p.name+'</h3><small>Sample student</small></div></div><p>'+p.bio+'</p><div class="chips">'+p.topics.map(t=>'<span>'+t+'</span>').join('')+'</div><button data-chat="'+p.id+'">Say hi →</button>')).join(''):frame('<p>No sample people match. Try another search or change your interests in Profile.</p>');
}
const feedFilters=['All posts','Projects','Study','Campus life'];
function postData(id){return [...state.notes,...examplePosts].find(p=>p.id===id)}
function feedCard(p){
 const liked=!!state.liked[p.id],replies=(state.replies[p.id]||[]).length;
 return frame('<div class="split"><div class="person-head"><span class="avatar">'+safe(p.initials||'YO')+'</span><div><h3>'+safe(p.by)+'</h3><span class="stamp">'+safe(p.time||'Your post · local')+'</span></div></div><span class="badge">'+safe(p.tag||'General')+'</span></div><p class="post-body">'+safe(p.text)+'</p><div class="actions"><button class="mini" data-like="'+safe(p.id)+'" aria-pressed="'+liked+'">'+(liked?'♥ Liked':'♡ Like')+'</button><button class="mini" data-reply="'+safe(p.id)+'">'+(replies?'Replies · '+replies:'Reply')+'</button></div>','post-card');
}
function openDiscussion(id){
 const p=postData(id);if(!p)return;activePost=id;
 const entries=(state.replies[id]||[]).map(r=>'<div class="post-reply"><strong>'+safe(r.by)+'</strong><p class="discussion-text">'+safe(r.text)+'</p></div>').join('');
 showDialog('Post discussion','<p class="muted">'+safe(p.by)+' · '+safe(p.tag||'General')+'</p><p class="discussion-text">'+safe(p.text)+'</p><div class="messages" role="log" aria-label="Replies">'+(entries||'<p class="muted">No local replies yet.</p>')+'</div><form id="reply-form"><label for="reply-text">Your reply</label><textarea name="text" id="reply-text" rows="2" maxlength="280" required></textarea><p class="muted">Only saved in this browser.</p><button class="accent">Reply locally</button></form>');
 $('#reply-text').focus();
}
function renderSocial(){
 for(const item of document.querySelectorAll('[data-tab]'))item.setAttribute('aria-pressed',String(tab===item.dataset.tab));
 if(tab==='feed'){
   const posts=[...state.notes,...examplePosts].filter(p=>feedFilter==='All posts'||p.tag===feedFilter);
   const header='<div class="list-head"><h2>Campus feed</h2><small>Sample + local posts</small></div><div class="feed-filters" aria-label="Post topics">'+feedFilters.map(f=>'<button type="button" data-filter="'+f+'" aria-pressed="'+(f===feedFilter)+'">'+f+'</button>').join('')+'</div>';
   const event=events[0],joined=state.joined.includes(event.id);
   const aside=frame('<p class="eyebrow">Upcoming · Sample event</p><h3>'+event.title+'</h3><p class="muted">'+event.time+'<br>'+event.place+'</p><p>'+event.body+'</p><button data-join="'+event.id+'" aria-pressed="'+joined+'">'+(joined?'✓ Joined · leave':'Join demo')+'</button>','side-event')+frame('<p class="eyebrow">People to meet</p><h3>Find a teammate</h3>'+people.slice(0,2).map(p=>'<div class="person-head"><span class="avatar">'+p.initials+'</span><div><strong>'+p.name+'</strong><small>'+p.topics.join(' · ')+'</small></div></div>').join('')+'<button class="action" data-tab="people">Browse people →</button>','side-people');
   screen.innerHTML='<div class="grid"><div class="stack">'+header+(posts.length?posts.map(feedCard).join(''):frame('<p>No posts in this topic yet.</p>'))+'</div><aside class="stack" aria-label="Campus highlights">'+aside+'</aside></div>';
 }else if(tab==='people'){
   screen.innerHTML=frame('<div class="filters"><input id="people-query" type="search" aria-label="Search people by name or interest" placeholder="Search people or interests" value="'+safe(query)+'"><button data-match aria-pressed="'+matchesOnly+'">Shared interests only</button></div>')+'<div id="people-list" class="cards"></div>';peopleCards();
 }else if(tab==='events'){
   screen.innerHTML='<div class="cards">'+events.map(eventCard).join('')+'</div>';
 }else{
   const threads=[...new Set([...Object.keys(state.messages),...state.joined])].filter(byId);
   screen.innerHTML=threads.length?'<div class="cards">'+threads.map(id=>frame('<h3>'+nameOf(byId(id))+'</h3><p class="muted">'+safe(state.messages[id]?.at(-1)||'Local demo thread')+'</p><button data-chat="'+id+'">Open chat →</button>')).join('')+'</div>':frame('<h3>No chats yet</h3><p>Say hi to someone or open an event’s group chat to try it.</p><button data-tab="people">Find people →</button>');
 }
}
function renderProfile(){
 const t=key=>safe(CampusLocale.text(key));
 const initials=profile.name.split(/\s+/).slice(0,2).map(x=>Array.from(x)[0]).join('').toUpperCase();
 $('#monogram').textContent=initials||'DK';
 screen.innerHTML=frame('<h2>'+t('My profile')+'</h2><form id="profile-form"><label for="profile-name">'+t('Display name')+'</label><input id="profile-name" name="name" autocomplete="nickname" maxlength="35" value="'+safe(profile.name)+'" required><label for="profile-bio">'+t('About me')+'</label><textarea id="profile-bio" name="bio" rows="3" maxlength="180" placeholder="'+t('What are you into?')+'">'+safe(profile.bio)+'</textarea><fieldset><legend>'+t('My interests')+'</legend><div class="interest-pick">'+interestOptions.map(i=>'<label><input type="checkbox" name="interests" value="'+i+'"'+(profile.interests.includes(i)?' checked':'')+'> '+t(i)+'</label>').join('')+'</div></fieldset><button class="accent">'+t('Save profile')+'</button></form>')
 +'<section class="stack">'+frame('<h2>'+t('My plans')+'</h2>'+(state.joined.length?state.joined.filter(byId).map(id=>{const e=byId(id);return '<div class="line split"><div><strong>'+e.title+'</strong><p class="muted">'+e.time+' · '+e.place+'</p></div><button class="mini" data-join="'+id+'">'+t('Leave')+'</button></div>'}).join(''):'<p class="muted">'+t('No plans yet. Join a demo group from Social.')+'</p>')+'<a class="action" href="./social.html?tab=events">'+t('Browse activities →')+'</a>')+frame('<h2>'+t('Campus tools')+'</h2><div class="stack tools"><a class="action" href="./world.html">DKU World <span>↑</span></a><a class="action" href="./forum/">'+t('Campus Forum')+' <span>→</span></a><a class="action" href="./social.html?tab=chats">'+t('My chats')+' <span>↗</span></a><a class="action" href="./social.html?tab=people">'+t('Find people')+' <span>←</span></a></div>')+'</section>';
}
function showDialog(title,body){$('#dialog-title').textContent=title;$('#dialog-content').innerHTML=body;if(!modal.open)modal.showModal()}
function openChat(id){
 const item=byId(id);if(!item)return;
 currentChat=id;
 showDialog(nameOf(item),'<p class="muted">Local demo · nothing is sent to other students.</p><div class="messages" role="log" aria-label="Conversation"><div class="bubble">'+safe(item.greet||'Welcome! The demo meetup is at '+item.place+'.')+'</div>'+(state.messages[id]||[]).map(m=>'<div class="bubble mine">'+safe(m)+'</div>').join('')+'</div><form id="chat-form" class="chatbox"><input name="message" placeholder="Write a message" maxlength="280" aria-label="Write a message" required><button class="accent">Send</button></form>');
 const list=$('.messages');list.scrollTop=list.scrollHeight;$('#chat-form input').focus();
}
function render(){page==='social'?renderSocial():renderProfile()}
document.addEventListener('click',e=>{
 const button=e.target.closest('button');if(!button)return;
 const d=button.dataset;
 if(d.tab){tab=d.tab;renderSocial();return}
 if(d.filter){feedFilter=d.filter;renderSocial();[...document.querySelectorAll('[data-filter]')].find(x=>x.dataset.filter===feedFilter)?.focus({preventScroll:true});return}
 if(d.reply){openDiscussion(d.reply);return}
 if('match' in d){matchesOnly=!matchesOnly;button.setAttribute('aria-pressed',String(matchesOnly));peopleCards();return}
 if('create' in d){showDialog('New campus post','<form id="post-form"><label for="post-text">What’s happening?</label><textarea id="post-text" name="text" rows="4" maxlength="280" placeholder="Anyone up for a study break?" required></textarea><label for="post-topic">Topic</label><select id="post-topic" name="tag"><option>Campus life</option><option>Projects</option><option>Study</option></select><div class="actions"><button class="accent">Post locally</button></div></form>');$('#post-text').focus();return}
 if('close' in d){modal.close();return}
 if(d.like){
   state.liked[d.like]=!state.liked[d.like];writeState();
   button.setAttribute('aria-pressed',String(state.liked[d.like]));button.textContent=state.liked[d.like]?'♥ Liked':'♡ Like';return;
 }
 if(d.join){
   const joined=state.joined.includes(d.join);
   state.joined=joined?state.joined.filter(id=>id!==d.join):[...state.joined,d.join];
   writeState(joined?'Removed from My plans.':'Added to My plans.');
   if(page==='profile')renderProfile();
   else { for(const control of document.querySelectorAll('[data-join]'))if(control.dataset.join===d.join){control.setAttribute('aria-pressed',String(!joined));control.textContent=!joined?'✓ Joined · leave':'Join demo'} }
   return;
 }
 if(d.chat)openChat(d.chat);
});
document.addEventListener('input',e=>{if(e.target.id==='people-query'){query=e.target.value.trim();peopleCards()}});
document.addEventListener('submit',e=>{
 const id=e.target.id; if(!['post-form','chat-form','profile-form','reply-form'].includes(id))return;
 e.preventDefault();const data=new FormData(e.target);
 if(id==='post-form'){
   const value=data.get('text').trim();if(!value)return;
   state.notes.unshift({id:'my'+Date.now(),by:profile.name==='DKU Student'?'You':profile.name,text:value,tag:feedFilters.includes(data.get('tag'))?data.get('tag'):'Campus life'});writeState('Posted locally.');modal.close();tab='feed';feedFilter='All posts';renderSocial();
 }else if(id==='reply-form'){
   const value=data.get('text').trim();if(!value||!postData(activePost))return;
   (state.replies[activePost]??=[]).push({by:profile.name==='DKU Student'?'You':profile.name,text:value});
   writeState('Reply saved locally.');renderSocial();openDiscussion(activePost);
 }else if(id==='chat-form'){
   const value=data.get('message').trim();if(!value||!currentChat)return;
   (state.messages[currentChat]??=[]).push(value);writeState('Message saved locally.');if(tab==='chats')renderSocial();openChat(currentChat);
 }else{
   const name=data.get('name').trim();if(!name){notice('Enter a display name.');return}
   profile={name,bio:data.get('bio').trim(),interests:data.getAll('interests')};
   notice(CampusLocale.text(save('dku-profile-v1',profile)?'Profile saved on this device.':'Storage unavailable. Profile was not saved.'));renderProfile();
 }
});
if(page==='profile'){
 const description=$('.hero-copy > p:last-child').textContent;
 const footer=$('footer').textContent;
 CampusLocale.on(()=>{
   const t=CampusLocale.text;
   document.title=t('Profile and tools')+' · DKU Online';
   $('#screen').setAttribute('aria-label',t('Profile and tools'));
   $('.mast > span').textContent='04 / '+t('Your space');
   $('#back-world').textContent='DKU World ↗';
   $('.eyebrow').textContent='04 / '+t('My profile');
   $('h1').textContent=t('Your space');
   $('.hero-copy > p:last-child').textContent=t(description);
   $('footer').textContent=t(footer);
   // Rebuild only authored labels, carrying unsaved values across locale changes.
   const form=$('#profile-form');
   const draft=form&&new FormData(form);
   renderProfile();
   if(draft){
     $('#profile-name').value=draft.get('name');
     $('#profile-bio').value=draft.get('bio');
     for(const box of document.querySelectorAll('[name=interests]'))box.checked=draft.getAll('interests').includes(box.value);
   }
 });
}else render();
