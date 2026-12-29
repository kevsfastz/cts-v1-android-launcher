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

    /**
     * What the car has said last. With the key off the engine computer says nothing any more, not even that the engine stands: 800 rpm of
     * before the key and the first 0 psi after it were taken for a fault (12/28/2026, 16:12:24).
     */
    static void look(CarState car) {
        boolean was = lowSince != 0;
        look(car.oilShown() / 6.89476, car.rpmShown());
        // an engine that stalls says 0 rpm once, and when that was missed it seems to run without oil pressure. The answer is there before it rings
        if (!was && lowSince != 0 && car.rpmAge(SystemClock.elapsedRealtime()) >= OLD_MS) Sender.question(Sender.RPM);
    }

    private static final long OLD_MS = 700L;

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

    /** It has been under the minimum for as long as the chime waits: that is no dip, and no pressure that only follows the engine speed a moment later. */
    static boolean low(long now) {
        return lowSince != 0 && now - lowSince >= LOW_MS;
    }

    /** The car went to sleep or the box is gone: what was measured before does not count any more. */
    static void reset() {
        runningSince = lowSince = 0;
    }
}
