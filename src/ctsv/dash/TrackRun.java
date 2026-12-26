package ctsv.dash;

/**
 * What a run on the Track page was like: the highest and lowest readings from the moment the page was opened or "New run" was tapped.
 * When the car has stood for ten seconds after it moved, the page shows them. No times and no laps. No Android in here.
 */
final class TrackRun {
    static final int RPM = 0, OIL = 1, KNOCK = 2, OIL_TEMP = 3, COOLANT = 4, TRANS = 5;
    private static final long STOOD_MS = 10000, SETTLE_MS = 5000;

    /** the highest of each, of the oil pressure the lowest */
    final double[] most = new double[6];
    /** it was beyond its red limit during the run */
    final boolean[] red = new boolean[6];
    private long from = -1, standsSince = -1, runsSince = -1;
    private boolean moved;
    long ended = -1;

    TrackRun() {
        again();
    }

    /** Everything from the beginning. */
    void again() {
        java.util.Arrays.fill(most, Double.NaN);
        java.util.Arrays.fill(red, false);
        from = standsSince = ended = -1;
        moved = false;
    }

    /** x: the readings in the order above, level: 2 = beyond its red limit. mph: not a number = nobody knows. */
    void heard(double[] x, int[] level, double mph, long now) {
        if (from < 0) from = now;
        boolean runs = x[RPM] >= 400;
        if (!runs) runsSince = -1;
        else if (runsSince < 0) runsSince = now;
        for (int i = 0; i < 6; i++) {
            // the pressure of an engine that stands or has only just started says nothing about the run
            if (Double.isNaN(x[i]) || i == OIL && (runsSince < 0 || now - runsSince < SETTLE_MS)) continue;
            red[i] |= level[i] == 2;
            if (Double.isNaN(most[i]) || (i == OIL ? x[i] < most[i] : x[i] > most[i])) most[i] = x[i];
        }
        if (mph >= 3) {
            moved = true;
            standsSince = ended = -1;
        } else if (!(mph < 1)) {
            // it creeps, or nobody knows: the ten seconds begin again
            if (ended < 0) standsSince = -1;
        } else if (standsSince < 0) standsSince = now;
        if (moved && ended < 0 && standsSince >= 0 && now - standsSince >= STOOD_MS) ended = now;
    }

    /** An engine speed between two of these. */
    void rpm(double x, int level) {
        if (Double.isNaN(x) || !(x > most[RPM])) return;
        most[RPM] = x;
        red[RPM] |= level == 2;
    }

    /** The car has moved and stands again. */
    boolean over() {
        return ended >= 0;
    }

    /** "Your last run, 18 minutes" */
    String title() {
        long min = Math.max(1, Math.round(((ended < 0 ? from : ended - STOOD_MS) - from) / 60000.0));
        return "Your last run, " + min + (min == 1 ? " minute" : " minutes");
    }
}
