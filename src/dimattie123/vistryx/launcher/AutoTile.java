// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import java.util.Arrays;

/**
 * Brede tegels die volledig uit het icoon van de app zelf komen, met dezelfde regels voor elke app.
 * Stijl A (doorlopend): de achtergrond van het icoon vult de tegel, het teken staat groot in het midden.
 * Stijl B (icoon op kleur): het hele icoon op een donkere tegel in zijn eigen kleur.
 * Kan A niet veilig, dan wordt het B. Geen Android-klassen, dus ook buiten de tablet te testen.
 */
final class AutoTile {
    /** Zijde van het vierkant waarin het icoon wordt bekeken. */
    static final int N = 512;

    private AutoTile() {}

    /** Beeld met rood, groen en blauw (0 tot 255) en dekking a (0 tot 1). */
    private static final class Img {
        final int w, h;
        final float[][] c = new float[3][];
        final float[] a;
        Img(int w, int h) { this.w = w; this.h = h; a = new float[w * h]; for (int i = 0; i < 3; i++) c[i] = new float[w * h]; }
    }

    private static final class Split { Img sym; float[] back; }

    /**
     * @param px vierkant icoon van n op n punten, ARGB zoals Bitmap.getPixels ze geeft, zonder masker van Android
     * @param through true voor stijl A, false voor stijl B
     * @return w op h punten, ARGB, volledig dekkend; null als het icoon leeg is
     */
    static int[] make(int[] px, int n, int w, int h, boolean through) {
        Img im = square(px, n);
        if (im == null) return null;
        int full = 0;
        for (float v : im.a) if (v > .5f) full++;
        boolean shape = full < .82f * N * N;
        Split s = split(im);
        if (through && !shape && s != null) {
            Img y = s.sym;
            boolean small = Math.max(y.w, y.h) < 200;
            float k = Math.min(h * (small ? .36f : .62f) / y.h, w * .60f / y.w);
            return place(tones(s.back, accent(y, 0, .74f)), y, k, lum(s.back) > 200 ? .12f : .22f, 14, w, h);
        }
        float[] acc = accent(im, 0, .74f);
        if (acc != null && s == null) {
            float[] rim = accent(im, 40, .35f);
            if (rim != null) acc = rim;
        }
        if (!shape) round(im, 115);
        return place(dark(acc), im, h * .60f / im.h, .55f, 16, w, h);
    }

    /** Snijdt lege randen weg en brengt het icoon op N bij N. */
    private static Img square(int[] px, int n) {
        int x0 = n, y0 = n, x1 = -1, y1 = -1;
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) if ((px[y * n + x] >>> 24) > 128) {
            x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y);
        }
        if (x1 < x0) return null;
        Img o = new Img(x1 - x0 + 1, y1 - y0 + 1);
        for (int y = 0; y < o.h; y++) for (int x = 0; x < o.w; x++) {
            int p = px[(y + y0) * n + x + x0], i = y * o.w + x;
            o.a[i] = (p >>> 24) / 255f;
            for (int c = 0; c < 3; c++) o.c[c][i] = p >> (16 - 8 * c) & 255;
        }
        return o.w == N && o.h == N ? o : resize(o, N, N);
    }

    /** Verkleint of vergroot met een driehoekfilter; kleuren tellen mee naar hun dekking. */
    private static Img resize(Img s, int w, int h) {
        Img o = new Img(w, h);
        float[] a = scale(s.a, s.w, s.h, w, h);
        for (int c = 0; c < 3; c++) {
            float[] p = new float[s.a.length];
            for (int i = 0; i < p.length; i++) p[i] = s.c[c][i] * s.a[i];
            p = scale(p, s.w, s.h, w, h);
            for (int i = 0; i < p.length; i++) o.c[c][i] = a[i] > .002f ? Math.min(255, p[i] / a[i]) : 0;
        }
        System.arraycopy(a, 0, o.a, 0, a.length);
        return o;
    }

    private static float[] scale(float[] s, int sw, int sh, int w, int h) {
        return turn(turn(s, sw, sh, w), sh, w, h);
    }

    /** Schaalt elke rij naar breedte w en geeft het beeld gekanteld terug (twee keer geeft weer rechtop). */
    private static float[] turn(float[] s, int sw, int sh, int w) {
        float[] o = new float[w * sh];
        float r = sw / (float) w, sup = Math.max(1, r);
        for (int x = 0; x < w; x++) {
            float mid = (x + .5f) * r - .5f;
            int from = Math.max(0, (int) Math.ceil(mid - sup)), to = Math.min(sw - 1, (int) Math.floor(mid + sup));
            float[] k = new float[to - from + 1];
            float sum = 0;
            for (int i = from; i <= to; i++) { k[i - from] = Math.max(0, 1 - Math.abs(i - mid) / sup); sum += k[i - from]; }
            for (int y = 0; y < sh; y++) {
                float v = 0;
                for (int i = from; i <= to; i++) v += s[y * sw + i] * k[i - from];
                o[x * sh + y] = v / sum;
            }
        }
        return o;
    }

    /** De kleur die het icoon draagt; felle kleuren wegen zwaarder. Null bij grijs of veelkleurig. */
    private static float[] accent(Img m, int rim, float share) {
        int n = m.a.length;
        float[] k = new float[n], hue = new float[n];
        double all = 0, sum = 0;
        double[] bin = new double[24];
        for (int i = 0; i < n; i++) {
            int x = i % m.w, y = i / m.w;
            if (rim > 0 && x >= rim && y >= rim && x < m.w - rim && y < m.h - rim) continue;
            float r = m.c[0][i] / 255, g = m.c[1][i] / 255, b = m.c[2][i] / 255;
            float mx = Math.max(r, Math.max(g, b)), d = mx - Math.min(r, Math.min(g, b));
            all += m.a[i];
            if (mx < .001f || d < .001f) continue;
            float q = d / mx;
            k[i] = m.a[i] * q * q * mx;
            float t = mx == r ? (g - b) / d : mx == g ? (b - r) / d + 2 : (r - g) / d + 4;
            hue[i] = (t < 0 ? t + 6 : t) * 4;
            bin[(int) hue[i] % 24] += k[i];
            sum += k[i];
        }
        if (sum < .004 * Math.max(all, 1)) return null;
        int best = 0;
        double top = -1;
        for (int i = 0; i < 24; i++) {
            double v = bin[i] + bin[(i + 1) % 24] + bin[(i + 23) % 24];
            if (v > top) { top = v; best = i; }
        }
        if (top < share * sum) return null;
        double[] c = new double[3];
        double tot = 0;
        for (int i = 0; i < n; i++) {
            if (k[i] == 0) continue;
            float d = Math.abs(hue[i] - best - .5f);
            if (Math.min(d, 24 - d) >= 1.6f) continue;
            for (int j = 0; j < 3; j++) c[j] += m.c[j][i] * k[i];
            tot += k[i];
        }
        return new float[] {(float) (c[0] / tot), (float) (c[1] / tot), (float) (c[2] / tot)};
    }

    /** Zoekt een effen of zacht verlopende achtergrond en haalt het teken los; null als dat niet veilig kan. */
    private static Split split(Img m) {
        boolean[] in = new boolean[N * N];
        for (int i = 0; i < in.length; i++) in[i] = m.a[i] > 250 / 255f;
        in = shrink(in, 7);
        boolean[] in2 = shrink(in, 10);
        double[][] q = new double[6][9];
        double[] f = new double[6], mean = new double[3];
        int cnt = 0;
        for (int i = 0; i < in.length; i++) {
            if (!in[i] || in2[i]) continue;
            terms(i, f);
            for (int r = 0; r < 6; r++) {
                for (int c = 0; c < 6; c++) q[r][c] += f[r] * f[c];
                for (int c = 0; c < 3; c++) q[r][6 + c] += f[r] * m.c[c][i];
            }
            for (int c = 0; c < 3; c++) mean[c] += m.c[c][i];
            cnt++;
        }
        if (cnt < 500 || !solve(q)) return null;
        float[] res = new float[cnt];
        int j = 0, solid = 0;
        Img o = new Img(N, N);
        int x0 = N, y0 = N, x1 = -1, y1 = -1;
        for (int i = 0; i < in.length; i++) {
            if (!in[i]) continue;
            terms(i, f);
            float dist = 0;
            for (int c = 0; c < 3; c++) {
                double v = 0;
                for (int r = 0; r < 6; r++) v += f[r] * q[r][6 + c];
                o.c[c][i] = (float) v;
                dist = Math.max(dist, Math.abs(m.c[c][i] - (float) v));
            }
            if (!in2[i]) res[j++] = dist;
            float a = Math.max(0, Math.min(1, (dist - 14) / 44));
            o.a[i] = a;
            for (int c = 0; c < 3; c++) {
                float b = o.c[c][i];
                o.c[c][i] = a >= .999f ? m.c[c][i] : Math.max(0, Math.min(255, b + (m.c[c][i] - b) / Math.max(a, .35f)));
            }
            if (a > .5f) solid++;
            if (a > .1f) {
                int x = i % N, y = i / N;
                x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y);
            }
        }
        Arrays.sort(res);
        if (res[(int) (.97f * (cnt - 1))] > 9 || solid < .002f * N * N) return null;
        Split s = new Split();
        s.sym = new Img(x1 - x0 + 1, y1 - y0 + 1);
        for (int y = 0; y < s.sym.h; y++) {
            System.arraycopy(o.a, (y + y0) * N + x0, s.sym.a, y * s.sym.w, s.sym.w);
            for (int c = 0; c < 3; c++) System.arraycopy(o.c[c], (y + y0) * N + x0, s.sym.c[c], y * s.sym.w, s.sym.w);
        }
        s.back = new float[] {(float) (mean[0] / cnt), (float) (mean[1] / cnt), (float) (mean[2] / cnt)};
        return s;
    }

    private static void terms(int i, double[] f) {
        double x = (i % N) / (N - 1.0), y = (i / N) / (N - 1.0);
        f[0] = 1; f[1] = x; f[2] = y; f[3] = y * y; f[4] = x * x; f[5] = x * y;
    }

    /** Lost het stelsel op; de antwoorden staan daarna in de laatste drie kolommen. */
    private static boolean solve(double[][] q) {
        for (int p = 0; p < 6; p++) {
            int b = p;
            for (int r = p + 1; r < 6; r++) if (Math.abs(q[r][p]) > Math.abs(q[b][p])) b = r;
            double[] t = q[p]; q[p] = q[b]; q[b] = t;
            if (Math.abs(q[p][p]) < 1e-9) return false;
            for (int r = 0; r < 6; r++) {
                if (r == p) continue;
                double k = q[r][p] / q[p][p];
                for (int c = p; c < 9; c++) q[r][c] -= k * q[p][c];
            }
            double d = q[p][p];
            for (int c = p; c < 9; c++) q[p][c] /= d;
        }
        return true;
    }

    /** Haalt r punten van de rand af, ook aan de rand van het beeld. */
    private static boolean[] shrink(boolean[] s, int r) {
        boolean[] o = new boolean[s.length], t = new boolean[s.length];
        for (int y = 0; y < N; y++) {
            int run = 0;
            for (int x = 0; x < N; x++) {
                run = s[y * N + x] ? run + 1 : 0;
                if (run > 2 * r) t[y * N + x - r] = true;
            }
        }
        for (int x = 0; x < N; x++) {
            int run = 0;
            for (int y = 0; y < N; y++) {
                run = t[y * N + x] ? run + 1 : 0;
                if (run > 2 * r) o[(y - r) * N + x] = true;
            }
        }
        return o;
    }

    private static void round(Img m, float r) {
        for (int y = 0; y < m.h; y++) for (int x = 0; x < m.w; x++) {
            float dx = Math.max(0, Math.max(r - x - .5f, x + .5f - m.w + r)), dy = Math.max(0, Math.max(r - y - .5f, y + .5f - m.h + r));
            float v = (float) (r - Math.sqrt(dx * dx + dy * dy) + .5f);
            if (v < 1) m.a[y * m.w + x] = Math.min(m.a[y * m.w + x], Math.max(0, v));
        }
    }

    private static float lum(float[] c) { return c[0] * .299f + c[1] * .587f + c[2] * .114f; }

    private static float[] mix(float[] a, float r, float g, float b, float t, float k) {
        return new float[] {(a[0] * (1 - t) + r * t) * k, (a[1] * (1 - t) + g * t) * k, (a[2] * (1 - t) + b * t) * k};
    }

    /** Licht, midden en donker rond de achtergrond van het icoon; wit wordt gebroken wit, zwart krijgt wat kleur. */
    private static float[][] tones(float[] c, float[] tint) {
        float l = lum(c);
        if (l > 200) return new float[][] {mix(c, 255, 255, 255, .3f, .985f), mix(c, 120, 124, 134, .08f, 1), mix(c, 110, 114, 124, .28f, 1)};
        if (l < 45) {
            float[] t = tint != null ? tint : new float[] {90, 96, 110}, u = tint != null ? tint : new float[] {110, 116, 130};
            float[] d = mix(new float[] {Math.max(c[0], 22), Math.max(c[1], 22), Math.max(c[2], 22)}, t[0], t[1], t[2], .16f, 1);
            return new float[][] {mix(d, u[0], u[1], u[2], .14f, 1), d, mix(d, 0, 0, 0, 0, .62f)};
        }
        return new float[][] {mix(c, 255, 255, 255, .08f, 1), mix(c, 0, 0, 0, 0, .95f), mix(c, 0, 0, 0, 0, .66f)};
    }

    /** Donkere, rustige versie van een kleur; zonder kleur een neutraal blauwgrijs. */
    private static float[][] dark(float[] c) {
        if (c == null) c = new float[] {96, 106, 124};
        c = mix(c, 0, 0, 0, 0, Math.min(1, 120 / Math.max(lum(c), 1)));
        return new float[][] {mix(c, 30, 33, 42, .30f, 1), mix(c, 24, 27, 35, .52f, 1), mix(c, 14, 16, 22, .74f, 1)};
    }

    /** Tekent de zachte achtergrond, de schaduw en het beeld in het midden. */
    private static int[] place(float[][] t, Img im, float k, float shadow, float blur, int w, int h) {
        int lw = Math.max(1, Math.round(im.w * k)), lh = Math.max(1, Math.round(im.h * k));
        int px = (w - lw) / 2, py = (h - lh) / 2;
        float u = h / 360f;                       // schaduw en vervaging groeien mee met de tegel
        im = resize(im, lw, lh);
        float[] sh = new float[w * h];
        int down = Math.round(6 * u);
        for (int y = 0; y < lh; y++) for (int x = 0; x < lw; x++) {
            int X = x + px, Y = y + py + down;
            if (X >= 0 && Y >= 0 && X < w && Y < h) sh[Y * w + X] = im.a[y * lw + x];
        }
        int r = Math.max(1, Math.round(blur * u));   // drie keer een vakfilter lijkt sterk op een Gauss-vervaging
        for (int i = 0; i < 3; i++) sh = box(box(sh, w, h, r), h, w, r);
        int[] out = new int[w * h];
        java.util.Random rnd = new java.util.Random(7);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            float fx = x / (float) w, fy = y / (float) h;
            float m = Math.min(1, (fx * .45f + fy * .85f) / 1.3f);
            float gx = (fx - .5f) / .62f, gy = (fy - .42f) / .8f;
            float g = Math.max(0, 1 - (float) Math.sqrt(gx * gx + gy * gy));
            g = g * g * (3 - 2 * g) * .75f;
            float noise = (rnd.nextFloat() + rnd.nextFloat() - 1) * 2.2f;   // breekt strepen in het verloop
            int i = y * w + x, p = 0xFF;
            int ix = x - px, iy = y - py;
            float a = ix >= 0 && iy >= 0 && ix < lw && iy < lh ? im.a[iy * lw + ix] : 0;
            for (int c = 0; c < 3; c++) {
                float v = (t[1][c] * (1 - m) + t[2][c] * m) * (1 - g) + t[0][c] * g + noise;
                v *= 1 - sh[i] * shadow;
                if (a > 0) v = v * (1 - a) + im.c[c][iy * lw + ix] * a;
                p = p << 8 | Math.max(0, Math.min(255, Math.round(v)));
            }
            out[i] = p;
        }
        return out;
    }

    /** Gemiddelde over 2r+1 punten per rij, gekanteld teruggegeven. */
    private static float[] box(float[] s, int w, int h, int r) {
        float[] o = new float[s.length];
        for (int y = 0; y < h; y++) {
            float sum = 0;
            for (int x = 0; x < Math.min(r, w); x++) sum += s[y * w + x];
            for (int x = 0; x < w; x++) {
                if (x + r < w) sum += s[y * w + x + r];
                o[x * h + y] = Math.max(0, sum / (2 * r + 1));
                if (x - r >= 0) sum -= s[y * w + x - r];
            }
        }
        return o;
    }
}
