package ctsv.dash;

/**
 * What the readers' own threads have heard in the last moment: that the car moves, and how fast the engine turns. CarState knows it
 * too, but that one is the main thread's, and while the radio's screen hangs something can still go out. So the last look before that
 * is here, next to what the main thread knows. Any thread.
 */
final class Ear {
    private Ear() {
    }

    /** on the road the car says its speed ten times a second, and with a running engine its rpm three times */
    private static final long FRESH_MS = 1500L;
    /** half a mile an hour, as the car says it: below that it stands, see CarState */
    private static final int ROLLS = 103;
    private static volatile long rollsAt = -100000L, rpmAt = -100000L;
    private static volatile int rpm;

    /** Every message of the body network, before anybody else has it. */
    static void heard(int[] f, long now) {
        if (f.length < 6 || !Signals.report(f)) return;
        int key = Signals.key(f[1], f[2], f[3]), w = Signals.word(f, 4);
        if (key == Signals.SPEED) rollsAt = w >= ROLLS ? now : -100000L;
        else if (key == Signals.RPM) rpm(w / 4, now);
    }

    /** From the engine's own network. */
    static void rpm(int now, long at) {
        rpm = now;
        rpmAt = at;
    }

    static boolean rolls(long now) {
        return now - rollsAt < FRESH_MS;
    }

    /** 0 when nobody has said anything about it in the last moment: a running engine is heard. */
    static int rpm(long now) {
        return now - rpmAt < FRESH_MS ? rpm : 0;
    }
}
