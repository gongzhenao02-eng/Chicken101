import {resolveAir} from './elements.mjs';
const key='dku.pond21.prefs';
const tr=k=>window.CampusLocale.t('pond.'+k);
export function climate(s,j,music,dialog,{body,button,show,toast,sound}){
 const d=s.data.pond,p=s.prefs={...d.prefs},layers=new Map();
 try{
   const saved=JSON.parse(localStorage.getItem(key)||'{}');
   for(const k in p)if(typeof saved[k]===typeof p[k])p[k]=saved[k];
 }catch{}
 if(!['auto','carefree','dream'].includes(p.track))p.track='auto';
 if(p.rain&&p.weather==='clear')p.weather='drizzle';
 p.rain=false;
 if(!['cycle',...Object.keys(d.weather)].includes(p.weather))p.weather='clear';
 if(!['calendar',...d.seasons].includes(p.season))p.season='spring';
 if(!Object.hasOwn(d.modes,p.mode)&&!['auto','legacy'].includes(p.mode))p.mode='legacy';
 if(!/^[QEGJKL]$/.test(p.bind))p.bind='Q';
 for(const k of ['music','ui','ambience','steps'])p[k]=Math.min(1,Math.max(0,p[k]));
 let enabled=false,zone='',last=0;
 function apply(){
   for(const k of ['contrast','large','left'])document.documentElement.classList.toggle(k,p[k]);
   try{localStorage.setItem(key,JSON.stringify(p));}catch{}
   music.muted=p.mute||document.hidden;
   music.volume=p.music*(dialog.open?.35:1);
   if(p.mute||document.hidden)for(const a of layers.values())a.pause();
 }
 apply();
 function play(k,v,loop=false,rate=1){
   if(!enabled||p.mute||document.hidden||!v)return;
   if(!layers.has(k))layers.set(k,new Audio('pack/pond-'+k+'.wav'));
   const a=layers.get(k);a.loop=loop;a.volume=v;a.playbackRate=rate;
   if(!loop)a.currentTime=0;
   if(a.paused)a.play().catch(()=>{});
 }
 document.addEventListener('visibilitychange',apply);
 document.addEventListener('click',e=>{if(e.isTrusted){enabled=true;if(e.target.closest('button'))play('key',p.ui);}},true);
 window.addEventListener('keydown',e=>{if(e.isTrusted)enabled=true;});
 window.addEventListener('campus-footstep',e=>{
   play(({water:'wood',grass:'turf',indoor:'hall',pages:'hall',court:'hall'})[zone]||'stone',p.steps,false,e.detail==='R'?1.04:.96);
 });
 function tick(){
   if(performance.now()-last<90||document.hidden)return;last=performance.now();
   let best=0,place='path';
   if(s.scene!=='campus'){place=({library:'pages','sports-complex':'court'})[s.scene]||'indoor';best=1;}
   else for(const [name,id,r] of d.zones){
     const a=s.data.targets[id],q=Math.min(1,(r-Math.hypot(a.x-s.x,a.y-s.y))/24);
     if(q>best){place=name;best=q;}
   }
   if(s.sight?.bed){place=s.sight.bed;best=place==='path'?0:1;}
   if(!s.sight&&zone!==place&&p.captions)toast('♫ '+(['pages','court'].includes(place)?window.CampusLocale.t('ui.copy.'+place):tr(place)));
   zone=place;
   const duck=dialog.open?.3:1;
   music.volume=p.music*duck;
   for(const name of new Set([...layers.keys(),place,'path','rain'])){
     const a=layers.get(name);if(a&&!a.loop)continue;
     const weight=name==='rain'?Math.sqrt(s.rainfall||0):name===place&&place!=='path'?best:name==='path'?1-best:0;
     const target=p.ambience*duck*weight;
     const vol=(a?.paused?0:a?.volume||0)*.74+target*.26;
     if(vol<.001){if(a){a.pause();a.volume=0;}}else play(name,vol,true);
   }
 }
 function menu(){
   function choice(k,selected,act){
     const b=button((selected?'✓  ':'')+tr(k),()=>{act();apply();show('climate',true);body.querySelector('[data-pref='+k+']')?.focus();});
     b.setAttribute('aria-pressed',String(selected));b.dataset.pref=k;
   }
   function cycle(k,options){
     const next=()=>{p[k]=options[(options.indexOf(p[k])+1)%options.length];apply();show('climate',true);body.querySelector('[data-pref='+k+']')?.focus();};
     button(tr(k)+' · '+tr(p[k])+'  ›',next).dataset.pref=k;
   }
   const crowdButton=button((p.crowds?'✓  ':'')+window.CampusLocale.t('ui.copy.crowds'),()=>{
     p.crowds=!p.crowds;apply();show('climate',true);body.querySelector('[data-pref=crowds]')?.focus();
   });
   crowdButton.dataset.pref='crowds';crowdButton.setAttribute('aria-pressed',String(p.crowds));
   cycle('weather',['cycle',...Object.keys(d.weather)]);
   cycle('season',['calendar',...d.seasons]);
   for(const k of ['auto',...Object.keys(d.modes)])choice(k,p.mode===k||p.mode==='legacy'&&d.legacy[j.sky]===k,()=>p.mode=k);
   for(const k of ['mute','captions','left','contrast','large'])choice(k,p[k],()=>p[k]=!p[k]);
   choice('quiet',j.quiet,()=>j.quiet=!j.quiet);
   for(const k of ['dynamic','high','low'])choice(k,p.quality===k,()=>p.quality=k);
   const choice33=['auto','carefree','dream'];
   const id=choice33.indexOf(p.track);
   button(tr('music')+' · '+[window.CampusLocale.text('Automatic'),'Carefree','Dream Culture'][id]+'  ›',()=>{
     p.track=choice33[(id+1)%3];j.music=true;apply();sound();show('climate',true);
     body.querySelector('[data-pref=track]')?.focus();
   }).dataset.pref='track';
   for(const k of ['music','ambience','steps','ui']){
     const label=document.createElement('label'),input=document.createElement('input');
     label.textContent=tr(k);input.type='range';input.value=String(Math.round(p[k]*100));
     input.oninput=()=>{p[k]=Number(input.value)/100;apply();};label.append(input);body.append(label);
   }
   button(tr('bind')+' · '+p.bind,()=>{p.bind='QEGJKL'[('QEGJKL'.indexOf(p.bind)+1)%6];apply();show('climate',true);body.querySelector('[data-pref=bind]').focus();}).dataset.pref='bind';
   button(tr('restore'),()=>{Object.assign(p,d.prefs);apply();sound();show('climate',true);});
 }
 return {menu,tick,apply};
}

// Budget elapsed time, not refreshes. One slow upload or a background tab
// cannot repeatedly resize the framebuffer. Leave explicit presets untouched.
export function frameBudget(){
 let slow=0,fast=0,hold=0,level=3;
 const scales=[.70,.79,.92,1,1.18];
 return (dt,quality,active=true)=>{
   if(quality!=='dynamic'||!active||dt<=0||dt>1000){
     slow=fast=hold=0;
     return quality==='high'?1.5:quality==='low'?.68:scales[level];
   }
   const elapsed=Math.min(dt,100);
   if(hold>0){hold-=elapsed;return scales[level];}
   slow=dt>24?slow+elapsed:Math.max(0,slow-elapsed*1.4);
   fast=dt<19?fast+elapsed:Math.max(0,fast-elapsed*6);
   if(level>0&&slow>=350){level--;slow=fast=0;hold=450;}
   else if(level<4&&fast>=3500){level++;slow=fast=0;hold=450;}
   return scales[level];
 };
}

export function environment(T,model,s,j){
 const d=s.data.pond,windows=new Set();
 const budget=frameBudget();
 let last=0,clock=0;
 const reduce=matchMedia('(prefers-reduced-motion: reduce)');
 model.updateMatrixWorld(true);
 model.traverse(o=>{
   o.matrixAutoUpdate=false;o.matrixWorldAutoUpdate=false;
   if(o.isMesh)for(const m of [o.material].flat())
     if(/glass [13]|pavilion glass|window/i.test(m.name)&&m.emissive)windows.add(m);
 });
 return (seconds)=>{
   const now=performance.now(),dt=last?now-last:0;
   const active=seconds>0&&!document.hidden;
   last=active?now:0;
   const p=s.prefs||d.prefs;
   const scale=budget(dt,p.quality,active);
   const eco=scale<.8;
   const mode=s.sight?.light||(p.mode==='legacy'?d.legacy[j.sky]:p.mode==='auto'?d.hours[(new Date().getUTCHours()+8)%24]:p.mode);
   const still=j.quiet||reduce.matches;
   if(!still)clock+=Math.min(.08,Math.max(0,seconds));
   const air=resolveAir(d,p,mode,clock,Date.now()/1000,s.scene!=='campus'||s.closeup,eco,still);
   if(s.sight?.season>=0)air.season=s.sight.season;
   s.rainfall=air.sky[1];
   return {mode,scale,windows,wind:air.wind,air,still};
 };
}
