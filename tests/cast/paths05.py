import json,time,subprocess
def perform(c):
    c.js('lab.s.closeup=true;lab.j.view=2;saveFrame("web-close")',.7)
    c.js('lab.show("choose")',.7)
    c.check("document.querySelectorAll('article img').length===7")
    c.shot("web-pick-zh")
    c.click('#language')
    c.size(390,844);c.shot("web-pick-en")
    c.click('article button:nth-child(2)')
    c.check("lab.j.avatar==='02-moning'")
    c.size(960,640)
    c.js('lab.show("studio")')
    c.check("document.querySelectorAll('article button').length>=40")
    c.shot("web-studio-en")
    c.click('article button')
    c.check("lab.s.stroll===true")
    c.js('lab.j.avatar="01-qinghe";lab.j.sky=0;lab.s.closeup=true;draw(.2);draw(.2)')
    c.js('''(async()=>{
      const {s,camera,j}=lab,canvas=document.querySelector('#world');
      const dirs=[[0,1],[1,1],[1,0],[1,-1],[0,-1],[-1,-1],[-1,0],[-1,1]];
      let frame=0;
      const capture=async n=>{
        const b=await new Promise(res=>canvas.toBlob(res));
        await fetch('/'+n,{method:'POST',body:b});
      };
      for(const run of [false,true]){
        for(const [x,y] of dirs){
          for(let i=0;i<12;i++){
            for(let k=0;k<5;k++)s.step(x,y,run);
            camera.draw(1/12,true,false);
            await capture('W'+String(frame++).padStart(4,'0'));
          }
        }
      }
      for(let i=0;i<6;i++){camera.draw(1/12,false,false);await capture('W'+String(frame++).padStart(4,'0'));}
      const anchor=s.data.targets['npc:ccte_1'];
      s.x=anchor.x;s.y=anchor.y+6;s.closeup=false;j.zoom=1.25;j.view=0;
      let times=[];
      for(let i=0;i<15;i++){
        const st=performance.now();camera.draw(1/30,false,false);
        const gl=canvas.getContext('webgl2');gl.finish();times.push(performance.now()-st);
      }
      await capture('web-crowd');
      await fetch('/webstats',{method:'POST',body:JSON.stringify({people:camera.cast.people.size,ms:times,steps:camera.cast.stride.contacts})});
      j.sky=2;camera.draw(.22,false,false);await capture('web-night');
      j.sky=0;s.closeup=true;
      for(const [name,id] of [['photo','02-moning'],['page','03-zhenshu'],['wave','04-xingran'],['glasses','05-linyue'],['skate','06-wenche'],['tail','legacy']]){
        s.demo=name;j.avatar=id;camera.cast.stride.yaw=0;
        camera.draw(.21,false,false);camera.draw(1,false,false);await capture('web-'+name);
      }
      document.title='Complete';
    })().catch(e=>{console.error(e);document.title='Broken'})''',.1)
    for i in range(700):
        c.wait(.5)
        if c.title()==b'Complete':break
        if c.title()==b'Broken':raise ValueError('capture')
        if i%30==1:print('Web frames',len(list(c.out.glob('W*.png'))),flush=True)
    assert c.title()==b'Complete',c.title()
    assert len(list(c.out.glob('W*.png')))==198
    print('PASS 8-way walk/run, avatar switching, studio and day/night')
