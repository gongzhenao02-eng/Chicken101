// Run against a fresh local server with DKU_TEST_HOME set to an empty temporary directory.
const assert=require('node:assert/strict');
const {chromium}=require('playwright');
const path=require('node:path');
const fs=require('node:fs');
const origin=process.env.WALK_SITE||'http://127.0.0.1:4173';
const service=process.env.JOURNAL_SITE;
const out=process.env.EVIDENCE;
const wait=ms=>new Promise(resolve=>setTimeout(resolve,ms));
const viewports=[[1440,900],[1280,720],[1024,768],[844,390],[390,844],[360,740],[320,700]];
async function check(page,selector){
  const problems=await page.locator(selector).evaluateAll(elements=>{
    const issues=[],boxes=[];
    for(const el of elements){
      const rect=el.getBoundingClientRect();
      if(!rect.width||!rect.height||!el.checkVisibility())continue;
      const name=el.innerText||el.title;
      if(rect.left<-.5||rect.right>innerWidth+.5||rect.height<43.9||rect.width<43.9)issues.push(name+' bounds: '+JSON.stringify(rect));
      if(el.scrollWidth>el.clientWidth+1)issues.push(name+' clipped');
      if(boxes.some(r=>r.bottom>rect.top+.5&&r.top<rect.bottom-.5&&r.right>rect.left+.5&&r.left<rect.right-.5))issues.push(name+' overlaps');
      boxes.push(rect);
    }
    return issues;
  });
  assert.deepEqual(problems,[]);
}
async function run(){
  const b=await chromium.launch({executablePath:process.env.CHROMIUM||undefined});
  try{
    const p=await b.newPage({viewport:{width:1200,height:760}});
    const errors=[];
    p.on('pageerror',e=>errors.push(e.message));
    const shot=async name=>{if(out){await wait(550);await p.screenshot({path:path.join(out,name+'.png')})}};
    await p.goto(origin+'/');
    await p.locator('.wj-gate [data-lang=en]').click();
    await p.locator('.wj-lang').click();
    assert.equal(await p.locator('.enter-campus').innerText(),'进入校园');
    await shot('gate-zh');
    for(const [width,height] of viewports){
      await p.setViewportSize({width,height});
      await check(p,'.wj-links a,.wj-lang,.enter-campus');
    }
    console.log('PASS: arrival actions and language at seven sizes');
    if(!process.env.SKIP_WALK){
    await p.setViewportSize({width:1200,height:760});
    await p.goto(origin+'/walk.html');
    await p.locator('#state').waitFor({state:'hidden'});
    // The old login panel is 1200x760. No account or password is used.
    await p.mouse.click(906,567);
    await wait(1500);
    const book=p.locator('#fieldbook');
    for(let i=0;i<6&&!await book.isVisible();i++){
      await p.keyboard.press('Escape');
      await wait(1500);
    }
    await book.waitFor({timeout:25000});
    await shot('web-native');
    await p.keyboard.press('F6');
    assert.equal(await p.evaluate(()=>document.activeElement.dataset.action),'today');
    await p.keyboard.press('Escape');
    assert.equal(await p.evaluate(()=>document.activeElement.tagName),'CANVAS');
    for(const key of ['map','resources','journal','me','community','today','news']){
      await p.locator('[data-action='+key+']').click();
      await book.waitFor({state:'hidden',timeout:7000});
      await shot('web-'+key);
      await p.keyboard.press('Escape');
      await book.waitFor({timeout:7000});
    }
    console.log('PASS: guest, F6 focus, seven native actions and Esc return');
    await p.keyboard.down('w');await wait(650);await p.keyboard.up('w');
    await p.keyboard.press('n');
    await p.locator('#fieldbook[data-wj-night]').waitFor({timeout:6000});
    await shot('web-night');
    for(const [width,height] of viewports){
      await p.setViewportSize({width,height});
      await check(p,'#fieldbook button');
    }
    console.log('PASS: night and navigation at seven sizes');
    }
    if(service){
      await p.goto(service+'/#today');
      if(await p.locator('.wj-gate').count())await p.locator('[data-lang=zh]').click();
      await p.locator('.postcard').waitFor();
      for(const [width,height] of viewports){
        await p.setViewportSize({width,height});
        assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1),'overflow '+width);
        await check(p,'.mast nav a');
      }
      await p.emulateMedia({reducedMotion:'reduce'});
      await p.locator('.wj-prefs button:not(.wj-switch)').last().click({clickCount:3});
      await p.reload();
      await p.locator('.postcard').waitFor();
      assert.equal(await p.locator('html').getAttribute('data-wj-scale'),'200');
      assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1),'200% overflow');
      await p.evaluate(()=>window.scrollTo(0,0));
      await shot('today-200');
      console.log('PASS: today, reduced motion, 320px and persistent 200% text');
    }
    assert.deepEqual(errors,[]);
  }finally{await b.close()}
}
if(out)fs.mkdirSync(out,{recursive:true});
run().catch(error=>{console.error(error);process.exitCode=1});
