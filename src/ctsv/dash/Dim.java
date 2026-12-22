package ctsv.dash;

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

/** Dims the screen when the headlamps are on, following the car's own dimmer wheel. The parking lamps alone do not dim it. */
final class Dim {
    private Dim() {
    }

    static final int FLOOR = 10;

    static int pct = 100;
    private static boolean loaded;

    static void load(Context c) {
        if (loaded) return;
        loaded = true;
        pct = Prefs.of(c).getInt("nightPct", 100);
    }

    static void setPct(Context c, int p) {
        app = c.getApplicationContext();
        load(app);
        pct = Math.max(5, Math.min(100, p));
        Prefs.of(app).edit().putInt("nightPct", pct).apply();
        apply("Night brightness " + pct + " %");
    }
    static final int AGAIN_MS = 600;

    private static Context app;
    private static int night = -1, dimmer = -1;

    private static int head = -1;
    private static long headAt;

    static final long ASK_MS = 30000L, FRESH_MS = 90000L, GIVE_UP_MS = 300000L;
    private static boolean asking;
    private static boolean watching, toldNoRight;
    private static final Handler H = new Handler(Looper.getMainLooper());

    static void set(Context c, final boolean isNight, final int level) {
        app = c.getApplicationContext();
        load(app);
        H.post(new Runnable() {
            @Override
            public void run() {
                boolean came = isNight && night != 1;
                night = isNight ? 1 : 0;
                dimmer = level;
                watch();
                if (came) {
                    headAt = android.os.SystemClock.elapsedRealtime();
                    startAsking();
                } else if (!isNight) {
                    H.removeCallbacks(ASK);
                    asking = false;
                    head = 0;
                }
                apply("the car: parking lamps " + (isNight ? "on" : "off") + ", dimmer " + level);
            }
        });
    }

    static void headlamps(Context c, final boolean on) {
        app = c.getApplicationContext();
        load(app);
        H.post(new Runnable() {
            @Override
            public void run() {
                head = on ? 1 : 0;
                headAt = android.os.SystemClock.elapsedRealtime();
                watch();
                if (night == 1 && !asking) startAsking();
                apply("the car: headlamps " + (on ? "on" : "off"));
            }
        });
    }

    private static void startAsking() {
        H.removeCallbacks(ASK);
        asking = true;
        ASK.run();
    }

    private static final Runnable ASK = new Runnable() {
        @Override
        public void run() {
            long now = android.os.SystemClock.elapsedRealtime();
            if (night != 1 || now - headAt > GIVE_UP_MS) {
                asking = false;
                apply("no headlamp answer for 5 minutes");
                return;
            }
            Sender.question(Sender.HEADLAMPS);
            apply("headlamps asked again");
            H.postDelayed(this, ASK_MS);
        }
    };

    static int target(boolean isNight, int level, int day, int unitNight) {
        if (!isNight) return day;
        int base = level < 0 ? unitNight : level;
        return Math.max(FLOOR, Math.min(255, Math.round(base * pct / 100f)));
    }

    private static int setting(ContentResolver r, String key, int otherwise) {
        try {
            return Settings.System.getInt(r, key, otherwise);
        } catch (RuntimeException e) {
            return otherwise;
        }
    }

    private static void apply(String why) {
        if (app == null || (night < 0 && head < 0)) return;
        if (!Settings.System.canWrite(app)) {
            if (!toldNoRight) Journal.warn("dim: not allowed to set the screen (appops set " + app.getPackageName() + " WRITE_SETTINGS allow)");
            toldNoRight = true;
            return;
        }
        ContentResolver r = app.getContentResolver();
        boolean headOn = head == 1 && android.os.SystemClock.elapsedRealtime() - headAt <= FRESH_MS;
        int t = target(headOn, dimmer, setting(r, "lightOnBrightness", 255), setting(r, "lightOffBrightness", 120));
        try {
            if (setting(r, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) != Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            if (setting(r, Settings.System.SCREEN_BRIGHTNESS, -1) != t) {
                Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS, t);
                Journal.note("dim: screen " + t + " (" + why + ", headlamps " + (head == 1 ? "on" : head == 0 ? "off" : "not said") + ", night brightness " + pct + " %)");
            }
        } catch (RuntimeException e) {
            Journal.warn("dim: the screen setting was refused: " + e);
        }
    }

    private static void watch() {
        if (watching || app == null) return;
        watching = true;
        try {
            app.getContentResolver().registerContentObserver(Settings.System.getUriFor("Headlamp"), false, new ContentObserver(H) {
                @Override
                public void onChange(boolean self) {
                    H.removeCallbacks(AGAIN);
                    H.postDelayed(AGAIN, AGAIN_MS);
                }
            });
        } catch (RuntimeException e) {
            Journal.warn("dim: cannot watch the unit's Headlamp setting: " + e);
        }
    }

    private static final Runnable AGAIN = new Runnable() {
        @Override
        public void run() {
            apply("the unit changed its own headlamp dimming");
        }
    };
}
