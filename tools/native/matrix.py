from pathlib import Path
import csv,json
root=Path('build/native')
pack=json.loads((root/'public/campus.json').read_text())
isolated={r['id'] for r in json.loads((root/'isolated.json').read_text())}
rows=list(csv.DictReader(open('migration/parity.tsv'),delimiter='\t'))
with open(root/'parity-02.tsv','w') as out:
    w=csv.writer(out,delimiter='\t',lineterminator='\n')
    w.writerow('ID 原行为 来源 触发 内容 写入 权限 Godot Web 在线 证据 差距'.split())
    for row in rows:
        key=row['stableId']
        state='内容入包' if key in pack['targets'] else '未独立验收'
        evidence='build/native/public/campus.json' if state=='内容入包' else '—'
        gap='行为、画面及副作用尚未逐行核验'
        if key.startswith('door:'):
            state='同门回放通过'
            evidence='build/native/app/replay.json + replay-godot.log'
            if key in isolated:gap='独立区域无其他出口，需复核室内通行'
            else:gap='异门回放通过，画面待验'
        w.writerow([*list(row.values())[:7],state,state,'未测',evidence,gap])
    for a in pack['actions']:
        w.writerow(['journal:'+a['key'],a['zh'],'design/actions.json',a['id'],a['en'],'按动作','游客或在线业务校验','部分','部分','未测','tests/native/smoke.gd','未逐项验证'])
    for k,v in {**pack['links'],**pack['services']}.items():
        w.writerow(['link:'+k,'校园深链',v,'社区或公告',k,'站点管理','服务端校验','待联调','待联调','未测','—','需独立服务'])
print('Coverage matrix',len(rows),'baseline rows plus',len(pack['actions'])+len(pack['links'])+len(pack['services']),'journal and deep links')
