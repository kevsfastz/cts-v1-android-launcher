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

    private static boolean yes(SharedPreferences sp, String name) {
        return Boolean.TRUE.equals(sp.getAll().get(name));
    }

    /** Right at the start, before anything else: the launcher is not the home screen yet, the radio asks for a language at every start, or it was begun and not finished. */
    static boolean now(SharedPreferences sp, boolean home, boolean language) {
        return !yes(sp, DONE) && (yes(sp, STARTED) || !home || language);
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
