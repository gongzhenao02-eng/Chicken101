"""Rebuild versioned GLB source exports, one shared rig per species, independent skins at runtime."""
import sys,json,struct,time,hashlib,os
from pathlib import Path
import numpy as np
from mesh import skeleton,human,feline
from clips import tracks
from roster import roster

def glb(file,items,clips,cat,*,highest_only=False):
    bones=skeleton(cat)
    names=list(bones)
    nodes=[{'name':k} for k in names]
    root=[0]
    blob=bytearray()
    doc=dict(asset={'version':'2.0','generator':'DKU Online / Water Court 05'},scene=0,scenes=[dict(nodes=root)],nodes=nodes,
        bufferViews=[],accessors=[],meshes=[],animations=[],materials=[dict(name='Pigment',doubleSided=True,pbrMetallicRoughness={'metallicFactor':0,'roughnessFactor':.91})])
    def add(arr,type,ct=5126,bounds=False,norm=False):
        data=np.asarray(arr,dtype={5126:'<f4',5123:'<u2',5121:'u1'}[ct])
        offset=len(blob);blob.extend(data.tobytes());blob.extend(bytes(-len(blob)%4))
        a=dict(bufferView=len(doc['bufferViews']),componentType=ct,count=len(data),type=type)
        if norm:a['normalized']=True
        if bounds:
            a['min']=np.atleast_1d(data.min(axis=0)).tolist()
            a['max']=np.atleast_1d(data.max(axis=0)).tolist()
        doc['bufferViews'].append(dict(buffer=0,byteOffset=offset,byteLength=data.nbytes))
        doc['accessors'].append(a)
        return len(doc['accessors'])-1
    inv=[]
    for i,(name,(parent,x,y,z)) in enumerate(bones.items()):
        xyz=np.array([x,y,z])
        b=np.eye(4);b[3,:3]=-xyz;inv.append(b)
        if parent:
            nodes[names.index(parent)].setdefault('children',[]).append(i)
            nodes[i]['translation']=(xyz-bones[parent][1:]).tolist()
    doc['skins']=[dict(name='Garden',joints=list(range(len(names))),inverseBindMatrices=add(inv,'MAT4'),skeleton=0)]
    for k,info in items.items():
        info['triangles']=[]
        levels=3 if info['kind']=='player' else 2
        for tier in range(levels-1 if highest_only else 0,levels):
            name=info['code'] if 'piece' in info else info['code']+str(tier)
            v,f=info['piece'] if 'piece' in info else (feline if cat else human)(info,tier)
            # The dyes use vertex colours only. Weld the duplicate seam of
            # each ring within the same material and rig. Preserve both weights.
            starts=np.nonzero(v[:,6]==0)[0]
            ends=np.nonzero(v[:,6]==1)[0]
            assert np.allclose(v[starts,:6],v[ends,:6],atol=1e-6)
            # Open ribbons use interior UVs. Orient their faces consistently
            # with the supplied normal even for mirrored left/right features.
            open_face=(v[f[:,0],6]==.5)&(v[f[:,1],6]==.5)&(v[f[:,2],6]==.5)
            i=f[open_face]
            a,b,c=v[i.T,:3]
            reverse=np.sum(np.cross(b-a,c-a)*v[i[:,0],3:6],axis=1)<0
            f[open_face]=np.where(reverse[:,None],i[:,::-1],i)
            keep=v[:,6]!=1
            lookup=np.cumsum(keep)-1
            lookup[ends]=lookup[starts]
            v,f=v[keep],lookup[f]
            if v.shape[1]==21:v[:,6:8]=v[:,19:21]
            assert len(v)<65536 and np.isfinite(v).all()
            info['triangles'].append(len(f))
            idx=add(f.flatten(),'SCALAR',5123)
            c=np.c_[np.clip(v[:,8:11],0,1),np.ones(len(v))]
            weights=np.rint(v[:,15:19]*255)
            # A two-leg hem can have zero hip influence and two equal 1/2
            # weights. Assign the quantisation residual to the largest joint.
            weights[np.arange(len(v)),np.argmax(weights,axis=1)]+=255-weights.sum(axis=1)
            assert weights.min()>=0
            attrs=dict(POSITION=add(v[:,:3],'VEC3',bounds=True),NORMAL=add(v[:,3:6],'VEC3'),TEXCOORD_0=add(np.rint(v[:,6:8]*65535),'VEC2',5123,norm=True),
                COLOR_0=add(np.round(c*255),'VEC4',5121,norm=True),JOINTS_0=add(v[:,11:15],'VEC4',5121),WEIGHTS_0=add(weights,'VEC4',5121,norm=True))
            root.append(len(nodes))
            nodes.append(dict(name=name,mesh=len(doc['meshes']),skin=0))
            doc['meshes'].append(dict(name=name,primitives=[dict(indices=idx,material=0,attributes=attrs)]))
    for k,clip in clips.items():
        anim=dict(name=k,samplers=[],channels=[])
        t=add(np.linspace(0,clip['seconds'],clip['frames']+1),'SCALAR',bounds=True)
        for track,curve in clip['keys'].items():
            joint=names.index(track.rstrip('@#'))
            v=np.asarray(curve)
            path={'@':'translation','#':'scale'}.get(track[-1],'rotation')
            if path=='translation':v=v+nodes[joint].get('translation',[0,0,0])
            if path=='rotation':
                x,y,z=np.sin(v.T/2);a,b,c=np.cos(v.T/2)
                v=np.stack([x*b*c+a*y*z,a*y*c-x*b*z,a*b*z+x*y*c,a*b*c-x*y*z],1)
            out=add(v,'VEC4' if path=='rotation' else 'VEC3')
            anim['channels'].append(dict(sampler=len(anim['samplers']),target=dict(node=joint,path=path)))
            anim['samplers'].append(dict(input=t,output=out,interpolation='LINEAR'))
        doc['animations'].append(anim)
    doc['buffers']=[dict(byteLength=len(blob))]
    raw=json.dumps(doc,separators=(',',':')).encode()
    raw+=b' '*(-len(raw)%4)
    file.write_bytes(struct.pack('<4sIII4s',b'glTF',2,len(blob)+len(raw)+28,len(raw),b'JSON')+raw+struct.pack('<I4s',len(blob),b'BIN\0')+blob)
    print(file,len(items),len(blob),'bytes',flush=True)

def compile_cast(d,out):
    items=roster(d)
    result={'version':1,'people':items,'gaits':{'walk':1.44,'run':2.48/.70}}
    for cat,name in [(False,'people05'),(True,'cats05')]:
        clips=tracks(cat)
        group={k:v for k,v in items.items() if (v['kind']=='cat')==cat}
        path=out/(name+'.bin')
        glb(path,group,clips,cat)
        result['catClips' if cat else 'clips']=clips
    from atelier import collection
    pieces,result['atelier']=collection(items)
    glb(out/'atelier29.bin',pieces,{},False,highest_only=True)
    return result
if __name__=='__main__':
    out=Path('build/cast');out.mkdir(exist_ok=True,parents=True)
    d=json.load(open('dku-online/native/pack/campus.json'))
    result=compile_cast(d,out)
    (out/'test.json').write_text(json.dumps(result,separators=(',',':')))
