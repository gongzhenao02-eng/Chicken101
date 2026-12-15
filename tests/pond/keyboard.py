"""X11 keyboard only after the harness enters solo. Assertions inspect WebKit focus, never set it."""
import ctypes as C
X=c.load('libX11.so.6');P=C.c_void_p;I=C.c_int;U=C.c_ulong
display=X('XOpenDisplay',P,C.c_char_p)(None)
send=c.load('libXtst.so.6')('XTestFakeKeyEvent',I,P,C.c_uint,I,U)
window=c.g('gtk_widget_get_window',P,P)(c.window)
xid=c.g('gdk_x11_window_get_xid',U,P)(window)
X('XSetInputFocus',I,P,U,I,U)(display,xid,2,0)
def key(name):
    sym=X('XStringToKeysym',U,C.c_char_p)(name.encode())
    code=X('XKeysymToKeycode',C.c_ubyte,P,U)(display,sym)
    assert code and send(display,code,1,0) and send(display,code,0,0)
    X('XFlush',I,P)(display)
    c.wait(.18)
def examine(exp):
    id=str(time.monotonic_ns())+'|'
    c.js("document.title='"+id+"'+JSON.stringify("+exp+")",.1)
    for _ in range(50):
        if (c.title() or b'').startswith(id.encode()):return json.loads(c.title().decode().split('|',1)[1])
        c.wait(.1)
    raise AssertionError('WebKit timeout')
def until(exp):
    for _ in range(35):
        if examine(exp):return
        key('Tab')
    raise AssertionError((exp,examine("document.activeElement.outerHTML.slice(0,100)")))
c.js("lab.stop();lab.j.quiet=true",.7)
key('m')
until("document.activeElement.matches('input.finder')")
for k in 'library':key(k)
print('query',examine("[document.querySelector('.finder').value,...Array.from(document.querySelectorAll('article .row')).slice(0,3).map(x=>x.dataset.semantic)]"),flush=True)
until("document.activeElement.dataset.semantic==='place:library'")
key('Return')
until("document.activeElement.textContent===lab.tr('star')")
key('Return')
c.wait(.6)
assert examine("lab.j.saved.includes('place:library')")
key('Escape')
c.wait(.6)
c.js("document.title=JSON.stringify([document.activeElement.dataset.semantic,document.querySelector('input.finder')?.value])")
print('keyboard return',c.title(),flush=True)
assert json.loads(c.title())==['place:library','library']
c.shot('keyboard-return')
key('Escape')
c.js("document.title=document.activeElement.id")
assert c.title()==b'world'
print('PASS keyboard search, favorite, focus return and dismissal')
