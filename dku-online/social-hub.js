(() => {
  'use strict';
  const params=new URLSearchParams(location.search);
  if(params.has('tab')&&!['space','posts'].includes(params.get('tab'))){
    location.replace('./rooms.html'+location.search+location.hash);return;
  }
  const $=s=>document.querySelector(s), space=$('#space'),posts=$('#posts'),cosmos=$('#cosmos'),orbits=$('#orbits'),dock=$('.dock');
  const dest=$('#destination'),destBody=$('#destination-body'),directory=window.DKUSpace;
  const make=(tag,cls,value)=>{const el=document.createElement(tag);if(cls)el.className=cls;if(value!==undefined)el.textContent=value;return el};
  const officials=directory.official,groups=directory.groups,projects=directory.projects;
  const memberships=[...groups,...projects],defaultJoined=memberships.filter(g=>g.joined).map(g=>g.id), storageKey='dku-space-membership-v1';
  function readJoined(){try{const list=JSON.parse(localStorage.getItem(storageKey));if(Array.isArray(list))return memberships.filter(g=>list.includes(g.id)).map(g=>g.id)}catch{}return [...defaultJoined]}
  let joined=readJoined();
  const layers=['club','circle'], layerName={club:'Clubs',circle:'Circles'};
  const rotation={club:0,circle:0},turns={};
  const fullTurn=Math.PI*2, arc=Math.PI/2;
  const orbitItems={club:[],circle:[]},lanes={};
  const projectNodes=[],starPath=$('.star-track circle').transform.baseVal.getItem(0).matrix;
  const drift={club:.055,circle:-.041,project:.026},coast={club:0,circle:0};
  const decayTime=.2; // seconds for flick speed to fall to 1/e
  let orbitBox,projectBox,starPhase=0,friendPhase=0,motionFrame=0,lastTick=null;
  // The orbit box ends at the sun's centre, half a radius inside the right edge.
  const tracks={friends:[.56,.57],club:[.70,.82],circle:[.93,1.11]};
  const center=[1,1],friendAngle=Math.PI+arc*.43,friendSweep=.10;
  const reduce=matchMedia('(prefers-reduced-motion: reduce)');
  let current='',routeToken=0,flight=null,restoreNode='sol',keyboardNavigation=false;
  const roomEntries=[...groups,...projects,...officials];
  const controls=$('.orbit-controls'),nodes=$('#planets');
  const modulo=(x,m)=>((x%m)+m)%m;
  function node(id,name,skin,cls){
    const b=make('button','planet '+cls);b.type='button';b.dataset.node=id;b.setAttribute('aria-label',name);
    const body=make('span','orb-face');body.dataset.skin=skin;body.setAttribute('aria-hidden','true');
    const caption=make('span','planet-name',name);if(id==='sol')caption.append(make('small','','Find chats'));
    if(['water','violet','amber','slate'].includes(skin))b.classList.add('ringed','rings-'+skin);
    b.append(body,caption);return b;
  }
  function mountMap(){
    for(const [layer,[rx,ry]] of Object.entries(tracks)){
      const ellipse=document.createElementNS('http://www.w3.org/2000/svg','ellipse');
      for(const [key,value] of Object.entries({cx:center[0]*1000,cy:center[1]*1000,rx:rx*1000,ry:ry*1000,class:'trajectory-'+layer}))ellipse.setAttribute(key,value);
      $('#trajectories').append(ellipse);
    }
    for(const p of projects){
      const b=make('button','project-button');b.type='button';b.dataset.node=p.id;
      projectNodes.push({el:b,angle:p.orbitDegrees*Math.PI/180});
      const star=make('span','project-star');star.setAttribute('aria-hidden','true');
      b.append(star,make('span','star-name',p.name));$('#projects').append(b);
    }
    for(const layer of layers){
      const row=make('div','orbit-control');row.setAttribute('role','group');row.setAttribute('aria-label',layerName[layer]+' orbit');
      for(const direction of [-1,1]){
        const b=make('button','',direction<0?'‹':'›');b.type='button';b.dataset.orbit=layer;b.dataset.step=direction;
        b.setAttribute('aria-label',(direction<0?'Previous ':'Next ')+layerName[layer].toLowerCase());row.append(b);
        if(direction===-1)row.append(make('span','',layerName[layer]));
      }
      const picker=make('select');picker.hidden=true;picker.setAttribute('aria-label','Open one of your '+layerName[layer].toLowerCase());
      picker.addEventListener('change',()=>{if(picker.value)openNode(picker.value);picker.selectedIndex=0});
      row.append(picker);
      controls.append(row);
    }
    nodes.append(node('sol','DKU Official','sol','sol'),node('people','Friends','water','friends'));
    for(const g of groups)nodes.append(node(g.id,g.name,g.skin,g.layer));
    layout();
  }
  function position(el,x,y){el.style.left=x*100+'%';el.style.top=y*100+'%'}
  function pointOnStarPath(angle){
    const u=Math.cos(angle),v=Math.sin(angle);
    return {x:(starPath.a*u+starPath.c*v+starPath.e)*projectBox.width/100,
      y:(starPath.b*u+starPath.d*v+starPath.f)*projectBox.height/100};
  }
  function renderProjects(){
    if(!projectBox?.width)return;
    for(const {el,angle} of projectNodes){
      if(el.hidden)continue;
      const {x,y}=pointOnStarPath(angle+starPhase);
      el.style.transform='translate3d('+x+'px,'+y+'px,0) translate(-50%,-50%)';
    }
  }
  function pointOnOrbit(layer,a){
    const [rx,ry]=tracks[layer];
    return {x:orbitBox.right+orbitBox.width*rx*Math.cos(a),y:orbitBox.bottom+orbitBox.height*ry*Math.sin(a)};
  }
  function footprint(el){
    const label=el.lastElementChild,ring=Number(getComputedStyle(el).getPropertyValue('--ring-width'))||1;
    return {body:Math.max(el.offsetWidth,el.firstElementChild.offsetWidth*ring)/2+3,label:label.offsetWidth/2+3,above:el.offsetHeight/2+3,below:el.offsetHeight/2+label.offsetHeight+6};
  }
  function boxAt({x,y},size){
    const r={left:x-size.body,right:x+size.body,top:y-size.above,bottom:y+size.above};
    const lx=Math.max(size.label,Math.min(innerWidth-size.label,x));
    const caption={left:lx-size.label,right:lx+size.label,top:r.bottom,bottom:y+size.below};
    return {left:Math.min(r.left,caption.left),right:Math.max(r.right,caption.right),top:r.top,bottom:caption.bottom,parts:[r,caption]};
  }
  function intersect(a,b){return a.left<b.right&&a.right>b.left&&a.top<b.bottom&&a.bottom>b.top}
  function overlaps(a,b){
    return intersect(a,b)&&(a.parts||[a]).some(p=>(b.parts||[b]).some(q=>intersect(p,q)));
  }
  function sampleOrbit(layer,size,reserved,sun){
    const sky=space.getBoundingClientRect(),bottom=dock.getBoundingClientRect().top,step=Math.min(.016,4/Math.max(orbitBox.width,orbitBox.height));
    const points=[];
    for(let a=Math.PI-.49;a<=1.5*Math.PI+.30;a+=step){
      const box=boxAt(pointOnOrbit(layer,a),size);
      if(box.left<sky.left||box.right>sky.right||box.top<sky.top||box.bottom>bottom)continue;
      const dx=Math.max(box.left-orbitBox.right,0,orbitBox.right-box.right);
      const dy=Math.max(box.top-orbitBox.bottom,0,orbitBox.bottom-box.bottom);
      if(Math.hypot(dx,dy)<sun.width/2+4||reserved.some(r=>overlaps(r,box)))continue;
      points.push({a,box});
    }
    return {points,step};
  }
  function fittedSlots(points,count){
    if(!points.length)return [];
    const spread=Array.from({length:count},(_,i)=>points[Math.round((points.length-1)*(count===1?.5:.06+.88*i/(count-1)))]);
    if(spread.every((p,i)=>spread.slice(0,i).every(q=>!overlaps(p.box,q.box))))return spread;
    const slots=[];
    for(const p of points)if(slots.every(q=>!overlaps(p.box,q.box)))slots.push(p);
    if(slots.length<=count)return slots;
    return Array.from({length:count},(_,i)=>slots[Math.round(i*(slots.length-1)/(count-1))]);
  }
  function layoutOrbit(layer,reserved,sun){
    const members=Array.from(nodes.querySelectorAll('.'+layer)).filter(el=>{
      el.hidden=!joined.includes(el.dataset.node);return !el.hidden;
    });
    const items=orbitItems[layer]=[],lane=lanes[layer]={overflow:false};
    if(!members.length)return;
    const sizes=members.map(footprint);
    const size=Object.fromEntries(Object.keys(sizes[0]).map(k=>[k,Math.max(...sizes.map(s=>s[k]))]));
    const {points,step}=sampleOrbit(layer,size,reserved,sun),slots=fittedSlots(points,members.length);
    if(!slots.length){lane.picker=true;members.forEach(el=>{el.hidden=true});return}
    lane.overflow=members.length>1;
    if(!lane.overflow){
      const slot=slots[0];
      const run=[slot];
      for(const direction of [-1,1]){
        for(let i=points.indexOf(slot)+direction;i>=0&&i<points.length;i+=direction){
          const p=points[i];
          if(Math.abs(p.a-points[i-direction].a)>step*1.5||Math.abs(p.a-slot.a)>.22)break;
          run.push(p);
        }
      }
      lane.sweep=Math.min(Math.max(...run.map(p=>p.a-slot.a)),Math.max(...run.map(p=>slot.a-p.a)));
      items.push({el:members[0],label:sizes[0].label,angle:slot.a});
      reserved.push(...run.map(p=>p.box));
    }else{
      // The moving lane reserves its whole sweep for the other orbit.
      // Its pitch clears the widest artwork and caption throughout the ellipse.
      const runs=[];
      for(const p of points){
        const run=runs.at(-1);
        if(run&&p.a-run.at(-1).a<step*1.5)run.push(p);else runs.push([p]);
      }
      const run=runs.reduce((a,b)=>a.length>=b.length?a:b);
      let clearance=0;
      for(let i=0;i<run.length;i++)for(let j=i+1;j<run.length;j++){
        if(overlaps(run[i].box,run[j].box))clearance=Math.max(clearance,run[j].a-run[i].a);
      }
      lane.start=run[0].a;lane.end=run.at(-1).a+step*.25;
      const span=lane.end-lane.start,pitch=Math.min(span,Math.max(clearance+2*step,span/(members.length-1)));
      const visible=Math.floor(span*.90/pitch)+1;
      lane.period=pitch*members.length;lane.anchor=lane.start+(span-(visible-1)*pitch)/2;
      members.forEach((el,i)=>items.push({el,label:sizes[i].label,angle:lane.anchor+i*pitch}));
      reserved.push(...run.map(p=>p.box));
    }
  }
  function renderOrbit(layer){
    const lane=lanes[layer];
    for(const {el,angle,label} of orbitItems[layer]){
      let a=angle,opacity=1;
      if(lane.overflow){
        a=lane.start+modulo(angle+rotation[layer]-lane.start,lane.period);
        el.hidden=a>=lane.end-1e-8;
        if(el.hidden)continue;
        const fade=Math.min(.025,(lane.end-lane.start)/8);
        opacity=Math.min(1,(a-lane.start)/fade,(lane.end-a)/fade);
      }
      a+=(lane.sweep||0)*Math.sin(rotation[layer]);
      const p=pointOnOrbit(layer,a);
      el.lastElementChild.style.transform='translateX('+(Math.max(label,Math.min(innerWidth-label,p.x))-p.x)+'px)';
      el.style.opacity=opacity;el.style.transform='translate3d('+(p.x-orbitBox.left)+'px,'+(p.y-orbitBox.top)+'px,0) translate(-50%,-50%)';
    }
  }
  function renderFriends(){
    const angle=friendAngle+friendSweep*Math.sin(friendPhase);
    const [rx,ry]=tracks.friends;
    position(nodes.querySelector('.friends'),center[0]+rx*Math.cos(angle),center[1]+ry*Math.sin(angle));
  }
  function layout(){
    orbitBox=orbits.getBoundingClientRect();
    if(!orbitBox.width||!orbitBox.height)return;
    tracks.circle[0]=Math.min(.93,1-48/orbitBox.width);
    $('.trajectory-circle').setAttribute('rx',tracks.circle[0]*1000);
    for(const star of $('#projects').children)star.hidden=!joined.includes(star.dataset.node);
    $('.project-field').hidden=!projects.some(p=>joined.includes(p.id));
    projectBox=$('#projects').getBoundingClientRect();
    renderProjects();
    position(nodes.querySelector('[data-node=sol]'),...center);
    renderFriends();
    const friends=nodes.querySelector('.friends'),sun=nodes.querySelector('.sol').getBoundingClientRect();
    const reserved=Array.from({length:13},(_,i)=>
      boxAt(pointOnOrbit('friends',friendAngle+friendSweep*(i/6-1)),footprint(friends)));
    reserved.push($('.space-title').getBoundingClientRect());
    const stars=projectNodes.filter(({el})=>!el.hidden);
    if(stars.length){
      const starSize={body:Math.max(...stars.map(({el})=>el.offsetWidth))/2+2,label:Math.max(...stars.map(({el})=>el.lastElementChild.offsetWidth))/2+2,above:Math.max(...stars.map(({el})=>el.offsetHeight))/2+2,below:Math.max(...stars.map(({el})=>el.offsetHeight/2+el.lastElementChild.offsetHeight))+4};
      for(let i=0;i<90;i++){
        const p=pointOnStarPath(fullTurn*i/90);
        reserved.push(boxAt({x:projectBox.left+p.x,y:projectBox.top+p.y},starSize));
      }
    }
    const rows=layers.map(layer=>controls.querySelector('[data-orbit="'+layer+'"]').parentElement);
    const accounted=new Set();
    for(;;){
      const obstacles=reserved.slice();
      for(const layer of layers)layoutOrbit(layer,obstacles,sun);
      const extra=rows.filter((row,i)=>(lanes[layers[i]].overflow||lanes[layers[i]].picker)&&!accounted.has(row));
      if(!extra.length)break;
      for(const row of extra){accounted.add(row);reserved.push(row.getBoundingClientRect())}
    }
    layers.forEach((layer,i)=>{
      const lane=lanes[layer],row=rows[i],picker=row.querySelector('select');
      row.style.visibility=lane.overflow||lane.picker?'visible':'hidden';
      picker.hidden=!lane.picker;
      if(lane.picker){
        picker.replaceChildren(new Option(layerName[layer],''));
        for(const g of groups.filter(g=>g.layer===layer&&joined.includes(g.id)))picker.add(new Option(g.name,g.id));
      }
      if(!lanes[layer].overflow){rotation[layer]=0;coast[layer]=0;stopTurn(layer)}
      renderOrbit(layer);
    });
    $('#orbit-hint').hidden=!layers.some(layer=>lanes[layer].overflow);
  }
  function canDrift(){return current==='space'&&!space.hidden&&!space.inert&&!flight&&!document.hidden&&!reduce.matches}
  function stopMotion(){
    cancelAnimationFrame(motionFrame);motionFrame=0;lastTick=null;
    for(const layer of layers)coast[layer]=0;
  }
  function startMotion(){
    if(!motionFrame&&canDrift())motionFrame=requestAnimationFrame(tickMotion);
  }
  function tickMotion(now){
    motionFrame=0;
    if(!canDrift()){lastTick=null;return}
    const dt=lastTick===null?0:Math.min((now-lastTick)/1000,.08);lastTick=now;
    const decay=Math.exp(-dt/decayTime);
    const keyboardFocus=keyboardNavigation?document.activeElement:null;
    for(const layer of layers){
      const lane=lanes[layer];
      if(!lane||turns[layer]||drag?.layer===layer||keyboardFocus?.classList.contains(layer)
          ||drag?.node?.classList.contains(layer))continue;
      if(!lane.overflow){
        if(lane.sweep){
          rotation[layer]=modulo(rotation[layer]+Math.sign(drift[layer])*.24*dt,fullTurn);
          renderOrbit(layer);
        }
        continue;
      }
      // Integrate the exponential over the frame so the coast distance is refresh-rate independent.
      rotation[layer]=modulo(rotation[layer]+drift[layer]*dt+coast[layer]*decayTime*(1-decay),lanes[layer].period);
      coast[layer]*=decay;
      if(Math.abs(coast[layer])<.006)coast[layer]=0;
      renderOrbit(layer);
    }
    if(!drag?.node?.classList.contains('friends')&&!keyboardFocus?.classList.contains('friends')){
      friendPhase=modulo(friendPhase+.25*dt,fullTurn);
      renderFriends();
    }
    if(!drag?.node?.classList.contains('project-button')&&!keyboardFocus?.classList.contains('project-button')){
      starPhase=modulo(starPhase+drift.project*dt,fullTurn);
      renderProjects();
    }
    startMotion();
  }
  function stopTurn(layer){if(turns[layer])cancelAnimationFrame(turns[layer].frame);delete turns[layer]}
  function turn(layer,step){
    const items=orbitItems[layer],n=items.length,lane=lanes[layer];if(!lane?.overflow)return;
    coast[layer]=0;
    const from=rotation[layer],anchor=lane.anchor;
    const shortest=a=>modulo(a+lane.period/2,lane.period)-lane.period/2;
    const distance=item=>Math.abs(shortest(item.angle+from-anchor));
    const nearest=items.reduce((best,item,i)=>distance(item)<distance(items[best])?i:best,0);
    const index=modulo((turns[layer]?.index??nearest)+step,n);
    const goal=anchor-items[index].angle;
    const delta=shortest(goal-from);
    stopTurn(layer);
    if(reduce.matches){rotation[layer]=goal;renderOrbit(layer);return}
    const start=performance.now(),anim={index,frame:0};turns[layer]=anim;
    function tick(now){
      const t=Math.min(1,(now-start)/440);rotation[layer]=from+delta*(1-Math.cos(Math.PI*t))/2;renderOrbit(layer);
      if(t<1)anim.frame=requestAnimationFrame(tick);else{rotation[layer]=goal;delete turns[layer]}
    }
    anim.frame=requestAnimationFrame(tick);
  }
  function signedAngle(a){return Math.atan2(Math.sin(a),Math.cos(a))}
  function orbitAngle(layer,x,y){
    const rect=orbitBox,[rx,ry]=tracks[layer];
    return Math.atan2(((y-rect.top)/rect.height-center[1])/ry,((x-rect.left)/rect.width-center[0])/rx);
  }
  function ringAt(e){
    if(!space.contains(e.target)||!orbitBox?.width||!orbitBox.height)return null;
    const hit=e.target.closest('button,a,select');
    if(hit)return layers.find(layer=>lanes[layer]?.overflow&&hit.classList.contains('planet')&&hit.classList.contains(layer))||null;
    const dx=e.clientX-orbitBox.left-center[0]*orbitBox.width,dy=e.clientY-orbitBox.top-center[1]*orbitBox.height;
    if(!dx&&!dy)return null;
    let selected=null,best=25; // A fingertip-sized hit area along each drawn trajectory.
    for(const layer of layers){
      if(!lanes[layer]?.overflow)continue;
      const rx=tracks[layer][0]*orbitBox.width,ry=tracks[layer][1]*orbitBox.height;
      const u=dx/rx,v=dy/ry,r=Math.hypot(u,v);
      const distance=Math.abs(r-1)*r/Math.hypot(u/rx,v/ry);
      if(distance<best){best=distance;selected=layer}
    }
    return selected;
  }
  function stars(){
    const canvas=$('#starfield'),rect=space.getBoundingClientRect();if(!rect.width||!rect.height)return;
    const w=rect.width,h=rect.height,d=Math.min(2,devicePixelRatio||1);
    canvas.width=Math.round(w*d);canvas.height=Math.round(h*d);
    const c=canvas.getContext('2d');c.scale(d,d);let seed=397;
    const rnd=()=>{seed=(seed*16807)%2147483647;return seed/2147483647};
    const count=Math.min(1200,Math.round(w*h/850));
    for(let i=0;i<count;i++){
      const u=rnd();
      // The faintest stars also gather along an irregular band across the upper sky.
      const y=i%3===0?(.39-.22*u+.065*Math.sin(5*u)+(rnd()+rnd()+rnd()-1.5)*.16)*h:rnd()*h;
      const x=u*w,r=.28+rnd()**5*1.45,a=.21+rnd()*.68;
      const color=i%9===0?'255,215,184':'201,224,255';
      if(r>1.57){
        const glow=c.createRadialGradient(x,y,0,x,y,5*r);
        glow.addColorStop(0,'rgba('+color+',.32)');glow.addColorStop(1,'rgba('+color+',0)');
        c.fillStyle=glow;c.fillRect(x-5*r,y-5*r,10*r,10*r);
        c.fillStyle='rgba('+color+',.38)';c.fillRect(x-3.2,y-.35,6.4,.7);c.fillRect(x-.35,y-3.2,.7,6.4);
      }
      c.fillStyle='rgba('+color+','+a+')';c.beginPath();c.arc(x,y,r,0,Math.PI*2);c.fill();
    }
  }
  const normal=raw=>{
    if(raw==='posts')return raw;
    if(['space/official','space/people',...officials.map(x=>'space/official/'+x.id),...joined.map(id=>'space/'+id)].includes(raw))return raw;
    return 'space';
  };
  function target(){return normal(location.hash.slice(1)||params.get('tab')||'space')}
  function go(path){
    if(current===path)return;
    history.pushState({dkuSocial:true,from:current},'',location.pathname+location.search+'#'+path);route();
  }
  function openNode(id){go('space/'+(id==='sol'?'official':id))}
  function animateFlight(entering,progress){
    if(reduce.matches||!cosmos.animate)return Promise.resolve();
    const target=cosmos.querySelector('[data-node="'+restoreNode+'"]:not([hidden])')||cosmos.querySelector('.sol');
    const body=target.querySelector('.orb-face,.project-star').getBoundingClientRect();
    const sky=space.getBoundingClientRect();
    const x=body.left+body.width/2-sky.left,y=body.top+body.height/2-sky.top;
    const pan='translate('+(sky.width/2-x)+'px,'+(sky.height/2-y)+'px)';
    const zoom=Math.max(4,1.15*Math.hypot(sky.width,sky.height)/body.width);
    cosmos.style.transformOrigin=x+'px '+y+'px';
    target.classList.add('flight-target');
    cosmos.classList.add('in-flight');
    const duration=entering?720:420;
    flight=cosmos.animate([
      {transform:'translate(0px,0px) scale(1)',opacity:1,easing:'cubic-bezier(.32,0,.22,1)'},
      {offset:.50,transform:pan+' scale(1.24)',opacity:1,easing:'ease-in'},
      {offset:.73,transform:pan+' scale(2)',opacity:1,easing:'ease-in'},
      {transform:pan+' scale('+zoom+')',opacity:0}
    ],{duration,direction:entering?'normal':'reverse',fill:'both'});
    if(progress!=null)flight.currentTime=duration*(entering?progress:1-progress);
    return flight.finished.catch(()=>{});
  }
  function cleanFlight(){
    if(flight){flight.cancel();flight=null}
    cosmos.querySelector('.flight-target')?.classList.remove('flight-target');
    cosmos.classList.remove('in-flight');cosmos.style.transformOrigin='';
  }
  let sectionFade=null;
  function finishSectionFade(){
    if(!sectionFade)return;
    const {incoming,outgoing,animation}=sectionFade;sectionFade=null;
    animation.cancel();outgoing.hidden=true;outgoing.inert=false;incoming.style.zIndex='';
  }
  function fadeBetweenTabs(next){
    if(reduce.matches||!space.animate)return;
    const incoming=next==='space'?space:posts,outgoing=next==='space'?posts:space;
    outgoing.hidden=false;outgoing.inert=true;incoming.style.zIndex='1';
    const animation=incoming.animate([{opacity:0},{opacity:1}],{duration:280,easing:'ease-in-out'});
    sectionFade={incoming,outgoing,animation};
    animation.onfinish=()=>{if(sectionFade?.animation===animation)finishSectionFade()};
  }
  function displayOfficial(){
    const panel=make('section','directory');
    const profile=make('div','official-profile'),sun=make('span','orb-face');sun.dataset.skin='sol';sun.setAttribute('aria-hidden','true');
    const copy=make('div');copy.append(make('h1','','DKU Official'),make('p','','Official channels and chat discovery'));profile.append(sun,copy);panel.append(profile,make('h2','','Official channels'));
    const channels=make('div','official-channels');
    for(const entry of officials){const b=make('button','','# '+entry.name);b.dataset.official=entry.id;channels.append(b)}panel.append(channels);
    const sections=[['Discover clubs',groups.filter(g=>g.layer==='club')],['Your circle invitations',groups.filter(g=>g.layer==='circle')],['Projects',projects]];
    for(const [title,list] of sections){
      panel.append(make('h2','',title));
      for(const g of list){
        const row=make('div','group-row'),face=make('span',g.skin?'orb-face':'project-star');if(g.skin)face.dataset.skin=g.skin;face.setAttribute('aria-hidden','true');const member=joined.includes(g.id);
        row.append(face,make('strong','',g.name));
        if(member){const open=make('button','',CampusLocale.t('orbit.open'));open.dataset.openGroup=g.id;open.setAttribute('aria-label',CampusLocale.t('orbit.open')+' '+g.name);row.append(open)}
        const b=make('button','',member?CampusLocale.t('orbit.leave'):CampusLocale.t('orbit.join'));b.dataset.join=g.id;b.setAttribute('aria-label',(member?CampusLocale.t('orbit.leave'):CampusLocale.t('orbit.join'))+' '+g.name);row.append(b);panel.append(row);
      }
    }
    const lookup=make('input','star-lookup');
    lookup.type='search';
    lookup.placeholder=CampusLocale.t('pond.directory');
    lookup.setAttribute('aria-label',lookup.placeholder);
    const total=make('small');
    total.setAttribute('role','status');
    panel.insertBefore(lookup,channels);
    panel.insertBefore(total,channels);
    lookup.addEventListener('input',()=>{
      const q=lookup.value.trim().normalize('NFKC').toLowerCase();
      let count=0;
      for(const item of panel.querySelectorAll('.group-row,[data-official]')){
        const label=(item.querySelector('strong')||item).textContent;
        item.hidden=!label.normalize('NFKC').toLowerCase().includes(q);
        if(!item.hidden)count++;
      }
      total.textContent=String(count);
    });
    destBody.replaceChildren(panel);
  }
  function showDestination(path){
    const key=path.split('/').at(-1),official=path==='space/official',entry=roomEntries.find(g=>g.id===key);
    $('#depart').textContent=(path.startsWith('space/official/')||history.state?.from==='space/official')?CampusLocale.t('orbit.official'):CampusLocale.t('orbit.back');
    $('#destination-title').textContent=official?CampusLocale.t('orbit.account'):key==='people'?CampusLocale.t('orbit.friends'):entry.name;
    if(official){displayOfficial();window.campusLive?.bind(destBody,'point:south-gate-space');return}
    const query=new URLSearchParams({embed:'space'});
    if(key==='people')query.set('tab','people');else if(entry.room){query.set('server',entry.server);query.set('room',entry.room)}else query.set('group',key);
    const frame=make('iframe');frame.title=key==='people'?'Friends bubble ocean':entry.name+' chat';
    frame.src='./rooms.html?'+query;destBody.replaceChildren(frame);
    if(entry?.layer==='club')window.campusLive?.bind(destBody,'club:'+entry.id);
  }
  async function route(){
    const next=target();if(next===current)return;
    finishSectionFade();
    cancelDrag();stopMotion();layers.forEach(stopTurn);
    const token=++routeToken,previous=current,wasInside=previous.startsWith('space/'),inside=next.startsWith('space/');
    const previousNode=restoreNode,progress=flight?.effect.getComputedTiming().progress;
    current=next;cleanFlight();
    if(document.querySelector('dialog[open]'))document.querySelector('dialog[open]').close();
    document.body.dataset.section=next==='posts'?'posts':'space';document.title=(next==='posts'?CampusLocale.t('orbit.posts'):inside?CampusLocale.t('orbit.chat'):CampusLocale.t('orbit.home'))+' · DKU Online';
    for(const b of dock.querySelectorAll('[data-tab]')){if(b.dataset.tab===next)b.setAttribute('aria-current','page');else b.removeAttribute('aria-current')}
    dock.hidden=inside;$('#create-post').hidden=next!=='posts';posts.hidden=next!=='posts';space.hidden=next==='posts';
    if(inside){
      if(!wasInside)restoreNode=next.startsWith('space/official')?'sol':next.split('/').at(-1);
      if(!wasInside&&previous==='space'){
        dest.hidden=true;
        space.inert=true;await animateFlight(true,previousNode===restoreNode?progress:null);if(token!==routeToken)return;
      }
      space.hidden=true;space.inert=false;cleanFlight();dest.hidden=false;showDestination(next);$('#depart').focus({preventScroll:true});
    }else{
      dest.hidden=true;destBody.replaceChildren();space.inert=false;
      if(next==='space'){
        stars();layout();
        if(wasInside){
          space.inert=true;await animateFlight(false,progress);if(token!==routeToken)return;
          cleanFlight();space.inert=false;layout();document.querySelector('[data-node="'+restoreNode+'"]:not([hidden])')?.focus({preventScroll:true});
        }
        startMotion();
      }
      if(previous==='space'||previous==='posts')fadeBetweenTabs(next);
    }
  }
  let suppressClick=false;
  document.addEventListener('pointerdown',e=>{if(e.isPrimary){suppressClick=false;keyboardNavigation=false}},true);
  document.addEventListener('click',e=>{
    if(suppressClick&&e.detail>0){e.preventDefault();e.stopPropagation();suppressClick=false;return}
    const b=e.target.closest('button');if(!b)return;const d=b.dataset;
    if(d.tab)go(d.tab);
    if(d.node)openNode(d.node);
    if(d.orbit)turn(d.orbit,Number(d.step));
    if(d.official)go('space/official/'+d.official);
    if(d.openGroup)go('space/'+d.openGroup);
    if(b.id==='depart'){
      const parent=current.startsWith('space/official/')||history.state?.from==='space/official'?'space/official':'space';
      if(history.state?.from===parent)history.back();else{history.replaceState({dkuSocial:true},'',location.pathname+location.search+'#'+parent);route()}
    }
    if(d.join){
      const leaving=joined.includes(d.join);
      joined=leaving?joined.filter(id=>id!==d.join):[...joined,d.join];
      try{localStorage.setItem(storageKey,JSON.stringify(joined))}catch{$('#feedback').textContent=CampusLocale.t('orbit.local')}
      const layer=groups.find(g=>g.id===d.join)?.layer;if(layer){stopTurn(layer);rotation[layer]=0}
      displayOfficial();layout();destBody.querySelector('[data-join="'+d.join+'"]').focus({preventScroll:true});
    }
  },true);
  window.addEventListener('popstate',route);window.addEventListener('hashchange',route);
  window.addEventListener('storage',e=>{if(e.key===storageKey){cancelDrag();layers.forEach(stopTurn);joined=readJoined();layout();if(current==='space/official')displayOfficial();else if(target()!==current)route()}});
  let drag=null,sideways=0,lastHorizontal=0;
  function atRoot(){return (current==='space'||current==='posts')&&!document.querySelector('dialog[open]')}
  $('#social-main').addEventListener('pointerdown',e=>{
    if(!atRoot()||flight||!e.isPrimary||e.button!==0)return;
    const layer=current==='space'?ringAt(e):null;
    if(layer){stopTurn(layer);coast[layer]=0}
    drag={id:e.pointerId,x:e.clientX,y:e.clientY,layer,node:e.target.closest('button[data-node]'),
      angle:layer?orbitAngle(layer,e.clientX,e.clientY):0,speed:0,sampleTime:e.timeStamp,moved:false,frame:0};
  });
  function followPointer(e){
    if(!drag||e.pointerId!==drag.id)return;
    if(!drag.moved){
      if(Math.hypot(e.clientX-drag.x,e.clientY-drag.y)<5)return;
      drag.moved=true;
      // Capture on the sky: the original planet can move off screen during this swipe.
      if(drag.layer&&e.type==='pointermove')space.setPointerCapture(e.pointerId);
    }
    if(!drag.layer)return;
    const angle=orbitAngle(drag.layer,e.clientX,e.clientY),step=signedAngle(angle-drag.angle);
    if(!step)return;
    const dt=Math.max(.001,(e.timeStamp-drag.sampleTime)/1000);
    drag.speed+=(1-Math.exp(-dt/.04))*(step/dt-drag.speed);
    drag.sampleTime=e.timeStamp;drag.angle=angle;
    rotation[drag.layer]=modulo(rotation[drag.layer]+step,lanes[drag.layer].period);
    if(!drag.frame)drag.frame=requestAnimationFrame(()=>{drag.frame=0;renderOrbit(drag.layer)});
  }
  function cancelDrag(){
    if(!drag)return;
    const last=drag;drag=null;
    if(last.frame){cancelAnimationFrame(last.frame);renderOrbit(last.layer)}
    if(space.hasPointerCapture(last.id))space.releasePointerCapture(last.id);
    if(last.moved)suppressClick=true;
  }
  document.addEventListener('pointermove',followPointer);
  document.addEventListener('pointerup',e=>{
    if(!drag||drag.id!==e.pointerId)return;
    followPointer(e);
    // Touch browsers can withhold their compatibility click just after a fast swipe.
    const tapped=e.pointerType==='touch'&&!drag.moved&&drag.node&&
      document.elementFromPoint(e.clientX,e.clientY)?.closest('button')===drag.node?drag.node:null;
    if(drag.layer&&drag.moved&&!reduce.matches){
      const age=e.timeStamp-drag.sampleTime;
      const speed=drag.speed*Math.exp(-age/55);
      if(age<110&&Math.abs(speed)>.16)coast[drag.layer]=Math.max(-.95,Math.min(.95,.6*speed))-drift[drag.layer];
    }
    const home=!drag.node&&!drag.layer&&atRoot()&&e.clientX-drag.x>65&&e.clientX-drag.x>Math.abs(e.clientY-drag.y)*1.45;
    cancelDrag();
    if(tapped){suppressClick=true;openNode(tapped.dataset.node)}
    else if(home){suppressClick=true;location.assign('./')}
  });
  document.addEventListener('pointercancel',e=>{if(e.pointerId===drag?.id)cancelDrag()});
  space.addEventListener('lostpointercapture',e=>{if(e.target===space&&e.pointerId===drag?.id)cancelDrag()});
  window.addEventListener('blur',cancelDrag);
  document.addEventListener('visibilitychange',()=>{
    if(document.hidden){cancelDrag();stopMotion()}else startMotion();
  });
  reduce.addEventListener('change',()=>{
    if(reduce.matches){finishSectionFade();stopMotion();layers.forEach(stopTurn);flight?.finish()}else startMotion();
  });
  $('#social-main').addEventListener('wheel',e=>{
    if(!atRoot()||drag||e.ctrlKey||e.metaKey)return;
    const now=performance.now();
    const layer=current==='space'?ringAt(e):null;
    if(layer){
      e.preventDefault();sideways=0;
      if(e.deltaMode===0){
        // Trackpads report content scroll; the fingers travel in the opposite direction.
        stopTurn(layer);coast[layer]=0;
        const start=orbitAngle(layer,e.clientX,e.clientY);
        const end=orbitAngle(layer,e.clientX-e.deltaX,e.clientY-e.deltaY);
        rotation[layer]=modulo(rotation[layer]+signedAngle(end-start),lanes[layer].period);renderOrbit(layer);
      }else turn(layer,Math.sign(e.deltaY||e.deltaX));
      return;
    }
    if(Math.abs(e.deltaX)>Math.abs(e.deltaY)*1.4){
      if(e.deltaX>=0){sideways=0;return}
      e.preventDefault();if(now-lastHorizontal>180)sideways=0;lastHorizontal=now;sideways-=e.deltaX*(e.deltaMode===1?14:1);
      if(sideways>=52)location.assign('./');return;
    }
  },{passive:false});
  document.addEventListener('keydown',e=>{
    keyboardNavigation=true;
    if(e.key==='Escape'&&current.startsWith('space/')&&!e.defaultPrevented)$('#depart').click();
    if(e.key==='ArrowRight'&&atRoot()&&!e.altKey&&!e.ctrlKey&&!e.metaKey&&!e.target.closest('button,a,input,textarea,select'))location.assign('./');
  });
  mountMap();new ResizeObserver(()=>{if(current==='space'&&!space.inert&&!flight){cancelDrag();layout();stars()}}).observe(space);window.DKUPosts.init(()=>groups.filter(g=>joined.includes(g.id)));route();
})();
