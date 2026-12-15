"""Validate actual visibility in rendered captures, not a raycast proxy."""
import json,sys
from pathlib import Path
import numpy as np
from PIL import Image
p=Path('build/clear26/shots')

def rows(tag):
    return json.loads((p/f'visibility-{tag}.json').read_text())

def inspect(tag):
    captures=rows(tag)
    assert len(captures)==len(set(r[0] for r in captures))
    assert all(len(r)==11 and r[1] and 0<=r[-2]<=r[-1] and r[-1]>0 for r in captures)
    ratios=np.array([r[-2]/r[-1] for r in captures])
    print(tag,len(captures),'samples, hidden',sum(ratios==0),'complete',sum(ratios==1),
          'min %.3f%%, mean %.3f%%'%(ratios.min()*100,ratios.mean()*100))
    return captures,ratios

def photo(file):
    a=np.asarray(Image.open(file).convert('RGB'))
    # Blank WebGL textures, zero normals and flat composite frames.
    assert np.ptp(a,axis=(0,1)).min()>82,file
    assert np.mean((a<2).all(axis=2))<.002,file

if sys.argv[1:] == ['ci']:
    captures,ratios=inspect('ci')
    assert {r[0] for r in captures}=={'ab','ib','ib-low','ab-west','dorm','ab-wide','lake'}
    assert ratios.min()>.97
    for r in captures:photo(p/f'{r[0]}-ci.png')
else:
    summary={}
    for prefix in ('','doors-'):
        old,before=inspect(prefix+'25')
        new,after=inspect(prefix+'26')
        assert [r[:6] for r in old]==[r[:6] for r in new]
        if prefix:
            assert len(new)==132 and len(set(r[0].rsplit('-',1)[0] for r in new))==66
        else:
            assert len(new)==18
            for r in new:photo(p/f'{r[0]}-26.png')
            assert sum(before==0)>=5
        assert after.min()>.97
        summary['entrances' if prefix else 'views']={
          'samples':len(new),'oldHidden':int(sum(before==0)),'newHidden':int(sum(after==0)),
          'newComplete':int(sum(after==1)),'minimum':float(after.min())}
    screens=sorted(p.glob('web-*-26.png'))
    assert len(screens)==10
    for file in screens:photo(file)
    web=rows('web-26')
    assert len(web)==len(screens)
    for name,(width,height,seen,total) in web.items():
        assert (width,height)==(1920,1200) and total>0 and .97<=seen/total<=1.,name
        assert p/f'web-{name}-26.png' in screens
    print('WebKit',len(web),'samples, complete',sum(seen==total for _,_,seen,total in web.values()))
    walk=[json.loads((p/f'walk-{version}/route.json').read_text()) for version in (25,26)]
    assert walk[0]==walk[1] and len(walk[0])==330
    assert walk[0][-1][2]>917 and all(r[3]=='campus' for r in walk[0])
    summary.update(webkit=len(screens),routeFrames=len(walk[0]))
    for version in (25,26):
        runs=json.loads((p.parent/'metrics'/f'godot-{version}.json').read_text())
        for view in [0,1]:
            data=[r for r in runs if r['view']==view]
            assert len(data)==3 and all((r['width'],r['height'])==(960,640) for r in data)
            dt=np.concatenate([r['dt'] for r in data])
            assert len(dt)==216
            summary[f'{version}-view{view}']={f'p{q}':round(float(np.percentile(dt,q)),2) for q in (50,95)}
    print(json.dumps(summary,indent=2))
    (p.parent/'metrics'/'audit.json').write_text(json.dumps(summary,indent=2))
print('PASS visibility and image sanity')
