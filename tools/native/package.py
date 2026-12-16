"""Make clean candidate distributions, separately from the working defaults."""
from pathlib import Path
import json,zipfile,shutil,os,subprocess
os.chdir(Path(__file__).resolve().parents[2])
r=Path('build/native')
web=Path('dku-online')
release=r/'release'
release.mkdir(exist_ok=True)
files=json.loads((r/'static.json').read_text())['files']
def archive(name,entries):
    with zipfile.ZipFile(release/name,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=4) as z:
        for file,path in sorted(entries.items()):
            assert not file.is_absolute() and '..' not in file.parts
            assert path.is_file() and not path.is_symlink(),path
            assert path.suffix not in ('.jar','.java','.class')
            if path.suffix in ('.js','.mjs','.html','.gd'):
                text=path.read_text()
                assert not any(v in text for v in ('FrameHost','application/x-dku-frame','/frame?','fetch(\'./frame\'')),file
            z.write(path,str(file))
webpaths={}
for file in subprocess.check_output(['git','ls-files','dku-online'],text=True).splitlines():
    path=Path(file)
    key=path.relative_to(web)
    if (len(key.parts)==1 or key.parts[0] in ('assets','design','forum','vendor')) and path.suffix.lower() in ('.js','.html','.css','.jpg','.png','.svg','.webp','.glb','.json','.txt','.woff2') and path.name not in ('walk.html','walk.js'):
        webpaths[key]=path
for key in [*files,'sw.js']:
    path=(web/'native'/key).resolve().relative_to(web.resolve())
    webpaths[path]=web/path
redirect=r/'walk.html'
redirect.write_text('<!doctype html><meta charset=utf-8><title>DKU Online</title><a href="./native/">Water Court</a><script>location.replace("./native/"+location.search+location.hash)</script>')
webpaths[Path('walk.html')]=redirect
manifest=r/'campus-files.json'
manifest.write_text(json.dumps(sorted(p.as_posix() for p in webpaths)))
webpaths[Path('campus-files.json')]=manifest
for launcher in ('Start-DKU.cjs','Start-DKU.txt'):
    webpaths[Path(launcher)]=Path('tools/native')/launcher
archive('DKU-Web-26.zip',webpaths)
app=r/'app'
clean=r/'desktop'
clean.mkdir(exist_ok=True)
paths={}
for p in [*Path('godot/native').iterdir(),Path('godot/fieldbook.gd'),Path('godot/journal_data.gd'),Path('godot/journal.tres'),app/'campus.bin']:
    if p.suffix in ('.tscn','.gd','.tres','.cfg','.godot','.bin','.gdshader'):
        paths[Path(p.name)]=app/p.name
for key in [*json.loads((app/'pack/campus.json').read_text())['assets'],'campus.json']:
    dest=key+'.bytes' if key.endswith(('.png','.wav','.bin')) else key
    paths[Path('pack')/dest]=app/'pack'/key
for name in ('CampusUI.otf.bytes','OFL.txt'):
    paths[Path('pack')/name]=app/'pack'/name
for k,p in paths.items():
    (clean/k).parent.mkdir(exist_ok=True,parents=True)
    shutil.copyfile(p,clean/k)
archive('DKU-Godot-26-project.zip',{k:clean/k for k in paths})
print('Clean candidate archives:',len(webpaths),'web files,',len(paths),'desktop project files')
