"""Re-run on the expanded production GLB. convert.mjs already applied library assembly."""
import json,struct,re
from pathlib import Path
import numpy as np

def survey(file,d):
    raw=Path(file).read_bytes()
    size=struct.unpack_from('<I',raw,12)[0]
    g=json.loads(raw[20:20+size])
    def positions(i):
        a=g['accessors'][i];v=g['bufferViews'][a['bufferView']]
        assert a['type']=='VEC3' and a['componentType']==5126
        return np.ndarray((a['count'],3),'<f4',raw,28+size+v.get('byteOffset',0)+a.get('byteOffset',0),(v.get('byteStride',12),4))
    result=[]
    for i in g['scenes'][g.get('scene',0)]['nodes']:
        n=g['nodes'][i];name=n.get('name','')
        if not re.search('door tracks|door pulls|door hardware|stainless pull bars|door frame and pulls|recessed glazing and pull bars|Service access doors',name,re.I):continue
        if 'rotation' in n or 'matrix' in n:raise ValueError(name+' node transform changed')
        pts=np.vstack([positions(p['attributes']['POSITION']) for p in g['meshes'][n['mesh']]['primitives']])
        pts=pts*n.get('scale',[1]*3)+n.get('translation',[0]*3)
        a=d['anchor'];pts[:,[0,2]]=(pts[:,[0,2]]-a[2:])*d['meterScale']+a[:2]
        pts=np.unique(np.round(pts,5),axis=0)
        # Connected components by strict distance in plan, preserving separate storeys for review.
        planar=pts[:,[0,2]]
        unseen=set(range(len(pts)))
        while unseen:
            group=[unseen.pop()]
            for j in group:
                if not unseen:break
                other=np.array(list(unseen))
                matches=other[((planar[other]-planar[j])**2).sum(axis=1)<36].tolist()
                unseen.difference_update(matches);group.extend(matches)
            cloud=pts[group]
            lo=cloud.min(axis=0);hi=cloud.max(axis=0)
            result.append(dict(node=name,group=n.get('extras',{}).get('Campus group',''),center=((lo+hi)/2)[[0,2]].tolist(),min=lo.tolist(),max=hi.tolist(),vertices=len(group)))
    return sorted(result,key=lambda v:(v['group'],v['center']))

if __name__=='__main__':
    d=json.loads(Path('shared/campus/rules.json').read_text())
    rows=survey('build/native/app/campus.bin',d)
    for i,t in enumerate(rows):print(i,t['node'][:9],np.round(t['center'],2),np.round(np.subtract(t['max'],t['min']),2),round(t['min'][1],1))
    Path('build/doors/parts.json').write_text(json.dumps(rows,indent=2))
