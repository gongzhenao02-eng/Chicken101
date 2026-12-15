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
  model.traverse(o=>{
    if(!o.isMesh)return;
    if(/^canopy/i.test(o.material.name)){o.visible=false;return;}
    if(o.isInstancedMesh)return;
    const geom=o.geometry;
    if(!geom.boundingBox)geom.computeBoundingBox();
    const box=geom.boundingBox.clone().applyMatrix4(o.matrixWorld);
    blocks.push([o,box.min.x,box.max.x,box.min.z,box.max.z,box.min.y,box.max.y]);
  });
  return (x,y,z,rx,ry,s,c)=>{
    const bottom=y*c-z*s-ry-.3,top=bottom+2*ry+.6;
    for(const [o,l,r,b,f,h,k] of blocks)
      o.visible=r>=x-rx&&l<=x+rx&&c*k-s*b>=bottom&&c*h-s*f<=top;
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
  function draw(s,j,aim,rx,ry,angle,dt,weather){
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
    const key=[s.scene,Math.round(x*2),Math.round(z*2),Math.round(y*2),rx,ry,angle,eco,weather.mode].join('/');
    if(last===key)return;
    last=key;
    for(const b of Object.values(batches))b.count=0;
    for(const [kind,points] of Object.entries(data.iris[s.scene]||{})){
      const bound=volumes[kind],tree=kind.startsWith('canopy');
      const alternate=batches[tree?kind.replace('canopy','distant'):'far'+kind];
      for(const [a,h,b,k,rot] of points){
        const r=bound.radius*k+1;
        if(Math.abs(a-x)>rx+r||Math.abs((h+bound.center.y*k-y)*ca-(b-z)*sa)>ry+r)continue;
        // Keep foliage between the lens and the player out of the sight line.
        if(tree&&Math.abs(a-x)<2.12*k+.48&&b>z&&sa*(b-z)<ca*(5.75*k-y)+1.9*k)continue;
        const forward=b-z;
        // Reserve the player's projected head and shoulders even in the
        // portrait lens. A catenary can cross the face several metres away.
        if(forward>-.38&&Math.abs(a-x)<(widths[kind]||0)*k+.85&&widths[kind]&&
          forward*sa<(bound.center.y+bound.radius)*k*ca+.5)continue;
        if(kind==='cord'&&forward>0&&(4.08*k-2.93)*ca<forward*sa)continue;
        const distance2=(a-x)**2+(b-z)**2;
        const far=tree?(ry>(eco?17:29)||distance2>(eco?242:470)):
                    (ry>(eco?15:21)||distance2>(eco?184:286));
        const batch=far&&alternate?alternate:batches[kind];
        m.makeRotationY(rot).scale(scale.setScalar(k)).setPosition(a,h,b);
        batch.setMatrixAt(batch.count++,m);
        if(kind==='lantern'&&(weather.mode==='gold'||weather.mode==='night')){
          sm.makeRotationX(-angle).scale(scale.setScalar(1.47*k)).setPosition(a,h+3.02*k,b+.32*k);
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
  const euler=new T.Euler(),scale=new T.Vector3();
  return draw;
}
