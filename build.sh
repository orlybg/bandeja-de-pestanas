#!/usr/bin/env bash
set -euo pipefail

project="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
sdk="${1:?Uso: ./build.sh RUTA_ANDROID_SDK}"
sdk="$(cd -- "$sdk" && pwd)"
tools="$sdk/build-tools/35.0.0"
android_jar="$sdk/platforms/android-35/android.jar"
build="$(mktemp -d)"
trap 'rm -rf -- "$build"' EXIT

cd "$project"
mkdir -p dist "$build/classes" "$build/dex"
sources=(app/src/main/java/dev/pestanas/inbox/*.java)

# Keep Android APIs on the classpath and use the host JDK for Java modules.
android_classpath="$build/android-apis.jar"
python3 - "$android_jar" "$android_classpath" <<'PYZIP'
import sys
from zipfile import ZipFile

android_packages = ("android/", "com/android/", "dalvik/", "libcore/", "org/json/")
with ZipFile(sys.argv[1]) as sdk, ZipFile(sys.argv[2], "w") as apis:
    for name in sdk.namelist():
        if name.startswith(android_packages) and name.endswith(".class"):
            apis.writestr(sdk.getinfo(name), sdk.read(name))
PYZIP

if [[ -n "${PESTANAS_ECJ_JAR:-}" ]]; then
    java -jar "$PESTANAS_ECJ_JAR" -17 -proc:none -encoding UTF-8 -classpath "$android_classpath" \
        -d "$build/classes" "${sources[@]}"
else
    javac --release 17 -encoding UTF-8 -classpath "$android_classpath" \
        -d "$build/classes" "${sources[@]}"
fi

"$tools/aapt2" compile --dir app/src/main/res -o "$build/resources.zip"
"$tools/aapt2" link -I "$android_jar" --manifest app/src/main/AndroidManifest.xml \
    -o "$build/app.apk" "$build/resources.zip"
jar_file="$build/classes.jar"
python3 -m zipfile -c "$jar_file" "$build/classes/"*
"$tools/d8" --release --min-api 26 --lib "$android_jar" --output "$build/dex" "$jar_file"
(
    cd "$build/dex"
    zip -q -j "$build/app.apk" classes*.dex
)
"$tools/zipalign" -f 4 "$build/app.apk" dist/pestanas-unsigned.apk
