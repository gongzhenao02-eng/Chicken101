"""Write one editable high-detail skin per GLB, with the matching action library."""
import argparse
import json
from pathlib import Path
from export05 import glb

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
        glb(args.out/(info['code']+'.glb'),{identity:info},spec['catClips' if cat else 'clips'],cat,highest_only=True)
        count+=1
    if count==0:parser.error('identity missing from roster')
    print('Individual GLB files:',count)

if __name__=='__main__':main()
