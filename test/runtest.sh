set -e
cd /tmp/dextv; rm -rf /tmp/tc; mkdir -p /tmp/tc /tmp/shots /tmp/rl
L=$(ls /tmp/lib/*.jar | grep -v android-all | tr '\n' ':'); A=/tmp/lib/android-all-14-robolectric-10818077.jar
cp /tmp/lib/android-all-instrumented-*.jar /tmp/rl/ 2>/dev/null -n || true
mkdir -p /tmp/tc/com/android/tools
cat > /tmp/tc/com/android/tools/test_config.properties <<P
android_merged_manifest=/tmp/dextv/out/AndroidManifest.xml
android_resource_apk=/tmp/dextv/out/base.apk
android_custom_package=be.dextv.launcher
P
sed 's/<uses-permission/<uses-sdk android:minSdkVersion="30" android:targetSdkVersion="34"\/><uses-permission/' AndroidManifest.xml > out/AndroidManifest.xml
sed -i 's/android:name="\./android:name="be.dextv.launcher./' out/AndroidManifest.xml
javac -nowarn -proc:none -encoding UTF-8 -cp "$L$A" -d /tmp/tc $(find src out/gen test -name '*.java') 2>&1 | grep -vE "Picked|^Note" || true
java --add-opens java.base/java.io=ALL-UNNAMED -Xmx5g -Drobolectric.createActivityContexts=true -Drobolectric.offline=true -Drobolectric.dependency.dir=/tmp/rl -cp "/tmp/tc:$L$A" "$@" 2>&1 | grep -vE "Picked|at (org.junit|java.base|org.robolectric.(internal|Robolectric))"
