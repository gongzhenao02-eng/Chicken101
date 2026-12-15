// The same-origin journal is optional. No identity is inferred from local storage.
(async()=>{
  'use strict';
  async function get(path,opts={}){
    const res=await fetch('/api/'+path,{cache:'no-store',...opts});
    if(!res.ok||!res.headers.get('content-type')?.includes('application/json'))throw Error();
    return res.json();
  }
  try{if(!(await get('me')).csrf)return;}catch{return;}
  const $=s=>document.querySelector(s);
  const t=k=>CampusLocale.t('sky.'+k);
  function node(tag,text,cls){
    const e=document.createElement(tag);
    if(text!=null)e.textContent=text;
    if(cls)e.className=cls;
    return e;
  }
  const link=(text,key)=>Object.assign(node('a',text),{href:'/#'+key});
  const button=(text,fn)=>Object.assign(node('button',text),{type:'button',onclick:fn});
  const modal=node('dialog'),launch=button('',()=>open());
  modal.id='live-sky';launch.id='sky-open';
  launch.setAttribute('aria-haspopup','dialog');
  $('.mast').insertBefore(launch,$('.home-link'));
  $('.home-link').href='/native/index.html';
  document.body.append(modal);
  let epoch=0;
  function reset(){epoch++;modal.replaceChildren();}
  function close(){modal.close();reset();}
  modal.oncancel=close;
  addEventListener('pagehide',close);
  addEventListener('pageshow',e=>{if(e.persisted)location.reload();});
  document.addEventListener('visibilitychange',()=>{if(document.hidden&&modal.open)close();});
  CampusLocale.on(()=>{
    launch.textContent=t('starChannels');
    $('.posts-title p').textContent=t('LocalstoriesNoautomaticpublishing');
  });
  const error=()=>t('Checkconnectionpermissionsfileor');
  async function open(bound){
    reset();const at=epoch;
    const top=node('nav'),main=node('section'),search=node('input');
    const exit=button(t('Close'),close);
    top.append(button(t('Channels'),()=>open()),link(t('Following'),'following'),
        button(t('Localposts'),()=>archive()),exit);
    modal.append(top,main);if(!modal.open)modal.showModal();
    search.type='search';search.placeholder=t('Findachannelorhost');
    search.setAttribute('aria-label',search.placeholder);
    const list=node('div');
    main.append(search,list);search.focus();
    try{
      const [rooms,channels,events]=await Promise.all([get('rooms'),get('channels'),get('events')]);
      if(at!==epoch)return;
      function paint(){
        list.replaceChildren();
        const q=search.value.trim().toLowerCase();
        for(const ch of channels.filter(x=>!x.archived&&[x.name,x.intro,x.owner_name].join(' ').toLowerCase().includes(q))
          .sort((a,b)=>Number(b.id===bound)-Number(a.id===bound)).slice(0,q?100:4)){
          const card=node('article'),nav=node('div'),r=rooms.find(r=>r.channel_id===ch.id&&r.kind==='TOPIC'&&(!r.owner_only||r.govern));
          card.append(node('small',ch.owner_name+'   /   #'+ch.id),node('h2',ch.name),node('p',ch.intro));
          for(const e of events.filter(e=>e.channel_id===ch.id&&!e.cancelled&&Date.parse(e.starts_at)>Date.now()).sort((a,b)=>Date.parse(a.starts_at)-Date.parse(b.starts_at)).slice(0,2))
            card.append(link(CampusLocale.date(e.starts_at)+' · '+e.title,'event/'+e.id));
          nav.append(link(t('Discuss'),r?'room/'+r.id:'channel/'+ch.id));
          if(r)nav.append(link(t('Askahost'),'ask?room='+r.id+'&channel='+ch.id));
          card.append(nav);list.append(card);
        }
        list.append(link(t('Allchannels'),'channels'));
      }
      search.oninput=paint;paint();
    }catch{list.textContent=error();}
  }
  async function bind(parent,key){
    const first=parent.firstElementChild;
    try{
      const b=await get('bindings/'+encodeURIComponent(key)),r=await get('rooms/'+b.room_id);
      if(parent.firstElementChild!==first)return;
      const a=button(t('starOnlinediscussion')+' · '+r.name,()=>open(r.channel_id));
      a.className='sky-bound';parent.prepend(a);
    }catch{/* no configured binding */}
  }
  window.campusLive={bind};
  dispatchEvent(new Event('campus-live'));
  if(location.hash==='#space/official')bind($('#destination-body'),'point:south-gate-space');
  function archive(){
    const main=modal.querySelector('section'),list=node('div'),file=node('input');
    main.replaceChildren(node('h2',t('Storiesonthisdevice')),
      node('p',t('Localdatabelongstothis')),
      button(t('Exportlocalbackup'),()=>$('#export-local-posts').click()),file,list);
    file.type='file';file.accept='.json';file.setAttribute('aria-label',t('Readbackup'));
    function show(posts,source){
      list.replaceChildren();
      for(const p of posts){
        const a=node('article');
        a.append(node('small',source+' · '+(p.author||'')),node('h2',p.title),node('p',p.body),
          button(t('Copyasdraft'),()=>draft(p,source,a)));
        list.append(a);
      }
      if(!posts.length)list.append(node('p',t('Nosavedstories')));
    }
    show(window.DKUPosts.snapshot(),location.origin);
    file.onchange=async()=>{
      try{
        const f=file.files[0];if(!f||f.size>4150000)throw Error();
        const data=JSON.parse(await f.text());
        if(data.format!=='dku-orbital-archive-v1'||!Array.isArray(data.posts)||data.posts.length>500)throw Error();
        for(const p of data.posts){
          if(typeof p.id!=='string'||!p.id||p.id.length>120||typeof p.title!=='string'||p.title.length>120||typeof p.body!=='string'||p.body.length>8000||p.photo||p.attachment||p.attachments||
            (p.image!=null&&(typeof p.image!=='string'||!(/^(iVBORw0KGgo|\/9j\/)[A-Za-z0-9+/]*={0,2}$/).test(p.image))))throw Error();
        }
        show(data.posts,f.name);
      }catch{list.textContent=error();}
    };
  }
  async function draft(p,source,a){
    const panel=node('form');a.replaceChildren(panel);
    const status=node('p'),cancel=button(t('Discard'),archive);
    panel.append(cancel,status);
    try{
      const [me,rooms]=await Promise.all([get('me'),get('rooms')]);
      const valid=rooms.filter(r=>r.kind==='TOPIC'&&(r.govern||r.joined&&!r.owner_only));
      if(!me.id||!valid.length){panel.append(link(t('Signinandjoina'),'channels'));return;}
      const sel=node('select'),title=node('input'),body=node('textarea'),ok=node('input'),label=node('label',t('Ihavepermissiontopublish'));
      ok.type='checkbox';ok.required=true;label.prepend(ok);
      for(const r of valid)sel.add(new Option(r.channel_name+' / '+r.name+' · '+(r.public_read?t('Public'):t('Membersonly')),r.id));
      title.value=p.title;title.maxLength=120;title.required=true;
      body.value=p.body;body.maxLength=8000;body.required=true;
      let image=p.image||'',alt=node('input');
      panel.append(node('p',source+' → '+me.profile.nickname),sel,title,body);
      if(p.photo){
        if(!(p.photo instanceof Blob)||p.photo.size>3145728)throw Error();
        image=await new Promise((resolve,reject)=>{let f=new FileReader();f.onerror=reject;f.onload=()=>resolve(f.result.split(',')[1]);f.readAsDataURL(p.photo);});
      }
      if(image){
        if(image.length>4194304||!(/^(iVBORw0KGgo|\/9j\/)/).test(image))throw Error();
        const img=node('img');img.src='data:image/'+(image.startsWith('/')?'jpeg':'png')+';base64,'+image;
        await img.decode();if(Math.max(img.naturalHeight,img.naturalWidth)>4096)throw Error();
        alt.required=true;alt.maxLength=200;alt.placeholder=t('Imagedescription');panel.append(img,alt);
      }
      const send=node('button',t('Publishnewpost'));
      panel.append(label,send,status);title.focus();
      panel.oninput=e=>{if(e.target!==ok)ok.checked=false;};
      panel.onsubmit=async e=>{
        e.preventDefault();send.disabled=true;status.textContent=t('Sending');
        try{
          const room=sel.value,identity=await get('me');
          if(identity.id!==me.id||!panel.isConnected||!ok.checked)throw Error();
          const bytes=await crypto.subtle.digest('SHA-256',new TextEncoder().encode(JSON.stringify(['orbit',me.id,room,p.id])));
          const hash=[...new Uint8Array(bytes)].map(b=>b.toString(16).padStart(2,'0')).join('');
          const clientId=[hash.slice(0,8),hash.slice(8,12),hash.slice(12,16),hash.slice(16,20),hash.slice(20,32)].join('-');
          if(!panel.isConnected||!ok.checked||room!==sel.value)throw Error();
          const result=await get('rooms/'+room+'/entries',{method:'POST',headers:{'Content-Type':'application/json','X-CSRF-TOKEN':me.csrf},body:JSON.stringify({title:title.value,body:body.value,alt:alt.value,image,clientId,expectedPublic:valid.find(r=>String(r.id)===room).public_read})});
          panel.replaceChildren(link(t('DeliveredView'),'entry/'+result.id));
        }catch{status.textContent=error();send.disabled=false;}
      };
    }catch{panel.replaceChildren(cancel,node('p',error()));}
  }
})();
