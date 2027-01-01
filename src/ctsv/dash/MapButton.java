package ctsv.dash;

/**
 * Which app the Map button opens, on the home screen and in the bottom bar. The other one stands in when the chosen one is
 * not on the radio. A map app of your own (map.package in the settings file) still has the Map page to itself.
 * Who uses CarPlay or Android Auto has his maps in there: then the button is that one, with its own name and icon. It is one button for
 * both, because the radio has one app for both: it shows whatever phone is connected.
 */
final class MapButton {
    private MapButton() {
    }

    /** the setting: the place in these names */
    static final String KEY = "mapApp";
    static final String[] NAMES = {"Google Maps", "Waze", "CarPlay / Auto"}, APPS = {"com.google.android.apps.maps", "com.waze"};

    /** What is in the settings file may come from a newer launcher. */
    static int pick(int kept) {
        return kept > 0 && kept < NAMES.length ? kept : 0;
    }

    /** It opens the phone's own screen instead of a map. */
    static boolean phone(int pick) {
        return pick == 2;
    }

    /** The question in the setup, "Do you use CarPlay or Android Auto?": Yes and then No, and everything is as it was before. */
    static final class Before {
        private final int map;
        private final boolean app;

        /** app: the radio's app for it was switched on */
        Before(int map, boolean app) {
            this.map = map;
            this.app = app;
        }

        int pick(boolean yes) {
            return yes ? 2 : phone(map) ? 0 : map;
        }

        /** It was switched on by the Yes only. now: it is on */
        boolean off(boolean yes, boolean now) {
            return !yes && now && !app;
        }
    }

    /** Under the button on the home screen. */
    static String label(int pick) {
        return phone(pick) ? NAMES[pick] : "Map";
    }

    /** The same by its package too: Car Link 2.0 on FYT radios. */
    static boolean opensPhone(String app, String pkg) {
        return pkg.equals("com.syu.carlink") || opensPhone(app);
    }

    /** The radio's app for the phone's screen has another name on every make. Google's own Android Auto is the half for the phone, not this one. */
    static boolean opensPhone(String app) {
        String s = app.toLowerCase(java.util.Locale.US).replace(" ", "");
        return s.startsWith("zlink") || s.startsWith("tlink") || s.startsWith("carplay") || s.startsWith("speedplay") || s.startsWith("autokit") || s.startsWith("carlink");
    }

    /** In the order they are tried. Whatever is in the settings file, one of the two comes first. */
    static String[] order(int pick) {
        return pick == 1 ? new String[]{APPS[1], APPS[0]} : new String[]{APPS[0], APPS[1]};
    }

    /** What the driver has to know about his choice, or "". */
    static String note(int pick, boolean maps, boolean waze) {
        boolean first = pick == 1 ? waze : maps, other = pick == 1 ? maps : waze;
        if (first) return "";
        String name = NAMES[pick == 1 ? 1 : 0];
        return other ? name + " is missing, " + NAMES[pick == 1 ? 0 : 1] + " opens" : name + " is not on this radio";
    }
}
