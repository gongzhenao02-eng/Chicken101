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
  let en=true;
  try{en=localStorage.getItem('wj.lang')!=='zh'}catch{}
  return function decorate(id){
    view.dataset.stop=id||'gate';
    if(id)return;
    const copy=document.querySelector('#copy'),go=copy.querySelector('.go');
    const lead=document.createElement('p'),lang=document.createElement('button'),links=document.createElement('div');
    lead.className='wj-lead';lang.className='wj-lang';links.className='wj-links';
    copy.insertBefore(lead,go);
    go.append(lang);copy.append(links);
    const route=(path)=>{
      const a=document.createElement('a');a.href=path;links.append(a);return a;
    };
    const walk=route('walk.html'),orbit=route('social.html?campus=1'),today=route('/campus/today');
    function translate(){
      copy.lang=en?'en':'zh-CN';
      lead.textContent=en?'A walk through campus, one story at a time.':'沿着水岸，去找今天的校园故事。';
      lang.textContent=en?'简体中文':'English';
      copy.querySelector('.enter-campus').textContent=en?'Enter DKU World':'进入昆杜';
      walk.textContent=en?'Walk':'漫步';
      orbit.textContent=en?'South Gate':'南门星轨';
      today.textContent=en?'Today':'今日';
    }
    lang.onclick=()=>{en=!en;translate();try{localStorage.setItem('wj.lang',en?'en':'zh')}catch{}};
    translate();
  };
})();
