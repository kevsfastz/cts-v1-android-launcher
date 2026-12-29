package ctsv.dash;

import java.util.List;

/**
 * The engine computer's oil life: read, set to 100 % after an oil change, and read again. Both engines, each over its own wire. back():
 * the number as it was before the last reset. A byte of 255 is 100 %.
 */
final class OilJob extends Job {
    private static final String OLD = "oilLife";
    private static final int NEW = 0xFF;
    final boolean back;
    private boolean can;
    private int has, want = NEW;

    OilJob() {
        this(false);
    }

    private OilJob(boolean back) {
        super(back ? "Oil life, put back" : "Oil life");
        this.back = back;
    }

    static OilJob back() {
        return new OilJob(true);
    }

    static int percent(int b) {
        return Math.round(b * 100f / 255);
    }

    private static int old() {
        String s = shelf == null ? null : shelf.get(OLD);
        return s != null && s.matches("[0-9A-F]{2}") ? Integer.parseInt(s, 16) : -1;
    }

    /** What the car had when it began, in percent. */
    int has() {
        return percent(has);
    }

    /** A number of before the last reset is there, for back(). */
    static boolean kept() {
        return old() >= 0;
    }

    /** 100 %, or what it was before: nothing else. */
    static boolean mayWrite(String f, boolean onCan) {
        String head = onCan ? "7E0 3B 6D " : "6C 10 F1 3B 6D ";
        if (f.length() != head.length() + 2 || !f.startsWith(head)) return false;
        String v = f.substring(head.length());
        return v.equals(Signals.hex(NEW)) || (old() >= 0 && v.equals(Signals.hex(old())));
    }

    @Override
    void first() {
        steps = 3;
        if (back && old() < 0) {
            over("Nothing is kept, so there is nothing to put back.");
            return;
        }
        Engine.want(android.os.SystemClock.elapsedRealtime() + 3000L);
        works("Reading the oil life.", "", 3000);
    }

    @Override
    void tick(long now) {
        if (step != 1 || state != WORKS || left() < 0) return;
        if (Engine.asking() && !timeIsUp()) return;
        String no = Engine.not();
        if (no != null) {
            over(no);
            return;
        }
        can = Engine.way() == Engine.CAN;
        works("Reading the oil life.", "", 0);
        read(false);
    }

    private void read(final boolean again) {
        Asks.jobOnce(can ? AskList.OIL : AskList.OIL_LS6, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] d, long at) {
                if (Job.now() != OilJob.this || state != WORKS) return;
                if (d.length < 1) {
                    over("The answer of the engine computer is too short.");
                    return;
                }
                if (again) {
                    // the car's own message to the cluster is asked for again as well
                    Sender.question(Sender.OIL_LIFE);
                    if (Math.abs(d[0] - want) <= 2) done("The oil life is " + percent(d[0]) + "% now.");
                    else over("Not saved: the engine computer still says " + percent(d[0]) + "%.");
                    return;
                }
                has = d[0];
                if (back) want = old();
                step = 2;
                waits("The oil life is " + percent(has) + "%. " + (back ? "It was " + percent(want) + "% before the last reset." : "Reset it only after an oil change."), "",
                        back ? "Set it back to " + percent(want) + "%" : "Set it to 100%", STOP);
            }

            @Override
            public void no(String ask, String why) {
                if (Job.now() == OilJob.this && state == WORKS) over((again ? "It was written, but could not be read again. " : "The oil life can't be read. ") + why);
            }
        });
    }

    @Override
    void chosen(int i) {
        // 100 % is no number to go back to: a second reset does not write over the one of before the first
        if (back || has == NEW) write();
        else keep(OLD, Signals.hex(has), new Runnable() {
            @Override
            public void run() {
                write();
            }
        });
    }

    private void write() {
        // from here on it may be in the car, whatever ends the job
        step = 3;
        works("Writing it.", "Then it is read again.", 0);
        if (can) {
            boolean out = order("7E0 3B 6D " + Signals.hex(want), new Sender.Reply() {
                @Override
                public void said(List<int[]> answers, String trouble) {
                    if (Job.now() != OilJob.this || state != WORKS) return;
                    if (Sender.MOVING.equals(trouble)) {
                        over("Not changed. " + Trial.MOVES);
                        return;
                    }
                    for (int[] a : answers) {
                        if (a.length > 1 && a[1] == 0x7B) {
                            check();
                            return;
                        }
                        if (a.length > 3 && a[1] == 0x7F && a[3] != 0x78) {
                            over("Not changed. " + AskList.why(a[3]));
                            return;
                        }
                    }
                    // nobody knows then: what it has now says it
                    check();
                }
            });
            if (!out) over("It could not be sent.");
            return;
        }
        say("6C 10 F1 3B 6D " + Signals.hex(want), 0x6D, new Answer() {
            @Override
            void yes(int[] d) {
                check();
            }

            @Override
            void no(String why) {
                over((never() ? "Not changed. " : "Not changed that we know of. ") + why);
            }
        });
    }

    private void check() {
        step = 3;
        works("Reading it again.", "", 0);
        read(true);
    }
}
