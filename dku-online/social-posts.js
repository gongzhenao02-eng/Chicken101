(() => {
  'use strict';
  const samples = [
    ['pavilion','One more minute by the water','Lin Qiao','lin','The last light caught the pavilion in the water just as we were packing up.',1.20,28],
    ['track','One lap before dinner?','Rally Club','sam','Meet at the bend by the track. Any pace works.',.77,16],
    ['library','My favourite patch of light in the library','Mei Chen','mei','Look up from the reading tables and the whole atrium changes.',1.16,41],
    ['observatory','A dome hiding in the autumn leaves','Photo Society','lin','We took the long way past the observatory during our photo walk.',.98,23],
    ['gym','Anyone riding after class?','Night Walkers','jamie','We’ll meet outside the sports complex and take the quieter route back.',.91,12],
    ['south-gate','First stop on our campus photo walk','Alex Chen','alex','The South Gate sculpture makes an easy meeting point. Bring a phone or a camera.',1.18,19]
  ].map(([id,title,author,avatar,body,ratio,likes])=>({id,title,author,avatar,body,ratio,likes,image:'./assets/posts/'+id+'.jpg'}));
  const $=s=>document.querySelector(s);
  const make=(tag,cls,content)=>{const el=document.createElement(tag);if(cls)el.className=cls;if(content!==undefined)el.textContent=content;return el};
  const feed=$('#feed'), editor=$('#post-editor'), detail=$('#post-detail'), form=$('#publish-post');
  const objectURLs=new Map();
  let mine=[], liked={}, joinedGroups=()=>[], previewURL='', activePost=null, storage;
  function account(){try{return JSON.parse(localStorage.getItem('dku-profile-v1'))?.name||'DKU Student'}catch{return 'DKU Student'}}
  function db(){
    if(!storage)storage=new Promise((resolve,reject)=>{
      const req=indexedDB.open('dku-social-posts-v1',1);
      req.onupgradeneeded=()=>req.result.createObjectStore('posts',{keyPath:'id'});
      req.onsuccess=()=>resolve(req.result); req.onerror=()=>reject(req.error);
    }).catch(err=>{storage=null;throw err});
    return storage;
  }
  async function loadPosts(){
    try{
      const store=(await db()).transaction('posts').objectStore('posts');
      mine=await new Promise((resolve,reject)=>{const r=store.getAll();r.onsuccess=()=>resolve(r.result.sort((a,b)=>b.created-a.created));r.onerror=()=>reject(r.error)});
    }catch{/* The bundled feed is available when device storage is disabled. */}
    try{liked=JSON.parse(localStorage.getItem('dku-social-hearts-v1'))||{}}catch{liked={}}
    render();
  }
  function imageURL(p){
    if(!p.photo)return p.image;
    if(!objectURLs.has(p.id))objectURLs.set(p.id,URL.createObjectURL(p.photo));
    return objectURLs.get(p.id);
  }
  function card(p){
    const article=make('article','post-card'),open=make('button','open-post');
    open.type='button';open.dataset.post=p.id;const src=imageURL(p);
    if(src){
      const img=make('img');img.src=src;img.loading='lazy';img.alt='';img.style.aspectRatio='1 / '+p.ratio;img.style.objectFit='cover';open.append(img,make('h2','',p.title));
    }else open.append(make('h2','text-cover',p.title));
    const line=make('div','post-byline'),owner=make('span','post-owner');
    if(p.avatar){const img=make('img');img.alt='';img.src='./assets/avatars/'+p.avatar+'.svg';owner.append(img)}
    owner.append(document.createTextNode(p.author));const like=make('button','like');
    like.type='button';like.dataset.heart=p.id;updateHeart(like,p);line.append(owner,like);article.append(open,line);return article;
  }
  function updateHeart(button,p){
    const on=Boolean(liked[p.id]);CampusLocale.bind(button,'post.like','aria-label',{title:p.title});button.setAttribute('aria-pressed',String(on));
    button.replaceChildren(make('span','',on?'♥':'♡'),document.createTextNode(String((p.likes||0)+Number(on))));
  }
  function render(){
    const cols=Array.from(feed.children);cols.forEach(c=>c.replaceChildren());const heights=[0,0];
    for(const p of window.campusLive?mine:[...mine,...samples]){
      const i=heights[0]<=heights[1]?0:1;cols[i].append(card(p));heights[i]+=p.ratio+.32;
    }
  }
  function showDetail(p){
    activePost=p;
    const article=$('#post-article');article.replaceChildren();const src=imageURL(p);
    if(src){const img=make('img','detail-photo');img.src=src;img.alt=p.title;article.append(img)}
    const h=make('h2','',p.title);h.id='detail-name';
    article.append(h,make('p','detail-by',p.owner?CampusLocale.t('post.by',{author:p.author,owner:p.owner}):p.author),make('p','story',p.body));detail.showModal();
  }
  feed.addEventListener('click',e=>{
    const b=e.target.closest('button');if(!b)return;
    const p=[...mine,...samples].find(x=>x.id===(b.dataset.post||b.dataset.heart));if(!p)return;
    if(b.dataset.post)showDetail(p);
    else{
      try{liked=JSON.parse(localStorage.getItem('dku-social-hearts-v1'))||{}}catch{}
      if(liked[p.id])delete liked[p.id];else liked[p.id]=true;
      try{localStorage.setItem('dku-social-hearts-v1',JSON.stringify(liked))}catch{}
      updateHeart(b,p);
    }
  });
  function openEditor(){
    const field=form.elements.audience,previous=field.value;
    field.replaceChildren(new Option(CampusLocale.t('post.me',{name:account()}),'me'),...joinedGroups().map(g=>new Option(g.name,g.id)));
    if([...field.options].some(o=>o.value===previous))field.value=previous;
    $('#publish-status').textContent='';editor.showModal();form.elements.title.focus();
  }
  for(const element of [editor,detail]){
    element.querySelector('.close-dialog').onclick=()=>element.close();
    element.addEventListener('click',e=>{if(e.target===element){const r=element.getBoundingClientRect();if(e.clientX<r.left||e.clientX>r.right||e.clientY<r.top||e.clientY>r.bottom)element.close()}});
  }
  function updatePreview(){
    if(previewURL)URL.revokeObjectURL(previewURL);previewURL='';
    const img=$('#upload-preview'),file=form.elements.photo.files[0];img.hidden=!file;img.removeAttribute('src');
    if(file){previewURL=URL.createObjectURL(file);img.src=previewURL}
  }
  form.elements.photo.addEventListener('change',updatePreview);
  async function preparePhoto(file){
    if(!['image/jpeg','image/png','image/webp'].includes(file.type))throw Error(CampusLocale.t('photo.type'));
    const url=URL.createObjectURL(file);
    try{
      const img=new Image();img.src=url;
      try{await img.decode()}catch{throw Error(CampusLocale.t('photo.open'))}
      const scale=Math.min(1,1400/Math.max(img.naturalWidth,img.naturalHeight));
      const canvas=document.createElement('canvas');canvas.width=Math.max(1,Math.round(img.naturalWidth*scale));canvas.height=Math.max(1,Math.round(img.naturalHeight*scale));
      const ctx=canvas.getContext('2d');ctx.fillStyle='#fff';ctx.fillRect(0,0,canvas.width,canvas.height);ctx.drawImage(img,0,0,canvas.width,canvas.height);
      const photo=await new Promise((res,rej)=>canvas.toBlob(blob=>blob?res(blob):rej(Error(CampusLocale.t('photo.save'))),'image/jpeg',.85));
      return {photo,ratio:Math.min(1.6,Math.max(.65,canvas.height/canvas.width))};
    }finally{URL.revokeObjectURL(url)}
  }
  form.addEventListener('submit',async e=>{
    e.preventDefault();const submit=form.querySelector('.publish');if(submit.disabled)return;
    const title=form.elements.title.value.trim();if(!title){form.elements.title.value='';form.elements.title.reportValidity();return}
    const name=account(),group=joinedGroups().find(g=>g.id===form.elements.audience.value);
    const post={id:crypto.randomUUID(),created:Date.now(),title,body:form.elements.body.value.trim(),author:group?.name||name,owner:name,circle:group?.id||null,ratio:.8};
    submit.disabled=true;$('#publish-status').textContent=CampusLocale.t('post.saving');
    try{
      const file=form.elements.photo.files[0];if(file)Object.assign(post,await preparePhoto(file));
      const tx=(await db()).transaction('posts','readwrite');
      await new Promise((res,rej)=>{tx.oncomplete=res;tx.onabort=()=>rej(tx.error);tx.objectStore('posts').add(post)});
      mine=[post,...mine.filter(p=>p.id!==post.id)];render();form.reset();updatePreview();editor.close();$('#posts').scrollTop=0;$('#feedback').textContent=CampusLocale.t('post.added');
    }catch(err){$('#publish-status').textContent=err?.name==='Error'?err.message:CampusLocale.t('post.failed')}
    finally{submit.disabled=false}
  });
  $('#create-post').onclick=openEditor;
  $('#export-local-posts').addEventListener('click', async event => {
    const button = event.currentTarget;
    button.disabled = true;
    const encodeImage = blob => new Promise((resolve,reject) => {
      const reader = new FileReader();
      reader.onload = () => resolve(String(reader.result).split(',')[1]);
      reader.onerror = () => reject(reader.error);
      reader.readAsDataURL(blob);
    });
    try {
      let posts = [];
      let part = 0;
      const download = batch => {
        const copy = new Blob([JSON.stringify({format:'dku-orbital-archive-v1',posts:batch})],{type:'application/json'});
        const url = URL.createObjectURL(copy);
        const link = document.createElement('a');
        link.href = url;
        link.download = 'dku-orbital-backup-' + ++part + '.json';
        link.click();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
      };
      const snapshot = await db();
      const request = snapshot.transaction('posts').objectStore('posts').getAll();
      const localPosts = await new Promise((resolve,reject)=>{
        request.onsuccess=()=>resolve(request.result);
        request.onerror=()=>reject(request.error);
      });
      for (const p of localPosts) {
        const item = {id:p.id,title:p.title,body:p.body,author:p.author,owner:p.owner,
          circle:p.circle,created:p.created,favorite:Boolean(liked[p.id])};
        if(p.photo)item.image=await encodeImage(p.photo);
        const size = batch => new Blob([JSON.stringify(batch)]).size;
        if(size([item])>4_100_000)throw Error(CampusLocale.t('backup.large'));
        if(posts.length===500 || (posts.length && size([...posts,item])>4_100_000)){ download(posts);posts=[]; }
        posts.push(item);
      }
      if(posts.length)download(posts);
      $('#feedback').textContent=localPosts.length?CampusLocale.t('backup.done'):CampusLocale.t('backup.empty');
    } catch(error) { $('#feedback').textContent=error.message||CampusLocale.t('backup.failed'); }
    finally { button.disabled = false; }
  });
  window.addEventListener('storage',e=>{if(e.key==='dku-social-hearts-v1')loadPosts()});
  window.addEventListener('focus',()=>{if(!activePost&&!editor.open)loadPosts()});
  detail.addEventListener('close',()=>{activePost=null});
  window.addEventListener("campus-live",render);
  window.DKUPosts={snapshot:()=>mine.slice(),init(getJoined){joinedGroups=getJoined;loadPosts()}};
})();
