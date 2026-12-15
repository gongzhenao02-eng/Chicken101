// Local presentation preference, shared with the walk entry. No credential storage.
const arrival = (()=>{
  const view=document.querySelector('#stage .view');
  const fx=document.createElement('div');
  fx.setAttribute('aria-hidden','true');
  fx.className='wj-fx';
  for(let i=0;i<12;i++){
    const p=document.createElement('i');
    p.style.cssText='--x:'+((23*i+3)%95)+'%;--y:'+((17*i+31)%93)+'%;--duration:'+(6+i%7)+'s;--offset:-'+(i*.9)+'s;--sprite:-'+(16*(i%3))+'px';
    fx.append(p);
  }
  view.append(fx);
  const pause=()=>document.documentElement.toggleAttribute('data-paused',document.hidden||!document.hasFocus());
  for(const event of ['visibilitychange','blur','focus'])window.addEventListener(event,pause);
  let detach;
  return function decorate(id){
    view.dataset.stop=id||'gate';
    detach?.();
    const t=CampusLocale.t;
    function chapter(){
      const index=['','lib','gym','water','community'].indexOf(id||'');
      if(index<0)return;
      const key='arrival.'+index,place=t(key);
      const copy=document.querySelector('#copy');
      copy.querySelector('.kicker').textContent=place;
      if(index){
        const heading=copy.querySelector('h2');
        const text=t(key+'.title'),split=CampusLocale.state.lang==='zh'?2:text.indexOf(' ');
        const emphasis=document.createElement('em');emphasis.textContent=text.slice(split);
        heading.replaceChildren(text.slice(0,split),emphasis);
        copy.querySelector('.desc').textContent=t(key+'.desc');
        const meta=copy.querySelector('.stop-meta');
        if(meta?.firstChild)meta.firstChild.data=t('arrival.sample')+' / '+spots[id].event;
      }
      const next=copy.querySelector('[data-step]');
      if(next)next.textContent=t(!index?'arrival.preview':index===4?'arrival.board':'arrival.next');
      const join=copy.querySelector('[data-join],[data-chat]');
      if(join)join.textContent=t(join.dataset.join?'arrival.join':'arrival.chat');
      document.querySelector('#position').textContent=t('arrival.position',{place,index:index+1,count:5});
      const rail=document.querySelector('#rail');
      if(rail.firstChild)rail.firstChild.textContent=t('arrival.stops');
      for(const b of rail.querySelectorAll('[data-go]'))
        b.setAttribute('aria-label',t('arrival.rail',{index:Number(b.dataset.go)+1,place:t('arrival.'+b.dataset.go)}));
    }
    if(id){detach=CampusLocale.on(chapter);return;}
    const copy=document.querySelector('#copy'),go=copy.querySelector('.go');
    const lead=document.createElement('p'),lang=document.createElement('button'),links=document.createElement('div');
    lead.className='wj-lead';lang.className='wj-lang';links.className='wj-links';
    copy.insertBefore(lead,go);
    go.append(lang);copy.append(links);
    const route=(path)=>{
      const a=document.createElement('a');a.href=path;links.append(a);return a;
    };
    const walk=route('walk.html'),orbit=route('social.html?campus=1'),today=route('/campus/today');
    function translate(l){
      const en=l==='en';
      chapter();
      copy.lang=en?'en':'zh-CN';
      lead.textContent=t('arrival.lead');
      lang.textContent=en?'简体中文':'English';
      copy.querySelector('.enter-campus').textContent=CampusLocale.t('ui.action.enterCampus');
      walk.textContent=t('arrival.walk');
      orbit.textContent=t('ui.action.space');
      today.textContent=t('ui.action.today');
    }
    lang.onclick=CampusLocale.toggle;
    detach=CampusLocale.on(translate);
  };
})();
