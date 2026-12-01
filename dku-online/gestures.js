(() => {
  const blocked = 'a,button,input,textarea,select,dialog,[contenteditable]';
  function direction(dx, dy) {
    if (Math.abs(dx) >= 58 && Math.abs(dx) > 1.22 * Math.abs(dy)) return dx > 0 ? 'right' : 'left';
    if (Math.abs(dy) >= 58 && Math.abs(dy) > 1.22 * Math.abs(dx)) return dy > 0 ? 'down' : 'up';
    return null;
  }
  function bind(surface, {enabled = () => true, onSwipe}) {
    let start = null;
    surface.addEventListener('pointerdown', e => {
      if (!e.isPrimary || e.button !== 0 || e.target.closest(blocked) || !enabled(e)) return;
      start = {id:e.pointerId,x:e.clientX,y:e.clientY};
      surface.setPointerCapture(e.pointerId);
    });
    surface.addEventListener('pointerup', e => {
      if (!start || start.id !== e.pointerId) return;
      const d = direction(e.clientX-start.x,e.clientY-start.y);
      start = null;
      if (d && enabled(e)) onSwipe(d);
    });
    for (const event of ['pointercancel','lostpointercapture']) {
      surface.addEventListener(event,e => {if(start?.id===e.pointerId)start=null});
    }
  }
  window.DKUGestures = {bind};
})();
