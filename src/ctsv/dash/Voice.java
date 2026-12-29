package ctsv.dash;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Base64;

import org.json.JSONObject;

/** Sends the microphone to the phone while a reply is being spoken. The phone turns it into words. */
final class Voice {
    interface Heard {
        void level(float l);

        void stopped(String why);
    }

    /** why it stopped: the line to the phone is gone, or another one */
    static final String NO_PHONE = "no phone";
    private static final int RATE = 16000;
    private final Context c;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean on;
    private Thread th;
    private AudioFocusRequest focus;
    int id;

    Voice(Context c) {
        this.c = c.getApplicationContext();
    }

    boolean listening() {
        return on;
    }

    boolean start(final int forId, final Heard heard) {
        if (on || (th != null && th.isAlive())) return false;
        final int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        final AudioRecord rec;
        try {
            rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, RATE));
            if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
                rec.release();
                Journal.warn("voice: the microphone would not open");
                return false;
            }
        } catch (Exception e) {
            Journal.warn("voice: " + e);
            return false;
        }
        id = forId;
        on = true;
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        final AudioFocusRequest mine = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).build();
        MusicGuard.spare(null);
        // it is the launcher that makes the music quiet now, not the music app
        MusicGuard.touched(null);
        if (am != null) am.requestAudioFocus(mine);
        MusicGuard.asked();
        focus = mine;
        final int line = PhoneLink.number();
        PhoneLink.send(new PhoneNotes.JSONObjectB().p("t", "sttStart").p("id", forId).p("rate", RATE).j);
        th = new Thread(new Runnable() {
            @Override
            public void run() {
                String why = "done";
                short[] buf = new short[RATE / 10];
                byte[] bytes = new byte[buf.length * 2];
                long t0 = SystemClock.elapsedRealtime(), lastVoice = 0;
                boolean spoke = false;
                float noise = 300f;
                try {
                    rec.startRecording();
                    while (on) {
                        int n = rec.read(buf, 0, buf.length);
                        if (n < 0) {
                            why = "microphone error " + n;
                            break;
                        }
                        if (n == 0) {
                            if (SystemClock.elapsedRealtime() - t0 > 20000) break;
                            continue;
                        }
                        double sum = 0;
                        for (int i = 0; i < n; i++) {
                            sum += buf[i] * (double) buf[i];
                            bytes[2 * i] = (byte) (buf[i] & 0xff);
                            bytes[2 * i + 1] = (byte) ((buf[i] >> 8) & 0xff);
                        }
                        float rms = (float) Math.sqrt(sum / n);
                        long now = SystemClock.elapsedRealtime();
                        if (now - t0 < 400) noise = Math.max(150f, Math.min(2000f, rms));
                        boolean voice = rms > noise * 2.2f + 250f;
                        if (voice) {
                            spoke = true;
                            lastVoice = now;
                        }
                        final float lvl = Math.min(1f, rms / 4000f);
                        main.post(new Runnable() {
                            @Override
                            public void run() {
                                heard.level(lvl);
                            }
                        });
                        try {
                            JSONObject j = new JSONObject().put("t", "au").put("id", forId).put("d", Base64.encodeToString(bytes, 0, n * 2, Base64.NO_WRAP));
                            // a phone that has come back meanwhile does not know that somebody speaks
                            if (!PhoneLink.send(j, line)) {
                                why = NO_PHONE;
                                break;
                            }
                        } catch (org.json.JSONException ignored) {
                        }
                        if (spoke && now - lastVoice > 2500) {
                            why = "pause";
                            break;
                        }
                        if (!spoke && now - t0 > 6000) {
                            why = "no voice";
                            break;
                        }
                        if (now - t0 > 30000) {
                            why = "30 s";
                            break;
                        }
                    }
                } catch (Exception e) {
                    why = "error " + e;
                    Journal.warn("voice: " + e);
                } finally {
                    try {
                        rec.stop();
                    } catch (Exception ignored) {
                    }
                    rec.release();
                }
                final String w = on ? why : "stopped";
                on = false;
                PhoneLink.send(new PhoneNotes.JSONObjectB().p("t", "sttEnd").p("id", forId).j);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        release(mine);
                        Journal.debug("voice " + forId + " ended: " + w);
                        heard.stopped(w);
                    }
                });
            }
        }, "voice");
        th.start();
        return true;
    }

    void stop() {
        on = false;
    }

    void cancel() {
        if (on) {
            on = false;
            PhoneLink.send(new PhoneNotes.JSONObjectB().p("t", "sttCancel").p("id", id).j);
        }
        release(focus);
    }

    private void release(AudioFocusRequest which) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (am != null && which != null) am.abandonAudioFocusRequest(which);
        if (focus == which) focus = null;
    }
}
