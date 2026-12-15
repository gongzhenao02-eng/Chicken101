"""Independent parser for the exported RFC 5545 subset, including line folding."""
from datetime import datetime
import json,re,subprocess
def parse(raw):
    physical=raw.split(b'\r\n')
    assert not physical[-1] and all(0<len(x)<=75 and b'\n' not in x and b'\r' not in x for x in physical[:-1])
    logical=[]
    for line in physical[:-1]:
        line=line.decode()
        if line.startswith(' '):logical[-1]+=line[1:]
        else:logical.append(line)
    assert logical[0]=='BEGIN:VCALENDAR' and logical[-1]=='END:VCALENDAR'
    events=[]
    current=None
    for line in logical[1:-1]:
        k,s=line.split(':',1)
        if k=='BEGIN':
            assert s=='VEVENT' and current is None
            current={}
        elif k=='END':
            assert s=='VEVENT' and current is not None
            events.append(current);current=None
        elif current is not None:
            assert k not in current
            if k.startswith('DT'):
                datetime.strptime(s,'%Y%m%d' if ';VALUE=DATE' in k else '%Y%m%dT%H%M%SZ')
            current[k]=re.sub(r'\\([n,;\\])',lambda m:'\n' if m[1]=='n' else m[1],s)
    assert current is None
    return events
title='📖 图书馆, 借书;反斜杠\\\n' * 14
a=dict(target_key='e:34',revision=8,starts_at='2028-02-29T23:30:00+08:00',ends_at='2028-03-01T00:00:00+08:00',title=title,note='SECRET',place='图书馆',gate='东门')
b=dict(a,target_key='p:31',starts_at='2028-02-29T00:00:00+08:00',all_day=True)
def export(rows):
    code='import {calendarText} from "./server/src/main/resources/static/journal/ical.js";process.stdout.write(calendarText('+json.dumps(rows)+',23));'
    raw=subprocess.check_output(['node','--input-type=module','-e',code])
    assert b'SECRET' not in raw
    return parse(raw)
x,y=export([a,b])
assert x['SUMMARY']==title and x['DTSTART']=='20280229T153000Z' and x['DTEND']=='20280229T160000Z'
assert y['DTSTART;VALUE=DATE']=='20280229' and y['DTEND;VALUE=DATE']=='20280301'
z,=export([dict(a,cancelled=True,revision=9)])
assert z['SEQUENCE']=='9' and z['STATUS']=='CANCELLED' and x['UID']==z['UID']!=y['UID']
print('PASS ics parse, 75 octets, escaping, emoji, local midnight, leap day, exclusive end, UID, cancellation, privacy')
