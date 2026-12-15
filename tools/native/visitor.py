"""Read a DKU25-1 visitor archive only. Never extract ZIP paths or open a live profile."""
import argparse
import hashlib
import json
import math
import os
import re
import tempfile
import zipfile
from pathlib import Path

ROOT=Path(__file__).resolve().parents[2]
PACK=ROOT/'build/native/public'
LIMIT=8*1024*1024

def require(ok, message):
    if not ok:
        raise ValueError(message)

def properties(raw):
    # Java Properties.store(OutputStream) emits escaped ISO-8859-1 and '='.
    # Reject ambiguous/unsupported syntax instead of guessing.
    def decode(s):
        def unescape(m):
            c=m.group(1)
            if c.startswith('u'):
                return chr(int(c[1:],16))
            return {'n':'\n','r':'\r','t':'\t','f':'\f'}.get(c,c)
        require(not re.search(r'(?<!\\)\\u(?![\da-fA-F]{4})',s),'unicode escape')
        text=re.sub(r'\\(u[0-9a-fA-F]{4}|.)',unescape,s)
        return text.encode('utf-16','surrogatepass').decode('utf-16')
    result={}
    for line in raw.decode('latin-1').split('\n'):
        line=line.rstrip('\r')
        if not line.strip() or line.lstrip().startswith(('#','!')):
            continue
        require(len(line)<1000000 and not (len(line)-len(line.rstrip('\\')))%2,'continuation')
        match=re.fullmatch(r'((?:\\.|[^\\=])+?)=(.*)',line)
        require(match,'expected Properties.store output')
        key,value=map(decode,match.groups())
        require(key not in result,'duplicate property')
        result[key]=value
    return result

def convert(path):
    require(path.stat().st_size<=3*LIMIT,'archive size')
    original=hashlib.sha256(path.read_bytes()).hexdigest()
    entries={}
    with zipfile.ZipFile(path) as z:
        for item in z.infolist():
            name=item.filename
            require(name in ('manifest.properties','save.properties','companion.properties') and name not in entries,'unexpected or duplicate path')
            require(item.file_size<=LIMIT and item.compress_type in (0,8) and not item.flag_bits&1,'entry')
            with z.open(item) as stream:
                raw=stream.read(LIMIT+1)
                require(len(raw)<=LIMIT and len(raw)==item.file_size,'size')
                entries[name]=raw
    meta=properties(entries.pop('manifest.properties'))
    require(meta.get('format')=='DKU25-1' and meta.get('role')=='VISITOR','visitor only')
    require(set(meta)==set(entries)|{'role','format'} and entries,'archive manifest')
    for key,b in entries.items():
        require(hashlib.sha256(b).hexdigest()==meta[key],'hash mismatch')
    d=json.loads((PACK/'campus.json').read_text())
    m=properties(entries.get('save.properties',b''))
    j=properties(entries.get('companion.properties',b''))
    if 'save.properties' in entries:
        require(m.get('mapVersion')=='dku-registered-model-v36','map version')
        require(set(m)<=set('mapVersion avatar x y zoom night musicMuted residenceCourtyards explored places'.split()),'unsupported map fields')
    if 'companion.properties' in entries:
        require(j.get('role')=='VISITOR' and j.get('schemaVersion')=='1','journal version or owner')
    for record,key in [(m,'night'),(m,'musicMuted'),(j,'reduceMotion')]:
        require(record.get(key,'false') in ('true','false'),key)
    door=j.get('door','')
    scene='campus'
    if door:
        door=d.get('doorAliases',{}).get(door,door)
        found=next((t for t in d['doors'] if t['id']==door),None)
        require(found,'unknown entrance')
        scene=found['scene']
    point=j if door else (m or d['spawn'])
    x,y=float(point['x']),float(point['y'])
    area=d['scenes'][scene]
    require(math.isfinite(x+y) and 0<=x<=area['w']-1 and 0<=y<=area['h']-1,'bounds')
    if scene=='campus':
        require(x<=d['bounds'][0] and y<=d['bounds'][1],'outside map')
    bits=(PACK/(scene+'.stand')).read_bytes()
    i=math.floor(y+.5)*area['w']+math.floor(x+.5)
    require(bits[i>>3]&(1<<(i&7)),'blocked landing')
    if door and found.get('replacement'):
        door=found['replacement']
        pt=next(t['inside'] for t in d['doors'] if t['id']==door)
        x,y=pt['x'],pt['y']
    avatar=m.get('avatar','01-qinghe')
    skipped=[]
    require(avatar in d['avatars'],'avatar')
    saved,plans,stamps=[],[],[]
    for key,val in sorted(j.items()):
        if key.startswith('favorite.'):
            item=key[9:]
            item=d.get('doorAliases',{}).get(item,d['aliases'].get(item,item))
            require(item in d['targets'],'unresolved favorite')
            if item not in saved:
                saved.append(item)
            if val:
                plans.append(d['targets'][item]['title']+' · '+val)
        elif key.startswith('stamp.') and key.endswith('.earned'):
            stamp=key[6:-7]
            require(stamp in d['stamps'],'stamp')
            stamps.append(stamp)
        elif key.startswith('plan.') and key.endswith('.title'):
            prefix=key[:-5]
            plans.append(' '.join(j.get(prefix+k,'') for k in ['date','start','title','location','note']).strip())
    require(all(len(a)<=500 for a in (plans,stamps,saved)) and all(len(v.encode('utf-16-le'))<=1024 for v in plans),'text limit')
    require(hashlib.sha256(path.read_bytes()).hexdigest()==original,'input changed')
    target=dict(version=2,owner='guest',scene=scene,x=x,y=y,last=door,avatar=avatar,lang='zh',
                sky=2 if m.get('night')=='true' else 0,zoom=1,view=0,quiet=j.get('reduceMotion')=='true',
                music=m.get('musicMuted')=='false',marker='',saved=saved,seen=[],progress=[],plans=plans,stamps=stamps)
    info=dict(sha256=original,scene=scene,avatar=avatar,bookmarks=len(saved),notesAndPlans=len(plans),stamps=len(stamps),
              omitted=skipped+['quest state, discovery flags, photos, reminders, plan metadata, freeform stamp notes, UI scale, zoom'])
    return target,info

def write_copy(dest,target):
    payload=(json.dumps(target,ensure_ascii=False,sort_keys=True)+'\n').encode()
    require(len(payload)<=2000000,'output size')
    if dest.exists():
        require(not dest.is_symlink() and dest.read_bytes()==payload,'conflict: use an unused destination')
        return 'unchanged'
    with tempfile.NamedTemporaryFile(dir=dest.parent,delete=False) as tmp:
        tmp.write(payload)
        tmp.flush()
        os.fsync(tmp.fileno())
    try:
        os.link(tmp.name,dest)
    finally:
        os.unlink(tmp.name)
    return 'created'

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('archive',type=Path)
    parser.add_argument('--copy',type=Path)
    args=parser.parse_args()
    save,summary=convert(args.archive)
    print(json.dumps(summary,ensure_ascii=False,indent=2))
    if args.copy:
        print(write_copy(args.copy,save))
