package ctsv.dash;

import java.util.Locale;

/**
 * Looks at the steering wheel's position sensor: its two voltages while the wheel goes from one end to the other. It only reads. The
 * Tech 2 has no calibration for it in a 2006, only this test; how it judges the two voltages is not known to the last step, so the
 * numbers are shown and no "passed" is said.
 */
final class SteerJob extends Job {
    private static final String NOTHING = "Nothing came from the sensor yet.";
    /** how often it has said something since the wheel goes to the right */
    private int phase, seen;
    private double a = Double.NaN, b, angle, lowA = 9, highA, lowB = 9, highB, left, right;
    private boolean centered;

    SteerJob() {
        super("Steering sensor check");
        steps = 2;
    }

    @Override
    int at() {
        return phase;
    }

    private Asks.Sub sub;

    @Override
    void first() {
        sub = Asks.job(new String[]{"28 2A0142"}, 200, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] d, long at) {
                if (d.length < 5) return;
                a = d[0] * 0.0196;
                b = d[1] * 0.0196;
                angle = (short) (d[2] << 8 | d[3]) * 0.25;
                centered = (d[4] & 0x80) != 0;
                if (phase == 1) {
                    seen++;
                    lowA = Math.min(lowA, a);
                    highA = Math.max(highA, a);
                    lowB = Math.min(lowB, b);
                    highB = Math.max(highB, b);
                }
                next = String.format(Locale.US, "%.2f V and %.2f V, %.0f degrees%s", a, b, angle, centered ? ", centered" : "");
                tell();
            }

            @Override
            public void no(String ask, String why) {
                ended();
                over("The brake computer does not say what the sensor does. " + why);
            }
        });
        waits("Set the parking brake and start the engine. Turn the steering wheel all the way to the left.", "", GO, STOP);
    }

    @Override
    void chosen(int i) {
        if (phase == 0) {
            if (Double.isNaN(a)) {
                waitsStill(NOTHING, "Turn the steering wheel all the way to the left.", "", GO, STOP);
                return;
            }
            phase = 1;
            step = 2;
            left = angle;
            waits("Now slowly all the way to the right.", "", "Done", STOP);
            return;
        }
        if (seen == 0) {
            waitsStill(NOTHING, "Slowly all the way to the right.", "", "Done", STOP);
            return;
        }
        right = angle;
        ended();
        done(String.format(Locale.US, "One voltage went from %.2f to %.2f V, the other from %.2f to %.2f V, the angle from %.0f to %.0f degrees.",
                lowA, highA, lowB, highB, left, right));
    }

    @Override
    void ended() {
        if (sub != null) sub.stop();
        sub = null;
    }
}
