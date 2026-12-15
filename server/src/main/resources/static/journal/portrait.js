// Use only the public roster. User-uploaded account avatars remain independent.
let directory;
export async function portrait(parent,id,title){
  try{
    directory??=await (await fetch('/journal/img/cast/index.json')).json();
    const key=directory[id];
    if(!/^C\d{3}$/.test(key))return;
    const img=document.createElement('img');
    img.width=img.height=128;img.alt=title;img.className='figure';
    img.src='/journal/img/cast/'+key+'.png';
    img.onerror=()=>img.remove();
    parent.prepend(img);
  }catch{/* a missing image must not disable editing */}
}
