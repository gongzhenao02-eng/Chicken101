'use strict';
const $=s=>document.querySelector(s);
const categories=['全部','书籍','电子产品','生活用品','服饰','其他'];
const samples=[
 {id:'demo-1', name:'微积分教材', category:'书籍',price:45,condition:'八成新',location:'图书馆门口',description:'演示帖子：教材含少量铅笔笔记。',sold:false},
 {id:'demo-2', name:'宿舍阅读台灯', category:'生活用品',price:30,condition:'九成新',location:'学生宿舍',description:'演示帖子：三档亮度，含电源。',sold:false},
 {id:'demo-3', name:'无线键盘', category:'电子产品',price:65,condition:'有使用痕迹',location:'社区中心',description:'演示帖子：正常使用，外壳有轻微划痕。',sold:false},
 {id:'demo-4', name:'校园活动帆布袋', category:'服饰',price:0,condition:'全新',location:'学术楼',description:'演示帖子：免费自取。',sold:true},
];
const key='dku-market-listings-v1';
let mine=[];try{const data=JSON.parse(localStorage.getItem(key)||'[]'); if(Array.isArray(data))mine=data.filter(x=>x&&typeof x.id==='string'&&typeof x.name==='string');}catch{}
let view='browse', category='全部',editing=null,photo='',toastTimer, imageGeneration=0;
const form=$('#listing-form'), editor=$('#editor'), detail=$('#detail');
function el(tag,txt,cls){const n=document.createElement(tag);if(txt!==undefined)n.textContent=txt;if(cls)n.className=cls;return n;}
function notify(s){const t=$('#toast');t.textContent=s;clearTimeout(toastTimer);toastTimer=setTimeout(()=>t.textContent='',2500);}
function persist(next){try{localStorage.setItem(key,JSON.stringify(next));mine=next;return true;}catch {return false;}}
function setView(v){view=v;category='全部';$('#query').value='';$('#available').checked=false;render();}
const cash=p=> Number(p)===0?'免费':`¥${Number(p).toLocaleString('zh-CN',{maximumFractionDigits:2})}`;
function render(){
 document.querySelectorAll('[data-view]').forEach(b=>b.setAttribute('aria-pressed',String(b.dataset.view===view)));
 $('#market-title').textContent=view==='mine'?'我的发布':'浏览商品';
 $('#categories').replaceChildren(...categories.map(c=>{const b=el('button',c);b.type='button';b.setAttribute('aria-pressed',String(c===category));b.onclick=()=>{category=c;render();[...$('#categories').children].find(n=>n.textContent===c)?.focus();};return b;}));
 const q=$('#query').value.trim().toLowerCase();
 const data=(view==='mine'?mine:[...mine,...samples]).filter(x=>(category==='全部'||x.category===category)&&(!$('#available').checked||!x.sold)&&(!q||[x.name,x.category,x.description,x.location].join(' ').toLowerCase().includes(q)));
 $('#result-count').textContent=`${data.length} 件商品`; $('#empty').hidden=Boolean(data.length);
 $('#empty-title').textContent=view==='mine'?'没有符合条件的发布':'没有找到商品';
 $('#empty-copy').textContent=view==='mine'?'试试清除筛选，或发布你的第一件闲置。':'换个关键词或清除筛选。';
 $('#empty-action').textContent=view==='mine'&&!mine.length?'发布第一件商品':'清除筛选';
 $('#empty-action').onclick=()=>view==='mine'&&!mine.length?openEditor():setView(view);
 const grid=$('#catalog');grid.replaceChildren();
 for(const x of data){
  const card=$('#product-template').content.firstElementChild.cloneNode(true), f=(s,t)=>card.querySelector(s).textContent=t;
  const pic=card.querySelector('img');if(x.image){pic.src=x.image;pic.loading='lazy';}else{pic.hidden=true;card.querySelector('.media-placeholder').hidden=false;}
  f('.stock',x.id.startsWith('demo-')?`示例 · ${x.sold?'已售':'在售'}`:(x.sold?'已售':'在售')); f('.product-category',x.category);f('.product-title',x.name);f('.price',cash(x.price));f('.condition',x.condition);f('.location span',x.location||'校内面交');
  card.addEventListener('click',()=>openDetail(x));grid.append(card);
 }
}
function adjustContact(){form.elements.contact.placeholder=form.elements.contactType.value==='email'?'请输入邮箱地址':'请输入微信号';}
function setPhoto(src){photo=src;const wrap=$('#image-preview'),img=wrap.querySelector('img');wrap.hidden=!src;if(src)img.src=src;else img.removeAttribute('src');}
function error(s){const p=$('#form-error');p.hidden=!s;p.textContent=s||'';}
function openEditor(x){
 if(detail.open)detail.close(); form.reset();imageGeneration++;editing=x?.id??null;error('');
 $('#editor-title').textContent=x?'编辑商品':'发布帖子';$('#save-listing').textContent=x?'保存修改':'发布商品';
 if(x)for(const n of ['name','price','condition','category','location','description','contactType','contact'])form.elements[n].value=x[n]??'';
 setPhoto(x?.image||'');adjustContact();editor.showModal();
}
function openDetail(x){
 const wrap=$('#detail-content');
 const title=el('h2',x.name);title.id='detail-title';title.style.paddingRight='37px';
 wrap.replaceChildren(title,el('strong',cash(x.price),'price'),el('p',`${x.category} · ${x.condition} · ${x.sold?'已售':'在售'} · ${x.location||'校内面交'}`,'detail-meta'));
 if(x.image){const pic=el('img',undefined,'detail-image');pic.src=x.image;pic.alt=x.name;wrap.append(pic);}
 wrap.append(el('p',x.description,'detail-copy'),el('p',x.contact?`${x.contactType==='email'?'邮箱':'微信'}：${x.contact}`:'示例帖子，不提供真实联系方式。','detail-meta'));
 if(mine.some(i=>i.id===x.id)){
  const actions=el('div',undefined,'dialog-actions');
  const edit=el('button','编辑','button secondary');edit.onclick=()=>openEditor(x);
  const sold=el('button',x.sold?'重新上架':'标记已售','button secondary');sold.onclick=()=>{if(persist(mine.map(i=>i.id===x.id?{...i,sold:!i.sold}:i))){detail.close();render();notify('已更新状态');}else notify('无法保存');};
  const remove=el('button','删除','button secondary');remove.onclick=()=>{if(!confirm('删除此发布？'))return;if(persist(mine.filter(i=>i.id!==x.id))){detail.close();render();notify('已删除');}else notify('无法保存');};
  actions.append(edit,sold,remove);wrap.append(actions);
 }
 detail.showModal();
}
for(const s of ['[data-publish]','[data-close]'])document.querySelectorAll(s).forEach(x=>x.addEventListener('click',()=>s==='[data-publish]'?openEditor():x.closest('dialog').close()));
document.querySelectorAll('[data-view]').forEach(b=>b.addEventListener('click',()=>setView(b.dataset.view)));
$('#query').addEventListener('input',render);$('#available').addEventListener('change',render);form.elements.contactType.addEventListener('change',adjustContact);
for(const c of ['请选择分类',...categories.slice(1)]){const o=el('option',c);o.value=c==='请选择分类'?'':c;$('#form-category').append(o);}
$('#remove-image').onclick=()=>{imageGeneration++;form.elements.image.value='';setPhoto('');};
form.elements.image.addEventListener('change',async ()=>{
 const f=form.elements.image.files[0];const token=++imageGeneration;if(!f)return;error('');if(!['image/webp','image/png','image/jpeg'].includes(f.type)||f.size>10*1024**2){error('请选择 10 MB 以下的 JPG、PNG 或 WebP 图片。');form.elements.image.value='';return;}
 try{const b=await createImageBitmap(f);if(token!==imageGeneration){b.close();return;}const scale=Math.min(1,900/Math.max(b.width,b.height)), cv=el('canvas');cv.width=Math.round(b.width*scale);cv.height=Math.round(b.height*scale);const g=cv.getContext('2d');g.fillStyle='#fffdf7';g.fillRect(0,0,cv.width,cv.height);g.drawImage(b,0,0,cv.width,cv.height);b.close();setPhoto(cv.toDataURL('image/jpeg',.78));}
 catch{if(token===imageGeneration)error('无法读取这张图片。');}
});
form.addEventListener('submit',e=>{
 e.preventDefault(); error('');const values=Object.fromEntries(new FormData(form));delete values.image;
 for(const n of ['name','description','contact','location'])values[n]=String(values[n]||'').trim();
 if(!values.name||!values.contact||!values.description){error('请填写商品名称、描述和联系方式。');return;}
 if(values.contactType==='email'&&!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(values.contact)){error('请输入有效的邮箱地址。');return;}
 const prior=mine.find(x=>x.id===editing);const listing={...values,category:values.category||'其他',price:Number(values.price),id:editing||crypto.randomUUID(),image:photo,sold:prior?.sold||false};
 const next=prior?mine.map(x=>x.id===editing?listing:x):[listing,...mine];
 if(!persist(next)){error('浏览器无法保存，可能是本地空间不足。可尝试缩小图片。');return;}
 editor.close();setView('mine');notify(prior?'修改已保存':'已保存到此浏览器');
});
render();
