# Third-party notices

The app's own code and artwork are © 2026 DiMattie123, see [LICENSE](LICENSE).
The parts below come from others and keep their own licence. Full licence texts are in [licenses/](licenses/).

VISTRYX TV is an independent project. It is not made, approved or sponsored by Samsung.
Samsung, Samsung DeX and DeX are trademarks of Samsung Electronics. Other names belong to their owners.

## In the current version

| Part | Where | Source and licence |
|---|---|---|
| Icons | `res/drawable`, `phone/res/drawable` | Material Icons, Google, Apache License 2.0. `ic_play.xml` in the Remote was changed: it combines play_arrow and pause. |
| Background 9 (Earth) | `bg9.jpg`, `assets/live/live9_*` | NASA Blue Marble. NASA Goddard Space Flight Center, image by Reto Stöckli, enhancements by Robert Simmon. City lights: data courtesy Marc Imhoff (NASA GSFC) and Christopher Elvidge (NOAA NGDC), image by Craig Mayhew and Robert Simmon (NASA GSFC). Image files taken from [threejs-earth](https://github.com/franky-adl/threejs-earth), Copyright (c) 2023 franky-adl, MIT License. |
| Colours of backgrounds 2, 6, 7, 8 and 10 | `bgN.jpg`, `assets/live/live6_*`, `live7_1`, `live8_*` | Contains modified Copernicus Sentinel data 2021, 2022, 2023. |
| Heights of background 6 | same files | © Kartverket, https://www.kartverket.no, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Changed: turned into a new picture. |
| Heights of background 7 | same files | Produced using Copernicus data and information funded by the European Union - EU-DEM layers. Changed. |
| Heights of backgrounds 2, 8 and 10 | same files | 3DEP data courtesy of the U.S. Geological Survey. Changed. |
| All heights | same files | Through Mapzen Terrain Tiles on AWS, see [their attribution page](https://github.com/tilezen/joerd/blob/master/docs/attribution.md). |
| Noise in moving backgrounds 6, 8 and 9 | `assets/live/*.frag` | After "Hash without Sine", Copyright (c) 2014 David Hoskins, MIT License. |
| Pairing (SPAKE2) | `Spake.java` | Own Java that follows BoringSSL, Copyright 2016 The BoringSSL Authors, Apache License 2.0. |
| Instruments | `assets/ambient`, `res/raw/start_*.mp4` | [VSCO 2 Community Edition](https://github.com/sgossner/VSCO-2-CE), Versilian Studios, Sam Gossner & Simon Dalzell, CC0 1.0. Some through tiny-orchestra 0.2.0, CC0 1.0. |
| Letters in the startup animation | `res/raw/start_*.mp4` | [Outfit](https://github.com/Outfitio/Outfit-Fonts), Copyright 2021 The Outfit Project Authors, SIL Open Font License 1.1. Used as a picture only. |
| Test stubs | `test/helpers/stubs/androidx` | Small, mostly empty classes with the names of AndroidX Test (The Android Open Source Project, Apache License 2.0), only so that the tests compile. Not in the apps. |

Backgrounds 1, 3, 4 and 5, the logo, the startup animation and the control sounds are our own work.

## Only in old versions in the git history

| Part | Source and licence |
|---|---|
| `assets/outfit-opladen.ttf` | Outfit, a subset of the font, Copyright 2021 The Outfit Project Authors, SIL Open Font License 1.1. |
| `assets/bediening/android1-*.wav` | The Android Open Source Project, Apache License 2.0, changed. |
| Code that uses scrcpy and Conscrypt | The files themselves are not in this repository. scrcpy: Genymobile and Romain Vimont, Apache License 2.0. Conscrypt: Google, Apache License 2.0. |

The sound styles called google1, google2, steam1 and steam2 in old versions were made by ourselves. They contain nothing from Google or Valve.
