package ctsv.dash;

import android.os.SystemClock;

import java.util.Locale;

/**
 * Rings the car's chime when the oil pressure stays under GM's minimum for the engine speed. The cluster warns by itself
 * only much lower. Not in the first five seconds of running, not for a dip under a second, not more than once a minute.
 */
final class OilWatch {
    private OilWatch() {
    }

    private static final long SETTLE_MS = 5000L, LOW_MS = 1000L, AGAIN_MS = 60000L;
    private static long runningSince, lowSince, rangAt;

    /** GM's minimum in psi: 6 at 1000 rpm, 18 at 2000, 24 at 4000. */
    static float least(float rpm) {
        if (rpm <= 1000f) return 6f;
        if (rpm <= 2000f) return 6f + 12f * (rpm - 1000f) / 1000f;
        if (rpm <= 4000f) return 18f + 6f * (rpm - 2000f) / 2000f;
        return 24f;
    }

    /** The minimum as a mark on the gauge: NaN while the engine does not run, there is none then. */
    static float shown(float rpm) {
        return rpm >= 400f ? least(rpm) : Float.NaN;
    }

    static void look(double psi, double rpm) {
        long now = SystemClock.elapsedRealtime();
        if (Double.isNaN(psi) || Double.isNaN(rpm) || rpm < 400) {
            runningSince = lowSince = 0;
            return;
        }
        if (runningSince == 0) runningSince = now;
        if (now - runningSince < SETTLE_MS || psi >= least((float) rpm)) {
            lowSince = 0;
            return;
        }
        if (lowSince == 0) lowSince = now;
        if (now - lowSince < LOW_MS || (rangAt != 0 && now - rangAt < AGAIN_MS)) return;
        if (!Sender.chime()) return;
        rangAt = now;
        Journal.warn(String.format(Locale.US, "oil: %.0f psi at %.0f rpm, the minimum is %.0f", psi, rpm, least((float) rpm)));
    }

    /** The car went to sleep or the box is gone: what was measured before does not count any more. */
    static void reset() {
        runningSince = lowSince = 0;
    }
}
