package ctsv.dash;

import android.content.SharedPreferences;

/** What is set for the Track page: the shift light (ShiftLight has it) and the look of a warning. No Android in here but the settings' own interface. */
final class TrackSet {
    private TrackSet() {
    }

    static int look;

    static void load(SharedPreferences sp) {
        ShiftLight.load(sp);
        int l = sp.getInt("troubleLook", Trouble.BIG);
        look = l == Trouble.CARD ? l : Trouble.BIG;
    }

    static void rpm(SharedPreferences sp, int by) {
        int to = ShiftLight.at + by * ShiftLight.STEP;
        if (to < ShiftLight.LOWEST || to > ShiftLight.HIGHEST) return;
        ShiftLight.at = to;
        sp.edit().putInt("shiftRpm", to).apply();
    }

    static void style(SharedPreferences sp, int s) {
        ShiftLight.style = s;
        sp.edit().putInt("shiftStyle", s).apply();
    }

    static void color(SharedPreferences sp, int c) {
        ShiftLight.col = c;
        sp.edit().putInt("shiftColor", c).apply();
    }

    static void warm(SharedPreferences sp, boolean on) {
        ShiftLight.warm = on;
        sp.edit().putBoolean("shiftWarm", on).apply();
    }

    static void look(SharedPreferences sp, int l) {
        look = l;
        sp.edit().putInt("troubleLook", l).apply();
    }

    static boolean normal() {
        return ShiftLight.normal() && look == Trouble.BIG;
    }

    /** As it comes: 6,200, Edges, amber, wait until warm, big gauge. */
    static void back(SharedPreferences sp) {
        sp.edit().remove("shiftRpm").remove("shiftStyle").remove("shiftColor").remove("shiftWarm").remove("troubleLook").apply();
        load(sp);
    }
}
