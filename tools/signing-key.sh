# Made by DiMattie123 · © 2026
# SPDX-License-Identifier: GPL-3.0-or-later
# Read by the three build.sh files. Without your own KEYSTORE: make a test key once, outside the folder of the source code.
if [ -z "${KEYSTORE:-}" ]; then
  KEYSTORE=$HOME/.vistryx/test.jks KEYSTORE_PASS=test-signing-key
  # Keep using a test key made before 2027: an app with another key can't be installed over the one you have.
  OLD_KEY=$HOME/.vistryx/proef.jks
  if [ ! -f "$KEYSTORE" ] && [ -f "$OLD_KEY" ]; then KEYSTORE=$OLD_KEY KEYSTORE_PASS=proefsleutel; fi
  if [ ! -f "$KEYSTORE" ]; then
    mkdir -p "$HOME/.vistryx"
    keytool -genkeypair -keystore "$KEYSTORE" -storepass "$KEYSTORE_PASS" -keypass "$KEYSTORE_PASS" -alias test \
      -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=VISTRYX TV test version" > /dev/null 2>&1
  fi
  echo "Signed with a test key: $KEYSTORE"
fi
: "${KEYSTORE_PASS:?}"
export KEYSTORE KEYSTORE_PASS
