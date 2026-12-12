#!/bin/bash
set -eu
jlink --add-modules java.se,jdk.unsupported,jdk.zipfs,java.instrument,java.desktop,java.net.http,jdk.httpserver,jdk.jfr,jdk.crypto.ec,jdk.charsets,jdk.localedata,java.logging,java.management,java.naming --strip-debug --no-header-files --no-man-pages --output "$1"
