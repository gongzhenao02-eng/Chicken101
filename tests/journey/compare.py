"""Compare the same CCTE approach on two already-built revisions."""
import json,sys,os,pathlib,threading,http.server,functools
sys.path.insert(0,'tests/letters')
import capture as c
baseline='--baseline' in sys.argv
c.out=pathlib.Path('build/journey/shots')
c.out.mkdir(parents=True,exist_ok=True)
class Handler(http.server.SimpleHTTPRequestHandler):
    def log_message(self,*args):pass
    def translate_path(self,path):
        if path.startswith('/native/') and baseline:
            return str(pathlib.Path('build/journey/before')/path[8:].split('?')[0])
        return super().translate_path(path)
    def do_GET(self):
        if self.path=='/native/main.mjs':
            data=pathlib.Path(self.translate_path(self.path)).read_text().replace('loading=false;','loading=false;window.lab={stop,show,s,j,camera,loadHosts:items=>{feed={hosts:items,events:[],now:new Date().toISOString()};hosts();}};').encode()
            self.send_response(200);self.send_header('Content-Type','text/javascript');self.end_headers();self.wfile.write(data)
        else:super().do_GET()
with http.server.ThreadingHTTPServer(('127.0.0.1',0),functools.partial(Handler,directory='dku-online')) as server:
    threading.Thread(target=server.serve_forever,daemon=True).start()
    c.size(1280,840);c.go('http://127.0.0.1:%d/native/'%server.server_port,1.4)
    c.click('[data-lang=zh]',.9)
    for i in range(130):
        c.js('if(window.lab)document.title=lab.camera?"Loaded":"Error"',.23)
        if c.title()==b'Loaded':break
    else:raise RuntimeError(c.title())
    c.js("lab.stop();Object.assign(lab.j,{quiet:true,view:0,zoom:1.25});Object.assign(lab.s,{x:1269.5,y:708});",1.7)
    c.shot('06-ccte' if baseline else '09-ccte')
    if not baseline:
        def wait_for(expr):
            for i in range(16):
                c.js("document.title=("+expr+")?'Pass':'Fail'",.45)
                if c.title()==b"Pass":return
            raise AssertionError((expr,c.title()))
        c.check=wait_for
        exec(pathlib.Path('tests/journey/steps.py').read_text())
