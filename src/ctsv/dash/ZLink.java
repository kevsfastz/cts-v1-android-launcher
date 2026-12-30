package ctsv.dash;

import android.content.Context;

/**
 * ZLink is the radio's CarPlay and Android Auto app. It keeps the USB port and the Wi-Fi busy, so it can be
 * switched off in Settings. It is left alone until somebody does.
 */
final class ZLink {
    private ZLink() {
    }

    static final String PKG = "com.zjinnova.zlink";
    private static final String KEY = "zlink";

    static boolean on(Context c) {
        return Prefs.of(c).getBoolean(KEY, true);
    }

    static void set(Context c, boolean on) {
        set(c, on, "the switch", null);
    }

    /** done hears on which side the radio left it, or null when it did not work. Not on the main thread. */
    static void set(Context c, boolean on, String why, RootJob.Done done) {
        Prefs.of(c).edit().putBoolean(KEY, on).apply();
        apply(c, on, why, done);
    }

    /** It is on this radio, switched off or not. */
    static boolean here(Context c) {
        try {
            c.getPackageManager().getApplicationInfo(PKG, 0);
            return true;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    static void afterStart(Context c) {
        boolean on = on(c);
        if (!on) apply(c, false, "start-up", null);
    }

    private static void apply(Context c, final boolean on, final String why, RootJob.Done done) {
        // it can't say goodbye any more when it is ended
        if (!on) PhoneThere.off();
        String body = on
                ? "pm enable " + PKG + "\nsetprop ctl.start z-link\necho on > $STATE"
                : "pm disable-user --user 0 " + PKG + "\nam force-stop " + PKG + "\nsetprop ctl.stop z-link\n"
                + "pkill z-mdnsd\npkill z-link\necho off > $STATE";
        RootJob.run(c, "zlink", body, on ? "on" : "off", why, 4000L, done);
    }
}
