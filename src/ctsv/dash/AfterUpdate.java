package ctsv.dash;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;

/**
 * Another version of the launcher is on. Where the radio's helper has done that it starts it, too. Where Android has asked the driver
 * nobody does: the old one is gone, and the screen stays black until somebody presses Home. Android tells the new one, and only that one,
 * that it is there now, so it comes to the front itself.
 */
public class AfterUpdate extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction()) || !Front.updated(by(c), c.getPackageName(), LauncherActivity.now != null)) return;
        // as the Home key does it: with the name of the page in it Android 9 and newer make an ordinary app of the home screen
        Intent home = Setup.isHome(c) ? new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(c.getPackageName()) : new Intent(c, LauncherActivity.class);
        try {
            c.startActivity(home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Journal.note("update: installed, the launcher comes back" + (comes(c) ? "" : ", if Android lets it"));
        } catch (RuntimeException e) {
            Journal.warn("update: installed, but the launcher could not come back: " + e);
        }
    }

    /**
     * Who has put this version on, as Android remembers it: the launcher itself when Android has asked the driver, nobody when the radio's
     * helper did it, Android's own installer when somebody has opened the file. Seen so on Android 8.1, 9, 10 and 14.
     */
    private static String by(Context c) {
        try {
            return c.getPackageManager().getInstallerPackageName(c.getPackageName());
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The next version may come to the front by itself. */
    static boolean comes(Context c) {
        return !Front.behind(Build.VERSION.SDK_INT, false) || Settings.canDrawOverlays(c);
    }
}
