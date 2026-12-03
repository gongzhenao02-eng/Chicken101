// Pack the measured model into indexed spatial batches for the offline Swing rasterizer.
import fs from 'node:fs';
import {gzipSync} from 'node:zlib';
import {join} from 'node:path';

export function bakeStreet(model,accessor,point,pigment,output) {
    const cells=new Map();
    let count=0;
    for(const node of model.nodes) {
        if(node.mesh===undefined || node.extensions?.EXT_mesh_gpu_instancing) continue;
        const group=node.extras?.['Campus group']||'';
        if(group.startsWith('Site |') || group.includes('canopy') || /campus tree instances/i.test(node.name)) continue;
        for(const p of model.meshes[node.mesh].primitives) {
            const pos=accessor(p.attributes.POSITION), idx=accessor(p.indices);
            const vs=Array.from({length:model.accessors[p.attributes.POSITION].count},(_,i)=>{
                const v=point(node,pos,i);
                return [v[3],v[2],v[4]].map(v=>Math.round(v*48));
            });
            const m=model.materials[p.material],name=m.name.toLowerCase();
            for(let i=0;i<model.accessors[p.indices].count;i+=3) {
                const a=vs[idx(i)],b=vs[idx(i+1)],c=vs[idx(i+2)];
                const ux=b[0]-a[0],uy=b[1]-a[1],uz=b[2]-a[2];
                const vx=c[0]-a[0],vy=c[1]-a[1],vz=c[2]-a[2];
                const nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx;
                const norm=Math.hypot(nx,ny,nz);
                if(norm<4 || Math.max(a[1],b[1],c[1])<0) continue;
                const glass=/glass|glaz|spandrel|pane\b/.test(name);
                const light=.78+.22*Math.max(-.4,(-.42*nx+.70*ny+.50*nz)/norm);
                const tint=glass?Math.sin((a[0]+b[0]+c[0]+a[2]+b[2]+c[2])/1400)*7:0;
                const rgb=pigment(m).map(v=>Math.round(Math.max(0,Math.min(255,v*light+tint))));
                const key=[Math.floor((a[0]+b[0]+c[0])/3456),Math.floor((a[2]+b[2]+c[2])/3456)].join(',');
                if(!cells.has(key))cells.set(key,{ids:new Map(),pts:[],faces:[]});
                const cell=cells.get(key);
                for(const v of [a,b,c]) {
                    const key=v.join(',');
                    if(!cell.ids.has(key)){cell.ids.set(key,cell.pts.length/3);cell.pts.push(...v);}
                    cell.faces.push(cell.ids.get(key));
                }
                cell.faces.push((Number(glass)<<24)|(rgb[0]<<16)|(rgb[1]<<8)|rgb[2]);
                count++;
            }
        }
    }
    fs.mkdirSync(output,{recursive:true});
    let segments=[],size=0,index=0;
    const names=[];
    function flush(){
        if(!size)return;
        const name=String(index++).padStart(3,'0')+'.gz';
        fs.writeFileSync(join(output,name),gzipSync(Buffer.concat(segments),{level:9}));
        names.push(name);segments=[];size=0;
    }
    for(const {pts,faces} of cells.values()) {
        const n=pts.length/3,f=faces.length/4;
        if(n>65535)throw Error('Cell index overflow');
        const bytes=Buffer.alloc(8+pts.length*2+f*10);
        bytes.writeUInt32BE(n);bytes.writeUInt32BE(f,4);
        let k=8;
        for(const v of pts){bytes.writeInt16BE(v,k);k+=2;}
        for(let i=0;i<faces.length;i+=4){
            for(let j=0;j<3;j++){bytes.writeUInt16BE(faces[i+j],k);k+=2;}
            bytes.writeUInt32BE(faces[i+3],k);k+=4;
        }
        segments.push(bytes);size+=bytes.length;
        if(size>370000)flush();
    }
    flush();
    fs.writeFileSync(join(output,'batches.txt'),names.join('\n')+'\n');
    console.log(count+' triangles in '+cells.size+' spatial cells, '+names.length+' packs');
}
