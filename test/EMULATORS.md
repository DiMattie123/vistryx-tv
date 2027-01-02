# Test the real apps in two emulators

An emulator is a program that runs a complete virtual Android device on your computer. This guide uses two: one is the DeX device with the TV app, the other is the phone with VISTRYX TV Remote. You install the finished apps and use them as a person would.

It adds to the tests in this folder and does not replace them, and it does not replace a real DeX device:

| | `test/run_tests.sh` | Two emulators | Real devices |
| --- | --- | --- | --- |
| What runs | The code of the apps, inside a test program that imitates Android | The finished, installed apps on real Android | The finished apps on Samsung's Android |
| DeX | Imitated by the tests | A second display with Android's own desktop | Real |
| How | Automatic, many small cases | By hand, or with `adb` commands | By hand |
| Good for | Every change | Changes to pairing, saved settings, updates and the manifest | Before every release |

We first did this on 2 January 2027, on a Mac with an Apple chip and two emulators with Android 17. Other systems have not been tried yet.

## What you can test like this

- Installing the apps, and a **real update** from an older version: do the settings, the language and the paired phones stay?
- Pairing with the PIN, a wrong PIN, and connecting again without a PIN.
- An **old phone app with a new TV app, and the other way around**.
- Finding the TV on the network, and entering an address yourself.
- Encryption and saved settings as Android itself does them.
- The accessibility service: does Android start it, and does it still run after an update?
- The TV screens, with the arrow keys, Enter and Back, in every language.
- Buttons of the remote that do something you can check, such as the volume.
- Crashes, with `adb logcat -b crash`.

## What you can't test like this

- **Samsung DeX.** The second display only looks like it to our app. Samsung's DeX desktop, its taskbar and window buttons, its full screen behaviour, One UI and DeX on the tablet's own screen are all missing.
- Whether VISTRYX TV opens by itself when you connect a real cable or wireless display.
- Anything that depends on Samsung's names or buttons, such as noticing that you close an app in DeX.
- A real TV or monitor: HDMI, overscan, resolution and refresh rate.
- A real Wi-Fi network: a slow or busy one, a guest network, or a router that keeps devices apart.
- A real controller, mouse or Bluetooth device, and how the phone vibrates and feels.
- Speed, battery use and sound quality.
- An update over the version from Releases: that needs the release key. With a test key you can only update a version that you built yourself with the same key.
- Android versions you have no system image for. One run only says something about that one version.

So a good result here is **not** a 📱 in the table "What has been tested" of the [README](../README.md).

## What you need

- The Android SDK with the emulator, `platform-tools`, and one virtual device. Android Studio's Device Manager can make one. We used a "Medium Phone" with Android 17.
- About 4 GB of free memory for two emulators with 2 GB each.
- The tools to build the apps, see "Build it yourself" in the [README](../README.md). On a Mac, `dalvik-exchange` does not exist; we used a small script with that name that passes the work on to `d8` from the Android SDK.

`-read-only` lets you start the same virtual device twice and forgets the apps and settings of this test when you close it. If you never started that device before, the emulator does make its usual files in the folder of the device.

## 1. Build the old and the new version

Run all commands in this guide from the main folder of the project. The key and the old version go in `test/.cache/emulators`, which Git ignores.

Use **one key for both**, or Android refuses the update. Make one just for testing. Keep `$PWD` in the path, because the build scripts work from other folders:

```bash
mkdir -p test/.cache/emulators/old
export KEYSTORE="$PWD/test/.cache/emulators/test.jks" KEYSTORE_PASS=throwaway
keytool -genkeypair -keystore "$KEYSTORE" -storepass "$KEYSTORE_PASS" -keypass "$KEYSTORE_PASS" \
  -alias test -keyalg RSA -keysize 2048 -validity 1000 -dname "CN=test"
```

Build the old version from its tag, in a folder of its own:

```bash
git archive beta-22 | tar -x -C test/.cache/emulators/old
(cd test/.cache/emulators/old && bash build.sh)
```

Build the new version with a higher version number:

```bash
VERSION_CODE=23 VERSION_NAME=beta-23 bash build.sh
```

| | TV app | Phone app |
| --- | --- | --- |
| Old (beta-22) | `test/.cache/emulators/old/out/dex-tv.apk` | `test/.cache/emulators/old/gsm/out/remote.apk` |
| New | `out/dex-tv.apk` | `phone/out/remote.apk` |

## 2. Start the two emulators

Find the name of your virtual device with `emulator -list-avds`. Start the TV first, wait until it has started, and then start the phone. When we started both at the same moment, one of them stopped with an error.

```bash
emulator -avd YOUR_DEVICE -read-only -no-snapshot -port 5582 &
adb -s emulator-5582 wait-for-device
```

```bash
emulator -avd YOUR_DEVICE -read-only -no-snapshot -port 5580 &
adb -s emulator-5580 wait-for-device
```

Add `-no-window -no-audio` if you don't need to see them. These two shortcuts keep the rest readable:

```bash
tv() { adb -s emulator-5582 "$@"; }
phone() { adb -s emulator-5580 "$@"; }
```

## 3. Imitate DeX on the TV emulator

Give it a second display with a desktop:

```bash
tv shell settings put global overlay_display_devices 1920x1080/160
tv shell settings put global force_desktop_mode_on_external_displays 1
```

Install the TV app and turn on its service. On a real device you do that by hand in Android's settings:

```bash
tv install test/.cache/emulators/old/out/dex-tv.apk
tv shell settings put secure enabled_accessibility_services dimattie123.vistryx/dimattie123.vistryx.launcher.DexHomeService
tv shell settings put secure accessibility_enabled 1
```

The TV app accepts this as DeX because it sees a desktop or its own TV screen on a second display (`Dex.learn`). No change to the app is needed. If the TV screen does not appear, start it there yourself. The new display was number 2 for us; `tv shell dumpsys display` shows yours.

```bash
tv shell am start --display 2 -n dimattie123.vistryx/dimattie123.vistryx.launcher.MainActivity
```

## 4. Control and look at the TV

Send keys to display 2, as a remote would:

```bash
tv shell input -d 2 keyevent DPAD_DOWN
tv shell input -d 2 keyevent ENTER
```

To see the screen, look up the long number of "Overlay #1" and use it for a screenshot:

```bash
tv shell dumpsys SurfaceFlinger --display-id
tv exec-out screencap -p -d THE_LONG_NUMBER > tv.png
```

`uiautomator dump` gives the texts of most screens, but **not the PIN card**. Read the PIN from a screenshot.

Touch sometimes does nothing on the second display, so use the keys. Check where the focus is before you press Enter, or you open another app.

## 5. Pair the phone

1. On the TV: choose a language, close the welcome message, and turn on the remote in Settings > Phone.
2. Install the phone app with `phone install …` and open it.
3. The TV should appear in the list by itself. If it does not, run `tv forward tcp:8775 tcp:8775`, choose "Enter an address yourself" on the phone and type `10.0.2.2:8775`. Inside an emulator, `10.0.2.2` is your computer.
4. Choose the TV, read the PIN from the TV and type it on the phone. Be quick: the PIN expires after a while.

To check that the phone connects again without a PIN, close the app completely and open it:

```bash
phone shell am force-stop dimattie123.vistryx.remote
phone shell am start -n dimattie123.vistryx.remote/dimattie123.vistryx.remote.RemoteActivity
```

## 6. What to check

Before an update, change a few settings on both sides, so you can see whether they stay. We used the language and sound effects on the TV, and the language and "Vibrate on touch" on the phone. Install an update with `install -r`, which keeps the data:

```bash
tv install -r out/dex-tv.apk
```

| Start with | Do | Expect |
| --- | --- | --- |
| Old phone, old TV | Wrong PIN, then the right one | Refused, then connected |
| The same | Update the TV, open the phone app again | Connected without a PIN, TV settings kept |
| The same | Update the phone too | Connected without a PIN, phone settings kept |
| Old phone, old TV, paired | Update only the phone | Connected without a PIN |
| New phone, old TV | Wrong PIN, right PIN, then update the TV | Refused, connected, connected without a PIN |
| Old phone, new TV | Pair | Connected |
| New phone, new TV | Pair | Connected |

`adb uninstall` removes an app with its settings, for a fresh start. It also turns the service off, sometimes only a few seconds after you install the app again. If Settings > Phone on the TV says "VISTRYX TV service: Off", or the phone does not find the TV, turn the service on again with the two commands from step 3.

At the end, this should show nothing about VISTRYX on either device:

```bash
tv logcat -d -b crash
phone logcat -d -b crash
```

## 7. Close the emulators

```bash
tv emu kill
phone emu kill
```

The temporary key and the old version are in `test/.cache/emulators`. You can remove that folder. Also forget the key in this terminal, or your next build still looks for it:

```bash
rm -r test/.cache/emulators
unset KEYSTORE KEYSTORE_PASS
```
