from pathlib import Path
import sys,csv,json,hashlib,zipfile,collections,re
base=Path(__file__).resolve().parents[2]
out=Path(sys.argv[1]).resolve()
ev=out/'evidence'
d=json.loads((base/'shared/pack/campus.json').read_text())
def get(tab): return {r['scene']:int(r['differentPixels']) for r in csv.DictReader((ev/(tab+'-pixels.tsv')).open(),delimiter='\t')}
scenes=[('南门','01-south','1269.50, 1188.73'),('中央广场','02-plaza','1269.00, 981.00'),('图书馆','03-library','1088.88, 848.14'),('创新楼','04-innovation','640.21, 1001.18'),('体育馆','05-sports','1549.37, 668.04'),('宿舍','06-residence','1359.18, 534.72'),('滨水','08-waterfront','480.00, 592.00')]
scenes.append(('湖心亭','07-water','504.03, 623.78'))
results=[get(k) for k in ['desktop','web','godot']]
report=[]
for label,key,xy in scenes:
    assert get('main')[key]==0
    report.append([label,key,xy]+[r[key] for r in results])
extra=[get('additional/'+k) for k in ['desktop','web','godot']]
for i,(name,xy) in enumerate([('图书馆 · 原坐标','1088.64, 851.36'),('南门夜景','1269.50, 1188.73'),('图书馆夜景','1088.88, 848.14'),('总图','1269.00, 981.00'),('资源','1269.00, 981.00'),('图书馆室内','南门内侧')],1):
    key='extra-'+str(i)
    report.append([name,key,xy]+[r[key] for r in extra])
(ev/'index.html').write_text((base/'tools/flat/compare.html').read_text().replace('__DATA__',json.dumps(report,ensure_ascii=False)))
def sha(path):return hashlib.sha256(path.read_bytes()).hexdigest()
copies=[out/'Web/game/DKU-Online.jar',out/'DKU Online 2.5D.app/Contents/app/DKU-Online.jar',out/'Godot/DKU Online 2.5D.app/Contents/Resources/campus/game/DKU-Online.jar']
assert len(set(map(sha,copies)))==1
with zipfile.ZipFile(copies[0]) as z,zipfile.ZipFile(out/'rollback/main/DKU-Online.jar') as old,zipfile.ZipFile(out/'rollback/DKU-Online.jar') as channels,zipfile.ZipFile(out/'Web/game/channels.jar') as ext:
    assert sha(out/'Web/game/channels.jar')==sha(copies[2].with_name('channels.jar'))
    changed={'CampusDepthMode.class','PlayerJournal.class'}
    for p in channels.namelist():
        if p.endswith('.class') and p not in changed:assert channels.read(p)==(ext if p in ext.namelist() else z).read(p),p
    with (ev/'class-hashes.tsv').open('w') as f:
        f.write('path\tmain_sha256\tv1_sha256\n')
        for p in sorted(set(old.namelist())|set(z.namelist())):
            if p.endswith('.class'):
                f.write(p+'\t'+'\t'.join(hashlib.sha256(jar.read(p)).hexdigest() if p in jar.namelist() else '-' for jar in (old,z))+'\n')
    assert not any(p.endswith('.glb') or p.startswith('dku-online/vendor/') or 'CameraAgent' in p for p in z.namelist())
    diff=sorted(p for p in old.namelist() if p.endswith('.class') and (p not in z.namelist() or z.read(p)!=old.read(p)))
    print('Changed legacy class files:',diff)
    assert set(diff)==changed
    added=set(p for p in z.namelist() if p.endswith('.class') and p not in old.namelist())
    assert added=={'Desktop25.class','FrameHost.class'}
    print('main classes',len([p for p in old.namelist() if p.endswith('.class')]),'added',sorted(added),'community overlay',len(ext.namelist()))
    content=[p for p in old.namelist() if p.startswith(('data/','music/','images/'))]
    assert all(p in z.namelist() and z.read(p)==old.read(p) for p in content)
    (ev/'asset-hashes.tsv').write_text('path\tbytes\tsha256\n'+''.join(f'{p}\t{len(z.read(p))}\t{hashlib.sha256(z.read(p)).hexdigest()}\n' for p in content))
    print('Identical bundled public assets',len(content))
with (ev/'motion.tsv').open('w') as f:
    f.write('size\tframe\toriginal_sha256\tv1_sha256\n')
    for suffix,size in [('', '1200x760'),('-1080','1920x1080')]:
        a,b=ev/('main'+suffix),ev/('desktop'+suffix)
        for folder,count in [('walk',45),('fence',18)]:
            frames=sorted((a/folder).glob('*.png'))
            assert len(frames)==count
            for frame in frames:
                fn=frame.relative_to(a)
                x,y=sha(frame),sha(b/fn)
                f.write(f'{size}\t{fn}\t{x}\t{y}\n')
                assert x==y,fn
        route=lambda p:[row[:5] for row in csv.reader((p/'route.csv').open())]
        assert route(a)==route(b)
with (base/'migration/parity.tsv').open('w',encoding='utf-8',newline='') as f:
 w=csv.writer(f,delimiter='\t',lineterminator='\n');w.writerow(['stableId','旧入口或类','来源文件','触发条件','可见内容或动作','落盘位置','权限','Web','Godot','服务','测试','验证步骤','证据','状态','差异原因'])
 for name,k,xy,*n in report:
    w.writerow(['camera:'+k,'GamePanel','tools/flat/CameraAgent.java' if k.startswith('extra-') else 'tools/CampusWalkSurvey.java',xy,name,'无','游客',*['通过' if i==0 else '失败' for i in n[1:]],'不适用','逐像素','运行 extra.sh' if k.startswith('extra-') else '运行 cameras.sh','evidence/index.html','通过' if not any(n) else '失败','固定时间和脚点，未填充地面缓存'])
 sources={'GATE':'CampusDoors','NPC':'DialogueLibrary','CLUB':'ClubRepresentative','CAT':'CampusCat','RESOURCE':'SchoolResources','PLACE':'CampusGuide','POINT':'CampusTargets','FACILITY':'IndoorActivities','SEAT':'IndoorActivities'}
 for k,v in d['targets'].items():
    kind=v['kind'];src=sources[kind]; isdoor=kind=='GATE'
    w.writerow([k,src,src+'.java',v['scene'] or 'R',v['title'],'玩家档案','本机玩家或游客','待验','待验','见服务测试','原版程序检查','自动门双向进入退出' if isdoor else '核对运行时条目与客户端入口','evidence/primary.log' if isdoor else 'migration/catalog.tsv','待验','桌面 72 门通过。独立界面未逐门重走' if isdoor else '同一 JAR。未逐个目标验证界面'])
 for kind in ['avatars','quests','stamps','study']:
    for it in d[kind]:
     src=dict(avatars='PlayableAvatar',quests='CampusQuests',stamps='CampusQuests',study='StudySpaces')[kind]
     w.writerow([kind+':'+it['id'],src,src+'.java','手记或选角',it.get('title',it.get('label')),'个人档案','本机玩家或游客','待验','待验','不适用','原版程序检查','从菜单使用','evidence/primary.log','待验','未逐端跑完全部流程'])
 for key,file in d['missing']:
    w.writerow([key+':'+Path(file).name,'ClubRepresentative',file,'社团资料','宣传图','无','公开','缺源资产','缺源资产','不适用','原表核对','核对 clubs.tsv','migration/missing.json','缺源资产','基线未收录'])
 for key,fn in [('H','界面切换'),('F2','拍照'),('F3','调试信息'),('F4','开发者导航'),('F6','菜单焦点'),('F7','开发者校准'),('F8','四种平面视角'),('F11','全屏'),('B','音乐'),('N','昼夜'),('Q','互动'),('R','资源'),('Tab','地图'),('G','标注'),('Esc','返回'),('Enter','确认'),('Home/End','阅读'),('PageUp/PageDown','阅读'),('Z/X','3D 行人转镜已停用')]:
    result='通过' if key in ['N','R','Esc','Tab'] else '待验'
    w.writerow(['key:'+key,'GamePanel','Input.java','按键',fn,'无','随场景',result,result,'不适用','快捷键','进入校园后操作','evidence/web/ · evidence/godot/',result,'第一版不提供行人视角' if key in ['F8','Z/X'] else '—'])
 for k,n,web,godot,service,evidence,desc in [
    ('guest','游客登录、南门和自由行走','通过','通过','不适用','web/ · godot/','常规入口'),
    ('mobile','触屏、横竖屏和返回总图','通过','原平台独有','不适用','touch.log','Chromium 触摸模拟'),
    ('profiles','本机账号隔离与重启','待验','待验','不适用','primary.log','桌面窗口测试通过'),
    ('import','旧档导入与重复导入','待验','待验','不适用','transfer.log','测试隔离游客、两个账号、私人日历和共享论坛，未逐端手动复现'),
    ('channels','四账号跨会话、频道与实时回复','待验','待验','通过','cloud-final.log','浏览器已验。游戏双端未全量验收'),
    ('recovery','备份、旧版服务回退、新版恢复','原平台独有','原平台独有','通过','recovery.log','同机临时数据库'),
    ('market','市场发布、搜索、下架和删除','待验','原平台独有','不适用','home-390.png','保留旧本机原型'),
    ('hardware','实体手机和双机互访','待验','待验','待验','touch.log','仅同机模拟'),
    ('stories','全剧情、六枚章和拍照回读','待验','待验','不适用','primary.log','待连续实走'),
    ('editor','编辑、发布、撤权和两端回读','待验','待验','通过','cloud-final.log','服务授权检查通过，完整旅程待验')]:
    w.writerow(['flow:'+k,'入口验收','migration/V1.md','正常启动',n,'见说明','按会话',web,godot,service,'流程','从正常入口复核','evidence/'+evidence,'待验' if '待验' in [web,godot,service] else '通过',desc])
with (base/'migration/catalog.tsv').open('w',encoding='utf-8',newline='') as f:
 w=csv.writer(f,delimiter='\t',lineterminator='\n');w.writerow(['id','title','scene','x','y','sha256'])
 for k,v in d['targets'].items():w.writerow([k,v['title'],v['scene'],v.get('x',''),v.get('y',''),hashlib.sha256(json.dumps(v,sort_keys=True).encode()).hexdigest()])
