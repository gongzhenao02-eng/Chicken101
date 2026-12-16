// A narrow pair of sliding threshold inlays signals contact without covering the facade.
import * as T from 'three';
export function thresholds(world,s,cast){
  const geo=new T.BoxGeometry(1,.045,.135),mat=new T.MeshStandardMaterial({color:0xe4bc74,roughness:.74});
  const strip=new T.InstancedMesh(geo,mat,2*s.data.doors.length);
  strip.frustumCulled=false;
  const m=new T.Matrix4(),levels=new Map();
  world.add(strip);
  return (dt)=>{
    strip.visible=!s.sight;
    let i=0;
    for(const id of s.data.scenes[s.scene].doors){
      const d=s.doors[id],out=s.scene==='campus',p=out?d.trigger:d.inside;
      const [x,z]=s.world(p.x,p.y),r=Math.hypot(s.x-p.x,s.y-p.y);
      const level=levels.get(id)||0,opening=Math.max(0,Math.min(1,(10-r)/6));
      const v=level+(opening-level)*(1-Math.exp(-dt*14));
      levels.set(id,v);
      const y=(out?cast.ground(x,z):0)+.064,u=d.width/s.data.meterScale/2;
      for(const sign of [-1,1]){
        const t=sign*u*(.5+v*.94);
        m.makeRotationY(Math.atan2(d.dx,d.dy)).scale(new T.Vector3(u*.95,1,1))
          .setPosition(x+t*d.dy,y,z-t*d.dx);
        strip.setMatrixAt(i++,m);
      }
    }
    strip.count=i;strip.instanceMatrix.needsUpdate=true;
  };
}
