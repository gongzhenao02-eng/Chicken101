const {chromium}=require("playwright"),assert=require("assert/strict"),fs=require("fs");
const out=process.argv[2];fs.mkdirSync(out,{recursive:true});
(async()=>{
 const b=await chromium.launch();
 try{
  const p=await b.newPage({viewport:{width:390,height:844},hasTouch:true,isMobile:true});
  const errors=[];p.on("pageerror",e=>errors.push(e.message));let frames=0;
  p.on('response',r=>{if(r.url().endsWith('/frame')&&r.status()===200)frames++});
  const nframes=async n=>{const goal=frames+n;for(let i=0;i<600&&frames<goal;i++)await p.waitForTimeout(75);assert(frames>=goal)};
  const capture=async name=>{await p.screenshot({path:out+'/'+name+'.png'});console.log(name,frames)};
  await p.goto('http://127.0.0.1:'+(process.env.PORT||4173)+'/');await p.waitForURL('**/mobile.html');
  await p.locator('a.enter-campus').tap();await p.locator('[href="./walk.html"]').tap();
  await p.waitForFunction(()=>document.querySelector('#state').hidden,null,{timeout:60000});await nframes(5);await capture('01-login');
  const c=await p.locator("canvas").boundingBox();await p.touchscreen.tap(c.x+c.width*.757,c.y+c.height*.665);await nframes(12);
  const tap=async name=>{await p.getByText(name,{exact:true}).tap();await nframes(12)};
  await tap('返回');await tap('返回');await capture('02-south');await tap('资源');await capture('03-resources');
  await tap('返回');await p.setViewportSize({width:844,height:390});await nframes(6);await tap('地图');await capture('04-map');
  await tap('返回');await capture('05-return');await p.locator('nav a').tap();await p.waitForURL('**/world.html');
  assert.deepEqual(errors,[]);console.log("PASS 390x844 / 844x390 touch simulation, guest and return, no page errors");
 }finally{await b.close()}
})();
