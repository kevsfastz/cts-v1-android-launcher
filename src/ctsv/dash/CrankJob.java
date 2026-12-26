package ctsv.dash;

import android.os.SystemClock;

import java.util.List;

/**
 * The crankshaft relearn: the engine computer learns the small differences of the crankshaft sensor's wheel, which it needs to find
 * misfires. It is switched on, the driver gives full throttle, the engine cuts its own fuel at a speed of its own, he lets go. After
 * that code P0315 stays away. It ends the moment the car moves: at full throttle it has to be out of gear.
 *
 * How the computer says that it has learned is not known: the job says to look at the codes after the next start.
 */
final class CrankJob extends Job {
    private static final long MOST_MS = 180000L, HANGS_MS = 3000L, FIND_MS = 3000L, ANSWER_MS = 1500L;
    private static final int UP_RPM = 3000, DOWN_RPM = 1500, RUNS_RPM = 400, LEARN = 0x0315;
    static final int FIND = 0, CODES = 1, READY = 2, REV = 3;
    private int phase = FIND, highest;
    private double rpm = Double.NaN;
    private long rpmAt, sentAt;
    /** the engine computer has said yes to it */
    private boolean answered;
    private Asks.Sub speed;
    private Held.Op op;

    CrankJob() {
        super("Crank relearn");
        steps = 3;
    }

    @Override
    void first() {
        Engine.want(SystemClock.elapsedRealtime() + FIND_MS);
        works("Looking which engine this is.", "Then the trouble codes.", FIND_MS);
    }

    @Override
    int at() {
        return phase;
    }

    /** The engine has just said that it runs. */
    boolean runs() {
        return rpm >= RUNS_RPM && SystemClock.elapsedRealtime() - rpmAt <= 1000;
    }

    private void codes() {
        phase = CODES;
        if (Engine.way() != Engine.CAN) {
            // its codes come with all the others on the body network
            ready("Read the trouble codes first: with one of the engine's the relearn does not work. ");
            return;
        }
        works("Reading the engine's trouble codes.", "", 0);
        boolean out = order(JobList.CODES, new Sender.Reply() {
            @Override
            public void said(List<int[]> answers, String trouble) {
                if (Job.now() != CrankJob.this || state != WORKS) return;
                Codes.Read r = Codes.read(answers);
                if (!r.whole) {
                    over("The engine's trouble codes can't be read" + (trouble == null ? "." : ": " + trouble + "."));
                    return;
                }
                StringBuilder s = new StringBuilder();
                for (int[] c : r.codes) if (c[0] != LEARN && (c[2] & 0x02) != 0) s.append(s.length() > 0 ? ", " : "").append(Codes.code(c[0] >> 8, c[0] & 255));
                if (s.length() > 0) over("The engine has trouble codes now: " + s + ". They have to be repaired first.");
                else ready("");
            }
        });
        if (!out) over("It could not be sent.");
    }

    private void ready(String more) {
        phase = READY;
        step = 2;
        speed = Asks.job(new String[]{Engine.ASK}, 100, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] d, long at) {
                if (d.length < 2) return;
                rpm = (d[0] << 8 | d[1]) / 4.0;
                rpmAt = at;
            }

            @Override
            public void no(String ask, String why) {
            }
        });
        waits(more + "Block the wheels that drive, set the parking brake, and hold the brake pedal. Out of gear. Start the engine, warm, and let it idle. A/C off.",
                "Then full throttle until the engine cuts its fuel by itself.", GO, STOP);
    }

    @Override
    void chosen(int i) {
        if (phase == REV) {
            finish();
            return;
        }
        if (Sender.rolls()) {
            waitsStill("The car moves. Out of gear, parking brake, and the wheels that drive blocked.", "Block the wheels that drive, parking brake, brake pedal, out of gear, A/C off. Let the engine idle.",
                    "Then full throttle until the engine cuts its fuel by itself.", GO, STOP);
            return;
        }
        if (!(rpm >= RUNS_RPM) || SystemClock.elapsedRealtime() - rpmAt > 3000) {
            waitsStill("The engine has to run for this. Start it, and let it idle.", "Block the wheels that drive, parking brake, brake pedal, out of gear, A/C off. Start the engine, and let it idle.",
                    "Then full throttle until the engine cuts its fuel by itself.", GO, STOP);
            return;
        }
        boolean onCan = Engine.way() == Engine.CAN;
        op = Sender.holdEngine(onCan ? JobList.CRANK : JobList.CRANK_LS6, onCan ? JobList.CRANK_OFF : JobList.CRANK_LS6_OFF, MOST_MS, HANGS_MS, "the launcher hangs", true);
        if (op == null) {
            String no = Sender.engineNot();
            ended();
            over(no != null ? no : "Not now. Try again in a moment.");
            return;
        }
        phase = REV;
        step = 3;
        highest = 0;
        answered = false;
        sentAt = 0;
        works("Switching the relearn on.", "", 0);
    }

    @Override
    void tick(long now) {
        if (phase == FIND) {
            if (Engine.asking() && !timeIsUp()) return;
            String no = Engine.not();
            if (no != null) over(no);
            else codes();
            return;
        }
        if (phase != REV) return;
        if (!Sender.on(op)) {
            String why = op.why();
            ended();
            over(why.isEmpty() ? "It took too long." : "Stopped: " + why + ".");
            return;
        }
        if (state == WORKS && Sender.engineSent(op)) {
            if (sentAt == 0) sentAt = now;
            // on its own network it only counts as sent once it was answered
            answered |= Engine.way() == Engine.CAN;
            if (!answered && now - sentAt >= ANSWER_MS) {
                stop("the engine computer did not answer");
                return;
            }
        }
        Sender.heldAlive(op);
        if (state == WORKS && answered)
            waits("Full throttle, all the way down. The engine cuts its fuel by itself. Let go of the pedal the moment it does.", "Then the engine idles, and it is done.", "Done", STOP);
        // what the engine did before the computer has said yes is not part of it
        if (!answered || now - rpmAt > 1000) return;
        highest = Math.max(highest, (int) rpm);
        if (highest >= UP_RPM && rpm < DOWN_RPM) finish();
    }

    @Override
    void heard(String b) {
        // before it is on the wire that is an answer to something else
        if (phase != REV || !Sender.engineSent(op)) return;
        if (b.startsWith("6C F1 10 EE 01")) answered = true;
        else if (b.startsWith("6C F1 10 7F AE")) stop("the engine computer said no (" + AskList.why(Integer.parseInt(b.substring(b.length() - 2), 16)) + ")");
    }

    private void finish() {
        int up = highest;
        ended();
        if (up < UP_RPM) over("The engine was not revved, so nothing was learned.");
        else done("The engine went up to " + up + " rpm. Now turn the key off for 10 seconds and start again. When code P0315 stays away it has learned.");
    }

    @Override
    void ended() {
        keeps(op);
        Sender.letGoEngine(op, "");
        op = null;
        if (speed != null) speed.stop();
        speed = null;
    }
}
