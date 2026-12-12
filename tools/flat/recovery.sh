#!/bin/bash
# Use only disposable data. Start the standalone service, cold-backup, restore to a different path,
# boot the rollback service there and compare the same public data after a second restart.
set -euo pipefail
out="$1"
work="$(mktemp -d)"
port=18088
test -d "$out/Web/runtime"
java="$out/Web/runtime/bin/java"
pid=
stop(){
 if [[ -n "$pid" ]];then kill -TERM "$pid" 2>/dev/null || true; wait "$pid" || true; pid=;fi
}
trap stop EXIT
trial(){
 mkdir -p "$work/$1"
 (cd "$work/$1" && exec "$java" -jar "$out/$2" --server.address=127.0.0.1 --server.port="$port") >"$work/$1.log" 2>&1 &
 pid=$!
 for i in {1..75};do
  kill -0 "$pid" || { tail -15 "$work/$1.log";exit 1; }
  if grep -q 'Started Campus in' "$work/$1.log";then break;fi
  sleep .5
 done
 grep -q 'Started Campus in' "$work/$1.log"
 curl -fsS "http://127.0.0.1:$port/api/official" >"$work/$1.json"
 echo "$1 public objects $(python3 -c 'import json,sys;print(len(json.load(open(sys.argv[1]))))' "$work/$1.json")"
 grep -E 'Successfully (validated|applied)|Current version of schema' "$work/$1.log" | cut -c 100-
 stop
}
trial candidate dku-campus-1.0.0.jar
cp -Rp "$work/candidate/var" "$work/backup"
for s in rollback restore;do
 mkdir -p "$work/$s";cp -Rp "$work/backup" "$work/$s/var"
 cmp "$work/backup/campus.mv.db" "$work/$s/var/campus.mv.db"
done
trial rollback rollback/dku-campus-1.0.0.jar
trial restore dku-campus-1.0.0.jar
python3 - "$work" <<'PY'
import json,sys,pathlib
def records(key):
 return {r['id']:(r['revision'],r['fields']) for r in json.loads((pathlib.Path(sys.argv[1])/(key+'.json')).read_text())}
assert records('candidate')==records('rollback')==records('restore')
print('PASS · cold restore, rollback and restart, exact public IDs, revisions and fields')
PY
