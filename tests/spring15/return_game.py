"""Return from the real social route to the same saved scene on a clean installation."""
from screen import *
def boot():
    for _ in range(95):
        c.js("if(document.querySelector('dialog[open][data-page=boot]'))document.title='ready'",.4)
        if c.title()==b'ready':break
    else:
        c.js("document.title=document.body.innerText.slice(0,110)")
        raise RuntimeError(c.title())
    c.click('#close',1.2)
    check("!document.querySelector('dialog[open]') && !!localStorage.getItem('dku.native.v2.guest')")
def film(d):
    d.start()
    c.size(1120,800);c.go(d.origin+'/native/index.html',1.5)
    c.js("document.querySelector('[data-lang=zh]')?.click()")
    boot()
    c.record('depart',{6:"window.dispatchEvent(new KeyboardEvent('keydown',{code:'KeyW'}))",26:"window.dispatchEvent(new KeyboardEvent('keyup',{code:'KeyW'}))"},3)
    c.js("document.dispatchEvent(new Event('visibilitychange'))")
    c.go(d.origin+'/social.html',2)
    check("!!document.querySelector('#sky-open')")
    c.js("sessionStorage.lastPoint=localStorage.getItem('dku.native.v2.guest')")
    c.click('.home-link',2);boot()
    check("['x','y','scene'].every(k=>JSON.parse(sessionStorage.lastPoint)[k]===JSON.parse(localStorage.getItem('dku.native.v2.guest'))[k])")
    shot('game-return')
    c.record('return',{12:"window.dispatchEvent(new KeyboardEvent('keydown',{code:'KeyD'}))",29:"window.dispatchEvent(new KeyboardEvent('keyup',{code:'KeyD'}))"},3)
    print('PASS full distribution WebGL, Social home, saved scene and both coordinates')
if __name__=='__main__':
 with tempfile.TemporaryDirectory() as tmp:
    d=demo.Demo(Path(tmp)/'db')
    try:film(d)
    finally:d.stop()
