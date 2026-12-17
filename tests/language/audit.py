"""Check the compiled language resources and generate review sheets outside source control."""
from pathlib import Path
import json,sys,re,math,csv,subprocess
sys.path.insert(0,'tools/native')
from locale_catalog import read,check,unique
root=Path('build/native')
d=read('dku-online/native/pack/campus.json')
words=d['words']
for fn in [lambda:unique([('k',1),('k',2)]),lambda:check('k',['zh','']),lambda:check('k',['{a}','{b}']),lambda:check('k',['x','\\n'])]:
    try:fn()
    except ValueError:continue
    raise AssertionError('validator failed')
assert d['assets']['watercourt.png']['bytes']<=3200000
legacy=read('shared/language/targets.json')
paths={'path:academic-quad','path:academic-avenue-west','path:academic-avenue-east'}
paths.update('path:'+k for k in ('gate-mirror','book-walk','blue-terrace','ib-rill','lotus-walk','arch-walk',
                                 'athletics-rail','team-bench','red-court','cycle-walk','staff-garden','moon-walk'))
assert len(legacy)==282 and len(d['doors'])==72
assert set(d['targets'])==set(legacy)|paths and set(x[0] for x in d['footways'])==paths
for route in paths:
    for field in ('title','body'):check(route,words['target.'+route+'.'+field])
assert read('build/native/app/pack/campus.json')['words']==words
for k,pair in words.items():
    check(k,pair)
    assert k not in pair,k
labels={}
issues=[]
site=Path('server/src/main/resources/static')
design=Path('dku-online/design')
scripts=[*site.rglob('*.js'),design/'language.js',design/'static-labels.js',design/'arrival.js',*[Path('dku-online')/f for f in ('social-posts.js','social-hub.js','campus-space.js','lobby.js','runway.js','channels.js') if (Path('dku-online')/f).exists()]]
for path in scripts:
    text=path.read_text()
    subprocess.run(['node','--input-type=module','--check'],input=text,text=True,check=True)
    for k in re.findall(r"""(?:CampusLocale|L)\.(?:word|t)\(['"]([\w.-]+)['"]\s*[,)]""",text):
        assert k in words,(path,k)
        labels.setdefault(k,set()).add(path.name)
    for i,line in enumerate(text.splitlines(),1):
        if re.search(r'[一-鿿]',line):
            if path.name=='actions.js' and '"zh":' in line:continue
            if path.is_relative_to(site) and 'search?q=研讨室' not in line and '/丢了|失物|招领|遗失|lost|found/i' not in line:
                raise AssertionError((path,i,line[:90]))
            issues.append((str(path),i,'review source / proper name / deep link',line.strip()[:98]))
def report(name,rows):
    with (root/name).open('w',encoding='utf-8-sig',newline='') as out:
        csv.writer(out,delimiter='\t').writerows(rows)
sheet=[('module','key','简体中文','English')]
pseudo=[]
for k,(zh,en) in words.items():
    extended='['+en+'~'*math.ceil(.4*len(en))+']'
    assert len(extended)>=1.4*len(en)
    check(k,[zh,extended])
    pseudo.append((k,extended))
    sheet.append((', '.join(sorted(labels.get(k,[]))) or k.split('.')[0],k,zh,en))
    if re.search(r'[一-鿿]',en):issues.append(('English',k,'source retained',en[:98]))
report('pages-03.tsv',[sheet[0],*sorted(sheet[1:])])
report('pseudo-03.tsv',pseudo)
report('review-03.tsv',[('file','line/key','reason','excerpt'),*issues])
report('glossary-03.tsv',[('id','kind','中文','English','aliases'),*((id,d['targets'][id]['kind'],*v['title'],' / '.join(v['aliases'])) for id,v in read('shared/language/targets.json').items())])
print('PASS',len(words),'pairs,',len(pseudo),'pseudo +40%,',len(scripts),'scripts,',len(issues),'review flags (not a full visual audit)')
