// Local, read-only host for the unpacked Web edition. No npm packages or JVM.
const http=require('node:http');
const fs=require('node:fs');
const path=require('node:path');
const requested=process.env.DKU_PORT;
const port=requested===undefined?4173:Number(requested);
if(!Number.isInteger(port)||port<1024||port>65535){
  console.error('DKU_PORT must be an integer from 1024 to 65535');
  process.exit(2);
}
const root=fs.realpathSync(__dirname);
const files=new Set(JSON.parse(fs.readFileSync(path.join(root,'campus-files.json'),'utf8')));
const mime={js:'text/javascript',mjs:'text/javascript',html:'text/html',css:'text/css',json:'application/json',
  svg:'image/svg+xml',wav:'audio/wav',glb:'model/gltf-binary',png:'image/png',jpg:'image/jpeg',webp:'image/webp',woff2:'font/woff2',otf:'font/otf',txt:'text/plain'};
http.createServer((req,res)=>{
  function fail(code){res.writeHead(code);res.end();}
  if(!['GET','HEAD'].includes(req.method))return fail(405);
  if(req.headers.host!=='127.0.0.1:'+port)return fail(400);
  let name;
  try{
    name=decodeURIComponent(req.url.split('?')[0]).slice(1);
  }catch{return fail(400);}
  if(name===''){res.writeHead(302,{Location:'/native/'});res.end();return;}
  if(name.endsWith('/'))name+='index.html';
  if(!files.has(name))return fail(404);
  const file=path.resolve(root,name);
  fs.realpath(file,(err,real)=>{
    if(err||real!==file||!file.startsWith(root+path.sep))return fail(404);
    fs.stat(real,(err,stat)=>{
      if(err||!stat.isFile())return fail(404);
      res.writeHead(200,{'Content-Type':mime[path.extname(name).slice(1)]||'application/octet-stream',
        'Content-Length':stat.size,'Cache-Control':'no-cache','X-Content-Type-Options':'nosniff'});
      if(req.method==='HEAD')return res.end();
      fs.createReadStream(real).on('error',()=>res.destroy()).pipe(res);
    });
  });
}).once('error',err=>{console.error(err.message);process.exitCode=1;})
.listen(port,'127.0.0.1',()=>console.log('DKU Online  ·  http://127.0.0.1:'+port+'/native/  ·  Ctrl+C'));
