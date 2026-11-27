#!/bin/sh
set -eu
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
BT="$SDK/build-tools/35.0.1"
PLATFORM="$SDK/platforms/android-34/android.jar"
VERSION=$(python3 -c 'import xml.etree.ElementTree as E; print(E.parse("AndroidManifest.xml").getroot().attrib["{http://schemas.android.com/apk/res/android}versionName"])')
VLC_INPUT="${LIBVLC_DIR:-third_party/libvlc/audio/extracted}"
VLC_JAR="$VLC_INPUT/classes.jar"
VLC_JNI="$VLC_INPUT/jni/armeabi-v7a"
[ -f "$VLC_JAR" ] || { echo "LibVLC AAR を展開してください" >&2; exit 1; }
mkdir -p build dist
BUILD_ROOT=$(mktemp -d -t plumos-y2-build)
mkdir -p "$BUILD_ROOT/classes" "$BUILD_ROOT/dex" "$BUILD_ROOT/package/lib/armeabi-v7a"
"$BT/aapt2" link --manifest AndroidManifest.xml -I "$PLATFORM" --min-sdk-version 17 --target-sdk-version 17 -o "$BUILD_ROOT/base.apk"
javac -source 8 -target 8 -classpath "$PLATFORM:$VLC_JAR" -d "$BUILD_ROOT/classes" src/com/kroot/y2themes/*.java
"$BT/d8" --min-api 17 --lib "$PLATFORM" --output "$BUILD_ROOT/dex" "$BUILD_ROOT"/classes/com/kroot/y2themes/*.class "$VLC_JAR"
cp "$BUILD_ROOT/base.apk" "$BUILD_ROOT/unaligned.apk"
(cd "$BUILD_ROOT/dex" && zip -q -u ../unaligned.apk classes.dex)
zip -q -u "$BUILD_ROOT/unaligned.apk" assets/themes/*.json
zip -q -u "$BUILD_ROOT/unaligned.apk" assets/skins/winamp/*.png
zip -q -u "$BUILD_ROOT/unaligned.apk" assets/fonts/chicago/* assets/fonts/source-sans/* assets/fonts/heros/*
zip -q -u "$BUILD_ROOT/unaligned.apk" assets/fonts/*.bin assets/fonts/LICENSE_MPLUS_BITMAP.txt assets/fonts/NOTICE.txt
if [ -d assets/licenses/libvlc ]; then zip -q -r "$BUILD_ROOT/unaligned.apk" assets/licenses/libvlc; fi
cp "$VLC_JNI"/*.so "$BUILD_ROOT/package/lib/armeabi-v7a/"
(cd "$BUILD_ROOT/package" && zip -q -r ../unaligned.apk lib)
"$BT/zipalign" -f 4 "$BUILD_ROOT/unaligned.apk" "$BUILD_ROOT/aligned.apk"
if [ -n "${SIGNING_KEYSTORE:-}" ]; then
  : "${SIGNING_STORE_PASSWORD:?Set SIGNING_STORE_PASSWORD for the private signing key}"
  SIGNING_KEY_PASSWORD="${SIGNING_KEY_PASSWORD:-$SIGNING_STORE_PASSWORD}"
  SIGNING_ALIAS="${SIGNING_ALIAS:-y2theme}"
else
  SIGNING_KEYSTORE="build/debug.keystore"
  SIGNING_STORE_PASSWORD="android"
  SIGNING_KEY_PASSWORD="android"
  SIGNING_ALIAS="y2theme"
  if [ ! -f "$SIGNING_KEYSTORE" ]; then
    keytool -genkeypair -noprompt -keystore "$SIGNING_KEYSTORE" -storepass android -keypass android -alias "$SIGNING_ALIAS" -keyalg RSA -keysize 2048 -validity 3650 -dname 'CN=Y2 Theme Player Debug,O=Local Development' >/dev/null 2>&1
  fi
fi
export SIGNING_STORE_PASSWORD SIGNING_KEY_PASSWORD
"$BT/apksigner" sign --ks "$SIGNING_KEYSTORE" --ks-key-alias "$SIGNING_ALIAS" --ks-pass env:SIGNING_STORE_PASSWORD --key-pass env:SIGNING_KEY_PASSWORD --out "dist/Y2ThemePlayer-$VERSION.apk" "$BUILD_ROOT/aligned.apk"
"$BT/apksigner" verify --min-sdk-version 17 "dist/Y2ThemePlayer-$VERSION.apk"
shasum -a 256 "dist/Y2ThemePlayer-$VERSION.apk"
