package ctsv.dash;

/**
 * Teaches the car its key fobs, one to four. The car forgets all others with that, so every fob has to be there. Its keyless entry
 * computer says "lock" and "unlock" once when it is ready, and again for every fob it has taken: the only proof there is, on the
 * Tech 2 too. There the learning ends by itself; ours also says that it is over.
 */
final class FobJob extends Job {
    static final int MOST = 4;
    private static final long PAIR_MS = 30000L, GOOD_MS = 4000L, ALL_MS = 420000L, HANGS_MS = 5000L, HERE_MS = 2500L;
    static final int COUNT = 0, TEXT = 1, READY = 2, FOB = 3, GOOD = 4, NEXT = 5, AGAIN = 6;
    private int phase = COUNT, count, fob = 1;
    private boolean lock, unlock;
    private Held.Op op;

    FobJob() {
        super("Program key fobs");
    }

    @Override
    void first() {
        waits("How many key fobs shall the car know? It forgets all others.", "", "1", "2", "3", "4", STOP);
    }

    @Override
    void chosen(int i) {
        if (phase == COUNT) {
            count = i + 1;
            steps = count;
            phase = TEXT;
            waits("Have " + (count == 1 ? "the fob" : "all " + count + " fobs") + " at hand. Key on, engine off. When this says so, hold LOCK and UNLOCK on the fob together. It takes 15 to 30 seconds each.",
                    "The car goes into learning.", GO, STOP);
        } else if (phase == TEXT) {
            // it ends when the car drives off: nobody holds a fob in the air then
            op = Sender.holdLong(JobList.FOBS, JobList.FOBS_OFF, JobList.FOBS_HERE, HERE_MS, ALL_MS, true, HANGS_MS, "the launcher hangs");
            if (op == null) {
                over(Sender.rolls() ? Trial.MOVES : Sender.heldNot());
                return;
            }
            phase = READY;
            lock = unlock = false;
            works("The car goes into learning.", "Then the first fob.", PAIR_MS);
        } else if (phase == NEXT) {
            fob++;
            step = fob;
            press();
        } else if (phase == AGAIN) press();
    }

    @Override
    int at() {
        return phase;
    }

    private void press() {
        phase = FOB;
        lock = unlock = false;
        works("Fob " + fob + " of " + count + ": hold LOCK and UNLOCK together. Now!", fob < count ? "Then fob " + (fob + 1) + "." : "Then it is done.", PAIR_MS);
    }

    @Override
    void heard(String b) {
        // from the first message on: what a fob in somebody's pocket says before that is none
        if ((phase != READY && phase != FOB) || op == null || !Sender.heldSent(op) || b.length() != 14 || b.charAt(1) != '8' || !b.startsWith(" C7 86 A0 ", 2)) return;
        lock |= b.charAt(13) == '2';
        unlock |= b.charAt(13) == '5';
    }

    @Override
    void tick(long now) {
        if (op != null) {
            if (!Sender.on(op)) {
                stop(op.why().isEmpty() ? "it took too long" : op.why());
                return;
            }
            Sender.heldAlive(op);
        }
        if (phase == READY) {
            if (lock && unlock) press();
            else if (timeIsUp()) {
                ended();
                over("The keyless entry computer did not say that it is ready. Is the key on? Try every fob: it is not known whether something was changed.");
            }
        } else if (phase == FOB) {
            if (lock && unlock) {
                phase = GOOD;
                works("Fob " + fob + " is known now.", "", GOOD_MS);
            } else if (timeIsUp()) {
                phase = AGAIN;
                waits("Nothing was heard from fob " + fob + ". It may be learned all the same.", "", "Try again", STOP);
            }
        } else if (phase == GOOD && timeIsUp()) {
            if (fob == count) {
                ended();
                done(count == 1 ? "The car knows this fob now, and no other. Try it." : "The car knows these " + count + " fobs now, and no others. Try each one.");
            } else {
                phase = NEXT;
                waits("Take fob " + (fob + 1) + ".", "Then hold LOCK and UNLOCK on it.", GO, STOP);
            }
        }
    }

    @Override
    void ended() {
        keeps(op);
        Sender.letGo(op, "");
        op = null;
    }
}
