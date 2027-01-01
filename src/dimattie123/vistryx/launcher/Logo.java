// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

/** The logo Kruising (purple), with its startup animation. */
final class Logo {
    /** Per language, in the order of Language.CODES: below the name it says "for Samsung DeX". The sound is the same everywhere. */
    private static final int[] VIDEOS = {R.raw.start_nl, R.raw.start_en, R.raw.start_fr, R.raw.start_es, R.raw.start_de};

    static int video() { return VIDEOS[dimattie123.vistryx.link.Language.index()]; }

    /** Bass of the startup sound per 60 ms (0 to 9), calculated with tools/bass.py. */
    static final String BASS = "000000001222333444459999877888766655544445443322221";

    private Logo() {}
}
