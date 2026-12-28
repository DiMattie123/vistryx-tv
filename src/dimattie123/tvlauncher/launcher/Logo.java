// Gemaakt door DiMattie123 · © 2026
package dimattie123.tvlauncher.launcher;

/** Het logo Rij (blauw), met zijn opstartanimatie. */
final class Logo {
    /** Per taal, in de volgorde van Taal.CODES: onder de naam staat "voor Samsung DeX". Het geluid is overal hetzelfde. */
    private static final int[] VIDEOS = {R.raw.start_nl, R.raw.start_en, R.raw.start_fr, R.raw.start_es, R.raw.start_de};

    static int video() { return VIDEOS[dimattie123.tvlauncher.link.Taal.index()]; }

    /** Bas van de opstartklank per 60 ms (0 tot 9), berekend met tools/bas.py. */
    static final String BASS = "099998888888865433222221211121111100011122211111";

    private Logo() {}
}
