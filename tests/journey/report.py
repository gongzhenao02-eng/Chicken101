"""Recreate 07 acceptance tables from the exact release catalog (no profiles)."""
from pathlib import Path
import csv,json,collections
data=json.loads(Path('build/native/app/pack/campus.json').read_text())
legacy={r['id']:r for r in csv.DictReader(open('migration/catalog.tsv'),delimiter='\t')}
out=Path('build/journey')
out.mkdir(parents=True,exist_ok=True)
def table(name,headers,rows):
    with (out/(name+'.tsv')).open('w',encoding='utf-8-sig') as f:
        w=csv.writer(f,delimiter='\t',lineterminator='\n')
        w.writerow(headers.split())
        w.writerows(rows)
roles=[];actions=[];clubs=[]
for k,t in data['targets'].items():
    if t['kind']=='CLUB':
        r=legacy[k]
        clubs.append([k,t['title'],r['x'],r['y'],'point:clubs',t['doors'][0],t.get('source_url','')])
    if t['kind']!='NPC':continue
    nodes=t.get('dialogue',[])
    roles.append([k,t['title'],t['scene'],t['duty'],t.get('script',t.get('idle')),t.get('reason'),len(nodes),t.get('legacy','')])
    for n in nodes:
        actions.append([n[s] for s in ['nodeId','condition','localeKey','actionRef','next','onSuccess','fallback']]+data['words'][n['localeKey']])
assert (len(roles),len(actions),len(clubs))==(55,97,46)
table('roles','ID 角色 地点 职责 脚本或动作 分工说明 选项数 历史别名',roles)
table('actions','nodeId condition localeKey actionRef next onSuccess fallback 中文 English',actions)
table('clubs','ID 名称 原X 原Y 查询处 关联门 资料来源',clubs)
print('PASS',collections.Counter(r[3] for r in roles),len(actions),'choices',len(clubs),'clubs')
