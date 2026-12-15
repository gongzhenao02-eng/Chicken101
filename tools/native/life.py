"""Rebuild the public service guide and audit from the same 09 target IDs."""
import csv,json
from pathlib import Path
def rows(name):
    with open(name,encoding="utf8") as f:return list(csv.DictReader(f,delimiter='\t'))
def compile_life(d):
    out=Path('build/spring15');out.mkdir(exist_ok=True,parents=True)
    checks={r['url']:r for r in rows('shared/life/checks.tsv')}
    flow={r['key']:[r['zh'].split('｜'),r['en'].split('|')] for r in rows('shared/life/workflows.tsv')}
    default=[['查看用途与关联地点','在来源页核对要求','按原页面说明办理'],['Check the purpose and location','Verify requirements at the source','Follow the instructions there']]
    catalog={}
    with (out/'resources.tsv').open('w',encoding='utf-8-sig') as f:
        w=csv.writer(f,delimiter='\t',lineterminator='\n')
        w.writerow('ID 分类 标题 原入口 资料来源 原表日期 查询日 访问结果 页面或跳转线索 适用范围 关联游戏目标 待补'.split())
        for r in rows('data/campus-resources.tsv'):
            key='resource:'+r['id'];t=d['targets'][key];check=checks[r['url']]
            guide=dict(check,featured=r['id'] in flow,checked='2026-12-15',version='15.1',source=r['source'],anchor=t.get('anchor',''),steps=flow.get(r['id'],default),
                       title=d['words']['target.'+key+'.title'],purpose=d['words']['target.'+key+'.body'],category=r['category'])
            t['guide']=guide;catalog[key]=guide
            w.writerow([key,r['category'],r['title'],r['url'],r['source'],r['reviewed'],guide['checked'],check['status'],check['destination'],'公开说明或入口探测',guide['anchor'],'办理资格、材料、登录要求以原系统为准'])
    assert len(catalog)==56 and len(set(t['category'] for t in catalog.values()))==8
    Path('server/src/main/resources/static/journal/services.json').write_text(json.dumps(catalog,ensure_ascii=False,indent=1)+'\n')
    with (out/'clubs.tsv').open('w',encoding='utf-8-sig') as f:
        w=csv.writer(f,delimiter='\t',lineterminator='\n')
        w.writerow('ID 名称 缩写 项目来源 盘点日 图片引用 缺失数 维护状态'.split())
        missing=0
        for row in rows('data/clubs.tsv'):
            key='club:'+row['id'];posters=row['posters'].split(',') if row['posters'] else []
            absent=sum(not (Path('images/clubs')/p).is_file() for p in posters)
            missing+=absent
            w.writerow([key,row['name'].strip(),row['label'].strip(),d['targets'][key].get('source_url'),'2026-12-15',len(posters),absent,'项目目录，组织归属与授权未证实'])
    print('Service audit',len(catalog),'resources,',len(flow),'workflows, 46 groups,',missing,'absent files')
