// Same-origin, per-principal presentation preference. Only explicit choices are persisted.
(function(global){
  'use strict';
  const supported=x=>x==='zh'||x==='en';
  const suggest=locale=>/^zh(?:[-_]|$)/i.test(locale||'')?'zh':'en';
  const key=id=>id?'wj.lang.user.'+id:'wj.lang';
  const locale=l=>l==='zh'?'zh-CN':'en';
  function preference(storage,system){
    const read=id=>{try{const v=storage?.getItem(key(id));return supported(v)?v:null;}catch{return null;}};
    const explicit=new Map(),prompted=new Set();
    let user=0,current=read(0)||suggest(system);
    function choose(l){
      if(!supported(l))throw Error('unsupported locale');
      explicit.set(user,l);current=l;
      try{storage?.setItem(key(user),l);}catch{}
      return current;
    }
    function identify(id,synced,initial=false){
      if(!Number.isSafeInteger(id)||id<0)throw Error('account id');
      const old=user;
      user=id;
      if(!id){current=explicit.get(0)||read(0)||suggest(system);return null;}
      if(old===id)return null;
      const remote=supported(synced)?synced:null;
      const desired=explicit.get(id)||remote||read(id);
      if(initial&&!explicit.has(0)){current=desired||current;return null;}
      if(desired&&desired!==current&&!prompted.has(id)){
        prompted.add(id);
        return desired;
      }
      return null;
    }
    return {read,choose,identify,get lang(){return current;},get id(){return user;}};
  }
  const format=(words,lang,k,vars={})=>{
    const pair=words[k];
    if(!pair)throw Error('missing copy '+k);
    return pair[lang==='zh'?0:1].replace(/\{(\w+)\}/g,(_,n)=>{
      if(!Object.hasOwn(vars,n))throw Error('missing variable '+n);
      return String(vars[n]);
    });
  };
  function campusDate(value,lang){
    const date=new Date(value);
    if(!Number.isFinite(+date))return '';
    return new Intl.DateTimeFormat(locale(lang),{timeZone:'Asia/Shanghai',year:'numeric',month:'short',day:'numeric',hour:'2-digit',minute:'2-digit',hourCycle:'h23'}).format(date);
  }
  function target(query,targets,aliases){
    const id=new URLSearchParams(query).get('target');
    if(!id||!/^[-a-zA-Z0-9_:]{1,140}$/.test(id))return null;
    const actual=Object.hasOwn(aliases,id)?aliases[id]:id;
    return Object.hasOwn(targets,actual)?actual:null;
  }
  function intent(hash){
    return /^#(?:event|notice|map|channel|profile)\/[-a-zA-Z0-9_:]{1,140}$/.test(hash)?hash:null;
  }
  const api={preference,format,suggest,locale,campusDate,target,intent};
  if(typeof document==='undefined'){global.CampusLocale=api;return;}
  let storage;try{storage=localStorage;}catch{}
  const state=preference(storage,navigator.language);
  const words=global.CampusWords;
  const root=document.documentElement;
  const t=(k,args)=>format(words,state.lang,k,args);
  const currentScript=document.currentScript;
  const mode=currentScript.dataset.mode;
  const publicPage=mode==='public'||(mode==='server'&&!!intent(location.hash));
  let done,composing=false,pending=null,started=false;
  const ready=new Promise(resolve=>done=resolve);
  const subscriptions=new Set();
  const setLocale=()=>{
    root.lang=locale(state.lang);
    root.dataset.language=state.lang;
    for(const fn of subscriptions)fn(state.lang);
    window.dispatchEvent(new CustomEvent('campus-language',{detail:state.lang}));
  };
  function choose(l){
    if(composing){pending=l;return;}
    state.choose(l);setLocale();
  }
  const word=wjKey=>({wjKey,toString:()=>t(wjKey)});
  function bind(node,k,attr,vars){
    const leaf=attr?null:document.createTextNode('');
    if(leaf)node.append(leaf);
    const apply=()=>{
      const value=t(k,vars);
      if(attr)node.setAttribute(attr,value);
      else leaf.data=value;
    };
    apply();
    node.addEventListener('campus-rebind',apply);
    node.__wjBindings??=new Map();
    node.__wjBindings.set(attr||'text',apply);
    node.setAttribute('data-wj-bound','');
    return node;
  }
  subscriptions.add(()=>{
    for(const node of document.querySelectorAll('[data-wj-bound]'))for(const apply of node.__wjBindings?.values()||[])apply();
  });
  const toggle=()=>choose(state.lang==='zh'?'en':'zh');
  function identify(id,synced,initial=false){
    const old=state.id,desired=state.identify(id,synced,initial);
    if(old!==state.id)document.getElementById('wj-conflict')?.remove();
    if(desired){
      const n=document.createElement('aside');n.id='wj-conflict';n.setAttribute('role','status');
      n.append(bind(document.createElement('span'),'language.conflict'));
      for(const [k,l] of [['language.use',desired],['language.keep',state.lang]]){
        const b=bind(document.createElement('button'),k);
        b.type='button';b.onclick=()=>{if(state.id===id)choose(l);n.remove();};n.append(b);
      }
      document.body.append(n);
    }else if(old!==state.id)setLocale();
  }
  function install(){
    if(started)return;started=true;
    function launch(){
      root.removeAttribute('data-language-pending');
      setLocale();done(state.lang);
    }
    if(mode!=='native'&&!(mode==='home'&&document.querySelector('#copy .go'))){
      const switcher=document.createElement('button');
      switcher.type='button';switcher.className='wj-switch';
      switcher.onclick=toggle;
      subscriptions.add(()=>{switcher.textContent=state.lang==='zh'?'English':'简体中文';switcher.title=t('ui.action.language');});
      (document.querySelector('.wj-prefs')||document.body).append(switcher);
    }
    if(state.read(0)){launch();return;}
    const gate=document.createElement(publicPage?'section':'dialog');
    gate.className='wj-gate'+(publicPage?' wj-inline':'');
    gate.setAttribute('aria-label','简体中文 / English');
    const book=document.createElement('div');book.className='wj-bookmarks';
    const choices=['zh','en'].map(l=>{
      const b=document.createElement('button');b.type='button';b.lang=locale(l);
      b.textContent=l==='zh'?'简体中文':'English';
      b.dataset.lang=l;
      b.onclick=()=>{choose(l);if(!publicPage)gate.close();gate.remove();if(!publicPage)launch();};
      book.append(b);return b;
    });
    const hint=document.createElement('p');
    for(const l of ['zh','en']){
      const span=document.createElement('span');span.lang=locale(l);
      span.textContent=format(words,l,'language.hint');hint.append(span);
    }
    gate.append(book,hint);document.body.prepend(gate);
    const selected=choices[state.lang==='zh'?0:1];selected.dataset.suggested='';
    gate.onkeydown=e=>{
      if(e.isComposing||composing)return;
      if(['ArrowLeft','ArrowRight','ArrowUp','ArrowDown'].includes(e.key)){
        e.preventDefault();choices[e.target===choices[0]?1:0].focus();
      }
    };
    if(publicPage){launch();return;}
    gate.oncancel=e=>e.preventDefault();
    gate.showModal();selected.focus();
  }
  document.addEventListener('compositionstart',()=>composing=true,true);
  document.addEventListener('compositionend',()=>{composing=false;if(pending){const l=pending;pending=null;setTimeout(()=>choose(l),0);}},true);
  document.addEventListener('keydown',e=>{
    if((e.isComposing||composing||e.keyCode===229)&&e.key==='Enter')e.stopImmediatePropagation();
  },true);
  global.CampusLocale=Object.assign(api,{state,t,word,bind,choose,toggle,ready,identify,
    on(fn){subscriptions.add(fn);fn(state.lang);return ()=>subscriptions.delete(fn);},
    unread(count){return t('notice.unread.'+(count===0?'zero':count===1?'one':'other'),{count:new Intl.NumberFormat(locale(state.lang)).format(count)});},
    date(value){return t('clock.campus',{time:campusDate(value,state.lang)});},
    countdown(value,now=Date.now()){const count=Math.ceil((Date.parse(value)-now)/60000);return count>0?t(count===1?'clock.one':'clock.other',{count}):t('clock.now');}
  });
  if(!publicPage&&!state.read(0))root.dataset.languagePending='';
  setLocale();
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',install,{once:true});else install();
})(globalThis);
