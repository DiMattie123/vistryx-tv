// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

/** Het logo Kruising (lila), met zijn opstartanimatie. */
final class Logo {
    /** Per taal, in de volgorde van Language.CODES: onder de naam staat "voor Samsung DeX". Het geluid is overal hetzelfde. */
    private static final int[] VIDEOS = {R.raw.start_nl, R.raw.start_en, R.raw.start_fr, R.raw.start_es, R.raw.start_de};

    static int video() { return VIDEOS[dimattie123.vistryx.link.Language.index()]; }

    /** Bas van de opstartklank per 60 ms (0 tot 9), berekend met tools/bass.py. */
    static final String BASS = "000000001222333444459999877888766655544445443322221";

    private Logo() {}
}
