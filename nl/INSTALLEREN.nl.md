# VISTRYX TV installeren en instellen

31 december 2026 · versie Beta 22 · DiMattie123 · [English](../INSTALL.md)

[Terug naar de projectpagina](LEESMIJ.nl.md) · **[Bekijk de installatievideo](../video/VISTRYX-TV-installatie-NL.mp4)** (2,5 minuten)

De video’s en foto’s zijn gemaakt met Beta 21. Beta 22 werkt hetzelfde. Enkel de bestandsnamen eindigen nu op 22.

VISTRYX TV Beta geeft Samsung DeX op je tv een startscherm dat je met een controller, muis, toetsenbord of gsm bedient. Zoek hieronder je toestel op en open enkel het stappenplan dat erbij hoort.

Goed om te weten: sommige bank-apps kunnen zichzelf blokkeren zolang deze app geïnstalleerd is. Dat komt waarschijnlijk door de toegankelijkheidsdienst: Android laat zo’n dienst zien wat er op het scherm staat, en sommige bank-apps zijn daar streng op. VISTRYX TV heeft de dienst nodig voor bepaalde functies in DeX, zoals OK in YouTube, volledig scherm en apps sluiten. De app bewaart niet wat er op je scherm staat en stuurt het nergens naartoe. Blokkeert je bank-app zichzelf, verwijder VISTRYX TV dan.

> ⚠️ Dit is een bètaversie op eigen risico, gemaakt door DiMattie123. Het is geen product van Samsung. Beta 22 is de eerste versie op GitHub. Ze werkt hetzelfde als Beta 21, maar de broncode is openbaar. Beta 21 is nog maar op één echt toestel geprobeerd: een Tab S7 FE met Android 14, met DeX op het scherm van de tablet zelf. Daar opende ze vanzelf op volledig scherm, opende OK een video in YouTube, ging een video naar volledig scherm en sloten apps. Ze is ook op een tv geprobeerd. Sommige apps zijn niet gemaakt voor bediening op een tv, dus daar werken de knoppen misschien niet overal. Gebruik dan de touchpad van de Remote. Testversies daarvoor draaiden op twee echte toestellen. Op een Tab S7 FE met Android 14 opende VISTRYX TV vanzelf en vulde het hele scherm. Ook een gsm als muis gebruiken, apps sluiten en een YouTube-video op volledig scherm zetten werkten daar. Op een Galaxy S26 met Android 17 opende VISTRYX TV vanzelf op volledig scherm, net als de meeste apps die je er opent. Al de rest is enkel op een computer geprobeerd. Op [de projectpagina](LEESMIJ.nl.md#wat-is-getest-en-wat-zoeken-we-nog) zie je dit per Android-versie.

## Wat heb je nodig

- Een Samsung met DeX, met Android 8 of nieuwer.
- Een tv of monitor, met een USB-C-hub of adapter met HDMI, of draadloze DeX.
- Een controller, muis, toetsenbord of tweede gsm om te bedienen.

Niet elke Samsung heeft DeX op een tv. De Tab S9 FE, S10 FE en S10 Lite hebben bijvoorbeeld geen HDMI-uitgang, en ook de Z Flip7 FE en de Z Flip-modellen vóór de Z Flip7 vallen af. Kijk het na in de [lijst van Samsung](https://www.samsung.com/us/support/answer/ANS10001972).

## Welke bestanden

**Downloaden:** op de pagina [Releases](../../../releases). Haal de bestanden enkel daar op.

| Bestand | Waar installeren | Nodig? |
| --- | --- | --- |
| VISTRYX-TV-Beta-22.apk | Op het toestel waarop DeX draait | Ja |
| VISTRYX-TV-Remote-Beta-22.apk | Op een andere gsm, als afstandsbediening | Nee |

## Welk stappenplan volg je

Zoek je toestel in de lijst. De letter is je stappenplan. Staan er meerdere, kijk dan welke Android-versie je hebt bij **Instellingen > Info over telefoon (of tablet) > Software-informatie**. Heb je alle updates geïnstalleerd, dan is het meestal de laatste letter.

### Galaxy S

| Toestel | Android | Stappenplan |
| --- | --- | --- |
| S8, S8+ | 8 tot 9 | A (8), B (9) |
| S9, S9+ | 8 tot 10 | A (8), B (9 en 10) |
| S10e, S10, S10+, S10 5G | 9 tot 12 | B (9 en 10), C (11 en 12) |
| S20, S20+, S20 Ultra, S20 FE | 10 tot 13 | B (10), C (11 en 12), D (13) |
| S21, S21+, S21 Ultra | 11 tot 15 | C (11 en 12), D (13), E (14 en 15) |
| S21 FE | 12 tot 16 | C (12), D (13), E (14 en 15), F (16) |
| S22, S22+, S22 Ultra | 12 tot 16 | C (12), D (13), E (14 en 15), F (16) |
| S23, S23+, S23 Ultra, S23 FE | 13 tot 17 | D (13), E (14 en 15), F (16 en 17) |
| S24, S24+, S24 Ultra, S24 FE | 14 tot 17 | E (14 en 15), F (16 en 17) |
| S25, S25+, S25 Ultra, S25 Edge | 15 tot 17 | E (15), F (16 en 17) |
| S25 FE | 16 tot 17 | F |
| S26, S26+, S26 Ultra | 16 tot 17 | F |
| S26 FE | 17 | F |

### Galaxy Note en A

| Toestel | Android | Stappenplan |
| --- | --- | --- |
| Note8 | 8 tot 9 | A (8), B (9) |
| Note9 | 8.1 tot 10 | A (8.1), B (9 en 10) |
| Note10, Note10+ | 9 tot 12 | B (9 en 10), C (11 en 12) |
| Note20, Note20 Ultra | 10 tot 13 | B (10), C (11 en 12), D (13) |
| A90 5G | 9 tot 12 | B (9 en 10), C (11 en 12) |

### Galaxy Z Fold, Flip en TriFold

| Toestel | Android | Stappenplan |
| --- | --- | --- |
| Fold (de eerste) | 9 tot 12 | B (9 en 10), C (11 en 12) |
| Z Fold2 | 10 tot 13 | B (10), C (11 en 12), D (13) |
| Z Fold3 | 11 tot 15 | C (11 en 12), D (13), E (14 en 15) |
| Z Fold4 | 12 tot 16 | C (12), D (13), E (14 en 15), F (16) |
| Z Fold5 | 13 tot 17 | D (13), E (14 en 15), F (16 en 17) |
| Z Fold6, Z Fold Special Edition | 14 tot 17 | E (14 en 15), F (16 en 17) |
| Z Fold7, Z Flip7, Z TriFold | 16 tot 17 | F |
| Z Fold8, Z Fold8 Ultra, Z Flip8 | 17 | F |

### Galaxy Tab

| Toestel | Android | Stappenplan |
| --- | --- | --- |
| Tab S4 | 8.1 tot 10 | A (8.1), B (9 en 10) |
| Tab S5e, Tab Active Pro | 9 tot 11 | B (9 en 10), C (11) |
| Tab S6 | 9 tot 12 | B (9 en 10), C (11 en 12) |
| Tab S7, S7+, Tab Active3 | 10 tot 13 | B (10), C (11 en 12), D (13) |
| Tab S7 FE | 11 tot 14 | C (11 en 12), D (13), E (14) |
| Tab S8, S8+, S8 Ultra | 12 tot 16 | C (12), D (13), E (14 en 15), F (16) |
| Tab S9, S9+, S9 Ultra | 13 tot 17 | D (13), E (14 en 15), F (16 en 17) |
| Tab S10+, S10 Ultra | 14 tot 17 | E (14 en 15), F (16 en 17) |
| Tab S11, S11 Ultra, Tab A11+ | 16 tot 17 | F |
| Tab S12+, S12 Ultra | 17 | F |

Staat je toestel er niet bij, dan noemt Samsung het niet als toestel met DeX op een tv. Android 17 komt in stappen uit, dus misschien heb jij het nog niet.

### Enkel je Android-versie bekend

| Android | One UI | Stappenplan |
| --- | --- | --- |
| 8 en 8.1 | Nog geen One UI | A |
| 9 en 10 | 1 en 2 | B |
| 11 en 12 | 3 en 4 | C |
| 13 | 5 | D |
| 14 en 15 | 6 en 7 | E |
| 16 en 17 | 8 en 9 | F |

## VISTRYX TV Beta installeren en aanzetten

Doe dit op het toestel waarop DeX draait. Tik op jouw stappenplan om het te openen. Namen van menu’s kunnen per model wat verschillen; de Engelse naam staat erbij. De naam van de dienst volgt de taal van je toestel. Staat de app in de verkeerde taal? Tik op de knop met de wereldbol, helemaal bovenaan het instelscherm.

**Met of zonder de dienst: jij kiest.** De toegankelijkheidsdienst van VISTRYX TV staat uit tot je hem zelf aanzet. Het startscherm, je apps, zoeken, de achtergronden en de instellingen werken ook zonder.

**Enkel met de dienst:** VISTRYX TV opent vanzelf, VISTRYX TV en je apps gaan vanzelf naar volledig scherm, je sluit apps met één druk, je controller werkt in andere apps en je gsm kan als afstandsbediening dienen.

**Zonder de dienst** sla je deze stappen over: 4 en 6 in A, 4 en 5 in B, 4 in C, 4 tot 6 in D, en 5 tot 7 in E en F. Open VISTRYX TV Beta na het starten van DeX zelf met het icoon. Kies daar de eerste keer **Verder**. Bij **Extra functies bekijken** krijg je uitleg over de dienst.

### Voor de eerste installatie

De eerste keer kunnen twee controles de app tegenhouden. Zet ze uit net voor je installeert, en meteen na het installeren weer aan. Dat mag nog voor je iets instelt.

Google raadt aan om Play Protect aan te laten. Zet het enkel uit als je dit bestand vertrouwt.

- **Play Protect,** op elke Android-versie: **Play Store > je profielfoto > Play Protect > Instellingen > Apps scannen met Play Protect**.
- **Automatische blokkering** (Auto Blocker), vanaf Android 14: **Instellingen > Beveiliging en privacy > Automatische blokkering**.

![Schets van de schakelaars voor Play Protect en Automatische blokkering: uit voor de eerste installatie, meteen na het installeren weer aan](../images/nl/06-auto-blocker.jpg)

> ⚠️ Zet je beveiliging nooit uit voor bestanden van ergens anders, en nooit omdat iemand je dat aan de telefoon of in een bericht vraagt.

### Zo zien de schermen eruit

De schermen van VISTRYX TV hieronder komen uit de app zelf. De schermen van Android en Samsung zijn schetsen, dus die kunnen er bij jou wat anders uitzien.

**Als je de app voor het eerst opent,** kies je je taal.

![De taal kiezen in VISTRYX TV Beta](../images/nl/02-language.jpg)

**Daarna zie je het instelscherm.** Bovenaan staat de schakelaar voor je gsm, daaronder de knoppen voor de dienst.

![Het instelscherm van VISTRYX TV op het toestel, met de schakelaar voor je gsm uit en aan](../images/nl/03-setup-phone.jpg)

**De dienst aanzetten op Android 13 tot 17:** stap 4 tot 6 in D, en 5 tot 7 in E en F.

![De drie knoppen in de app, met een schets van elke stap in de instellingen van Android](../images/nl/04-service-13.jpg)

**De dienst aanzetten op Android 8 tot 12:** stap 4 in A, B en C.

![De knoppen in de app op Android 12 en ouder](../images/nl/05-service-old.jpg)

**Op je tv, zonder de dienst,** verschijnt dit de eerste keer. Kies **Verder** of bekijk de extra functies.

![Het welkomstscherm van VISTRYX TV op de tv](../images/nl/07-welcome.jpg)

### Jouw stappenplan

<details>
<summary><b>A. Android 8 en 8.1</b></summary>

1. Zet **Play Protect** even uit, zoals hierboven uitgelegd. Open daarna **VISTRYX-TV-Beta-22.apk**, bijvoorbeeld in Mijn bestanden > Downloads.
2. Vraagt Android toestemming voor deze bron? Kies **Instellingen**, zet **Toestaan van deze bron** (Allow from this source) aan en ga terug.
3. Kies **Installeren** en zet **Play Protect** meteen weer aan. Open dan de app en kies je taal. Je ziet het scherm **VISTRYX TV instellen**.
4. Tik op **Toegankelijkheid openen**. Zoek **VISTRYX TV Beta: openen en controller** bij de diensten, zet het aan en bevestig.
5. Start DeX. VISTRYX TV opent vanzelf. Dat kan een halve minuut duren.
6. Kijk daarna nog eens in de app VISTRYX TV Beta op je toestel. Staat er **Weergeven over andere apps**, tik dan op **Toestemming geven**.

Op een S9 met Android 8 werkt DeX waarschijnlijk enkel met een DeX Station of DeX Pad, en niet met een gewone HDMI-adapter.

</details>

<details>
<summary><b>B. Android 9 en 10</b></summary>

1. Zet **Play Protect** even uit, zoals hierboven uitgelegd. Open daarna **VISTRYX-TV-Beta-22.apk**, bijvoorbeeld in Mijn bestanden > Downloads.
2. Vraagt Android toestemming voor deze bron? Kies **Instellingen**, zet **Toestaan van deze bron** (Allow from this source) aan en ga terug.
3. Kies **Installeren** en zet **Play Protect** meteen weer aan. Open dan de app en kies je taal. Je ziet het scherm **VISTRYX TV instellen**.
4. Tik op **Toegankelijkheid openen** en kies **Geïnstalleerde services** (Installed services). Zet **VISTRYX TV Beta: openen en controller** aan en bevestig.
5. Ga terug naar VISTRYX TV Beta. Tik bij **Weergeven over andere apps** op **Toestemming geven** en zet het aan. Zonder zie je de pincode en de muispijl enkel in VISTRYX TV zelf.
6. Start DeX. VISTRYX TV opent vanzelf. Dat kan een halve minuut duren.

</details>

<details>
<summary><b>C. Android 11 en 12</b></summary>

1. Zet **Play Protect** even uit, zoals hierboven uitgelegd. Open daarna **VISTRYX-TV-Beta-22.apk**, bijvoorbeeld in Mijn bestanden > Downloads.
2. Vraagt Android toestemming voor deze bron? Kies **Instellingen**, zet **Toestaan van deze bron** (Allow from this source) aan en ga terug.
3. Kies **Installeren** en zet **Play Protect** meteen weer aan. Open dan de app en kies je taal. Je ziet het scherm **VISTRYX TV instellen**.
4. Tik op **Toegankelijkheid openen** en kies **Geïnstalleerde services** of **Geïnstalleerde apps** (Installed services, Installed apps). Zet **VISTRYX TV Beta: openen en controller** aan en bevestig.
5. Start DeX. VISTRYX TV opent vanzelf. Dat kan een halve minuut duren.

</details>

<details>
<summary><b>D. Android 13</b></summary>

1. Zet **Play Protect** even uit, zoals hierboven uitgelegd. Open daarna **VISTRYX-TV-Beta-22.apk**, bijvoorbeeld in Mijn bestanden > Downloads.
2. Vraagt Android toestemming voor deze bron? Kies **Instellingen**, zet **Toestaan van deze bron** (Allow from this source) aan en ga terug.
3. Kies **Installeren** en zet **Play Protect** meteen weer aan. Open dan de app en kies je taal. Je ziet het scherm **VISTRYX TV instellen**, met drie knoppen.
4. Tik op **1. Toegankelijkheid** en kies **Geïnstalleerde apps** (Installed apps). Tik op het grijze **VISTRYX TV Beta: openen en controller** en sluit de melding. Dit moet eerst, anders verschijnt de keuze van de volgende stap niet.
5. Ga terug en tik op **2. Apps**. Kies **VISTRYX TV Beta**, tik rechtsboven op **⋮** en kies **Beperkte instellingen toestaan** (Allow restricted settings).
6. Ga terug en tik op **3. Toegankelijkheid**. Kies weer **Geïnstalleerde apps**, zet **VISTRYX TV Beta: openen en controller** aan en bevestig.
7. Start DeX. VISTRYX TV opent vanzelf. Dat kan een halve minuut duren.

</details>

<details>
<summary><b>E. Android 14 en 15</b></summary>

1. Zet **Play Protect** en **Automatische blokkering** (Auto Blocker) even uit, zoals hierboven uitgelegd. Automatische blokkering houdt elke app van buiten de Play Store en Galaxy Store tegen.
2. Open **VISTRYX-TV-Beta-22.apk**, bijvoorbeeld in Mijn bestanden > Downloads.
3. Vraagt Android toestemming voor deze bron? Kies **Instellingen**, zet **Toestaan van deze bron** (Allow from this source) aan en ga terug.
4. Kies **Installeren** en zet **Play Protect** en **Automatische blokkering** meteen weer aan. Open dan de app en kies je taal. Je ziet het scherm **VISTRYX TV instellen**, met drie knoppen.
5. Tik op **1. Toegankelijkheid** en kies **Geïnstalleerde apps** (Installed apps). Tik op het grijze **VISTRYX TV Beta: openen en controller** en sluit de melding. Dit moet eerst, anders verschijnt de keuze van de volgende stap niet.
6. Ga terug en tik op **2. Apps**. Kies **VISTRYX TV Beta**, tik rechtsboven op **⋮** en kies **Beperkte instellingen toestaan** (Allow restricted settings).
7. Ga terug en tik op **3. Toegankelijkheid**. Kies weer **Geïnstalleerde apps**, zet **VISTRYX TV Beta: openen en controller** aan en bevestig.
8. Start DeX. VISTRYX TV opent vanzelf. Dat kan een halve minuut duren.

</details>

<details>
<summary><b>F. Android 16 en 17 (het nieuwe DeX)</b></summary>

1. Zet **Play Protect** en **Automatische blokkering** (Auto Blocker) even uit, zoals hierboven uitgelegd. Automatische blokkering houdt elke app van buiten de Play Store en Galaxy Store tegen.
2. Open **VISTRYX-TV-Beta-22.apk**, bijvoorbeeld in Mijn bestanden > Downloads.
3. Vraagt Android toestemming voor deze bron? Kies **Instellingen**, zet **Toestaan van deze bron** (Allow from this source) aan en ga terug.
4. Kies **Installeren** en zet **Play Protect** en **Automatische blokkering** meteen weer aan. Open dan de app en kies je taal. Je ziet het scherm **VISTRYX TV instellen**, met drie knoppen.
5. Tik op **1. Toegankelijkheid** en kies **Geïnstalleerde apps** (Installed apps). Tik op het grijze **VISTRYX TV Beta: openen en controller** en sluit de melding. Dit moet eerst, anders verschijnt de keuze van de volgende stap niet.
6. Ga terug en tik op **2. Apps**. Kies **VISTRYX TV Beta**, tik rechtsboven op **⋮** en kies **Beperkte instellingen toestaan** (Allow restricted settings).
7. Ga terug en tik op **3. Toegankelijkheid**. Kies weer **Geïnstalleerde apps**, zet **VISTRYX TV Beta: openen en controller** aan en bevestig.
8. Sluit je tv aan, ontgrendel je toestel en kies Start als Samsung DeX dat vraagt. Zie je enkel een kopie van je scherm? Kies **Instellingen > Verbonden apparaten > Samsung DeX > Verbonden scherm** (Connected devices > Samsung DeX > Connected display) en dan **Uitbreiden** (Extend).
9. Je ziet eerst even het bureaublad van DeX, daarna opent VISTRYX TV. Dat kan een halve minuut duren.

VISTRYX TV vraagt het hele scherm en opent andere apps zo groot als het scherm. Opent een app toch in een venster, tik dan zelf op Samsungs knop voor volledig scherm in de titelbalk: de tweede van rechts, met de vier hoekjes. Vanaf One UI 8.5 kan je de taakbalk verbergen bij Instellingen > Verbonden apparaten > Samsung DeX > Verbonden scherm > Taakbalk automatisch verbergen (Auto hide taskbar). DeX Station en DeX Pad werken volgens Samsung niet meer met One UI 8. Op een S26 met Android 17 opende VISTRYX TV zelf op volledig scherm, net als de meeste apps die je er opent. Terwijl een app opent, dekt een kaart met de naam van de app en “wordt geopend” het kleine venster af. Die kaart, en volledig scherm voor een app die met een melding begint zoals een privacyvraag, zijn nog niet bevestigd op een echt toestel met Android 16 of 17.

</details>

## DeX starten

Sluit je tv aan en ontgrendel je toestel. Tik de eerste keer op **Start**. Verschijnt er niets, veeg dan met twee vingers naar beneden en tik op het icoon **DeX**. Draadloos kan ook: tik op **DeX** en kies je tv.

## VISTRYX TV instellen

Je hoeft niets te veranderen om te beginnen. Op je tv open je de instellingen met het tandwiel, of met de Menu-knop van je controller.

| Wat je wilt | Waar |
| --- | --- |
| Controller, muis of toetsenbord koppelen | Instellingen > Bluetooth |
| Joystick als muis of als pijltjes | Instellingen > Controller > Joystick en muis |
| Je gsm als afstandsbediening | Instellingen > Gsm |
| VISTRYX TV niet vanzelf openen | Instellingen > Samsung DeX > Altijd openen bij Samsung DeX |
| Nederlands, Engels, Frans, Spaans of Duits | Instellingen > Systeem > Taal van de app, of de knop met de wereldbol bovenaan het instelscherm op je toestel |
| De taakbalk van DeX verbergen | Instellingen > Samsung DeX > Taakbalk van DeX |
| Apps openen in hun eigen tv-scherm of in het gewone | Instellingen > Apps > Tv-schermen van apps |
| Een open app sluiten | Druk op Y of klik rechts op een tegel met een groen bolletje en kies App sluiten. Op Android 8 tot 15 stuurt de app daarna geen meldingen tot je ze weer opent. |
| De rij “Nog open” tonen of verbergen | Instellingen > Apps > Rij “Nog open” tonen |
| De dienst aan- of uitzetten | Instellingen > Samsung DeX > Dienst van VISTRYX TV |
| Geluidseffecten aan- of uitzetten, of luider of stiller zetten | Instellingen > Geluid > Geluidseffecten |
| Een video op volledig scherm zetten met je gsm | Start de video in een app. Druk in VISTRYX TV Remote Beta bij Knoppen op “Volledig scherm van de video”, of bij Muis op de kleine knop rechtsonder op de touchpad. Gebeurt er niets, druk dan nog eens. Dat lukt niet in elke app. |

![De instellingen van VISTRYX TV op de tv, geopend bij Uiterlijk](../images/nl/12-appearance.jpg)

**Xbox-controller:** A is openen, B is terug, X is zoeken, Y toont opties en de Xbox-knop brengt je terug naar VISTRYX TV. De joystick werkt in andere apps pas als muis vanaf Android 14.

**Bluetooth zoeken** vraagt op Android 11 en ouder ook je locatie, omdat Android het daar zo regelt. Vanaf Android 12 vraagt het **Apparaten in de buurt**.

## Wat de toestemmingen doen

- **Toegankelijkheid:** hiermee opent VISTRYX TV vanzelf en werken je controller en gsm ook in andere apps. De dienst ziet welke app vooraan staat, welke knoppen je indrukt en waarop je klikt. Op Android 12 en ouder leest hij ook de knoppen en velden van die app. Op Android 16 en 17 kijkt hij waar het venster staat van een app die je opende, om op de knop voor volledig scherm of op het kruisje te tikken, en ziet hij op welke knop van de titelbalk je klikt. Op Android 8 tot 15 leest hij de pagina van een app in Instellingen als je die app vanuit VISTRYX TV sluit, om daar op Gedwongen stoppen te tikken. Druk je op je gsm op de knop voor volledig scherm van een video, dan leest hij op dat moment de knoppen van de app vooraan om op de juiste te drukken. Dat geldt voor elke Android-versie. Druk je op OK in YouTube, dan leest hij op dat moment wat daar gekozen is en tikt hij erop, omdat YouTube een video niet met de OK-toets opent. Android geeft dat enkel samen met het recht om elk scherm te lezen. Meer dan wat hier staat, leest de dienst niet. Hij bewaart niets van dit alles en stuurt niets naar het internet.
- **Weergeven over andere apps** (Android 8.1 tot 10): toont de pincode, de muispijl en meldingen boven andere apps.
- **Internet en netwerk:** enkel voor de verbinding met je gsm op je eigen wifi. VISTRYX TV stuurt niets naar het internet.

Wil je de toegankelijkheidsdienst niet aanzetten? Open VISTRYX TV Beta dan zelf in DeX met het icoon. Wat dan wel en niet werkt, lees je boven de stappenplannen.

## Je gsm als afstandsbediening

**[Bekijk de video over de afstandsbediening](../video/VISTRYX-TV-Remote-installatie-NL.mp4)** (2 minuten)

Dit is niet verplicht en werkt enkel als de dienst van VISTRYX TV aanstaat. De gsm heeft Android 8 of nieuwer nodig, maar geen DeX. De app vraagt geen toegankelijkheid.

<details>
<summary><b>Samsung-gsm</b></summary>

1. De eerste keer toont Play Protect misschien ook bij deze app een melding. Houdt het de installatie tegen, zet het dan even uit, zoals uitgelegd bij “Voor de eerste installatie”. Vanaf Android 14: staat **Automatische blokkering** (Auto Blocker) aan bij **Instellingen > Beveiliging en privacy**, zet ze dan tijdelijk uit.
2. Open **VISTRYX-TV-Remote-Beta-22.apk** in Mijn bestanden > Downloads.
3. Vraagt Android toestemming voor deze bron? Kies **Instellingen**, zet **Toestaan van deze bron** aan en ga terug.
4. Kies **Installeren**.
5. Zet **Automatische blokkering** en Play Protect meteen weer aan als je ze uitzette.

</details>

<details>
<summary><b>Ander merk</b></summary>

1. Open **VISTRYX-TV-Remote-Beta-22.apk** in de app Bestanden of vanuit je browser. De eerste keer toont Play Protect misschien ook bij deze app een melding. Houdt het de installatie tegen, zet het dan even uit, zoals uitgelegd bij “Voor de eerste installatie”.
2. Vraagt Android toestemming voor deze bron? Kies **Instellingen**, zet **Toestaan van deze bron** aan en ga terug.
3. Kies **Installeren**.

Zette je Play Protect uit? Zet het meteen na het installeren weer aan. De app is nog op geen enkel ander merk geprobeerd. Een iPhone kan niet.

</details>

### Koppelen met je tv

1. Verbind je gsm en het toestel met DeX met dezelfde wifi. Neem geen gastnetwerk.
2. Open VISTRYX TV Beta op het toestel zelf voor je DeX start, en zet bovenaan “Mijn gsm gebruiken zodra DeX start” aan. Dan heb je geen muis of controller nodig om te beginnen. Draait DeX al? Kies dan op je tv **Instellingen > Gsm** en zet **Gsm als afstandsbediening** aan.
3. Open **VISTRYX TV Remote Beta** op je gsm, kies je taal en daarna je toestel in de lijst.
4. Op je tv verschijnt nu een pincode van 6 cijfers. Tik die pincode in op je gsm. Na het zesde cijfer koppelt hij vanzelf, je hoeft nergens op te duwen. Staat VISTRYX TV Beta open op het scherm van het toestel zelf, dan zie je de pincode ook daar.

![De pincode op de tv, het lege vak op je gsm waar je ze intikt, en dezelfde pincode ingevuld](../images/nl/09-pin.jpg)

![De app op je gsm: een toestel kiezen, de knoppen en de touchpad met rechtsonder de knop voor volledig scherm](../images/nl/10-remote.jpg)

Staat je toestel niet in de lijst? Kies **Zelf een adres ingeven** en typ het adres dat op je tv bij **Instellingen > Gsm** staat.

## Als het niet lukt

| Wat je ziet | Wat je doet |
| --- | --- |
| Automatische blokkering houdt de installatie tegen | Zet ze tijdelijk uit, installeer, en zet ze weer aan. Bij een update moet dat opnieuw. |
| Play Protect: app geblokkeerd om je toestel te beschermen | Dat kan de eerste keer gebeuren, omdat de app van buiten de Play Store komt en gevoelige toestemmingen vraagt. Zie **Voor de eerste installatie** boven de stappenplannen. |
| De dienst is grijs, of er staat Beperkte instelling | Volg de drie knoppen in VISTRYX TV Beta in volgorde. Zie je geen ⋮, open dan zelf Instellingen > Apps > VISTRYX TV Beta. |
| VISTRYX TV opent niet vanzelf | Kijk of de dienst nog aanstaat. Kies daarna in VISTRYX TV Beta **Batterij van VISTRYX TV openen** en zet de batterij op **Onbeperkt** (Unrestricted). |
| Je tv toont een kopie van je scherm | Tik op het icoon DeX bij de snelle instellingen. Kies vanaf One UI 8 ook Uitbreiden, zie stappenplan F. |
| Je gsm vindt de tv niet | Kijk of DeX draait, of de dienst aanstaat en of beide toestellen op dezelfde wifi zitten. |
| App niet geïnstalleerd, zonder uitleg | Kijk of het bestand volledig gedownload is, en of je Android 8 of nieuwer hebt. |
| Een app werkt niet goed in haar tv-scherm | Druk op Y op haar tegel en zet het tv-scherm uit. De app opent dan in haar gewone scherm. |
| De muispijl van je gsm of de pincode verschijnt niet boven andere apps | Zet de dienst van VISTRYX TV één keer uit en weer aan terwijl DeX aanstaat. Dat helpt waarschijnlijk, vooral op Android 11 tot 13, maar het is nog niet bevestigd op een echt toestel. Kijk op Android 8.1 tot 10 eerst of Weergeven over andere apps toegestaan is. |
| OK op je gsm opent geen video in YouTube | Wacht na OK een paar seconden, want Beta 21 probeert enkele manieren na elkaar. Dat werkte op een Tab S7 FE met DeX op het eigen scherm. Gebeurt er niets, gebruik dan de touchpad in VISTRYX TV Remote Beta en tik met de muispijl op de video. |
| Je ziet de instellingen van Android terwijl een app sluit | Je hoeft niets te doen. Een kaart dekt de instellingen af. Met Beta 21 werkte dat ook op een Tab S7 FE met DeX op het eigen scherm. Zie je ze toch nog? Stuur dan een rapport. |

**Zet je Play Protect liever niet uit?** Dan mag je hier gerust stoppen. Laat het na het installeren nooit uit staan.

**Geavanceerde beveiliging** (Advanced Protection) op Android 17 laat enkel echte hulpmiddelen bij Toegankelijkheid toe. De dienst van VISTRYX TV kan dan niet aan. Laat die beveiliging staan en open VISTRYX TV zelf.

**Brazilië, Indonesië, Singapore en Thailand.** Google voert daar strengere regels in voor apps van niet-geregistreerde makers. VISTRYX TV Beta kan daardoor geweigerd worden.

## Een probleem melden

![Het rapportscherm van VISTRYX TV met de twee keuzes en de knop Kopiëren](../images/nl/14-report.jpg)

1. Laat DeX draaien op je tv en open **Instellingen > Systeem > Over VISTRYX TV > Rapport over dit toestel**. Lukt dat niet, kies dan **Rapport bekijken** in VISTRYX TV Beta op je toestel zelf.
2. Kies **Er werkt iets niet** of **Een taalfout melden**.
3. Schrijf wat je deed en wat je zag. Bij een taalfout: de foute tekst, waar je ze zag en wat er zou moeten staan.
4. Tik op **Kopiëren**.
5. Open **[New issue](../../../issues/new/choose)** in de browser op hetzelfde toestel. Kies het formulier dat past. Je hebt een gratis GitHub-account nodig.
6. Houd je vinger op het grote tekstvak, tik op **Plakken** en verstuur het formulier.

**Je kan het rapport met een gerust hart plaatsen.** VISTRYX TV zet er geen persoonlijke gegevens in: niet je naam, e-mailadres, telefoonnummer, locatie, wachtwoorden of berichten, en ook niet de namen van je apps, je wifi of je gsm. Wel staan je toestelmodel, je Android-versie, je schermen, je instellingen van VISTRYX TV en wat de app deed erin. Er wordt niets vanzelf verstuurd en je kan alles eerst nalezen.

**Een video of foto’s** zijn niet verplicht. Het formulier heeft er een apart veld voor. Houd een video onder 10 MB. Iedereen kan lezen en bekijken wat je plaatst, dus kijk na dat er geen berichten, namen of gezichten te zien zijn.

Wat we vooral willen weten: opent VISTRYX TV vanzelf, vult het je hele tv, en werken je controller en je gsm?

## Bijwerken of verwijderen

**Bijwerken:** installeer het nieuwe bestand over het oude. Je instellingen blijven staan. Heeft Android de dienst uitgezet, volg dan de stappen voor de dienst opnieuw.

**Play Protect mag aan blijven als je bijwerkt.** Je kan wel een melding krijgen met drie keuzes: niet installeren, de app laten scannen door Play Protect, of zonder scannen doorgaan. Laat de app scannen of ga door zonder scannen. **Automatische blokkering** moet wel weer even uit.

**De afstandsbediening bijwerken:** ze werkt zichzelf niet bij. Installeer het nieuwe bestand zelf op je gsm, over het oude. Volg dezelfde stappen als de eerste keer.

**Verwijderen:**

1. Kies **Instellingen > Apps > VISTRYX TV Beta > Verwijderen**. De dienst verdwijnt mee.
2. Doe hetzelfde met VISTRYX TV Remote Beta.
3. Zoek in Instellingen naar **Onbekende apps installeren** (Install unknown apps) en zet de bron weer uit, bijvoorbeeld Mijn bestanden of Chrome.
4. Kijk of **Automatische blokkering** en **Play Protect** weer aanstaan.

## Bronnen

Nagekeken op 28 december 2026. De Android-versies per toestel komen uit de tabellen van Wikipedia, de lijst met DeX-toestellen van Samsung.

- [Samsung: Auto Blocker](https://www.samsung.com/us/support/answer/ANS10003636)
- [Samsung: DeX starten](https://www.samsung.com/us/support/answer/ANS00062657/)
- [Samsung: tv toont een kopie van het scherm](https://www.samsung.com/us/support/troubleshoot/TSG10007466/)
- [Samsung: onbekende apps installeren](https://www.samsung.com/us/support/troubleshoot/TSG10001913/)
- [Google: beperkte instellingen](https://support.google.com/android/answer/12623953?hl=en)
- [Google: Play Protect](https://support.google.com/googleplay/answer/2812853?hl=en)
- [Google: registratie van app-makers](https://developer.android.com/developer-verification)
- [The Hacker News: Advanced Protection in Android 17](https://thehackernews.com/2026/10/android-17-advanced-protection-locks.html?hl=en)

* [Samsung: welke toestellen DeX hebben](https://www.samsung.com/us/support/answer/ANS10001972)
* [Wikipedia: One UI-versies per toestel](https://en.wikipedia.org/wiki/One_UI)

Samsung, Samsung DeX en DeX zijn merken van Samsung Electronics. VISTRYX TV is niet gemaakt, goedgekeurd of gesponsord door Samsung.
