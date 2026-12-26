package ctsv.dash;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.UserManager;

import java.io.File;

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
    static SharedPreferences owed(Context c) {
        return early(c, "owed").getSharedPreferences("owed", Context.MODE_PRIVATE);
    }

    /** What the car counts, in a file of its own because it changes all the time: see Counters. */
    static SharedPreferences counters(Context c) {
        return early(c, "counters").getSharedPreferences("counters", Context.MODE_PRIVATE);
    }

    /** The place that can always be read. A file an older version has left in the other one moves over as soon as it can. */
    private static Context early(Context c, String name) {
        Context app = c.getApplicationContext();
        Context early = app.createDeviceProtectedStorageContext();
        try {
            UserManager um = (UserManager) app.getSystemService(Context.USER_SERVICE);
            File file = new File(early.getDataDir(), "shared_prefs/" + name + ".xml");
            if (!file.exists() && um != null && um.isUserUnlocked()) early.moveSharedPreferencesFrom(app, name);
        } catch (Throwable t) {
            Journal.warn("moving the settings file", t);
        }
        return early;
    }
}
