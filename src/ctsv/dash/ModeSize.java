package ctsv.dash;

/**
 * How large the clips of ModeScreen are on a screen of another shape. They are made for 1024 x 600 and keep their shape: the screen is
 * filled, and what is too much is cut off the same on both sides, but never the words or the car. No Android in here.
 */
final class ModeSize {
    private ModeSize() {
    }

    static final float W = 1024f, H = 600f;
    /** what has to be seen, counted from the middle both ways: the words begin at 54 and 137, the car ends at 985, its shadow at 480 */
    private static final float SIDE = 480f, UP = 180f;

    /** 1 = a point of the clip is a point of the screen */
    static float of(float w, float h) {
        return Math.min(Math.max(w / W, h / H), Math.min(w / (2f * SIDE), h / (2f * UP)));
    }

    /** Nothing of the screen is left for black. */
    static boolean fills(float w, float h) {
        float s = of(w, h);
        return s * W > w - 0.5f && s * H > h - 0.5f;
    }
}
