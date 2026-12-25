#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$PROJECT_DIR"

ANDROID_JAR=""
for candidate in \
    "${PREFIX:-/data/user/0/ai.antigem/files/usr}/share/aapt/android.jar" \
    "${PREFIX:-/data/user/0/ai.antigem/files/usr}/share/android/android.jar" \
    "$PROJECT_DIR/.tools/android.jar"; do
    if [ -f "$candidate" ]; then
        ANDROID_JAR="$candidate"
        break
    fi
done

if [ -z "$ANDROID_JAR" ]; then
    echo "ERRO: android.jar nao encontrado."
    exit 1
fi

echo "[build] Usando android.jar: $ANDROID_JAR"

rm -rf build
mkdir -p build/gen build/classes build/dex dist

echo "[build] 1/6 aapt2 compile..."
aapt2 compile --dir res -o build/res.zip

echo "[build] 2/6 aapt2 link..."
ASSET_ARGS=()
if [ -d assets ]; then
    ASSET_ARGS=(-A assets)
fi
aapt2 link \
    -I "$ANDROID_JAR" \
    --manifest AndroidManifest.xml \
    --java build/gen \
    -o build/unsigned.apk \
    build/res.zip \
    "${ASSET_ARGS[@]}" \
    --auto-add-overlay

echo "[build] 3/6 javac..."
mapfile -t JAVA_FILES < <(find build/gen src -name "*.java" | sort)
javac -source 11 -target 11 -Xlint:-options \
    -classpath "$ANDROID_JAR" \
    -d build/classes \
    "${JAVA_FILES[@]}"

echo "[build] 4/6 d8..."
mapfile -t CLASS_FILES < <(find build/classes -name "*.class" | sort)
d8 --min-api 26 --lib "$ANDROID_JAR" --output build/dex "${CLASS_FILES[@]}"

echo "[build] 5/6 empacotando classes.dex + zipalign..."
python3 - << 'PYEOF'
import zipfile, os
apk_path = "build/unsigned.apk"
dex_dir = "build/dex"
with zipfile.ZipFile(apk_path, "a", compression=zipfile.ZIP_DEFLATED) as zf:
    for name in sorted(os.listdir(dex_dir)):
        if name.endswith(".dex"):
            zf.write(os.path.join(dex_dir, name), arcname=name)
PYEOF

if command -v zipalign >/dev/null 2>&1; then
    zipalign -p -f 4 build/unsigned.apk build/aligned.apk
else
    echo "[build] AVISO: zipalign nao encontrado; alinhamento ignorado."
    cp build/unsigned.apk build/aligned.apk
fi

if [ ! -f debug.keystore ]; then
    echo "[build] Gerando debug.keystore..."
    keytool -genkeypair \
        -keystore debug.keystore \
        -storepass android \
        -keypass android \
        -alias androiddebugkey \
        -dname "CN=Urbano AutoAceite,O=Local,C=BR" \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000
fi

echo "[build] 6/6 apksigner..."
apksigner sign \
    --ks debug.keystore \
    --ks-pass pass:android \
    --key-pass pass:android \
    --out dist/UrbanoAutoAceite.apk \
    build/aligned.apk

apksigner verify --verbose dist/UrbanoAutoAceite.apk

cp dist/UrbanoAutoAceite.apk "/data/user/0/ai.antigem/files/home/UrbanoAutoAceite.apk" || true
if [ -d /sdcard/Download ] && [ -w /sdcard/Download ]; then
    cp dist/UrbanoAutoAceite.apk /sdcard/Download/UrbanoAutoAceite.apk || true
    echo "[build] Copia salva em /sdcard/Download/UrbanoAutoAceite.apk"
fi

echo "[build] SUCESSO: $PROJECT_DIR/dist/UrbanoAutoAceite.apk"
ls -lh dist/UrbanoAutoAceite.apk
