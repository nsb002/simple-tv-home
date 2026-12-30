#!/bin/sh
# Downloads the tools that build and install the app into .tools (about 1 GB on disk).
# Nothing is installed on the computer itself: delete .tools to remove everything.
set -e
cd "$(dirname "$0")"
GOOGLE=https://dl.google.com/android/repository
case "$(uname -s)" in
  Darwin) PT=darwin; BT=macosx; OS=mac;;
  Linux) PT=linux; BT=linux; OS=linux;;
  *) echo "This script needs macOS or Linux (on Windows, use WSL)."; exit 1;;
esac
case "$(uname -m)" in arm64|aarch64) ARCH=aarch64;; *) ARCH=x64;; esac
if [ "$OS$ARCH" = linuxaarch64 ]; then echo "Google has no Android build tools for Linux on ARM."; exit 1; fi

echo "This downloads Google's Android SDK tools and the Eclipse Temurin JDK 17."
echo "Android SDK terms: https://developer.android.com/studio/terms"
printf "Do you accept the terms? Type yes: "; read -r a; [ "$a" = yes ] || exit 1

mkdir -p .tools/sdk/build-tools .tools/sdk/platforms
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
# get <address> <folder>: unpacks an archive's only top folder as <folder>
get() {
  if [ -d "$2" ]; then echo "$2 is already there"; return; fi
  echo "Downloading $2"; rm -rf "$TMP/x"; mkdir "$TMP/x"
  curl -fL --progress-bar -o "$TMP/file" "$1"
  case "$1" in *.zip) unzip -q "$TMP/file" -d "$TMP/x";; *) tar -xzf "$TMP/file" -C "$TMP/x";; esac
  mv "$TMP"/x/* "$2"
}
get $GOOGLE/platform-tools-latest-$PT.zip .tools/platform-tools
get $GOOGLE/build-tools_r34-$BT.zip .tools/sdk/build-tools/34.0.0
get $GOOGLE/platform-30_r03.zip .tools/sdk/platforms/android-30
get https://api.adoptium.net/v3/binary/latest/17/ga/$OS/$ARCH/jdk/hotspot/normal/eclipse .tools/jdk
echo "Done. Next: ./build.sh"
