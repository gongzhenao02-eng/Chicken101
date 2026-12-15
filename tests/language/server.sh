#!/usr/bin/env bash
# Use the Maven package only for dependency jars. Compile all current server sources afresh.
set -euo pipefail
cd "$(dirname "$0")/../.."
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
unzip -q server/target/dku-campus-1.0.0.jar 'BOOT-INF/lib/*' -d "$tmp"
cp="$(printf '%s:' "$tmp"/BOOT-INF/lib/*.jar)server/src/main/resources:$tmp/classes"
mkdir -p "$tmp/classes"
mapfile -t sources < <(find server/src/main/java -name '*.java' | sort)
java -m jdk.compiler/com.sun.tools.javac.Main -proc:none -parameters -encoding UTF-8 -d "$tmp/classes" -cp "$cp" "${sources[@]}" tests/language/LocaleAccount.java
java -cp "$cp" campus.LocaleAccount
