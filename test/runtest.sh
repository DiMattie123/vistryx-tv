# Gemaakt door DiMattie123 · © 2026
# SPDX-License-Identifier: GPL-3.0-or-later
# test/runtest.sh compile            compileert beide apps (eerst build.sh en phone/build.sh draaien)
# test/runtest.sh tv <argumenten>     draait met de resources van VISTRYX TV; phone <argumenten> met die van de gsm-app
# LIB=<map> kiest een andere Robolectric: 4.16 voor Android 16 (S26Test, S26PhoneTest), 4.18 voor Android 17 (A17Test, A17PhoneTest)
set -e
cd "$(dirname "$0")/.."; mkdir -p test/out/shots test/.cache/rl
R=$PWD; LIB=${LIB:-test/.cache/lib}; L=$(ls $LIB/*.jar | grep -v android-all | tr '\n' ':'); A=test/.cache/lib/android-all-14-robolectric-10818077.jar
WHAT=$1; shift || true
if [ "$WHAT" = compile ]; then
  TC=${TC:-test/out/tc}; rm -rf "$TC"; mkdir -p "$TC"
  cp -n test/.cache/lib/android-all-instrumented-*.jar test/.cache/rl/ 2>/dev/null || true
  javac -nowarn -proc:none -encoding UTF-8 -cp "$L$A" -d "$TC" $(find src shared phone/src out/gen phone/out/gen test sim/src -name '*.java') 2>&1 | grep -vE "Picked|^Note" || true
  exit
fi
if [ "$WHAT" = sim ]; then DIR=sim PKG=dimattie123.vistryx.launcher MIN=26; elif [ "$WHAT" = phone ]; then DIR=phone PKG=dimattie123.vistryx.remote MIN=26; else DIR=. PKG=dimattie123.vistryx.launcher MIN=26; fi
C=test/out/tc-$WHAT/com/android/tools; mkdir -p $C
cat > $C/test_config.properties <<P
android_merged_manifest=$R/$DIR/out/AndroidManifest.xml
android_resource_apk=$R/$DIR/out/test.apk
android_custom_package=$PKG
P
python3 -I - "$DIR" "$PKG" "$MIN" <<'P'
import os, sys
d, pkg, low = sys.argv[1:]
s = open(d + '/AndroidManifest.xml', encoding='utf-8').read()
s = s.replace('<uses-permission', f'<uses-sdk android:minSdkVersion="{low}" android:targetSdkVersion="34"/><uses-permission', 1)
s = s.replace('android:name=".', f'android:name="{pkg}.')
tmp = f'{d}/out/AndroidManifest.xml.{os.getpid()}'
with open(tmp, 'w', encoding='utf-8') as f: f.write(s)
os.replace(tmp, d + '/out/AndroidManifest.xml')
P
[ "$WHAT" != sim ] || C="$R/sim/out/classes:"; [ "$WHAT" = sim ] || C=
java --add-opens java.base/java.io=ALL-UNNAMED $OPT -Xmx${MEM:-3g} -Drobolectric.createActivityContexts=true -Drobolectric.offline=true -Drobolectric.dependency.dir=test/.cache/rl -cp "test/out/tc-$WHAT:$C${TC:-test/out/tc}:$L$A" "$@" 2>&1 | grep -vE "Picked|at (org.junit|java.base|org.robolectric.(internal|Robolectric))"
