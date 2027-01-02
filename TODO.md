# To do

Known work that we have postponed. Nothing here is needed to use or build the apps. Remove an item when it is done, and leave the numbers of the others as they are, because they refer to each other.

Paths are the ones in use when this was written (1 January 2027). If a file has moved, look for its new name.

## 1. Move the build and the tests to Gradle

**Now:** there is no Gradle or Maven. `build.sh`, `phone/build.sh` and `sim/build.sh` call `aapt2`, `javac`, `dalvik-exchange`, `zipalign` and `apksigner` themselves. The tests are ordinary JUnit and Robolectric tests, but `test/download_libraries.py` downloads their libraries and `test/run_tests.sh` compiles and starts them.

**Why change:** Gradle does this work already, and Android contributors expect `./gradlew test` and a project that opens in Android Studio.

**Keep in mind:**

- There are three apps: the TV app (root), the phone app (`phone/`) and the simulator (`sim/`). `shared/` is shared code.
- The simulator is built from the source and resources of both other apps, and merges the three `translations.txt` files. The first file that has a key wins; `tools/check_translations.py` makes sure that the same key has the same texts everywhere.
- The TV app contains the finished phone app as `assets/phone-app.apk`, with its version in `assets/phone-app.txt`. So the phone app has to be built first. `PHONE_APK` can supply one that was already released.
- The package in the source differs from the installed app ID, for example `dimattie123.vistryx.launcher` and `dimattie123.vistryx`. Keep the app IDs and the signing key the same, or updates stop working.
- `WITHOUT_SERVICE=1` builds the TV app without the accessibility service.
- `tools/check_translations.py` has to keep running before every build.
- Minimum Android version 26, target 34, Java 8 language level.
- `test/helpers/stubs/androidx` holds stand-ins for AndroidX Test. They can probably go once the real library is a test dependency.

**Done when:** all three apps build and the tests run with Gradle, on Linux and Mac, the README describes it, and `test/download_libraries.py`, `test/run_tests.sh` and the `build.sh` files are gone.

Until then, `test/download_libraries.py` and `test/run_tests.sh` work; their first lines explain how to use them. Gradle has to cover the same things: the tests run on Android 8 to 17, and the downloads are checked against `test/checksums.txt`. Use Robolectric 4.19 or newer: older versions sometimes make Java crash when the tiles are loaded.

## 6. Explain in the README how to run the tests

The README explains how to build the apps, but not how to test them. It should name the steps, the size of the downloads and which tests need which Android version. Write this after item 1, or the steps will change again.

## 7. The last Dutch: the old names

The code, comments, log messages, scripts and test messages are in English. The tests still contain Dutch interface texts, because they run the app in Dutch and look for those texts. They also use Dutch sample names for devices and apps, such as `Mijn tablet`. That is fine. One test looks for app icons in `test/.cache/iconen`, a folder that nothing in the project makes; rename it together with whoever has that folder.

**Old names that are still needed.** Apps up to beta-22 used Dutch names. These stay in the code so nobody loses settings or has to pair again:

| What | Where | Can go when |
| --- | --- | --- |
| Pairing words `"gsm"`, `"bewijs gsm"`, `"geheim"`, … | `Link.Words.OLD`, `Link.connectOld`, and the second attempt in `Conn.session` | nobody uses a phone or TV app up to beta-22 any more |
| Saved settings `geheim`, `taal`, `rapport`, `tik`, `taalwens`, `zacht`, `tvwissel:`, `tvtip:`, `simulatie` | the calls to `Saved.open` and `Saved.rename`, `Store`, `res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml` | nobody updates from beta-22 or older, or puts back a backup of it |
| The folder `tegels` with saved tiles | `Tiles.tidy` | the same |
| Build options `GSM_APK` and `ZONDER_DIENST`, and the test key `proef.jks` | `build.sh`, `tools/signing-key.sh` | everyone who builds the app uses the new names |

Don't remove them just because they are Dutch. The tests `olderApps` and `keepsOldSettings` check that they work.

## 8. Add `AGENTS.md`, `CONTRIBUTING.md` and `SECURITY.md`

**On hold:** don't start on these until the owner says so.

- `AGENTS.md`: how the project is put together, how to build and test it, and the rules above about what must not be renamed.
- `CONTRIBUTING.md`: how to report a problem, propose a change and add or correct a translation.
- `SECURITY.md`: how to report a security problem privately, and which versions get fixes.

## 9. Replace texts that are glued together from pieces

**Ask DiMattie123 first:** this changes how texts are built in about 45 places, and the new sentences need a check in all five languages. See the questions at the end of this item.

**Now:** 49 keys end in `Prefix` or `Suffix`. They are not whole texts, but pieces of a sentence that the code joins to a value. Two of them, `about.namePrefix` and `appWindow.closedSuffix`, are not used at all (see item 11).

Example, in `BatteryView.java`:

```java
t("battery.levelPrefix") + level + "%" + (plugged ? t("battery.chargerConnectedSuffix") : "")
```

With 80% and the charger connected, this gives `"Battery "` + `80` + `"%"` + `", charger connected"`.

**Why change it:**

- **Word order is fixed.** The translator only gets `"Battery "` and `", charger connected"`. A language that wants "Charger connected, battery at 80%" cannot have that, because the order is in the code. The current five languages are close enough to get by; a new language may not be.
- **A piece makes no sense on its own.** `" connected"` or `"%, right "` can't be translated well without reading the code. The adjective may even need another form, depending on what comes before it.
- **Spaces matter.** Many pieces start or end with a space. If an editor or a translation website removes it, words stick together. `tools/check_translations.py` compares those spaces, but only against the Dutch text.
- **Plurals are only half solved.** The code chooses between "1 app" and a number + `" apps"`. Languages with more than two plural forms, such as Polish, don't fit.

**What would change:** each group of pieces becomes one key with the whole sentence, with `{0}` and `{1}` for the values. `Language.t` already replaces those.

```
battery.level                   Battery {0}%
battery.levelChargerConnected   Battery {0}%, charger connected
```

```java
plugged ? t("battery.levelChargerConnected", level) : t("battery.level", level)
```

People should see the same texts as before, except where a translation gets better.

**Why it is not a quick find and replace:**

- **Pieces are shared.** `common.versionPrefix` is used with three different endings, `joystick.percentRightPrefix` in two sentences, and `network.connectedViaPrefix` both with and without `network.noInternetSuffix`. Each combination needs its own whole sentence.
- **Optional parts multiply.** A sentence with one optional part needs two keys, and with two optional parts up to four. In `SettingsMenu.java`, the controller line adds the battery only if the controller reports it.
- **Every sentence has to be made again in five languages.** Joining the old pieces gives a first version, but someone who knows the language should read it.
- **Values can come from other people or devices**, such as the name of a phone or an app. A name that contains `{1}` must not be filled in a second time. `t(key, a, b)` handles that; keep it that way.
- **There are at most two values.** A sentence with three, such as version + year + maker, needs another version of `t`.
- **Tests look for the joined Dutch texts**, such as `"Disney+, nog open"`. They should still pass without changes, and that is a good check that nothing moved.
- **Not every piece needs this.** `"Simulation: "` or `": on"` in front of or behind a value works as a label in most languages. Start with the real sentences: `battery.*`, `network.*`, `phone.*`, `joystick.*`, `remote.connect.*` and `remote.pairing.*`.

To find them all:

```
grep -rnE 't\("[A-Za-z.]*(Prefix|Suffix)"\)' src shared phone/src sim/src
```

**Questions for DiMattie123:**

1. Are more languages planned? If not, this has little urgency.
2. Should all pieces go, or only the real sentences?
3. Who checks the new French, Spanish and German sentences?

**Done when:** no sentence is joined from pieces any more, the pieces are gone from the `translations.txt` files, and the tests pass.

## 10. Stop using row titles as internal labels

**Ask DiMattie123 first:** this is in the code that remembers the focus and moves apps, so the owner should agree and try it with a controller. See the questions at the end of this item.

**Now:** every app tile on the home screen has a hidden label (an Android *tag*) made of the title of its row and the ID of the app. The title is the translated text on the screen:

| Language | Label of the same tile |
| --- | --- |
| Dutch | `Jouw apps\|t.disney/.Main` |
| English | `Your apps\|t.disney/.Main` |
| German | `Deine Apps\|t.disney/.Main` |

All of this is in `TvActivity.java`:

- `homePage()` passes the translated title to `row()`, which passes it on through `strip()` to `card()`. There the label is made: `name + "|" + a.id`.
- `menu()` compares the start of the label with the translated title, to decide whether "Move left" and "Move right" appear. Tiles in the "Still open" row can't be moved.
- `rebuild()`, and the code that moves an app, search for the tile with the same label to put the focus back.

**Why change it:** a text for people is also used as a name for the code.

- **Two rows with the same title get mixed up.** If a translator gives "Your apps" and "Still open" the same title, the same app has the same label in both rows. The focus can then jump to the wrong row, and the move options can appear in a row where they don't belong. Nothing warns the translator.
- **A label stops matching when the language changes**, because the title in it is from the old language.
- **Changing a text can break tests.** `TvTest.java` has 16 labels with a Dutch title, such as `"Nog open|t.disney/.Main"`.

It works today: the row titles are different from each other in all five languages. So this prevents a future bug; it does not fix one that people have now.

**What would change:** each row gets a fixed internal name that is never shown or translated, for example `favorites`, `open`, `media`, `games` and `other`. `row()` gets that name next to the title, and the label becomes `favorites|t.disney/.Main` in every language. Nothing changes on the screen, and saved settings are not affected, because these labels are never saved.

**Why it needs care, although it is a small change:**

- **All places have to change together.** If the label is made in the new way but compared in the old way, the move options disappear without an error.
- **The focus depends on it.** With a controller there is no pointer, so a focus that jumps makes the app hard to use. Try it on a real device: open a tile's menu, move an app left and right, and close an app in the "Still open" row.
- **The same kind of label is used elsewhere**, such as `grid|…`, `tab:…`, `key:…` and `web:…`. The new names must not clash with those.
- **The 16 labels in `TvTest.java` change too.** Normally a test that needs changing is a warning, so check each one.

**Questions for DiMattie123:**

1. Is there a reason to use the title, or did it just grow this way?
2. Are these row names fine: `favorites`, `open`, `media`, `games`, `other`?
3. Can you try it with a controller on a real DeX device before it is released?

**Done when:** no label contains a translated text, the tests pass, and moving and closing apps works with a controller.

## 11. Remove texts that nothing uses

**Ask DiMattie123 first:** some of these may be meant for a feature that is still planned. See the questions at the end of this item.

**Now:** 20 texts in the `translations.txt` files are not used by the app they belong to. They are probably left over from screens that were changed or removed. For example, `apps.rowRecentlyOpened` ("Recently opened") is translated into all five languages, but the app has no such row.

Not used anywhere (16):

| Key | English text | File |
| --- | --- | --- |
| `about.namePrefix` | VISTRYX TV | TV |
| `appWindow.closedSuffix` | closed | TV |
| `apps.rowRecentlyOpened` | Recently opened | TV |
| `bluetooth.detectedAutomatically` | Mouse and keyboard are detected automatically | TV |
| `controller.button.menuShort` | Menu | TV |
| `controller.button.viewShort` | View | TV |
| `joystick.normal` | Normal | TV |
| `service.allFine` | Everything is fine. | TV |
| `service.offAfterUpdate` | This happens after every update. Without the service, VISTRYX TV doesn't open by itself and the Xbox button doesn't work in other apps. Follow these steps in order: | TV |
| `tiles.logo` | Logo | TV |
| `welcome.continueToService` | Continue, and turn on the service | TV |
| `remote.connect.retry` | Try again | phone |
| `remote.demo.tap` | Tap | phone |
| `remote.pairing.pair` | Pair | phone |
| `remote.pairing.sixDigits` | 6 digits | phone |
| `common.new` | New | TV and phone |

Extra copies in `phone/assets/translations.txt` (4). The TV app uses these, but the phone app does not, so only the copy in the phone file can go:

- `common.later`
- `common.ok`
- `common.search`
- `common.yourApps`

**Why change it:** users never see these texts and they do no harm, but whoever adds a language translates them for nothing.

**How:** `python3 -I tools/check_translations.py` lists the unused keys per file. Delete the lines that are not needed, then run the check and the tests again. `common.new` is in both files, so delete it in both.

**Questions for DiMattie123:**

1. Is any of these texts meant for something that is still planned?
2. Can the rest be deleted?

**Done when:** the check lists no unused keys, or only the ones that are kept on purpose.

## 12. Bug: the on-screen keyboard shows Dutch words in every language

**Now:** the on-screen keyboard of the TV app always shows a few Dutch words, also when the app is set to English, French, Spanish or German:

- **The help line under the keys**, such as `B typen  •  Y wissen  •  X spatie  •  Menu enter  •  A sluiten`. `Buttons.keyboardHint()` makes it, `DexHomeService` passes it to `KeyboardView`, and that draws it.
- **The space bar**, which says `spatie`. That word is in `KeyboardView.java`, where the keys are drawn.

**Why it happens:** these words are fixed in the code and do not go through `Language.t`. `tools/check_translations.py` only checks texts that do, so it can't see them. `TvTest` walks through the screens of the app in a fake language to find such texts, but the keyboard is a separate window above other apps and is not part of that walk.

**How to see it:** set the app to English, open another app on DeX, and select a text field with a controller.

**Fix:**

- Space bar: use the existing key `keyboard.space`. Its text starts with a capital ("Space"), and the key now shows small letters, so decide which one it should be.
- Help line: add keys for the four actions, for example `keyboard.hintType`, `keyboard.hintErase`, `keyboard.hintSpace` and `keyboard.hintClose`. "Enter" is the same in every language. Get the texts when the keyboard opens, not once at the start, or a language change won't be visible.
- German and French words are longer. Check that the help line still fits under the keys.
- Have someone who knows the language check the French, Spanish and German words.
- `TvTest` checks the exact Dutch help line. That check should keep passing in Dutch. Add one for another language, and add the keyboard to the walk in the fake language.

**Done when:** the keyboard has no Dutch words in the other four languages, and a test checks that.

## 13. Bug: some buttons of Android and of other apps are only recognised in a few languages

The accessibility service looks at buttons of Android and of other apps. Android shows those in the language of the device, not in the language of VISTRYX TV. In some places the code only knows the words for English, Dutch, French, Spanish and German. On a device in another language, such as Italian, Portuguese or Polish, these features can fail without a message.

| What | Where | Other languages |
| --- | --- | --- |
| Noticing that you close an app yourself (the cross of a window, the taskbar) | `Closing.close()`: `close`, `sluiten`, `afsluiten`, `sluit`, `fermer`, `cerrar`, `schließen`, `beenden` | **Not recognised.** The app can stay in the "Still open" row although you closed it. |
| "Close all" | `Closing`: `all`, `alle`, `alles`, `tout`, `todo`, `todas` | **Not recognised.** The same problem, for all open apps. |
| Buttons that close something else, such as a menu or keyboard | `Closing.close()`: `menu`, `panel`, `paneel`, `keyboard`, `toetsenbord`, … | These words are only an exception to the first row, so they have to change with it. |
| The full screen button of a video | `Nodes.FULL`, and the words for "pause" in `Nodes.look()` | **Partly.** The button is also found by its internal name (`fullscreen`), but not every app gives it one. |
| "Force stop" on the App info page | `Nodes.forceStop()`, `Nodes.STOP` | **Mostly works.** The code first asks Settings for the name of the button (`force_stop`) in the language of the device. The list `STOP` is only used if that fails. |

**Keep the current words, including the Dutch ones, until the fix is in.** They are not forgotten Dutch: without them these features stop working on devices in those languages.

**Fix, in this order of preference:**

1. **Recognise the button by something that is the same in every language.** `Closing.button()` already reads the internal name of a button, and `Nodes.look()` does that for full screen. First collect which names Samsung uses for the close buttons. The problem report already contains them.
2. **Ask Android for the word in the language of the device**, as `Nodes.names()` does for "Force stop". Do the same with the texts for "Close" and "Close all" of `com.android.systemui` and the DeX desktop.
3. **Use the list of words only if both fail.**

**Why it needs care:**

- The internal names and text names are Samsung's. They are not documented and can change with every One UI version, so the word list stays useful as a last resort.
- `Closing.button()` only reads the internal name on the new DeX (`Can.newDex()`). On older versions the service is allowed to see less, see the comments in the `service.xml` files. Don't add permissions just for this: that also changes what we tell people about privacy.
- A wrong match is worse than no match: the service could take an ordinary button for a close button.
- Languages without spaces between words, such as Japanese and Chinese, don't work with the current way of matching whole words.

**How to test:** set the device (not only the app) to a language that is not in the list, such as Italian. Open two apps from VISTRYX TV and close one with the cross of its window and one from the taskbar: both have to leave the "Still open" row. Then close an app from VISTRYX TV, and try full screen of a video from the phone. Repeat it in Dutch and English. Add tests for the words to `TvTest`.

**Done when:** closing apps and full screen work on a device in a language that is not in the lists.

## 14. Ask DiMattie123 about testing with two emulators

[test/EMULATORS.md](test/EMULATORS.md) explains a way to test the finished apps on a computer: one emulator is the TV, the other the phone, and a second display takes the place of DeX. We used it on 2 January 2027 to check that pairing and saved settings still work after the change to English names, between beta-22 and the new version.

**Why ask:** the repository had nothing about testing with emulators. DiMattie123 knows how the apps were tested until now, and has real DeX devices to compare with.

**Questions for DiMattie123:**

1. Did you already test in some other way that we should write down?
2. Is a second display with Android's own desktop close enough to DeX to be useful, or does it behave differently on points that matter?
3. Should this be a fixed step before a release, when pairing, saved settings or the manifest change?
4. Is it worth turning into a script? It is now done by hand, and a script would depend on key presses and texts on the screen.
5. Can you repeat the update from beta-22, signed with the release key, on a real DeX device and a real phone? The emulators can't show that.

**Done when:** DiMattie123 has answered, and the guide is corrected, kept or removed.

## 17. Bug: without "Appear on top", showing the PIN repeats endlessly

**When:** on Android 8 to 10 with DeX on a second display, if "Appear on top" is not allowed for VISTRYX TV, VISTRYX TV is not the screen in view, and a new phone wants to pair. From Android 11 on, that permission isn't needed.

**What happens:** the app can't show the PIN above the other app, and tries again at once, without a pause, until the pairing ends. In a test on Android 10 it did about 71,000 attempts in less than 25 seconds. On a real device that can make it slow or warm; we have not tried that.

It also blocks the solution that is already in the code. If the PIN is not visible after 0.7 seconds, `checkPin` should try once more and then open VISTRYX TV, so you see the PIN there. Every new attempt cancels that check, so it never runs and you never see the PIN.

**Why it happens:** two methods in `DexHomeService.java` keep starting each other.

1. `placePin()` can't show the PIN (`pinView` is null), so it calls `dropScreen()` to start with a clean screen.
2. `dropScreen()` sees that a PIN is still wanted and puts `pinAgain` in the queue, which runs `placePin()` again. That goes back to step 1.

`removePin()`, which runs in every round, cancels `checkPin`.

**Fix:** `dropScreen()` has to keep putting the PIN back when something else removes the screen, for example when the display changes. But it must not do that when `placePin()` itself called it, because that already tries again and then leaves it to `checkPin`. For example, remove `pinAgain` from the queue at the end of `placePin()`. Not earlier: `screen()`, which `placePin()` also uses, calls `dropScreen()` as well. Look at the call in `checkPin` too: it calls `dropScreen()` and then `placePin()`.

**How to see it:** `FuzzTest.network` gets stuck on Android 8 and 10 if you leave out `TvTest.realDevice()` in `FuzzTest.up()`, which allows "Appear on top". The log then repeats `Could not show the window` and `No layer above other apps`.

**How to test the fix:**

- Add a test to `TvAndroid10Test`, next to `withoutOverlay`: no permission, another app in view, and a phone that asks to pair. Count the attempts: there should be only a few. After that VISTRYX TV has to open and show the PIN.
- Check that the PIN still comes back if the display changes during pairing, and that `pinWhereYouSeeIt` and `unseenPinsDoNotCount` still pass.
- Try it on a real device with Android 9 or 10 if there is one.

**Done when:** pairing without the permission makes only a few attempts, the PIN appears in VISTRYX TV, and a test checks both.

## 18. Keep the test key in Android's usual place

**Ask DiMattie123 first:** anyone who already has a test version installed may have to remove it once, with its settings. See the questions at the end of this item.

**Now:** without a key of your own (`KEYSTORE`), `tools/signing-key.sh` makes a test key in a folder that only this project uses: `~/.vistryx/test.jks`. If there is an older `~/.vistryx/proef.jks` and no `test.jks`, it keeps using that one.

**What we want:** use `~/.android/debug.keystore`, the test key that Android Studio and Gradle also use.

**Why change it:**

- Android developers know that place, and many already have the key. The project then no longer adds a folder of its own to someone's home folder.
- Builds from our scripts and from Android Studio or Gradle on the same computer get the same key, so one can be installed over the other. That also makes the move to Gradle (item 1) easier.
- It stays outside the source code, so it survives a new clone, all copies of the project share it, and it can't be published by accident.

**What would change:**

| | Now | After |
| --- | --- | --- |
| File | `~/.vistryx/test.jks` | `~/.android/debug.keystore` |
| Password of the file and the key | `test-signing-key` | `android` |
| Name of the key (alias) | `test` | `androiddebugkey` |
| Owner in the key | `CN=VISTRYX TV test version` | `CN=Android Debug,O=Android,C=US` |

The password is the same for everybody and not a secret. This key is only for testing.

- `tools/signing-key.sh`: use the file if it exists, and otherwise make it with exactly the values above. Android Studio and Gradle expect those. **Never replace or change a file that is already there:** other Android projects on the same computer use it too.
- Update the places that name the old path: the first lines of `build.sh`, "Signing key" in `README.md` and `LEESMIJ.nl.md`, and the row about `proef.jks` in item 7.
- The three `build.sh` files read the key through `tools/signing-key.sh`, so their signing commands can stay as they are.

**Why it needs care:**

- **Android refuses an update that has another key.** Someone with a test version signed with the old key has to remove the app first. That deletes its settings and paired phones, and turns off the accessibility service.
- **Copying the old key to the new place is not a solution.** It has another password and name, and could replace the key of other projects.
- **The release key does not change.** Whoever makes the releases uses `KEYSTORE` and `KEYSTORE_PASS`. Without those, the build signs with the test key, as it does now, and that version can't update the released app.
- **The guide for two emulators keeps its own key** in `test/.cache/emulators`, which is thrown away after the test.

**Questions for DiMattie123:**

1. Is there a reason for `~/.vistryx`, or can we use Android's usual place?
2. Do you, or people who test for you, have a version installed that is signed with `proef.jks` or `test.jks`?
3. If so, which do you prefer?
   - Everyone removes the test version once, and we stop using `~/.vistryx`. This is the simplest.
   - The script keeps using an old key if it finds one, and only new people get the usual place. Nobody loses settings, but the old code stays and not everyone has the same kind of key.
4. Are the releases signed with a key of your own, and not with `proef.jks`? If they are signed with `proef.jks`, that key must be kept, or nobody can update any more.
5. Does the release key have a backup in a safe place? If it is lost, people have to remove the app before they can install a new version.

**How to test:** use a temporary home folder, so your own keys are not touched. Try it without a key, with an existing `debug.keystore`, with an old key if we keep supporting those, and with `KEYSTORE` set. Check each time which key was used with `apksigner verify --print-certs`, that an existing key file has not changed, and that a second build can be installed over the first.

**Done when:** DiMattie123 has agreed, all three apps build with `~/.android/debug.keystore`, an existing file there is never changed, and the documentation names the new place.
