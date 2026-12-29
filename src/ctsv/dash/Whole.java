package ctsv.dash;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.concurrent.TimeUnit;

/**
 * The launcher translated for this radio's processor. After every update Android has only its packed form: it works out what it needs
 * while the launcher runs, and the same again after every start. What was used it translates once for good, at night, on a charger: no
 * car radio ever sees that. An app may ask Android for it itself, for itself and without the radio's helper: tried on Android 8.1, 9 and
 * 10; 14 says no, and then it is not asked again. So it is done some time after the start, once Android has seen what is used, and twice
 * more after some hours, when more pages were open. Not on the road; Android does it in the background, behind everything else, and the
 * launcher begins with it at its next start. Main thread.
 */
final class Whole {
    private Whole() {
    }

    /** which installation it was done for, by the time Android has put it on, and how often: "1798412345678 2" */
    static final String KEY = "_translated";
    static final int MOST = 3;
    private static final long FIRST_MS = 10 * 60000L, NEXT_MS = 3 * 3600000L, PARKED_MS = 60000L, LONGEST_MIN = 30L;
    private static final Handler h = new Handler(Looper.getMainLooper());

    /** After every start. */
    static void soon(Context c) {
        begin(c.getApplicationContext(), FIRST_MS);
    }

    private static void begin(final Context app, long wait) {
        h.removeCallbacksAndMessages(null);
        final long on = installed(app);
        if (on <= 0L || News.times(Prefs.of(app).getString(KEY, ""), on) >= MOST) return;
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                // the one before may have heard "no" since this one was set
                if (News.times(Prefs.of(app).getString(KEY, ""), on) >= MOST) return;
                if (Car.moving() || Update.installing) {
                    h.postDelayed(this, PARKED_MS);
                    return;
                }
                // written down first: should it ever take the radio down, it is not tried for ever
                Prefs.of(app).edit().putString(KEY, on + " " + (News.times(Prefs.of(app).getString(KEY, ""), on) + 1)).apply();
                ask(app, on);
                begin(app, NEXT_MS);
            }
        }, wait);
    }

    private static long installed(Context app) {
        try {
            return app.getPackageManager().getPackageInfo(app.getPackageName(), 0).lastUpdateTime;
        } catch (Exception e) {
            return 0L;
        }
    }

    private static void ask(final Context app, final long on) {
        Thread t = new Thread("translate") {
            @Override
            public void run() {
                long t0 = SystemClock.elapsedRealtime();
                Process p = null;
                try {
                    p = new ProcessBuilder("/system/bin/cmd", "package", "compile", "-m", "speed-profile", app.getPackageName()).redirectErrorStream(true).start();
                    p.getOutputStream().close();
                    // it says something when it is through, and that waits for us: whoever read first would wait for ever when nothing comes
                    if (!p.waitFor(LONGEST_MIN, TimeUnit.MINUTES)) {
                        Journal.note("launcher: not translated for this radio, Android was not through with it after " + LONGEST_MIN + " minutes");
                        return;
                    }
                    byte[] b = new byte[80];
                    int n = p.getInputStream().read(b);
                    boolean yes = n > 0 && new String(b, 0, n, "UTF-8").startsWith("Success");
                    if (!yes) Prefs.of(app).edit().putString(KEY, on + " " + MOST).apply();
                    Journal.note(yes ? "launcher: translated for this radio in " + (SystemClock.elapsedRealtime() - t0) / 1000L + " s" : "launcher: not translated for this radio, Android doesn't do that for an app");
                } catch (Exception e) {
                    Journal.note("launcher: not translated for this radio: " + e.getClass().getSimpleName());
                } finally {
                    if (p != null) p.destroy();
                }
            }
        };
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }
}
