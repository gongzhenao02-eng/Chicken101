for name in ['point:tower','place:library','place:innovation-building','point:lake','place:community-center-e','place:soccer-field','place:residence-hall']:
    c.js("Object.assign(lab.s,(({x,y})=>({x,y}))(lab.s.data.targets["+json.dumps(name)+"]));lab.j.zoom=.8;lab.j.view=2;lab.s.prefs.quality='high';")
    for mode in ['neutral','mist','noon','gold','night']:
        c.js("lab.s.prefs.mode='"+mode+"';lab.camera.draw(0,false)",.48)
        c.shot(name.split(':')[1]+'-'+mode)
c.js("lab.s.prefs.quality='low';lab.s.prefs.rain=true;lab.camera.draw(0,false)")
c.shot('economy')
c.js("lab.show('climate')")
c.shot('sound-zh')
for width,height in [(320,640),(360,740),(390,844),(430,840),(844,390)]:
    c.size(width,height)
    c.js("lab.stop();lab.show('climate')",.6)
    c.js("document.title=String(document.querySelector('dialog').scrollWidth-document.querySelector('dialog').clientWidth)")
    c.shot('width-'+str(width));assert c.title()==b'0'
    c.click('#language');c.js("document.title=String(document.querySelector('dialog').scrollWidth-document.querySelector('dialog').clientWidth)");c.shot('other-'+str(width));assert c.title()==b'0';c.click('#language')
c.size(960,640)
c.js("lab.stop();lab.s.prefs.quality='high';Object.assign(lab.s,{x:1269.5,y:1188.73});lab.j.quiet=false;lab.s.prefs.mode='mist';")
c.record('water-court',{15:"lab.s.prefs.mode='noon'",34:"lab.s.prefs.mode='gold'",57:"lab.s.prefs.mode='night'",83:"lab.show('tasks')",110:"lab.show('resource:library')",135:"lab.show('climate')"},11)
