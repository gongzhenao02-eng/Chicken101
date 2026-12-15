"""Write one editable high-detail skin per GLB, with the matching action library."""
import argparse
import json
from pathlib import Path
from export05 import glb
import numpy as np

def personal_clips(spec,info):
    """Bake client-side hand constraints and stance into each editable GLB."""
    if info['kind']=='cat':return spec['catClips']
    source=spec['clips']
    result={name:{**clip,'keys':clip['keys'].copy()} for name,clip in source.items()}
    idle=result['idle']['keys']
    for bone,offset in info.get('idlePose',{}).items():
        idle[bone]=(np.asarray(idle[bone])+offset).tolist()
    prop=info['style'][7]
    camera=prop=='CAMERA'
    if camera or prop in ('BOOK','PORTFOLIO','NOTES','TABLET','LAPTOP'):
        hold=source['holdCamera' if camera else 'holdBook']
        for name in ('walk','run','idle','diagonal','slope','stairs','glide','skate','listen','wave','ask','point','door','finish'):
            clip=result[name]
            both=camera and name not in ('wave','ask','point','door','finish')
            for bone in ('ArmL','ForearmL','ArmR','ForearmR','HandL'):
                if bone not in hold['keys'] or (not both and bone.endswith('R')):continue
                points=np.array(hold['keys'][bone])
                src=np.linspace(0,1,len(points))
                dst=np.linspace(0,1,clip['frames']+1)
                clip['keys'][bone]=np.column_stack([np.interp(dst,src,row) for row in points.T]).tolist()
    return result

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("identity",help="roster ID, mesh code, or all")
    parser.add_argument("--manifest",type=Path,default=Path('build/native/public/campus.json'))
    parser.add_argument("--out",type=Path,default=Path('build/cast/glb'))
    args=parser.parse_args()
    data=json.loads(args.manifest.read_text())
    spec=data.get('cast',data)
    args.out.mkdir(exist_ok=True,parents=True)
    count=0
    for identity,info in spec['people'].items():
        if args.identity not in ('all',identity,info['code']):
            continue
        cat=info['kind']=='cat'
        glb(args.out/(info['code']+'.glb'),{identity:info},personal_clips(spec,info),cat,highest_only=True)
        count+=1
    if count==0:parser.error('identity missing from roster')
    print('Individual GLB files:',count)

if __name__=='__main__':main()
