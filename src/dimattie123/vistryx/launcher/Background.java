// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

/** Background of the TV screen: one of the built-in ones, 1 and up. */
final class Background {
    static final int[] IMAGES = {R.drawable.bg1, R.drawable.bg2, R.drawable.bg3, R.drawable.bg4, R.drawable.bg5,
            R.drawable.bg6, R.drawable.bg7, R.drawable.bg8, R.drawable.bg9, R.drawable.bg10};
    static final String[] NAMES = {"background.moonlight", "background.eveningMountains", "background.dunes", "background.mistyForest", "background.silk",
            "background.northernLights", "background.starryNight", "background.mountainLake", "background.bluePlanet", "background.morningMist"};

    private Background() {}

    static int valid(int n) { return n < 1 || n > IMAGES.length ? 1 : n; }

    static String name(int n) { return t(NAMES[n - 1]); }

    static final int STARS = 7;

    /** Does this built-in background have a drawn moving version (assets/live/live6.frag and so on)? */
    static boolean live(Context c, int n) {
        try {
            c.getAssets().open(LiveView.DIR + "live" + n + ".frag").close();
            return true;
        } catch (java.io.IOException e) {
            return false;
        }
    }

    /** The next one in line when rotating. */
    static int after(int n) { return n >= IMAGES.length ? 1 : n + 1; }

    static boolean moves(Context c, int n) { return n == STARS || live(c, n); }

    /** Loads the chosen background. */
    static Bitmap load(Context c, int n, boolean small) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        o.inSampleSize = small ? 8 : 1;
        try {
            return n < 1 || n > IMAGES.length ? null : BitmapFactory.decodeResource(c.getResources(), IMAGES[n - 1], o);
        } catch (RuntimeException | OutOfMemoryError e) {
            Log.w("Vistryx", "Could not load background", e);
            return null;
        }
    }

}
