import * as T from 'three';
import {GLTFLoader} from '../vendor/GLTFLoader.js';

// Curved paper shadows without a texture read or a second lighting pass.
export function contact(density:number){
  return new T.ShaderMaterial({
    uniforms:{opacity:{value:density}},transparent:true,depthWrite:false,side:T.FrontSide,
    vertexShader:`varying vec2 local;
    void main(){
      local=uv*2.-1.;
      vec4 p=vec4(position,1.);
      #ifdef USE_INSTANCING
      p=instanceMatrix*p;
      #endif
      gl_Position=projectionMatrix*modelViewMatrix*p;
    }`,
    fragmentShader:`varying vec2 local;
    uniform float opacity;
    void main(){
      float a=1.-smoothstep(.08,1.,dot(local,local));
      gl_FragColor=vec4(.103,.166,.217,a*opacity);
    }`
  });
}

// Static architecture keeps authored maps and materials. Cache exact world
// bounds once instead of submitting long thin off-screen wings and foliage.
export function architecture(model){
  const blocks=[];
  model.updateMatrixWorld(true);
  model.traverse(o=>{
    if(!o.isMesh)return;
    if(/^canopy/i.test(o.material.name)){o.visible=false;return;}
    if(o.isInstancedMesh)return;
    const geom=o.geometry;
    if(!geom.boundingBox)geom.computeBoundingBox();
    const box=geom.boundingBox.clone().applyMatrix4(o.matrixWorld);
    const center=box.getCenter(new T.Vector3()),half=box.getSize(new T.Vector3()).multiplyScalar(.5);
    blocks.push([o,center.x,center.y,center.z,half.x,half.y,half.z,box]);
  });
  return (x,y,z,rx,ry,s,c,sin,cos,frustum=null)=>{
    if(frustum){
      for(const block of blocks)block[0].visible=frustum.intersectsBox(block[7]);
      return;
    }
    // Project each world box onto the camera's right and up axes.
    const u=Math.abs(sin),v=Math.abs(cos);
    for(const [o,a,h,b,w,t,d] of blocks){
      const dx=a-x,dz=b-z;
      o.visible=Math.abs(dx*cos-dz*sin)<=rx+w*v+d*u+.3&&
        Math.abs((h-y)*c-(dx*sin+dz*cos)*s)<=ry+t*c+(w*u+d*v)*s+.3;
    }
  };
}

export async function court(world,data){
  const response=await fetch('pack/iris.bin');
  if(!response.ok)throw Error('iris.bin');
  const lib=(await new GLTFLoader().parseAsync(await response.arrayBuffer(),'')).scene;
  const dyes=new T.MeshBasicMaterial({vertexColors:true,toneMapped:false});
  const shades=contact(.275),plane=new T.PlaneGeometry(2,2);
  const batches={},m=new T.Matrix4(),sm=new T.Matrix4();
  const volumes={},counts={};
  const widths={pennant:1.64,lantern:.55,shelf:1.58,planter:.53};
  for(const room of Object.values(data.iris))
    for(const [key,list] of Object.entries(room))counts[key]=Math.max(counts[key]||0,list.length);
  const maxCount=Object.values(counts).reduce((a,b)=>a+b,0);
  function group(key,geom,n,mat){
    const g=new T.InstancedMesh(geom,mat,n);
    g.frustumCulled=false;g.count=0;g.visible=false;
    g.instanceMatrix.setUsage(T.DynamicDrawUsage);
    batches[key]=g;world.add(g);
  }
  for(const o of lib.children){
    const key=o.name;
    group(key,o.geometry,counts[key.replace('distant','canopy').replace(/^far/,'')]||1,dyes);
    o.geometry.computeBoundingSphere();
    volumes[key]=o.geometry.boundingSphere;
    o.material.dispose();
  }
  group('shade',plane,maxCount,shades);
  const halo=new T.ShaderMaterial({
    transparent:true,depthWrite:false,blending:T.AdditiveBlending,
    vertexShader:shades.vertexShader,
    fragmentShader:`varying vec2 local;
      void main(){
        float a=max(0.,1.-dot(local,local));
        gl_FragColor=vec4(1.,.65,.26,.37*a*a*a);
      }`
  });
  group('glow',plane,counts.lantern,halo);
  const petal=new T.InstancedMesh(new T.SphereGeometry(1,5,3),new T.MeshBasicMaterial({toneMapped:false}),64);
  petal.frustumCulled=false;world.add(petal);
  const palette=['#fff3b4','#ffe6d3','#ffabc0','#fffce9'];
  for(let i=0;i<64;i++)petal.setColorAt(i,new T.Color(palette[i%4]));
  let last='',time=0;
  function draw(s,j,aim,rx,ry,angle,dt,weather,yaw,player,reach=0){
    const sin=Math.sin(yaw),cos=Math.cos(yaw);
    const {x,y,z}=aim,sa=Math.sin(angle),ca=Math.cos(angle),eco=weather.scale<.8;
    const tint={neutral:0xffffff,mist:0xddeefa,gold:0xffd29b,night:0x8096d0,noon:0xfffaed};
    dyes.color.setHex(tint[weather.mode]);
    petal.visible=weather.wind&&s.scene==='campus'&&ry<35&&!s.closeup;
    if(petal.visible){
      time+=Math.min(dt,.08);
      for(let i=0;i<64;i++){
        const u=time+i*17.32,sz=.027+.026*(i%6)/5;
        m.makeRotationFromEuler(euler.set(u*.93,Math.sin(u),u*.83)).scale(scale.set(sz*1.56,sz*.469,sz*.84));
        m.setPosition(x+(i*3.79%19-9.5)+Math.sin(u*.62)*1.5,7-(.68*time+5.41*i)%7,z+(i*6.633%20-10)+Math.cos(.6*u));
        petal.setMatrixAt(i,m);
      }
      petal.instanceMatrix.needsUpdate=true;
    }
    // A generous guard band lets a camera drift within a cell at no upload cost.
    const key=[s.scene,Math.round(x*2),Math.round(z*2),Math.round(y*2),rx,ry,angle,yaw,Math.round(player.x*2),Math.round(player.z*2),reach,eco,weather.mode].join('/');
    if(last===key)return;
    last=key;
    glow.set(-angle,yaw,0,'YXZ');
    for(const b of Object.values(batches))b.count=0;
    for(const [kind,points] of Object.entries(data.iris[s.scene]||{})){
      const bound=volumes[kind],tree=kind.startsWith('canopy');
      const alternate=batches[tree?kind.replace('canopy','distant'):'far'+kind];
      for(const [a,h,b,k,rot] of points){
        const r=bound.radius*k+1;
        const dx=a-x,dz=b-z;
        const depth=dx*sin+dz*cos,dy=h+bound.center.y*k-y;
        const ahead=reach-dy*sa-depth*ca;
        if(reach&&(ahead< -r||ahead>210+r))continue;
        const spread=reach?Math.max(0,(ahead+r)/reach):1;
        if(Math.abs(dx*cos-dz*sin)>rx*spread+r||Math.abs(dy*ca-depth*sa)>ry*spread+r)continue;
        // Keep foliage between the lens and the player out of the sight line.
        const side=Math.abs((a-player.x)*cos-(b-player.z)*sin);
        const forward=(a-player.x)*sin+(b-player.z)*cos;
        if(tree&&side<2.12*k+.48&&forward>0&&sa*forward<ca*(5.75*k-player.y)+1.9*k)continue;
        // Reserve the player's projected head and shoulders even in the
        // portrait lens. A catenary can cross the face several metres away.
        if(forward>-.38&&side<(widths[kind]||0)*k+.85&&widths[kind]&&
          forward*sa<(bound.center.y+bound.radius)*k*ca+.5)continue;
        if(kind==='cord'&&forward>0&&(4.08*k-2.93)*ca<forward*sa)continue;
        const distance2=(a-x)**2+(b-z)**2;
        const far=tree?(ry>(eco?17:29)||distance2>(eco?242:470)):
                    (ry>(eco?15:21)||distance2>(eco?184:286));
        const batch=far&&alternate?alternate:batches[kind];
        m.makeRotationY(rot).scale(scale.setScalar(k)).setPosition(a,h,b);
        batch.setMatrixAt(batch.count++,m);
        if(kind==='lantern'&&(weather.mode==='gold'||weather.mode==='night')){
          sm.makeRotationFromEuler(glow).scale(scale.setScalar(1.47*k)).setPosition(a,h+3.02*k,b+.32*k);
          batches.glow.setMatrixAt(batches.glow.count++,sm);
        }
        if(!['seal','cord'].includes(kind)){
          const width=(tree?2.61:kind.startsWith('bed')?1.62:1.06)*k;
          sm.makeRotationX(-Math.PI/2).scale(scale.set(width,width*.84,1)).setPosition(a+.19*width,h+.031,b+.11*width);
          batches.shade.setMatrixAt(batches.shade.count++,sm);
        }
      }
    }
    for(const b of Object.values(batches)){
      b.visible=!!b.count;
      if(!b.count)continue;
      b.instanceMatrix.clearUpdateRanges();b.instanceMatrix.addUpdateRange(0,16*b.count);b.instanceMatrix.needsUpdate=true;
    }
  }
  const euler=new T.Euler(),glow=new T.Euler(),scale=new T.Vector3();
  return draw;
}
