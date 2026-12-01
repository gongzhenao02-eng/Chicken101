const stage = document.querySelector('#campus');
const forum = document.querySelector('.forum');
const world = document.querySelector('.world');
let pointer = null;
function direction(dx, dy) {
  if(dx > 54 && dx > Math.abs(dy) * 1.25) return 'right';
  if(dy < -54 && -dy > Math.abs(dx) * 1.25) return 'up';
}
function go(dir) {
  const link = dir === 'right' ? forum : world;
  location.assign(link.href);
}
stage.addEventListener('pointerdown', e => {
  if(!e.isPrimary || e.button !== 0) return;
  pointer = {id:e.pointerId,x:e.clientX,y:e.clientY};
});
stage.addEventListener('pointermove', e => {
  if(pointer?.id !== e.pointerId) return;
  const dx=e.clientX-pointer.x,dy=e.clientY-pointer.y;
  if(Math.hypot(dx,dy)>12 && !stage.hasPointerCapture(e.pointerId))stage.setPointerCapture(e.pointerId);
  stage.dataset.moving = direction(dx,dy) ?? '';
});
stage.addEventListener('pointerup', e => {
  if(pointer?.id !== e.pointerId) return;
  const dir = direction(e.clientX-pointer.x,e.clientY-pointer.y);
  pointer = null; delete stage.dataset.moving;
  if(dir) go(dir);
});
stage.addEventListener('pointercancel', () => {pointer=null;delete stage.dataset.moving;});
stage.addEventListener('lostpointercapture', e => {if(e.target===stage && pointer?.id===e.pointerId){pointer=null;delete stage.dataset.moving;}});
window.addEventListener('keydown', e => {
  if(e.altKey || e.ctrlKey || e.metaKey || e.shiftKey || e.repeat) return;
  const dir = {ArrowUp:'up',ArrowRight:'right'}[e.key];
  if(dir) {e.preventDefault();go(dir);}
});
let wheel={x:0,y:0,last:0}, moving=false;
stage.addEventListener('wheel',e=>{
  if(e.ctrlKey||moving)return;
  const now=performance.now(), scale=e.deltaMode===1?16:e.deltaMode===2?stage.clientHeight:1;
  if(now-wheel.last>180){wheel.x=0;wheel.y=0;}
  wheel.x+=e.deltaX*scale;wheel.y+=e.deltaY*scale;wheel.last=now;
  const dir=direction(wheel.x,wheel.y);
  if(dir){moving=true;go(dir);}
},{passive:true});
