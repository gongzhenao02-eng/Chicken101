"""Four fresh browser contexts. No cookie storage or test account survives the run."""
from pathlib import Path
import tempfile,sys,os
sys.path.insert(0,'tests/letters')
import demo
from playwright.sync_api import sync_playwright
demo.JAR=Path("server/target/dku-campus-1.0.0.jar").resolve()
with tempfile.TemporaryDirectory() as t,sync_playwright() as pw:
    d=demo.Demo(Path(t)/'fixture')
    try:
        d.start();d.users();d.seed()
        with pw.chromium.launch() as browser:
            for i,role in enumerate(['reader','owner','other','dev']):
                ctx=browser.new_context(viewport={'width':[320,390,844,1360][i],'height':[720,844,390,900][i]},has_touch=i<3)
                page=ctx.new_page()
                page.goto(d.origin+'/#study')
                page.locator('[data-lang=zh]').click()
                page.locator('#identity').click()
                page.locator('#authForm [name=username]').fill('demo-'+role)
                page.locator('#authForm [name=password]').fill(d.state['secret'])
                page.locator('#authForm [name=password]').press('Enter')
                page.locator('#authForm').wait_for(state='hidden')
                me=ctx.request.get(d.origin+'/api/me').json()
                assert me.get('id')==d.state['ids'][role],sorted(me.keys())
                page.locator('.studyRow .lifeCard').first.wait_for()
                assert page.evaluate('document.body.scrollWidth<=innerWidth+2')
                action=page.locator('.studyRow .lifeCard button').first
                if i<3:action.tap()
                else:
                    action.focus()
                    action.press('Enter')
                page.locator('.studyRow .stamped').first.wait_for()
                ctx.close()
                print('PASS isolated session',i+1)
    finally:d.stop()
