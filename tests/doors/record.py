"""Replay a short run from each facade. Only camera azimuth and the capture clock are test controlled."""
import sys,os,pathlib,threading,http.server,functools,json
sys.path.insert(0,'tests/letters')
import capture as c
out=c.out=pathlib.Path('build/doors/shots')
out.mkdir(parents=True,exist_ok=True)
class Handler(http.server.SimpleHTTPRequestHandler):
    def log_message(self,*args):pass
    def do_GET(self):
        if self.path in ['/native/main.mjs','/native/view.mjs']:
            code=pathlib.Path(self.translate_path(self.path)).read_text()
            code=code.replace('if(camera&&!paused','if(camera&&!window.frozen&&!paused')
            code=code.replace('loading=false;', 'loading=false;window.lab={camera,j,s,stop,show};')
            code=code.replace('cam.lookAt(focus.clone().add(offset));','''if(window.pose&&s.scene==="campus"){
              const {x,z,u,v,top}=window.pose;
              const at=new T.Vector3(x,top?0:3.9,z);
              cam.position.copy(at).add(new T.Vector3(top?0:u*470,top?500:130,top?.01:v*470));cam.near=top?486:476;cam.lookAt(at);
            }else {cam.near=.1;cam.lookAt(focus.clone().add(offset));}''')
            self.send_response(200);self.send_header('Content-Type','text/javascript');self.end_headers();self.wfile.write(code.encode())
        else:super().do_GET()
    def do_POST(self):
        name=self.path[1:]
        if not name.replace('-','').isalnum():self.send_error(400);return
        data=self.rfile.read(int(self.headers['Content-Length']))
        if data.startswith(b'\x89PNG'):(out/(name+'.png')).write_bytes(data)
        else:print(name,data.decode()[:500],flush=True)
        self.send_response(204);self.end_headers()
with http.server.ThreadingHTTPServer(('127.0.0.1',0),functools.partial(Handler,directory='dku-online')) as server:
    threading.Thread(target=server.serve_forever,daemon=True).start()
    c.size(960,640);c.go('http://127.0.0.1:%d/native/'%server.server_port,1.3)
    c.click('[data-lang=zh]',.9)
    for i in range(100):
        c.js('if(window.lab)document.title=lab.camera?"Loaded":"Error"',.25)
        if c.title()==b'Loaded':break
    else:raise RuntimeError(c.title())
    c.js('window.frozen=true;lab.stop();lab.show(lab.s.data.doors[15].id)',1)
    c.shot('web-retired-zh')
    c.js("lab.show('map')",.7);c.shot('web-map-zh');c.click('#language',.7);c.size(390,844)
    c.js('lab.show(lab.s.data.doors[14].id)',.6);c.shot('web-east-en')
    c.size(960,640)
    registry=json.loads(pathlib.Path('server/src/main/resources/entrances06.json').read_text())
    poses=[[v['id'].split(':')[1],v['sill'],*axis] for v,axis in zip(registry['candidates'],[[-1,0],None,[0,-1],[1,0]]) if axis]
    c.js("window.candidates="+json.dumps(poses))
    c.js("""(async()=>{
      const {s,j,camera,stop}=lab;stop();j.quiet=true;j.view=2;j.zoom=3.1;
      const shot=async name=>{
        const blob=await new Promise(ok=>document.querySelector('#world').toBlob(ok));
        await fetch('/'+name,{method:'POST',body:blob});
      };
      let n=0;
      for(const no of [66,53,50,58,57,6,5,9,10,15,14,4,1,11,54]){
        const d=s.data.doors[no-1],u=d.dx,v=d.dy;
        const [x,z]=s.world(d.sill.x,d.sill.y,'campus');
        window.pose={x,z,u,v,top:false};
        Object.assign(s,{scene:'campus',last:'',lock:'',portal:false,stroll:true,x:d.outside.x+u*5,y:d.outside.y+v*5});
        camera.cast.stride.yaw=Math.atan2(-u,-v);
        camera.draw(.2,false,false);camera.draw(.2,false,false);
        await shot('web-'+no+'-front');
        pose.top=true;camera.draw(.16,false,false);await shot('web-'+no+'-plan');
        if(![66,53,50,58,57,6].includes(no))continue;
        pose.top=false;
        let entry='';
        for(let i=0;i<21;i++){
          for(let k=0;k<5&&!entry;k++)entry=s.step(-u,-v,true);
          camera.draw(1/12,!entry,false);
          await shot('D'+String(n++).padStart(4,'0'));
        }
        await fetch('/route',{method:'POST',body:JSON.stringify([no,entry,s.scene,s.x,s.y])});
        if(entry!==d.id)throw Error('route '+no);
      }
      // Same model, no simulated entry or placed avatar at unverified hardware.
      Object.assign(s,{scene:'campus',x:s.data.spawn.x,y:s.data.spawn.y});
      for(const [name,p,u,v] of window.candidates){
        const [x,z]=s.world(p.x,p.y,'campus');
        window.pose={x,z,u,v,top:false};
        camera.draw(.2,false,false);
        await shot('candidate-'+name+'-front');
        pose.top=true;camera.draw(.2,false,false);await shot('candidate-'+name+'-plan');
      }
      document.title='OK';
    })().catch(e=>document.title=String(e))""")
    for i in range(540):
        if c.title()==b'OK':break
        if b'Error' in c.title():raise RuntimeError(c.title())
        c.wait(.4)
    assert c.title()==b'OK' and len(list(out.glob('D????.png')))==126
    print('PASS 15 front/plan pairs, 3 unlocated-in-game candidate pairs, 6 real-time motion traces, 126 captured frames')
