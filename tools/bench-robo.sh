#!/usr/bin/env bash
# Benchmark Robolectric do Mini Chrome (v2.3): caches, PasswordStore e painel de transferências.
# Requer ./build.sh executado antes (usa build/classes e build/res.zip).
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$(pwd)"
M2="${M2_REPO:-/home/ubuntu/.m2/repository}"
AJ="${ANDROID_JAR:-/workspace/android-sdk/platforms/android-35/android.jar}"
OUT="$ROOT/build/bench-robo"; rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/cfg/com/android/tools"
SDK="${ANDROID_SDK_ROOT:-/workspace/android-sdk}"; BT="$SDK/build-tools/35.0.0"
QA=""; if ! "$BT/aapt2" version >/dev/null 2>&1; then QA="qemu-x86_64-static"; fi
sed 's#package="com.thedarkone.minichrome">#package="com.thedarkone.minichrome" android:targetSdkVersion="33" android:compileSdkVersion="33">#' \
  AndroidManifest.xml > "$OUT/test-manifest.xml"
$QA "$BT/aapt2" link -o "$OUT/test-base.apk" -I "$AJ" --manifest "$OUT/test-manifest.xml" \
  -R build/res.zip --auto-add-overlay --min-sdk-version 26 --target-sdk-version 33
cat > "$OUT/cfg/com/android/tools/test_config.properties" <<PROPS
android_resource_apk=$OUT/test-base.apk
android_merged_manifest=$OUT/test-manifest.xml
android_custom_package=com.thedarkone.minichrome
android_merged_assets=$ROOT/assets
android_merged_resources=$ROOT/res
PROPS
AAR_DIR="${AAR_DIR:-/tmp/mc-aar}"
mkdir -p "$AAR_DIR"
for a in $(find "$M2" -name "*.aar"); do
  n=$(basename "$a" .aar)
  if [ ! -f "$AAR_DIR/$n.jar" ]; then (cd "$AAR_DIR" && unzip -q -o -j "$a" classes.jar && mv classes.jar "$n.jar"); fi
done
CP_JARS=$(find "$M2" -name "*.jar" | grep -v "android-all-instrumented" \
  | grep -Ev "/(4\.18\.1|2\.8\.0|33\.7\.2-jre|9\.11\.1|79\.1|1\.86|2\.7|2\.50\.0|3\.1|1\.11\.1|1\.0\.3|1\.0\.20|9\.7)/" \
  | sort | tr '\n' ':')"$(ls "$AAR_DIR"/*.jar | tr '\n' ':')"
javac --release 11 -cp "build/classes:$AJ:$CP_JARS" -d "$OUT/classes" test-robolectric/BenchRobo.java
DEPS="$OUT/deps"; mkdir -p "$DEPS"
for j in $(find "$M2/org/robolectric/android-all-instrumented" -name "android-all-instrumented-*.jar"); do
  ln -sf "$j" "$DEPS/$(basename "$j")"
done
java -Drobolectric.offline=true -Drobolectric.dependency.dir="$DEPS" \
  -Drobolectric.resourcesMode=BINARY -Drobolectric.logging.enabled=false \
  -cp "$OUT/classes:$OUT/cfg:build/classes:$AJ:$CP_JARS" \
  org.junit.runner.JUnitCore BenchRobo
