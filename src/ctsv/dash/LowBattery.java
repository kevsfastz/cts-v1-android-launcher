package ctsv.dash;

import java.util.Locale;

/**
 * Looks at the battery while something is switched on and the engine does not run. The limit is GM's own: the car says "battery
 * voltage low" under 11 volts. A starting fan pulls it down for a moment, so it has to be under it twice. Main thread only.
 */
final class LowBattery {
    static final double LEAST_VOLTS = CarState.LOW_VOLTS;
    private static final long ASK_MS = 15000L, SOON_MS = 2000L, UNREAD_MS = 40000L;
    /** since when it matters: with a running engine it does not */
    private long since;
    private long askedAt = -ASK_MS, lowAt;

    LowBattery(long now) {
        since = now;
    }

    /** Why not even begin, in words, or null. What is not known yet stops nothing. */
    static String not(long now) {
        double v = CarLink.volts();
        return !CarLink.engineRuns() && CarLink.voltsAt() > 0 && v > 0 && v < LEAST_VOLTS && now - CarLink.voltsAt() < UNREAD_MS ? words(v) : null;
    }

    private static String words(double v) {
        return String.format(Locale.US, "the battery is at %.1f V", v);
    }

    /** As often as wanted: why it has to end now, in words, or null. */
    String look(long now) {
        if (CarLink.engineRuns()) {
            lowAt = 0;
            since = now;
            return null;
        }
        long at = CarLink.voltsAt();
        boolean low = at >= since && CarLink.volts() < LEAST_VOLTS;
        if (!low) lowAt = 0;
        else if (lowAt == 0) lowAt = at;
        else if (at - lowAt >= SOON_MS * 3 / 4) return words(CarLink.volts());
        if (now - Math.max(at, since) >= UNREAD_MS) return "the battery can't be read";
        if (now - askedAt >= (lowAt != 0 ? SOON_MS : ASK_MS) && Sender.question(Sender.VOLTAGE)) askedAt = now;
        return null;
    }
}
