package ctsv.dash;

import android.os.SystemClock;

/**
 * The traction control test: the four valves of the traction control and the pump on at once for 25 seconds, said again every three. As
 * the Tech 2 does it, whose counter and waits were read out of its program. It asks for the wheels that drive to be off the ground, and
 * the pump presses their brakes meanwhile: nobody's hands belong there.
 *
 * The brake computer has no word for how it went. The Tech 2 says "passed" when it did not refuse; ours says what that means, and looks
 * for trouble codes once more.
 */
final class TractionJob extends BrakeJob {
    static final long ON_MS = 25000L, AGAIN_MS = 3000L;
    private static final long HANGS_MS = 1500L, AFTER_MS = 500L;
    private Held.Op op;
    private boolean answered, after;

    TractionJob() {
        super("Traction control test");
        steps = 2;
    }

    /** 1 = the pump and the valves run */
    static final int RUNS = 1;

    @Override
    int at() {
        return op != null && answered ? RUNS : 0;
    }

    @Override
    void first() {
        waits("Lift the car so that the wheels that drive are off the ground, on stands. Key on, engine off. Hands off the wheels: the pump presses their brakes. The battery has to be full.",
                "The pump and the four traction valves run for 25 seconds. It is loud.", GO, STOP);
    }

    @Override
    void chosen(int i) {
        look();
    }

    @Override
    void ready() {
        String no = standsNot();
        if (no == null) {
            op = Sender.holdLong(JobList.TRACTION, JobList.VALVES_BACK, TestList.HERE, TestList.HERE_MS, ON_MS, true, HANGS_MS, "the launcher hangs", AGAIN_MS, 0);
            keeps(op);
            if (op == null) no = Sender.heldNot();
        }
        if (no != null) {
            over(no);
            return;
        }
    }

    @Override
    void goes(long now) {
        if (after) {
            if (!timeIsUp()) return;
            after = false;
            codes(new Runnable() {
                @Override
                public void run() {
                    done("It ran for 25 seconds, the brake computer refused nothing, and it has no trouble code now. More the Tech 2 does not look at either.");
                }
            }, "It came with this test.");
            return;
        }
        if (op == null) return;
        if (Sender.heldOut(op)) Rest.PUMP.on(now);
        if (Sender.on(op)) {
            Sender.heldAlive(op);
            return;
        }
        String why = op.why();
        // that they are off is only true once the brake computer has said so
        if (why.isEmpty() && given() == Held.GIVING) return;
        op = null;
        if (!why.isEmpty()) stop(why);
        else if (!answered || given() != Held.GIVEN) over("The brake computer did not answer.");
        else {
            after = true;
            works("Looking for trouble codes.", "", AFTER_MS);
        }
    }

    @Override
    void heard(String b) {
        // before it is on the wire that is about something else, and once it is over about the end of it
        if (!Sender.heldSent(op) || !Sender.on(op)) return;
        if (b.startsWith("6C F1 28 EE 01")) {
            if (!answered) {
                step = 2;
                works("The pump and the traction valves run. Hands off the wheels.", "They go off by themselves.", ON_MS);
            }
            answered = true;
        }
        else if (b.startsWith("6C F1 28 7F AE")) stop("the brake computer said no (" + AskList.why(Integer.parseInt(b.substring(b.length() - 2), 16)) + ")");
    }

    @Override
    void ended() {
        if (op != null && Sender.heldOut(op)) Rest.PUMP.on(SystemClock.elapsedRealtime());
        Sender.letGo(op, "");
        op = null;
    }
}
