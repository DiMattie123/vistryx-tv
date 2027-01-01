// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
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
 * Calming background sound while the TV screen is in front. It always gives way to sound of another app and returns
 * when that is silent.
 */
final class Ambient implements AudioManager.OnAudioFocusChangeListener {
    static final String DIR = "ambient/";
    /** After every silence of another app we wait a moment: there is a silence between two tracks too. */
    private static final int RETRY = 1500, AFTER_LOSS = 8000;

    static final class Kind {
        final String file, name, about;
        Kind(String file, String name, String about) { this.file = file; this.name = name; this.about = about; }
    }

    /** The sounds from assets/ambient/index.txt: file=name=explanation, the last two as translation keys. */
    static List<Kind> kinds(Context c) {
        List<Kind> out = new ArrayList<Kind>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open(DIR + "index.txt"), "UTF-8"))) {
            for (String s; (s = r.readLine()) != null; ) {
                String[] p = s.split("=", 3);
                if (p.length == 3) out.add(new Kind(p[0].trim(), p[1].trim(), p[2].trim()));
            }
        } catch (IOException e) {
            Log.w("Vistryx", "No background sounds", e);
        }
        return out;
    }

    /** The chosen sound, or null if it is off or no longer exists. */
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

    private static AudioAttributes attributes() {
        return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    }

    /** Plays this file, or fades out with null. The strength goes from 1 to 10. */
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
            // Music that is already playing, for example Spotify in the background, goes first.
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
            silence(); // Android itself reports when it is allowed again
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
     * Plays a file endlessly. MediaPlayer sometimes leaves a short silence when repeating; that is why we decode it
     * ourselves and write the end and the start one after the other without a break.
     */
    private final class Player extends Thread {
        private static final int FADE_IN = 3000, FADE_OUT = 900;
        final String file;
        volatile boolean stopping;
        volatile float volume;

        Player(String file) { super("background-sound"); this.file = file; }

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
                        .setBufferSizeInBytes(Math.max(min * 2, rate * channels)).build(); // half a second
                track.setVolume(0);
                track.play();
                // The decoder can make the last block too long; the duration of the file is right.
                long length = m.containsKey(MediaFormat.KEY_DURATION)
                        ? Math.round(m.getLong(MediaFormat.KEY_DURATION) * (double) rate / 1e6) * channels * 2 : Long.MAX_VALUE;
                loop(in, codec, track, length);
            } catch (IOException | RuntimeException e) {
                Log.w("Vistryx", "Background sound " + file + " does not play", e);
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
                if (written == 0) throw new IllegalStateException("Empty sound");
                codec.flush();
                in.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
                ended = false;
                written = 0;
            }
        }
    }
}
