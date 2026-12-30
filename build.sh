#!/bin/sh
# Builds simple-tv-home.apk. Run ./setup.sh once before this.
set -e
cd "$(dirname "$0")"
T="$PWD/.tools"; BT="$T/sdk/build-tools/34.0.0"; JAR="$T/sdk/platforms/android-30/android.jar"
[ -f "$JAR" ] || { echo "The build tools are missing. Run ./setup.sh first."; exit 1; }
if [ -d "$T/jdk/Contents/Home" ]; then export JAVA_HOME="$T/jdk/Contents/Home"; else export JAVA_HOME="$T/jdk"; fi
export PATH="$JAVA_HOME/bin:$PATH"
OUT="$PWD/build"; rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/gen"
"$BT/aapt2" compile --dir app/res -o "$OUT/res.zip"
"$BT/aapt2" link --manifest app/AndroidManifest.xml -I "$JAR" --java "$OUT/gen" -o "$OUT/base.apk" "$OUT/res.zip"
javac -Xlint:-options -source 8 -target 8 -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" -d "$OUT/classes" \
  app/src/local/tvsound/*.java "$OUT/gen/local/tvsound/R.java"
"$BT/d8" --release --min-api 30 --lib "$JAR" --output "$OUT" "$OUT"/classes/local/tvsound/*.class
(cd "$OUT" && zip -q base.apk classes.dex)
"$BT/zipalign" -f 4 "$OUT/base.apk" "$OUT/aligned.apk"
# Android only accepts updates signed with the same key, so keep signing.keystore.
# It stays on your computer: .gitignore leaves it out. The password below is no secret,
# the file is: whoever has it can make updates that your TV accepts.
[ -f signing.keystore ] || keytool -genkeypair -keystore signing.keystore -alias tv -storepass tvsound -keypass tvsound \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Simple TV Home" 2>/dev/null
"$BT/apksigner" sign --ks signing.keystore --ks-pass pass:tvsound --out simple-tv-home.apk "$OUT/aligned.apk"
"$BT/apksigner" verify simple-tv-home.apk
rm -rf "$OUT" simple-tv-home.apk.idsig
ls -l simple-tv-home.apk
