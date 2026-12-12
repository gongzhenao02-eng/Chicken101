import {render} from './frame.mjs';
import http from 'node:http';
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
const root=path.dirname(fileURLToPath(import.meta.url));
const types={'.html':'text/html; charset=utf-8','.css':'text/css; charset=utf-8','.js':'text/javascript; charset=utf-8','.jpg':'image/jpeg','.png':'image/png','.svg':'image/svg+xml','.glb':'model/gltf-binary','.txt':'text/plain; charset=utf-8','.md':'text/plain; charset=utf-8','.json':'application/json'};
const port=Number(process.env.PORT||4173);
http.createServer((req,res)=>{
  if(req.url==='/frame'){render(req,res,root,port).catch(()=>res.destroy());return;}
  if(!['GET','HEAD'].includes(req.method)){res.writeHead(405,{Allow:'GET, HEAD'}).end();return;}
  let name;
  try{
    const pathname=decodeURIComponent(new URL(req.url,'http://127.0.0.1').pathname);
    if(pathname.startsWith('/campus/')){
      const route=pathname.slice(8);
      if(!/^(today|notices|events|channels|map|go\/(?:directory|(?:point|club|place|npc):[a-zA-Z0-9_-]+))$/.test(route))throw Error('invalid route');
      const site=new URL(process.env.DKU_SERVER_ORIGIN||'http://127.0.0.1:8080');
      if(site.username||site.password||!(site.protocol==='https:'||(site.protocol==='http:'&&['localhost','127.0.0.1'].includes(site.hostname))))throw Error('invalid origin');
      res.writeHead(302,{Location:site.origin+'/#'+route,'Cache-Control':'no-store'}).end();
      return;
    }
    // Browsers request a favicon even on pages without an icon.
    if(pathname==='/favicon.ico'){res.writeHead(204).end();return;}
    if(pathname.includes('\\')||pathname.includes('\0'))throw Error('invalid path');
    name=path.resolve(root,`.${pathname}${pathname.endsWith('/')?'index.html':''}`);
    if(!name.startsWith(root+path.sep)||!types[path.extname(name)])throw Error('invalid path');
  }catch{res.writeHead(404).end('Not found');return;}
  fs.stat(name,(err,st)=>{
    if(err||!st.isFile()){res.writeHead(404).end('Not found');return;}
    const headers={'Content-Type':types[path.extname(name)],'Content-Length':st.size,'X-Content-Type-Options':'nosniff','Cache-Control':'no-cache'};
    res.writeHead(200,headers);
    if(req.method==='HEAD'){res.end();return;}
    fs.createReadStream(name).on('error',()=>res.destroy()).pipe(res);
  });
}).listen(port,'127.0.0.1',()=>{
  const url=`http://127.0.0.1:${port}/`;
  console.log('DKU Online: '+url);
  if(process.platform==='win32' && process.argv.includes('--open')){
    const child=spawn('rundll32.exe',['url.dll,FileProtocolHandler',url],{detached:true,stdio:'ignore',windowsHide:true});
    child.on('error',()=>console.log('Open '+url+' in your browser.'));
    child.unref();
  }
});
