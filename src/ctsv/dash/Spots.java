package ctsv.dash;

import java.util.ArrayList;
import java.util.List;

/**
 * What a page has to tap, for the test that measures it: how large each is drawn, and what takes the finger. See ButtonTests
 * and Measure in test/screen. No Android in here.
 */
final class Spots {
    /** Whoever draws his own buttons says where they are. In 1024 x 600 of his view, only what can be tapped now. */
    interface Has {
        void spots(Spots to);
    }

    /** a finger in a car needs that much, high and wide: 15 mm on a radio of ten inches */
    static final float FINGER = 72f;
    /** a row of a list that is only read and tapped while parked: 13 mm, so more of them can be seen */
    static final float LIST = 58f;
    /** the bottom bar takes the finger from here on */
    static final float BAR = 517f;

    /**
     * What takes the finger around a button that is drawn there: left, top, wide, high. As much on both sides as it lacks, but it stays on
     * the page, and out of the bottom bar when the button is above it.
     */
    static float[] finger(float x, float y, float w, float h) {
        float fw = Math.max(w, FINGER), fh = Math.max(h, FINGER), end = y + h <= BAR ? BAR : 600f;
        float fx = Math.max(0f, Math.min(1024f - fw, x - (fw - w) / 2f)), fy = Math.max(0f, Math.min(end - fh, y - (fh - h) / 2f));
        return new float[]{Math.min(fx, x), Math.min(fy, y), fw, fh};
    }

    static final class Spot {
        final String what;
        /** drawn: left, top, wide, high; and the same for the finger */
        final float x, y, w, h, fx, fy, fw, fh;

        Spot(String what, float x, float y, float w, float h, float fx, float fy, float fw, float fh) {
            this.what = what;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.fx = fx;
            this.fy = fy;
            this.fw = fw;
            this.fh = fh;
        }
    }

    final List<Spot> all = new ArrayList<Spot>();
    /** where the view stands on the page */
    float left, top;

    void add(String what, float x, float y, float w, float h, float fx, float fy, float fw, float fh) {
        all.add(new Spot(what, left + x, top + y, w, h, left + fx, top + fy, fw, fh));
    }

    /** One that is drawn as large as it takes the finger. */
    void add(String what, float x, float y, float w, float h) {
        add(what, x, y, w, h, x, y, w, h);
    }
}
