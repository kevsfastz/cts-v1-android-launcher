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

    static int pct = 100;
    private static boolean loaded;

    static void load(Context c) {
        if (loaded) return;
        loaded = true;
        pct = Math.max(5, Math.min(100, Prefs.of(c).getInt("nightPct", 100)));
        NIGHT.before(Prefs.of(c).getBoolean("headlampsOn", false));
    }

    static void setPct(Context c, int p) {
        app = c.getApplicationContext();
        load(app);
        pct = Math.max(5, Math.min(100, p));
        Prefs.of(app).edit().putInt("nightPct", pct).apply();
        // the slider sends every step of the way: only where it stops is worth a line
        sliding = true;
        apply("Night brightness " + pct + " %");
        sliding = false;
        H.removeCallbacks(STOPPED);
        H.postDelayed(STOPPED, 2000L);
    }

    private static boolean sliding;
    private static final Runnable STOPPED = new Runnable() {
        @Override
        public void run() {
            Journal.note("dim: night brightness set to " + pct + " %");
        }
    };
    static final int AGAIN_MS = 600;
    private static final int RELIT_MS = 150;

    private static Context app;
    private static final Night NIGHT = new Night();
    private static boolean watching, toldNoRight;
    private static final Handler H = new Handler(Looper.getMainLooper());

    static void set(Context c, final boolean dashLights, final int level) {
        app = c.getApplicationContext();
        load(app);
        H.post(new Runnable() {
            @Override
            public void run() {
                NIGHT.dash(dashLights, level);
                came("the car: parking lamps " + (dashLights ? "on" : "off") + ", dimmer " + level);
            }
        });
    }

    static void headlamps(Context c, final boolean on) {
        app = c.getApplicationContext();
        load(app);
        H.post(new Runnable() {
            @Override
            public void run() {
                NIGHT.head(on);
                came("the car: headlamps " + (on ? "on" : "off"));
            }
        });
    }

    private static void came(String what) {
        watch();
        boolean on = NIGHT.on();
        if (Prefs.of(app).getBoolean("headlampsOn", false) != on) Prefs.of(app).edit().putBoolean("headlampsOn", on).apply();
        apply(what);
    }

    private static int setting(ContentResolver r, String key, int otherwise) {
        try {
            return Settings.System.getInt(r, key, otherwise);
        } catch (RuntimeException e) {
            return otherwise;
        }
    }

    /** The radio has just lit its panel, and it does that at its own brightness: ours is written once more. */
    static void again(Context c) {
        app = c.getApplicationContext();
        load(app);
        H.removeCallbacks(RELIT);
        H.postDelayed(RELIT, RELIT_MS);
    }

    /** The same number once more would not reach the panel, so it goes one beside it for a moment. */
    private static final Runnable RELIT = new Runnable() {
        @Override
        public void run() {
            if (!Settings.System.canWrite(app)) return;
            ContentResolver r = app.getContentResolver();
            final int now = setting(r, Settings.System.SCREEN_BRIGHTNESS, 255);
            Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS, now > 128 ? now - 1 : now + 1);
            H.postDelayed(new Runnable() {
                @Override
                public void run() {
                    Settings.System.putInt(app.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, now);
                    apply("the radio lit its panel");
                }
            }, RELIT_MS);
        }
    };

    /** Without this right the slider changes nothing. */
    static boolean can(Context c) {
        return Settings.System.canWrite(c);
    }

    private static void apply(String why) {
        if (app == null || !NIGHT.known()) return;
        if (!Settings.System.canWrite(app)) {
            if (!toldNoRight) Journal.warn("dim: not allowed to set the screen (appops set " + app.getPackageName() + " WRITE_SETTINGS allow)");
            toldNoRight = true;
            return;
        }
        ContentResolver r = app.getContentResolver();
        int t = NIGHT.target(setting(r, "lightOnBrightness", 255), setting(r, "lightOffBrightness", 120), pct);
        try {
            if (setting(r, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) != Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            if (setting(r, Settings.System.SCREEN_BRIGHTNESS, -1) != t) {
                Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS, t);
                if (!sliding) Journal.note("dim: screen " + t + " (" + why + ", headlamps " + NIGHT.said() + ", night brightness " + pct + " %)");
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
