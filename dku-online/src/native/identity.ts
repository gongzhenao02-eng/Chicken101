
const L=window.CampusLocale,T=(k)=>L.t('mine.'+k);
const hex=bytes=>Array.from(new Uint8Array(bytes),b=>b.toString(16).padStart(2,'0')).join('');
const utf=v=>new TextEncoder().encode(v);
const sha=async v=>hex(await crypto.subtle.digest('SHA-256',utf(v)));
const prefix='dku.player8.';
async function derive(name,pass){
  const key=await crypto.subtle.importKey('raw',utf(pass),'PBKDF2',false,['deriveBits']);
  return hex(await crypto.subtle.deriveBits({name:'PBKDF2',hash:'SHA-256',salt:utf(prefix+name),iterations:270000},key,256));
}
export function notebook(id){
  if(!id)return localStorage;
  return {
    getItem(k){
      const raw=localStorage.getItem(prefix+id+k);
      if(!raw)return null;
      const v=JSON.parse(raw);
      if(v.owner!==id||v.version!==2)throw Error('owner');
      return JSON.stringify({...v,owner:'guest'});
    },
    setItem(k,raw){localStorage.setItem(prefix+id+k,JSON.stringify({...JSON.parse(raw),owner:id}));}
  };
}
export function identity({body,s,j,save,activate,show,stop,toast,title,warning}){
  let player=null,me=null,epoch=0;
  const channel=window.BroadcastChannel?new BroadcastChannel('campus-account'):null;
  const lock=()=>{epoch++;me=null;if(player){save();player=null;activate('');}stop();};
  if(channel)channel.onmessage=lock;
  window.addEventListener('pageshow',e=>{if(e.persisted)location.reload();});
  window.addEventListener('pagehide',()=>{epoch++;me=null;body.replaceChildren();});
  function refresh(){show('mine',true);}
  async function api(path,data=null,method='POST'){
    const v=epoch;
    const r=await fetch('/api/'+path,{cache:'no-store',redirect:'error',signal:AbortSignal.timeout(7000),
      ...(data?{method,headers:{'X-CSRF-TOKEN':me.csrf,'Content-Type':'application/json'},body:JSON.stringify(data)}:{})});
    if(v!==epoch)throw Error('changed');
    if(r.status===401){lock();throw Error('expired');}
    if(!r.ok)throw Error(String(r.status));
    const raw=await r.text();if(v!==epoch)throw Error('changed');return raw?JSON.parse(raw):null;
  }
  const el=(p,tag,label='')=>{const e=document.createElement(tag);p.append(e);e.textContent=label;return e;};
  function button(p,k,callback){
    const b=el(p,'button',T(k));b.dataset.mine=k;
    b.onclick=async()=>{b.disabled=true;try{await callback();}catch{toast(T('failed'));}finally{b.disabled=false;}};
    return b;
  }
  function field(p,k,secret=false){
    const input=el(p,'input');input.type=secret?'password':'text';input.autocomplete=secret?'new-password':'off';
    input.placeholder=T(k);input.ariaLabel=input.placeholder;input.maxLength=secret?72:42;return input;
  }
  function local(p){
    el(p,'h2',T('device'));
    const image=el(p,'img');image.src='pack/'+j.avatar+'.png';image.className='cast-face';image.alt='';
    el(p,'strong',player?player.name+' · '+player.id.slice(0,8):T('guest'));
    el(p,'p',warning()?T('failed'):T('ready'));
    if(player){button(p,'lock',()=>{lock();show('mine');});return;}
    el(p,'p',T('private'));
    const name=field(p,'nickname'),pass=field(p,'password',true);
    async function enter(create){
      const n=name.value.trim(),key=prefix+'name.'+n,token=epoch;
      if(!n||pass.value.length<10)throw Error();
      let user=JSON.parse(localStorage.getItem(key)||'null');
      if(create===!!user)throw Error();
      const id=create?crypto.randomUUID():user.id;
      const proof=await derive(id,pass.value),check=await sha(proof);pass.value='';
      if(token!==epoch||!p.isConnected)throw Error();
      if(create){user={name:n,id,check};if(localStorage.getItem(key))throw Error();localStorage.setItem(key,JSON.stringify(user));}
      if(user.check!==check)throw Error();
      save();player={...user,proof};activate(id);refresh();
    }
    button(p,'create',()=>enter(true));button(p,'unlock',()=>enter(false));
  }
  async function render(){
    const generation=++epoch;
    const grid=el(body,'div');grid.className='myCampus';
    local(el(grid,'section'));
    const p=el(grid,'section');el(p,'h2',T('online'));
    try{
      const state=await api('me');
      if(epoch!==generation||!grid.isConnected)return;
      me=state;
      if(!me.id){button(p,'login',()=>window.open('/#settings','_blank','noopener,noreferrer'));return;}
      const data=await api('player');
      if(epoch!==generation||!grid.isConnected||data.account!==me.id)return;
      const uid=me.id;
      el(p,'strong',me.profile.nickname+' · #'+uid);
      button(p,'public',()=>window.open('/#public/'+uid,'_blank','noopener,noreferrer'));
      button(p,'open',()=>window.open('/#settings','_blank','noopener,noreferrer'));
      button(p,'logout',async()=>{
        const csrf=me.csrf;lock();
        const r=await fetch('/logout',{method:'POST',headers:{'X-CSRF-TOKEN':csrf}});
        if(!r.ok)throw Error();
        channel?.postMessage('logout');
      });
      if(!player)return;
      const link={player:player.id,proof:player.proof,target:uid};
      if(!data.bindings.some(t=>t.player===player.id)){
        button(p,'bind',async()=>{await api('player/bind',link);refresh();});return;
      }
      const queue=prefix+player.id+'.pending.'+uid;
      const box=el(body,'section');box.className='transfer';
      el(box,'h3',player.name+' → '+me.profile.nickname+' · #'+uid);
      el(box,'p',T('note'));
      const form=el(box,'div'),choices=[];
      const allowed=k=>['RESOURCE','GATE','PLACE','NPC','CLUB','POINT'].includes(s.data.targets[k]?.kind);
      function option(k,label,value=''){
        const row=el(form,'label'),check=el(row,'input');check.type='checkbox';row.append(' '+label);
        choices.push({check,key:k,value});
      }
      el(form,'h4',T('marks'));
      for(const k of j.saved.filter(allowed))option('mark:'+k,title(k));
      el(form,'h4',T('plans'));
      const plans=prefix+player.id+'.plans',ids=JSON.parse(localStorage.getItem(plans)||'{}');
      for(const note of j.plans){
        if(note.startsWith('✉ ')||!note.trim())continue;
        const k=':'+note.replace(/^✓ /,'');
        ids[k]??=crypto.randomUUID();option('plan:'+ids[k],note,note.slice(0,240));
      }
      localStorage.setItem(plans,JSON.stringify(ids));
      el(form,'h4',T('progress'));
      for(const k of j.seen.filter(allowed))option('seen:'+k,title(k));
      async function preview(pending){
        if(!pending.items.length)return;
        localStorage.setItem(queue,JSON.stringify(pending));
        let r;
        try{r=await api('player/preview',{...pending,...link});}
        catch(e){toast(T(e.message==='409'?'failed':'pending'));return;}
        if(r.replayed){localStorage.removeItem(queue);refresh();return;}
        form.replaceChildren();
        for(let i=0;i<r.items.length;i++){
          const x=r.items[i],item=pending.items[i];
          const label=item.value||title(item.key.slice(5));
          el(form,'p',T(x.status)+' · '+label+(x.online?' / '+x.online:''));
          if(x.status==='conflict'){
            const select=el(form,'select');
            for(const v of ['keep','replace','both'])select.add(new Option(T(v),v));
            select.value=item.choice;select.onchange=()=>item.choice=select.value;
          }
        }
        button(form,'confirm',async()=>{
          localStorage.setItem(queue,JSON.stringify(pending));
          await api('player/apply',{...pending,...link});localStorage.removeItem(queue);toast(T('done'));refresh();
        });
      }
      button(form,'preview',()=>preview({batch:crypto.randomUUID(),revision:data.revision,sourceVersion:2,
        items:choices.filter(v=>v.check.checked).map(({key,value})=>({key,value,choice:'keep'}))}));
      if(localStorage.getItem(queue))button(form,'resume',()=>preview(JSON.parse(localStorage.getItem(queue))));
      button(box,'cancel',()=>{localStorage.removeItem(queue);refresh();});
      for(const batch of data.batches.filter(b=>!b.undone&&b.player===player.id))
        button(box,'undo',async()=>{await api('player/undo',{target:uid,batch:batch.batch});refresh();}).append(' · '+batch.batch.slice(0,8));
      button(box,'unlink',async()=>{await api('player/unlink',{target:uid,player:player.id});localStorage.removeItem(queue);refresh();});
    }catch{if(generation===epoch)el(p,'p',T('offline'));}
  }
  return {render,storage:()=>notebook(player?.id),id:()=>player?.id||'guest',hide:()=>{epoch++;me=null;}};
}
