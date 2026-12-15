// Run synchronously at the end of authored HTML, before deferred scripts or user content.
(()=>{
  const labels=new Map();
  for(const [k,pair] of Object.entries(CampusWords)){
    if(k.startsWith('shell.'))for(const s of pair)labels.set(s,k);
  }
  const updates=[];
  function watch(get,set){
    const original=get(),trimmed=original?.trim();
    if(!trimmed)return;
    const originalLabel=trimmed==='本机帖子与校园示例 · Local posts & campus stories'||trimmed==='04 / Profile · 个人空间'
      ?trimmed.split(' · ')[0]:trimmed;
    const k=labels.get(originalLabel);
    if(!k)return;
    let last=original;
    updates.push(()=>{
      if(get()!==last)return;
      last=original.replace(trimmed,CampusLocale.t(k));set(last);
    });
  }
  const walker=document.createTreeWalker(document.documentElement,NodeFilter.SHOW_TEXT);
  let current;
  while((current=walker.nextNode())){
    const n=current;
    if(!n.parentElement?.closest('script,style,textarea,template,[contenteditable]'))
      watch(()=>n.data,v=>n.data=v);
  }
  for(const n of document.querySelectorAll('[aria-label],[alt],[placeholder],[title]'))
    for(const a of ['aria-label','alt','placeholder','title'])
      watch(()=>n.getAttribute(a),v=>n.setAttribute(a,v));
  CampusLocale.on(l=>{
    for(const apply of updates)apply();
    for(const n of document.querySelectorAll('#gate-links,#gate-menu'))n.lang=CampusLocale.locale(l);
  });
})();
