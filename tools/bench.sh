#!/usr/bin/env bash
# Benchmark JVM do Mini Chrome (não faz parte dos testes; números vão para o CHANGELOG).
set -euo pipefail
cd "$(dirname "$0")/.."
AJ="${ANDROID_JAR:-/workspace/android-sdk/platforms/android-35/android.jar}"
OUT="build/bench-out"; rm -rf "$OUT"; mkdir -p "$OUT"
javac --release 11 -cp "$AJ" -d "$OUT" \
  src/com/thedarkone/minichrome/AddressBar.java src/com/thedarkone/minichrome/BrowserGeometry.java \
  src/com/thedarkone/minichrome/L.java src/com/thedarkone/minichrome/FileChooserSpec.java src/com/thedarkone/minichrome/SelectionScripts.java \
  src/com/thedarkone/minichrome/MiniJson.java src/com/thedarkone/minichrome/Suggestions.java src/com/thedarkone/minichrome/Downloads.java \
  src/com/thedarkone/minichrome/LoginScripts.java test/Bench.java
java -cp "$OUT:$AJ" Bench
