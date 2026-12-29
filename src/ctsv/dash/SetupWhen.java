package ctsv.dash;

import android.content.SharedPreferences;

/**
 * When the first-start screen comes by itself, and when "What's new" does. The names of the two settings are the same since the first
 * version: whoever went through it or said "Not now" has DONE, whichever version that was. No Android in here but the settings' own
 * interface.
 */
final class SetupWhen {
    private SetupWhen() {
    }

    static final String DONE = "setupDone";
    /** Set up was tapped: when the key goes off in the middle, the screen comes back until all of it is done */
    static final String STARTED = "setupStarted";
    /** all rights were there once: what is missing since then he has taken away himself, and that stays so */
    static final String GIVEN = "rightsGiven";
    /** Set up has run, some of its lines are orange or the radio has to be restarted, and he has not closed it yet: what it knew then */
    static final String OPEN = "_setupOpen";

    private static boolean yes(SharedPreferences sp, String name) {
        return Boolean.TRUE.equals(sp.getAll().get(name));
    }

    /**
     * Whoever has opened the launcher from Android's list and picks CTS-V as home app, or presses Home, gets a new launcher from Android 9 and
     * newer, and the one that was open is thrown away, with Setup in it. So what cannot be looked up again is written down.
     */
    static final class Open {
        /** which time zone was picked, what became of the wheel buttons, and in words; why the radio's helper did nothing, "" when it did its part */
        final int zone, wheel;
        final String said, noHelp;
        /** the start of the radio, by its number, that has to be the last one before the wheel buttons work, "" = none has to */
        final String restart;
        /** one of the lines is orange */
        final boolean todo;

        Open(int zone, int wheel, String restart, boolean todo, String said, String noHelp) {
            this.zone = zone;
            this.wheel = wheel;
            // a radio that does not number its starts can't say later that there was another one: better no word than one that never goes away
            this.restart = restart.matches("\\d{1,9}") ? restart : "";
            this.todo = todo;
            this.said = said;
            this.noHelp = noHelp;
        }

        /** boot: the number of this start of the radio. Any other one than then, and it has been restarted, however he did that. */
        boolean restarts(String boot) {
            return !restart.isEmpty() && restart.equals(boot);
        }

        String line() {
            return zone + "\n" + wheel + "\n" + restart + "\n" + todo + "\n" + said.replace('\n', ' ') + "\n" + noHelp.replace('\n', ' ');
        }

        /** null: nothing is open, or nobody can read that. */
        static Open of(SharedPreferences sp) {
            Object v = sp.getAll().get(OPEN);
            String[] w = v instanceof String ? ((String) v).split("\n", -1) : new String[0];
            if (w.length != 6 || !w[0].matches("\\d") || !w[1].matches("\\d") || !w[2].matches("\\d{0,9}")) return null;
            return new Open(Integer.parseInt(w[0]), Integer.parseInt(w[1]), w[2], w[3].equals("true"), w[4], w[5]);
        }
    }

    /**
     * Right at the start, before anything else: the launcher is not the home screen yet, the radio asks for a language at every start, it was
     * begun and not finished, or it is through and not closed, with something left for him to do.
     */
    static boolean now(SharedPreferences sp, boolean home, boolean language, String boot) {
        Open o = Open.of(sp);
        return o != null && (o.todo || o.restarts(boot)) || !yes(sp, DONE) && (yes(sp, STARTED) || !home || language);
    }

    /**
     * A little later, on the home screen: Android itself has asked for the home app, so that part is done, and nobody has said that the
     * launcher has none of its rights. missing: one of them is not there.
     */
    static boolean later(SharedPreferences sp, boolean missing) {
        return missing && !yes(sp, DONE) && !yes(sp, GIVEN);
    }

    /** Is "What's new" still to be shown? updated: another version was here before. Who has just put the launcher on has nothing to compare it with. */
    static boolean news(SharedPreferences sp, String seen, String of, boolean updated) {
        return !of.equals(sp.getAll().get(seen)) && (yes(sp, DONE) || updated);
    }
}
