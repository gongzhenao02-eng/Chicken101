const {chromium}=require('playwright'),assert=require('node:assert/strict'),{pathToFileURL}=require('node:url'),fs=require('node:fs');
(async()=>{
 const b=await chromium.launch();
 try{
  const p=await b.newPage({viewport:{width:1440,height:900}});
  const errors=[];p.on('pageerror',e=>errors.push(e.message));p.on('requestfailed',r=>errors.push(r.url()));
  await p.goto(pathToFileURL(process.argv[2]+'/index.html').href);
  const nav=p.locator('nav button');assert.equal(await nav.count(),14);
  for(const kind of ['desktop','web-cameras','godot-cameras']){
   await p.getByLabel('选择对照端').selectOption(kind);
   for(let i=0;i<14;i++){
    await nav.nth(i).click();await p.evaluate(()=>Promise.all([...document.querySelectorAll('#ref,#candidate')].map(x=>x.decode())));
    assert.ok(await p.evaluate(()=>[...document.querySelectorAll('#ref,#candidate')].every(x=>x.naturalWidth===1200&&x.naturalHeight===760)));
    assert.ok((await p.locator('#result').textContent()).includes('0 / 912,000'));
   }
   console.log(kind,'14/14 loaded');
  }
  for (const route of ['walk','fence']) for(const size of ['','-1080']){
   await p.selectOption('#route',route);await p.selectOption('#pixels',size);
   await p.locator('#time').press('End');
   await p.evaluate(()=>document.querySelector('#still').decode());
   assert.equal(await p.locator('#still').evaluate(e=>e.naturalWidth),size?1920:1200);
   assert(fs.existsSync(new URL(await p.locator('#original').evaluate(e=>e.href))));
  }
  await p.setViewportSize({width:390,height:844});
  assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));assert.deepEqual(errors,[]);
  console.log("PASS 42 pairs, both sequences and sizes, no errors");
 }finally{await b.close()}
})()
