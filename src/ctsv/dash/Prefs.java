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
            Context app = c.getApplicationContext();
            Context early = app.createDeviceProtectedStorageContext();
            try {
                UserManager um = (UserManager) app.getSystemService(Context.USER_SERVICE);
                File mine = new File(early.getDataDir(), "shared_prefs/ctsv.xml");
                if (!mine.exists() && um != null && um.isUserUnlocked()) early.moveSharedPreferencesFrom(app, "ctsv");
            } catch (Throwable t) {
                Journal.warn("moving the settings file", t);
            }
            Keep.guard(early);
            sp = early.getSharedPreferences("ctsv", Context.MODE_PRIVATE);
        }
        return sp;
    }
}
