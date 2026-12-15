"""Verify editable assets, then bundle them with identities and runtime scales."""
from pathlib import Path
import json,struct,zipfile

build=Path('build')
folder=build/'portrait25/glb'
spec=json.loads((build/'native/public/campus.json').read_text())['cast']
target=build/'native/release/DKU-Characters-25.zip'
assert len(spec['people'])==112
with zipfile.ZipFile(target,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=4) as z:
    z.write(build/'cast/roster.tsv','roster.tsv')
    z.writestr('identities.json',json.dumps(spec['people'],ensure_ascii=False,indent=2))
    z.writestr('README.txt',"""DKU Online · 南门群像 25
先打开 players，C000 到 C005 对应青禾、墨宁、榛书、星苒、林越和闻澈。C006 是初代访客。
Blender 里从文件菜单导入 glTF 2.0，使用材质预览查看顶点色，动作编辑器中选择 idle、walk、run 或 wave。
Godot 可将 GLB 放在独立工程内查看骨骼和动画。这里只提供最高可用细节级别，每份模型含一套骨架。
人物待机姿态和手持物动作已烘入独立文件。角色世界身高缩放另列在 identities.json 的 heightScale 字段。
表格中可按模型编号查名称。游戏中的光照、交互、脚步事件和自动切换细节级别由客户端完成。
如需替换游戏模型，请编辑 tools/cast 内的生成器并重新构建。单独修改本包不会改变游戏文件。
""")
    for identity,info in spec['people'].items():
        code=info['code']
        glb=(folder/(code+'.glb')).read_bytes()
        signature,version,length,n=struct.unpack_from('<4sIII',glb)
        assert signature==b'glTF' and version==2 and length==len(glb)
        doc=json.loads(glb[20:20+n])
        cat=info['kind']=='cat'
        assert len(doc['meshes'])==len(doc['skins'])==1
        assert len(doc['skins'][0]['joints'])==(14 if cat else 30)
        assert doc['accessors'][doc['meshes'][0]['primitives'][0]['indices']]['count']==3*max(info['triangles'])
        actions={a['name']:a for a in doc['animations']}
        assert set(actions)==set(spec['catClips' if cat else 'clips'])
        if not cat and info['style'][7] in ('BOOK','PORTFOLIO','NOTES','TABLET','LAPTOP'):
            assert any(doc['nodes'][v['target']['node']]['name']=='HandL' for v in actions['idle']['channels'])
        suffix='-'+identity if info['kind']=='player' else ''
        z.writestr(info['kind']+'s/'+code+suffix+'.glb',glb)
with zipfile.ZipFile(target) as z:
    assert z.testzip() is None
    assert len([p for p in z.namelist() if p.endswith('.glb')])==112
print("PASS 112 standalone GLB files, identities, rig sizes, max LOD, gestures and hand constraints")
