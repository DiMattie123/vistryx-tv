# To do

Known work that we have postponed. Nothing here is needed to use or build the apps. Remove an item when it is done.

Paths are the ones in use when this was written (1 January 2027). If a file has moved, look for its new name: `gedeeld/` is planned to become `shared/`, and `gsm/` to become `phone/`.

## 1. Move the build and the tests to Gradle

**Now:** there is no Gradle or Maven. `build.sh`, `gsm/build.sh` and `sim/build.sh` call `aapt2`, `javac`, `dalvik-exchange`, `zipalign` and `apksigner` themselves. The tests are ordinary JUnit and Robolectric tests, but `test/get.py` downloads their libraries and `test/runtest.sh` compiles and starts them.

**Why change:** Gradle does this work already, and Android contributors expect `./gradlew test` and a project that opens in Android Studio.

**Keep in mind:**

- There are three apps: the TV app (root), the phone app (`gsm/`) and the simulator (`sim/`). `gedeeld/` is shared code.
- The simulator is built from the source and resources of both other apps, and merges the three `taal.txt` files. The first file that has a text wins.
- The TV app contains the finished phone app as `assets/gsm-app.apk`, with its version in `assets/gsm-app.txt`. So the phone app has to be built first. `GSM_APK` can supply one that was already released.
- The package in the source differs from the installed app ID, for example `dimattie123.vistryx.launcher` and `dimattie123.vistryx`. Keep the app IDs and the signing key the same, or updates stop working.
- `ZONDER_DIENST=1` builds the TV app without the accessibility service.
- `test/taal.py` has to keep running before every build.
- Minimum Android version 26, target 34, Java 8 language level.
- `test/stubs/androidx` holds stand-ins for AndroidX Test. They can probably go once the real library is a test dependency.

**Done when:** all three apps build and the tests run with Gradle, on Linux and Mac, the README describes it, and `test/get.py`, `test/runtest.sh` and the `build.sh` files are gone.

Gradle would replace items 2 to 6. Fix those separately only if the tests are needed before the move.

## 2. `test/get.py`: an interrupted download leaves a broken file

`dl()` opens the target file before the download starts. If you stop the script, an empty or partial `.jar` can stay behind. The next run sees that the file exists and skips it.

**Fix:** download to a temporary name in the same folder and rename it when it is complete.

**Until then:** if the tests complain about a broken jar, delete `test/.cache/lib` and run the script again.

## 3. `test/get.py`: no checksums, and errors look like success

- Downloads are not compared with a checksum. Maven publishes one next to every file, but fixed SHA-256 values in the repository are safer, because they also catch a file that was replaced at the source.
- Failed downloads are only printed as `ERR`. The script still ends with exit code 0, so a script or CI run carries on without the library.

**Fix:** check every file, and end with a non-zero exit code if anything failed.

## 4. `test/get.py`: most Android versions are missing

Each simulated Android version needs its own `android-all-instrumented` file. The script downloads only Android 14 (SDK 34) and 15 (SDK 35), and `runtest.sh` runs offline, so the other tests cannot start.

| SDK | Android | Used by |
| --- | --- | --- |
| 26 | 8.0 | `OldTest`, `OldPhoneTest`, `SimTest` |
| 29 | 10 | `OldTest`, `OldPhoneTest` |
| 31 | 12 | `OldTest` |
| 33 | 13 | `A13Test`, `NewPhoneTest` |
| 36 | 16 | `S26Test`, `S26PhoneTest`; needs Robolectric 4.16 |
| 37 | 17 | `A17Test`, `A17PhoneTest`; needs Robolectric 4.18 |

The script only knows Robolectric 4.14.1. For the other two, `runtest.sh` expects a second folder through `LIB=<folder>`, but nothing fills that folder.

**Fix:** let the script take the Robolectric and Android versions as arguments. The files are 150 to 200 MB each, so don't download all of them by default.

**Also:** `runtest.sh` copies these files from `test/.cache/lib` to `test/.cache/rl`, so they take up space twice. Check whether Robolectric can read them from one folder.

## 5. `test/runtest.sh`: does not work properly on a Mac

The line that adds `<uses-sdk>` to the test manifest uses `sed "0,/…/"`. Only GNU `sed` (Linux) supports that. On a Mac it gives no error, but leaves the line out, so the tests run without the right target version.

**Fix:** do the replacement with a few lines of Python, which the build needs anyway. Then run the tests on both Linux and Mac.

## 6. `test/runtest.sh`: compile errors are hidden

`runtest.sh compile` ends with `| grep … || true` and a plain `exit`, so it reports success even when `javac` fails. The errors are shown, but a script or CI run does not notice them.

**Fix:** keep the exit code of `javac` and return it.

## 7. Explain in the README how to run the tests

The README explains how to build the apps, but not how to test them. It should name the steps, the size of the downloads and which tests need which Android version. Write this after item 1, or the steps will change again.
