package ctsv.dash;

/**
 * How bright the screen has to be, from what the car says about its lamps. The dash module names every lamp at key-on
 * and after that only when one changes, so what it said last stays true until it says something else.
 */
final class Night {
    static final int FLOOR = 10;

    private int dash = -1, head = -1, dimmer = -1;

    /** The dash lights, which come on with the parking lamps, and the level of the dimmer wheel (0 to 255). */
    void dash(boolean on, int level) {
        dash = on ? 1 : 0;
        dimmer = level;
        if (!on) head = 0;
    }

    void head(boolean on) {
        head = on ? 1 : 0;
    }

    /** What the car had said before the launcher was started again. The car's own word counts from then on. */
    void before(boolean headOn) {
        if (head < 0 && headOn) head = 1;
    }

    boolean known() {
        return dash >= 0 || head >= 0;
    }

    /** The parking lamps alone do not dim the screen. */
    boolean on() {
        return head == 1 && dash != 0;
    }

    String said() {
        return head == 1 ? "on" : head == 0 ? "off" : "not said";
    }

    /**
     * By night the screen is a share of the day's brightness, so it is never brighter than by day: the dimmer wheel's
     * share times the driver's own. Without a word about the dimmer the radio's own night level takes its place.
     */
    int target(int day, int unitNight, int pct) {
        if (!on()) return day;
        float base = dimmer < 0 ? Math.min(day, unitNight) : day * Math.min(255, dimmer) / 255f;
        return Math.max(Math.min(FLOOR, day), Math.round(base * pct / 100f));
    }
}
