#!/bin/bash
# Made by DiMattie123 · © 2026
# SPDX-License-Identifier: GPL-3.0-or-later
# Builds VISTRYX TV (out/dex-tv.apk) without Android Studio.
# Needed on Ubuntu: apt install default-jdk aapt apksigner dalvik-exchange zipalign
# ANDROID_JAR: android.jar of API 34 (or org.robolectric:android-all 14 from Maven Central)
# KEYSTORE and KEYSTORE_PASS: your own key. Without those two, tools/signing-key.sh makes a test key on your computer (~/.vistryx).
# An app with another key can't be installed over the released app; uninstall that one first.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:?}"
. ./tools/signing-key.sh
# GSM_APK and ZONDER_DIENST are the names of these two up to beta-22; they still work.
PHONE_APK=${PHONE_APK:-${GSM_APK:-}} WITHOUT_SERVICE=${WITHOUT_SERVICE:-${ZONDER_DIENST:-}}
VERSION_CODE=${VERSION_CODE:-22} VERSION_NAME=${VERSION_NAME:-beta-22}
python3 -I tools/check_translations.py || { echo "Add the missing translations to assets/translations.txt or phone/assets/translations.txt"; exit 1; }
rm -rf out && mkdir -p out/gen out/classes
# The phone app is included, so VISTRYX TV can offer it to a phone app that is allowed to update itself. Since test-14 the phone app
# is no longer allowed to and reports "version <n> fixed"; leave this in case it ever gets that permission back.
bash phone/build.sh
cp -r assets out/assets
# PHONE_APK: a phone app that was already released, to include unchanged.
if [ -n "$PHONE_APK" ]; then cp "$PHONE_APK" phone/out/remote.apk; fi
cp phone/out/remote.apk out/assets/phone-app.apk
aapt2 dump badging out/assets/phone-app.apk | sed -nE "s/^package:.* versionCode='([0-9]+)' versionName='([^']+)'.*/\1 \2/p" > out/assets/phone-app.txt
grep -qE '^[0-9]+ .+' out/assets/phone-app.txt
aapt2 compile --dir res -o out/res.zip
# WITHOUT_SERVICE=1 leaves out the accessibility service, for devices where Play Protect blocks it.
MANIFEST=AndroidManifest.xml
if [ -n "$WITHOUT_SERVICE" ]; then
  MANIFEST=out/manifest-without-service.xml
  python3 -c 'import re,sys; s=open("AndroidManifest.xml").read(); t,n=re.subn(r"\s*<service\b.*?</service>","",s,flags=re.S); assert n==1; open(sys.argv[1],"w").write(t)' $MANIFEST
fi
# For the tests: Robolectric can't find the activities in an apk with a renamed package.
aapt2 link -I "$ANDROID_JAR" --manifest $MANIFEST -A out/assets --min-sdk-version 26 --target-sdk-version 34 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" -o out/test.apk out/res.zip
aapt2 link -I "$ANDROID_JAR" --manifest $MANIFEST -A out/assets --java out/gen \
  --rename-manifest-package dimattie123.vistryx \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" -o out/base.apk out/res.zip
javac -nowarn --release 8 -Xlint:-options -encoding UTF-8 -cp "$ANDROID_JAR" -d out/classes \
  $(find src shared out/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=24 --output=out/classes.dex out/classes
cp out/base.apk out/unaligned.apk
(cd out && zip -q unaligned.apk classes.dex)
zipalign -f -p 4 out/unaligned.apk out/aligned.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYSTORE_PASS \
  --min-sdk-version 24 --v1-signing-enabled true --v1-signer-name CERT --v2-signing-enabled true --v3-signing-enabled true --out out/dex-tv.apk out/aligned.apk
apksigner verify --verbose --min-sdk-version 26 out/dex-tv.apk
