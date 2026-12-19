set -e
export HOME=$(mktemp -d)
out=build/spring15/classes
mkdir -p "$out"
java -m jdk.compiler/com.sun.tools.javac.Main -d "$out" -encoding UTF-8 desktop/src/*.java tests/{StudySpacesTest,ResourceDirectoryTest,GuideImageDisplayTest}.java
for t in StudySpacesTest ResourceDirectoryTest GuideImageDisplayTest;do java -Xmx550m -Djava.awt.headless=true -Duser.home="$HOME" -cp "$out:." "$t";done
