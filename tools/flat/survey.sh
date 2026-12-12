#!/bin/bash
# Run from a real macOS login session. Every capture uses a temporary home.
set -euo pipefail
cd "$(dirname "$0")/../.."
src="$1"; dest="$2"; app="$3"; size="${4:-1200}"
build="$(mktemp -d)"
test "$size" = 1200 || test "$size" = 1920
h=760
if [ "$size" = 1920 ];then h=1080;fi
sed "s/W = 1200, H = 760/W = $size, H = $h/" "$src/tools/CampusWalkSurvey.java" >"$build/CampusWalkSurvey.java"
mkdir -p "$build/classes" "$dest"
javac --release 17 -encoding UTF-8 -cp "$src/dist/DKU-Online.jar" -d "$build/classes" "$build/CampusWalkSurvey.java"
echo 'Premain-Class: CampusWalkSurvey' >"$build/agent.mf"
jar cfm "$build/survey.jar" "$build/agent.mf" -C "$build/classes" .
cd "$build"
if [[ "$app" == *.jar ]];then
 java -Xmx1400m -Duser.home="$build" -Dsun.java2d.uiScale=1 "-javaagent:$build/survey.jar=$dest" -jar "$app"
else
 JAVA_TOOL_OPTIONS="-Duser.home=$build -Dsun.java2d.uiScale=1 -javaagent:$build/survey.jar=$dest" "$app/Contents/MacOS/DKU Online 2.5D"
fi
