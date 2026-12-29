package ctsv.dash;

import android.content.SharedPreferences;

/**
 * From where the oil, the coolant and the transmission count as warm. The numbers it comes with are the launcher's own, GM names
 * none for this; the owner sets his. The engine of 2004 and 2005 has no oil temperature: there the other two decide. No Android in
 * here but the settings' own interface.
 */
final class WarmUp {
    private WarmUp() {
    }

    static final int OIL = 0, COOLANT = 1, TRANS = 2, STEP = 5;
    static final String[] KEY = {"warmOil", "warmCoolant", "warmTrans"}, NAME = {"Oil", "Coolant", "Transmission"},
            VALUE = {GaugeValue.OIL_TEMP, GaugeValue.COOLANT, GaugeValue.TRANS};
    static final int[] NORMAL = {160, 170, 110}, LO = {100, 100, 50}, HI = {300, 260, 250};
    private static final int[] mark = NORMAL.clone();

    static void load(SharedPreferences sp) {
        mark[OIL] = sane(OIL, sp.getInt("warmOil", 160));
        mark[COOLANT] = sane(COOLANT, sp.getInt("warmCoolant", 170));
        mark[TRANS] = sane(TRANS, sp.getInt("warmTrans", 110));
    }

    private static int sane(int i, int f) {
        return f < LO[i] + STEP || f > HI[i] - STEP ? NORMAL[i] : f;
    }

    /** in Fahrenheit */
    static int mark(int i) {
        return mark[i];
    }

    /** One tap: five degrees of what is on the screen. */
    static void step(SharedPreferences sp, int i, int by) {
        int f = Units.metric ? Math.round((Math.round((mark[i] - 32) * 5f / 9f / STEP) + by) * STEP * 9f / 5f + 32) : mark[i] + by * STEP;
        if (f < LO[i] + STEP || f > HI[i] - STEP) return;
        mark[i] = f;
        SharedPreferences.Editor e = sp.edit();
        if (i == OIL) e.putInt("warmOil", f);
        else if (i == COOLANT) e.putInt("warmCoolant", f);
        else e.putInt("warmTrans", f);
        e.apply();
    }

    static boolean normal() {
        return java.util.Arrays.equals(mark, NORMAL);
    }

    static void back(SharedPreferences sp) {
        System.arraycopy(NORMAL, 0, mark, 0, 3);
        sp.edit().remove("warmOil").remove("warmCoolant").remove("warmTrans").apply();
    }

    /** As it stands on the screen: a reading that shows the same number as the mark is warm. */
    static boolean cold(int i, double f) {
        return Double.isNaN(f) || Math.round(shown(f)) < Math.round(shown(mark[i]));
    }

    private static double shown(double f) {
        return Units.metric ? (f - 32) * 5 / 9 : f;
    }

    /** All of them that the car has are at their mark. has: which ones this car can say. A value that has not come is not warm. */
    static boolean ready(double[] f, boolean[] has) {
        for (int i = 0; i < 3; i++) if (has[i] && cold(i, f[i])) return false;
        return has[OIL] || has[COOLANT] || has[TRANS];
    }

    /** "Coolant is over its limit.", or null: then nothing is too hot. red: which ones are. */
    static String hot(boolean[] red) {
        String s = null;
        int n = 0;
        for (int i = 0; i < 3; i++) if (red[i]) {
            s = s == null ? NAME[i] : s + " and " + NAME[i].toLowerCase(java.util.Locale.US);
            n++;
        }
        return s == null ? null : s + (n > 1 ? " are over their limits." : " is over its limit.");
    }

    /** "Oil and transmission are still cold." What has not been heard is not called cold. */
    static String says(double[] f, boolean[] has) {
        StringBuilder b = new StringBuilder();
        int cold = 0, silent = 0, all = 0;
        String last = null;
        for (int i = 0; i < 3; i++) {
            if (!has[i]) continue;
            all++;
            if (Double.isNaN(f[i])) silent++;
            else if (cold(i, f[i])) {
                if (last != null) b.append(b.length() == 0 ? "" : ", ").append(last);
                last = NAME[i].toLowerCase(java.util.Locale.US);
                cold++;
            }
        }
        if (cold == 0) {
            if (silent == all) return "Waiting for the engine.";
            if (silent > 0) return "Still waiting for a reading.";
            for (int i = 0; i < 3; i++) if (has[i]) {
                if (last != null) b.append(b.length() == 0 ? "" : ", ").append(last);
                last = NAME[i].toLowerCase(java.util.Locale.US);
            }
        }
        String s = (b.length() == 0 ? "" : b + " and ") + last;
        if (cold == 0) return Character.toUpperCase(s.charAt(0)) + s.substring(1) + (all > 1 ? " are warm." : " is warm.");
        return Character.toUpperCase(s.charAt(0)) + s.substring(1) + (cold > 1 ? " are" : " is") + " still cold.";
    }
}
