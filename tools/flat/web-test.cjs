const {chromium}=require('playwright');
const fs=require('fs'), assert=require('assert/strict');
const dir=process.argv[2]||'build/web2d';
fs.mkdirSync(dir,{recursive:true});
(async()=>{
 const browser=await chromium.launch();
 try{
 const p=await browser.newPage({viewport:{width:1200,height:760}});
 p.on('pageerror',e=>console.log(e.message));let frames=0;
 p.on('response',r=>{if(r.url().endsWith('/frame')){assert.equal(r.status(),200);frames++}});
 const shot=async name=>{await p.screenshot({path:dir+'/'+name+'.png'});console.log(name,frames)};
 await p.goto('http://127.0.0.1:'+(process.env.PORT||4173)+'/');await p.locator('a[href*="world"]').first().click();await p.locator('a[href*="walk.html"]').click();
 await p.waitForFunction(()=>document.querySelector('#state').hidden);
 await shot('login');await p.mouse.click(908,505);const until=async n=>{const t=Date.now();while(frames<n&&Date.now()-t<30000)await p.waitForTimeout(50);assert.ok(frames>=n)};
 await until(frames+22);await shot('notice');
 await p.keyboard.press('Escape');await until(frames+14);await shot('welcome');await p.keyboard.press('Escape');await until(frames+15);await shot('first');
 await p.keyboard.down('w');await p.waitForTimeout(650);await p.keyboard.up('w');await until(frames+18);await shot('walk');
 await p.keyboard.press('r');await until(frames+25);await shot('resources');
 await p.keyboard.press('Escape');await until(frames+12);await p.keyboard.press('Tab');await until(frames+25);await shot('map');
 await p.keyboard.press('Escape');await until(frames+12);await p.keyboard.press('n');await until(frames+25);await shot('night');
 await p.keyboard.press('n');await until(frames+18);await p.setViewportSize({width:390,height:844});await shot('phone');
 }finally{await browser.close()}
})()
