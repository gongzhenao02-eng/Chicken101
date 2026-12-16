const key='dku.pond21.prefs';
const tr=k=>window.CampusLocale.t('pond.'+k);
export function climate(s,j,music,dialog,{body,button,show,toast}){
 const d=s.data.pond,p=s.prefs={...d.prefs},layers=new Map();
 try{
   const saved=JSON.parse(localStorage.getItem(key)||'{}');
   for(const k in p)if(typeof saved[k]===typeof p[k])p[k]=saved[k];
 }catch{}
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
   play(({water:'wood',grass:'turf',indoor:'hall'})[zone]||'stone',p.steps,false,e.detail==='R'?1.04:.96);
 });
 function tick(){
   if(performance.now()-last<90||document.hidden)return;last=performance.now();
   let best=0,place='path';
   if(s.scene!=='campus'){place='indoor';best=1;}
   else for(const [name,id,r] of d.zones){
     const a=s.data.targets[id],q=Math.min(1,(r-Math.hypot(a.x-s.x,a.y-s.y))/24);
     if(q>best){place=name;best=q;}
   }
   if(zone!==place&&p.captions)toast('♫ '+tr(place));
   zone=place;
   const duck=dialog.open?.3:1;
   music.volume=p.music*duck;
   for(const name of new Set([...layers.keys(),place,'path'])){
     const a=layers.get(name);if(a&&!a.loop)continue;
     const target=p.ambience*duck*(name===place&&place!=='path'?best:name==='path'?1-best:0);
     const vol=(a?.paused?0:a?.volume||0)*.74+target*.26;
     if(vol<.001){if(a){a.pause();a.volume=0;}}else play(name,vol,true);
   }
 }
 function menu(){
   function choice(k,selected,act){
     const b=button((selected?'✓  ':'')+tr(k),()=>{act();apply();show('climate',true);body.querySelector('[data-pref='+k+']')?.focus();});
     b.setAttribute('aria-pressed',String(selected));b.dataset.pref=k;
   }
   for(const k of ['auto',...Object.keys(d.modes)])choice(k,p.mode===k||p.mode==='legacy'&&d.legacy[j.sky]===k,()=>p.mode=k);
   for(const k of ['rain','mute','captions','left','contrast','large'])choice(k,p[k],()=>p[k]=!p[k]);
   choice('quiet',j.quiet,()=>j.quiet=!j.quiet);
   for(const k of ['dynamic','high','low'])choice(k,p.quality===k,()=>p.quality=k);
   for(const k of ['music','ambience','steps','ui']){
     const label=document.createElement('label'),input=document.createElement('input');
     label.textContent=tr(k);input.type='range';input.value=String(Math.round(p[k]*100));
     input.oninput=()=>{p[k]=Number(input.value)/100;apply();};label.append(input);body.append(label);
   }
   button(tr('bind')+' · '+p.bind,()=>{p.bind='QEGJKL'[('QEGJKL'.indexOf(p.bind)+1)%6];apply();show('climate',true);body.querySelector('[data-pref=bind]').focus();}).dataset.pref='bind';
   button(tr('restore'),()=>{Object.assign(p,d.prefs);apply();show('climate',true);});
 }
 return {menu,tick,apply};
}

export function environment(T,model,s,j){
 const d=s.data.pond,clock={value:0},wet={value:0},motion={value:0},windows=new Set();
 let last=0,slow=0,fast=0,level=2;
 const reduce=matchMedia('(prefers-reduced-motion: reduce)');
 model.updateMatrixWorld(true);
 model.traverse(o=>{
   o.matrixAutoUpdate=false;o.matrixWorldAutoUpdate=false;
   if(!o.isMesh)return;
   for(const m of [o.material].flat()){
     const water=/water$|pool surface$/i.test(m.name);
     if(/glass [13]|pavilion glass|window/i.test(m.name)&&m.emissive)windows.add(m);
     if(!water&&!/Canopy.*(leaf|sprays)/i.test(m.name))continue;
     m.customProgramCacheKey=()=>water?'pondWater':'pondLeaf';
     m.onBeforeCompile=shader=>{
       Object.assign(shader.uniforms,{phase:clock,rain:wet,wind:motion});
       const prefix='uniform float phase,rain,wind; varying vec3 pondPos;\n';
       shader.vertexShader=prefix+shader.vertexShader.replace('#include <begin_vertex>','#include <begin_vertex>\npondPos=(modelMatrix*vec4(transformed,1.)).xyz;'+(water?'':'transformed.x+=wind*.034*sin(phase*1.55+pondPos.z*.6+pondPos.y);'));
       if(water)shader.fragmentShader=prefix+shader.fragmentShader.replace('#include <normal_fragment_maps>',`#include <normal_fragment_maps>
         vec2 uvP=pondPos.xz;
         float ring=length(fract(uvP*.42)-.5);
         vec2 ripple=vec2(sin(dot(uvP,vec2(2.,1.))+phase),cos(dot(uvP,vec2(-1.,4.))-phase*1.46));
         normal=normalize(normal+vec3(ripple*.064+rain*.08*sin(ring*75.-phase*6.)*smoothstep(0.,.25,.45-ring),0.));
         diffuseColor.rgb=mix(diffuseColor.rgb,vec3(.04,.32,.34),.14+.06*ripple.x);`);
     };
   }
 });
 return ()=>{
   const now=performance.now(),dt=now-last;last=now;
   const p=s.prefs||d.prefs;
   // Also downshift on sustained very slow frames. Previously a device
   // missing 320 ms per frame stayed at full detail indefinitely.
   if(dt>35&&!document.hidden){slow+=dt>120?3:1;fast=0;}
   else if(dt>0&&dt<21){fast++;slow=Math.max(0,slow-1);}
   else{slow=Math.max(0,slow-1);fast=Math.max(0,fast-3);}
   if(slow>=10){level=Math.max(0,level-1);slow=0;}
   if(fast>=160){level=Math.min(3,level+1);fast=0;}
   const scale=p.quality==='high'?1.5:p.quality==='low'?.68:[.7,.86,1,1.16][level];
   const eco=scale<.8;
   const mode=p.mode==='legacy'?d.legacy[j.sky]:p.mode==='auto'?d.hours[(new Date().getUTCHours()+8)%24]:p.mode;
   motion.value=j.quiet||eco||reduce.matches?0:1;
   if(motion.value)clock.value+=Math.min(.08,dt/1000);
   wet.value=+p.rain;
   return {mode,scale,windows,wind:motion.value};
 };
}
