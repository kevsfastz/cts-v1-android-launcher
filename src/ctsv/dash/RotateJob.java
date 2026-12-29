package ctsv.dash;

import java.util.Arrays;

/**
 * After the wheels went to other places: tells the car which sensor is where now. The four numbers are read and kept first, then
 * written in their new order and read again. back(): the numbers as they were before the last change; that is a change as well, and
 * can be put back.
 *
 * The car takes them in two halves, front and rear. When the second one does not get there, or somebody ends it in between, the first
 * is written back. And when that does not work either the job says which numbers the car has now, the old four stay kept, and the next
 * rotation goes out from those and not from what is half written.
 */
final class RotateJob extends Job {
    static final String OTHER = "The car did not take it. It has the old numbers.";
    private static final int READS = 0, KEEPS = 1, WRITES = 2, LOOKS = 3, UNDOES = 4;
    /** where the wheel on each place came from, places as in TireIds.WHEEL; null = back to what was kept */
    private final int[] from;
    /** what the car has as it was read last; what it had before this, or before the change that broke off; what it is to have */
    private final String[] is = new String[4];
    private String[] was, want;
    /** the four that "Put back" was about when he tapped it */
    private String[] shown;
    private int phase = READS, read, reads, undone;
    /** the half that was written, front and rear: something of it may be in the car */
    private boolean front, rear;
    private String why = "";

    /** from[0] = 2: the wheel on the left front now was on the left rear. */
    RotateJob(int[] from) {
        super("I rotated my tires");
        this.from = from.clone();
    }

    private RotateJob() {
        super("Tire sensors, put back");
        from = null;
    }

    static RotateJob back() {
        return new RotateJob();
    }

    @Override
    void first() {
        int[] all = from == null ? new int[]{0, 1, 2, 3} : from.clone();
        Arrays.sort(all);
        if (!Arrays.equals(all, new int[]{0, 1, 2, 3})) {
            over("Every wheel has to come from one place, and every place has to be used once.");
            return;
        }
        shown = TireIds.old();
        if (from == null && shown == null) {
            over("No old numbers are kept.");
            return;
        }
        steps = 3;
        works("Reading the four sensor numbers.", "They are kept, then written in their new order.", 0);
        read(new Runnable() {
            @Override
            public void run() {
                keep();
            }
        });
    }

    private void read(final Runnable then) {
        read = 0;
        final int mine = ++reads;
        Asks.Heard to = new Asks.Heard() {
            private boolean old() {
                return Job.now() != RotateJob.this || state != WORKS || mine != reads;
            }

            @Override
            public void answer(String ask, int[] d, long at) {
                if (old()) return;
                String[] id = TireIds.said(d);
                int k = ask.equals(TireIds.FRONT) ? 0 : 2;
                if (id == null) {
                    unread("The answer of the tire computer is too short.");
                    return;
                }
                is[k] = id[0];
                is[k + 1] = id[1];
                read |= 1 << k / 2;
                if (read == 3) then.run();
            }

            @Override
            public void no(String ask, String no) {
                if (!old()) unread(no);
            }
        };
        Asks.jobOnce(TireIds.FRONT, to);
        Asks.jobOnce(TireIds.REAR, to);
    }

    private void unread(String no) {
        if (phase == READS) over("The sensor numbers can't be read. " + no);
        else if (phase == LOOKS) {
            // it has said yes to both
            finished("The car took all four numbers. They could not be read again. " + no);
        } else over(why + leaves() + " They could not be read again. " + no);
    }

    private void keep() {
        // what is half written is neither the old nor the new
        front = rear = TireIds.half(is);
        String[] old = front ? TireIds.old() : TireIds.settle(is);
        // the ones he has seen are those the car has: never others than these instead
        if (from == null && Arrays.equals(shown, is)) {
            done("The car has these numbers already.");
            return;
        }
        was = front ? old : is.clone();
        if (from == null) want = old;
        else {
            want = new String[4];
            for (int i = 0; i < 4; i++) want[i] = was[from[i]];
        }
        if (want == null) {
            over("No old numbers are kept.");
            return;
        }
        if (Arrays.equals(want, is)) {
            done("The car has these numbers already.");
            return;
        }
        phase = KEEPS;
        keep(TireIds.CHANGE, TireIds.change(was, want, front), new Runnable() {
            @Override
            public void run() {
                phase = WRITES;
                write(true);
            }
        });
    }

    private void write(final boolean first) {
        step = 2;
        works(first ? "Writing the front ones." : "Writing the rear ones.", "Then all four are read again.", 0);
        if (first) front = true;
        else rear = true;
        say(TireIds.frame(want, first), first ? 0x9C : 0x9D, new Answer() {
            @Override
            void yes(int[] d) {
                if (first) write(false);
                else check();
            }

            @Override
            void no(String no) {
                undo((first ? "The front ones were not taken. " : "The rear ones were not taken. ") + no);
            }
        });
    }

    private void check() {
        phase = LOOKS;
        step = 3;
        works("Reading them again.", "", 0);
        read(new Runnable() {
            @Override
            public void run() {
                if (Arrays.equals(is, want)) finished("The car knows where each sensor is now.");
                else if (Arrays.equals(is, was)) {
                    TireIds.over();
                    over(OTHER);
                } else undo("The car did not take all of them.");
            }
        });
    }

    private void finished(String how) {
        // what was half written before is no place to go back to
        if (Arrays.equals(was, want)) TireIds.over();
        else TireIds.finished(was);
        done(how);
    }

    // ---------- the way back ----------

    /** What the car had is written again, only the half that was touched, and looked at. */
    private void undo(String why) {
        this.why = why;
        drop();
        reads++;
        phase = UNDOES;
        undone = 0;
        undo();
    }

    private void undo() {
        undone++;
        works("Putting the old numbers back.", "", 0);
        if (front) put(true);
        else put(false);
    }

    private void put(final boolean first) {
        final Answer then = new Answer() {
            @Override
            void yes(int[] d) {
                if (first && rear) put(false);
                else look();
            }

            @Override
            void no(String no) {
                if (first && rear) put(false);
                else look();
            }
        };
        say(TireIds.frame(was, first), first ? 0x9C : 0x9D, then);
    }

    private void look() {
        read(new Runnable() {
            @Override
            public void run() {
                if (Arrays.equals(is, was)) {
                    front = rear = false;
                    TireIds.over();
                    over(why + " The car has the old numbers again.");
                } else if (Arrays.equals(is, want)) {
                    // the first word came late, or got there without an answer
                    finished(why + " But the car has all four new numbers now.");
                } else if (undone < 2) undo();
                else over(why + " The old ones could not be put back either. The car has now: " + TireIds.told(is) + ". The old four are kept, \"Put back\" writes them.");
            }
        });
    }

    /** Somebody ends it while the car may have half of it: the way back comes first, and then it is over. */
    @Override
    boolean before(String stopped) {
        if (phase == UNDOES) return Sender.sendNot() == null;
        if (!front || Sender.sendNot() != null) return false;
        undo(stopped);
        return true;
    }

    @Override
    String leaves() {
        if (!front) return "";
        return " The car may have some of the new numbers and some of the old ones. The old four are kept, \"Put back\" writes them.";
    }

    @Override
    void ended() {
        // kept, and then nothing of it was written
        if (phase == KEEPS && !front) TireIds.over();
    }
}
