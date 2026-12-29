package ctsv.dash;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.util.HashMap;

/** Plays the phone app's own notification sound in the car. The sound is fetched from the phone once and kept. */
final class PhoneSound {
    private final Context c;
    private final Handler h = new Handler(Looper.getMainLooper());

    private final HashMap<String, Long> waiting = new HashMap<String, Long>();
    private MediaPlayer mp;
    private AudioFocusRequest focus;

    PhoneSound(Context c) {
        this.c = c.getApplicationContext();
    }

    void play(String id) {
        File f = PhoneLink.sound(id);
        if (f == null) {
            waiting.put(id, android.os.SystemClock.elapsedRealtime());
            PhoneLink.send(new PhoneNotes.JSONObjectB().p("t", "getsnd").p("id", 0).p("snd", id).j);
            return;
        }
        playFile(f);
    }

    void arrived(String id) {
        Long t = waiting.remove(id);
        if (t != null && android.os.SystemClock.elapsedRealtime() - t < 3000) {
            File f = PhoneLink.sound(id);
            if (f != null) playFile(f);
        }
    }

    private void playFile(File f) {
        stop();
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        try {
            if (am != null && !MusicGuard.stopsOthers(c)) {
                focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(aa).build();
                am.requestAudioFocus(focus);
            }
            mp = new MediaPlayer();
            mp.setAudioAttributes(aa);
            mp.setDataSource(f.getPath());
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer m) {
                    stop();
                }
            });
            mp.prepare();
            mp.start();
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    stop();
                }
            }, 4000);
        } catch (Exception e) {
            Journal.warn("phone sound: " + e);
            stop();
        }
    }

    void stop() {
        h.removeCallbacksAndMessages(null);
        if (mp != null) {
            try {
                mp.release();
            } catch (Exception ignored) {
            }
            mp = null;
        }
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (am != null && focus != null) am.abandonAudioFocusRequest(focus);
        focus = null;
    }
}
