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
export function architecture(model,bands=[]){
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
    const name=(o.parent?.userData.name||o.userData.name||o.name).toLowerCase().replaceAll('_',' ');
    const limit=bands.find(([,words])=>words.some(word=>name.includes(word)))?.[0]||0;
    blocks.push([o,center.x,center.y,center.z,half.x,half.y,half.z,box,limit,half.length(),true]);
  });
  return (x,y,z,rx,ry,s,c,sin,cos,frustum=null,eye=null,factor=0)=>{
    if(frustum){
      for(const block of blocks){
        const mesh=block[0];
        if(!frustum.intersectsBox(block[7])){mesh.visible=false;continue;}
        if(factor&&block[8]){
          const limit=block[9]+factor*block[8]+(block[10]?5:-5);
          block[10]=(eye.x-block[1])**2+(eye.y-block[2])**2+(eye.z-block[3])**2<limit*limit;
          mesh.visible=block[10];
        }else mesh.visible=true;
      }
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

export async function court(world,data,botanicalGrain,outdoor,focus35={value:new T.Vector4()}){
  const response=await fetch('pack/iris.bin');
  if(!response.ok)throw Error('iris.bin');
  const lib=(await new GLTFLoader().parseAsync(await response.arrayBuffer(),'')).scene;
  const season={value:new T.Color(0xffffff)},breeze={value:new T.Vector2()};
  const branchField=typeof document==="undefined"?new T.Texture():await new T.TextureLoader().loadAsync('pack/branches.png');
  branchField.flipY=false;
  const stoneTone={value:new T.Color(0xffffff)};
  function lacquer(leaves,lantern=false,species=0,masonry=false){
    return new T.ShaderMaterial({
      vertexColors:true,toneMapped:false,
      uniforms:{...outdoor,branchField:{value:branchField},species:{value:species},season:masonry?stoneTone:season,campus_eye26:focus35,botanicalGrain,botanical:{value:leaves?1:0},bulb:{value:lantern?1:0},breeze:leaves?breeze:{value:new T.Vector2()}},
      defines:masonry?{FIELD35:1}:{},
      vertexShader:`uniform vec3 season;
        #ifdef FIELD35
          varying vec4 sight35;
          uniform vec4 campus_eye26;
        #endif
        uniform vec4 era28,cloud28,cap28,rim28,sun28;
        varying vec2 branchUV;
        uniform float species;
        uniform vec2 breeze;
        uniform float bulb;
        uniform float botanical;
        varying vec3 fibres;
        varying vec3 albedo;
        // DKU_SHARED_GROVE
        void main(){
          branchUV=uv;
          vec3 origin28=instanceMatrix[3].xyz;
          vec3 local=species>.5?fauna28(position,origin28,species):position;
          fibres=vec3(vec2(local.x+.437*local.z,local.y-.347*local.z),botanical);
          if(color.r>color.g)fibres.xy=vec2(fibres.y*.074,fibres.x*.53);
          else fibres.xy*=.093;
          vec4 pos=modelMatrix*instanceMatrix*vec4(local,1.);
          if(breeze.y>.5){
            float t=breeze.x*1.42+dot(pos.xz,vec2(.63,.31));
            local.x+=min(4.,max(0.,local.y-.12))*breeze.y*(.012*sin(t)+.005*sin(t*2.4+local.y));
            pos=modelMatrix*instanceMatrix*vec4(local,1.);
          }
          #ifdef FIELD35
            vec3 delta35=pos.xyz-campus_eye26.xyz;
            sight35=vec4((viewMatrix*vec4(delta35,0.)).xy,dot(delta35.xz,vec2(-viewMatrix[2][0],viewMatrix[0][0]))+.35,delta35.y);
          #endif
          vec4 eye=viewMatrix*pos;
          float mist=projectionMatrix[3][3]<.5?.47*smoothstep(28.,178.,-eye.z):0.;
          albedo=foliage28(mix(color.rgb,vec3(.644,.778,.801),mist),local,origin28,botanical,projectionMatrix[3][3]<.5?-eye.z:0.)*season;
          float lit=bulb*smoothstep(.17,.42,color.g)*smoothstep(2.66,2.71,position.y);
          lit*=1.-smoothstep(.35,.93,season.g);
          albedo=mix(albedo,vec3(1.,.709,.331),lit*(1.-mist));
          gl_Position=projectionMatrix*eye;
        }`,
      fragmentShader:`varying vec3 albedo;
        #ifdef FIELD35
          varying vec4 sight35;
          uniform vec4 campus_eye26;
        #endif
        varying vec3 fibres;
        uniform sampler2D botanicalGrain,branchField;
        varying vec2 branchUV;
        void main(){
          #ifdef FIELD35
            if(campus_eye26.w>0. && sight35.w>=-.774 && sight35.z>-.035){
              vec2 lens=sight35.xy*vec2(1.,.875);
              if(dot(lens,lens)<campus_eye26.w*campus_eye26.w)discard;
            }
          #endif
          vec3 dye=albedo;
          if(branchUV.x>.004){
            vec3 blade=texture2D(branchField,branchUV).rgb;
            if(blade.r<.38)discard;
            dye*=.53+1.02*blade.g+.25*blade.b;
          }
          if(fibres.z>.5){
            vec3 fleck=texture2D(botanicalGrain,fibres.xy).rgb-.5;
            dye*=1.+dot(fleck,vec3(.094,.32,.41));
          }
          gl_FragColor=vec4(dye,1.);
          #include <colorspace_fragment>
        }`
    });
  }
  const stone=lacquer(false,false,0,true),dyes=lacquer(false),leaves=lacquer(true),lights=lacquer(false,true);
  const pets={bird:lacquer(false,false,2),butterfly:lacquer(false,false,1),duck:lacquer(false,false,3)};
  const center28={value:new T.Vector4()};
  const curtain=new T.ShaderMaterial({transparent:true,depthWrite:false,side:T.DoubleSide,toneMapped:false,
    uniforms:{...outdoor,center28},
    vertexShader:`uniform vec4 era28,cloud28,eye28,center28;
      varying float opacity28;
      // DKU_SHARED_RAIN
      void main(){
        vec4 drop=shower28(position.xy,float(gl_InstanceID),vec3(viewMatrix[0].x,viewMatrix[1].x,viewMatrix[2].x));
        gl_Position=projectionMatrix*viewMatrix*vec4(drop.xyz,1.);
        opacity28=drop.w;
      }`,
    fragmentShader:`varying float opacity28;
      void main(){gl_FragColor=vec4(.774,.91,.981,opacity28);}`});
  curtain.forceSinglePass=true;
  const rain=new T.InstancedMesh(new T.PlaneGeometry(1,1),curtain,1430);
  rain.frustumCulled=false;rain.visible=false;world.add(rain);
  const shades=contact(.275),plane=new T.PlaneGeometry(2,2);
  const batches={},m=new T.Matrix4(),sm=new T.Matrix4();
  const volumes={},counts={};
  const widths={posters:1.05,vending:.67,parcel:1.32,rack:1.18,bicycle:.8,bicycleOchre:.8,pennant:1.64,lantern:.55,shelf:1.58,planter:.53};
  for(const room of Object.values(data.iris))
    for(const [key,list] of Object.entries(room))counts[key]=Math.max(counts[key]||0,list.length);
  const maxCount=Object.values(counts).reduce((a,b)=>a+b,0);
  counts.blossom=counts.canopy2;
  counts.bare=counts.canopy1+counts.canopy2+counts.canopy3;
  function group(key,geom,n,mat){
    const g=new T.InstancedMesh(geom,mat,n);
    g.frustumCulled=false;g.count=0;g.visible=false;
    g.instanceMatrix.setUsage(T.DynamicDrawUsage);
    g.userData.slots=[];
    batches[key]=g;world.add(g);
  }
  for(const o of lib.children){
    const key=o.name;
    group(key,o.geometry,counts[key.replace(/^(distant|horizon|ridge)(\d)/,'canopy$2').replace(/^(far|sky|ridge)/,'')]||1,
      /^(far)?field/.test(key)?stone:pets[key]||(/^(canopy|distant|horizon|ridge(?!bare)|grass|rushes|(?:far|sky)?(?:blossom|bed|shoreIris))/.test(key)?leaves:/lantern$|^cord$|^teaHall$/.test(key)?lights:dyes));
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
  const palettes=[['ffd5c9','f9ada6','efbec0','fff6e6'],['9db852','e1e99b','b3cf7d','f5edaa'],['f4c339','bf5e28','e49333','f7ca65'],['ffffff','d6ecff','fffafa','f2faff']];
  // Static tile bounds include the largest instance's culling margin.
  // Reject an entire tile before testing individual plants and the sightline.
  const patches=new Map();
  for(const [scene,room] of Object.entries(data.iris)){
    const sets=[];
    patches.set(scene,sets);
    for(const [kind,points] of Object.entries(room)){
      const tree=kind.startsWith('canopy'),bound=volumes[kind];
      const shore=kind.startsWith('waterRose')||kind==='shoreIris';
      const small=['grass','butterfly','petals','ginkgo'].includes(kind);
      const shade=!shore&&!kind.startsWith('field')&&!['teaHall','atriumTrim','seal','cord','grass','bird','butterfly','duck','rushes','petals','ginkgo'].includes(kind);
      const grid=new Map();
      for(const [a,h,b,k,rot] of points){
        const tile=Math.floor(a/44)+65536*Math.floor(b/44);
        let patch=grid.get(tile);
        if(!patch){
          patch={box:new T.Box3(),radius:0,items:[]};
          grid.set(tile,patch);
        }
        const y=h+bound.center.y*k,r=bound.radius*k+(kind==='bird'?16:1.8);
        patch.box.expandByPoint(new T.Vector3(a,y,b));
        patch.radius=Math.max(patch.radius,r);
        const pose=new T.Matrix4().makeRotationY(rot).scale(new T.Vector3(k,k,k)).setPosition(a,h,b);
        const w=(tree?2.61:kind.startsWith('bed')?1.62:1.06)*k;
        const shadow=shade?new T.Matrix4().makeRotationX(-Math.PI/2).scale(new T.Vector3(w,w*.84,1)).setPosition(a+.19*w,h+.031,b+.11*w):null;
        patch.items.push({a,h,b,k,y,r,pose,shadow});
      }
      const tiles=[...grid.values()];
      for(const patch of tiles){
        patch.center=patch.box.getCenter(new T.Vector3());
        patch.radius+=patch.box.getSize(new T.Vector3()).length()*.5+.002;
      }
      sets.push({kind,tiles,tree,shore,small,bound,alternate:batches[tree?kind.replace('canopy','distant'):'far'+kind],
        ridge:tree?batches[kind.replace('canopy','ridge')]:null,horizon:tree?batches[kind.replace('canopy','horizon')]:null});
    }
  }
  const all=Object.values(batches);
  function put(batch,pose){
    const i=batch.count++,cache=batch.userData;
    if(pose!==sm&&cache.slots[i]===pose)return;
    cache.slots[i]=pose;
    batch.setMatrixAt(i,pose);
    if(cache.first===-1)cache.first=i;
    cache.end=i+1;
  }
  let currentLeaves=-1;
  let last='',time=0;
  function draw(s,j,aim,rx,ry,angle,dt,weather,yaw,player,reach=0){
    const sin=Math.sin(yaw),cos=Math.cos(yaw);
    const {x,y,z}=aim,sa=Math.sin(angle),ca=Math.cos(angle),eco=weather.scale<.8;
    const tint={neutral:0xffffff,mist:0xddeefa,gold:0xffd29b,night:0x8096d0,noon:0xfffaed};
    season.value.setHex(tint[weather.mode]);
    stoneTone.value.setHex(weather.mode==='gold'?0xfff0dd:tint[weather.mode]);
    const {air}=weather,rainfall=air.sky[1];
    rain.visible=rainfall>.015&&air.wind>.1&&ry<24;
    if(rain.visible){
      center28.value.set(x,y,z,1);
      rain.count=Math.round(1430*rainfall);
    }
    if(currentLeaves!==air.season){
      currentLeaves=air.season;
      {
        for(let i=0;i<64;i++)petal.setColorAt(i,new T.Color('#'+palettes[currentLeaves][i%4]));
        petal.instanceColor.needsUpdate=true;
      }
    }
    petal.visible=!!weather.wind&&s.scene==='campus'&&ry<35&&!s.closeup&&!eco&&rainfall<.2;
    if(petal.visible){
      time+=Math.min(dt,.08);
      for(let i=0;i<64;i++){
        const u=time+i*17.32;
        const px=x+(i*3.79%19-9.5)+Math.sin(u*.62)*1.5,py=7-(.68*time+5.41*i)%7,pz=z+(i*6.633%20-10)+Math.cos(.6*u);
        const near=reach>0?T.MathUtils.smoothstep(Math.hypot(x+sin*ca*reach-px,y+sa*reach-py,z+cos*ca*reach-pz),1.25,3.82):1;
        const sz=(.017+.0215*(i%6)/5)*near;
        m.makeRotationFromEuler(euler.set(u*.93,Math.sin(u),u*.83)).scale(currentLeaves===3?scale.setScalar(sz*.75):scale.set(sz*1.56,sz*.469,sz*.84));
        m.setPosition(px,py,pz);
        petal.setMatrixAt(i,m);
      }
      petal.instanceMatrix.needsUpdate=true;
    }
    breeze.value.set(air.clock,ry<35?weather.wind:0);
    // A generous guard band lets a camera drift within a cell at no upload cost.
    const full=s.prefs?.quality==='high';
    const key=[full,!!s.sight,s.scene,Math.round(x*2),Math.round(z*2),Math.round(y*2),rx,ry,angle,yaw,Math.round(player.x*2),Math.round(player.z*2),reach,eco,weather.mode,currentLeaves,rainfall>.24].join('/');
    if(last===key)return;
    last=key;
    glow.set(-angle,yaw,0,'YXZ');
    for(const b of all){b.count=0;b.userData.first=-1;}
    for(const {kind,tiles,tree,shore,small,bound,alternate,horizon,ridge} of patches.get(s.scene)||[]){
      const braced=kind.startsWith('fieldBrace');
      if(small&&(eco||ry>21)||shore&&(currentLeaves===3||ry>44))continue;
      if(kind==='petals'&&currentLeaves!==0||kind==='ginkgo'&&currentLeaves!==2)continue;
      if(kind==='butterfly'&&(weather.mode==='night'||currentLeaves===3||rainfall>.24))continue;
      if(kind==='bird'&&(weather.mode==='night'||rainfall>.24))continue;
      for(const {center,radius,items} of tiles){
        const u=center.x-x,v=center.z-z,t=center.y-y,along=u*sin+v*cos;
        const depth=reach-t*sa-along*ca;
        if(reach&&(depth< -radius||depth>210+radius))continue;
        const span=reach?Math.max(0,(depth+radius)/reach):1;
        if(Math.abs(u*cos-v*sin)>rx*span+radius||Math.abs(t*ca-along*sa)>ry*span+radius)continue;
        if((small||shore)&&u*u+v*v>((shore?64:17)+radius)**2)continue;
        for(const {a,h,b,k,y:top,r,pose,shadow} of items){
          const dx=a-x,dz=b-z;
          const depth=dx*sin+dz*cos,dy=top-y;
          const ahead=reach-dy*sa-depth*ca;
          if(reach&&(ahead< -r||ahead>210+r))continue;
          const spread=reach?Math.max(0,(ahead+r)/reach):1;
          if(Math.abs(dx*cos-dz*sin)>rx*spread+r||Math.abs(dy*ca-depth*sa)>ry*spread+r)continue;
          // Keep foliage between the lens and the player out of the sight line.
          const side=Math.abs((a-player.x)*cos-(b-player.z)*sin);
          const forward=(a-player.x)*sin+(b-player.z)*cos;
          if((tree||braced)&&side<2.46*k+.48&&forward>0&&sa*forward<ca*(5.75*k-player.y)+1.9*k)continue;
          // Reserve the player's projected head and shoulders even in the
          // portrait lens. A catenary can cross the face several metres away.
          if(forward>-.38&&side<(widths[kind]||0)*k+.85&&widths[kind]&&
            forward*sa<(bound.center.y+bound.radius)*k*ca+.5)continue;
          if(kind==='cord'&&forward>0&&(4.08*k-2.93)*ca<forward*sa)continue;
          const distance2=(a-x)**2+(b-z)**2;
          const far=kind.startsWith('field')?(ry>(eco?29:52)||(reach?ahead:Math.sqrt(distance2))>(eco?28:full?69:48)):
            tree?(ry>(eco?17:29)||distance2>(eco?200:full?824:441)):
                      (ry>(eco?15:21)||distance2>(eco?184:286));
          if(small&&far)continue;
          if(shore&&distance2>4096)continue;
          const skyline=tree&&!full&&(ry>(eco?33:52)||(reach?ahead:Math.sqrt(distance2))>(eco?39:66));
          const shallow=shore&&!full&&(ry>14||(reach?ahead:Math.sqrt(distance2))>(eco?9:16));
          const remote=skyline&&!s.sight&&reach>0&&ahead>(eco?68:105);
          let batch=skyline?(remote?ridge:horizon):
            (shore?shallow:far)&&alternate?alternate:batches[kind];
          if(currentLeaves===0&&kind==='canopy2')batch=batches[remote?'ridgeblossom':skyline?'skyblossom':far?'farblossom':'blossom'];
          if(currentLeaves===3&&tree&&kind!=='canopy0')batch=batches[remote?'ridgebare':far?'farbare':'bare'];
          put(batch,pose);
          if(kind==='lantern'&&(weather.mode==='gold'||weather.mode==='night')){
            sm.makeRotationFromEuler(glow).scale(scale.setScalar(1.16*k)).setPosition(a+.275*k*sin,h+3.02*k,b+.275*k*cos);
            put(batches.glow,sm);
          }
          if(shadow)put(batches.shade,shadow);
        }
      }
    }
    for(const b of all){
      b.visible=!!b.count;
      const {first,end}=b.userData;
      if(first===-1)continue;
      b.instanceMatrix.clearUpdateRanges();
      b.instanceMatrix.addUpdateRange(16*first,16*(end-first));
      b.instanceMatrix.needsUpdate=true;
    }
  }
  const euler=new T.Euler(),glow=new T.Euler(),scale=new T.Vector3();
  draw.props=Object.fromEntries(['bicycle','parasol','saffron'].map(k=>[k,batches[k].geometry]));
  return draw;
}
