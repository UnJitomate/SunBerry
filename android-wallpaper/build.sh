#!/bin/sh
# Builds tomato-wallpaper.apk without Gradle.
# Needs: javac, aapt2, zipalign, apksigner, keytool (present), plus
#   android.jar   (apt: android-sdk-platform-23  -> /usr/lib/android-sdk/platforms/android-23)
#   dx            (apt: dalvik-exchange)
set -e
cd "$(dirname "$0")"
ANDROID_JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
OUT=build
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/gen" "$OUT/dex"

python3 -I tools/gen_geometry.py ../tomato-logo.svg src/org/tomato/wallpaper/Geometry.java 2>/dev/null

aapt2 compile --dir res -o "$OUT/res.zip"
aapt2 link -o "$OUT/unsigned.apk" -I "$ANDROID_JAR" --manifest AndroidManifest.xml \
    --java "$OUT/gen" --min-sdk-version 23 --target-sdk-version 35 "$OUT/res.zip"

javac -nowarn -source 8 -target 8 -Xlint:-options -bootclasspath "$ANDROID_JAR" -classpath "$ANDROID_JAR" \
    -sourcepath stubs -implicit:none -d "$OUT/classes" $(find src "$OUT/gen" -name '*.java')

DX=$(command -v dx || command -v dalvik-exchange)
"$DX" --dex --min-sdk-version=23 --output="$OUT/dex/classes.dex" "$OUT/classes"
(cd "$OUT/dex" && zip -q ../unsigned.apk classes.dex)

zipalign -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
KS=${KEYSTORE:-$HOME/.android/tomato-debug.keystore}
if [ ! -f "$KS" ]; then
    mkdir -p "$(dirname "$KS")"
    keytool -genkeypair -keystore "$KS" -storepass android -keypass android \
        -alias tomato -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Tomato Debug"
fi
apksigner sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
    --out tomato-wallpaper.apk "$OUT/aligned.apk"
apksigner verify tomato-wallpaper.apk && echo "Built $(pwd)/tomato-wallpaper.apk"
