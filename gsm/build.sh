#!/bin/bash
# Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
# Bouwt de gsm-app DeX TV Remote. Zelfde gereedschap en variabelen als ../build.sh.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:?}" "${KEYSTORE:?}"
VERSION_CODE=${VERSION_CODE:-7} VERSION_NAME=${VERSION_NAME:-1.6}
grep -q "^$VERSION_NAME | " assets/updatelog.txt || { echo "Zet versie $VERSION_NAME eerst in gsm/assets/updatelog.txt"; exit 1; }
rm -rf out && mkdir -p out/gen out/classes
aapt2 compile --dir res -o out/res.zip
aapt2 link -I "$ANDROID_JAR" --manifest AndroidManifest.xml -A assets --java out/gen --min-sdk-version 26 --target-sdk-version 34 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" -o out/base.apk out/res.zip
javac -nowarn --release 8 -Xlint:-options -encoding UTF-8 -cp "$ANDROID_JAR" -d out/classes \
  $(find src ../gedeeld out/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=24 --output=out/classes.dex out/classes
cp out/base.apk out/unaligned.apk
(cd out && zip -q unaligned.apk classes.dex)
zipalign -f -p 4 out/unaligned.apk out/aligned.apk
apksigner sign --ks "$KEYSTORE" --ks-pass "pass:${KEYSTORE_PASS:?}" \
  --min-sdk-version 24 --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --out out/remote.apk out/aligned.apk
apksigner verify --min-sdk-version 26 out/remote.apk
