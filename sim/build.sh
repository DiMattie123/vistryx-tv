#!/bin/bash
# Gemaakt door DiMattie123 · © 2026
# SPDX-License-Identifier: GPL-3.0-or-later
# Bouwt de simulatie-app uit de broncode van VISTRYX TV en de afstandsbediening. Zelfde gereedschap en variabelen als ../build.sh.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:?}"
. ../tools/signing-key.sh
VERSION_CODE=${VERSION_CODE:-22} VERSION_NAME=${VERSION_NAME:-beta-22}
rm -rf out && mkdir -p out/gen out/classes out/assets
cp -r ../assets/. out/assets/
cp -rn ../phone/assets/. out/assets/ || true
awk -F'\t' '!had[$1]++' ../assets/translations.txt ../phone/assets/translations.txt assets/translations.txt > out/assets/translations.txt
aapt2 compile --dir ../res -o out/tv.zip
aapt2 compile --dir ../phone/res -o out/phone.zip
aapt2 compile --dir res -o out/sim.zip
link() {
  aapt2 link -I "$ANDROID_JAR" --manifest AndroidManifest.xml -A out/assets --auto-add-overlay --extra-packages dimattie123.vistryx.remote \
    --min-sdk-version 26 --target-sdk-version 34 --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" "$@" out/tv.zip -R out/phone.zip -R out/sim.zip
}
link -o out/test.apk
link -o out/base.apk --java out/gen --rename-manifest-package dimattie123.vistryx.simulation
javac -nowarn --release 8 -Xlint:-options -encoding UTF-8 -cp "$ANDROID_JAR" -d out/classes \
  $(find src ../src ../phone/src ../shared out/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=24 --output=out/classes.dex out/classes
cp out/base.apk out/unaligned.apk
(cd out && zip -q unaligned.apk classes.dex)
zipalign -f -p 4 out/unaligned.apk out/aligned.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYSTORE_PASS \
  --min-sdk-version 24 --v1-signing-enabled true --v1-signer-name CERT --v2-signing-enabled true --v3-signing-enabled true --out out/simulation.apk out/aligned.apk
apksigner verify --min-sdk-version 26 out/simulation.apk
