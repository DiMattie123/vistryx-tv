// Gemaakt door DiMattie123 · © 2026
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Rustgevend achtergrondgeluid zolang het tv-scherm vooraan staat. Het gaat altijd opzij voor geluid van een andere app
 * en komt terug als die zwijgt.
 */
final class Ambient implements AudioManager.OnAudioFocusChangeListener {
    static final String DIR = "geluid/";
    /** Na elke stilte van een andere app wachten we even: tussen twee nummers valt ook een stilte. */
    private static final int RETRY = 1500, AFTER_LOSS = 8000;

    static final class Kind {
        final String file, name, about;
        Kind(String file, String name, String about) { this.file = file; this.name = name; this.about = about; }
    }

    /** De geluiden uit assets/geluid/index.txt: bestand=naam=uitleg. */
    static List<Kind> kinds(Context c) {
        List<Kind> out = new ArrayList<Kind>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open(DIR + "index.txt"), "UTF-8"))) {
            for (String s; (s = r.readLine()) != null; ) {
                String[] p = s.split("=", 3);
                if (p.length == 3) out.add(new Kind(p[0].trim(), p[1].trim(), p[2].trim()));
            }
        } catch (IOException e) {
            Log.w("Vistryx", "Geen achtergrondgeluiden", e);
        }
        return out;
    }

    /** Het gekozen geluid, of null als het uit staat of niet meer bestaat. */
    static Kind chosen(Context c, Store s) {
        String f = s.ambient();
        if (!f.isEmpty()) for (Kind k : kinds(c)) if (k.file.equals(f)) return k;
        return null;
    }

    private final Context context;
    private final AudioManager manager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AudioFocusRequest request;
    private String want;
    private float volume = 1;
    private boolean held;
    private Player player;

    Ambient(Context c) {
        context = c.getApplicationContext();
        manager = context.getSystemService(AudioManager.class);
        request = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes())
                .setOnAudioFocusChangeListener(this, handler).build();
    }

    /** Geen "muziek": zo ziet de muziekspeler op het startscherm (Music.java) dat dit ons eigen geluid is. */
    private static AudioAttributes attributes() {
        return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    }

    /** Speelt dit bestand, of vloeit uit bij null. De sterkte gaat van 1 tot 10. */
    void play(String file, int strength) {
        volume = (float) Math.pow(strength / 10f, 1.5);
        if (player != null) player.volume = volume;
        if (file == null ? want == null : file.equals(want)) return;
        want = file;
        silence();
        handler.removeCallbacks(attempt);
        if (want == null) release(); else attempt.run();
    }

    private final Runnable attempt = new Runnable() {
        @Override public void run() {
            handler.removeCallbacks(this);
            if (want == null || player != null) return;
            // Muziek die al speelt, bijvoorbeeld Spotify op de achtergrond, gaat voor.
            if (!held && (manager.isMusicActive() || manager.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED)) {
                handler.postDelayed(this, RETRY);
                return;
            }
            held = true;
            player = new Player(want);
            player.volume = volume;
            player.start();
        }
    };

    @Override public void onAudioFocusChange(int change) {
        if (change == AudioManager.AUDIOFOCUS_GAIN) {
            held = true;
            attempt.run();
        } else if (change == AudioManager.AUDIOFOCUS_LOSS) {
            silence();
            release();
            if (want != null) handler.postDelayed(attempt, AFTER_LOSS);
        } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            silence(); // Android meldt zelf wanneer het weer mag
        }
    }

    private void silence() {
        if (player != null) player.stopping = true;
        player = null;
    }

    private void release() {
        handler.removeCallbacks(attempt);
        if (held) manager.abandonAudioFocusRequest(request);
        held = false;
    }

    String playingForTest() { return player == null ? null : player.file; }

    /**
     * Speelt een bestand eindeloos af. MediaPlayer laat bij het herhalen soms een korte stilte horen; daarom decoderen we
     * zelf en schrijven we begin en einde zonder onderbreking achter elkaar.
     */
    private final class Player extends Thread {
        private static final int FADE_IN = 3000, FADE_OUT = 900;
        final String file;
        volatile boolean stopping;
        volatile float volume;

        Player(String file) { super("achtergrondgeluid"); this.file = file; }

        @Override public void run() {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
            MediaExtractor in = new MediaExtractor();
            MediaCodec codec = null;
            AudioTrack track = null;
            try {
                AssetFileDescriptor f = context.getAssets().openFd(DIR + file);
                try { in.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength()); } finally { f.close(); }
                MediaFormat m = in.getTrackFormat(0);
                in.selectTrack(0);
                int rate = m.getInteger(MediaFormat.KEY_SAMPLE_RATE), channels = m.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                codec = MediaCodec.createDecoderByType(m.getString(MediaFormat.KEY_MIME));
                codec.configure(m, null, null, 0);
                codec.start();
                int mask = channels == 1 ? AudioFormat.CHANNEL_OUT_MONO : AudioFormat.CHANNEL_OUT_STEREO;
                int min = AudioTrack.getMinBufferSize(rate, mask, AudioFormat.ENCODING_PCM_16BIT);
                track = new AudioTrack.Builder().setAudioAttributes(attributes())
                        .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setChannelMask(mask)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                        .setBufferSizeInBytes(Math.max(min * 2, rate * channels)).build(); // een halve seconde
                track.setVolume(0);
                track.play();
                // De decoder kan het laatste blok te lang maken; de duur van het bestand is wel juist.
                long length = m.containsKey(MediaFormat.KEY_DURATION)
                        ? Math.round(m.getLong(MediaFormat.KEY_DURATION) * (double) rate / 1e6) * channels * 2 : Long.MAX_VALUE;
                loop(in, codec, track, length);
            } catch (IOException | RuntimeException e) {
                Log.w("Vistryx", "Achtergrondgeluid " + file + " speelt niet af", e);
            } finally {
                if (track != null) track.release();
                if (codec != null) codec.release();
                in.release();
            }
        }

        private void loop(MediaExtractor in, MediaCodec codec, AudioTrack track, long length) {
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean ended = false;
            long written = 0, last = SystemClock.uptimeMillis();
            float fade = 0;
            while (true) {
                long now = SystemClock.uptimeMillis();
                fade = stopping ? fade - (now - last) / (float) FADE_OUT : Math.min(1, fade + (now - last) / (float) FADE_IN);
                last = now;
                if (stopping && fade <= 0) return;
                track.setVolume(fade * fade * volume);

                int i = ended ? -1 : codec.dequeueInputBuffer(0);
                if (i >= 0) {
                    int n = in.readSampleData(codec.getInputBuffer(i), 0);
                    ended = n < 0;
                    codec.queueInputBuffer(i, 0, Math.max(0, n), ended ? 0 : in.getSampleTime(), ended ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                    if (!ended) in.advance();
                }
                int o = codec.dequeueOutputBuffer(info, 10000);
                if (o < 0) continue;
                int size = (int) Math.min(info.size, length - written);
                if (size > 0) {
                    ByteBuffer b = codec.getOutputBuffer(o);
                    b.position(info.offset).limit(info.offset + size);
                    int done = track.write(b, size, AudioTrack.WRITE_BLOCKING);
                    if (done < 0) throw new IllegalStateException("AudioTrack " + done);
                    written += size;
                }
                codec.releaseOutputBuffer(o, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) == 0) continue;
                if (written == 0) throw new IllegalStateException("Leeg geluid");
                codec.flush();
                in.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
                ended = false;
                written = 0;
            }
        }
    }
}
