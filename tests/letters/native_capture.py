"""Exercise the packaged walk on a private ephemeral loopback port."""
from capture import go,click,shot,check,js,size
import http.server,threading,functools
class Quiet(http.server.SimpleHTTPRequestHandler):
    def log_message(self,*args):pass
with http.server.ThreadingHTTPServer(('127.0.0.1',0),functools.partial(Quiet,directory='dku-online')) as server:
    threading.Thread(target=server.serve_forever,daemon=True).start()
    go('http://127.0.0.1:%d/native/#notices'%server.server_port,1.5)
    click('[data-lang=zh]',3)
    shot('web-native')
    check("document.querySelectorAll('dialog[open] .wc-guides a').length===3")
    click('[data-slug="guide.study"]')
    check("document.querySelector('.wc-title').textContent===CampusLocale.t('guide.study.title')")
    click('#language')
    shot('web-native-en')
    check("document.querySelector('.wc-title').textContent==='Plan your next study session'")
    click('.wc-actions button')
    check("!document.querySelector('.wc-board') && document.querySelector('dialog[open] article').childElementCount>0")
    server.shutdown()
    print('PASS native dialog, guide list, study, hot switch and action')
