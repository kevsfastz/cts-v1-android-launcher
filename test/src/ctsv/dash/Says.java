package ctsv.dash;

import java.util.ArrayList;
import java.util.HashMap;

/** Answers questions without a car, for whoever asks only once: the test says what is answered. */
final class Says {
    private Says() {
    }

    static final ArrayList<String> asked = new ArrayList<String>();
    /** no word = no answer */
    static final HashMap<String, int[]> says = new HashMap<String, int[]>();

    static final Fluids.Asker ASKER = (ask, h) -> {
        asked.add(ask);
        // it takes a moment, as in the car
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            int[] d = says.get(ask);
            if (d == null) h.no(ask, "no answer");
            else h.answer(ask, d, android.os.SystemClock.now);
        }, 60);
    };
}
