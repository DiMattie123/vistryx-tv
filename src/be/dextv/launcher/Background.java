// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import static be.dextv.link.Taal.t;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.util.Log;
import android.util.Size;
import java.io.File;
import java.io.FileOutputStream;

/** Achtergrond van het tv-scherm: mee met de gekozen app, een ingebouwde, of een eigen foto. */
final class Background {
    /** 0 = kleur van de gekozen app, 1 en verder = ingebouwd, 100 = eigen foto. */
    static final int COLOR = 0, OWN = 100;
    static final int[] IMAGES = {R.drawable.bg1, R.drawable.bg2, R.drawable.bg3, R.drawable.bg4, R.drawable.bg5,
            R.drawable.bg6, R.drawable.bg7, R.drawable.bg8, R.drawable.bg9, R.drawable.bg10};
    static final String[] NAMES = {"Maanlicht", "Avondbergen", "Duinen", "Nevelbos", "Zijde",
            "Noorderlicht", "Sterrennacht", "Bergmeer", "Blauwe planeet", "Ochtendmist"};

    private Background() {}

    static String name(int n) {
        return n == COLOR ? t("Kleur van de app") : n == OWN ? t("Eigen foto") : t(NAMES[n - 1]);
    }

    static final int STARS = 7;

    /** Heeft deze ingebouwde achtergrond een getekende bewegende versie (assets/live/live6.frag enzovoort)? */
    static boolean live(Context c, int n) {
        try {
            c.getAssets().open(LiveView.DIR + "live" + n + ".frag").close();
            return true;
        } catch (java.io.IOException e) {
            return false;
        }
    }

    /** De volgende in de rij bij het afwisselen: eerst alle ingebouwde, dan de eigen foto als die er is. */
    static int after(Context c, int n) {
        if (n == IMAGES.length && file(c).exists()) return OWN;
        return n == OWN || n >= IMAGES.length ? 1 : n + 1;
    }

    static boolean moves(Context c, int n) { return n == STARS || live(c, n); }

    static File file(Context c) { return new File(c.getFilesDir(), "achtergrond.jpg"); }

    /** Laadt de gekozen achtergrond, of null voor de kleur van de app. */
    static Bitmap load(Context c, int n, boolean small) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        o.inSampleSize = small ? 8 : 1;
        try {
            if (n == OWN) return BitmapFactory.decodeFile(file(c).getPath(), o);
            return n < 1 || n > IMAGES.length ? null : BitmapFactory.decodeResource(c.getResources(), IMAGES[n - 1], o);
        } catch (RuntimeException | OutOfMemoryError e) {
            Log.w("DexTV", "Achtergrond laden mislukt", e);
            return null;
        }
    }

    /**
     * Bewaart een verkleinde kopie van de gekozen foto, zodat ze blijft werken als het origineel
     * verdwijnt. Niet op de hoofdthread oproepen.
     */
    static boolean copy(Context c, Uri from) {
        File tmp = new File(c.getFilesDir(), "achtergrond.tmp");
        try {
            Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), from),
                    new ImageDecoder.OnHeaderDecodedListener() {
                        @Override public void onHeaderDecoded(ImageDecoder d, ImageDecoder.ImageInfo i, ImageDecoder.Source s) {
                            d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                            Size z = i.getSize();
                            // Net groot genoeg om een Full HD-scherm te vullen.
                            float f = Math.max(1920f / z.getWidth(), 1080f / z.getHeight());
                            if (f < 1) d.setTargetSize(Math.max(1, Math.round(z.getWidth() * f)), Math.max(1, Math.round(z.getHeight() * f)));
                        }
                    });
            FileOutputStream out = new FileOutputStream(tmp);
            boolean ok;
            try { ok = b.compress(Bitmap.CompressFormat.JPEG, 92, out); } finally { out.close(); }
            return ok && tmp.renameTo(file(c));
        } catch (Exception | OutOfMemoryError e) {
            Log.w("DexTV", "Foto overnemen mislukt", e);
            return false;
        } finally {
            tmp.delete();
        }
    }
}
