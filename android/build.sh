#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:?Set ANDROID_HOME}"
bt="$sdk/build-tools/33.0.0"
jar="$sdk/platforms/android-33/android.jar"
keys="${ZEBRA_KEY_DIR:-$HOME/.local/share/zebra-label-print}"
mkdir -p ../dist
reader=../dist/core.jar
if [ ! -f "$reader" ]; then
 curl -fsSL https://repo.maven.apache.org/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar -o "$reader"
fi
echo "8d8064c1636fdaef7189dd9055c7d59950a8940a12f2293956446ec3c109fd82  $reader" | sha256sum -c -
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
mkdir "$out/classes"
"$bt/aapt" package -f -M AndroidManifest.xml -S res -A ../labels -I "$jar" -F "$out/app.apk"
javac -encoding UTF-8 --release 8 -cp "$jar:$reader" -d "$out/classes" *.java
"$bt/d8" --release --min-api 26 --lib "$jar" --output "$out" "$out"/classes/app/zebralabelprint/mobile/*.class "$reader"
(cd "$out" && zip -q app.apk classes.dex)
"$bt/zipalign" -f 4 "$out/app.apk" "$out/aligned.apk"
umask 077
mkdir -p "$keys"
if [[ ! -e "$keys/android.p12" ]]; then
 openssl rand -hex 32 > "$keys/android.pass"
 keytool -genkeypair -keystore "$keys/android.p12" -storetype PKCS12 -alias labelprint -storepass:file "$keys/android.pass" -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Zebra Label Print"
fi
"$bt/apksigner" sign --ks "$keys/android.p12" --ks-pass "file:$keys/android.pass" --out ../dist/ZebraLabelPrint.apk "$out/aligned.apk"
"$bt/apksigner" verify --verbose ../dist/ZebraLabelPrint.apk
# Publish this alongside the signed APK in each release, including Windows-only releases.
sed -n 's/.*android:versionCode="\([0-9]*\)" android:versionName="\([0-9.]*\)".*/\1 \2/p' AndroidManifest.xml > ../dist/android-version.txt
test -s ../dist/android-version.txt
