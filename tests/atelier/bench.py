"""Real WebKit frame timings. The loopback harness records no identities."""
import sys,os,pathlib,json,threading,functools,http.server,statistics,time,re
sys.path.insert(0,'tests/letters')
import capture as c
p=pathlib.Path('build/atelier'); c.out=p/'shots';c.out.mkdir(exist_ok=True,parents=True)
tag=sys.argv[1]
raw=[]
class Server(http.server.SimpleHTTPRequestHandler):
 def log_message(self,*args):pass
 def do_POST(self):
    raw.append(json.loads(self.rfile.read(int(self.headers['Content-Length']))))
    self.send_response(204);self.end_headers()
 def do_GET(self):
    if self.path=='/native/view.mjs':
        source=pathlib.Path('dku-online/native/view.mjs').read_text().replace('r.render(world,cam);','r.render(world,cam);window.cost=[r.info.render.calls,r.info.render.triangles];')
        if tag!="scenes" and not tag.endswith("-hd"):source=source.replace("const weather=climate();","const weather=climate();weather.scale=1;")
        self.send_response(200);self.send_header('Content-Type','text/javascript');self.end_headers();self.wfile.write(source.encode())
    elif self.path=='/native/main.mjs':
        source=pathlib.Path('dku-online/native/main.mjs').read_text().replace('loading=false;', 'loading=false;window.lab={stop,show,s,j,camera,action,mark,tr};')
        self.send_response(200);self.send_header('Content-Type','text/javascript');self.end_headers();self.wfile.write(source.encode())
    else:super().do_GET()
def wait(exp,n=150):
 for _ in range(n):
    c.js("if("+exp+")document.title='ok'",.25)
    if c.title()==b'ok':return
 raise Exception(exp,c.title())
match=re.search(rb'loopbackPorts":\[([0-9]+)',pathlib.Path('/proc/1/cmdline').read_bytes())
port=int(match.group(1)) if match else 0
with http.server.ThreadingHTTPServer(('127.0.0.1',port),functools.partial(Server,directory='dku-online')) as server:
 threading.Thread(target=server.serve_forever,daemon=True).start()
 c.size(960,640)
 if tag=='scenes':
    c.go('http://127.0.0.1:%d/native/'%server.server_port,1);c.js("document.querySelector('[data-lang=zh]')?.click()");wait('window.lab?.camera');exec(pathlib.Path('tests/atelier/scenes.py').read_text());sys.exit()
 for i in range(3):
    c.go('http://127.0.0.1:%d/native/?bench=%d'%(server.server_port,i),1)
    c.js("document.querySelector('[data-lang=zh]')?.click()")
    wait("window.lab?.camera")
    c.js("""lab.stop();lab.j.quiet=true;lab.s.prefs.quality='high';lab.s.prefs.mode='neutral';
    lab.j.zoom=1;lab.j.view="""+('1' if tag.startswith('wide') else '0')+""";
    let t=performance.now(),dt=[],cost=[],t0=t,n=-15;
    function measure(now){
      if(n>=0&&now>t){dt.push(now-t);cost.push(window.cost);}
      t=now;
      Object.assign(lab.s,{x:1269.5,y:1188.73-Math.max(0,n)*.64});
      n++;
      if(dt.length<72)requestAnimationFrame(measure);
      else fetch('/timing',{method:'POST',body:JSON.stringify({ready:t0,dt,cost,dpr:devicePixelRatio,size:[innerWidth,innerHeight],pixels:[document.querySelector('canvas').width,document.querySelector('canvas').height],pose:[lab.s.x,lab.s.y]})});
    } requestAnimationFrame(measure);""")
    for _ in range(500):
        if len(raw)>i:break
        c.wait(.2)
    assert len(raw)>i
    samples=sorted(raw[-1]['dt'])
    print(tag,i,'ready ms',round(raw[-1]['ready']),'p50 p95 p99 >50ms',*[round(samples[int(x*len(samples))],1) for x in [.5,.95,.99]],sum(x>50 for x in samples),flush=True)
    (p/(tag+'.json')).write_text(json.dumps(raw))
    if i==0:c.shot(tag)
    c.go('about:blank',.5)
