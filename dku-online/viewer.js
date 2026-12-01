import * as THREE from 'three';
import { GLTFLoader } from './vendor/GLTFLoader.js';
import { OrbitControls } from './vendor/OrbitControls.js';
import { MeshoptDecoder } from './vendor/meshopt_decoder.module.js';
export async function createPreview(mount,canvas){
  const renderer=new THREE.WebGLRenderer({canvas,antialias:true,powerPreference:'low-power'});
  try{
    renderer.setPixelRatio(Math.min(devicePixelRatio,1.5));
    renderer.toneMapping=THREE.ACESFilmicToneMapping;renderer.toneMappingExposure=1.05;
    const scene=new THREE.Scene();
    scene.background=new THREE.Color('#d4ecfa');
    // A lightweight locally generated sky for metal reflections. No HDRI request.
    const w=192,h=96, sky=new Uint8Array(w*h*4);
    for(let y=0;y<h;y++)for(let x=0;x<w;x++){
      const zenith=1-y/(h-1), ground=zenith<.48;
      const rim=Math.max(0,1-Math.abs(zenith-.50)*2);
      const high=Math.max(0,Math.cos((x/w-.16)*Math.PI*2))**12*Math.max(0,1-Math.abs(zenith-.68)*7);
      const color=ground?[89+50*rim,102+44*rim,84+42*rim]:[119+91*rim,162+75*rim,221+25*rim];
      const i=(y*w+x)*4;
      sky[i]=Math.min(255,color[0]+110*high);sky[i+1]=Math.min(255,color[1]+75*high);sky[i+2]=Math.min(255,color[2]+55*high);sky[i+3]=255;
    }
    const skyTexture=new THREE.DataTexture(sky,w,h,THREE.RGBAFormat);
    skyTexture.colorSpace=THREE.SRGBColorSpace;skyTexture.mapping=THREE.EquirectangularReflectionMapping;
    skyTexture.needsUpdate=true;
    const pmrem=new THREE.PMREMGenerator(renderer), env=pmrem.fromEquirectangular(skyTexture);
    pmrem.dispose();skyTexture.dispose();
    scene.environment=env.texture;scene.environmentIntensity=.54;
    scene.add(new THREE.HemisphereLight('#fff2dc','#7f826e',2.1));
    const sun=new THREE.DirectionalLight('#ffe0ac',2.3);sun.position.set(-190,260,90);scene.add(sun);
    const camera=new THREE.PerspectiveCamera(42,1,.3,4000);
    const orbit=new OrbitControls(camera,canvas);
    const gltf=await new GLTFLoader().setMeshoptDecoder(MeshoptDecoder).loadAsync(new URL('./assets/dku-campus.glb',import.meta.url).href);
    scene.add(gltf.scene);
    const lawnBatches=[];
    gltf.scene.traverse(o=>{if(o.isInstancedMesh && /Homeward.*Grass/.test(o.name))lawnBatches.push(o);});
    const lawnCenters=[new THREE.Vector3(78,0,7),new THREE.Vector3(166,0,134)];
    const box=new THREE.Box3().setFromObject(gltf.scene);const size=box.getSize(new THREE.Vector3());
    const center=box.getCenter(new THREE.Vector3());center.y=0;
    const span=Math.max(size.x,size.z);
    camera.position.copy(center).add(new THREE.Vector3(span*.41,span*.45,span*.54));
    orbit.target.copy(center);orbit.enableDamping=false;orbit.minDistance=16;orbit.maxDistance=span*2;orbit.maxPolarAngle=Math.PI*.495;
    orbit.update();orbit.saveState();
    function render(){
      if(canvas.hidden)return;
      // In aerial view use the continuous green ground; grass blades are subpixel.
      const nearLawn=lawnCenters.some(point=>camera.position.distanceToSquared(point)<200*200);
      for(const lawn of lawnBatches)lawn.visible=nearLawn;
      renderer.render(scene,camera);
    }
    function refresh(){
      const w=mount.clientWidth,h=mount.clientHeight;
      renderer.setSize(w,h,false);camera.aspect=w/Math.max(1,h);camera.updateProjectionMatrix();render();
    }
    orbit.addEventListener('change',render);
    orbit.listenToKeyEvents(canvas);
    new ResizeObserver(refresh).observe(mount);
    return {refresh,reset:()=>{orbit.reset();render();}};
  }catch(e){renderer.dispose();throw e;}
}
