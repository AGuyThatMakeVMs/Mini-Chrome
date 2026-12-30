#!/usr/bin/env bash
# Build direto do Mini Chrome (sem Gradle): aapt2 + javac + R8 + aapt2 optimize + zipalign + apksigner.
# Uso: ./build.sh            -> gera ../MiniChrome-v2.3-debug.apk (ao lado da pasta do projeto)
#      OUT=/caminho/app.apk ./build.sh
set -euo pipefail
cd "$(dirname "$0")"
VERSION_CODE=6
VERSION_NAME=2.3
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-/workspace/android-sdk}}"
if [ ! -d "$SDK" ]; then
  echo "Android SDK nao encontrado em '$SDK'. Defina ANDROID_SDK_ROOT (ou instale em /workspace/android-sdk)." >&2
  exit 1
fi
# build-tools: prefere 35.0.0; senao usa a mais nova instalada
BT="$SDK/build-tools/35.0.0"
if [ ! -d "$BT" ]; then
  BT="$(ls -d "$SDK"/build-tools/* 2>/dev/null | sort -V | tail -1 || true)"
fi
if [ -z "${BT:-}" ] || [ ! -d "$BT" ]; then
  echo "Nenhum build-tools encontrado em $SDK/build-tools (instale build-tools;35.0.0)." >&2
  exit 1
fi
# plataforma: prefere android-35; senao usa a mais nova instalada
AJ="$SDK/platforms/android-35/android.jar"
if [ ! -f "$AJ" ]; then
  AJ="$(ls "$SDK"/platforms/android-*/android.jar 2>/dev/null | sort -V | tail -1 || true)"
fi
if [ -z "${AJ:-}" ] || [ ! -f "$AJ" ]; then
  echo "Nenhuma plataforma encontrada em $SDK/platforms (instale platforms;android-35)." >&2
  exit 1
fi
OUT="${OUT:-$PWD/../MiniChrome-v${VERSION_NAME}-debug.apk}"
QEMU=""
if ! "$BT/aapt2" version >/dev/null 2>&1; then QEMU="qemu-x86_64-static"; fi
run_aapt2() { $QEMU "$BT/aapt2" "$@"; }
run_zipalign() { $QEMU "$BT/zipalign" "$@"; }

rm -rf build
mkdir -p build/gen build/classes build/dex assets
run_aapt2 compile --dir res -o build/res.zip
run_aapt2 link -o build/base.apk -I "$AJ" --manifest AndroidManifest.xml -A assets -R build/res.zip \
  --java build/gen --auto-add-overlay --min-sdk-version 26 --target-sdk-version 35 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME"
find src build/gen -name '*.java' > build/sources.txt
javac --release 11 -classpath "$AJ" -d build/classes @build/sources.txt
# v2.3: R8 (minify + shrinking + obfuscacao) quando disponivel; senao d8
R8JAR="${R8_JAR:-$SDK/cmdline-tools/latest/lib/r8.jar}"
mkdir -p build/dex
if [ -f "$R8JAR" ]; then
  java -cp "$R8JAR" com.android.tools.r8.R8 --release --min-api 26 --lib "$AJ" \
    --pg-conf proguard-rules.pro --output build/dex $(find build/classes -name '*.class')
else
  echo "R8 nao encontrado em $R8JAR; usando d8 (sem minify)." >&2
  "$BT/d8" --lib "$AJ" --min-api 26 --output build/dex $(find build/classes -name '*.class')
fi
# v2.3: encurta caminhos/nomes de recursos e usa tabela esparsa
run_aapt2 optimize --shorten-resource-paths --collapse-resource-names --enable-sparse-encoding \
  -o build/opt.apk build/base.apk
cp build/opt.apk build/unaligned.apk
(cd build/dex && zip -q -u ../unaligned.apk classes.dex)
run_zipalign -f 4 build/unaligned.apk build/aligned.apk
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storepass android -alias androiddebugkey \
    -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias androiddebugkey --out "$OUT" build/aligned.apk
"$BT/apksigner" verify --verbose "$OUT" > build/verify.txt
head -6 build/verify.txt
ls -lh "$OUT"
