package ctsv.notify;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** Which of this phone's notifications go to the radio: all of them, until somebody switches an app off. */
final class Messages {
    private Messages() {
    }

    private static SharedPreferences kept(Context c) {
        return c.getApplicationContext().getSharedPreferences("messages", Context.MODE_PRIVATE);
    }

    static boolean on(Context c) {
        return kept(c).getBoolean("on", true);
    }

    static void on(Context c, boolean yes) {
        kept(c).edit().putBoolean("on", yes).apply();
    }

    static Set<String> off(Context c) {
        return new HashSet<String>(kept(c).getStringSet("off", new HashSet<String>()));
    }

    static void may(Context c, String app, boolean yes) {
        Set<String> off = off(c);
        if (yes) off.remove(app);
        else off.add(app);
        kept(c).edit().putStringSet("off", off).apply();
    }

    /** The apps that have sent something so far: some have no icon to open them with, and are only known by that. */
    static Set<String> seen(Context c) {
        return new HashSet<String>(kept(c).getStringSet("seen", new HashSet<String>()));
    }

    static void saw(Context c, String app) {
        Set<String> seen = kept(c).getStringSet("seen", new HashSet<String>());
        if (seen.contains(app)) return;
        seen = new HashSet<String>(seen);
        seen.add(app);
        kept(c).edit().putStringSet("seen", seen).apply();
    }

    static boolean may(Context c, String app) {
        return on(c) && !kept(c).getStringSet("off", new HashSet<String>()).contains(app);
    }
}
