// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.remote;

/** De kleuren van de app, donker of licht. Alles leest ze bij het tekenen of opbouwen, dus na een keuze volstaat opnieuw opbouwen. */
final class Look {
    static final int DARK = 0, LIGHT = 1, PHONE = 2;

    /** on: tekst op een vlak in de kleur van text of accent. */
    static int bg, text, on, grey, card, accent, press, good, bad, pad, padHeld;
    static boolean light;

    static { set(false); }

    private Look() {}

    static void set(boolean l) {
        light = l;
        bg = l ? 0xFFEEF0F4 : 0xFF101319;
        text = l ? 0xFF1B1E24 : 0xFFF1F3F4;
        on = l ? 0xFFFFFFFF : 0xFF17191E;
        grey = l ? 0xFF5A606B : 0xFF9AA0AA;
        card = l ? 0xFFFFFFFF : 0xFF1A1E26;
        accent = l ? 0xFF1A5DC8 : 0xFF8AB4F8;
        press = l ? 0x24000000 : 0x40FFFFFF;
        good = l ? 0xFF1B7A38 : 0xFF81C995;
        bad = l ? 0xFFB3261E : 0xFFF28B82;
        pad = l ? 0xFFFFFFFF : 0xFF23272F;
        padHeld = l ? 0xFFD3DAE6 : 0xFF3A4150;
    }
}
