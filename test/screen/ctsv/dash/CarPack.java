package ctsv.dash;

/** What is on the radio of the car pictures, as the test wants it. */
final class CarPack {
    static final int THERE = 0, NOT_YET = 1, LOADING = 2, FAILED = 3;
    static int percent;
    static int[] state = new int[8];
    static Runnable onChange;
    static int got = -1;

    static int state(int color) {
        return state[color];
    }

    static boolean busy() {
        for (int s : state) if (s == LOADING) return true;
        return false;
    }

    static int megabytes(int color) {
        return 4;
    }

    static void get(android.content.Context c, int color, Runnable then) {
        got = color;
    }
}
