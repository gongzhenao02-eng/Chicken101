"""Bundle a completely offline review copy of the game captures.

Usage: python3 tools/native/exhibit.py FRAME_FOLDER V32_PAVILION_PNG album.html
The 24 WebPs are created by capture_garden.gd at 1440 x 900. The previous
summer daytime PNG can also be found in the review gallery, 05-Compare.
"""
import argparse
import base64
import json
from pathlib import Path
import re

from PIL import Image

HERE = Path(__file__).resolve().parent


def read_image(path, mime):
    with Image.open(path) as image:
        if image.size != (1440, 900) or image.format != mime.upper():
            raise ValueError(f'Expected 1440x900 {mime} at {path}')
        image.verify()
    data = base64.b64encode(path.read_bytes()).decode('ascii')
    return f'data:image/{mime};base64,{data}'


def build(folder, previous):
    deck = json.loads((HERE.parents[1] / 'shared/campus/lookouts.json').read_text(encoding='utf-8'))
    shots = [{key: item[key] for key in ('title', 'note')} for item in deck]
    script = (HERE / 'capture_garden.gd').read_text(encoding='utf-8')

    def sequence(name):
        match = re.search(r'var\s+' + name + r'\s*=\s*(\[[^\]]+\])', script)
        if not match:
            raise ValueError(f'Missing {name} in capture_garden.gd')
        seq = json.loads(match[1])
        if len(seq) != len(shots):
            raise ValueError('Capture metadata and views have different lengths')
        return seq

    names = [f'{n:02d}' for n in range(1, 17)]
    names += [f'{prefix}{n}' for prefix in ('court', 'lake') for n in range(4)]
    if len(shots) != 16:
        raise ValueError('This album uses the 16 views from V33')
    files = {name: read_image(folder / (name + '.webp'), 'webp') for name in names}
    files['before'] = read_image(previous, 'png')
    payload = dict(shots=shots, weather=sequence('seasons'), lighting=sequence('lights'), files=files)
    text = json.dumps(payload, ensure_ascii=False, separators=(',', ':')).replace('</', '<\\/')
    return (HERE / 'exhibit.html').read_text(encoding='utf-8').replace('__BOOK__', text)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('folder', type=Path)
    parser.add_argument('previous', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    if args.output.suffix.lower() != '.html':
        parser.error('Provide an HTML output path')
    args.output.write_text(build(args.folder, args.previous), encoding='utf-8')
