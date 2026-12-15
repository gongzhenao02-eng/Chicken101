"""In-engine WebKit screenshots. Only the loopback runner can place the avatar."""
import sys,json,threading,functools,http.server,re
from pathlib import Path
sys.path.insert(0,'tests/letters')
import capture as c
c.out=Path('build/clear26/shots')
c.out.mkdir(parents=True,exist_ok=True)

class Server(http.server.SimpleHTTPRequestHandler):
    def log_message(self,*args):pass
    def do_GET(self):
        if self.path=='/native/view.mjs':
            probe="""
            window.checkActor=()=>{
              const gl=r.getContext(),o=cast.people.get(j.avatar);
              const pos=o.pivot.position.clone().add(new T.Vector3(0,.89,0)).project(cam);
              const W=gl.drawingBufferWidth,H=gl.drawingBufferHeight,pp=H/(2*cam.top);
              const width=Math.ceil(pp*1.32),height=Math.ceil(pp*2.48);
              const x=Math.floor(W*(1+pos.x)/2-width/2),y=Math.floor(H*(1+pos.y)/2-height/2);
              function capture(layer,visible){
                cam.layers.set(layer);
                o.mesh.visible=visible;o.spot.visible=layer===0;
                r.render(world,cam);
                const buf=new Uint32Array(width*height);
                gl.readPixels(x,y,width,height,gl.RGBA,gl.UNSIGNED_BYTE,new Uint8Array(buf.buffer));
                return buf;
              }
              const a=capture(0,true),b=capture(0,false),c=capture(1,true),d=capture(1,false);
              let count=0,best=0;
              for(let k=0;k<c.length;k++)if(c[k]!==d[k]){best++;if(a[k]!==b[k])count++;}
              cam.layers.set(0);o.mesh.visible=o.spot.visible=true;r.render(world,cam);
              return [W,H,count,best];
            };
            """
            source=Path('dku-online/native/view.mjs').read_text().replace('r.render(world,cam);','r.render(world,cam);'+probe)
            self.send_response(200)
            self.send_header('Content-Type','text/javascript')
            self.end_headers()
            self.wfile.write(source.encode())
        elif self.path=='/native/main.mjs':
            source=Path('dku-online/native/main.mjs').read_text().replace('loading=false;', 'loading=false;window.lab={stop,s,j,camera};').replace('requestAnimationFrame(frame);','if(!window.staticTest)requestAnimationFrame(frame);')
            self.send_response(200)
            self.send_header('Content-Type','text/javascript')
            self.end_headers()
            self.wfile.write(source.encode())
        else:super().do_GET()

def wait(exp):
    for _ in range(145):
        c.js("document.title=("+exp+")?'ok':'loading'",.24)
        if c.title()==b'ok':return
    raise RuntimeError(exp,c.title())

match=re.search(rb'loopbackPorts":\[([0-9]+)',Path('/proc/1/cmdline').read_bytes())
port=int(match.group(1)) if match else 0
with http.server.ThreadingHTTPServer(('127.0.0.1',port),functools.partial(Server,directory='dku-online')) as server:
    threading.Thread(target=server.serve_forever,daemon=True).start()
    c.size(1280,800)
    c.go('http://127.0.0.1:%d/native/'%server.server_port)
    wait("document.querySelector('[data-lang=zh]')")
    c.click('[data-lang=zh]')
    wait('window.lab?.camera')
    c.js("""window.staticTest=true;lab.stop();lab.j.quiet=true;lab.s.stroll=true;lab.s.prefs.quality='high';""",.65)
    c.js("""const style=document.createElement('style');style.textContent='body > :not(#world){visibility:hidden!important}';document.head.appendChild(style)""")
    measures={}
    for label,x,y,view,zoom,*rest in json.loads(Path('tests/clear26/survey.json').read_text()):
        if label not in ('ab','ib','gate','room','lib','road','ad','ib-evening','ab-wide','lake'):continue
        scene,mode=rest or ('campus','neutral')
        c.js(f"""Object.assign(lab.s,{{x:{x},y:{y},scene:{scene!r}}});lab.s.prefs.mode={mode!r};
        Object.assign(lab.j,{{view:{view},zoom:{zoom}}});lab.camera.cast.stride.yaw=-.29;
        lab.camera.draw(0,false);document.title={label!r};""",.26)
        c.js("lab.camera.draw(0,false);",.48)
        c.shot('web-'+label+'-26',.34)
        assert c.title()==label.encode()
        c.js("document.title=JSON.stringify(window.checkActor())",.23)
        for n in range(96):
            if c.title().startswith(b'['):break
            c.wait(.15)
        row=json.loads(c.title())
        print('Web visibility',label,row,flush=True)
        measures[label]=row
    (c.out/'visibility-web-26.json').write_text(json.dumps(measures))
    assert all(total>0 and seen/total>.97 for w,h,seen,total in measures.values())
