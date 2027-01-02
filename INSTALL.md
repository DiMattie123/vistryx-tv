# Installing and setting up VISTRYX TV

31 December 2026 · version Beta 22 · DiMattie123 · [Nederlands](nl/INSTALLEREN.nl.md)

[Back to the project page](README.md) · **[Watch the installation video](video/VISTRYX-TV-installation-EN.mp4)** (2.5 minutes)

The videos and pictures were made with Beta 21. Beta 22 works the same. Only the file names now end in 22.

VISTRYX TV Beta gives Samsung DeX on your TV a home screen that you control with a controller, mouse, keyboard or phone. Look up your device below and open only the steps that go with it.

Good to know: some banking apps may block themselves while this app is installed. This is probably because of the Accessibility service: Android lets such a service see what is on the screen, and some banking apps are strict about that. VISTRYX TV needs it for certain functions in DeX, such as OK in YouTube, full screen and closing apps. It doesn’t save what is on your screen or send it anywhere. If your banking app blocks itself, uninstall VISTRYX TV.

> ⚠️ This is a beta made by DiMattie123. You use it at your own risk. It is not a Samsung product. Beta 22 is the first version on GitHub. It works the same as Beta 21, but its source is public. Beta 21 has been tried on one real device so far: a Tab S7 FE with Android 14, with DeX on the screen of the tablet itself. It opened by itself in full screen there, and OK opened a video in YouTube, a video went to full screen and apps closed. It has also been tried on a TV. Some apps aren’t made for use on a TV, so the buttons may not work everywhere in them. Use the touchpad in the Remote instead. Test versions before it ran on two real devices. On a Tab S7 FE with Android 14, VISTRYX TV opened by itself and filled the whole screen, and using a phone as a mouse, closing apps and putting a YouTube video in full screen worked too. On a Galaxy S26 with Android 17, VISTRYX TV opened by itself in full screen, and so did most apps you open from it. Everything else has only been tried on a computer. [The project page](README.md#what-has-been-tested-and-what-we-still-need) shows this per Android version.

## What you need

- A Samsung with DeX, on Android 8 or newer.
- A TV or monitor, with a USB-C hub or adapter with HDMI, or wireless DeX.
- A controller, mouse, keyboard or second phone to control it.

Not every Samsung has DeX on a TV. The Tab S9 FE, S10 FE and S10 Lite have no HDMI output, for example, and the Z Flip7 FE and Z Flip models before the Z Flip7 are out too. Check [Samsung’s list](https://www.samsung.com/us/support/answer/ANS10001972).

## Which files

**Download:** on the [Releases page](../../releases). Only get the files there.

| File | Where to install | Required? |
| --- | --- | --- |
| VISTRYX-TV-Beta-22.apk | On the device that runs DeX | Yes |
| VISTRYX-TV-Remote-Beta-22.apk | On another phone, as a remote | No |

## Which steps to follow

Find your device in the list. The letter is your set of steps. If there are several, check which Android version you have under **Settings > About phone (or tablet) > Software information**. If you have installed all updates, it is usually the last letter.

### Galaxy S

| Device | Android | Steps |
| --- | --- | --- |
| S8, S8+ | 8 to 9 | A (8), B (9) |
| S9, S9+ | 8 to 10 | A (8), B (9 and 10) |
| S10e, S10, S10+, S10 5G | 9 to 12 | B (9 and 10), C (11 and 12) |
| S20, S20+, S20 Ultra, S20 FE | 10 to 13 | B (10), C (11 and 12), D (13) |
| S21, S21+, S21 Ultra | 11 to 15 | C (11 and 12), D (13), E (14 and 15) |
| S21 FE | 12 to 16 | C (12), D (13), E (14 and 15), F (16) |
| S22, S22+, S22 Ultra | 12 to 16 | C (12), D (13), E (14 and 15), F (16) |
| S23, S23+, S23 Ultra, S23 FE | 13 to 17 | D (13), E (14 and 15), F (16 and 17) |
| S24, S24+, S24 Ultra, S24 FE | 14 to 17 | E (14 and 15), F (16 and 17) |
| S25, S25+, S25 Ultra, S25 Edge | 15 to 17 | E (15), F (16 and 17) |
| S25 FE | 16 to 17 | F |
| S26, S26+, S26 Ultra | 16 to 17 | F |
| S26 FE | 17 | F |

### Galaxy Note and A

| Device | Android | Steps |
| --- | --- | --- |
| Note8 | 8 to 9 | A (8), B (9) |
| Note9 | 8.1 to 10 | A (8.1), B (9 and 10) |
| Note10, Note10+ | 9 to 12 | B (9 and 10), C (11 and 12) |
| Note20, Note20 Ultra | 10 to 13 | B (10), C (11 and 12), D (13) |
| A90 5G | 9 to 12 | B (9 and 10), C (11 and 12) |

### Galaxy Z Fold, Flip and TriFold

| Device | Android | Steps |
| --- | --- | --- |
| Fold (the first one) | 9 to 12 | B (9 and 10), C (11 and 12) |
| Z Fold2 | 10 to 13 | B (10), C (11 and 12), D (13) |
| Z Fold3 | 11 to 15 | C (11 and 12), D (13), E (14 and 15) |
| Z Fold4 | 12 to 16 | C (12), D (13), E (14 and 15), F (16) |
| Z Fold5 | 13 to 17 | D (13), E (14 and 15), F (16 and 17) |
| Z Fold6, Z Fold Special Edition | 14 to 17 | E (14 and 15), F (16 and 17) |
| Z Fold7, Z Flip7, Z TriFold | 16 to 17 | F |
| Z Fold8, Z Fold8 Ultra, Z Flip8 | 17 | F |

### Galaxy Tab

| Device | Android | Steps |
| --- | --- | --- |
| Tab S4 | 8.1 to 10 | A (8.1), B (9 and 10) |
| Tab S5e, Tab Active Pro | 9 to 11 | B (9 and 10), C (11) |
| Tab S6 | 9 to 12 | B (9 and 10), C (11 and 12) |
| Tab S7, S7+, Tab Active3 | 10 to 13 | B (10), C (11 and 12), D (13) |
| Tab S7 FE | 11 to 14 | C (11 and 12), D (13), E (14) |
| Tab S8, S8+, S8 Ultra | 12 to 16 | C (12), D (13), E (14 and 15), F (16) |
| Tab S9, S9+, S9 Ultra | 13 to 17 | D (13), E (14 and 15), F (16 and 17) |
| Tab S10+, S10 Ultra | 14 to 17 | E (14 and 15), F (16 and 17) |
| Tab S11, S11 Ultra, Tab A11+ | 16 to 17 | F |
| Tab S12+, S12 Ultra | 17 | F |

If your device is not listed, Samsung does not name it as a device with DeX on a TV. Android 17 is being released in stages, so you may not have it yet.

### If you only know your Android version

| Android | One UI | Steps |
| --- | --- | --- |
| 8 and 8.1 | Before One UI | A |
| 9 and 10 | 1 and 2 | B |
| 11 and 12 | 3 and 4 | C |
| 13 | 5 | D |
| 14 and 15 | 6 and 7 | E |
| 16 and 17 | 8 and 9 | F |

## Install and turn on VISTRYX TV Beta

Do this on the device that runs DeX. Tap your set of steps to open it. Menu names can differ a little per model. The name of the service follows the language of your device. Is the app in the wrong language? Tap the button with the globe at the very top of the setup screen.

**With or without the service: you choose.** The VISTRYX TV accessibility service is off until you turn it on. The home screen, your apps, search, backgrounds and settings work without it.

**Only with the service:** VISTRYX TV opens by itself, VISTRYX TV and your apps go full screen by themselves, you close apps with one press, your controller works in other apps, and your phone can be the remote.

**Without the service,** skip these steps: 4 and 6 in A, 4 and 5 in B, 4 in C, 4 to 6 in D, and 5 to 7 in E and F. After starting DeX, open VISTRYX TV Beta yourself with its icon. The first time, choose **Continue** there. **See the extra features** explains the service.

### Before the first installation

The first time, two checks can stop the app. Turn them off just before you install, and straight back on after installing. You can do that before you set anything up.

Google recommends keeping Play Protect on. Only turn it off if you trust this file.

- **Play Protect,** on every Android version: **Play Store > your profile picture > Play Protect > Settings > Scan apps with Play Protect**.
- **Auto Blocker,** from Android 14: **Settings > Security and privacy > Auto Blocker**.

![Sketch of the switches for Play Protect and Auto Blocker: off before the first installation, straight back on after installing](images/en/06-auto-blocker.jpg)

> ⚠️ Never turn off your protection for files from anywhere else, and never because someone asks you to on the phone or in a message.

### What the screens look like

The VISTRYX TV screens below come from the app itself. The Android and Samsung screens are sketches, so yours can look a little different.

**The first time you open the app,** you choose your language.

![Choosing the language in VISTRYX TV Beta](images/en/02-language.jpg)

**Then you see the setup screen.** At the top is the switch for your phone, and below it are the buttons for the service.

![The setup screen of VISTRYX TV on the device, with the switch for your phone off and on](images/en/03-setup-phone.jpg)

**Turning on the service on Android 13 to 17:** steps 4 to 6 in D, and 5 to 7 in E and F.

![The three buttons in the app, with a sketch of each step in the Android settings](images/en/04-service-13.jpg)

**Turning on the service on Android 8 to 12:** step 4 in A, B and C.

![The buttons in the app on Android 12 and older](images/en/05-service-old.jpg)

**On your TV, without the service,** this appears the first time. Choose **Continue** or look at the extra features.

![The welcome screen of VISTRYX TV on the TV](images/en/07-welcome.jpg)

### Your steps

<details>
<summary><b>A. Android 8 and 8.1</b></summary>

1. Turn **Play Protect** off for a moment, as explained above. Then open **VISTRYX-TV-Beta-22.apk**, for example in My Files > Downloads.
2. Does Android ask permission for this source? Choose **Settings**, turn on **Allow from this source** and go back.
3. Choose **Install** and turn **Play Protect** straight back on. Then open the app and choose your language. You then see the setup screen of VISTRYX TV.
4. Tap **Open accessibility**. Find **VISTRYX TV Beta: opening and controller** among the services, turn it on and confirm.
5. Start DeX. VISTRYX TV opens by itself. This can take half a minute.
6. Then look in the VISTRYX TV Beta app on your device again. If it shows **Appear on top**, tap **Give permission**.

On an S9 with Android 8, DeX probably only works with a DeX Station or DeX Pad, not with a regular HDMI adapter.

</details>

<details>
<summary><b>B. Android 9 and 10</b></summary>

1. Turn **Play Protect** off for a moment, as explained above. Then open **VISTRYX-TV-Beta-22.apk**, for example in My Files > Downloads.
2. Does Android ask permission for this source? Choose **Settings**, turn on **Allow from this source** and go back.
3. Choose **Install** and turn **Play Protect** straight back on. Then open the app and choose your language. You then see the setup screen of VISTRYX TV.
4. Tap **Open accessibility** and choose **Installed services**. Turn on **VISTRYX TV Beta: opening and controller** and confirm.
5. Go back to VISTRYX TV Beta. Under **Appear on top**, tap **Give permission** and turn it on. Without it you only see the PIN and the pointer in VISTRYX TV itself.
6. Start DeX. VISTRYX TV opens by itself. This can take half a minute.

</details>

<details>
<summary><b>C. Android 11 and 12</b></summary>

1. Turn **Play Protect** off for a moment, as explained above. Then open **VISTRYX-TV-Beta-22.apk**, for example in My Files > Downloads.
2. Does Android ask permission for this source? Choose **Settings**, turn on **Allow from this source** and go back.
3. Choose **Install** and turn **Play Protect** straight back on. Then open the app and choose your language. You then see the setup screen of VISTRYX TV.
4. Tap **Open accessibility** and choose **Installed services** or **Installed apps**. Turn on **VISTRYX TV Beta: opening and controller** and confirm.
5. Start DeX. VISTRYX TV opens by itself. This can take half a minute.

</details>

<details>
<summary><b>D. Android 13</b></summary>

1. Turn **Play Protect** off for a moment, as explained above. Then open **VISTRYX-TV-Beta-22.apk**, for example in My Files > Downloads.
2. Does Android ask permission for this source? Choose **Settings**, turn on **Allow from this source** and go back.
3. Choose **Install** and turn **Play Protect** straight back on. Then open the app and choose your language. You then see the setup screen of VISTRYX TV, with three buttons.
4. Tap **1. Accessibility** and choose **Installed apps**. Tap the grey **VISTRYX TV Beta: opening and controller** and close the message. This has to come first, otherwise the option in the next step does not appear.
5. Go back and tap **2. Apps**. Choose **VISTRYX TV Beta**, tap **⋮** at the top right and choose **Allow restricted settings**.
6. Go back and tap **3. Accessibility**. Choose **Installed apps** again, turn on **VISTRYX TV Beta: opening and controller** and confirm.
7. Start DeX. VISTRYX TV opens by itself. This can take half a minute.

</details>

<details>
<summary><b>E. Android 14 and 15</b></summary>

1. Turn **Play Protect** and **Auto Blocker** off for a moment, as explained above. Auto Blocker stops every app from outside the Play Store and Galaxy Store.
2. Open **VISTRYX-TV-Beta-22.apk**, for example in My Files > Downloads.
3. Does Android ask permission for this source? Choose **Settings**, turn on **Allow from this source** and go back.
4. Choose **Install** and turn **Play Protect** and **Auto Blocker** straight back on. Then open the app and choose your language. You then see the setup screen of VISTRYX TV, with three buttons.
5. Tap **1. Accessibility** and choose **Installed apps**. Tap the grey **VISTRYX TV Beta: opening and controller** and close the message. This has to come first, otherwise the option in the next step does not appear.
6. Go back and tap **2. Apps**. Choose **VISTRYX TV Beta**, tap **⋮** at the top right and choose **Allow restricted settings**.
7. Go back and tap **3. Accessibility**. Choose **Installed apps** again, turn on **VISTRYX TV Beta: opening and controller** and confirm.
8. Start DeX. VISTRYX TV opens by itself. This can take half a minute.

</details>

<details>
<summary><b>F. Android 16 and 17 (the new DeX)</b></summary>

1. Turn **Play Protect** and **Auto Blocker** off for a moment, as explained above. Auto Blocker stops every app from outside the Play Store and Galaxy Store.
2. Open **VISTRYX-TV-Beta-22.apk**, for example in My Files > Downloads.
3. Does Android ask permission for this source? Choose **Settings**, turn on **Allow from this source** and go back.
4. Choose **Install** and turn **Play Protect** and **Auto Blocker** straight back on. Then open the app and choose your language. You then see the setup screen of VISTRYX TV, with three buttons.
5. Tap **1. Accessibility** and choose **Installed apps**. Tap the grey **VISTRYX TV Beta: opening and controller** and close the message. This has to come first, otherwise the option in the next step does not appear.
6. Go back and tap **2. Apps**. Choose **VISTRYX TV Beta**, tap **⋮** at the top right and choose **Allow restricted settings**.
7. Go back and tap **3. Accessibility**. Choose **Installed apps** again, turn on **VISTRYX TV Beta: opening and controller** and confirm.
8. Connect your TV, unlock your device and choose Start if Samsung DeX asks. Do you only see a copy of your screen? Choose **Settings > Connected devices > Samsung DeX > Connected display** and then **Extend**.
9. You first see the DeX desktop for a moment, then VISTRYX TV opens. This can take half a minute.

VISTRYX TV asks for the whole screen and opens other apps as large as the screen. If an app still opens in a window, tap Samsung’s full screen button in the title bar yourself: the second from the right, with the four corners. From One UI 8.5 you can hide the taskbar under Settings > Connected devices > Samsung DeX > Connected display > Auto hide taskbar. According to Samsung, DeX Station and DeX Pad no longer work with One UI 8. On an S26 with Android 17, VISTRYX TV itself opened in full screen, and so did most apps you open from it. While an app opens, a card with “Opening” and the name of the app covers the small window. That card, and full screen for an app that starts with a message such as a privacy question, have not been confirmed on a real device with Android 16 or 17 yet.

</details>

## Starting DeX

Connect your TV and unlock your device. The first time, tap **Start**. If nothing appears, swipe down with two fingers and tap the **DeX** icon. Wireless works too: tap **DeX** and choose your TV.

## Set up VISTRYX TV

You don’t have to change anything to get started. On your TV, open the settings with the gear, or with the Menu button on your controller.

| What you want | Where |
| --- | --- |
| Pair a controller, mouse or keyboard | Settings > Bluetooth |
| Joystick as a mouse or as arrows | Settings > Controller > Joystick and mouse |
| Your phone as a remote | Settings > Phone |
| Stop VISTRYX TV opening by itself | Settings > Samsung DeX > Always open with Samsung DeX |
| English, Dutch, French, Spanish or German | Settings > System > App language, or the button with the globe at the top of the setup screen on your device |
| Hide the DeX taskbar | Settings > Samsung DeX > DeX taskbar |
| Open apps in their own TV screen or the normal one | Settings > Apps > TV screens of apps |
| Close an open app | Press Y or right-click on a tile with a green dot and choose Close app. On Android 8 to 15, the app then sends no notifications until you open it again. |
| Show or hide the “Still open” row | Settings > Apps > Show the “Still open” row |
| Turn the service on or off | Settings > Samsung DeX > VISTRYX TV service |
| Turn sound effects on or off, or make them louder or softer | Settings > Sound > Sound effects |
| Put a video in full screen with your phone | Start the video in an app. In VISTRYX TV Remote Beta, press “Full screen of the video” under Buttons, or the small button at the bottom right of the touchpad under Mouse. If nothing happens, press it again. It doesn’t work in every app. |

![The settings of VISTRYX TV on the TV, opened at Appearance](images/en/12-appearance.jpg)

**Xbox controller:** A opens, B goes back, X searches, Y shows options and the Xbox button takes you back to VISTRYX TV. In other apps, the joystick only works as a mouse from Android 14.

**Bluetooth search** also asks for your location on Android 11 and older, because Android requires it there. From Android 12 it asks for **Nearby devices**.

## What the permissions do

- **Accessibility:** lets VISTRYX TV open by itself, and lets your controller and phone work in other apps too. The service sees which app is in front, which buttons you press and what you click. On Android 12 and older it also reads the buttons and fields of that app. On Android 16 and 17 it looks where the window of an app you opened is, to tap its full screen or close button, and it sees which title bar button you click. On Android 8 to 15 it reads the app’s page in Settings when you close an app from VISTRYX TV, to tap Force stop there. When you press the button for full screen of a video on your phone, it reads the buttons of the app in front at that moment, on every Android version, to press the right one. When you press OK in YouTube, the service reads what is selected there at that moment and taps it, because YouTube doesn’t open a video with the OK key. Android only allows this together with the right to read every screen. The service reads nothing beyond what is listed here. It stores none of this and sends nothing to the internet.
- **Appear on top** (Android 8.1 to 10): shows the PIN, the pointer and messages above other apps.
- **Internet and network:** only for the connection with your phone on your own Wi-Fi. VISTRYX TV sends nothing to the internet.

Prefer not to turn on the accessibility service? Then open VISTRYX TV Beta yourself in DeX with its icon. What works then and what doesn’t is explained above the steps.

## Your phone as a remote

**[Watch the video about the remote](video/VISTRYX-TV-Remote-installation-EN.mp4)** (2 minutes)

This is optional and only works if the VISTRYX TV service is on. The phone needs Android 8 or newer, but not DeX. It does not ask for accessibility.

<details>
<summary><b>Samsung phone</b></summary>

1. The first time, Play Protect may show a message for this app too. If it stops the installation, turn it off for a moment, as explained under “Before the first installation”. From Android 14: if **Auto Blocker** is on under **Settings > Security and privacy**, turn it off for now.
2. Open **VISTRYX-TV-Remote-Beta-22.apk** in My Files > Downloads.
3. Does Android ask permission for this source? Choose **Settings**, turn on **Allow from this source** and go back.
4. Choose **Install**.
5. Turn **Auto Blocker** and Play Protect straight back on if you turned them off.

</details>

<details>
<summary><b>Another brand</b></summary>

1. Open **VISTRYX-TV-Remote-Beta-22.apk** in the Files app or from your browser. The first time, Play Protect may show a message for this app too. If it stops the installation, turn it off for a moment, as explained under “Before the first installation”.
2. Does Android ask permission for this source? Choose **Settings**, turn on **Allow from this source** and go back.
3. Choose **Install**.

Did you turn Play Protect off? Turn it straight back on after installing. The app has not been tried on any other brand yet. An iPhone won’t work.

</details>

### Pair with your TV

1. Connect your phone and the DeX device to the same Wi-Fi. Don’t use a guest network.
2. Before you start DeX, open VISTRYX TV Beta on the device itself and turn on “Use my phone as soon as DeX starts” at the top. You then don’t need a mouse or controller to get started. Is DeX already running? Then, on your TV, choose **Settings > Phone** and turn on **Phone as remote**.
3. Open **VISTRYX TV Remote Beta** on your phone, choose your language and then your device in the list.
4. Your TV now shows a 6-digit PIN. Type that PIN on your phone. After the sixth digit it pairs by itself, there is no button to press. If VISTRYX TV Beta is open on the screen of the device itself, the PIN shows there too.

![The PIN on the TV, the empty field on the phone where you type it, and the same PIN filled in](images/en/09-pin.jpg)

![The phone app: choosing a device, the buttons and the touchpad with the full screen button at the bottom right](images/en/10-remote.jpg)

Is your device not in the list? Choose **Enter an address yourself** and type the address shown on your TV under **Settings > Phone**.

## If it doesn’t work

| What you see | What to do |
| --- | --- |
| Auto Blocker stops the installation | Turn it off for now, install, and turn it back on. You need to do this again for an update. |
| Play Protect: app blocked to protect your device | This can happen the first time, because the app comes from outside the Play Store and asks for sensitive permissions. See **Before the first installation** above the steps. |
| The service is grey, or it says Restricted setting | Follow the three buttons in VISTRYX TV Beta in order. Don’t see ⋮? Then open Settings > Apps > VISTRYX TV Beta yourself. |
| VISTRYX TV doesn’t open by itself | Check that the service is still on. Then choose **Open the battery settings of VISTRYX TV** in VISTRYX TV Beta and set the battery to **Unrestricted**. |
| Your TV shows a copy of your screen | Tap the DeX icon in the quick settings. From One UI 8, also choose Extend, see steps F. |
| Your phone can’t find the TV | Check that DeX is running, that the service is on and that both devices are on the same Wi-Fi. |
| App not installed, without a reason | Check that the file downloaded completely, and that you have Android 8 or newer. |
| An app doesn’t work well in its TV screen | Press Y on its tile and turn the TV screen off. The app then opens in its normal screen. |
| Your phone’s pointer or the PIN doesn’t appear over other apps | Turn the VISTRYX TV service off and on once while DeX is on. This will probably help, mainly on Android 11 to 13, but it has not been confirmed on a real device yet. On Android 8.1 to 10, first check that Appear on top is allowed. |
| OK on your phone doesn’t open a video in YouTube | Wait a few seconds after pressing OK, because Beta 21 tries several ways in turn. This worked on a Tab S7 FE with DeX on its own screen. If nothing happens, use the touchpad in VISTRYX TV Remote Beta and tap the video with the pointer. |
| You see the Android settings while an app closes | You don’t need to do anything. A card covers the settings. With Beta 21 that worked on a Tab S7 FE with DeX on its own screen too. Do you still see them? Send a report. |

**Prefer not to turn Play Protect off?** Then it is fine to stop here. Never leave it off after installing.

**Advanced Protection** on Android 17 only allows real accessibility tools under Accessibility. The VISTRYX TV service can’t be turned on then. Leave that protection on and open VISTRYX TV yourself.

**Brazil, Indonesia, Singapore and Thailand.** Google is introducing stricter rules there for apps from unregistered makers. VISTRYX TV Beta may be refused because of this.

## Report a problem

![The report screen of VISTRYX TV with the two options and the Copy button](images/en/14-report.jpg)

1. Keep DeX running on your TV and open **Settings > System > About VISTRYX TV > Report about this device**. If that doesn’t work, choose **View report** in VISTRYX TV Beta on your device itself.
2. Choose **Something doesn’t work** or **Report a language mistake**.
3. Write what you did and what you saw. For a language mistake: the wrong text, where you saw it and what it should say.
4. Tap **Copy**.
5. Open **[New issue](../../issues/new/choose)** in the browser on the same device. Pick the form that fits. You need a free GitHub account.
6. Press and hold in the big text box, tap **Paste** and send the form.

**You can post the report with peace of mind.** VISTRYX TV puts no personal details in it: not your name, e-mail address, phone number, location, passwords or messages, and not the names of your apps, Wi-Fi or phone. It does contain your device model, your Android version, your screens, your VISTRYX TV settings and what the app did. Nothing is sent by itself, and you can read everything first.

**A video or photos** are optional. The form has a separate field for them. Keep a video under 10 MB. Everyone can read and watch what you post, so check that no messages, names or faces are visible.

What we most want to know: does VISTRYX TV open by itself, does it fill your whole TV, and do your controller and phone work?

## Update or remove

**Update:** install the new file over the old one. Your settings stay. If Android turned the service off, follow the steps for the service again.

**Play Protect can stay on when you update.** It may show a message with three choices: don’t install, let Play Protect scan the app, or continue without scanning. Let it scan the app or continue without scanning. **Auto Blocker** does have to be off for a moment again.

**Updating the remote:** it doesn’t update itself. Install the new file on your phone yourself, over the old one. Follow the same steps as the first time.

**Remove:**

1. Choose **Settings > Apps > VISTRYX TV Beta > Uninstall**. The service goes with it.
2. Do the same with VISTRYX TV Remote Beta.
3. Search Settings for **Install unknown apps** and turn the source off again, for example My Files or Chrome.
4. Check that **Auto Blocker** and **Play Protect** are back on.

## Sources

Checked on 28 December 2026. The Android versions per device come from Wikipedia’s tables, the list of devices with DeX from Samsung.

- [Samsung: Auto Blocker](https://www.samsung.com/us/support/answer/ANS10003636)
- [Samsung: starting DeX](https://www.samsung.com/us/support/answer/ANS00062657/)
- [Samsung: TV shows a copy of the screen](https://www.samsung.com/us/support/troubleshoot/TSG10007466/)
- [Samsung: installing unknown apps](https://www.samsung.com/us/support/troubleshoot/TSG10001913/)
- [Google: restricted settings](https://support.google.com/android/answer/12623953?hl=en)
- [Google: Play Protect](https://support.google.com/googleplay/answer/2812853?hl=en)
- [Google: developer registration](https://developer.android.com/developer-verification)
- [The Hacker News: Advanced Protection in Android 17](https://thehackernews.com/2026/10/android-17-advanced-protection-locks.html?hl=en)

* [Samsung: which devices have DeX](https://www.samsung.com/us/support/answer/ANS10001972)
* [Wikipedia: One UI versions per device](https://en.wikipedia.org/wiki/One_UI)

Samsung, Samsung DeX and DeX are trademarks of Samsung Electronics. VISTRYX TV is not made, approved or sponsored by Samsung.
