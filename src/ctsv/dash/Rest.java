package ctsv.dash;

/**
 * Two motors in the car get hot when they run again and again: the pump of the brake computer and the starter. After each run they
 * rest. The Tech 2's program has no such times (looked for on 12/25/2026; it only runs the pump in the rounds of the brake bleed, with
 * the pauses that BleedJob has as well). So these are ours: the pump 5 s on and 10 s off, the starter 2 s on and 10 s off. The engine
 * speed control is the engine computer's own rule: 30 s, then not for 60. Main thread only.
 */
final class Rest {
    static final long MS = 10000L;
    static final Rest PUMP = new Rest("The brake pump has to rest", MS), STARTER = new Rest("The starter has to rest", MS),
            SPEED = new Rest("The engine computer does not do this again right away", 61000L);
    private final String who;
    private final long ms;
    private long lastOn = -100000L;

    private Rest(String who, long ms) {
        this.who = who;
        this.ms = ms;
    }

    /** The launcher has just begun. It may have been killed while one of the two ran: both rest once. */
    static void begun(long now) {
        PUMP.on(now);
        STARTER.on(now);
    }

    /** As often as wanted while it runs: from the last time on it rests. */
    void on(long now) {
        lastOn = now;
    }

    /** What is left of its rest, in ms. */
    long left(long now) {
        return Math.max(0, lastOn + ms - now);
    }

    /** Why it can't run again yet, a whole sentence, or null. */
    String not(long now) {
        long s = (left(now) + 999) / 1000;
        return s == 0 ? null : who + ". Again in " + s + (s == 1 ? " second." : " seconds.");
    }
}
