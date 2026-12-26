package ctsv.dash;

import android.content.SharedPreferences;

/**
 * The fans on "Car controls": low or high, and for how many minutes. What was used last stands there the next time. They go on while
 * other pages are open; Fans does it, and ends it with the time, the key, or a low battery. With demo data on they are only played.
 */
final class FanPick {
    private static final int[] QUICK = {1, 5, 10, 20, 30}, SHORT = {1, 2, 3, 4};

    /** So many buttons there are at most: which engine this is may change while the launcher runs. */
    static final int BUTTONS = QUICK.length;

    /** The minutes that take one tap. The engine of 2004 and 2005 ends the fans after four. */
    static int[] quick() {
        return Fans.most() < Fans.MOST ? SHORT : QUICK;
    }
    static final String[] NAME = {"", "Low", "High"};
    private final SharedPreferences sp;
    private final Setups.Fans last;
    /** the speed whose panel is open, Fans.OFF = none is */
    int open = Fans.OFF;
    int minutes;
    private long demoUntil;
    private int demo;

    FanPick(SharedPreferences sp) {
        this.sp = sp;
        last = Setups.Fans.read(sp);
        minutes = last.minutes;
    }

    int on() {
        return demo != Fans.OFF || Car.demoNow() ? demo : Fans.on();
    }

    /** The engine computer has said yes to it: before that nobody knows whether they run. */
    boolean runs() {
        return demo != Fans.OFF || Fans.runs();
    }

    private final Given given = new Given();

    private int given() {
        if (on() == Fans.OFF && !Car.demoNow()) return given.now(Fans.given());
        given.on();
        return Held.GIVEN;
    }

    /** They were on, and the engine computer has not said yet that it has them back. */
    boolean ends() {
        return given() == Held.GIVING;
    }

    /** And it says nothing about it. */
    boolean unsaid() {
        return given() == Held.UNSAID;
    }

    long left() {
        return demo != Fans.OFF ? Math.max(0, demoUntil - android.os.SystemClock.elapsedRealtime()) : Fans.left();
    }

    float share() {
        return left() / (minutes * 60000f);
    }

    /** "Low" or "High": opens its panel, closes it again, or changes the speed of the ones that run and keeps their time. */
    void tap(int level) {
        Fans.said = "";
        if (on() != Fans.OFF) {
            if (level != on()) speed(level);
            open = level;
            return;
        }
        open = open == level ? Fans.OFF : level;
    }

    private void speed(int level) {
        if (demo != Fans.OFF) {
            demo = level;
            return;
        }
        // Fans counts in whole minutes; the ones that run already are not given more than they had
        Fans.turn(level);
    }

    void minutes(int m) {
        minutes = Math.max(Fans.LEAST, Math.min(Fans.most(), m));
    }

    void start() {
        if (open == Fans.OFF || on() != Fans.OFF || ends()) return;
        last.speed = open;
        last.minutes = minutes;
        last.save(sp);
        if (Car.demoNow()) {
            demo = open;
            demoUntil = android.os.SystemClock.elapsedRealtime() + minutes * 60000L;
        } else Fans.start(open, minutes);
    }

    void stop() {
        // what is only played ends here, and nothing of it reaches the car
        if (demo != Fans.OFF || Car.demoNow()) demo = Fans.OFF;
        else Fans.end("");
    }

    void look() {
        // the older engine gets four minutes at most, and which one this is may be known only now
        if (demo == Fans.OFF && minutes > Fans.most()) minutes = Fans.most();
        if (demo != Fans.OFF && (!Car.demoNow() || left() == 0)) demo = Fans.OFF;
        // they were begun by somebody else, or the page is opened again while they run
        if (on() != Fans.OFF) open = on();
    }

    /** The page is left with nothing running: the car is back the next time. */
    void left(String why) {
        if (on() == Fans.OFF) open = Fans.OFF;
    }
}
