package ctsv.dash;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.provider.Settings;

/**
 * What is particular about this radio (XY Auto AC8227L, Android 8.1): its key messages, its reverse camera and the
 * rights the launcher needs, which its root helper hands out once (see RootJob).
 */
final class HeadUnit {
    private HeadUnit() {
    }

    static final String KEY_ON = "xy.android.acc.on", KEY_OFF = "xy.android.acc.off";
    /** the steering wheel's buttons, sent by the radio's CAN box app */
    static final String WHEEL = "canbus.intent.action.key";

    private static final String[] CAMERA = {"runtime.backcarapp.status", "canbus.backcarapp.status", "sys.xy.backcar.status"};

    /** The reverse camera is about to take the screen. */
    static IntentFilter cameraUp() {
        IntentFilter f = new IntentFilter("autochips.backcar_start");
        f.addAction("xy.android.mcu.backcar.in");
        f.addAction("xy.android.mcu.backcar.in2");
        return f;
    }

    /** True while the reverse camera has the screen: nothing of ours may cover it. */
    static boolean reversing() {
        for (String p : CAMERA) if ("1".equals(prop(p))) return true;
        return false;
    }

    /** looking for it takes longer than asking it, and the page that watches for reverse gear asks up to twenty times a second */
    private static volatile java.lang.reflect.Method get;

    /** One of Android's system properties, "" when it is not set. */
    static String prop(String name) {
        try {
            java.lang.reflect.Method m = get;
            if (m == null) get = m = Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class);
            return (String) m.invoke(null, name, "");
        } catch (Throwable t) {
            return "";
        }
    }

    /**
     * The radio mutes everything while the car is in reverse, unless this setting of its own is 1. It looks at it every
     * time reverse is selected. An app may read it but not write it, so it is written through the root helper.
     */
    private static final String REVERSE_SOUND = "backcarvoice_status";

    static boolean soundInReverse(Context c) {
        return Settings.System.getInt(c.getContentResolver(), REVERSE_SOUND, 0) == 1;
    }

    /** Why the radio's helper did not do something: this very radio can, another one may have no helper at all. */
    static String helpNot(Context c) {
        return RadioKind.same(c) ? "Did not work. Try again." : Same.NOT_ALLOWED;
    }

    /** done hears null when the radio did not take it. Not on the main thread. */
    static void soundInReverse(Context c, boolean on, RootJob.Done done) {
        RootJob.run(c, "reverse", "settings put system " + REVERSE_SOUND + " " + (on ? 1 : 0) + "\necho \"reverse $(settings get system "
                + REVERSE_SOUND + ")\" > $STATE", "reverse " + (on ? 1 : 0), "Settings", 4000L, done);
    }

    private static final String BACKGROUND_GPS = "location_background_throttle_package_whitelist";

    static boolean allowed(Context c, String permission) {
        return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private static boolean listed(Context c) {
        String list = Settings.Global.getString(c.getContentResolver(), BACKGROUND_GPS);
        return list != null && ("," + list + ",").contains("," + c.getPackageName() + ",");
    }

    private static boolean readsMedia(Context c) {
        String on = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return on != null && on.contains(c.getPackageName() + "/");
    }

    static boolean allAllowed(Context c) {
        return missingRights(c).isEmpty();
    }

    /** The rights that are not there, in words, "" when all are. */
    static String missingRights(Context c) {
        StringBuilder b = new StringBuilder();
        if (!allowed(c, Manifest.permission.ACCESS_FINE_LOCATION)) b.append(", location");
        if (!allowed(c, Manifest.permission.RECORD_AUDIO)) b.append(", microphone");
        if (!Settings.canDrawOverlays(c)) b.append(", display over other apps");
        if (!Settings.System.canWrite(c)) b.append(", modify system settings");
        if (!readsMedia(c)) b.append(", notification access");
        return b.length() == 0 ? "" : b.substring(2);
    }

    /**
     * The rights the launcher cannot ask a driver for one by one: its pop-ups over other apps, the speed from the GPS, the
     * microphone for voice replies, the screen's brightness, and what is playing. Without the radio's root helper they
     * have to be switched on by hand once: docs/DEVELOPERS.md, "Permissions".
     */
    static void allow(Context c, RootJob.Done done) {
        String body = rights(c);
        if (body.length() == 0) {
            Prefs.of(c).edit().putBoolean(SetupWhen.GIVEN, true).apply();
            return;
        }
        // handed out once: what was taken away again afterwards stays away
        if (Prefs.of(c).getBoolean(SetupWhen.GIVEN, false)) return;
        RootJob.run(c, "allow", body + "echo allowed > $STATE", "allowed", "rights missing", 4000L, done);
    }

    /** The commands for the rights that are missing, "" when none is. */
    static String rights(Context c) {
        String me = c.getPackageName();
        StringBuilder body = new StringBuilder();
        if (!allowed(c, Manifest.permission.ACCESS_FINE_LOCATION)) body.append("pm grant ").append(me).append(" android.permission.ACCESS_FINE_LOCATION\n");
        if (!allowed(c, Manifest.permission.RECORD_AUDIO)) body.append("pm grant ").append(me).append(" android.permission.RECORD_AUDIO\n");
        if (!Settings.canDrawOverlays(c)) body.append("appops set ").append(me).append(" SYSTEM_ALERT_WINDOW allow\n");
        if (!Settings.System.canWrite(c)) body.append("appops set ").append(me).append(" WRITE_SETTINGS allow\n");
        if (!readsMedia(c)) body.append("cmd notification allow_listener ").append(new ComponentName(c, NowPlayingService.class).flattenToString()).append("\n");
        if (!listed(c)) {
            body.append("W=$(settings get global ").append(BACKGROUND_GPS).append("); [ \"$W\" = null ] && W=\n")
                    .append("settings put global ").append(BACKGROUND_GPS).append(" \"${W:+$W,}").append(me).append("\"\n");
        }
        return body.toString();
    }
}
