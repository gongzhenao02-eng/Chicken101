from pathlib import Path
import sys,tempfile,subprocess,shutil,os
sys.path.insert(0,'tests/letters')
import demo
demo.JAR=Path('build/journey/DKU-Journal-09.jar').resolve()
with tempfile.TemporaryDirectory() as tmp:
    d=demo.Demo(Path(tmp)/'db')
    try:
        d.start()
        d.guest.post('register',dict(username='demo-reader',nickname='Reader',password=d.state['secret']))
        shutil.copy('tests/journey/app.gd','build/native/app/check-app.gd')
        subprocess.run(['godot','--headless','--path','build/native/app','-s','check-app.gd'],timeout=64,check=True,
            env=dict(os.environ,TEST_ORIGIN=d.origin,TEST_PASS=d.state['secret'],HOME=tmp,XDG_DATA_HOME=tmp,XDG_CONFIG_HOME=tmp))
    finally:d.stop()
