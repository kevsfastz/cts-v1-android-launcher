package ctsv.dash;

import android.content.Context;
import android.content.SharedPreferences;

/** There is none here: whoever asks for it in a test is wrong. Only the tests of the pages have one. */
final class Prefs {
    static SharedPreferences now;

    static SharedPreferences of(Context c) {
        if (now != null) return now;
        throw new IllegalStateException("no settings in the tests");
    }
}
