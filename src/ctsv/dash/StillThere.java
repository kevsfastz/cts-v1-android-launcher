package ctsv.dash;

/**
 * Does the screen's thread still answer? Somebody else asks it a question every two seconds and calls look(). Five seconds without an
 * answer is a page that hangs. The time is the one that stands still while the radio sleeps. No Android in here.
 */
final class StillThere {
    static final int NOTHING = 0, ASK = 1, HANGS = 2, ANSWERS_AGAIN = 3;
    static final long EVERY_MS = 2000L, SOON_MS = 1000L, HANG_MS = 5000L;

    private long asked = -1, looked = -1, was;
    private boolean hangs;
    private volatile boolean answered = true;

    /** From the screen's thread. */
    void answer() {
        answered = true;
    }

    /** What is to be done now. */
    int look(long now) {
        // the whole launcher stood still, not only the screen
        boolean slept = looked >= 0 && now - looked > EVERY_MS + 3000L;
        looked = now;
        if (answered) {
            was = asked < 0 ? 0 : now - asked;
            boolean back = hangs;
            hangs = false;
            answered = false;
            asked = now;
            return back ? ANSWERS_AGAIN : ASK;
        }
        if (slept && !hangs) asked = now;
        if (hangs || now - asked < HANG_MS) return NOTHING;
        hangs = true;
        return HANGS;
    }

    /** After ANSWERS_AGAIN: how long it was, about. The next question has to be asked then too. */
    long was() {
        return was;
    }

    boolean hangs() {
        return hangs;
    }

    /** How long to wait before the next look. */
    long pause() {
        return hangs || asked >= 0 && looked - asked >= EVERY_MS ? SOON_MS : EVERY_MS;
    }
}
