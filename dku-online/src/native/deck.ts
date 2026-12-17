import {JUMP,DASH} from './travel.mjs';

// The stick and the two action buttons own different pointers. In particular,
// do not focus a HUD menu on pointerdown or release someone else's capture.
export function travelDeck(s,j,toggle,locale=globalThis.CampusLocale) {
  const deck=document.createElement('div');
  deck.id='travel-deck';
  deck.hidden=true;
  function make(id,key,path,act) {
    const button=document.createElement('button');
    button.id=id;
    button.type='button';
    button.setAttribute('aria-keyshortcuts',key);
    button.innerHTML='<svg aria-hidden="true" viewBox="0 0 32 32" fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="2.4"><path d="'+path+'"/></svg><span></span>';
    const fire=()=>{if(!deck.hidden&&!s.closeup)act();};
    if(id==='lens'){
      // Use exactly one activation path for the toggle. A touch can emit
      // both pointerdown and a compatibility click with detail zero.
      button.onclick=fire;
    }else{
      // Movement fires immediately, even as a second finger on the screen.
      button.onpointerdown=e=>{
        if(e.button!==0)return;
        e.preventDefault();fire();
      };
      button.onclick=e=>{
        if(!e.detail&&!e.pointerType)fire();
      };
    }
    button.oncontextmenu=e=>e.preventDefault();
    deck.append(button);
    return button;
  }
  const jump=make('jump','Space','M6 16L16 6L26 16 M10 20L16 14L22 20 M4 24Q16 29 28 24',()=>s.travel.request(JUMP));
  const dash=make('dash','C','M4 11H13M2 16H10M5 21H13 M17 6L28 16L17 26L21 16Z M13 13L16 16L13 19',()=>s.travel.request(DASH));
  const lens=make('lens','T','M2 16Q16 -3 30 16Q16 35 2 16Z M21 16A5 5 0 1 1 11 16A5 5 0 1 1 21 16',toggle);
  document.body.append(deck);
  let previous='',time=-1,flight=false;
  function label(el,text,key){
    text=locale?.script(text)??text;
    el.lastChild.textContent=text;
    el.title=text+' · '+key;
    el.setAttribute('aria-label',el.title);
  }
  return (show:boolean)=>{
    if(deck.hidden===show)deck.hidden=!show;
    if(!show)return;
    const third=j.view===4,zh=j.lang==='zh',state=(locale?.state.lang??j.lang)+third;
    if(previous!==state){
      previous=state;
      const translate=locale?.text??(text=>text);
      label(jump,zh?'跳跃':translate('Jump'),'Space');
      label(dash,zh?'冲刺':translate('Dash'),'C');
      label(lens,zh?(third?'俯视':'跟随'):translate(third?'Above':'Follow'),'T');
      deck.dataset.view=third?'chase':'overview';
    }
    const t=s.travel;
    if(t.cooldown!==time){
      time=t.cooldown;
      dash.setAttribute('aria-disabled',String(time>0));
      dash.style.setProperty('--charge',(1-time/t.config.cooldown)+'turn');
    }
    if(flight!==!!t.vertical){
      flight=!!t.vertical;
      jump.classList.toggle('airborne',flight);
    }
  };
}
