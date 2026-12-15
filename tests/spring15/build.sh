set -e
INCLUDE_GAME=build/native/release/DKU-Web-15.zip JOURNAL_NAME=next.jar JOURNAL_OUTPUT=build/spring15 python3 tests/letters/package.py
mv build/spring15/{next,Campus-15}.jar
