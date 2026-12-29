#!/bin/bash
# Builds and tests Raydial without Gradle or the Android SDK. Ubuntu 22.04+:
#   sudo apt install openjdk-17-jdk-headless aapt apksigner dalvik-exchange zipalign libandroid-23-java
# Release signing: KEYSTORE=/path/to/key.jks KEYSTORE_PASS=... bash build.sh
set -euo pipefail
cd "$(dirname "$0")"
SDK=/usr/lib/android-sdk/platforms/android-23/android.jar
PKG=io/github/adentxxx/raydial
rm -rf out; mkdir -p out/gen out/classes out/test

# 1. Logic tests run on the computer, no device needed
javac -nowarn -d out/test app/src/$PKG/{Ui,Item,Painter,Glow,Squircle,Rays,Defaults}.java test/UiTest.java
java -cp out/test io.github.adentxxx.raydial.UiTest

# 2. APK
aapt package -f -m -J out/gen -M app/AndroidManifest.xml -S app/res -I "$SDK"
javac -nowarn -Xlint:-options -source 8 -target 8 -bootclasspath "$SDK" -d out/classes app/src/$PKG/*.java out/gen/$PKG/R.java
dalvik-exchange --dex --min-sdk-version=26 --output=out/classes.dex out/classes
rm -rf out/assets; cp -r app/assets out/assets; mkdir -p out/assets/licenses; cp app/licenses/* out/assets/licenses/
aapt package -f -0 arsc -0 wav -M app/AndroidManifest.xml -S app/res -A out/assets -I "$SDK" -F out/unsigned.apk
(cd out && aapt add unsigned.apk classes.dex >/dev/null)
zipalign -f 4 out/unsigned.apk out/aligned.apk

# 3. Signature: your release key, or a throwaway debug key created on the spot
if [ -n "${KEYSTORE:-}" ]; then
  apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYSTORE_PASS --out out/raydial.apk out/aligned.apk
else
  [ -f debug.jks ] || keytool -genkeypair -keystore debug.jks -storepass android -alias debug -keyalg RSA -keysize 2048 -validity 10000 -dname CN=Debug 2>/dev/null
  echo "Signing with a debug key: this build cannot update an official release."
  apksigner sign --ks debug.jks --ks-pass pass:android --out out/raydial.apk out/aligned.apk
fi
apksigner verify --min-sdk-version 26 out/raydial.apk
rm -f out/raydial.apk.idsig
echo "Done: out/raydial.apk ($(stat -c %s out/raydial.apk) bytes)"
