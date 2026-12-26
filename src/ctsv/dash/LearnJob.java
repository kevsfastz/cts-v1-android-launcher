package ctsv.dash;

/**
 * New tire sensors: puts the tire computer into its learning mode, shows for which wheels it has taken a new number, and ends it
 * again. The old four are kept first.
 *
 * The rest is from GM's owner's manual of the 2006 CTS-V, "sensor matching process", which begins the same with the key fob: the car
 * takes the wheels in a fixed order, left front, right front, right rear, left rear. A sensor speaks when the air pressure goes up or
 * down for five seconds, and the horn chirps once when the car has it, up to 30 seconds later. It gives two minutes for the first
 * wheel and five for all four, then it stops by itself. No wheel can be left out: the next sensor the car hears counts for the wheel
 * it waits for. And a sensor it knew already at that place changes no number, so only the horn says that it was heard: that has to
 * come from the driver, next().
 */
final class LearnJob extends Job {
    private static final long MOST_MS = 300000L, HANGS_MS = 5000L, MODE_MS = 8000L;
    /** the wheels as the car takes them, places as in TireIds.WHEEL */
    static final int[] ORDER = {0, 1, 3, 2};
    static final String NEXT = "The car has it, next wheel", DONE_IT = "Done";
    private final String[] was = new String[4], is = new String[4];
    private Asks.Sub ids, mode;
    private Held.Op op;
    private long onAt;
    private boolean active, keeping, half;
    /** by wheel: the driver has heard the horn; how often in a row the car has said that it does not learn any more */
    private final boolean[] chirped = new boolean[4];
    private int silent;

    LearnJob() {
        super("Teach new tire sensors");
        steps = 4;
    }

    @Override
    void first() {
        String no = standsNot();
        if (no != null) {
            over(no);
            return;
        }
        works("Reading the numbers the car has now.", "They are kept, then the car goes into learning.", 0);
        ids = Asks.job(new String[]{TireIds.FRONT, TireIds.REAR}, 1000, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] d, long at) {
                String[] id = TireIds.said(d);
                if (id == null) return;
                int k = ask.equals(TireIds.FRONT) ? 0 : 2;
                for (int i = 0; i < 2; i++) {
                    if (was[k + i] == null) was[k + i] = id[i];
                    is[k + i] = id[i];
                }
                if (op == null && !keeping && was[0] != null && was[2] != null) keep();
                else if (state == WAITS) show();
            }

            @Override
            public void no(String ask, String why) {
                if (op == null) {
                    ended();
                    over("The sensor numbers can't be read. " + why);
                }
            }
        });
    }

    private void keep() {
        keeping = true;
        // after a rotation that broke off half way the four of before that stay the ones to go back to
        half = TireIds.half(was);
        if (half) {
            learn();
            return;
        }
        TireIds.settle(was);
        keep(TireIds.CHANGE, TireIds.joined(was), new Runnable() {
            @Override
            public void run() {
                learn();
            }
        });
    }

    private void learn() {
        op = Sender.holdLong(JobList.TIRES, JobList.TIRES_OFF, TestList.HERE, TestList.HERE_MS, MOST_MS, true, HANGS_MS, "the launcher hangs");
        if (op == null) {
            ended();
            over(Sender.rolls() ? Trial.MOVES : Sender.heldNot());
            return;
        }
        works("The car goes into learning.", "", 0);
        mode = Asks.job(new String[]{"86 2A0118"}, 1000, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] d, long at) {
                if (d.length == 0 || op == null || !Sender.heldSent(op)) return;
                boolean now = (d[0] & 3) == 1 || (d[0] & 3) == 3;
                if (now && !active) {
                    active = true;
                    show();
                }
                silent = now || !active ? 0 : silent + 1;
                if (silent == 2) finish(true);
            }

            @Override
            public void no(String ask, String why) {
            }
        });
    }

    static final int LISTENS = 1;

    @Override
    int at() {
        return active ? LISTENS : 0;
    }

    /** It is in its learning mode, and hears whoever is woken up. */
    boolean listens() {
        return active;
    }

    /** The number the car has for this wheel, places as in TireIds.WHEEL; null = not read yet. */
    String id(int wheel) {
        return is[wheel];
    }

    /** It is a new one. */
    boolean learned(int wheel) {
        return is[wheel] != null && !is[wheel].equals(was[wheel]);
    }

    /** The car has a new number for it, or he has heard the horn. */
    boolean has(int wheel) {
        return learned(wheel) || chirped[wheel];
    }

    /** The one the car waits for now, a place as in TireIds.WHEEL; -1 = it has all four. */
    int wheel() {
        for (int w : ORDER) if (!has(w)) return w;
        return -1;
    }

    /** The driver: the horn has chirped, the car has this wheel. The same as the button NEXT. */
    void next() {
        int w = wheel();
        if (!active || state != WAITS || w < 0) return;
        chirped[w] = true;
        if (wheel() < 0) finish(false);
        else show();
    }

    /** Which wheels have a new number. */
    private String taken() {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 4; i++) if (learned(i)) s.append(s.length() > 0 ? ", " : "").append(TireIds.WHEEL[i]);
        return s.toString();
    }

    private void show() {
        String t = taken();
        int w = wheel(), n = 0;
        for (int i = 0; i < 4; i++) if (has(i)) n++;
        step = Math.min(4, n + 1);
        if (w < 0) {
            finish(false);
            return;
        }
        String name = TireIds.WHEEL[w];
        waits(Character.toUpperCase(name.charAt(0)) + name.substring(1) + ": let air out of the tire for five seconds, or hold the sensor tool to it, until the horn chirps once. That can take 30 seconds."
                + (t.isEmpty() ? "" : " New: " + t + "."), n == 3 ? "Then it is done." : "The car takes the wheels in a fixed order. A sensor it knew already gets no new number: only the horn tells.", DONE_IT, NEXT, STOP);
    }

    @Override
    void chosen(int i) {
        if (choices[i].equals(NEXT)) next();
        else finish(false);
    }

    /** itself: the car has ended it before we did. */
    private void finish(boolean itself) {
        String t = taken(), car = itself ? "The car has ended its learning: it gives two minutes for the first wheel and five for all four. " : "";
        boolean all = wheel() < 0;
        ended();
        if (!t.isEmpty()) done(car + "New numbers: " + t + ". The old four are kept, \"Put back\" writes them again.");
        else if (all) done("The car has heard all four. It knew them already, no number has changed.");
        else over(car + "No wheel has a new number. The old ones are still there.");
    }

    @Override
    void tick(long now) {
        if (op == null) return;
        if (!Sender.on(op)) {
            if (op.why().isEmpty() && active) finish(false);
            else stop(op.why().isEmpty() ? "it took too long" : op.why());
            return;
        }
        Sender.heldAlive(op);
        if (!Sender.heldSent(op)) return;
        if (onAt == 0) onAt = now;
        if (!active && now - onAt >= MODE_MS) {
            ended();
            over("The tire computer did not go into learning.");
        }
    }

    @Override
    void heard(String b) {
        if (op != null && b.startsWith("6C F1 86 7F AE")) stop("the tire computer said no (" + AskList.why(Integer.parseInt(b.substring(b.length() - 2), 16)) + ")");
    }

    @Override
    void ended() {
        if (op != null && !half) {
            // one that the car has taken in the last second was not read any more: what it has now is read once more, and until then the
            // numbers of before stay kept
            if (!taken().isEmpty()) TireIds.finished(was);
            else if (Sender.heldOut(op)) TireIds.look();
            else TireIds.over();
        }
        // nothing was learned any more: the numbers of before are the ones it has
        if (op == null && keeping && !half) TireIds.over();
        keeps(op);
        Sender.letGo(op, "");
        op = null;
        if (ids != null) ids.stop();
        if (mode != null) mode.stop();
        ids = mode = null;
    }
}
