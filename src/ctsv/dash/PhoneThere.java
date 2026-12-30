package ctsv.dash;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Is a phone on the radio's USB for CarPlay or Android Auto? When the OBD cable is missing the launcher switches that socket off and on,
 * which brings back a cable that didn't come up. Whoever has pulled the cable out to plug in his phone lost CarPlay by that, up to three
 * times on every drive. So a socket with something else on it is left alone until the next key-on.
 * Without a wire the phone needs nothing of the USB, and the cable may be looked for as always.
 * And while the phone's own screen is on the glass it shows its messages itself: ours would lie over it a second time.
 */
final class PhoneThere {
    private PhoneThere() {
    }

    /** What the radio's app for CarPlay and Android Auto tells everybody, with "status" and "phoneMode". The radio's own Bluetooth and FM apps listen to it too. */
    static final String SAYS = "com.zjinnova.zlink", STATUS = "status", MODE = "phoneMode";

    /** the setting: a phone was connected on this radio, so the steps are not needed any more, see PhoneSteps */
    static final String ONCE = "_phoneScreenOnce";

    static boolean connected() {
        return connected;
    }

    /** by wire, as that app says */
    private static volatile boolean wire;
    /** something that is not ours was on the socket. For CarPlay the radio may turn its side of the USB around, and then the phone is in no list any more */
    private static volatile boolean seen;

    /** a phone is connected with that app, by wire or not */
    private static volatile boolean connected;
    /** what that app said last about its own page: 1 = it is on the glass, also with the phone's screen in it, 0 = something else is, -1 = it has not said */
    private static volatile int page = -1;
    /** when it said the last CONNECTED, and the last word about its page */
    private static volatile long connectedAt, pageAt;
    /** So old a word may be and still belong to the new key: that app can be faster than the launcher after a sleep. Less than the shortest sleep that counts, LauncherActivity.WAKE_OFF_MS */
    static final long FRESH_MS = 8000L;

    /** The phone's own screen is what he sees. launcher: ours is in front. */
    static boolean onGlass(boolean launcher) {
        return connected && !launcher && page != 0;
    }

    /** Something else hangs on the socket that would lose its power. */
    static boolean onSocket() {
        return wire || seen;
    }

    /** The key was off, or the radio slept: whatever was there has to come again. now: SystemClock.elapsedRealtime(), which goes on in a sleep. */
    static void newKey(long now) {
        seen = false;
        if (!connected || now - connectedAt >= FRESH_MS) off();
        else if (now - pageAt >= FRESH_MS) page = -1;
    }

    /** That app was switched off, or it has started again: then it says it anew when a phone is there. */
    static void off() {
        wire = false;
        connected = false;
        // what it said about its page was about the last phone
        page = -1;
    }

    /** One more on the USB that is none of ours. Only the first bus is the socket that is switched; a hub is no phone. */
    static void usb(String name, int kind) {
        if (name != null && name.startsWith("/dev/bus/usb/001/") && kind != 9) seen = true;
    }

    /** Returns what is new, for the log, or null. */
    static String said(String status, String mode, long now) {
        String s = status != null && status.matches("[A-Z_]{1,30}") ? status : "", m = mode != null && KNOWN.matcher(mode).matches() ? mode : "";
        boolean was = wire;
        if (s.startsWith("DISCONNECT")) off();
        else if (s.equals("CONNECTED")) {
            // the word as it came: the one for the log is empty when it is not known
            wire = mode == null || !mode.toLowerCase(Locale.US).contains("wireless");
            connected = true;
            connectedAt = now;
        } else {
            if (s.equals("MAIN_PAGE_SHOW") || s.equals("MAIN_PAGE_HIDDEN")) {
                page = s.equals("MAIN_PAGE_SHOW") ? 1 : 0;
                pageAt = now;
            } else if (s.equals("ENTER")) off();
            return null;
        }
        return s.toLowerCase(Locale.US) + (m.isEmpty() ? "" : ", " + m) + (was != wire ? wire ? ", the USB is left alone" : ", the USB is free again" : "");
    }

    /** It comes from another app and stands in the log: no name of a phone may get there. */
    private static final Pattern KNOWN = Pattern.compile("(?i)[a-z_]{0,12}(carplay|auto|hicar|carlife|mirror|airplay)[a-z_]{0,16}");

    /** Takes our adapter off the USB in good order before its power goes, see also CarLink.power(). */
    static final String DETACH = "for d in /sys/bus/usb/devices/1-*; do grep -qE '^(2341|0403)$' $d/idVendor 2>/dev/null && [ -e $d/remove ] && echo 1 > $d/remove; done\n";

    /** The last look before the socket goes off and on: is there a phone or a stick on it by now? 1d6b and 09 are the socket itself and hubs. */
    private static final String OTHERS = "for d in /sys/bus/usb/devices/1-*; do [ -f $d/idVendor ] || continue; grep -qE '^(2341|0403|1d6b)$' $d/idVendor && continue; "
            + "grep -q 09 $d/bDeviceClass || { echo reset-busy > $STATE; exit; }; done\n";

    /** The socket off and on. A phone may be plugged in during the two seconds as well: so it looks again right before. */
    static String resetJob(String want) {
        return "[ \"$(cat " + want + ")\" = off ] && { echo reset-not-wanted > $STATE; exit; }\n"
                + OTHERS + DETACH + "sleep 2\n" + OTHERS + "dumpsys usb set-port-roles otg sink device\nsleep 3\n"
                + "dumpsys usb set-port-roles otg source host\necho reset > $STATE";
    }
}
