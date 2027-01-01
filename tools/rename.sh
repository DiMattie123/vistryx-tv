#!/bin/bash
# Gemaakt door DiMattie123 · © 2026
# SPDX-License-Identifier: GPL-3.0-or-later
# Geeft de drie apps in één keer een andere naam: tools/rename.sh "Nieuwe naam" ["Oude naam"]. Daarna de drie build.sh draaien.
# "Samsung DeX" blijft staan als uitleg. De pakketnamen, poorten en sleutel blijven gelijk, dus updaten kan gewoon.
set -euo pipefail
cd "$(dirname "$0")/.."
NEW=${1:?Geef de nieuwe naam}; OLD=${2:-VISTRYX TV}
[[ $NEW =~ ^[A-Za-z0-9\ ]{2,20}$ ]] || { echo "Enkel letters, cijfers en spaties, hooguit 20 tekens"; exit 1; }
grep -rlZ --include='*.java' --include='*.txt' --include='*.xml' --exclude-dir=out --exclude-dir=.git -- "$OLD" . \
  | xargs -0r sed -i "/getBytes(StandardCharsets/! s/$OLD/$NEW/g"
echo "Tekst aangepast. Deze beelden tonen de naam ook en moeten apart vervangen worden:
  res/raw/start_nl.mp4, start_en.mp4, start_fr.mp4, start_es.mp4 en start_de.mp4 (opstartanimatie per taal)
  res/drawable-nodpi/icon5_fg.png en icon5_bg.png (icoon van de tv-app)
  phone/res/drawable-nodpi/ic_fg.png en ic_bg.png (icoon van de remote)
  sim/res/drawable-nodpi/sim_fg.png (icoon van de simulatie)"
