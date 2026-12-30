#!/bin/sh
# Checks how the app reads the TV's messages. No TV needed. Run ./setup.sh once before this.
set -e
cd "$(dirname "$0")"
J=.tools/jdk; if [ -d $J/Contents/Home ]; then J=$J/Contents/Home; fi
OUT=$(mktemp -d); trap 'rm -rf "$OUT"' EXIT
"$J/bin/javac" -d "$OUT" app/src/local/tvsound/Parse.java tests/local/tvsound/ParseTest.java
"$J/bin/java" -cp "$OUT" local.tvsound.ParseTest
# Every language has the same texts.
names() { sed -n 's/.*name="\([^"]*\)".*/\1/p' "$1" | sort; }
names app/res/values/strings.xml > "$OUT/en"
for d in app/res/values-*; do
  names "$d/strings.xml" > "$OUT/other"
  diff "$OUT/en" "$OUT/other" || { echo "$d has missing or extra texts"; exit 1; }
  echo "$d is complete"
done
