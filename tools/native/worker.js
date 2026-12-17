// Injected immutable manifest. Failed installs leave the active cache in place.
const prefix='dku-native:'+self.registration.scope+':';
const name=prefix+revision;
const localPreview=self.location.hostname==='127.0.0.1' || self.location.hostname==='localhost';
const urls=new Map(Object.entries(files).map(([k,v])=>[new URL(k,self.registration.scope).href,v]));
self.addEventListener('install',event=>event.waitUntil((async()=>{
  const cache=await caches.open(name);
  try{
    for(const [url,expected] of urls){
      const r=await fetch(url,{cache:'reload',credentials:'omit',redirect:'error'});
      if(!r.ok)throw Error(url);
      const hash=await crypto.subtle.digest('SHA-256',await r.clone().arrayBuffer());
      if(Array.from(new Uint8Array(hash),b=>b.toString(16).padStart(2,'0')).join('')!==expected)throw Error(url);
      await cache.put(url,r);
    }
    if(localPreview)await self.skipWaiting();
  }catch(error){await caches.delete(name);throw error;}
})()));
self.addEventListener('activate',event=>event.waitUntil((async()=>{
  for(const old of await caches.keys())if(old.startsWith(prefix)&&old!==name)await caches.delete(old);
  await self.clients.claim();
})()));
self.addEventListener('fetch',event=>{
  if(event.request.method!=='GET')return;
  const u=new URL(event.request.url);
  if(u.origin!==self.location.origin)return;
  if(event.request.mode==='navigate'){
    u.search='';
    if(u.href===self.registration.scope)u.pathname+='index.html';
  }
  if(!urls.has(u.href))return;
  // Prefer the current local build, even while another preview tab is open.
  const cached=()=>caches.open(name).then(c=>c.match(u.href));
  if(localPreview){
    event.respondWith(fetch(event.request,{cache:'no-cache'}).catch(async error=>{
      const response=await cached();
      if(!response)throw error;
      return response;
    }));
  }else event.respondWith(cached().then(r=>r||fetch(event.request)));
});
self.addEventListener('message',event=>{
  if(event.data!=='check')return;
  event.waitUntil(caches.open(name).then(async c=>{
    const list=new Set((await c.keys()).map(r=>r.url));
    event.ports[0].postMessage([...urls.keys()].every(u=>list.has(u)));
  }));
});
