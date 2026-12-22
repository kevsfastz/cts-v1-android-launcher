package ctsv.dash;

import android.content.Context;
import android.content.pm.PackageManager;

/**
 * Can switch the radio's own home screen (com.android.launcher) off, so there is only one Home.
 *
 * At every key-off the radio ends its apps and then asks for Home; its own launcher is on its list of apps to keep, so
 * now and then that one comes up instead of this one. It is only switched off when the driver asks for it (Settings,
 * Display, "Factory home"), and never removed. Whoever takes this launcher off the radio has to switch it on again
 * first: without any Home the radio has nothing to show.
 */
final class HomeGuard {
    private HomeGuard() {
    }

    private static final String FACTORY = "com.android.launcher", KEY = "homeGuard";

    private static boolean wantedOff(Context c) {
        return Prefs.of(c).getBoolean(KEY, false);
    }

    /** What Android says, not what was asked for. A radio without it counts as switched off. */
    static boolean factoryOn(Context c) {
        try {
            return c.getPackageManager().getApplicationInfo(FACTORY, PackageManager.MATCH_DISABLED_COMPONENTS).enabled;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    static void set(Context c, boolean factoryOn) {
        Prefs.of(c).edit().putBoolean(KEY, !factoryOn).apply();
        apply(c, "Settings");
    }

    static void afterStart(Context c) {
        if (wantedOff(c) && factoryOn(c)) apply(c, "start-up");
    }

    private static void apply(Context c, String why) {
        boolean off = wantedOff(c);
        RootJob.run(c, "home", (off ? "pm disable-user --user 0 " : "pm enable ") + FACTORY + " >/dev/null 2>&1\n"
                + "pm list packages -d | grep -q '^package:" + FACTORY + "$' && echo factory-off > $STATE || echo factory-on > $STATE",
                off ? "factory-off" : "factory-on", why);
    }
}
