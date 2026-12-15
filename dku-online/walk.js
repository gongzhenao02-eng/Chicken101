'use strict';
// One request in flight. Frames are unscaled RGBA from the same Swing paint pass.
const canvas=document.querySelector('canvas'),ctx=canvas.getContext('2d',{alpha:false}),ime=document.querySelector('#ime'),msg=document.querySelector('#state');
let events=[],text=false,live=true;
const queue=v=>events.push(v);
const code=e=>({ArrowUp:38,ArrowDown:40,ArrowLeft:37,ArrowRight:39,Enter:10,Escape:27,Backspace:8,Tab:9,Shift:16,Delete:127,Home:36,End:35,PageUp:33,PageDown:34})[e.key]||(/^F\d+$/.test(e.key)?111+Number(e.key.slice(1)):/^[a-z]$/i.test(e.key)?e.key.toUpperCase().charCodeAt(0):0);
const release=()=>{events=['clear']};
const hud=journalOverlay(canvas,queue,release);
function key(e){
 if(e.target!==canvas&&e.target!==ime)return;
 if(e.key==='F6'&&e.type==='keydown'&&hud.focus()){e.preventDefault();return}
 if(e.key==='Tab'&&e.shiftKey&&!text){release();hud.focus();e.preventDefault();return}
 if(e.metaKey||e.ctrlKey||e.altKey||e.isComposing)return;
 if(text&&e.key.length===1)return;
 const n=code(e);if(!n||e.key==='F11')return;
 e.preventDefault();if(!e.repeat||text)queue((e.type==='keydown'?'down ':'up ')+n)
}
window.addEventListener('keydown',key);window.addEventListener('keyup',key);
function sendText(){for(const c of ime.value)queue('char '+c.codePointAt(0));ime.value=''}
ime.addEventListener('input',e=>{if(!e.isComposing)sendText()});
ime.addEventListener('compositionend',()=>setTimeout(sendText,0));
function point(e){const r=canvas.getBoundingClientRect();return Math.floor((e.clientX-r.left)*1200/r.width)+' '+Math.floor((e.clientY-r.top)*760/r.height)}
canvas.onpointerdown=e=>{canvas.setPointerCapture(e.pointerId);queue('press '+point(e));if(e.pointerType==='touch')ime.focus({preventScroll:true})};
canvas.onpointermove=e=>{if(events.at(-1)?.startsWith('move '))events.pop();queue('move '+point(e))};
canvas.onpointerup=e=>queue('release '+point(e));canvas.onpointercancel=release;
canvas.onwheel=e=>{e.preventDefault();queue('wheel '+point(e)+' '+Math.sign(e.deltaY))};
for(const [label,n] of Object.entries({'←':37,'↑':38,'↓':40,'→':39,'跑':16,'互动':81,'地图':9,'资源':82,'确认':10,'返回':27})){
 const b=document.createElement('button');b.dataset.key=n;b.textContent=label;document.querySelector('nav').append(b);
 b.onpointerdown=e=>{b.setPointerCapture(e.pointerId);queue('down '+n)};b.onlostpointercapture=()=>queue('up '+n)
}
const post=(body,keepalive=false)=>fetch('./frame',{method:'POST',headers:{'Content-Type':'application/x-dku-frame'},body,keepalive});
window.onblur=()=>{release();if(text)ime.value=''};window.onpagehide=()=>{live=false;post('clear',true).catch(()=>{})};window.onpageshow=()=>{if(!live){live=true;requestAnimationFrame(draw)}};
async function draw(){
 if(!live)return;
 if(document.hidden){release();setTimeout(draw,200);return}
 try{
  const res=await post(events.splice(0,256).join('\n'));if(res.status===409){setTimeout(draw,150);return}if(!res.ok)throw Error('本机绘图服务尚未启动');
  const a=new Uint8ClampedArray(await res.arrayBuffer());if(a.length!==1200*760*4+3||a.at(-2)!==1)throw Error('画面传输中断');
  if(Boolean(a[0])!==text){text=!!a[0];(text?ime:canvas).focus({preventScroll:true})}
  hud.update(a.at(-1));ctx.putImageData(new ImageData(a.subarray(1,-2),1200,760),0,0);msg.hidden=true;requestAnimationFrame(draw)
 }catch(e){hud.update(0);msg.hidden=false;msg.textContent=e.message+'。请从本机启动器打开网页。';const a=document.createElement('a');a.href='world.html';a.textContent='返回总图';msg.append(a);const retry=document.createElement('button');retry.textContent='重试';retry.onclick=()=>{msg.hidden=true;draw()};msg.append(retry)}
}
canvas.focus();requestAnimationFrame(draw);
