// Per-device wardrobe. Never sends a trial outfit or partner pose over Pond.
export function validLook(data,value){
  return Array.isArray(value)&&value.length===data.fields.length&&value.every((v,i)=>
    Number.isInteger(v)&&v>=0&&v<data.fields[i].names.length);
}
export function atelier(s,j,L,stop,getStride,toast,localId){
  const data=s.data.cast.atelier;
  const root=document.createElement('dialog'),bubble=document.createElement('div');
  root.id='atelier29';bubble.className='reply29';bubble.hidden=true;
  document.body.append(root,bubble);
  s.bubble29=bubble;s.mood29=0;s.pair29=false;
  const msg=k=>L.inLanguage(L.contentLocale(),'atelier.'+k);
  const local=pair=>{
    const label=pair[j.lang==='en'?1:0].trim();
    return L.script(({'水庭来信':'校园日常','Water Court':'Campus casual','水庭白鹭':'白鹭'})[label]||label);
  };
  let scope='',draft=[],previous=[],saved,remaining=0,wheel=false,page=0,chosen=-1,yaw=0,lastX=null;
  function owner(){
    const path='dku.atelier29.'+localId();
    if(scope===path)return;
    if(root.open)finish(false);
    scope=path;s.looks29={};s.mood29=0;s.pair29=false;remaining=0;
    try{
      const v=JSON.parse(localStorage.getItem(scope)||'{}');
      for(const k of Object.keys(data.defaults))if(validLook(data,v?.[k]))s.looks29[k]=v[k];
    }catch{/* Storage can be unavailable, keep session-only looks. */}
  }
  owner();
  const tabs=()=>wheel?['mood','act','pair']:['base','wear','gear','sets'];
  function preview(key){
    Object.assign(s,{closeup:true,demo:key,portraitYaw:0,portraitZoom:1,pair29:false});
    const stride=getStride();
    if(stride)Object.assign(stride,{elapsed:0,yaw:0,requested:''});
  }
  function open(express=false){
    if(root.open)return;
    owner();stop();page=0;wheel=express;chosen=-1;
    saved=Object.fromEntries(['portraitZoom','portraitYaw','demo','closeup','portraitBackdrop','pair29'].map(k=>[k,s[k]]));
    yaw=getStride()?.yaw||0;
    if(!wheel){
      previous=[...(s.looks29[j.avatar]||data.defaults[j.avatar])];
      s.looks29[j.avatar]=draft=[...previous];s.portraitBackdrop=true;
      preview('listen');s.portraitZoom=2.38;s.portraitYaw=.11;
    }
    remaining=0;s.mood29=0;bubble.hidden=true;
    root.className=wheel?'express':'fitting';
    root.lang=L.contentLocale();root.dir='ltr';
    root.setAttribute('aria-label',msg(wheel?'wheel':'title'));
    root.showModal();render();
  }
  function finish(apply=false){
    if(!root.open)return;
    if(!wheel){
      if(apply){
        try{localStorage.setItem(scope,JSON.stringify(s.looks29));}catch{toast(L.t('ui.copy.error'));}
      }else s.looks29[j.avatar]=previous;
      Object.assign(s,saved,{dress29:null});
      if(getStride())getStride().yaw=yaw;
    }
    lastX=null;root.close();root.replaceChildren();stop();
  }
  function tab(i){
    page=i;
    if(!wheel){s.portraitYaw=.11;s.portraitZoom=[2.38,1.06,1.94,1.06][i];}
    render();
  }
  function select(i){
    chosen=i;
    draft=i===-1?[...data.defaults[j.avatar]]:i===-2?data.fields.map(f=>Math.floor(Math.random()*f.names.length)):[...data.sets[i].look];
    s.looks29[j.avatar]=draft;render();
  }
  function perform(i){
    finish();s.mood29=0;s.pair29=false;
    if(page===2){
      preview(data.pairs[i]);s.pair29=true;s.mood29=i===2?2:0;toast(msg('returnHint'));return;
    }
    const pose=page===0?data.reactions[i+1]:data.actions[i];
    if(data.props[pose]){preview(pose);s.portraitYaw=pose==='rail'?-.39:.29;return;}
    if(s.closeup){
      const {portraitZoom,portraitYaw}=s;
      preview(pose);Object.assign(s,{portraitZoom,portraitYaw});
    }else s.gesture=pose;
    if(!page){
      remaining=2.6;s.mood29=i+1;
      bubble.textContent=data.faces[i+1]+'   '+local(data.moods[i+1]);
    }
  }
  function el(parent,tag,cl='',text=''){
    const n=document.createElement(tag);
    n.className=cl;n.textContent=text;parent.append(n);return n;
  }
  function btn(parent,text,action,tone='',aria=text){
    const b=el(parent,'button',tone,text);
    b.type='button';b.onclick=action;b.setAttribute('aria-label',aria);return b;
  }
  function switcher(node){
    const row=el(node,'div','tabs29');
    tabs().forEach((k,i)=>btn(row,msg(k),()=>tab(i),i===page?'jade':'').setAttribute('aria-pressed',String(i===page)));
  }
  function radial(){
    const panel=el(root,'div','circle29');
    const hub=el(panel,'div','hub29');
    el(hub,'small','','D K U   /   0 2');
    el(hub,'strong','',msg(tabs()[page]));
    switcher(hub);btn(hub,msg('close'),()=>finish(),'gold');
    const items=[data.moods.slice(1),data.actions,data.pairs][page];
    items.forEach((item,i)=>{
      const t=i*2*Math.PI/items.length;
      const b=btn(panel,page?L.t('cast.'+item):data.faces[i+1]+'  '+local(item),()=>perform(i),'leaf29 '+(i?'':'gold'));
      b.style.left=50+36*Math.sin(t)+'%';b.style.top=50-36*Math.cos(t)+'%';
    });
    if(page===2)el(panel,'div','partner29',msg('guest'));
  }
  function render(){
    const idx=[...root.querySelectorAll('button')].indexOf(document.activeElement);
    root.replaceChildren();
    if(wheel){radial();}
    else{
      const panel=el(root,'section','paper29');
      const top=el(panel,'div','head29');
      el(top,'small','','D K U    /    S T U D I O    0 2');
      el(top,'strong','',msg('title'));
      btn(top,'×',()=>finish(),'gold',msg('close'));
      switcher(panel);
      const list=el(panel,'div','list29');
      if(page===3){
        data.sets.forEach((o,i)=>{
          const b=btn(list,'0'+(i+1)+'     '+local(o.name),()=>select(i),i===chosen?'jade':'');
          b.setAttribute('aria-pressed',String(i===chosen));
          el(b,'i').style.backgroundColor='#'+['234980','99304c','e97341','dbbd87','3a9083'][i];
        });
        btn(list,msg('shuffle'),()=>select(-2),'gold');
      }else for(const k of [[0,1,2],[3,4,5],[6,7,8,9]][page]){
        const f=data.fields[k],n=draft[k],count=f.names.length,group=el(list,'div','field29');
        const caption=el(group,'div','caption29',local(f.label));
        el(caption,'small','',String(n+1).padStart(2,'0')+'  /  '+String(count).padStart(2,'0'));
        const row=el(group,'div','row29');
        const step=d=>{draft[k]=(n+d+count)%count;chosen=-1;render();};
        btn(row,'‹',()=>step(-1),'',local(f.label)+' −');
        const value=el(row,'span','',local(f.names[n]));
        if(f.colors)el(value,'i').style.backgroundColor='#'+f.colors[n];
        btn(row,'›',()=>step(1),'',local(f.label)+' +');
      }
      el(panel,'small','hint29',msg('hint'));
      const row=el(panel,'div','save29');
      btn(row,msg('reset'),()=>select(-1));btn(row,msg('cancel'),()=>finish());
      btn(row,msg('save'),()=>finish(true),'jade');
      const controls=el(root,'div','spin29');
      btn(controls,'‹',()=>s.portraitYaw-=.62,'',msg('spin')+' −');
      btn(controls,msg(s.portraitZoom>1.35?'far':'near'),()=>{s.portraitZoom=s.portraitZoom>1.35?1.06:2.65;render();},'gold');
      btn(controls,'›',()=>s.portraitYaw+=.62,'',msg('spin')+' +');
      layout();
    }
    const controls=root.querySelectorAll('button');
    (controls[Math.max(0,idx)]||controls[0])?.focus({preventScroll:true});
  }
  function layout(){
    if(!root.open||wheel)return;
    const box=root.querySelector('.paper29').getBoundingClientRect();
    const narrow=box.width>innerWidth*.68;
    s.dress29=narrow?{x:0,y:box.height+12}:{x:box.width+32,y:0};
    if(narrow)s.dress29.factor=Math.max(.26,(innerHeight-box.height-20)/innerHeight);
  }
  root.oncancel=e=>{e.preventDefault();finish();};
  root.onkeydown=e=>{
    if(e.repeat||e.isComposing)return;
    if(e.code===(wheel?'KeyY':'KeyU')){e.preventDefault();e.stopPropagation();finish();}
    else if(wheel&&/^Digit[1-8]$/.test(e.code)&&+e.key<=[6,8,3][page])perform(+e.key-1);
    else if(!wheel&&['ArrowLeft','ArrowRight'].includes(e.code))s.portraitYaw+=e.code==='ArrowRight'?.28:-.28;
  };
  root.onpointerdown=e=>{
    if(!wheel&&e.target===root){lastX=e.clientX;root.setPointerCapture(e.pointerId);}
  };
  root.onpointermove=e=>{if(lastX!==null){s.portraitYaw+=(e.clientX-lastX)*.009;lastX=e.clientX;}};
  root.onlostpointercapture=root.onpointercancel=root.onpointerup=()=>lastX=null;
  window.addEventListener('resize',layout);
  return {open,active:()=>root.open,tick(dt,hidden){
    owner();
    if(remaining>0){
      remaining-=dt;
      if(remaining<=0)s.mood29=0;
      bubble.style.opacity=String(Math.min(1,Math.max(0,remaining*4)));
    }
    bubble.hidden=!s.mood29||remaining<=0||hidden||root.open;
  }};
}

// Paint the same magnolia postmark in output pixels. It is part of the download only.
export function postcard(canvas,s,j,L,camera){
  if(!camera)return;
  const result=document.createElement('canvas');
  s.shutter29=true;
  try{
    camera.draw(0,false);
    const ctx=result.getContext('2d');
    result.width=canvas.width;result.height=canvas.height;
    ctx.drawImage(canvas,0,0);
    const u=Math.min(result.width/1000,result.height/760),w=result.width/u,h=result.height/u;
    const paper='#fff9e9',ink='#14484b',gold='#c8914e',seal='#b24e3b';
    ctx.scale(u,u);
    const text=(x,y,px,value,color)=>{
      ctx.fillStyle=color;ctx.font=px+'px "Campus UI SC",system-ui,sans-serif';ctx.fillText(value,x,y);
    };
    const path=(pts,color,stroke=0)=>{
      ctx.beginPath();for(const [x,y] of pts)ctx.lineTo(x,y);
      if(stroke){ctx.lineWidth=stroke;ctx.strokeStyle=color;ctx.stroke();}
      else{ctx.fillStyle=color;ctx.fill();}
    };
    const points=(n,cb)=>Array.from({length:n},(_,i)=>cb(i));
    ctx.fillStyle=paper;
    for(const r of [[0,0,w,15],[0,h-56,w,56],[0,0,15,h],[w-15,0,15,h]])ctx.fillRect(...r);
    ctx.strokeStyle=gold;ctx.lineWidth=1.3;ctx.strokeRect(7,7,w-14,h-14);
    path([[8,h-56],[w-8,h-56]],gold,1.3);
    path([[40,14],[40,71],[124,86],[208,71],[208,14]],ink);
    text(57,42,19,'D K U   /   2 9',paper);text(58,64,13,'D K U   O N L I N E','#ffda97');
    const stamp=new Date().toLocaleDateString('sv-SE').replaceAll('-','.');
    text(43,h-25,20,L.t('ui.avatar.'+j.avatar)+'    /    '+L.t(s.demo?'cast.'+s.demo:'atelier.note'),ink);
    text(w-358,h-25,15,'K U N S H A N      '+stamp,ink);
    ctx.save();ctx.translate(w-104,h-108);
    ctx.fillStyle='#fff6d9dd';ctx.strokeStyle=seal;ctx.lineWidth=2;
    for(const r of [61,56,50]){ctx.beginPath();ctx.arc(0,0,r,0,Math.PI*2);if(r===61)ctx.fill();else ctx.stroke();}
    for(let i=0;i<3;i++)path(points(78,j=>[-128+j*1.46,15+i*7+4*Math.sin(j*.18)]),seal,1.7);
    for(const i of [-1,0,1]){
      ctx.save();ctx.translate(0,6);ctx.rotate(i*.81);
      path(points(26,j=>[9*Math.sin(j*Math.PI/13),-19+19*Math.cos(j*Math.PI/13)]),seal);ctx.restore();
      if(i)path([[i*6,8],[i*24,5]],seal,2);
    }
    text(-28,31,12,'D K U   2 9',seal);ctx.restore();
    for(const x of [18,w-18])for(const y of [18,h-18])
      path(points(8,i=>[x+Math.cos(i*Math.PI/4)*(i%2?3:11),y+Math.sin(i*Math.PI/4)*(i%2?3:11)]),gold);
  }finally{s.shutter29=false;}
  result.toBlob(blob=>{
    if(!blob)return;
    const a=document.createElement('a');a.href=URL.createObjectURL(blob);a.download='DKU-Card-'+Date.now()+'.png';
    a.click();setTimeout(()=>URL.revokeObjectURL(a.href),1000);
  });
}
