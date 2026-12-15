set -eu
JOURNAL_OUTPUT=build/pond JOURNAL_NAME=new.jar python3 tests/letters/package.py
mv build/pond/new.jar build/pond/Campus-26.jar
