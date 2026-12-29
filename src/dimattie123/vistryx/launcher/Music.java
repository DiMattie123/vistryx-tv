// Gemaakt door DiMattie123 · © 2026
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Taal.t;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.SystemClock;
import java.util.List;

/**
 * Volgt de muziek die nu speelt, zolang het startscherm te zien is. Zonder extra toegang weten we enkel dat er iets
 * speelt; met toegang (zie MusicAccess) ook wat. Er wordt niets bewaard of verstuurd.
 */
final class Music {
    /** Zo lang blijft de speler na een pauze staan. */
    static final long PAUSED = 10 * 60000;

    boolean shown, playing;
    String title, artist, pkg;
    Bitmap cover;
    /** In milliseconden; 0 als de app het niet zegt. */
    long duration;

    private final Context context;
    private final Handler handler;
    private final Runnable changed;
    private final AudioManager audio;
    private MediaController controller;
    private boolean running, listening, simPaused;
    private long lastPlayed = -1;
    private String lastPkg;
    private Bitmap coverOf;
    private Object coverSource;

    Music(Context c, Handler h, Runnable changed) {
        context = c.getApplicationContext();
        handler = h;
        this.changed = changed;
        audio = context.getSystemService(AudioManager.class);
    }

    private final Runnable look = new Runnable() { @Override public void run() { if (running) look(); } };

    private final AudioManager.AudioPlaybackCallback playback = new AudioManager.AudioPlaybackCallback() {
        @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> l) { soon(); }
    };
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = new MediaSessionManager.OnActiveSessionsChangedListener() {
        @Override public void onActiveSessionsChanged(List<MediaController> l) { soon(); }
    };
    private final MediaController.Callback state = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { soon(); }
        @Override public void onMetadataChanged(MediaMetadata m) { soon(); }
        @Override public void onSessionDestroyed() { soon(); }
    };

    /** Bij een volgend nummer komen meldingen vlak na elkaar; een korte stilte ertussen laten we zo ook niet zien. */
    private void soon() {
        handler.removeCallbacks(look);
        handler.postDelayed(look, 150);
    }

    void start() {
        if (!running) {
            running = true;
            if (!Can.sim) audio.registerAudioPlaybackCallback(playback, handler);
        }
        if (!listening && !Can.sim && MusicAccess.granted(context)) {
            try {
                context.getSystemService(MediaSessionManager.class).addOnActiveSessionsChangedListener(sessions, MusicAccess.name(context), handler);
                listening = true;
            } catch (SecurityException e) {
                // Net ingetrokken: verder zonder titel.
            }
        }
        look();
    }

    void stop() {
        if (!running) return;
        running = false;
        handler.removeCallbacks(look);
        if (!Can.sim) audio.unregisterAudioPlaybackCallback(playback);
        if (listening) context.getSystemService(MediaSessionManager.class).removeOnActiveSessionsChangedListener(sessions);
        listening = false;
        follow(null);
    }

    private void look() {
        handler.removeCallbacks(look);
        if (Can.sim) { example(); return; }
        long now = SystemClock.elapsedRealtime();
        MediaController c = find(now);
        follow(c);
        playing = c != null ? plays(c) : sounds();
        if (playing) { lastPlayed = now; lastPkg = c == null ? null : c.getPackageName(); }
        // Is de app die speelde intussen dicht, dan valt er niets meer te hervatten.
        boolean gone = listening && lastPkg != null && c == null;
        shown = playing || !gone && lastPlayed >= 0 && now - lastPlayed < PAUSED;
        title = artist = pkg = null;
        duration = 0;
        MediaMetadata m = c == null ? null : c.getMetadata();
        if (c != null) pkg = c.getPackageName();
        if (m != null) {
            title = text(m, MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_TITLE);
            artist = text(m, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
            if (artist == null) artist = text(m, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, MediaMetadata.METADATA_KEY_ALBUM);
            duration = Math.max(0, m.getLong(MediaMetadata.METADATA_KEY_DURATION));
        }
        cover = shown ? cover(m) : null;
        // Na een pauze verdwijnt de speler vanzelf.
        if (shown && !playing) handler.postDelayed(look, PAUSED - (now - lastPlayed) + 50);
        changed.run();
    }

    /** De app die speelt, of anders de app die net nog speelde en nu gepauzeerd is. */
    private MediaController find(long now) {
        if (!listening) return null;
        List<MediaController> all;
        try {
            all = context.getSystemService(MediaSessionManager.class).getActiveSessions(MusicAccess.name(context));
        } catch (SecurityException e) {
            return null;
        }
        MediaController before = null;
        for (MediaController c : all) {
            if (c.getPackageName().equals(context.getPackageName())) continue;
            if (plays(c)) return c;
            if (before == null && c.getPackageName().equals(lastPkg) && now - lastPlayed < PAUSED) before = c;
        }
        return before;
    }

    private static boolean plays(MediaController c) {
        PlaybackState s = c.getPlaybackState();
        if (s == null) return false;
        switch (s.getState()) {
            case PlaybackState.STATE_PLAYING: case PlaybackState.STATE_BUFFERING:
            case PlaybackState.STATE_SKIPPING_TO_NEXT: case PlaybackState.STATE_SKIPPING_TO_PREVIOUS: return true;
            default: return false;
        }
    }

    /** Speelt een app muziek? Onze eigen geluiden heten voor Android geluidseffecten, en films tellen niet mee. */
    private boolean sounds() {
        for (AudioPlaybackConfiguration c : audio.getActivePlaybackConfigurations()) {
            AudioAttributes a = c.getAudioAttributes();
            if (a.getUsage() == AudioAttributes.USAGE_MEDIA && a.getContentType() != AudioAttributes.CONTENT_TYPE_SONIFICATION
                    && a.getContentType() != AudioAttributes.CONTENT_TYPE_MOVIE) return true;
        }
        return false;
    }

    private void follow(MediaController c) {
        MediaSession.Token was = controller == null ? null : controller.getSessionToken();
        if (c != null && c.getSessionToken().equals(was)) return;
        if (controller != null) controller.unregisterCallback(state);
        controller = c;
        if (c != null) c.registerCallback(state, handler);
    }

    private static String text(MediaMetadata m, String... keys) {
        for (String k : keys) {
            CharSequence s = m.getText(k);
            if (s != null && s.toString().trim().length() > 0) return s.toString().trim();
        }
        return null;
    }

    /** De hoes, of anders het icoon van de app. */
    private Bitmap cover(MediaMetadata m) {
        Bitmap b = null;
        if (m != null) for (String k : new String[] {MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON}) {
            if (b == null) b = m.getBitmap(k);
        }
        Object source = b != null ? b : pkg;
        if (source == null) return null;
        if (source.equals(coverSource)) return coverOf;
        coverSource = source;
        coverOf = null;
        try {
            coverOf = b != null ? square(b) : icon(pkg);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            // dan een muzieknoot
        }
        return coverOf;
    }

    private static final int SIDE = 256;

    private static Bitmap square(Bitmap b) {
        if (b.getConfig() == Bitmap.Config.HARDWARE) b = b.copy(Bitmap.Config.ARGB_8888, false);
        int s = Math.min(b.getWidth(), b.getHeight());
        Bitmap out = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
        int x = (b.getWidth() - s) / 2, y = (b.getHeight() - s) / 2;
        new Canvas(out).drawBitmap(b, new android.graphics.Rect(x, y, x + s, y + s), new android.graphics.Rect(0, 0, SIDE, SIDE),
                new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
        return out;
    }

    private Bitmap icon(String pkg) throws PackageManager.NameNotFoundException {
        Drawable d = context.getPackageManager().getApplicationIcon(pkg);
        Bitmap out = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
        d.setBounds(SIDE / 8, SIDE / 8, SIDE * 7 / 8, SIDE * 7 / 8);
        d.draw(new Canvas(out));
        return out;
    }

    /** Hoever het nummer is, van 0 tot 1; onder nul als we het niet weten. */
    float progress() {
        if (Can.sim) return .38f;
        PlaybackState s = controller == null || duration <= 0 ? null : controller.getPlaybackState();
        if (s == null || s.getPosition() < 0) return -1;
        long at = s.getPosition();
        if (playing && s.getLastPositionUpdateTime() > 0) at += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
        return Math.max(0, Math.min(1, at / (float) duration));
    }

    /** Buttons.PLAY, TRACK_BACK of TRACK_NEXT. */
    void press(int action) {
        if (Can.sim) { if (action == Buttons.PLAY) { simPaused = !simPaused; look(); } return; }
        if (controller == null) { Buttons.media(context, action); return; }
        MediaController.TransportControls c = controller.getTransportControls();
        if (action == Buttons.TRACK_BACK) c.skipToPrevious();
        else if (action == Buttons.TRACK_NEXT) c.skipToNext();
        else if (playing) c.pause();
        else c.play();
    }

    private void example() {
        shown = true;
        playing = !simPaused;
        title = t("Voorbeeldnummer");
        artist = t("Voorbeeldartiest");
        changed.run();
    }
}
