package ctsv.dash;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

/** Is this the radio the launcher was made on? Asked at the first start, so nobody has to wonder why a button does nothing. */
final class RadioKind {
    private RadioKind() {
    }

    /** the radio's own settings app, its CAN box app and its Bluetooth app */
    private static final String[] APPS = {"com.xyauto.Settings", "com.kyhero.car.myhost", "com.autochips.bluetooth"};

    private static Boolean same;

    static synchronized boolean same(Context c) {
        // the radio stays the same one as long as this runs
        if (same == null) same = missing(c).isEmpty();
        return same;
    }

    /** What is different here, in words. */
    static List<String> missing(Context c) {
        List<String> out = new ArrayList<String>();
        int have = 0;
        for (String p : APPS) {
            try {
                c.getPackageManager().getPackageInfo(p, 0);
                have++;
            } catch (PackageManager.NameNotFoundException e) {
                // counted below
            }
        }
        if (have < APPS.length) out.add(have == 0 ? "other software" : "part of the software");
        if (Build.VERSION.SDK_INT != 27) out.add("Android " + Build.VERSION.RELEASE);
        int w = Math.max(c.getResources().getDisplayMetrics().widthPixels, c.getResources().getDisplayMetrics().heightPixels);
        if (w != 1024) out.add("another screen size");
        return out;
    }

    static String words(Context c) {
        List<String> m = missing(c);
        if (m.isEmpty()) return "The one this was made on";
        StringBuilder b = new StringBuilder("A different one: ");
        for (int i = 0; i < m.size(); i++) b.append(i == 0 ? "" : ", ").append(m.get(i));
        return b.toString();
    }

    static final String MAY_NOT = "The car's data should still work here. The steering wheel, camera and moon buttons may not.";
}
