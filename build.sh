#!/bin/bash
# Gemaakt door DiMattie123 · © 2026
# SPDX-License-Identifier: GPL-3.0-or-later
# Bouwt VISTRYX TV (out/dex-tv.apk) zonder Android Studio.
# Nodig op Ubuntu: apt install default-jdk aapt apksigner dalvik-exchange zipalign
# ANDROID_JAR: android.jar van API 34 (of org.robolectric:android-all 14 van Maven Central)
# KEYSTORE en KEYSTORE_PASS: je eigen sleutel. Zonder die twee maakt tools/signing-key.sh een proefsleutel op je computer (~/.vistryx).
# Een app met een andere sleutel kan je niet over de uitgegeven app zetten; verwijder die dan eerst.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:?}"
. ./tools/signing-key.sh
VERSION_CODE=${VERSION_CODE:-22} VERSION_NAME=${VERSION_NAME:-beta-22}
python3 -I test/check_translations.py || { echo "Zet de ontbrekende vertalingen in assets/translations.txt of phone/assets/translations.txt"; exit 1; }
rm -rf out && mkdir -p out/gen out/classes
# De gsm-app gaat mee, zodat VISTRYX TV ze kan aanbieden aan een gsm-app die zichzelf mag bijwerken. Sinds test-14 mag de gsm-app
# dat niet meer en meldt ze "version <n> fixed"; laat dit staan voor als ze dat recht ooit terugkrijgt.
bash phone/build.sh
cp -r assets out/assets
# GSM_APK: een al uitgegeven gsm-app die ongewijzigd meegaat.
if [ -n "${GSM_APK:-}" ]; then cp "$GSM_APK" phone/out/remote.apk; fi
cp phone/out/remote.apk out/assets/phone-app.apk
aapt2 dump badging out/assets/phone-app.apk | sed -nE "s/^package:.* versionCode='([0-9]+)' versionName='([^']+)'.*/\1 \2/p" > out/assets/phone-app.txt
grep -qE '^[0-9]+ .+' out/assets/phone-app.txt
aapt2 compile --dir res -o out/res.zip
# ZONDER_DIENST=1 laat de toegankelijkheidsdienst weg, voor toestellen waar Play Protect die blokkeert.
MANIFEST=AndroidManifest.xml
if [ -n "${ZONDER_DIENST:-}" ]; then
  MANIFEST=out/manifest-zonder-dienst.xml
  python3 -c 'import re,sys; s=open("AndroidManifest.xml").read(); t,n=re.subn(r"\s*<service\b.*?</service>","",s,flags=re.S); assert n==1; open(sys.argv[1],"w").write(t)' $MANIFEST
fi
# Voor de tests: Robolectric vindt de activities niet in een apk met een hernoemd pakket.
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
