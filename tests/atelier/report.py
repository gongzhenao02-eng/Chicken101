"""Raw rendered frame intervals. Aggregate all three runs, no outlier trimming."""
import json,statistics
from pathlib import Path

root=Path('build/atelier')
def summarise(rows):
    assert len(rows)==3 and all(len(r['dt'])==72 for r in rows)
    values=sorted(x for r in rows for x in r['dt'])
    assert len(values)==216 and values[0]>0
    count=[pair for r in rows for pair in r['cost']]
    return dict(p50=round(statistics.median(values),2),p95=round(values[int(.95*len(values))],2),
       max=round(max(values),2),over50=sum(t>50 for t in values),draws=round(statistics.median(a for a,b in count)),primitives=round(statistics.median(b for a,b in count)))
report={}
for tag in ('wide-22','wide-23','play-22','play-23','play-23-hd'):
    rows=json.loads((root/(tag+'.json')).read_text())
    assert all(r['size']==[960,640] and r['pose']==[1269.5,1143.29] for r in rows)
    assert all(r['pixels']==([1171,780] if tag=='play-23-hd' else [960,640]) for r in rows)
    report[tag]=summarise(rows)
for version in [22,23]:
    data=json.loads((root/f'godot-{version}.json').read_text())
    for view,lens in [(1,'wide'),(0,'play')]:
        assert all([r['width'],r['height']]==[960,640] for r in data)
        report[f'godot-{version}-{lens}']=summarise([r for r in data if r['view']==view])
(root/'summary.json').write_text(json.dumps(report,indent=2)+'\n')
for k,v in report.items():print(k,*v.values())
