#!/bin/bash
set -eu
cd -- "$(dirname -- "$0")"

java_cmd=java
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    java_cmd="$JAVA_HOME/bin/java"
fi
if ! "$java_cmd" -version >/dev/null 2>&1; then
    echo "Java 17 or newer is required. Install a JDK to run the source version."
    exit 1
fi

if [ -f DKU-Online.jar ]; then
    exec "$java_cmd" -jar DKU-Online.jar
elif [ -f dist/DKU-Online.jar ]; then
    exec "$java_cmd" -jar dist/DKU-Online.jar
elif [ -f tools/Build.java ]; then
    exec "$java_cmd" tools/Build.java --run
else
    echo "DKU-Online.jar is missing. Extract the complete download and try again."
    exit 1
fi
