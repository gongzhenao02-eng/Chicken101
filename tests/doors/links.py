"""Exercise the original Campus Letters guest links using this candidate's JAR."""
from pathlib import Path
import sys,runpy
sys.path.insert(0,'tests/letters')
import demo,capture
demo.JAR=Path('build/doors/DKU-Journal-06.jar').resolve()
capture.out=Path('build/doors/shots')
capture.out.mkdir(parents=True,exist_ok=True)
runpy.run_path('tests/letters/links.py',run_name='__main__')
