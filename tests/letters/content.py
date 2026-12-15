import json
from pathlib import Path
pack=json.loads(Path('dku-online/native/pack/campus.json').read_text())
assert 'letters' in pack,'Missing offline letters in the installed campus package'
book=pack['letters']
assert book['version']==1
assert [x['slug'] for x in book['guides']]==['guide.south','guide.study','guide.organizer']
for item in book['guides']:
    assert item['source']=='product' and item['version']==1
    assert not set(item)&{'seen','published_at','needs_ack','event_id'}
    for field in ['title','summary','body','alt','tag']:
        pair=pack['words'][item['slug']+'.'+field]
        assert all(pair) and pair[0]!=pair[1]
    for a in item['actions']:
        assert len(pack['words'][a['label']])==2
        if a['type']=='target':assert a['id'] in pack['targets']
assert book['guides'][0]['actions'][0]['id']=='door:library-east-1ujcrvu'
assert 'letters.png' in pack['assets'] and pack['assets']['letters.png']['bytes']<=5500000
assert len(set(book['art']))==6
print('PASS 3 permanent guides, 6 distinct plates, 6 bilingual actions, stable IDs, no demo inbox records')
