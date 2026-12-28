// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Eigen tegels voor bekende apps: assets/tegels/index.txt koppelt een pakketnaam aan een afbeelding. */
final class Tiles {
    private static final String DIR = "tegels/";

    private Tiles() {}

    /** Pakketnaam naar bestandsnaam; leeg als er geen (leesbare) lijst is. */
    static Map<String, String> index(Context c) {
        Map<String, String> out = new HashMap<String, String>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                c.getAssets().open(DIR + "index.txt"), StandardCharsets.UTF_8))) {
            for (String l = r.readLine(); l != null; l = r.readLine()) {
                int i = l.indexOf('=');
                if (i > 0 && !l.startsWith("#")) out.put(l.substring(0, i).trim(), l.substring(i + 1).trim());
            }
        } catch (IOException e) {
            Log.w("DexTV", "Geen tegellijst", e);
        }
        return out;
    }

    /** De afbeelding, of null zodat de gewone tegel overblijft. */
    static Bitmap load(Context c, String file) {
        if (file == null) return null;
        try (InputStream in = c.getAssets().open(DIR + file)) {
            return BitmapFactory.decodeStream(in);
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            Log.w("DexTV", "Tegel laden mislukt: " + file, e);
            return null;
        }
    }
}
