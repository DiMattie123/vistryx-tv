#!/bin/bash
# Made by DiMattie123 · © 2026
# SPDX-License-Identifier: GPL-3.0-or-later
# Gives the three apps another name in one go: tools/rename.sh "New name" ["Old name"]. Then run the three build.sh files.
# "Samsung DeX" stays as an explanation. The package names, ports and key stay the same, so updating still works.
set -euo pipefail
cd "$(dirname "$0")/.."
NEW=${1:?Give the new name}; OLD=${2:-VISTRYX TV}
[[ $NEW =~ ^[A-Za-z0-9\ ]{2,20}$ ]] || { echo "Only letters, digits and spaces, 20 characters at most"; exit 1; }
grep -rlZ --include='*.java' --include='*.txt' --include='*.xml' --exclude-dir=out --exclude-dir=.git -- "$OLD" . \
  | xargs -0r sed -i "/getBytes(StandardCharsets/! s/$OLD/$NEW/g"
echo "Text changed. These images show the name too and have to be replaced separately:
  res/raw/start_nl.mp4, start_en.mp4, start_fr.mp4, start_es.mp4 and start_de.mp4 (startup animation per language)
  res/drawable-nodpi/icon5_fg.png and icon5_bg.png (icon of the TV app)
  phone/res/drawable-nodpi/ic_fg.png and ic_bg.png (icon of the remote)
  sim/res/drawable-nodpi/sim_fg.png (icon of the simulation)"
