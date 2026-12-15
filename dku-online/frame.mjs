import {spawn} from 'node:child_process';
import path from 'node:path';
import fs from 'node:fs';
import os from 'node:os';
const bytes=3+1200*760*4;
let server,job,timer;
function fail(){
 if(job){clearTimeout(job.timeout);job.res.writeHead(503).end();job=null}
}
function start(root){
 const folder=process.env.DKU_GAME_DIR||path.resolve(root,'../game');
 const jar=[path.join(folder,'DKU-Online.jar'),path.resolve(root,'../build/flat/game/DKU-Online.jar')].find(x=>fs.existsSync(x));
 if(!jar)throw Error('Run bash tools/flat/build.sh first.');
 const home=process.env.DKU_JAVA_HOME||process.env.JAVA_HOME;
 const bin=home?path.join(home,'bin',process.platform==='win32'?'java.exe':'java'):'java';
 let classpath=jar;
 if(process.env.DKU_CHANNELS==='1'){
  const extra=[path.join(folder,'channels.jar'),path.resolve(root,'../build/flat/online/channels.jar')].find(x=>fs.existsSync(x));
  if(!extra)throw Error('Missing game/channels.jar');
  classpath=extra+path.delimiter+jar;
 }
 const child=spawn(bin,['-Dapple.awt.UIElement=true','-Dsun.java2d.uiScale=1','-Xmx1200m','-Duser.home='+(process.env.DKU_TEST_HOME||os.homedir()),'-cp',classpath,'FrameHost','web','journal1'],{stdio:['pipe','pipe','inherit'],windowsHide:true});
 server=child;
 child.on('error',()=>{if(server===child){server=null;fail()}});
 child.stdin.on('error',fail);
 child.once('exit',()=>{if(server===child){server=null;fail()}});
 child.stdout.on('data',buf=>{
  if(!job||server!==child)return;
  buf.copy(job.frame,job.cursor);job.cursor+=buf.length;
  if(job.cursor>=bytes){const {timeout,res,frame}=job;job=null;clearTimeout(timeout);
   res.writeHead(200,{'Content-Type':'application/octet-stream','Content-Length':bytes,'Cache-Control':'no-store','Cross-Origin-Resource-Policy':'same-origin'}).end(frame)}
 });
}
function finish(){if(server){server.stdin.end('quit\n');server=null}fail()}
for(const sig of ['SIGTERM','SIGINT'])process.once(sig,()=>{finish();setTimeout(()=>process.exit(0),300)});
export async function render(req,res,root,port){
 const origin='http://127.0.0.1:'+port;
 if(req.method!=='POST'||req.headers.origin!==origin||req.headers.host!=='127.0.0.1:'+port||req.headers['content-type']!=='application/x-dku-frame'){res.writeHead(403).end();return}
 let input='';for await(const chunk of req){input+=chunk;if(input.length>16384){res.writeHead(413).end();return}}
 if(!/^[a-z0-9 \n-]*$/.test(input)){res.writeHead(400).end();return}
 if(job){res.writeHead(409).end();return}
 clearTimeout(timer);timer=setTimeout(finish,60000);
 try{
  if(!server)start(root);
  job={cursor:0,res,timeout:setTimeout(finish,30000),frame:Buffer.alloc(bytes)};
  server.stdin.write(input.replaceAll('\n',';')+'\n')
 }catch(e){console.error(e.message);if(!job)res.writeHead(503).end();else fail()}
}
