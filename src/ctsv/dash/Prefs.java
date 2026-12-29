package ctsv.dash;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.UserManager;

import java.io.File;
import java.util.HashSet;

/**
 * The settings file. It is kept where Android can read it before the screen is unlocked, so the first picture after a start
 * already has the right theme.
 */
final class Prefs {
    private static SharedPreferences sp;

    private Prefs() {
    }

    static synchronized SharedPreferences of(Context c) {
        if (sp == null) {
            Context early = early(c, "ctsv");
            Keep.guard(early);
            SharedPreferences mine = early.getSharedPreferences("ctsv", Context.MODE_PRIVATE);
            Keep.ready(early, mine);
            sp = mine;
        }
        return sp;
    }

    /**
     * What the car still has to hear, in a file of its own. It is asked for right at the start, and on a radio that encrypts its storage
     * the ordinary place can't be read until Android has unlocked it: the launcher crashed there, a few seconds after every cold start.
     */
    static synchronized SharedPreferences owed(Context c) {
        return early(c, "owed").getSharedPreferences("owed", Context.MODE_PRIVATE);
    }

    /** What the car counts, in a file of its own because it changes all the time: see Counters. */
    static synchronized SharedPreferences counters(Context c) {
        return early(c, "counters").getSharedPreferences("counters", Context.MODE_PRIVATE);
    }

    /**
     * What was changed goes to the storage now. Android waits a tenth of a second with it and more when it is busy, and at key-off some radios
     * are dead by then. An empty change waits for all that came before it, so it has a thread of its own. The settings first: see Counters.
     */
    static void hurry(Context c) {
        final SharedPreferences settings = of(c), counters = counters(c);
        new Thread("settings now") {
            @Override
            public void run() {
                surely(settings, "settings");
                surely(counters, "trips");
            }
        }.start();
    }

    /** What the storage did not take, Android writes anew with the next change, also with an empty one: so there is a second try. */
    private static void surely(SharedPreferences sp, String what) {
        if (!sp.edit().commit() && !sp.edit().commit()) Journal.warn("settings: the storage did not take the " + what);
    }

    /** those that were looked at: once this launcher runs, a second file next to one of them only means that Android is writing it */
    private static final HashSet<String> looked = new HashSet<String>();

    /**
     * The place that can always be read. A file an older version has left in the other one moves over as soon as it can. Whoever asks for a
     * file holds the lock from here until Android has it: a second one that came in between would let Android take the old one.
     */
    private static Context early(Context c, String name) {
        Context app = c.getApplicationContext();
        Context early = app.createDeviceProtectedStorageContext();
        try {
            UserManager um = (UserManager) app.getSystemService(Context.USER_SERVICE);
            File file = new File(early.getDataDir(), "shared_prefs/" + name + ".xml");
            if (looked.add(name) && AfterCut.newer(file)) Journal.note("settings: the power went right after " + name + " was written, nothing of it is lost");
            if (!file.exists() && um != null && um.isUserUnlocked()) early.moveSharedPreferencesFrom(app, name);
        } catch (Throwable t) {
            Journal.warn("moving the settings file", t);
        }
        return early;
    }
}
