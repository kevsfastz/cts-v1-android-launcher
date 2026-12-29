package ctsv.dash;

/**
 * When an adapter that hears nothing is opened again. A box says itself that the car's network sleeps, a cable can't: its silence is taken for
 * that after three seconds. On 12/28/2026, 16:32 to 16:34, the cable was opened four times, answered as always and handed on nothing, with
 * the key on: for 17, 5, 51 and 28 seconds, and nobody opened it again, because the car was taken to be asleep. With the key on it is never
 * silent for more than two seconds. The reader's thread only, no Android in here.
 */
final class Deaf {
    /** an adapter that says nothing at all is opened again; so is one that lost the car */
    static final long SILENT_MS = 5000L;
    private static final long DEAF_MS = 10000L, DEAF_COLD_MS = 30000L, MOST_MS = 60000L;
    /** the cable, with the key on: the first time after so long, and then after twice as long each time */
    static final long CABLE_MS = 4000L;
    /** the radio may be awake while the car sleeps: after so many times in a row only a new key, or the car itself, begins that anew */
    static final int CABLE_TRIES = 6;
    static final String SILENT = "it said nothing in ";

    private long patience = DEAF_COLD_MS, limit, openedAt, heardAt, cable = CABLE_MS;
    private int tries;
    private boolean anything;

    void opened(long now) {
        openedAt = heardAt = now;
        limit = patience;
        anything = false;
    }

    /** The radio itself was asleep: the car may be awake by now, so it does not wait for long. */
    void slept() {
        patience = DEAF_MS;
    }

    /** The key was off, or is turned: from the beginning. */
    void newKey() {
        cable = CABLE_MS;
        tries = 0;
    }

    /**
     * Why it has to be opened again, or null. any: something came in from the adapter just now, whatever it was. quiet: the car's network is
     * taken to be asleep. talking: the car was heard in the last three seconds. alone: it is the cable, and there is no box.
     */
    String over(long now, boolean any, boolean quiet, boolean talking, boolean alone) {
        anything |= any;
        if (talking) {
            heardAt = now;
            limit = DEAF_MS;
            patience = DEAF_COLD_MS;
            newKey();
            return null;
        }
        if (!anything && !quiet && now - openedAt >= SILENT_MS) return SILENT + SILENT_MS / 1000 + " s";
        if (alone && quiet && tries < CABLE_TRIES && now - heardAt >= cable) {
            long s = cable / 1000;
            tries++;
            cable = Math.min(cable * 2, MOST_MS);
            return "nothing from the car in " + s + " s with the key on, so the cable is opened again (" + tries + ")";
        }
        if (anything && !quiet && now - heardAt >= limit) {
            patience = Math.min(limit * 2, MOST_MS);
            return "nothing from the car in " + limit / 1000 + " s, and no word that the bus sleeps";
        }
        return null;
    }
}
