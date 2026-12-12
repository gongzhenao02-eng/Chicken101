from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED
from shutil import copy2
target=Path('build/flat')
classes=target/'classes'
def skip(k):
    return k.endswith(('.glb','viewer.js')) or k.startswith(('dku-online/vendor/','dku-online/pack/'))
with ZipFile('dist/DKU-Online.jar') as old,ZipFile(target/'game/DKU-Online.jar','w',ZIP_DEFLATED) as jar:
    for name in old.namelist():
        if skip(name) or (classes/name).is_file():continue
        data=old.read(name)
        if name=='META-INF/MANIFEST.MF':data=data.replace(b'Main-Class: Main',b'Main-Class: Desktop25')
        jar.writestr(name,data)
    for f in sorted(classes.glob('*.class')):jar.write(f,f.name)
for f in Path('dku-online').rglob('*'):
    if f.is_file() and not skip(str(f)):
        dest=target/'site'/f.relative_to('dku-online');dest.parent.mkdir(parents=True,exist_ok=True);copy2(f,dest)
