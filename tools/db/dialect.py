"""Generate the PG sibling migrations without modifying any H2 migration."""
import sys,re,pathlib
db=pathlib.Path('server/src/main/resources/db')
for src in sorted((db/'migration').glob('V*.sql')):
    dst=db/'postgres'/src.name
    body=re.sub(r'\bblob\b','bytea',src.read_text(),flags=re.I)
    body=re.sub(r'\bclob\b','text',body,flags=re.I)
    if src.name.startswith('V1__'):
        body+="\ncreate function locate(text,text) returns integer language sql immutable strict as 'select strpos($2,$1)';\n"
    if '--check' in sys.argv:assert dst.read_text()==body,dst
    else:dst.write_text(body)
