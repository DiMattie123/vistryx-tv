// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** Keeps the tiles that AutoTile made. */
final class Tiles {

    private Tiles() {}

    private static final long OLD = 30L * 24 * 3600 * 1000;

    static File kept(Context c, int icon, int style, int w, int h) {
        return new File(new File(c.getCacheDir(), "tiles"), Integer.toHexString(icon) + "-" + style + "-" + w + "x" + h + ".png");
    }

    static Bitmap read(File f, int w, int h) {
        if (!f.exists()) return null;
        Bitmap b = BitmapFactory.decodeFile(f.getPath());
        if (b == null || b.getWidth() != w || b.getHeight() != h) return null;
        f.setLastModified(System.currentTimeMillis()); // still in use
        return b;
    }

    /** First under another name: that way nobody reads half a file. If saving fails, we make the tile again later. */
    static void keep(File f, Bitmap b) {
        f.getParentFile().mkdirs();
        try {
            File part = File.createTempFile("part", null, f.getParentFile());
            boolean ok;
            try (FileOutputStream o = new FileOutputStream(part)) { ok = b.compress(Bitmap.CompressFormat.PNG, 100, o); }
            if (!ok || !part.renameTo(f)) part.delete();
        } catch (IOException e) {
            Log.w("Vistryx", "Could not save tile", e);
        }
    }

    /** Cleans up what hasn't been used for a month, such as tiles of removed apps. */
    static void tidy(Context c) {
        File[] all = new File(c.getCacheDir(), "tiles").listFiles();
        if (all != null) for (File f : all) if (System.currentTimeMillis() - f.lastModified() > OLD) f.delete();
        File before = new File(c.getCacheDir(), "tegels"); // the name of this folder up to beta-22
        File[] left = before.listFiles();
        if (left != null) { for (File f : left) f.delete(); before.delete(); }
    }
}
