"""Derive the evidence tables from the release, routing traces and original plan."""
import csv
import json
from pathlib import Path

out=Path('build/doors/tables')
out.mkdir(parents=True,exist_ok=True)
def read(name):
    return json.loads(Path(name).read_text())
reg=read('server/src/main/resources/entrances06.json')
doors=reg['doors']
by_id={d['id']:d for d in doors}
replays={r['id']:r for r in read('build/native/app/replay.json')}
isolated={r['id'] for r in read('build/native/isolated.json')}
words=read('shared/doors/messages.json')
def table(name,header,rows):
    with (out/(name+'.tsv')).open('w',encoding='utf-8-sig',newline='') as f:
        writer=csv.writer(f,delimiter='\t')
        writer.writerow(header.split())
        writer.writerows(rows)
def xy(p):
    if not p:return ''
    return ', '.join(f'{n:.4f}' for n in ([p['x'],p['y']] if isinstance(p,dict) else p))
def seq(key):
    return str(by_id[key]['no']).zfill(2) if key else ''
def trace(key):
    return [e for e in replays[key]['events'] if e in by_id]
header='编号 名称 状态 动作 原门槛 新门槛或历史点 原室外 新室外或历史点 原计划点 室内落点 法向 接触偏移 模型门件中心 原偏差 新偏差 证据 范围 资料索引 外观参考编号 观察日期 现实通行 冲突 同楼替代编号 从出生点往返轨迹 异门出编号 说明 稳定ID'
groups={k:[] for k in ['72-entrances','aligned','pending','conflict','unreachable','no-alternate']}
for d in doors:
    key=d['id']
    e=d['evidence']
    active=d['active']
    events=trace(key) if key in replays else []
    reached=active and events[-2:]==[key,key] and replays[key]['scene']=='campus'
    alternate=''
    if reached and key not in isolated:
        alt=trace('alt:'+key)
        assert alt[-2]==key and alt[-1]!=key
        alternate=seq(alt[-1])
    level=[e['level']]
    if d['model'] and 'M' not in level:level.append('M')
    if d['no'] in [5,15]:level.append('P')
    action='停用，留旧链接' if not active else '沿墙移动' if xy(d['oldSill'])!=xy(d['sill']) else '原位保留'
    row=[seq(key),d['title'],{'aligned':'模型对齐','pending':'待核','retired':'已停用'}[d['review']],action,
         xy(d['oldSill']),xy(d['sill']),xy(d['oldOutside']),xy(d['outside']),xy(d['plan']),xy(d['inside']),
         xy(d['normal']),d['contactOffset'],xy(d['model']['center']) if d['model'] else '',d['oldError'],d['newError'],
         '+'.join(level),e['field'] or e['scope'],', '.join(e['sources']),', '.join('%03d'%i for i in e['photos']),
         e['observedOn'] or '未提供','未核实',d['conflict'],seq(d['replacement']),' → '.join(map(seq,events)) or '—',
         alternate or ('原门返回' if key in isolated else '—'),words.get(d['hint'],[''])[0],key]
    assert len(row)==len(header.split())
    groups['72-entrances'].append(row)
    if active:groups[d['review']].append(row)
    if d['conflict']:groups['conflict'].append(row)
    if active and not reached:groups['unreachable'].append(row)
    if key in isolated:groups['no-alternate'].append(row)
for name,rows in groups.items():table(name,header,rows)
table('candidates','候选ID 楼宇ID 证据 模型中心非门槛 外侧试站点 默认导航 待办',
      [[c['id'],c['placeId'],c['evidence'],xy(c.get('sill')),xy(c.get('preview')),'关',c['note']] for c in reg['candidates']])
table('hardware','模型分组 节点 中心 最小值 最大值 顶点数',
      [[p['group'],p['node'],xy(p['center']),xy(p['min']),xy(p['max']),p['vertices']] for p in reg['parts']])
table('sources','索引 链接',reg['sources'].items())
table('perimeter','外围校门 游戏标记 说明',[[g['id'],xy(g['mapPoint']),words[g['label']][0]] for g in reg['gates']])
fieldwork="""DKU Online  /  06  校园入口补充表
只写你熟悉的位置，能从公共步道看到多少就写多少。不需要进入楼内、拍人或记录门禁。日期不记得可以留空。

优先回答：直接写在对应问题下一行，交给下一次校准。
A  图书馆西侧。面对图书馆，能看到几组门？最近的是哪一段台阶、铺地或公共标牌？
B  行政楼北侧。学业指导所在的门靠近哪条步道？从路上看到的大堂入口偏左、居中还是偏右？
C  研究院北侧。从步道看，玻璃前面有连续铺地和入口标识，还是只看到玻璃外墙？
D  学术楼东侧。从核心草坪望过去，能分出几组玻璃门？各自对着哪条路？
E  二期新北门。西北角朝西的门最靠近哪段人行道或公开路牌？
F  会议中心。从湖心亭一侧和西门一侧走来，看到的酒店大堂标识分别在哪一侧？
G  创新楼西边。从公共路面能看见哪一组入口标识或台阶？
H  湖心亭。走完桥后，哪条廊道通往北侧平台？途中有台阶或转角吗？

其余待核入口（可选）
下列编号可直接在开发者校准页导入。把“待核”改为看到的情况、附近地标和日期。保留编号和方括号里的内容即可。
例如将末尾改为“看到一组门，正对花坛右侧的小路，日期不记得”。仅观察宿舍和服务楼外面的公开楼名与路牌。
"""
fieldwork+='\n'.join(f"{r[0]}　{r[1]}　[{r[-1]}]　｜待核" for r in groups['pending'])+'\n'
Path('build/native/release/DKU-06-Fieldwork.txt').write_text(fieldwork)
print({k:len(v) for k,v in groups.items()})
assert not groups['unreachable']
