// Run against a locally served, unpacked candidate artifact in an isolated profile.
const {chromium}=require('playwright');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const base=process.env.NATIVE_BASE;
assert(base?.startsWith('http://127.0.0.1:'));
const evidence='build/native/screens';
fs.mkdirSync(evidence,{recursive:true});
(async()=>{
  const browser=await chromium.launch({args:['--enable-unsafe-swiftshader']});
  try {
    for(const [name,width,height] of [['wide',1440,900],['narrow',360,740]]){
      const ctx=await browser.newContext({viewport:{width,height},hasTouch:name==='narrow',locale:'en-US'});
      const page=await ctx.newPage();
      const errors=[],requests=[];
      page.on('pageerror',e=>errors.push(e.message));
      page.on('request',req=>requests.push(new URL(req.url()).pathname));
      await page.goto(base+'native/');
      await page.locator('.wj-gate[open]').waitFor();
      assert.equal(await page.evaluate(()=>document.activeElement.dataset.lang),'en');
      await page.screenshot({path:evidence+'/'+name+'-gate.png'});
      if(name==='narrow'){
        await page.evaluate(()=>document.documentElement.style.fontSize='200%');
        assert(await page.locator('.wj-gate').evaluate(n=>n.scrollWidth<=n.clientWidth+1));
        await page.screenshot({path:evidence+'/narrow-200.png'});
        await page.locator('[data-lang=zh]').tap();
        await page.evaluate(()=>document.documentElement.style.fontSize='');
      }else{
        await page.keyboard.press('ArrowLeft');
        await page.keyboard.press('Enter');
      }
      await page.getByRole('button',{name:'游客进入'}).click();
      await page.waitForFunction(()=>document.querySelector('#head').textContent.includes('离线包已校验')&&!document.querySelector('#head').textContent.includes('…'),null,{timeout:120000});
      await page.waitForFunction(()=>document.querySelector('#world').width===innerWidth);
      assert(!await page.getByText(/三维场景无法载入/).count());
      await page.screenshot({path:evidence+'/'+name+'-zh.png'});
      await page.keyboard.press('Tab');
      const search=page.getByRole('textbox');
      await search.fill('图书馆');
      await page.locator('#language').click();
      assert.equal(await search.inputValue(),'图书馆');
      assert(await page.locator('article .row').filter({hasText:'Library'}).count()>0);
      await page.locator('#language').click();
      await search.fill('library-it');
      await page.locator('article .row').first().click();
      await page.getByRole('button',{name:'收藏',exact:true}).click();
      await page.keyboard.press('Escape');
      await page.keyboard.press('Escape');
      await page.getByRole('button',{name:'我的校园',exact:true}).click();
      await page.getByRole('button',{name:'切换语言'}).click();
      await page.keyboard.press('Escape');
      await page.keyboard.press('KeyN');
      await page.screenshot({path:evidence+'/'+name+'-en.png'});
      await ctx.setOffline(true);
      await page.reload();
      await page.getByRole('button',{name:'Continue as guest'}).click();
      await page.getByRole('button',{name:'Journal',exact:true}).click();
      await page.getByRole('button',{name:'Device bookmarks'}).click();
      assert.equal(await page.locator('article .row').count(),1);
      assert.deepEqual(errors,[]);
      assert(!requests.some(p=>p.endsWith('/frame')||p.endsWith('.jar')));
      fs.writeFileSync(evidence+'/'+name+'-requests.json',JSON.stringify(requests));
      await ctx.close();
    }
  }finally{await browser.close();}
})().catch(error=>{console.error(error);process.exitCode=1;});
