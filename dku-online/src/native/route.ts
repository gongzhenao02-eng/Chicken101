const dist=(a,b)=>Math.hypot(a[0]-b[0],a[1]-b[1]);
export function router(data){
  const {tiles,coords,arcs,ports}=data.nav;
  const adj=coords.map(()=>[]),doors=Object.fromEntries(data.doors.map(d=>[d.id,d])),gate=new Map();
  for(const [a,b] of arcs){
    const w=dist(coords[a],coords[b]);
    adj[a].push([b,w]);adj[b].push([a,w]);
  }
  for(const [a,b,id] of ports){
    gate.set(id,a);adj[a].push([b,12,id,true]);adj[b].push([a,12,id,false]);
  }
  function tile(scene,x,y){
    const [a,b]=data.scenes[scene].slice;
    let best=Infinity,at=-1,point;
    for(let i=a;i<b;i++){
      const [l,t,r,h]=tiles[i];
      const u=Math.min(r,Math.max(l,x)),v=Math.min(h,Math.max(t,y));
      const cost=(x-u)**2+(y-v)**2;
      if(cost<best){best=cost;at=i;point=[u,v];if(!cost)break;}
    }
    return {at,point,best};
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
    const prev=new Int32Array(coords.length).fill(-1),cost=new Float64Array(coords.length).fill(Infinity);
    const steps=new Map(),heap=[];
    function push(n,w){
      let i=heap.length;
      while(i){const p=(i-1)>>1;if(heap[p][0]<=w)break;heap[i]=heap[p];i=p;}
      heap[i]=[w,n];
    }
    function pop(){
      const a=heap[0],last=heap.pop();
      if(heap.length){
        let i=0;
        while(i*2+1<heap.length){
          let c=i*2+1;if(c+1<heap.length&&heap[c+1][0]<heap[c][0])c++;
          if(last[0]<=heap[c][0])break;
          heap[i]=heap[c];i=c;
        }
        heap[i]=last;
      }
      return a;
    }
    cost[from.at]=0;push(from.at,0);
    let goal=-1;
    while(heap.length){
      const [w,a]=pop();
      if(w!==cost[a])continue;
      if(ends.has(a)){goal=a;break;}
      for(const [b,v,k,inside] of adj[a]){
        if(k){
          const area=doors[k].scene;
          if(area!=='water-pavilion'&&area!==(inside?to:s.scene))continue;
        }
        if(w+v>=cost[b])continue;
        prev[b]=a;cost[b]=w+v;push(b,w+v);
        if(k)steps.set(b,k);else steps.delete(b);
      }
    }
    if(goal<0)return null;
    const all=[];
    for(let i=goal;i>=0;i=prev[i])all.push(i);
    all.reverse();
    let via=ends.get(goal),points=[[s.x,s.y],from.point];
    for(const i of all){
      if(steps.has(i)){via=steps.get(i);break;}
      points.push(coords[i]);
    }
    if(end&&!via)points.push(end.point);
    const short=[];
    for(const p of points){
      if(short.length&&dist(short.at(-1),p)<.01)continue;
      while(short.length>1&&dist(short.at(-2),short.at(-1))+dist(short.at(-1),p)-dist(short.at(-2),p)<.00001)short.pop();
      short.push(p);
    }
    return {points:short,via,cost:cost[goal],all,goal:ends.get(goal),transfers:all.filter(i=>steps.has(i)).map(i=>steps.get(i))};
  }
  return {plan};
}
