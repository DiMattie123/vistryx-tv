// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/** Eén app die je kunt openen. */
final class App {
    static final int OTHER = 0, MEDIA = 1, GAME = 2;
    /** Soorten tegels: de huidige, of vanzelf gemaakt uit het icoon (A loopt door over de tegel, B is het icoon op een kleur). */
    static final int FLOW = 1, ICON = 2;

    /** Herkenning op naam, omdat veel streaming-apps geen categorie opgeven. */
    private static final String[] MEDIA_NAMES = {
        "netflix", "youtube", "disney", "disney+", "prime video", "vrt max", "vtm go", "streamz", "goplay", "play",
        "rtl play", "auvio", "hbo max", "max", "apple tv", "plex", "kodi", "vlc", "twitch", "jellyfin",
        "emby", "soundcloud", "spotify", "deezer", "tidal", "dazn", "telenet tv", "proximus pickx", "pickx",
        "yelo", "crunchyroll", "arte", "stremio", "smarttube", "viaplay", "npo", "rakuten tv", "pluto tv"
    };

    String id, label, key;
    ComponentName component;
    /** Het aparte tv-scherm dat sommige apps meebrengen, of null. */
    ComponentName tv;
    /** kind is wat we zelf herkennen; Store.kind houdt ook rekening met je eigen keuze. */
    int kind, color, style;
    Drawable icon;
    Bitmap card;

    /** Alle apps. Van old blijven apps staan waarvan het pakket niet in changed zit, want iconen laden kost tijd. */
    static List<App> load(final Context c, final int w, final int h, List<App> old, Set<String> changed) {
        final int style = new Store(c).tiles();
        final PackageManager pm = c.getPackageManager();
        Map<String, App> ready = new HashMap<String, App>();
        if (old != null) for (App a : old) {
            if (a.style == style && !changed.contains(a.component.getPackageName()) && a.card.getWidth() == w && a.card.getHeight() == h) ready.put(a.id, a);
        }
        final List<App> out = Collections.synchronizedList(new ArrayList<App>());
        List<ResolveInfo> normal = starts(pm, Intent.CATEGORY_LAUNCHER), forTv = starts(pm, Intent.CATEGORY_LEANBACK_LAUNCHER);
        final List<ResolveInfo> todo = new ArrayList<ResolveInfo>();
        Set<String> seen = new HashSet<String>();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            String id = new ComponentName(r.activityInfo.packageName, r.activityInfo.name).flattenToShortString();
            if (r.activityInfo.packageName.equals(c.getPackageName()) || !seen.add(id)) continue;
            App a = ready.get(id);
            if (a != null) out.add(a); else todo.add(r);
        }
        final AtomicInteger next = new AtomicInteger();
        Runnable work = new Runnable() {
            @Override public void run() {
                for (int i = next.getAndIncrement(); i < todo.size(); i = next.getAndIncrement()) out.add(read(c, pm, todo.get(i), w, h, style));
            }
        };
        Thread[] help = new Thread[Math.min(3, todo.size() / 8)];
        for (int i = 0; i < help.length; i++) { help[i] = new Thread(work); help[i].start(); }
        work.run();
        for (Thread t : help) try { t.join(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        if (!todo.isEmpty()) Tiles.tidy(c);
        for (App a : out) a.tv = tv(normal, forTv, a.component);
        final Collator col = Collator.getInstance(dimattie123.vistryx.link.Language.locale());
        Collections.sort(out, new Comparator<App>() {
            @Override public int compare(App x, App y) { return col.compare(x.label, y.label); }
        });
        return new ArrayList<App>(out);
    }

    /** Id en naam van alle apps, zonder beeld: eerst deze, in hun volgorde, dan de rest op naam. */
    static List<String[]> names(Context c, List<String> first) {
        PackageManager pm = c.getPackageManager();
        Map<String, String[]> all = new HashMap<String, String[]>();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            if (r.activityInfo.packageName.equals(c.getPackageName())) continue;
            String id = new ComponentName(r.activityInfo.packageName, r.activityInfo.name).flattenToShortString();
            if (!all.containsKey(id)) all.put(id, new String[] {id, String.valueOf(r.loadLabel(pm)).trim()});
        }
        List<String[]> out = new ArrayList<String[]>();
        for (String id : first) if (all.containsKey(id)) out.add(all.remove(id));
        List<String[]> rest = new ArrayList<String[]>(all.values());
        final Collator col = Collator.getInstance(dimattie123.vistryx.link.Language.locale());
        Collections.sort(rest, new Comparator<String[]>() {
            @Override public int compare(String[] x, String[] y) { return col.compare(x[1], y[1]); }
        });
        out.addAll(rest);
        return out;
    }

    /** Enkel deze apps, in deze volgorde; wat niet meer geïnstalleerd is, valt weg. */
    static List<App> some(Context c, List<String> ids, int w, int h) { return some(c, ids, w, h, new Store(c).tiles()); }

    static List<App> some(Context c, List<String> ids, int w, int h, int style) {
        PackageManager pm = c.getPackageManager();
        Map<String, ResolveInfo> all = new HashMap<String, ResolveInfo>();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            all.put(new ComponentName(r.activityInfo.packageName, r.activityInfo.name).flattenToShortString(), r);
        }
        List<App> out = new ArrayList<App>();
        for (String id : ids) if (all.containsKey(id)) out.add(read(c, pm, all.get(id), w, h, style));
        return out;
    }

    /** Opent de app. Stond ze niet meer open, dan begint ze bij haar eerste scherm. */
    static Intent intent(ComponentName n, boolean running) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(n);
        return running ? i : i.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    }

    private static List<ResolveInfo> starts(PackageManager pm, String category) {
        return pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), 0);
    }

    /**
     * Het tv-scherm van een app, of null. Start de app overal met hetzelfde scherm, dan kiest ze zelf hoe ze eruitziet
     * en valt er voor ons niets te kiezen.
     */
    private static ComponentName tv(List<ResolveInfo> normal, List<ResolveInfo> forTv, ComponentName n) {
        Set<String> own = new HashSet<String>();
        int icons = 0;
        for (ResolveInfo r : normal) if (r.activityInfo.packageName.equals(n.getPackageName())) { icons++; own.add(screen(r)); }
        if (icons != 1) return null; // meer iconen: niet te zeggen bij welk het tv-scherm hoort
        for (ResolveInfo r : forTv) {
            if (r.activityInfo.packageName.equals(n.getPackageName()) && r.activityInfo.exported && r.activityInfo.permission == null
                    && !own.contains(screen(r))) return new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
        }
        return null;
    }

    private static String screen(ResolveInfo r) {
        return r.activityInfo.targetActivity != null ? r.activityInfo.targetActivity : r.activityInfo.name;
    }

    /** Zoals intent, maar met het tv-scherm als de app er een heeft en je het niet uitzette. */
    static Intent start(Context c, Store store, ComponentName n, boolean running) {
        PackageManager pm = c.getPackageManager();
        ComponentName tv = store.tvScreen(n.getPackageName())
                ? tv(starts(pm, Intent.CATEGORY_LAUNCHER), starts(pm, Intent.CATEGORY_LEANBACK_LAUNCHER), n) : null;
        Intent i = intent(tv == null ? n : tv, running);
        if (tv != null) { i.removeCategory(Intent.CATEGORY_LAUNCHER); i.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER); }
        // Pas van scherm gewisseld: anders bleef het vorige scherm eronder of erboven staan.
        if (store.tvSwitched(n.getPackageName())) i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return i;
    }

    private static App read(Context c, PackageManager pm, ResolveInfo r, int w, int h, int style) {
        App a = new App();
        a.style = style;
        a.component = new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
        a.id = a.component.flattenToShortString();
        a.label = String.valueOf(r.loadLabel(pm)).trim();
        a.key = plain(a.label);
        a.kind = kind(a.key, r.activityInfo.applicationInfo);
        Drawable banner = null;
        try {
            a.icon = r.loadIcon(pm);
            banner = r.activityInfo.loadBanner(pm);
        } catch (RuntimeException | OutOfMemoryError e) {
            a.icon = pm.getDefaultActivityIcon();
        }
        if (a.auto(c, w, h)) return a;
        a.render(w, h, banner);
        return a;
    }

    /** Dezelfde tegel op een andere maat, met een eigen exemplaar van het icoon: dit loopt naast het tekenen. Null als dat niet lukt. */
    Bitmap larger(Context c, int w, int h) {
        try {
            App a = new App();
            a.id = id;
            a.style = style;
            PackageManager pm = c.getPackageManager();
            a.icon = pm.getActivityIcon(component);
            if (a.auto(c, w, h)) return a.card;
            a.render(w, h, pm.getActivityBanner(component));
            return a.card;
        } catch (PackageManager.NameNotFoundException | RuntimeException | OutOfMemoryError e) {
            android.util.Log.w("Vistryx", "Geen grotere tegel: " + id, e);
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    static int kind(String key, ApplicationInfo ai) {
        for (String m : MEDIA_NAMES) {
            // Korte, algemene woorden enkel bij een exacte naam ("Max", niet "Max Payne").
            if (key.equals(m) || (m.length() > 4 && key.startsWith(m + " "))) return MEDIA;
        }
        if (ai.category == ApplicationInfo.CATEGORY_GAME || (ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0) return GAME;
        if (ai.category == ApplicationInfo.CATEGORY_VIDEO || ai.category == ApplicationInfo.CATEGORY_AUDIO) return MEDIA;
        return OTHER;
    }

    /** Kleine letters zonder accenten, om mee te zoeken. */
    static String plain(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).trim();
    }

    /** 0 = begin van de naam, 1 = begin van een woord, 2 = ergens in de naam, -1 = geen treffer. */
    int match(String q) {
        if (key.startsWith(q)) return 0;
        if (key.contains(" " + q)) return 1;
        return key.contains(q) ? 2 : -1;
    }

    /** De tegel uit het icoon zelf, zie AutoTile. Lukt dat niet, dan blijft de gewone tegel over. */
    private boolean auto(Context c, int w, int h) {
        try {
            int n = AutoTile.N;
            Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            square(new Canvas(b), n);
            int[] in = new int[n * n];
            b.getPixels(in, 0, n, 0, 0, n, n);
            // Een tegel maken kost rekenwerk, dus ze worden bewaard. Een nieuw icoon geeft een andere naam, en dus een nieuwe tegel.
            java.io.File f = Tiles.kept(c, java.util.Arrays.hashCode(in), style, w, h);
            card = Tiles.read(f, w, h);
            if (card == null) {
                int[] out = AutoTile.make(in, n, w, h, style == FLOW);
                if (out == null) return false; // leeg icoon
                card = Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888);
                Tiles.keep(f, card);
            }
            color = dominant(card);
            return true;
        } catch (RuntimeException | OutOfMemoryError e) {
            android.util.Log.w("Vistryx", "Tegel maken mislukt: " + id, e);
            return false;
        }
    }

    /** Het hele icoon als vierkant, zonder het masker van Android: van de lagen blijft het zichtbare midden (72 van 108) over. */
    private void square(Canvas c, int s) {
        if (!(icon instanceof AdaptiveIconDrawable)) { icon.setBounds(0, 0, s, s); icon.draw(c); return; }
        AdaptiveIconDrawable a = (AdaptiveIconDrawable) icon;
        for (Drawable d : new Drawable[] {a.getBackground(), a.getForeground()}) {
            if (d == null) continue;
            d.setBounds(-s / 4, -s / 4, s + s / 4, s + s / 4);
            d.draw(c);
        }
    }

    /** Tekent de brede tegel: tv-banner, uitgerekt adaptief icoon, of icoon op zijn eigen kleur. */
    private void render(int w, int h, Drawable banner) {
        card = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(card);
        if (banner != null) {
            banner.setBounds(0, 0, w, h);
            banner.draw(c);
            color = dominant(card);
            return;
        }
        if (icon instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) icon;
            Drawable bg = a.getBackground(), fg = a.getForeground();
            c.drawColor(0xFF2A2E37);
            if (bg != null) {
                bg.setBounds(0, (h - w) / 2, w, (h + w) / 2);
                bg.draw(c);
            }
            int s = Math.round(h * 1.3f);
            if (fg != null) {
                fg.setBounds((w - s) / 2, (h - s) / 2, (w + s) / 2, (h + s) / 2);
                fg.draw(c);
            }
            color = dominant(card);
            return;
        }
        int s = Math.round(h * 0.62f);
        Bitmap small = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        icon.setBounds(0, 0, s, s);
        icon.draw(new Canvas(small));
        color = dominant(small);
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, 0, w, h, mix(color, 0xFF2A2E37, .45f), mix(color, 0xFF12151B, .75f), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        c.drawBitmap(small, (w - s) / 2f, (h - s) / 2f, null);
    }

    static int mix(int a, int b, float t) {
        return Color.rgb(
            Math.round(Color.red(a) * (1 - t) + Color.red(b) * t),
            Math.round(Color.green(a) * (1 - t) + Color.green(b) * t),
            Math.round(Color.blue(a) * (1 - t) + Color.blue(b) * t));
    }

    /** Gemiddelde kleur waarin felle kleuren zwaarder wegen dan wit, zwart en grijs. */
    static int dominant(Bitmap src) {
        Bitmap b = Bitmap.createScaledBitmap(src, 24, 24, true);
        double r = 0, g = 0, bl = 0, sum = 0;
        float[] hsv = new float[3];
        for (int y = 0; y < 24; y++) for (int x = 0; x < 24; x++) {
            int p = b.getPixel(x, y);
            if (Color.alpha(p) < 128) continue;
            Color.colorToHSV(p, hsv);
            double w = 0.02 + hsv[1] * hsv[1] * hsv[2];
            r += Color.red(p) * w; g += Color.green(p) * w; bl += Color.blue(p) * w; sum += w;
        }
        if (sum == 0) return 0xFF5F6B7A;
        return Color.rgb((int) (r / sum), (int) (g / sum), (int) (bl / sum));
    }
}
