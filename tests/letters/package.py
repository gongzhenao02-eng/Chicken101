"""Rebuild from source against the dependency layers of an existing Maven boot jar."""
from pathlib import Path
import os,subprocess,zipfile,tempfile
root=Path(os.environ.get('JOURNAL_OUTPUT','build/letters'))
root.mkdir(parents=True,exist_ok=True)
with tempfile.TemporaryDirectory() as tmp,zipfile.ZipFile('server/target/dku-campus-1.0.0.jar') as base:
    cp=[]
    for name in base.namelist():
        if name.startswith('BOOT-INF/lib/') and name.endswith('.jar'):
            cp.append(base.extract(name,tmp))
    out=Path(tmp)/'classes'
    out.mkdir()
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-proc:none','-parameters','-encoding','UTF-8','-d',out,'-cp',os.pathsep.join(cp),*sorted(Path('server/src/main/java').rglob('*.java'))],check=True)
    with zipfile.ZipFile(root/os.environ.get('JOURNAL_NAME','DKU-Journal-04.jar'),'w',zipfile.ZIP_DEFLATED) as z:
        z.writestr("BOOT-INF/classes/",b"")
        for directory in ("db","db/migration","geometry","static","META-INF","campus","static/journal","static/journal/language","static/journal/design"):
            z.writestr("BOOT-INF/classes/"+directory+"/",b"")
        for f in base.infolist():
            if not f.filename.startswith('BOOT-INF/classes/'):
                z.writestr(f,base.read(f))
        for folder in (out,Path('server/src/main/resources')):
            for f in folder.rglob('*'):
                if f.is_file():z.write(f,'BOOT-INF/classes/'+f.relative_to(folder).as_posix())
        for f in Path('images').rglob('*'):
            if f.is_file() and (f.parent==Path('images') and f.suffix=='.png' or f.parent==Path('images/player-selection') and (f.suffix=='.png' or f.name=='south-gate.jpg')):
                z.write(f,'BOOT-INF/classes/static/journal/img/'+f.relative_to('images').as_posix())
        for f in Path('shared/cast/portraits').iterdir():
            z.write(f,'BOOT-INF/classes/static/journal/img/cast/'+f.name)
        for f in Path('dku-online/design').iterdir():
            if f.stem in ('words','static-labels','language','watercourt','book','leaf','letters','postmark'):
                z.write(f,'BOOT-INF/classes/static/journal/language/'+f.name)
print('Rebuilt',root/os.environ.get('JOURNAL_NAME','DKU-Journal-04.jar'))
