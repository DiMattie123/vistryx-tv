// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Short sounds when operating VISTRYX TV, see assets/controls. One press is one sound: of everything that happens in
 * the same turn, only the most important one sounds. Doesn't ask for audio focus, so music simply keeps playing.
 */
final class Sounds {
    /** From least to most important. */
    static final int MOVE = 0, END = 1, TYPE = 2, OPEN = 3, BACK = 4, HOME = 5;
    private static final String[] FILES = {"move", "end", "type", "open", "back", "home"};
    private static final String DIR = "controls/";
    /** When holding a button or moving fast: at most this often. At the end of a row, once is enough. */
    private static final int MOVE_GAP = 70, END_GAP = 600, DEMO_GAP = 550;

    /** The tests replace this. */
    interface Speaker {
        void load(Context c, String style);
        void play(Context c, String style, int kind, float volume);
    }

    static Speaker speaker = new Pool();
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static Context context;
    private static Store store;
    private static int pending = -1;
    private static boolean quiet;
    private static long moved = -1000, ended = -1000;

    private Sounds() {}

    /** The styles from assets/controls/index.txt: id=name=explanation, the last two as translation keys. */
    static List<Ambient.Kind> styles(Context c) {
        List<Ambient.Kind> out = new ArrayList<Ambient.Kind>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open(DIR + "index.txt"), "UTF-8"))) {
            for (String s; (s = r.readLine()) != null; ) {
                String[] p = s.split("=", 3);
                if (p.length == 3) out.add(new Ambient.Kind(p[0].trim(), p[1].trim(), p[2].trim()));
            }
        } catch (IOException e) {
            Log.w("Vistryx", "No control sounds", e);
        }
        return out;
    }

    /** Prepare, so the first sound doesn't come too late. */
    static void prepare(Context c, Store s) {
        context = c.getApplicationContext();
        store = s;
        if (!s.sounds().isEmpty()) speaker.load(context, s.sounds());
    }

    static void play(int kind) {
        if (store == null || store.sounds().isEmpty()) return;
        if (pending < 0) handler.post(flush);
        pending = Math.max(pending, kind);
    }

    private static final Runnable flush = new Runnable() {
        @Override public void run() {
            int kind = pending;
            boolean skip = quiet;
            pending = -1;
            quiet = false;
            String style = store.sounds();
            if (kind < 0 || skip || style.isEmpty()) return;
            long now = SystemClock.uptimeMillis();
            if (kind == MOVE) { if (now - moved < MOVE_GAP) return; moved = now; }
            if (kind == END) { if (now - ended < END_GAP) { ended = now; return; } ended = now; }
            speaker.play(context, style, kind, volume());
        }
    };

    private static float volume() { return (float) Math.pow(store.soundsStrength() / 10f, 1.5); }

    // ---------------------------------------------------------------- testing

    private static final List<Runnable> demo = new ArrayList<Runnable>();

    /** Plays these sounds one after the other, also of a style you haven't chosen yet. The press itself then makes no sound. */
    static void test(final String style, int... kinds) {
        stopTest();
        if (pending >= 0) quiet = true;
        for (int i = 0; i < kinds.length; i++) {
            final int kind = kinds[i];
            Runnable r = new Runnable() { @Override public void run() { speaker.play(context, style, kind, volume()); } };
            demo.add(r);
            handler.postDelayed(r, i * DEMO_GAP);
        }
    }

    static void stopTest() {
        for (Runnable r : demo) handler.removeCallbacks(r);
        demo.clear();
    }

    /** Everything in memory beforehand, because a sound for a press must not wait. */
    private static final class Pool implements Speaker {
        private SoundPool pool;
        private final Map<String, int[]> loaded = new HashMap<String, int[]>();
        private final Map<Integer, Boolean> ready = new HashMap<Integer, Boolean>();
        /** Requested while it was still loading; only the last one. */
        private int waiting;
        private float waitingVolume;

        @Override public void load(Context c, String style) {
            if (loaded.containsKey(style)) return;
            if (pool == null) {
                // The ordinary media volume, so the same as your films; the system volume is silent if the tablet is on silent.
                pool = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
                pool.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() {
                    @Override public void onLoadComplete(SoundPool p, int id, int status) {
                        if (status != 0) return;
                        ready.put(id, true);
                        if (id == waiting) { waiting = 0; p.play(id, waitingVolume, waitingVolume, 1, 0, 1); }
                    }
                });
            }
            int[] ids = new int[FILES.length];
            loaded.put(style, ids);
            for (int i = 0; i < ids.length; i++) {
                try (AssetFileDescriptor f = c.getAssets().openFd(DIR + style + "-" + FILES[i] + ".wav")) {
                    ids[i] = pool.load(f, 1);
                } catch (IOException e) {
                    Log.w("Vistryx", "Could not load sound", e);
                }
            }
        }

        @Override public void play(Context c, String style, int kind, float volume) {
            load(c, style);
            int id = loaded.get(style)[kind];
            if (id == 0) return;
            if (ready.containsKey(id)) { waiting = 0; pool.play(id, volume, volume, 1, 0, 1); }
            else { waiting = id; waitingVolume = volume; }
        }
    }
}
