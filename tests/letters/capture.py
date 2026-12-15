import ctypes as c,time,sys,os,subprocess
from pathlib import Path
os.environ.update(WEBKIT_DISABLE_DMABUF_RENDERER="1",LIBGL_ALWAYS_SOFTWARE="1")
P=c.c_void_p; S=c.c_char_p; I=c.c_int
def load(lib):
 l=c.CDLL(lib)
 def f(name,out,*args):
  fn=getattr(l,name);fn.restype=out;fn.argtypes=list(args);return fn
 return f
g=load('libgtk-3.so.0');w=load('libwebkit2gtk-4.1.so.0')
g('gtk_init',None,P,P)(None,None)
window=g('gtk_window_new',P,I)(0)
view=w('webkit_web_view_new',P)()
settings=w('webkit_web_view_get_settings',P,P)(view)
w('webkit_settings_set_enable_write_console_messages_to_stdout',None,P,I)(settings,1)
g('gtk_container_add',None,P,P)(window,view)
W,H=1360,960
g('gtk_window_set_default_size',None,P,I,I)(window,W,H)
g('gtk_widget_show_all',None,P)(window)
loop=g('gtk_main_iteration_do',I,I)
def wait(t):
 end=time.time()+t
 while time.time()<end:loop(0);time.sleep(.001)
def size(x,y):
 global W,H
 W,H=x,y
 g('gtk_window_resize',None,P,I,I)(window,W,H);wait(.32)
def js(code,t=.3):
 w('webkit_web_view_evaluate_javascript',None,P,S,c.c_long,S,S,P,P,P)(view,code.encode(),-1,None,None,None,None,None);wait(t)
def go(url,t=1):
 w('webkit_web_view_load_uri',None,P,S)(view,url.encode());wait(t)
def click(sel,t=.5):js(f'document.querySelector({sel!r}).click()',t)
def title():return w('webkit_web_view_get_title',S,P)(view)
out=Path('build/letters/shots');out.mkdir(exist_ok=True,parents=True)
def shot(name,t=.2):
 wait(t)
 buf=g('gdk_pixbuf_get_from_window',P,P,I,I,I,I)(g('gtk_widget_get_window',P,P)(window),0,0,W,H)
 assert g('gdk_pixbuf_savev',I,P,S,S,P,P,P)(buf,str(out/(name+'.png')).encode(),b'png',None,None,None)
 g('g_object_unref',None,P)(buf)
 if not name.startswith('frame'):print(name,title(),flush=True)
# Uses actual WebKitGTK pixels and only loopback pages from the isolated demo.
from demo import Demo,tempfile
import json
def record(name,events,duration):
    rate=15
    movie=subprocess.Popen(['ffmpeg','-loglevel','error','-y','-f','rawvideo','-pix_fmt','rgb24','-s',str(W)+'x'+str(H),'-framerate',str(rate),'-i','-','-c:v','libx264','-preset','veryfast','-crf','17','-an','-pix_fmt','yuv420p','-movflags','+faststart',str(out/(name+'.mp4'))],stdin=subprocess.PIPE)
    grab=g('gdk_pixbuf_get_from_window',P,P,I,I,I,I)
    pixels=g('gdk_pixbuf_get_pixels',P,P)
    handle=g('gtk_widget_get_window',P,P)(window)
    start=time.monotonic()
    for i in range(rate*duration):
        wait(max(0,start+i/rate-time.monotonic()))
        if i in events:js(events[i],0)
        buf=grab(handle,0,0,W,H)
        assert g('gdk_pixbuf_get_n_channels',I,P)(buf)==3
        movie.stdin.write(c.string_at(pixels(buf),W*H*3))
        g('g_object_unref',None,P)(buf)
    movie.stdin.close()
    assert movie.wait()==0
def check(expr):
    before=title()
    js("document.title=("+expr+")?'Pass':'Fail'",.14)
    assert title()==b'Pass',(expr,title())
    js('document.title='+json.dumps(before.decode()),.08)
def route(path,t=.6):
    js('location.hash='+json.dumps(path),t)
def guide(key):return 'notices?guide=guide.'+key
def session(d):
    go(d.origin+'/#notices',1.7)
    record('new-visitor',{9:"document.querySelector('[data-lang=zh]').click()",37:"location.hash='notices?guide=guide.study'",64:"location.hash='notices?guide=guide.organizer'",90:"document.querySelector('.wj-prefs .wj-switch').click()"},8)
    check("document.querySelectorAll('.wc-guides a').length===3 && document.documentElement.lang==='en'")
    shot("G03-en")
    route('notices')
    shot('G01-en')
    click('.wj-prefs .wj-switch')
    shot('G01-zh')
    route(guide('study'));shot('G02-zh')
    size(390,844);shot('mobile-G02-zh')
    route('notices');shot('mobile-index')
    route(guide('organizer'));click('.wj-prefs .wj-switch')
    shot('mobile-G03-en')
    js('scrollTo(0,document.body.scrollHeight)')
    shot('mobile-actions-en')
    check("document.documentElement.scrollWidth<=innerWidth+1")
    size(1360,960)
    click('.wj-prefs .wj-switch')
    route(guide('south'));click('.wc-actions a')
    check("location.hash==='#map/door:library-east-1ujcrvu' && !!document.querySelector('.door.active')")
    shot('guide-map')
    route(guide('study'));click('.wc-actions a')
    check("location.hash==='#search?kind=study' && !!document.querySelector('a[href*=study]')")
    route(guide('organizer'));click('.wc-actions button')
    check("location.hash.includes('kind=CLUB') && !!document.querySelector('a[href*=club]')")
    route('notices?q=impossible');shot('filtered')
    route('today');shot('today')
    d.users();d.seed()
    go(d.origin+'/#notices',1.3)
    js("document.querySelector('[data-lang=zh]')?.click()",.8)
    route('notices/'+d.state['D01'])
    shot("D01-zh")
    click('.wj-prefs .wj-switch');shot('D01-en');click('.wj-prefs .wj-switch')
    click('#identity')
    js("const form=document.getElementById('authForm');form.username.value='demo-reader';form.password.value="+json.dumps(d.state['secret'])+";form.requestSubmit()",1.25)
    check("!document.querySelector('#auth').open && !!document.querySelector('.wc-counter')")
    route('notices/'+d.state['D03'])
    shot('D03-zh')
    d.rain()
    go(d.origin+'/#notices',1.5)
    path='notices/'+d.state['D02']
    check("document.querySelector('.wc-notice').href.includes('notice:event-')")
    record('returning-reader',{11:"location.hash="+json.dumps(path),49:"document.querySelector('.wc-actions a').click()",77:"history.back()"},7)
    route(path);shot('D02-zh')
    check("!!document.querySelector('.wc-writing .difference') && document.querySelector('.wc-actions a').hash.includes('library-east')")
    click('.wj-prefs .wj-switch');shot('D02-en')
    check(r'!/[\u4e00-\u9fff]/.test(document.querySelector(".wc-writing").innerText)')
    size(390,844);shot('mobile-D02-en')
    js('scrollTo(0,280)');shot('mobile-D02-scrolled')
    size(1360,960)
    d.withdraw()
    route('notices/'+d.state['D03'])
    check("!document.querySelector('.wc-writing')")
    route('notices')
    d.stop()
    route(guide('south'))
    check("document.querySelector('.wc-state')?.textContent.includes('could not')")
    shot('disconnected')
    print('PASS actual WebKit guides, language, 390 width, linked map, study and club fallback, event update, withdrawal and disconnection')
if __name__=='__main__':
    with tempfile.TemporaryDirectory() as t:
        d=Demo(Path(t)/'isolated')
        try:session(d.start())
        finally:d.stop()
