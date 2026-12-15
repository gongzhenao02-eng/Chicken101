# Test only. Position the camera at checkpoints. Never write progress or stamps.
c.js("""lab.stop();lab.j.quiet=true;lab.s.prefs.quality='low';
window.pos=id=>{lab.stop();const {x,y,scene}=lab.s.data.targets[id];Object.assign(lab.s,{x,y,scene,last:'',lock:''})};
window.see=id=>lab.show(id);
window.press=k=>[...document.querySelectorAll('article button')].find(b=>b.textContent===(k==='skip'?CampusLocale.t('pond.skip'):lab.tr(k))).click();
window.readGuide=()=>document.querySelector('[data-semantic=confirm-read]').click();
window.enter=()=>{lab.stop();lab.s.stroll=false;Object.assign(lab.s,{scene:'campus',lock:'',...lab.s.data.doors[14].outside});window.dispatchEvent(new KeyboardEvent('keydown',{code:'KeyA'}));};
window.release=()=>window.dispatchEvent(new KeyboardEvent('keyup',{code:'KeyA'}));""")
cases=[
 ["pos('npc:south-guard')","see('npc:south-guard')","see('map')","lab.mark('place:library')","enter()","release();pos('npc:library-it')","see('npc:library-it')","see('resource:it-help')","readGuide()","see('resource:library')","press('star')","pos('point:tower')","see('point:tower')","press('record')"],
 ["pos('npc:library-librarian')","see('npc:library-librarian')","pos('seat:library-1')","see('seat:library-1')","press('sit')","pos('facility:library-booking')","see('facility:library-booking')","see('resource:room-booking')","readGuide()","pos('npc:innovation-project')","see('npc:innovation-project')","see('diary')","document.querySelector('article input:not([type=date])').value='小组讨论 · 图书馆'","press('plan')"],
 ["pos('npc:ccte-reception')","see('npc:ccte-reception')","see('club:heart')","press('star')","see('club:acg')","see('club:ai')","pos('npc:cctw-services')","see('npc:cctw-services')","see('resource:mail-center')","readGuide()","pos('point:lake')","see('point:lake')","press('skip')"]]
for i,steps in enumerate(cases):
    c.js("lab.stop();lab.show('tasks');")
    seq=["press('accept')",*steps,"lab.show('tasks')"]
    start=time.monotonic()
    c.record('journey-'+str(i+1),{15*(n+1):s for n,s in enumerate(seq)},len(seq)+3)
    c.js("document.title=JSON.stringify({stamps:lab.j.stamps,missing:lab.s.data.tasks["+str(i)+"].steps.filter(x=>!lab.j.progress.includes(lab.s.data.tasks["+str(i)+"].id+'/'+x[0])).map(x=>x[0])})",1)
    print('staged',i+1,round(time.monotonic()-start,2),c.title(),flush=True)
    c.shot('stamp-'+str(i+1))
    result=json.loads(c.title());assert not result['missing'],result
