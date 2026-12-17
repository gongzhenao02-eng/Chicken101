import * as T from 'three';

// Built from the same source as the Godot material. Both clients use campus
// metres, unencoded data fields and display-referred sRGB finish colours.
const shared=`// DKU_SHARED_SURFACE`;
const palette={
  neutral:[1,1,1,0], noon:[1.04,1.026,1,0], mist:[.82,.919,.965,0],
  gold:[1.065,.822,.626,0], night:[.394,.519,.732,1]
};
const vertexShader=`
  uniform vec4 campus_eye26;
  uniform vec4 profile26;
  attribute vec2 detailUv26;
  varying vec2 base26,detail26;
  varying vec3 coord26,face26,sight26;
  varying float depthJade;
  void main(){
    base26=uv;
    detail26=detailUv26;
    #ifdef USE_INSTANCING
      detail26=(profile26.x==20.?position.xy:position.xz)*2.;
    #endif
    vec4 p=vec4(position,1.);
    vec3 n=normal;
    #ifdef USE_INSTANCING
      p=instanceMatrix*p;
      n=mat3(instanceMatrix)*n;
    #endif
    coord26=(modelMatrix*p).xyz;
    vec3 wn=mat3(modelMatrix)*n;
    face26=dot(wn,wn)>1e-15?normalize(wn):vec3(0.,1.,0.);
    vec3 rel=coord26-campus_eye26.xyz;
    sight26=vec3((viewMatrix*vec4(rel,0.)).xy,dot(rel.xz,vec2(-viewMatrix[2][0],viewMatrix[0][0]))+.35);
    vec4 viewPos=viewMatrix*vec4(coord26,1.);
    depthJade=projectionMatrix[3][3]<.5?-viewPos.z:0.;
    gl_Position=projectionMatrix*viewPos;
  }
`;
const fragmentShader=`
  uniform vec4 touch33;
  uniform vec4 sun28,cloud28,era28,walk28,eye28,cap28,rim28;
  uniform sampler2D terrain28,vapour28,paving35;
  uniform sampler2D weave26,sun26,painted26,aggregate26;
  uniform vec4 profile26,campus_eye26,campus_light26;
  uniform vec3 pigment26;
  varying vec2 base26,detail26;
  varying vec3 coord26,face26,sight26;
  varying float depthJade;
  ${shared}
  void main(){
    vec3 dye=pigment26;
    vec2 uv0=profile26.z>.5?detail26:base26;
    if(profile26.y>.5){
      vec3 paint=texture(painted26,uv0).rgb;
      dye*=sqrt(max(paint,vec3(0.)));
    }
    vec2 detailUV=(profile26.x==1.0 && profile26.w>.5)||(profile26.x==15.0||profile26.x==18.0||profile26.x==20.0)?detail26:uv0;
    vec3 sight=coord26.y<campus_eye26.y-.774?vec3(0.,0.,-1.):sight26;
    gl_FragColor=vec4(finish26(dye,coord26,normalize(face26),sight,profile26,campus_light26,campus_eye26.w,detailUV),1.);
  }
`;

export async function surfaces(world,asset,data,renderer,outdoor,eye={value:new T.Vector4()}){
  const loader=new T.TextureLoader();
  const [weave,sun,terrain,vapour,paving]=await Promise.all(['weave','sunprint','estuary','vapour','paving35'].map(name=>loader.loadAsync('pack/'+name+'.png')));
  const anisotropy=Math.min(8,renderer.capabilities.getMaxAnisotropy());
  for(const map of [weave,sun,terrain,vapour,paving]){
    map.flipY=false;
    map.minFilter=T.LinearMipmapLinearFilter;
  }
  vapour.wrapS=vapour.wrapT=T.RepeatWrapping;
  weave.wrapS=weave.wrapT=T.RepeatWrapping;weave.anisotropy=anisotropy;
  const light={value:new T.Vector4(1,1,1,0)};
  const materials=new Map(),textures=new Set([weave,sun,terrain,vapour,paving]);
  function material(row,paint=null,normal=null){
    const mat=new T.ShaderMaterial({name:row[0],side:T.DoubleSide,toneMapped:false,vertexShader,fragmentShader,
      uniforms:{
        ...outdoor,terrain28:{value:terrain},paving35:{value:paving},vapour28:{value:vapour},
        weave26:{value:weave},sun26:{value:sun},painted26:{value:paint},aggregate26:{value:normal},
        campus_eye26:eye,campus_light26:light,
        profile26:{value:new T.Vector4().fromArray(row,1)},pigment26:{value:new T.Vector3().fromArray(row,5)}
      }
    });
    mat.defaultAttributeValues.detailUv26=[0,0];
    return mat;
  }
  function replace(src){
    if(materials.has(src))return materials.get(src);
    const row=data.finishes[asset.parser.associations.get(src)?.materials]||data.finishes.find(r=>r[0]===src.name);
    if(!row)throw Error('Unknown campus material '+src.name);
    if(row[1]<0){
      if(!/water$|pool surface$/i.test(row[0]))return src;
      const next=material([row[0],21,...row.slice(2)]);
      materials.set(src,next);
      return next;
    }
    for(const tex of [src.map,src.normalMap])if(tex){
      textures.add(tex);
      tex.anisotropy=anisotropy;
    }
    const next=material(row,src.map,src.normalMap);
    materials.set(src,next);
    return next;
  }
  asset.scene.traverse(node=>{
    if(!node.isMesh)return;
    const uv=node.geometry.getAttribute('uv1');
    if(uv)node.geometry.setAttribute('detailUv26',uv);
    node.material=Array.isArray(node.material)?node.material.map(replace):replace(node.material);
  });
  function furnishing(color,interior){
    const kind=({ebdabc:12,bdc3ae:13,ad684b:6,ffcb7b:8,"638c89":15,c5c1af:16,"526e6a":17,d4cebc:18,"966648":19,"879f92":2,"264947":20})[color]??(interior?14:0);
    return material([color,kind,0,0,0,...color.match(/../g).map(x=>parseInt(x,16)/255)]);
  }
  const locator=new T.Mesh(new T.PlaneGeometry(),new T.ShaderMaterial({
    transparent:true,depthTest:false,depthWrite:false,toneMapped:false,
    vertexShader:`varying vec2 here;void main(){here=position.xy;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}`,
    fragmentShader:`varying vec2 here;void main(){
      vec2 p=vec2(abs(here.x),here.y);
      vec2 v=vec2(.281,.174);
      vec2 w=p+vec2(.0,.125);
      float d=length(w-v*clamp(dot(w,v)/dot(v,v),.0,1.));
      vec3 color=mix(vec3(1.,.847,.438),vec3(.029,.159,.196),smoothstep(.047,.083,d));
      gl_FragColor=vec4(color,1.-smoothstep(.108,.145,d));
    }`
  }));
  locator.renderOrder=998;
  world.add(locator);
  const anchor=new T.Vector3();
  function update(x,y,z,cam,h,mode,studio,closeup,half){
    const lens=2*half,units=lens/h;
    eye.value.set(x,y+.94,z,studio?0:Math.min(7.5,Math.max(1.42,1.22+lens*.113)));
    light.value.fromArray(palette[mode]||palette.neutral);
    locator.visible=!closeup&&units>1/32;
    if(locator.visible){
      locator.quaternion.copy(cam.quaternion);
      locator.position.set(0,14*units,0).applyQuaternion(cam.quaternion).add(anchor.set(x,y+1.96,z));
      locator.scale.setScalar(32*units);
    }
  }
  function dispose(){
    for(const tex of textures)tex.dispose();
    for(const src of materials.keys())src.dispose();
  }
  return {update,furnishing,dispose,weave,vapour,basin:()=>material(['Fountain basin',21,0,0,0,.2,.3,.4])};
}
