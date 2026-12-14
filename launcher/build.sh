#!/bin/sh
# Builds launcher/build/home.apk without Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner.
set -e
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
BT="$SDK/build-tools/34.0.0"
JAR="$SDK/platforms/android-29/android.jar"
KEY="$HOME/.android/tvopt-home.keystore"

rm -rf build && mkdir -p build/gen build/classes build/dex
# The optimization row checks the same packages as scripts/debloat.sh.
sed -n '/^PACKAGES="/,/^"/p' ../scripts/debloat.sh | grep -v '"' > assets/debloat.txt
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml -A assets \
  --min-sdk-version 28 --target-sdk-version 29 --java build/gen -o build/unsigned.apk build/res.zip
javac -nowarn -source 8 -target 8 -classpath "$JAR" -d build/classes \
  $(find src build/gen -name '*.java') 2>&1 | grep -v "bootstrap classpath\|source value 8\|target value 8\|To suppress warnings\|^[0-9] warning" || true
"$BT/d8" --lib "$JAR" --min-api 28 --output build/dex $(find build/classes -name '*.class')
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
if [ ! -f "$KEY" ]; then
  mkdir -p "$(dirname "$KEY")"
  keytool -genkeypair -keystore "$KEY" -storepass tvopthome -keypass tvopthome -alias home \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=TV Home" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KEY" --ks-pass pass:tvopthome --out build/home.apk build/aligned.apk
echo "OK: $(pwd)/build/home.apk"
