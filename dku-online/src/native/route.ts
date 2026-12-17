const dist=(a,b)=>Math.hypot(a[0]-b[0],a[1]-b[1]);
export function router(data){
  const {tiles,coords,arcs,ports}=data.nav;
  const doors=Object.fromEntries(data.doors.map(d=>[d.id,d])),gate=new Map();
  // Store contiguous adjacency lists. A signed 1-based port denotes a
  // transition in one direction, zero denotes an ordinary walking edge.
  const offset=new Uint32Array(coords.length+1);
  for(const edges of [arcs,ports])for(const edge of edges){
    offset[edge[0]+1]++;offset[edge[1]+1]++;
  }
  for(let i=1;i<offset.length;i++)offset[i]+=offset[i-1];
  const sizeOfArcs=offset[coords.length],tail=offset.slice();
  const adjacent=new Uint32Array(sizeOfArcs),weights=new Float64Array(sizeOfArcs),port=new Int32Array(sizeOfArcs);
  function link(a,b,w,k){
    const i=tail[a]++;
    adjacent[i]=b;weights[i]=w;port[i]=k;
  }
  for(const [a,b] of arcs){
    const w=dist(coords[a],coords[b]);
    link(a,b,w,0);link(b,a,w,0);
  }
  for(const [i,[a,b,id]] of ports.entries()){
    gate.set(id,a);link(a,b,12,i+1);link(b,a,12,-1-i);
  }
  // paths.py splits each scene on 20-unit lines. The largest valid snap
  // is 20 units, so a local 3x3 query also handles points in a doorway.
  const cell=20,grid=new Map();
  for(const [scene,info] of Object.entries(data.scenes)){
    const rows=new Map(),[a,b]=info.slice;
    grid.set(scene,rows);
    for(let i=a;i<b;i++){
      const [x,y]=tiles[i],key=Math.floor(x/cell)+65536*Math.floor(y/cell);
      if(!rows.has(key))rows.set(key,[]);
      rows.get(key).push(i);
    }
  }
  function tile(scene,x,y){
    const rows=grid.get(scene),center=Math.floor(x/cell)+65536*Math.floor(y/cell);
    let best=Infinity,at=-1,point;
    for(let j=-1;j<=1;j++)for(let k=-1;k<=1;k++){
      const bucket=rows.get(center+j*65536+k);
      if(!bucket)continue;
      for(const i of bucket){
        const [l,t,r,h]=tiles[i],u=Math.min(r,Math.max(l,x)),v=Math.min(h,Math.max(t,y));
        const cost=(x-u)**2+(y-v)**2;
        if(cost<best||cost===best&&i<at){best=cost;at=i;point=[u,v];}
      }
    }
    return {at,point,best};
  }

  // A single reverse Dijkstra frontier for the active trip. Continue only
  // if the next position is outside the settled set. No per-query node arrays.
  const next=new Int32Array(coords.length),cost=new Float64Array(coords.length);
  const settled=new Uint8Array(coords.length),transitions=new Map();
  const heap=new Int32Array(coords.length),slot=new Int32Array(coords.length);
  let size=0,signature='';
  function put(i,n){heap[i]=n;slot[n]=i;}
  function offer(n,w){
    let i=slot[n]<0?size++:slot[n];
    cost[n]=w;
    while(i){
      const p=(i-1)>>1;
      if(cost[heap[p]]<=w)break;
      put(i,heap[p]);i=p;
    }
    put(i,n);
  }
  function pop(){
    const top=heap[0],last=heap[--size];
    slot[top]=-1;
    if(size){
      let i=0;
      while(i*2+1<size){
        let c=i*2+1;
        if(c+1<size&&cost[heap[c+1]]<cost[heap[c]])c++;
        if(cost[heap[c]]>=cost[last])break;
        put(i,heap[c]);i=c;
      }
      put(i,last);
    }
    return top;
  }
  function search(source,to,ends,at){
    const key=JSON.stringify([source,to,...ends.keys()]);
    if(signature!==key){
      signature=key;size=0;transitions.clear();
      cost.fill(Infinity);slot.fill(-1);settled.fill(0);next.fill(-1);
      for(const n of ends.keys())offer(n,0);
    }
    while(size&&!settled[at]){
      const a=pop();settled[a]=1;
      for(let i=offset[a];i<offset[a+1];i++){
        const b=adjacent[i],w=cost[a]+weights[i];
        if(w>=cost[b])continue;
        if(port[i]){
          const k=ports[Math.abs(port[i])-1][2];
          // We are relaxing b -> a, the reverse of the stored arc.
          const area=doors[k].scene;
          if(area!=='water-pavilion'&&area!==(port[i]>0?source:to))continue;
          transitions.set(b,k);
        }else transitions.delete(b);
        next[b]=a;offer(b,w);
      }
    }
    return settled[at];
  }
  function plan(s,id){
    let t=typeof id==='object'?id:id==='track'?data.startLine:data.targets[id]??data.moments?.[id];
    if(!t)return null;
    if(t.anchor)t=data.targets[t.anchor];
    if(t.retired)t=data.targets[doors[t.id].replacement];
    const building=t.kind==='PLACE'||t.kind==='GATE';
    const choices=building?(t.doors||[]).filter(k=>gate.has(k)):[];
    if(choices.some(k=>doors[k].scene===s.scene&&(t.kind==='PLACE'||k===s.last)))
      return {points:[],via:s.last,cost:0,inside:true,all:[]};
    const to=t.scene||'campus',from=tile(s.scene,s.x,s.y);
    if(from.best>100)return null;
    const ends=new Map(choices.map(k=>[gate.get(k),k]));
    let end=null;
    if(!ends.size){
      if(!Number.isFinite(t.x))return null;
      end=tile(to,t.x,t.y);
      if(end.best>400)return null;
      ends.set(end.at,'');
    }
    if(!search(s.scene,to,ends,from.at))return null;
    const all=[],transfers=[],points=[[s.x,s.y],from.point];
    for(let i=from.at;i>=0;i=next[i]){
      all.push(i);
      if(!transfers.length)points.push(coords[i]);
      if(transitions.has(i))transfers.push(transitions.get(i));
    }
    const goal=ends.get(all.at(-1)),via=transfers[0]||goal;
    if(end&&!via)points.push(end.point);
    const short=[];
    for(const p of points){
      if(short.length&&dist(short.at(-1),p)<.01)continue;
      while(short.length>1&&dist(short.at(-2),short.at(-1))+dist(short.at(-1),p)-dist(short.at(-2),p)<.00001)short.pop();
      short.push(p);
    }
    return {points:short,via,cost:cost[from.at],all,goal,transfers};
  }
  return {plan};
}
