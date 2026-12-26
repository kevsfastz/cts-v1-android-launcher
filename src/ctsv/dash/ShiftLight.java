package ctsv.dash;

import android.content.SharedPreferences;

/**
 * The shift light of the Track page: when it begins, how far it has grown, and when it says "now". It begins 1,800 rpm before the
 * shift point and grows in a straight line with the engine speed, up and down, with nothing in between that would make it late. At
 * the shift point it pulses, until the engine is 150 rpm under it. No Android in here but the settings' own interface.
 */
final class ShiftLight {
    static final String RPM = "shiftRpm", COLOR_KEY = "shiftColor", WARM = "shiftWarm", STYLE = "shiftStyle";
    static final int LEAD = 1800, UNDER = 150, SOON = 40, LOWEST = 3000, HIGHEST = 7000, STEP = 100, NORMAL = 6200;
    private static final long PULSE_MS = 250, FULL_MS = 90;

    static final int EDGES = 0, BAR = 1, RING = 2;
    static final String[] STYLES = {"Edges", "Bar", "Ring"};
    static final String[] NAME = {"Amber", "Yellow", "White", "Green", "Blue", "Violet", "Red"};
    static final int[] COLOR = {0xffffa000, 0xffffe600, 0xffffffff, 0xff19e06a, 0xff1e9bff, 0xffb455ff, 0xffff2d2d};
    /** a check mark on that color */
    static final int[] MARK = {0xff0b0c0d, 0xff0b0c0d, 0xff0b0c0d, 0xff0b0c0d, 0xffffffff, 0xffffffff, 0xffffffff};
    static final int RED = 6;

    /** what is set */
    static int at = NORMAL, col, style;
    static boolean warm = true;

    static void load(SharedPreferences sp) {
        at = sane(sp.getInt(RPM, NORMAL));
        col = in(sp.getInt(COLOR_KEY, 0), COLOR.length);
        style = in(sp.getInt(STYLE, EDGES), STYLES.length);
        warm = sp.getBoolean(WARM, true);
    }

    static int sane(int rpm) {
        return rpm < LOWEST || rpm > HIGHEST ? NORMAL : rpm;
    }

    private static int in(int v, int n) {
        return v >= 0 && v < n ? v : 0;
    }

    static int color() {
        return COLOR[col];
    }

    static boolean normal() {
        return at == NORMAL && col == 0 && style == EDGES && warm;
    }

    /**
     * Why there is no light now: the engine is cold and he wants to wait. By the oil; the engine of 2004 and 2005 does not know its
     * oil temperature, there the coolant counts. What nobody knows holds nothing back.
     */
    static boolean waits(double oilF, double coolantF) {
        return warm && (!Double.isNaN(oilF) ? WarmUp.cold(WarmUp.OIL, oilF) : !Double.isNaN(coolantF) && WarmUp.cold(WarmUp.COOLANT, coolantF));
    }

    // ---------- the light itself ----------

    private boolean on;
    /** the engine has really been there: only looked ahead, it goes out again when it does not come */
    private boolean there;
    private long since;
    private float grown;

    void rpm(double rpm, long now, boolean dark) {
        rpm(rpm, rpm, now, dark);
    }

    /** rpm: the engine speed now, as far as anybody can tell (Climb). read: the last reading. dark: no light now, whatever the engine does. */
    void rpm(double rpm, double read, long now, boolean dark) {
        if (dark || Double.isNaN(rpm)) {
            on = there = false;
            grown = 0f;
            return;
        }
        there |= read >= at;
        if (rpm >= at) {
            if (!on) since = now;
            on = true;
        } else if (rpm < at - (there ? UNDER : SOON)) on = false;
        there &= on;
        grown = (float) Math.max(0, Math.min(1, (rpm - (at - LEAD)) / LEAD));
    }

    /** 0 = dark, 1 = at the shift point */
    float grown() {
        return on ? 1f : grown;
    }

    /** Shift now. */
    boolean now() {
        return on;
    }

    /** How strong it is in this moment of the pulse: full at once, then down to 55 % until the next one. */
    float beat(long now) {
        if (!on) return 0f;
        float ms = (now - since) % PULSE_MS;
        return ms < FULL_MS ? 1f : 1f - 0.45f * (ms - FULL_MS) / (PULSE_MS - FULL_MS);
    }
}
