package ctsv.dash;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * Keeps the first word of a navigation prompt.
 *
 * Android closes the sound output after 3 s of silence. This radio mutes its sound chip when that happens and takes about
 * a quarter of a second to unmute it at the next sound: "In one mile" became "mile". Android has a setting for those 3 s
 * (ro.audio.flinger_standbytime_ms), read when its audio service starts. The radio loads /data/local.prop early at every
 * start, so the setting goes in there; nothing on the system partition is touched.
 *
 * An output that is never closed also stays open while the radio sleeps, and a long sleep wipes the sound chip's
 * registers. They are only set when the output is opened, so after such a night everything "plays" and nothing is heard.
 * Therefore, at every wake, an output that is still open from before is closed and opened afresh (woke). Not while something plays
 * that can be heard: see WakeSound.
 */
final class SteadyAudio {
    private SteadyAudio() {
    }

    private static final String SETTING = "ro.audio.flinger_standbytime_ms", DAY = "86400000", FILE = "/data/local.prop";
    private static final long PRIME_AFTER_MS = 15000L, PRIME_AFTER_WAKE_MS = 8000L;

    static boolean wanted(Context c) {
        return Prefs.of(c).getBoolean("audioAwake", false);
    }

    static void want(Context c, boolean on) {
        Prefs.of(c).edit().putBoolean("audioAwake", on).apply();
        apply(c);
    }

    private static final String TAKE_OUT = "[ -f " + FILE + " ] && sed -i '/^" + SETTING + "=/d' " + FILE + "\n";

    static void apply(final Context c) {
        if (!wanted(c)) {
            // never touched, nothing to take out
            if (!Prefs.of(c).contains("audioAwake")) return;
            // the running service keeps the setting until the radio's next start
            RootJob.run(c, "audio", TAKE_OUT + "echo normal > $STATE", "normal", "switched off");
            return;
        }
        RootJob.run(c, "audio", "grep -q '^" + SETTING + "=" + DAY + "$' " + FILE + " 2>/dev/null || {\n" + TAKE_OUT
                + "echo '" + SETTING + "=" + DAY + "' >> " + FILE + "; }\nchmod 644 " + FILE + "\n"
                + "if [ -z \"$(getprop " + SETTING + ")\" ]; then setprop " + SETTING + " " + DAY + "; setprop ctl.restart audioserver; fi\n"
                + "echo \"steady $(getprop " + SETTING + ")\" > $STATE", "steady " + DAY, "start-up", 8000L);
        later(c, PRIME_AFTER_MS);
    }

    private static final Handler h = new Handler(Looper.getMainLooper());
    private static WakeSound wake;

    /** The radio woke up, or the launcher was started later and notices it only now. Main thread. */
    static void woke(Context c) {
        wake = new WakeSound();
        step(c.getApplicationContext(), wake);
    }

    private static void step(final Context c, final WakeSound w) {
        // there was another wake since
        if (w != wake) return;
        int does = w.next(plays(c), SystemClock.elapsedRealtime());
        if (does == WakeSound.FRESH) {
            fresh(c);
            return;
        }
        final Runnable again = new Runnable() {
            @Override
            public void run() {
                step(c, w);
            }
        };
        if (does == WakeSound.WAIT) {
            h.postDelayed(again, w.again());
            return;
        }
        RootJob.run(c, "audiowake", WakeSound.SCRIPT, "look", "something plays after the wake", 6000L, 1, new RootJob.Done() {
            @Override
            public void on(final String state) {
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        w.looked(state);
                        again.run();
                    }
                });
            }
        });
    }

    /** Music, a map that speaks, a call. */
    private static boolean plays(Context c) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        return am != null && (am.isMusicActive() || am.getMode() != AudioManager.MODE_NORMAL);
    }

    /** The first root job of all, before anything plays: the audio service is gone for about two seconds. */
    private static void fresh(Context c) {
        // also when it is switched off: the running audio service keeps the setting until the radio's next start
        RootJob.run(c, "audiowake", "OPEN=0; for s in /proc/asound/card0/pcm*p/sub0/status; do grep -q closed $s || OPEN=1; done\n"
                + "if [ $OPEN = 1 ]; then setprop ctl.restart audioserver; sleep 2; echo woke-reopened > $STATE; else echo woke-closed > $STATE; fi",
                "woke", "wake");
        later(c, PRIME_AFTER_WAKE_MS);
    }

    private static void later(final Context c, long ms) {
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                prime(c);
            }
        }, ms);
    }

    /** Opens the output with a quarter second of silence, so the first real sound finds it open. */
    private static void prime(Context c) {
        if (!wanted(c)) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    int rate = 44100, frames = rate / 4;
                    AudioTrack t = new AudioTrack.Builder()
                            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                            .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                            .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(frames * 4).build();
                    t.write(new short[frames * 2], 0, frames * 2);
                    t.play();
                    Thread.sleep(600);
                    t.stop();
                    t.release();
                } catch (Exception e) {
                    Journal.warn("audio: could not open the output: " + e);
                }
            }
        }, "audio-prime").start();
    }
}
