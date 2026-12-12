#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
out="${1:-$PWD/build/flat/release}"
mkdir -p "$out"
jpackage --type app-image --input build/flat/game --main-jar DKU-Online.jar --main-class Desktop25 --name 'DKU Online 2.5D' --mac-package-identifier org.chicken101.dkuonline.v1 --app-version 1.0.0 --dest "$out" --add-modules java.instrument,java.desktop,java.net.http,jdk.httpserver,jdk.jfr,jdk.crypto.ec,jdk.charsets,jdk.localedata,java.logging,java.management,java.naming --java-options '-Xmx1400m'
