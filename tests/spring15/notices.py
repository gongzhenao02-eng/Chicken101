import sys,tempfile
from pathlib import Path
sys.path.insert(0,'tests/letters')
import demo
demo.JAR=Path('build/spring15/Campus-15.jar').resolve()
with tempfile.TemporaryDirectory() as tmp:
    d=demo.Demo(Path(tmp)/'db')
    try:
        d.start();d.users();d.seed();d.stop()
        d.start();d.users();d.seed();d.checks()
    finally:d.stop()
