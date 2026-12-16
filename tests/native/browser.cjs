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
      await ctx.tracing.start({screenshots:true,snapshots:true});
      const page=await ctx.newPage();
      page.setDefaultTimeout(60000);
      const errors=[],requests=[];
      page.on('pageerror',e=>{errors.push(e.message);console.error(name,e.message);});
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
      await page.waitForFunction(()=>{
        const c=document.querySelector('#world');
        const ratio=Math.min(2.5,devicePixelRatio);
        return c.clientWidth===innerWidth&&c.width>=Math.floor(.68*innerWidth*ratio)&&
          c.width<=Math.ceil(innerWidth*ratio*1.22)&&Math.abs(c.height/c.width-innerHeight/innerWidth)<.015;
      });
      assert(!await page.getByText(/三维场景无法载入/).count());
      await page.screenshot({path:evidence+'/'+name+'-zh.png'});
      await page.locator('#travel-deck[data-view=chase] #jump').waitFor();
      await page.evaluate(()=>{
        window.testAction={};
        for(const [id,attr] of [['jump','class'],['dash','aria-disabled']]){
          const el=document.getElementById(id);
          new MutationObserver(()=>{
            if(el.classList.contains('airborne')||el.getAttribute('aria-disabled')==='true')window.testAction[id]=true;
          }).observe(el,{attributes:true,attributeFilter:[attr]});
        }
      });
      assert(await page.evaluate(async()=> (await document.fonts.load('16px "Campus UI SC"','跳跃冲刺')).length>0));
      const heading=()=>page.locator('#compass span').evaluate(el=>el.style.transform);
      const before=await heading();
      await page.mouse.move(width*.35,height*.49);
      await page.mouse.down();
      await page.mouse.move(width*.47,height*.55,{steps:3});
      await page.mouse.up();
      await page.waitForFunction(v=>document.querySelector('#compass span').style.transform!==v,before,{timeout:30000});
      console.log(name,'drag received');
      await page.screenshot({path:evidence+'/'+name+'-orbit.png'});
      if(name==='narrow'){
        await page.locator('#jump').tap();
        await page.locator('#dash').tap();
        await page.locator('#lens').tap();
      }else{
        await page.locator('#world').focus();
        await page.keyboard.press('Space');
        await page.keyboard.press('KeyC');
        await page.keyboard.press('KeyT');
      }
      await page.waitForFunction(()=>window.testAction.jump&&window.testAction.dash,null,{timeout:45000}).catch(async e=>{
        console.error(name,await page.evaluate(()=>({buttons:window.testAction,view:document.querySelector('#travel-deck').dataset.view})));
        throw e;
      });
      console.log(name,'jump and dash received');
      await page.locator('#travel-deck[data-view=overview] #jump').waitFor();
      console.log(name,'overview active');
      if(name==='narrow')await page.screenshot({path:evidence+'/narrow-overview.png'});
      await page.locator('#world').focus();
      await page.keyboard.press('KeyT');
      await page.keyboard.press('Home');
      await page.locator('#travel-deck[data-view=chase] #jump').waitFor();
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
      if(name==='narrow'){
        const dock=page.locator('#fieldbook:lang(en) div');
        await dock.waitFor();
        const result=await dock.evaluate(el=>{
          const buttons=Array.from(el.querySelectorAll('button'));
          return {
            count:buttons.length, fits:el.scrollWidth<=el.clientWidth+1,
            split:buttons.filter(b=>{
              const s=b.querySelector('span'),r=document.createRange();
              r.selectNodeContents(s);
              return r.getClientRects().length!==1||b.scrollWidth>b.clientWidth+1||b.clientWidth<44;
            }).map(b=>b.textContent.trim())
          };
        });
        assert.deepEqual(result,{count:5,fits:true,split:[]});
        assert(await page.locator('#missionLabel').evaluate(n=>n.scrollHeight<=n.clientHeight+1));
        console.log('narrow English dock and mission labels fit');
      }
      await ctx.setOffline(true);
      await page.reload();
      await page.getByRole('button',{name:'Continue as guest'}).click();
      await page.getByRole('button',{name:'Journal',exact:true}).click();
      await page.getByRole('button',{name:'Device bookmarks'}).click();
      assert.equal(await page.locator('article .row').count(),1);
      assert.deepEqual(errors,[]);
      assert(!requests.some(p=>p.endsWith('/frame')||p.endsWith('.jar')));
      fs.writeFileSync(evidence+'/'+name+'-requests.json',JSON.stringify(requests));
      await ctx.tracing.stop({path:evidence+'/'+name+'-native-trace.zip'});
      await ctx.close();
    }
    const ctx=await browser.newContext({locale:'zh-CN',viewport:{width:360,height:740},hasTouch:true});
    const page=await ctx.newPage(), errors=[];
    page.on('pageerror',e=>errors.push(e.message));
    await ctx.tracing.start({screenshots:true,snapshots:true});
    try{
      await page.goto(base+'native/?target=door%3Alibrary-east-1ujcrvu');
      await page.locator('[data-lang=en]').tap();
      await page.locator('#heading').filter({hasText:'Library east entrance'}).waitFor();
      await page.locator('#language').click();
      assert.equal(await page.locator('#heading').textContent(),'图书馆东门');
      await page.evaluate(()=>localStorage.removeItem('wj.lang'));
      await page.goto(base+'social.html?campus=1');
      await page.locator('section.wj-inline [data-lang=en]').tap();
      assert.equal(new URL(page.url()).search,'?campus=1');
      await page.locator('[data-tab=posts]').click();
      await page.locator('#create-post').click();
      const draft=page.locator('#publish-post textarea');
      await draft.fill('Keep this 草稿');
      await draft.dispatchEvent('compositionstart');
      await page.locator('#post-editor .wj-switch').evaluate(b=>b.click());
      assert.equal(await page.locator('html').getAttribute('lang'),'en');
      await draft.dispatchEvent('compositionend');
      await page.waitForFunction(()=>document.documentElement.lang==='zh-CN');
      assert.equal(await draft.inputValue(),'Keep this 草稿');
      await page.screenshot({path:evidence+'/social-draft-zh.png'});
      assert.deepEqual(errors,[]);
    }finally{
      await ctx.tracing.stop({path:evidence+'/language-deep-link.zip'});
      await ctx.close();
    }
  }finally{await browser.close();}
})().catch(error=>{console.error(error);process.exitCode=1;});
