// Shared by the Three.js dialog and the online journal. Only server rows can be unread.
(function(){
  'use strict';
  const L=CampusLocale,book=CampusLetters;
  const node=(tag,cls,...children)=>{
    const n=document.createElement(tag);n.className=cls;n.append(...children);return n;
  };
  const word=(tag,cls,key)=>L.bind(node(tag,cls),key);
  const text=(tag,cls,read)=>{
    const n=node(tag,cls);
    return L.watch(n,()=>n.textContent=read());
  };
  function link(cls,href,...children){
    const a=node('a',cls,...children);a.href=href;return a;
  }
  function plate(art,alt,small=false){
    const n=node('div','wc-plate'+(small?' wc-mini':''));
    n.dataset.art=art;
    if(small)n.setAttribute('aria-hidden','true');
    else{n.setAttribute('role','img');L.bind(n,alt,'aria-label');}
    return n;
  }
  function hero(art,alt,code){
    const picture=plate(art,alt);
    const ticket=node('div','wc-ticket',node('b','',code),node('i','wc-tower'));
    ticket.setAttribute('aria-hidden','true');
    picture.append(ticket);
    return picture;
  }
  function guideCard(g,selected,href,choose){
    const n=link('wc-card',href,plate(g.art,null,true),
      node('span','wc-sub',word('small','',g.slug+'.tag'),word('strong','',g.slug+'.title')),node('span','wc-chevron','›'));
    n.dataset.slug=g.slug;
    if(selected)n.setAttribute('aria-current','page');
    if(choose)n.onclick=e=>{e.preventDefault();choose(g);};
    return n;
  }
  function layout(host,{current,detail=false,rows=[],count=null,state,select,filtered=false,params='',owner='guest',online=true}){
    const card=node('section','wc-board'+(detail?' wc-detail':''));
    const heading=word(online?'h1':'h2','wc-heading','letters.title');
    const title=node('div','wc-headingbar',node('i','wc-mail'),heading);
    if(count!==null)title.append(text('span','wc-counter',()=>L.t('letters.unread',{count})));
    const index=node('div','wc-index');
    const section=node('div','wc-indexTitle',word('b','','letters.index'));
    index.append(section);
    if(state)index.append(word('p','wc-state','letters.'+state));
    if(filtered)index.append(link('wc-clear','#notices',word('span','','letters.clear')));
    const letters=node('div','wc-list');
    index.append(letters);
    const controls=node('div','wc-controls');
    index.append(controls);
    const guides=node('details','wc-guides');
    const storageKey='wj.letters.guides.1.'+owner;
    guides.open=true;
    try{guides.open=localStorage.getItem(storageKey)!=='closed'||!!current;}catch{}
    guides.ontoggle=()=>{try{localStorage.setItem(storageKey,guides.open?'open':'closed');}catch{}};
    guides.append(node('summary','',word('span','','letters.guides'),node('span','wc-qty','03')));
    for(const g of book.guides)guides.append(guideCard(g,current===g.slug,'#notices?guide='+g.slug,select));
    index.append(guides);
    const reading=node('section','wc-paper');
    reading.setAttribute('aria-live','polite');
    const fallback=link('wc-back','#notices'+params,word('span','','letters.back'));
    if(select)fallback.onclick=e=>{e.preventDefault();select(null);};
    reading.append(fallback);
    card.append(title,node('div','wc-columns',index,reading));host.append(card);
    return {card,index,letters,reading,controls,section};
  }
  function guide(reading,g,action){
    const name=g.slug;
    reading.append(hero(g.art,name+'.alt',g.code));
    const paper=node('div','wc-writing');
    const actions=node('div','wc-actions');
    for(const a of g.actions){
      const b=action(a);
      if(b.tagName==='BUTTON')b.type='button';
      L.bind(b,a.label);
      actions.append(b);
    }
    const h=word('h2','wc-title',name+'.title');
    h.tabIndex=-1;
    paper.append(node('div','wc-byline',word('span','wc-team','letters.team'),word('span','wc-tag',name+'.tag')),
      h,word('p','wc-lead',name+'.summary'),word('p','wc-body',name+'.body'),actions);
    reading.append(paper);
  }
  function identify(n){
    const title=n.event_title||n.fields.title||'';
    if(!n.demo || !title.startsWith('[Demo only]'))return '';
    return n.category==='CHANGE'?'rain':n.event_id?'walk':'club';
  }
  function title(n){
    if(identify(n)==='rain')return L.t('letters.rain.title');
    return L.notice(n,'title').replace(/^\[Demo only\]\s*/,'');
  }
  function priority(n){
    if(n.changed_for_me&&!n.seen)return 0;
    if(n.needs_ack&&!n.confirmed||n.important&&!n.seen)return 1;
    return 2;
  }
  function item(n,active,suffix,authenticated){
    const art=identify(n);
    const flags=n.category==='CHANGE'?'change':n.state==='ARCHIVED'?'archived':n.needs_ack&&!n.confirmed?'urgent':null;
    const mark=word('span','wc-seal',n.seen?'letters.read':'letters.new');
    if(!authenticated)mark.hidden=true;
    const header=node('small','',text('span','',()=>art?L.t('letters.demo'):n.channel_name||n.nickname||L.t('letters.index')),
      text('time','',()=>L.campusDate(n.changed_at,L.state.lang).split(/,? \d\d:\d\d/)[0]));
    const card=link('wc-card wc-notice','#notices/'+n.id+suffix,mark,
      node('span','wc-sub',header,text('strong','',()=>title(n))));
    if(flags)header.prepend(word('b','', 'letters.'+flags));
    if(active)card.setAttribute('aria-current','page');
    if(n.seen||!authenticated)card.classList.add('wc-seen');
    card.dataset.notice=n.id;
    return card;
  }
  window.CampusPost={layout,guide,hero,item,title,identify,priority,node,word,text,link};
})();
