// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** Bewaart de tegels die AutoTile maakte. */
final class Tiles {

    private Tiles() {}

    private static final long OLD = 30L * 24 * 3600 * 1000;

    static File kept(Context c, int icon, int style, int w, int h) {
        return new File(new File(c.getCacheDir(), "tegels"), Integer.toHexString(icon) + "-" + style + "-" + w + "x" + h + ".png");
    }

    static Bitmap read(File f, int w, int h) {
        if (!f.exists()) return null;
        Bitmap b = BitmapFactory.decodeFile(f.getPath());
        if (b == null || b.getWidth() != w || b.getHeight() != h) return null;
        f.setLastModified(System.currentTimeMillis()); // nog in gebruik
        return b;
    }

    /** Eerst onder een andere naam: zo leest niemand een half bestand. Lukt bewaren niet, dan maken we de tegel later opnieuw. */
    static void keep(File f, Bitmap b) {
        f.getParentFile().mkdirs();
        try {
            File part = File.createTempFile("deel", null, f.getParentFile());
            boolean ok;
            try (FileOutputStream o = new FileOutputStream(part)) { ok = b.compress(Bitmap.CompressFormat.PNG, 100, o); }
            if (!ok || !part.renameTo(f)) part.delete();
        } catch (IOException e) {
            Log.w("Vistryx", "Tegel bewaren mislukt", e);
        }
    }

    /** Ruimt op wat een maand niet gebruikt is, zoals tegels van verwijderde apps. */
    static void tidy(Context c) {
        File[] all = new File(c.getCacheDir(), "tegels").listFiles();
        if (all != null) for (File f : all) if (System.currentTimeMillis() - f.lastModified() > OLD) f.delete();
    }
}
