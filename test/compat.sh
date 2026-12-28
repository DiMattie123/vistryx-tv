#!/bin/bash
# Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
# test/compat.sh <broncode van een oudere versie.zip> [notYetPaired]: de oude gsm-app met deze DeX TV, en deze gsm-app met de oude DeX TV.
# Eerst build.sh en test/runtest.sh compile draaien. ANDROID_JAR en KEYSTORE zoals bij build.sh.
set -e
cd "$(dirname "$0")/.."; NEW=$PWD; W=$(mktemp -d); O=$W/oud; mkdir -p $O
unzip -q "$1" -d $O; bash $O/gsm/build.sh > /dev/null 2>&1
(cd $O && KEYSTORE=$KEYSTORE bash build.sh > /dev/null 2>&1) || true
L=$(ls /tmp/lib/*.jar | grep -v android-all | tr '\n' ':'); A=/tmp/lib/android-all-14-robolectric-10818077.jar
mkdir -p $W/k $W/p $W/t
javac -nowarn -proc:none -encoding UTF-8 -cp "$L$A" -d $W/k $(find $O/src $O/gedeeld $O/gsm/src $O/out/gen $O/gsm/out/gen -name '*.java') 2>&1 | grep -vE "Picked|^Note" || true
run() { # map met resources, klassen van de gsm, klassen van de tablet, nieuwe gsm of niet
  D=$(mktemp -d); mkdir -p $D/c $D/cfg/com/android/tools $D/m
  cp -r $2/be $D/c/; rm -rf $D/c/be/dextv/launcher $D/c/be/dextv/link; mkdir -p $D/c/be/dextv; cp -r $3/be/dextv/launcher $D/c/be/dextv/; [ -d $3/be/dextv/adb ] && cp -r $3/be/dextv/adb $D/c/be/dextv/
  rm -f $D/c/be/dextv/launcher/*Test* $D/c/be/dextv/launcher/One*; cp /tmp/tc/be/dextv/launcher/CompatTest* /tmp/tc/be/dextv/launcher/One* $D/c/be/dextv/launcher/
  [ -d /tmp/tc/androidx ] && cp -r /tmp/tc/androidx $D/c/
  # Beide kanten draaien hier in één programma en delen dus Link; hoe een oude Link afgewezen wordt, staat in AttackTest.oldWay.
  cp -r $4/be/dextv/link $D/c/be/dextv/
  sed "0,/<uses-permission/s/<uses-permission/<uses-sdk android:minSdkVersion=\"26\" android:targetSdkVersion=\"34\"\/><uses-permission/; s/android:name=\"\./android:name=\"be.dextv.remote./" $1/AndroidManifest.xml > $D/m/AndroidManifest.xml
  printf 'android_merged_manifest=%s\nandroid_resource_apk=%s\nandroid_custom_package=be.dextv.remote\n' $D/m/AndroidManifest.xml $1/out/base.apk > $D/cfg/com/android/tools/test_config.properties
  timeout 150 java --add-opens java.base/java.io=ALL-UNNAMED -Xmx2g -Dnieuwegsm=$5 -Drobolectric.createActivityContexts=true -Drobolectric.offline=true -Drobolectric.dependency.dir=/tmp/rl -cp "$D/cfg:$D/c:$L$A" be.dextv.launcher.One be.dextv.launcher.CompatTest $6 2>&1 | grep -E "^OK|Tests run|^[0-9]+\)|Error|Kwam|CompatTest.java|^melding|^update|^scherm"
}
echo "== oude gsm-app, nieuwe DeX TV"; run $O/gsm $W/k /tmp/tc /tmp/tc false alreadyPaired${2:+,$2}
echo "== nieuwe gsm-app, oude DeX TV"; run $NEW/gsm /tmp/tc $W/k /tmp/tc true alreadyPaired
