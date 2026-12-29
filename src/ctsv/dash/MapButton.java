package ctsv.dash;

/**
 * Which app the Map button opens, on the home screen and in the bottom bar. The other one stands in when the chosen one is
 * not on the radio. A map app of your own (map.package in the settings file) still has the Map page to itself.
 */
final class MapButton {
    private MapButton() {
    }

    /** the setting: 0 or 1, the place in these lists */
    static final String KEY = "mapApp";
    static final String[] NAMES = {"Google Maps", "Waze"}, APPS = {"com.google.android.apps.maps", "com.waze"};

    /** In the order they are tried. Whatever is in the settings file, one of the two comes first. */
    static String[] order(int pick) {
        return pick == 1 ? new String[]{APPS[1], APPS[0]} : new String[]{APPS[0], APPS[1]};
    }

    /** What the driver has to know about his choice, or "". */
    static String note(int pick, boolean maps, boolean waze) {
        boolean first = pick == 1 ? waze : maps, other = pick == 1 ? maps : waze;
        if (first) return "";
        String name = NAMES[pick == 1 ? 1 : 0];
        return other ? name + " is not on this radio, so " + NAMES[pick == 1 ? 0 : 1] + " opens" : name + " is not on this radio";
    }
}
