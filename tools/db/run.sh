#!/usr/bin/env bash
set -euo pipefail
umask 077
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
unzip -q server/target/dku-campus-1.0.0.jar 'BOOT-INF/lib/*' -d "$tmp"
cp="$(printf '%s:' "$tmp"/BOOT-INF/lib/*.jar)server/src/main/resources:$tmp"
java -m jdk.compiler/com.sun.tools.javac.Main -proc:none -parameters -encoding UTF-8 -d "$tmp" -cp "$cp" tools/db/Transfer.java
if [[ ${1:-} == check ]]; then
  unset DKU_DB_PASSWORD
  java -cp "$cp" campus.Transfer drill "$tmp/snapshot" "$tmp/source"
  if [[ ${2:-} == postgres ]];then java -cp "$cp" campus.Transfer pgtest "$tmp/snapshot";fi
  echo bad >> "$tmp/snapshot"
  if java -cp "$cp" campus.Transfer restore "$tmp/snapshot" "$tmp/invalid" 2>"$tmp/err";then exit 1;fi
  grep -q 'backup checksum' "$tmp/err"
  echo 'PASS corrupt snapshot rejected'
else
  java -cp "$cp" campus.Transfer "$@"
fi
