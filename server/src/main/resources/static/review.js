import {api, button, el} from "./ui.js";

const T=k=>CampusLocale.t('review.'+k);
const fmt=n=>Number(n).toFixed(2);
const xy=p=>p?fmt(p.x)+' / '+fmt(p.y):'—';
const turn=d=>Math.atan2(d.dy,d.dx)*180/Math.PI;
const keyFor=d=>d.id.split(':')[1];
const label=d=>d.no?String(d.no).padStart(2,'0')+'  '+CampusLocale.t('target.'+d.id+'.title'):T('candidate')+' · '+T(keyFor(d));

// Match stable IDs as well as the printed sequence. Never infer an empty reply.
export function parseNotes(text,doors) {
  const lines=text.replace(/^\uFEFF/,'').split(/\r?\n/),found=new Map();
  for(let i=0;i<lines.length;i++){
    const l=lines[i].trim(),m=/^(\d{2})[\s\uFF5C].*?(door:[a-z0-9-]+)/.exec(l);
    if(!m)continue;
    const row=doors[Number(m[1])-1];
    if(!row||row.id!==m[2])throw Error(T('invalid'));
    const cells=l.split('\uFF5C').map(v=>v.trim());
    let note='';
    if(cells.length>=8)note=cells.at(-1);
    else{
      const rest=cells.slice(1).filter(v=>v&&!['\u73b0\u72b6','\u671d\u5411\u4e0e\u516c\u5f00\u5730\u6807','\u65e5\u671f','\u8865\u5145','\u8865'].includes(v));
      const next=lines[i+1]?.trim();
      if(next&&!/^\d{2}[\s\uFF5C]/.test(next))rest.push(next);
      note=rest.join(' / ');
    }
    if(!note||/^\u5f85[\u6838\u5b9a]$/.test(note))continue;
    if(note.length>600||found.has(row.id))throw Error(T('invalid'));
    found.set(row.id,note);
  }
  if(!found.size)throw Error(T('invalid'));
  return found;
}

export async function openReview(){
  const {registry:r,grids,heads,history}=await api('entrance-review');
  const all=[...r.doors,...r.candidates],prior=new Map(heads.map(x=>[x.entrance_id,x.seq]));
  const dialog=el('dialog');
  dialog.id='entrance-review';
  dialog.setAttribute('aria-label',CampusLocale.t('door.edit'));
  const bar=(...kids)=>{const b=el('div','','bar');b.append(...kids);return b;};
  const pick=el('select'),building=el('select'),source=el('textarea'),date=el('input'),status=el('output');
  const map=el('canvas'),land=el('canvas'),step=el('select'),info=el('p'),layers={},choices=el('div');
  const left=el('div'),right=el('div'),cols=el('div','','columns');
  const logs=el('details');logs.append(el('summary',T('history')));
  const btn=(k,cb)=>button(T(k),cb);
  const act=(k,cb)=>button(k,cb);
  const add=(s,name,value)=>s.add(new Option(name,value));
  building.ariaLabel=T('choice');pick.ariaLabel=CampusLocale.t('door.edit');step.ariaLabel=T('step');
  add(building,T('all'),'');
  for(const scene of new Set(all.map(d=>d.scene))){
    const door=r.doors.find(d=>d.scene===scene);
    add(building,door?CampusLocale.t('target.'+door.placeId+'.title')+' · '+scene:scene,scene);
  }
  for(const size of [.1,.25,1,5])add(step,T('step')+' '+size,size);
  step.value='1';
  source.placeholder=T('draft');source.maxLength=600;date.type='date';date.ariaLabel='YYYY-MM-DD';
  status.setAttribute('role','status');
  let current,pose,stack=[],drag,visible=[],imported=new Map();
  const input=el('input');input.type='file';input.accept='.txt';input.hidden=true;
  input.onchange=async()=>{
    try{
      if(!input.files.length||input.files[0].size>200000)throw Error();
      imported=parseNotes(await input.files[0].text(),r.doors);
      choices.replaceChildren(el('small',imported.size+' '+T('loaded')));
      for(const [id,note] of imported){
        const item=all.find(d=>d.id===id);
        choices.append(act(label(item)+' · '+note.slice(0,54),()=>{building.value='';populate(id);}));
      }
      status.textContent=imported.size+' '+T('loaded');
    }catch{imported.clear();choices.replaceChildren();status.textContent=T('invalid');}
    finally{input.value='';}
  };
  function render(canvas,scene,center,landing=false){
    const ctx=canvas.getContext('2d'),w=canvas.width,h=canvas.height;
    ctx.fillStyle='#e6e8df';ctx.fillRect(0,0,w,h);
    if(!center){ctx.fillStyle='#36534a';ctx.font='20px sans-serif';ctx.fillText(T('unknown'),20,h/2);return;}
    const grid=grids[scene];grid.b??=atob(grid.bits);
    const z=landing?6.2:5.8,px=x=>(x-center.x)*z+w/2,py=y=>(y-center.y)*z+h/2;
    if(layers.mask.checked){
      ctx.fillStyle='#326860';
      for(let y=Math.floor(center.y-h/(2*z));y<center.y+h/(2*z)+1;y++)
        for(let x=Math.floor(center.x-w/(2*z));x<center.x+w/(2*z)+1;x++){
          const n=y*grid.w+x;
          if(x>=0&&y>=0&&x<grid.w&&y<grid.h&&(grid.b.charCodeAt(n>>3)&1<<(n&7)))
            ctx.fillRect(px(x-.5),py(y-.5),z+.6,z+.6);
        }
    }
    ctx.strokeStyle='#fcfaf52b';ctx.lineWidth=1;ctx.beginPath();
    for(let x=0;x<w;x+=10*z){ctx.moveTo(x,0);ctx.lineTo(x,h);}
    for(let y=0;y<h;y+=10*z){ctx.moveTo(0,y);ctx.lineTo(w,y);}
    ctx.stroke();
    function dot(p,c,size,ring=false){
      ctx.beginPath();ctx.arc(px(p.x),py(p.y),size,0,Math.PI*2);ctx.strokeStyle='#123c48';ctx.lineWidth=2;
      if(ring){ctx.strokeStyle=c;ctx.lineWidth=4;}else{ctx.fillStyle=c;ctx.fill();}ctx.stroke();
    }
    if(landing){dot(center,'#ffc965',9);return;}
    if(layers.hardware.checked)for(const t of r.parts){
      const width=Math.max(7,(t.max[0]-t.min[0])*z),height=Math.max(7,(t.max[2]-t.min[2])*z);
      ctx.fillStyle='#e2ac4a';ctx.fillRect(px(t.center[0])-width/2,py(t.center[1])-height/2,width,height);
    }
    if(layers.old.checked)dot(current.oldSill||current.sill,'#b06041',13,true);
    const u=Math.cos(pose.angle*Math.PI/180),v=Math.sin(pose.angle*Math.PI/180);
    const at=n=>({x:pose.x+u*n,y:pose.y+v*n});
    ctx.save();ctx.translate(px(pose.x),py(pose.y));ctx.rotate(pose.angle*Math.PI/180);
    ctx.strokeStyle='#142f44';ctx.lineWidth=5;ctx.beginPath();
    ctx.moveTo(0,-18);ctx.lineTo(0,18);ctx.moveTo(-9,0);ctx.lineTo(72,0);ctx.lineTo(61,-9);ctx.moveTo(72,0);ctx.lineTo(61,9);ctx.stroke();
    ctx.strokeStyle='#f7dd9c';ctx.lineWidth=2;ctx.stroke();ctx.restore();
    dot(pose,'#fffdf4',7);dot(at(current.contactOffset||3),'#ff715b',6);dot(at(7),'#7ac8fa',8);
    ctx.font='bold 18px sans-serif';ctx.fillStyle='#103845';ctx.fillRect(10,10,85,33);ctx.fillStyle='#fff6dd';ctx.fillText('N ↑   10u',19,33);
  }
  function redraw(){
    info.textContent=pose?xy(pose)+'    ·    '+fmt(pose.angle)+'°    ·    '+(current.evidence?.level||T('candidate')):T('unknown');
    // Keep both sides of the large sports-complex correction in frame.
    let center=current.sill;
    if(current.oldSill && Math.abs(center.x-current.oldSill.x)>60)
      center={x:(center.x+current.oldSill.x)/2,y:center.y};
    render(map,'campus',center);render(land,current.scene,current.inside,true);
  }
  function change(x,y,a=0){
    if(!pose)return;
    stack.push({...pose});pose.x+=x*+step.value;pose.y+=y*+step.value;pose.angle=(pose.angle+a)%360;redraw();
  }
  function reset(){
    current=visible[pick.selectedIndex];stack=[];drag=null;
    pose=current.sill?{x:current.sill.x,y:current.sill.y,angle:current.no?turn(current):({'candidate:library-west':180,'candidate:research-north':-90}[current.id]||0)}:null;
    source.value=imported.get(current.id)||'';date.value='';status.textContent='';
    logs.replaceChildren(el('summary',T('history')));
    for(const log of history.filter(t=>t.entrance_id===current.id)){
      const d=JSON.parse(log.payload);
      logs.append(act('#'+log.seq+'  '+log.state+'  '+xy(d),()=>{if(pose){stack.push({...pose});pose={x:d.x,y:d.y,angle:d.angle};source.value=d.source;date.value=d.observedOn;redraw();}}));
    }
    redraw();
  }
  function populate(id){
    visible=all.filter(d=>!building.value||d.scene===building.value);
    pick.replaceChildren();for(const d of visible)add(pick,label(d),d.id);
    if(visible.some(d=>d.id===id))pick.value=id;
    reset();
  }
  function next(n){pick.selectedIndex=(visible.length+pick.selectedIndex+n)%visible.length;reset();}
  building.onchange=()=>populate('');pick.onchange=reset;
  map.width=800;map.height=430;land.width=420;land.height=168;map.tabIndex=0;map.ariaLabel=T('drag');
  map.onpointerdown=e=>{if(pose){drag=[e.clientX,e.clientY,{...pose}];stack.push({...pose});map.setPointerCapture(e.pointerId);}};
  map.onpointermove=e=>{if(!drag)return;
    const scale=map.width/map.getBoundingClientRect().width/5.8;
    pose.x=drag[2].x+(e.clientX-drag[0])*scale;pose.y=drag[2].y+(e.clientY-drag[1])*scale;redraw();
  };
  map.onpointerup=map.onlostpointercapture=()=>{drag=null;};
  map.onkeydown=e=>{const arrow={ArrowUp:[0,-1],ArrowDown:[0,1],ArrowLeft:[-1,0],ArrowRight:[1,0]}[e.key];if(arrow){e.preventDefault();change(...arrow);}};
  const toggle=bar();
  for(const k of ['mask','hardware','old']){
    const l=el('label'),box=el('input');box.type='checkbox';box.checked=true;box.onchange=redraw;layers[k]=box;
    l.append(box,' '+T(k));toggle.append(l);
  }
  function diff(){
    if(!pose){status.textContent=T('unknown');return;}
    status.textContent=xy(current.sill)+' → '+xy(pose)+'  ·  '+fmt(pose.angle)+'°';
    return {id:current.id,scene:current.scene,revision:r.revision,prior:prior.get(current.id)||0,...pose,source:source.value.trim(),observedOn:date.value};
  }
  async function save(){
    const data=diff();if(!data)return;
    const requestFor=current.id;
    const response=await api('entrance-review/draft','POST',{...data,requestId:crypto.randomUUID()});
    prior.set(requestFor,response.seq);
    history.unshift({...response,entrance_id:requestFor});
    if(current.id!==requestFor)return;
    reset();
    const saved=JSON.parse(response.payload);
    pose={x:saved.x,y:saved.y,angle:saved.angle};source.value=saved.source;date.value=saved.observedOn;redraw();
    status.textContent=T(response.state==='DRAFT'?'saved':response.state==='CONFLICT'?'conflict':'held');
  }
  function download(){
    const data=diff();if(!data)return;
    const url=URL.createObjectURL(new Blob([JSON.stringify({base:r.base,modelHash:r.modelHash,before:current.sill,change:data},null,2)],{type:'application/json'}));
    const a=el('a');a.href=url;a.download=keyFor(current)+'-r'+r.revision+'.json';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);
  }
  left.append(toggle,map,el('small',T('key')),el('small',T('drag')),bar(step,act('←',()=>change(-1,0)),act('↑',()=>change(0,-1)),act('↓',()=>change(0,1)),act('→',()=>change(1,0)),act('↶ 1°',()=>change(0,0,-1)),act('↷ 1°',()=>change(0,0,1))),bar(btn('undo',()=>{if(stack.length){pose=stack.pop();redraw();}}),btn('reset',reset),btn('import',()=>input.click()),input),choices);
  right.append(el('small',T('floor')+' · '+T('inside')),land,info,source,date,bar(btn('preview',diff),btn('export',download),button(T('save'),save,'primary')),status,logs);
  cols.append(left,right);
  dialog.append(bar(el('h2',CampusLocale.t('door.edit')),el('small','R'+r.revision),btn('close',()=>dialog.close())),el('small',CampusLocale.t('door.hint')),bar(building,pick,btn('previous',()=>next(-1)),btn('next',()=>next(1))),cols);
  dialog.onclose=()=>{dialog.remove();window.removeEventListener('hashchange',close);};
  const close=()=>dialog.close();
  window.addEventListener('hashchange',close);
  document.body.append(dialog);dialog.showModal();populate(r.doors[65].id);
}
