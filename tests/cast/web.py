"""Loopback-only rendering harness. Expose the running client's draw function to this test page only."""
import sys,os,pathlib,threading,http.server,functools,json
sys.path.insert(0,'tests/letters')
import capture as c
out=c.out=pathlib.Path('build/cast/shots')
out.mkdir(parents=True,exist_ok=True)
mode=sys.argv[1]
class Handler(http.server.SimpleHTTPRequestHandler):
    def log_message(self,*args):pass
    def do_GET(self):
        if self.path=='/native/main.mjs':
            code=pathlib.Path(self.translate_path(self.path)).read_text()
            code=code.replace('if(camera&&!paused','if(camera&&!window.frozen&&!paused')
            code=code.replace('loading=false;', 'loading=false;window.lab={camera,j,s,stop,show};')
            self.send_response(200);self.send_header('Content-Type','text/javascript');self.end_headers();self.wfile.write(code.encode())
        else:super().do_GET()
    def do_POST(self):
        name=self.path[1:]
        if not name.replace('-','').isalnum():self.send_error(400);return
        data=self.rfile.read(int(self.headers['Content-Length']))
        if data.startswith(b'\x89PNG'):(out/(name+'.png')).write_bytes(data)
        else:print(name,data.decode()[:500],flush=True)
        self.send_response(204);self.end_headers()
def ready():
    c.size(960,640)
    c.go('http://127.0.0.1:%d/native/'%server.server_port,1.2)
    c.click('[data-lang=zh]',.8)
    for i in range(70):
        c.js('if(window.lab)document.title=lab.camera?"Loaded":"Error"',.25)
        if c.title()==b'Loaded':break
    else: c.shot('load-error');raise RuntimeError(c.title())
    c.js("""window.frozen=true;lab.stop();window.draw=(dt=0)=>lab.camera.draw(dt,false,false);
      window.saveFrame=name=>{draw();document.querySelector('#world').toBlob(b=>fetch('/'+name,{method:'POST',body:b}))};
      lab.j.view=2;lab.j.quiet=true;draw(.1)""",.5)
def compare():
    for dp in [1,2]:
        for tag,zoom,sky in [('far',.65,0),('mid',1.65,0),('near',4,0),('night',4,2)]:
            n=mode+'-'+tag+'-'+str(dp)
            c.js(f"Object.defineProperty(window,'devicePixelRatio',{{configurable:true,value:{dp}}});lab.j.sky={sky};lab.j.zoom={zoom};saveFrame('{n}')",.55)
            print(n,flush=True)
    c.wait(1)
if __name__=='__main__':
    with http.server.ThreadingHTTPServer(('127.0.0.1',0),functools.partial(Handler,directory='dku-online')) as server:
        threading.Thread(target=server.serve_forever,daemon=True).start()
        ready()
        if mode in ('before','after'):compare()
        else:
            from paths05 import perform
            perform(c)
        server.shutdown()
