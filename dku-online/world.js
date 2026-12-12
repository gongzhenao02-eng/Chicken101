const profile=()=>location.assign('./profile.html?from=world');
for(const surface of document.querySelectorAll('#world-pull,#world-mount')){
 window.DKUGestures.bind(surface,{onSwipe:d=>{if(d==='down')profile()}});
}
window.addEventListener('keydown',e=>{
 if(e.altKey||e.ctrlKey||e.metaKey||e.target.closest('input,button,a,canvas'))return;
 if(e.key==='ArrowDown'){e.preventDefault();profile()}
 if(e.key==='ArrowUp'){e.preventDefault();location.assign('./walk.html')}
});
