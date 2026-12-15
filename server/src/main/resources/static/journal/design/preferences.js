// Device-only reading controls. No account data or changes to the campus profile.
const root=document.documentElement;
const prefs=document.createElement('div');
prefs.className='wj-prefs';
prefs.setAttribute('role','group');
prefs.setAttribute('aria-label','阅读设置');
const footer=document.querySelector('body > footer');
(footer||document.body).append(prefs);
function store(key,value){try{localStorage.setItem(key,value)}catch{}}
function read(key){try{return localStorage.getItem(key)}catch{return null}}
for(const [key,label] of [['quiet','减动效'],['contrast','高对比'],['solid','减透明']]){
  const b=document.createElement('button'),attr='data-wj-'+key;
  const apply=on=>{root.toggleAttribute(attr,on);b.setAttribute('aria-pressed',String(on))};
  b.textContent=label;
  b.onclick=()=>{apply(!root.hasAttribute(attr));store(attr,b.getAttribute('aria-pressed'))};
  apply(read(attr)==='true');
  prefs.append(b);
}
const sizes=[100,125,150,200],scale=document.createElement('button');
let i=Math.max(0,sizes.indexOf(Number(read('wj.scale'))));
function apply(){
  if(i)root.dataset.wjScale=sizes[i];
  else delete root.dataset.wjScale;
  scale.textContent='正文字号 '+sizes[i]+'%';
}
apply();
scale.onclick=()=>{i=(i+1)%sizes.length;store('wj.scale',sizes[i]);apply()};
prefs.append(scale);
const paused=()=>root.toggleAttribute('data-paused',document.hidden||!document.hasFocus());
for(const event of ['visibilitychange','blur','focus'])window.addEventListener(event,paused);
