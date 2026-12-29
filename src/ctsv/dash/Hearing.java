package ctsv.dash;

import android.media.audiofx.Visualizer;
import android.os.Process;
import android.os.SystemClock;

/**
 * Listens to whatever the radio plays, on its own thread, fifty times a second, and hands out the lights that go with it.
 *
 * Android's Visualizer gives a look at the sound on its way to the speakers, from every app at once. Nothing is recorded or
 * kept: a look is 1024 samples, and the next one goes over it. A radio may refuse this, or let it hear nothing. Both are
 * said on the page and noted for a report.
 */
final class Hearing extends Thread {
    interface Out {
        /** on this thread, at every look */
        void lights(int on);
    }

    static final String REFUSED = "This radio does not let the launcher hear the music.",
            NOTHING = "A song is playing, but the launcher hears nothing. Try turning it up.", WAITING = "Play a song. The lights follow the music.";

    private static final int SIZE = 1024, SOUND = 2, FAINT = 8, BAD_LOOKS = 25;
    private static final long LOOK_MS = 20L, FAINT_MS = 3000L, SILENT_MS = 3000L, AGAIN_MS = 2000L;

    private final Out out;
    private volatile boolean on = true;
    /** main thread: something plays */
    volatile boolean playing;
    /** in words for the page, or null while there is music */
    volatile String trouble;

    // for the note at the end
    private int looks, same, loudest, opened;
    private boolean even;
    private String refused;
    private final LightShow.Beat beat = new LightShow.Beat();

    Hearing(Out out) {
        super("light show");
        this.out = out;
    }

    void end() {
        on = false;
        interrupt();
    }

    @Override
    public void run() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY);
        long from = SystemClock.elapsedRealtime();
        while (on) {
            try {
                listen();
            } catch (RuntimeException e) {
                // Visualizer says no this way, also when Android's audio service was started again
                if (refused == null) Journal.warn("light show: no look at the sound, " + e);
                refused = e.getMessage();
                trouble = REFUSED;
            }
            out.lights(0);
            if (on) rest(AGAIN_MS);
        }
        double s = Math.max(1, SystemClock.elapsedRealtime() - from) / 1000.0;
        Journal.note("light show: listened " + Math.round(s) + " s, " + Math.round(looks / s) + " looks a second, " + same + " of " + looks + " the same as before, "
                + beat.hits + " big hits, loudest " + loudest + " of 128" + (even ? ", too quiet: evened out" : "") + (opened == 0 ? ", never heard: " + refused : ""));
    }

    private void rest(long ms) {
        try {
            if (ms > 0) Thread.sleep(ms);
        } catch (InterruptedException e) {
            // end() was called
        }
    }

    private void listen() {
        Visualizer v = new Visualizer(0);
        try {
            int size = Math.min(SIZE, Visualizer.getCaptureSizeRange()[1]);
            v.setEnabled(false);
            v.setCaptureSize(size);
            start(v);
            opened++;
            refused = null;
            LightShow.Ear ear = new LightShow.Ear(size, v.getSamplingRate() / 1000.0);
            byte[] wave = new byte[size], last = new byte[size];
            long soundAt = SystemClock.elapsedRealtime(), clearAt = soundAt;
            if (opened == 1) Journal.note("light show: listening, " + size + " samples at " + v.getSamplingRate() / 1000 + " Hz");
            for (int bad = 0; on; ) {
                long now = SystemClock.elapsedRealtime();
                if (v.getWaveForm(wave) != Visualizer.SUCCESS) {
                    if (++bad >= BAD_LOOKS) throw new IllegalStateException("it stopped answering");
                } else {
                    bad = 0;
                    looks++;
                    if (java.util.Arrays.equals(wave, last)) same++;
                    byte[] k = last;
                    last = wave;
                    double[] p = ear.hear(wave);
                    wave = k;
                    if (!even) loudest = Math.max(loudest, ear.peak);
                    out.lights(beat.hear(now / 1000.0, p[0], p[1], p[2]));
                    if (ear.peak >= SOUND) soundAt = now;
                    if (ear.peak >= FAINT || !playing) clearAt = now;
                    else if (!even && now - clearAt > FAINT_MS) {
                        // turned down so far that little is left of it: from here on Android makes every look equally loud
                        even = true;
                        v.setEnabled(false);
                        start(v);
                    }
                    trouble = now - soundAt < SILENT_MS ? null : playing ? NOTHING : WAITING;
                }
                rest(LOOK_MS - (SystemClock.elapsedRealtime() - now));
            }
        } finally {
            v.release();
        }
    }

    private void start(Visualizer v) {
        v.setScalingMode(even ? Visualizer.SCALING_MODE_NORMALIZED : Visualizer.SCALING_MODE_AS_PLAYED);
        int r = v.setEnabled(true);
        if (r != Visualizer.SUCCESS) throw new IllegalStateException("it cannot be switched on, " + r);
    }
}
