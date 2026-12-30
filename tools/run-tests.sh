#!/usr/bin/env bash
# Roda os testes do Mini Chrome sem Gradle:
#  1) testes de unidade na JVM (AddressBar, BrowserGeometry, L)
#  2) testes de fumaça no Robolectric (tela inicial, janela do navegador, serviço)
# Requer: ./build.sh executado antes (usa build/classes e build/base.apk) e o cache Maven em ~/.m2/repository.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$(pwd)"
M2="${M2_REPO:-/home/ubuntu/.m2/repository}"
AJ="${ANDROID_JAR:-/workspace/android-sdk/platforms/android-35/android.jar}"
OUT="$ROOT/build/test-out"
rm -rf "$OUT"; mkdir -p "$OUT/jvm" "$OUT/robo" "$OUT/robo-classes" "$OUT/cfg/com/android/tools"

echo "== 1) testes JVM =="
javac --release 11 -cp "$AJ" -d "$OUT/jvm" \
  src/com/thedarkone/minichrome/AddressBar.java src/com/thedarkone/minichrome/BrowserGeometry.java \
  src/com/thedarkone/minichrome/L.java src/com/thedarkone/minichrome/FileChooserSpec.java src/com/thedarkone/minichrome/SelectionScripts.java \
  src/com/thedarkone/minichrome/MiniJson.java src/com/thedarkone/minichrome/Suggestions.java src/com/thedarkone/minichrome/Downloads.java \
  src/com/thedarkone/minichrome/LoginScripts.java \
  test/BrowserLogicTest.java
java -cp "$OUT/jvm:$AJ" BrowserLogicTest

echo "== 2) testes Robolectric =="
if [ ! -f build/classes/com/thedarkone/minichrome/OverlayService.class ]; then
  echo "Rode ./build.sh antes (faltam build/classes)."; exit 1
fi
# O cache só tem o android-all do SDK 33: o manifesto de teste aponta targetSdk 33
sed 's#package="com.thedarkone.minichrome">#package="com.thedarkone.minichrome" android:targetSdkVersion="33" android:compileSdkVersion="33">#' \
  AndroidManifest.xml > "$OUT/test-manifest.xml"
# Recursos binários para o Robolectric: mesmo res.zip do app, linkado com targetSdk 33
SDK="${ANDROID_SDK_ROOT:-/workspace/android-sdk}"; BT="$SDK/build-tools/35.0.0"
QA=""; if ! "$BT/aapt2" version >/dev/null 2>&1; then QA="qemu-x86_64-static"; fi
$QA "$BT/aapt2" link -o "$OUT/test-base.apk" -I "$AJ" --manifest "$OUT/test-manifest.xml" \
  -R build/res.zip --auto-add-overlay --min-sdk-version 26 --target-sdk-version 33
cat > "$OUT/cfg/com/android/tools/test_config.properties" <<PROPS
android_resource_apk=$OUT/test-base.apk
android_merged_manifest=$OUT/test-manifest.xml
android_custom_package=com.thedarkone.minichrome
android_merged_assets=$ROOT/assets
android_merged_resources=$ROOT/res
PROPS

# classpath: Robolectric 4.14.1 + dependências (sem as versões 4.18.1)
# AARs do cache (androidx.test:monitor etc.) -> classes.jar extraído em /tmp/mc-aar
AAR_DIR="${AAR_DIR:-/tmp/mc-aar}"
mkdir -p "$AAR_DIR"
for a in $(find "$M2" -name "*.aar"); do
  n=$(basename "$a" .aar)
  if [ ! -f "$AAR_DIR/$n.jar" ]; then (cd "$AAR_DIR" && unzip -q -o -j "$a" classes.jar && mv classes.jar "$n.jar"); fi
done
# só as versões que combinam com o Robolectric 4.14.1 (o cache também tem as de 4.18.1)
CP_JARS=$(find "$M2" -name "*.jar" | grep -v "android-all-instrumented" \
  | grep -Ev "/(4\.18\.1|2\.8\.0|33\.7\.2-jre|9\.11\.1|79\.1|1\.86|2\.7|2\.50\.0|3\.1|1\.11\.1|1\.0\.3|1\.0\.20|9\.7)/" \
  | sort | tr '\n' ':')"$(ls "$AAR_DIR"/*.jar | tr '\n' ':')"
javac --release 11 -cp "build/classes:$AJ:$CP_JARS" -d "$OUT/robo-classes" test-robolectric/UiSmokeTest.java

# O resolvedor offline procura os jars android-all numa única pasta: junta os dois SDKs (33 e 35) com links
DEPS="$OUT/deps"; mkdir -p "$DEPS"
for j in $(find "$M2/org/robolectric/android-all-instrumented" -name "android-all-instrumented-*.jar"); do
  ln -sf "$j" "$DEPS/$(basename "$j")"
done
java -Drobolectric.offline=true -Drobolectric.dependency.dir="$DEPS" \
  -Drobolectric.resourcesMode=BINARY -Drobolectric.logging.enabled=false \
  -cp "$OUT/robo-classes:$OUT/cfg:build/classes:$AJ:$CP_JARS" \
  org.junit.runner.JUnitCore UiSmokeTest
