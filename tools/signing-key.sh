# Gemaakt door DiMattie123 · © 2026
# SPDX-License-Identifier: GPL-3.0-or-later
# Wordt door de drie build.sh gelezen. Zonder eigen KEYSTORE: maak één keer een proefsleutel, buiten de map van de broncode.
if [ -z "${KEYSTORE:-}" ]; then
  KEYSTORE=$HOME/.vistryx/proef.jks KEYSTORE_PASS=proefsleutel
  if [ ! -f "$KEYSTORE" ]; then
    mkdir -p "$HOME/.vistryx"
    keytool -genkeypair -keystore "$KEYSTORE" -storepass "$KEYSTORE_PASS" -keypass "$KEYSTORE_PASS" -alias proef \
      -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=VISTRYX TV proefversie" > /dev/null 2>&1
  fi
  echo "Ondertekend met een proefsleutel: $KEYSTORE"
fi
: "${KEYSTORE_PASS:?}"
export KEYSTORE KEYSTORE_PASS
