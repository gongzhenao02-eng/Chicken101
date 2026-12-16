const L=k=>window.CampusLocale.t('pond.'+k);
export function pond(s,j,ctx){
 let socket,session='',room='',sequence=0,pending=[],elapsed=0,invite='',wave=false,point='',last=0,round=0;
 const peers=new Map();
 s.peers=peers;
 const panel=()=>ctx.show('pond',true);
 function leave(notify=false){
   round++;session='';room='';pending=[];elapsed=0;sequence=0;wave=false;point='';peers.clear();s.travel.reset();
   const old=socket;socket=null;old?.close();
   if(notify)ctx.toast(L('lost'));
 }
 function play(frame){
   for(let i=0;i<3;i++)if(s.travel.step(s,frame.x,frame.y,frame.run,i===0?frame.act:0,frame.stroll,true))break;
 }
 function snapshot(m){
   if(!session){
     if(m.worldRevision!==s.data.contentRevision||m.protocolVersion!==1||m.roomId!==room)return leave(true);
     session=m.epoch;ctx.stop();ctx.toast(L('live'));
   }
   if(m.epoch!==session)return;
   pending=pending.filter(f=>f.seq>m.seq);
   const a=m.self,was=s.scene;
   Object.assign(s,{x:a.x,y:a.y,scene:a.sceneId,lock:a.lock,last:a.sceneId==='campus'?'':a.lastDoor||s.last});
   s.travel.restore(a.travel);
   for(const f of pending)play(f);
   if(was!==s.scene)ctx.arrive();
   for(const id of m.gone)peers.delete(id);
   for(const p of m.upsert){
     const prev=peers.get(p.id);
     const same=prev?.sceneId===p.sceneId;
     peers.set(p.id,{...p,a:same?prev.a:p.x,b:same?prev.b:p.y,yaw:prev?.yaw??0,
       lift:same?prev.lift:p.travel[2]});
   }
   last=performance.now();
 }
 async function connect(me,channel,invite){
   leave();const token=round;
   try{
     const response=await fetch('/api/pond/ticket',{method:'POST',headers:{'X-CSRF-TOKEN':me.csrf,'Content-Type':'application/json'},body:JSON.stringify({protocolVersion:1,worldRevision:s.data.contentRevision,channel,invite})});
     if(!response.ok)throw Error();
     const ticket=await response.json();if(token!==round)return;
     room=ticket.roomId;ctx.toast(L('wait'));
     const u=new URL('/api/pond/ws',location.href);u.protocol=u.protocol==='https:'?'wss:':'ws:';
     const ws=socket=new WebSocket(u);
     ws.onopen=()=>{if(socket===ws)ws.send(JSON.stringify({ticket:ticket.ticket}));};
     ws.onmessage=e=>{if(socket===ws)snapshot(JSON.parse(e.data));};
     ws.onclose=()=>{if(socket===ws)leave(true);};
   }catch{if(token===round){leave();ctx.toast(L('unavailable'));}}
 }
 async function menu(){
   const {line,button,body,show}=ctx;
   line(L('privacy'));
   if(session){
      line(L('invite')+' · '+room);
      button(L('wave'),()=>{wave=true;ctx.stop();});
      if(s.data.targets[j.marker]&&['POINT','PLACE','DOOR'].includes(s.data.targets[j.marker].kind))button(L('share'),()=>{point=j.marker;ctx.stop();});
      for(const p of peers.values())if(p.point)button(L('go')+' · '+ctx.title(p.point),()=>show(p.point));
      button((s.hidePeers?'✓ ':'')+L('hide'),()=>{s.hidePeers=!s.hidePeers;panel();});
      button(L('leave'),()=>{leave();ctx.stop();});
   }else{
     const target=document.createElement('div');target.className='pondControls';body.append(target);
     button(L('solo'),ctx.stop);
     try{
       const me=await fetch('/api/me',{cache:'no-store'}).then(r=>r.json());
       if(!target.isConnected)return;
       if(!me.id){button(L('unavailable'),()=>show('mine'));return;}
       const rooms=await fetch('/api/rooms',{cache:'no-store'}).then(r=>r.json());
       if(!target.isConnected)return;
       const channels=new Map(rooms.filter(r=>r.joined).map(r=>[r.channel_id,r.channel_name]));
       for(const [id,name] of channels)button(L('create')+' · '+name,()=>connect(me,id,''));
       if(!channels.size)line(L('unavailable'));
       const code=document.createElement('input');code.maxLength=12;code.placeholder=L('invite');code.ariaLabel=code.placeholder;
       body.append(code);button(L('join'),()=>{if(code.value.trim())connect(me,0,code.value.trim());});
     }catch{if(target.isConnected)line(L('unavailable'));}
   }
   button(L('block'),()=>window.open('/#reports','_blank','noopener,noreferrer'));
 }
 function update(dt,x,y,run,halt=false){
   if(!session)return false;
   if(performance.now()-last>2800||pending.length>35||socket.readyState!==1){leave(true);return false;}
   for(const p of peers.values()){
     const dx=p.x-p.a,dy=p.y-p.b;
     p.lift+=(p.travel[2]-p.lift)*(1-Math.exp(-dt/.06));
     p.walk=Math.hypot(dx,dy)>.15;p.a+=dx*(1-Math.exp(-dt/.12));p.b+=dy*(1-Math.exp(-dt/.12));
     if(p.walk)p.yaw=Math.atan2(dx,dy);
   }
   elapsed+=dt;
   while(elapsed>=.05){
      elapsed-=.05;
      const act=halt?4:s.travel.take();
      const f={act,epoch:session,seq:++sequence,x,y,run,stroll:s.stroll,wave,point};
      socket.send(JSON.stringify(f));pending.push(f);wave=false;point='';
      const was=s.scene;play(f);if(was!==s.scene){ctx.arrive();elapsed=0;break;}
   }
   return true;
 }
 window.addEventListener('pagehide',()=>leave());
 window.addEventListener('blur',()=>{const token=round;setTimeout(()=>{if(round===token&&socket&&!document.hasFocus())leave(true);},2200);});
 return {menu,update,leave,wave:()=>{if(session)wave=true;},active:()=>!!session};
}
