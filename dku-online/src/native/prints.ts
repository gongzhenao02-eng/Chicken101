// Offline illustrations are direct WebP frame exports of the shipped Godot scene.
// This viewer imports neither Three.js nor the GLB models. It can remain usable
// if the WebGL context was lost, and keeps the live camera untouched on close.
export function prints(shots,j,ui){
  const pane=document.createElement('dialog');
  pane.id='gardenPrints';document.body.append(pane);
  const L=(zh,en)=>j.lang==='zh'?(Array.isArray(zh)?zh.map(window.CampusLocale.script):window.CampusLocale.script(zh)):en;
  const title=q=>L(q[0],q[1]);
  let i=0,compare=false,split=52,side=[0,2],jump=null;
  const name=num=>String(num+1).padStart(2,'0');
  function create(parent,type,txt=''){
    const el=document.createElement(type);el.textContent=txt;parent.append(el);return el;
  }
  function key(parent,n,fn){
    const b=create(parent,'button',n);b.type='button';b.onclick=fn;return b;
  }
  function shift(by){
    compare=false;i=(i+by+shots.length)%shots.length;draw();
  }
  function close(){pane.close();}
  function draw(){
    pane.lang=window.CampusLocale.contentLocale();pane.dir='ltr';
    const seasons=L(['春樱','盛夏','金秋','初雪'],['Spring','Summer','Autumn','Winter']);
    const station=compare?12:i, shot=shots[station];
    const caption=compare?L('一庭四时','Seasons at the court'):title(shot.title);
    pane.setAttribute('aria-label',caption);pane.replaceChildren();
    const nav=create(pane,'nav');
    create(nav,'b',compare?'DKU   /   04':'DKU   /   '+name(i)+'   ·   16');
    key(nav,L('上一景','Prev'),()=>shift(-1));
    key(nav,L('下一景','Next'),()=>shift(1));
    key(nav,compare?L('回到图集','Gallery'):L('对比四季','Seasons'),()=>{compare=!compare;draw();});
    key(nav,L('语言','Language'),ui.language);
    key(nav,L('返回','Back'),close);
    const frame=create(pane,'section');
    const image=(file,n)=>{
      const img=create(frame,'img');img.src='gallery/'+file+'.webp';img.alt=n;img.draggable=false;return img;
    };
    if(compare){
      image('court'+side[1],seasons[side[1]]);
      image('court'+side[0],seasons[side[0]]);
      const slider=create(frame,'input');slider.type='range';slider.min='0';slider.max='100';slider.value=String(split);
      slider.ariaLabel=L('左右拖动，对照同一机位','Slide to compare');
      slider.oninput=()=>{split=Number(slider.value);frame.style.setProperty('--part',split+'%');};
      slider.oninput();
    }else image(name(i),caption);
    const bar=create(pane,'footer');
    const heading=create(bar,'div');
    create(heading,'strong',caption);
    create(heading,'small',compare?L('拖动分隔线 · 体育馆水庭','Drag the divider · Fountain court'):title(shot.note));
    if(compare){
      for(const n of [0,1])key(bar,(n===0?'◧  ':'◨  ')+seasons[side[n]],()=>{
        do{side[n]=(side[n]+1)%4;}while(side[n]===side[1-n]);draw();
      });
    }
    key(bar,L('地点详情','Details'),()=>{close();ui.detail(shot.place);});
    if(ui.canEnter()||jump)key(bar,L('进入这处 3D','See in 3D'),()=>{
      close();if(jump)jump(station);else ui.enter(station);
    });
    const rail=create(pane,'div');rail.className='printRail';
    for(const [n,view] of shots.entries()){
      const b=key(rail,name(n)+'  '+title(view.title),()=>{i=n;compare=false;draw();});
      b.setAttribute('aria-current',String(station===n));
    }
    pane.focus({preventScroll:true});
    rail.querySelector('[aria-current=true]')?.scrollIntoView({inline:'nearest',block:'nearest'});
  }
  pane.addEventListener('keydown',e=>{
    e.stopPropagation();
    if(e.target.type==='range')return;
    if(e.key==='ArrowLeft')shift(-1);
    if(e.key==='ArrowRight')shift(1);
  });
  return {active:()=>pane.open,draw,open:(index=i,onJump=null)=>{
    jump=onJump;i=index;compare=false;pane.showModal();draw();
  }};
}
