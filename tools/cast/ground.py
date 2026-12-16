"""Sample only actual paving and stair top triangles. No building roofs or changes to collision."""
import numpy as np
import gzip,json,struct,re
def extract(path,d,shore=False):
    raw=path.read_bytes()
    if shore:raw=gzip.decompress(raw)
    size=struct.unpack_from('<I',raw,12)[0]
    g=json.loads(raw[20:20+size])
    def array(i):
        a=g['accessors'][i];v=g['bufferViews'][a['bufferView']]
        n=3 if a['type']=='VEC3' else 1
        tp=np.dtype({5126:'<f4',5125:'<u4',5123:'<u2',5121:'u1'}[a['componentType']])
        return np.ndarray((a['count'],n),tp,raw,28+size+v.get('byteOffset',0)+a.get('byteOffset',0),(v.get('byteStride',tp.itemsize*n),tp.itemsize))
    heights={}
    for i in g['scenes'][0]['nodes']:
        node=g['nodes'][i]
        if 'mesh' not in node or 'rotation' in node or 'matrix' in node:continue
        for prim in g['meshes'][node['mesh']]['primitives']:
            name=g['materials'][prim.get('material',0)].get('name','')
            if shore:
                # The extension groups by location and shares vertex-colour materials.
                # Sample only walkable paving, never lily pads, furniture or overhead lights.
                if node.get('name') not in ('Terrace','Quay','Coping','Meridian'):continue
            elif not re.search('paving|plaza stone|paver|pavement|honed steps|lobby floor',name,re.I):continue
            pts=array(prim['attributes']['POSITION'])*node.get('scale',[1,1,1])+node.get('translation',[0,0,0])
            faces=pts[array(prim['indices']).reshape(-1,3)] if 'indices' in prim else pts.reshape(-1,3,3)
            for a,b,c in faces:
                u,v=b-a,c-a
                normal=np.cross(u,v)
                if abs(normal[1])<.0001 or abs(normal[1])<.78*np.linalg.norm(normal):continue
                if max(a[1],b[1],c[1])<.006 or min(a[1],b[1],c[1])>1.2:continue
                lo=np.floor(np.minimum(np.minimum(a,b),c)*4).astype(int)
                hi=np.ceil(np.maximum(np.maximum(a,b),c)*4).astype(int)
                for x in range(lo[0],hi[0]+1):
                    for z in range(lo[2],hi[2]+1):
                        dx,dz=x*.25-a[0],z*.25-a[2]
                        s=(v[0]*dz-v[2]*dx)/normal[1]
                        t=(u[2]*dx-u[0]*dz)/normal[1]
                        if min(s,t,1-s-t)<-.00001:continue
                        y=round(1000*(a[1]+s*u[1]+t*v[1]))
                        if 5<y<(365 if shore else 1200):
                            key=str(x*8192+z)
                            heights[key]=max(heights.get(key,0),y)
    print(len(heights),'raised paving samples')
    return heights

def runs(path,d,shore=None):
    heights=extract(path,d)
    if shore is not None:
        for key,y in extract(shore,d,shore=True).items():
            heights[key]=max(heights.get(key,0),y)
    rows=[]
    for key,y in sorted((int(k),v) for k,v in heights.items()):
        if rows and rows[-1][0]+rows[-1][1]==key and rows[-1][2]==y:rows[-1][1]+=1
        else:rows.append([key,1,y])
    return rows
