package ctsv.dash;

import android.content.ComponentName;
import android.content.Context;
import android.media.browse.MediaBrowser;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/** Wakes the SiriusXM app's player after a start, so the first tap on the music button does not wait for it. */
final class Warm {
    private Warm() {
    }

    static final String[][] MEDIA = {
            {"com.sirius", "com.sxmp.playback.mediaengine.platform.PlaybackService"}};

    static final long HOLD_MS = 20000L, AGAIN_MS = 5 * 60000L;
    private static long lastAt;
    private static final Handler H = new Handler(Looper.getMainLooper());

    static void media(Context c) {
        long now = SystemClock.elapsedRealtime();
        if (lastAt != 0 && now - lastAt < AGAIN_MS) return;
        lastAt = now;
        final Context app = c.getApplicationContext();
        for (final String[] m : MEDIA) {
            try {
                app.getPackageManager().getPackageInfo(m[0], 0);
            } catch (Exception e) {
                continue;
            }
            final long t0 = SystemClock.uptimeMillis();
            final MediaBrowser[] mb = new MediaBrowser[1];
            try {
                mb[0] = new MediaBrowser(app, new ComponentName(m[0], m[1]), new MediaBrowser.ConnectionCallback() {
                    @Override
                    public void onConnected() {
                        Journal.debug("warm: " + m[0] + " is up (" + (SystemClock.uptimeMillis() - t0) + " ms)");
                    }

                    @Override
                    public void onConnectionFailed() {
                        Journal.debug("warm: " + m[0] + " started, it does not let us browse (" + (SystemClock.uptimeMillis() - t0) + " ms)");
                    }
                }, null);
                mb[0].connect();
            } catch (Exception e) {
                Journal.warn("warm: " + m[0] + ": " + e);
                continue;
            }
            H.postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        mb[0].disconnect();
                    } catch (Exception e) {
                    }
                }
            }, HOLD_MS);
        }
    }
}
