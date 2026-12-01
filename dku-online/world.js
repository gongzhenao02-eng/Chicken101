const mount = document.querySelector('#world-mount');
const canvas = document.querySelector('#scene');
const map = document.querySelector('#map');
const status = document.querySelector('#status');
const reset = document.querySelector('#reset');
const controls = [...document.querySelectorAll('[data-mode]')];
let selected = 'map', pending = null, preview = null;
function message(str){status.textContent=str;status.hidden=!str;}
async function choose(mode) {
  selected=mode;
  for(const c of controls)c.setAttribute('aria-pressed',String(c.dataset.mode===mode));
  if(mode==='map'){mount.dataset.mode='map';canvas.hidden=true;map.hidden=false;reset.hidden=true;message('');return;}
  message('Loading campus model…');
  try{
    pending ??= import('./viewer.js').then(mod=>mod.createPreview(mount,canvas));
    preview=await pending;
    if(selected!=='3d')return;
    mount.dataset.mode='3d';map.hidden=true;canvas.hidden=false;reset.hidden=false;message('');preview.refresh();
  }catch(e){
    pending=null; if(selected!=='3d')return;
    canvas.hidden=true;map.hidden=false;reset.hidden=true;
    for(const c of controls)c.setAttribute('aria-pressed',String(c.dataset.mode==='map'));
    message('3D preview is unavailable on this device. The 2D campus map is still ready.');
    console.warn('DKU preview fallback:',e);
  }
}
for(const c of controls)c.addEventListener('click',()=>choose(c.dataset.mode));
reset.addEventListener('click',()=>preview?.reset());

const profile = () => location.assign('./profile.html?from=world');
for (const surface of [document.querySelector('#world-pull'),mount]) {
  window.DKUGestures.bind(surface,{enabled:e=>e.target!==canvas,onSwipe:d=>{if(d==='down')profile()}});
}
window.addEventListener('keydown',e=>{
  if(e.key!=='ArrowDown'||e.altKey||e.ctrlKey||e.metaKey||e.target.closest('input,button,a,canvas'))return;
  e.preventDefault();profile();
});
