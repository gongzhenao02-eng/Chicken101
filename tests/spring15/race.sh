#!/usr/bin/env bash
set -euo pipefail
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
unzip -q server/target/dku-campus-1.0.0.jar 'BOOT-INF/lib/*' -d "$tmp"
cp="$(printf '%s:' "$tmp"/BOOT-INF/lib/*.jar)server/src/main/resources:$tmp/classes"
mkdir "$tmp/classes"
java -m jdk.compiler/com.sun.tools.javac.Main -proc:none -parameters -encoding UTF-8 -d "$tmp/classes" -cp "$cp" server/src/main/java/campus/*.java tests/spring15/QueueRace.java
java -cp "$cp" campus.QueueRace
