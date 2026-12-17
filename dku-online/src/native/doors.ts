// Thresholds are static except while the player approaches or leaves one.
// Cache the closed pose once per scene. Only upload the changed pairs of panels.
import * as T from 'three';
export function thresholds(world,s,cast){
  const geo=new T.BoxGeometry(1,.045,.135),mat=new T.MeshStandardMaterial({color:0xe4bc74,roughness:.74});
  const strip=new T.InstancedMesh(geo,mat,2*s.data.doors.length);
  strip.frustumCulled=false;
  strip.instanceMatrix.setUsage(T.DynamicDrawUsage);
  const m=new T.Matrix4(),levels=new Map(),scale=new T.Vector3();
  let scene='',panels=[];
  world.add(strip);
  return (dt)=>{
    strip.visible=!s.sight;
    if(!strip.visible)return;
    const rebuild=scene!==s.scene;
    if(rebuild){
      scene=s.scene;
      panels=s.data.scenes[scene].doors.map(id=>{
        const d=s.doors[id],out=scene==='campus',p=out?d.trigger:d.inside;
        const [x,z]=s.world(p.x,p.y),y=(out?cast.ground(x,z):0)+.064,u=d.width/s.data.meterScale/2;
        const base=new T.Matrix4().makeRotationY(Math.atan2(d.dx,d.dy)).scale(scale.set(u*.95,1,1));
        return {id,d,p,x,y,z,u,base};
      });
      strip.count=panels.length*2;
    }
    let first=panels.length,last=-1;
    const mix=1-Math.exp(-dt*14);
    for(let i=0;i<panels.length;i++){
      const {id,d,p,x,y,z,u,base}=panels[i];
      const dist2=(s.x-p.x)**2+(s.y-p.y)**2,level=levels.get(id)||0;
      if(!rebuild&&!level&&dist2>=100)continue;
      const target=dist2>=100?0:Math.min(1,(10-Math.sqrt(dist2))/6);
      const v=Math.abs(target-level)<.0001?target:level+(target-level)*mix;
      if(!rebuild&&v===level)continue;
      levels.set(id,v);
      const t=u*(.5+v*.94);
      m.copy(base);
      strip.setMatrixAt(i*2,m.setPosition(x-t*d.dy,y,z+t*d.dx));
      strip.setMatrixAt(i*2+1,m.setPosition(x+t*d.dy,y,z-t*d.dx));
      first=Math.min(first,i);last=i;
    }
    if(last>=first){
      strip.instanceMatrix.addUpdateRange(32*first,32*(last-first+1));
      strip.instanceMatrix.needsUpdate=true;
    }
  };
}
