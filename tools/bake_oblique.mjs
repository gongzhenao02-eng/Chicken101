// Offline art step: node tools/bake_oblique.mjs (Node, Python 3 with Pillow).
// Rasterize the indexed meshes shipped with the project. Z is glTF's south
// axis and Y is height. A shear leaves every point at street level registered.
import fs from 'node:fs';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { resolve } from 'node:path';
const root = fileURLToPath(new URL('../', import.meta.url));
const file = path => resolve(root, path);
const decoderModule = fs.readFileSync(file('dku-online/vendor/meshopt_decoder.module.js'));
const { MeshoptDecoder } = await import('data:text/javascript;base64,' + decoderModule.toString('base64'));
await MeshoptDecoder.ready;
const glb = fs.readFileSync(file('dku-online/assets/dku-campus.glb'));
const jsonEnd = 20 + glb.readUInt32LE(12);
const model = JSON.parse(glb.subarray(20, jsonEnd));
const binary = glb.subarray(jsonEnd + 8);
const views = new Map();
function view(index) {
    if (views.has(index)) return views.get(index);
    const v = model.bufferViews[index], e = v.extensions?.EXT_meshopt_compression;
    let bytes;
    if (e) {
        bytes = Buffer.alloc(e.count * e.byteStride);
        MeshoptDecoder.decodeGltfBuffer(bytes, e.count, e.byteStride,
            binary.subarray(e.byteOffset, e.byteOffset + e.byteLength), e.mode, e.filter);
    } else bytes = binary.subarray(v.byteOffset, v.byteOffset + v.byteLength);
    views.set(index, bytes);
    return bytes;
}
function accessor(index) {
    const a = model.accessors[index], data = view(a.bufferView);
    const types = {5122:[2,'readInt16LE',32767],5123:[2,'readUInt16LE',65535],
        5121:[1,'readUInt8',255],5125:[4,'readUInt32LE',4294967295],5126:[4,'readFloatLE',1]};
    const [width,read,max] = types[a.componentType];
    const channels = {SCALAR:1,VEC2:2,VEC3:3}[a.type];
    const stride = model.bufferViews[a.bufferView].byteStride || channels * width;
    return (i,c=0) => data[read]((a.byteOffset || 0) + i*stride + c*width) / (a.normalized ? max : 1);
}
const hd = process.argv.includes('--hd');
const only = process.argv.find(arg => arg.startsWith('--group='))?.split('=')[1];
const baseDensity = 7;
const density = hd ? 42 : baseDensity; // sprite pixels per horizontal metre
const rise = .82; // projected northward metres per metre of model height
// Recover the real rooftop services from the packed aerial UVs. Limit their
// contrast to keep roof edges and front-facing glass readable at game zoom.
const atlasSize=hd ? 4096 : 1024;
const atlasImage=model.images[model.textures[model.materials.find(m=>m.name==='Aerial')
    .pbrMetallicRoughness.baseColorTexture.index].source];
const atlasRead=spawnSync('python3',['-c',
    "import sys,io; from PIL import Image; im=Image.open(io.BytesIO(sys.stdin.buffer.read())).convert('RGB'); print('Source aerial UV map:', im.size, file=sys.stderr); n=int(sys.argv[1]); sys.stdout.buffer.write(im.resize((n,n),Image.Resampling.LANCZOS).tobytes())",
    String(atlasSize)], {input:view(atlasImage.bufferView),maxBuffer:3*atlasSize*atlasSize+4096});
if(atlasRead.status!==0) throw Error(atlasRead.stderr.toString());
console.log(atlasRead.stderr.toString().trim());
const atlas=atlasRead.stdout;
const groups = new Map();
for (const node of model.nodes) {
    const group = node.extras?.['Campus group'] || '';
    let id = group.split(' ')[0];
    if (group === 'Water Pavilion') id = 'WP';
    else if (!/^\d\d[A-H]?$/.test(id)) continue;
    if (id.startsWith('07')) id = 'ABC'.includes(id[2]) ? '07ABC' : '07DEF';
    if (id.startsWith('15')) id = '15' + ['AB','CD','EF','GH'].find(pair => pair.includes(id[2]));
    if (!groups.has(id)) groups.set(id, []);
    groups.get(id).push(node);
}
function point(node, pos, i) {
    const [x,y,z] = node.scale.map((s,c) => s*pos(i,c));
    const [a,b,c,w] = node.rotation || [0,0,0,1];
    const u=2*(b*z-c*y), v=2*(c*x-a*z), t=2*(a*y-b*x);
    const east=x+w*u+b*t-c*v+node.translation[0];
    const h=y+w*v+c*u-a*t+node.translation[1];
    const south=z+w*t+a*v-b*u+node.translation[2];
    return [east-.28*rise*h,south-rise*h,h,east,south];
}
function pigment(material) {
    const name = material.name.toLowerCase();
    if (/glass|glaz|pane\b|spandrel|skylight/.test(name)) return [94,153,171];
    if (/mullion|gasket|joint|charcoal|recess|dark frame/.test(name)) return [62,83,91];
    if (/wood|timber|bronze/.test(name)) return [175,128,89];
    if (/scarlet|terracotta|red enamel/.test(name)) return [184,97,76];
    if (/light strip|luminaire|downlight/.test(name)) return [247,211,145];
    if (name === 'aerial') return [200,208,203];
    const rgb = material.pbrMetallicRoughness?.baseColorFactor || [.55,.57,.55];
    return rgb.slice(0,3).map(v => 36 + 209 * Math.pow(Math.max(0,v),.43));
}
function edge(a,b,x,y) { return (b[0]-a[0])*(y-a[1])-(b[1]-a[1])*(x-a[0]); }
function raster(tile,tri,material,name) {
    let [a,b,c]=tri;
    const ux=b[3]-a[3], uy=b[2]-a[2], uz=b[4]-a[4];
    const vx=c[3]-a[3], vy=c[2]-a[2], vz=c[4]-a[4];
    const nx=uy*vz-uz*vy, ny=uz*vx-ux*vz, nz=ux*vy-uy*vx;
    const norm=Math.hypot(nx,ny,nz) || 1;
    const light=.76+.24*Math.max(0,(-.40*nx+.82*ny+.41*nz)/norm);
    const color=material.map(v=>Math.round(v*light));
    const aerial=name==='Aerial' && ny/norm>.65 && a.length===7;
    const glass=/glaz|glass|spandrel|pane\b/i.test(name);
    const seam=/membrane/i.test(name) && ny/norm>.8;
    // WSW sun at 26 degrees (east, up, south), shared with CampusSunset.
    const sun=Math.max(0,(-.84*nx+.438*ny+.32*nz)/norm);
    const metal=/metal|steel|aluminium|aluminum|mullion/i.test(name);
    const warm = glass ? 5 : metal ? 24 : 34;
    let area=edge(a,b,c[0],c[1]);
    if (Math.abs(area)<1e-8) return;
    if (area<0) { [b,c]=[c,b]; area=-area; }
    const minX=Math.floor(Math.min(a[0],b[0],c[0])*density)-tile.x;
    const maxX=Math.ceil(Math.max(a[0],b[0],c[0])*density)-tile.x;
    const minY=Math.floor(Math.min(a[1],b[1],c[1])*density)-tile.y;
    const maxY=Math.ceil(Math.max(a[1],b[1],c[1])*density)-tile.y;
    for(let j=minY;j<=maxY;j++) for(let i=minX;i<=maxX;i++) {
        const x=(i+tile.x+.5)/density,y=(j+tile.y+.5)/density;
        const s=edge(b,c,x,y)/area,t=edge(c,a,x,y)/area,r=1-s-t;
        if(s<0 || t<0 || r<0) continue;
        const h=s*a[2]+t*b[2]+r*c[2], k=j*tile.w+i;
        if(h<tile.z[k]-.001) continue;
        tile.z[k]=h;
        const east=x+.28*rise*h, south=y+rise*h;
        const reflection=glass ? 10*Math.sin(east*.43+south*.13+h*.25)+h*.4 : 0;
        const lap=seam && Math.abs(east%4.2)<.08 ? -11 : 0;
        const uv= aerial ? 3*(atlasSize*(Math.floor((s*a[6]+t*b[6]+r*c[6])*atlasSize)&(atlasSize-1))
                        +(Math.floor((s*a[5]+t*b[5]+r*c[5])*atlasSize)&(atlasSize-1))) : 0;
        for(let ch=0;ch<3;ch++) {
            const aerialWeight=hd ? .27 : .48;
            const value=aerial ? color[ch]*(1-aerialWeight)+atlas[uv+ch]*aerialWeight
                : color[ch]+reflection+lap;
            tile.rgb[4*k+ch]=Math.min(255,Math.max(0,Math.round(value)));
            if(hd) {
                const shift=ch===0 ? warm*sun-7 : ch===1 ? .58*warm*sun-5 : -.17*warm*sun+3;
                tile.sunset[4*k+ch]=Math.min(255,Math.max(0,Math.round(value+shift)));
            }
        }
        tile.rgb[k*4+3]=255;
        if(hd) tile.sunset[k*4+3]=255;
    }
}
const output=file(hd?'data/campus-model/oblique-hd':'data/campus-model/oblique');
if(process.argv.includes('--street')) {
    const {bakeStreet}=await import('./bake_street.mjs');
    await bakeStreet(model,accessor,point,pigment,file('data/campus-model/street'));
    process.exit(0);
}
fs.mkdirSync(output,{recursive:true});
const manifest=[];
for (const [group,nodes] of groups) {
    const layers=new Map();
    for (const node of nodes) for (const p of model.meshes[node.mesh].primitives) {
        const pos=accessor(p.attributes.POSITION), idx=accessor(p.indices);
        const material=model.materials[p.material], color=pigment(material);
        const uv=material.name==='Aerial' && p.attributes.TEXCOORD_0!==undefined ? accessor(p.attributes.TEXCOORD_0):null;
        const vertices=Array.from({length:model.accessors[p.attributes.POSITION].count},(_,i)=>{
            const v=point(node,pos,i);
            if(uv) v.push(uv(i,0),uv(i,1));
            return v;
        });
        for(let i=0;i<model.accessors[p.indices].count;i+=3) {
            const tri=[vertices[idx(i)],vertices[idx(i+1)],vertices[idx(i+2)]];
            let id=group;
            if(group==='04' && tri.reduce((s,v)=>s+v[4],0)/3 < -131) id='04N';
            if(group==='13') id=tri.reduce((s,v)=>s+v[3],0)/3 < 120 ? '13W':'13E';
            if(!layers.has(id)) layers.set(id,[]);
            layers.get(id).push([tri,color,material.name]);
        }
    }
    for(const [id,triangles] of layers) {
        if(only && id!==only) continue;
        let xmin=Infinity,ymin=Infinity,xmax=-Infinity,ymax=-Infinity;
        for(const [tri] of triangles) for(const [x,y] of tri) {
            xmin=Math.min(xmin,x); xmax=Math.max(xmax,x); ymin=Math.min(ymin,y); ymax=Math.max(ymax,y);
        }
        // Keep the registered origin and world bounds identical to the original sprite.
        const factor=density/baseDensity;
        const left=Math.floor(xmin*baseDensity)-2, top=Math.floor(ymin*baseDensity)-2;
        const x=left*factor,y=top*factor;
        const w=(Math.ceil(xmax*baseDensity)-left+3)*factor,
              h=(Math.ceil(ymax*baseDensity)-top+3)*factor;
        const tile={x,y,w,h,z:new Float32Array(w*h).fill(-Infinity),rgb:Buffer.alloc(w*h*4),
            sunset:hd ? Buffer.alloc(w*h*4) : null};
        for(const [tri,color,name] of triangles) raster(tile,tri,color,name);
        // Ink silhouette and height breaks only. Adjacent triangles on one plane stay seamless.
        for(let k=w+1;k<w*(h-1);k++) {
            if(!Number.isFinite(tile.z[k])) continue;
            const drop=tile.z[k]-Math.min(tile.z[k+w],tile.z[k+1]);
            const shade=drop>1 ? (hd?.78:.66) : Math.max(tile.z[k-w],tile.z[k-1])-tile.z[k]>1.4 ? .82 : 1;
            for(let c=0;c<3;c++) {
                tile.rgb[4*k+c]=Math.round(tile.rgb[4*k+c]*shade/(hd?1:3))*(hd?1:3);
                if(hd) tile.sunset[4*k+c]=Math.round(tile.sunset[4*k+c]*shade);
            }
        }
        if(hd) {
            for(const [light,bytes] of [['day',tile.rgb],['sunset',tile.sunset]]) {
                const write=spawnSync('python3',[file('tools/pack_hd_building.py'),output,id,light,String(w),String(h)],
                    {input:bytes,stdio:['pipe','inherit','inherit']});
                if(write.status!==0) throw Error('HD tile encoding failed for '+id+' '+light);
            }
            // Occlusion at 7 samples/m (4x the old depth resolution on each axis).
            const step=factor,dw=w/step,dh=h/step;
            const depth=Buffer.alloc(dw*dh);
            for(let row=0;row<dh;row++) for(let col=0;col<dw;col++){
                const hh=tile.z[(row*step+Math.floor(step/2))*w+col*step+Math.floor(step/2)];
                if(Number.isFinite(hh)) depth[row*dw+col]=Math.min(255,1+Math.round(Math.max(0,hh)*4));
            }
            const write=spawnSync('python3',['-c',
                "import sys; from PIL import Image; Image.frombytes('L',tuple(map(int,sys.argv[1:3])),sys.stdin.buffer.read()).save(sys.argv[3])",
                String(dw),String(dh),resolve(output,id+'-height.png')],{input:depth});
            if(write.status!==0) throw Error('HD depth encoding failed for '+id);
            console.log(id+' '+w+'x'+h);
            manifest.push([id,w,h].join('\t'));
            continue;
        }
        const write=spawnSync('python3',['-c',
            "import sys; from PIL import Image; w,h=map(int,sys.argv[1:3]); im=Image.frombytes('RGBA',(w,h),sys.stdin.buffer.read()); im.quantize(224,method=Image.Quantize.FASTOCTREE).save(sys.argv[3],optimize=True)",
            String(w),String(h),resolve(output,id+'.png')],{input:tile.rgb});
        if(write.status!==0) throw Error(write.stderr.toString());
        // Height at the foremost visible sample. A coarse map is sufficient
        // for sorting people, trees and signs against individual wings.
        const step=4,dw=Math.ceil(w/step),dh=Math.ceil(h/step),depth=Buffer.alloc(dw*dh);
        for(let row=0;row<dh;row++) for(let col=0;col<dw;col++) {
            const k=Math.min(h-1,row*step+2)*w+Math.min(w-1,col*step+2);
            if(Number.isFinite(tile.z[k])) depth[row*dw+col]=1+Math.round(Math.max(0,tile.z[k])*4);
        }
        const depthWrite=spawnSync('python3',['-c',
            "import sys; from PIL import Image; im=Image.frombytes('L',tuple(map(int,sys.argv[1:3])),sys.stdin.buffer.read()); im.save(sys.argv[3],optimize=True)",
            String(dw),String(dh),resolve(output,id+'-height.png')],{input:depth});
        if(depthWrite.status!==0) throw Error(depthWrite.stderr.toString());
        manifest.push([id,x/density,y/density,density].join('\t'));
    }
}
if(hd) {
    if(manifest.length===0) throw Error('No matching HD buildings');
    if(!only) fs.writeFileSync(resolve(output,'tiles.tsv'),manifest.sort().join('\n')+'\n');
    process.exit(0);
}
fs.writeFileSync(resolve(output,'origins.tsv'), manifest.sort().join('\n')+'\n');
const frontage = spawnSync('python3',[file('tools/paint_frontages.py')],{stdio:'inherit'});
if(frontage.status !== 0) throw Error('South facade paint pass failed');
