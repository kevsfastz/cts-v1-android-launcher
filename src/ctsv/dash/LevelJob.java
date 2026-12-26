package ctsv.dash;

import android.os.SystemClock;

import java.util.Locale;

/**
 * Two of a Tech 2's jobs on a running engine that have a level: the engine computer holds a speed it is told, or gives the spark some
 * degrees later. The driver goes up and down in steps; whatever becomes unclear gives it back at once.
 *
 * The scales are the Tech 2's own, worked out with the routines of its card on 12/25/2026: the speed is an eighth of the rpm, from 500 to
 * 1,950 (2004 and 2005: 350 to 1,975), the spark 1 to 10 degrees, 284 for a hundred of them, the same as in the values the engine
 * computer tells about it. After 30 seconds the engine computer ends the speed itself and refuses for a minute: ours ends right before
 * that, and waits that minute. For the spark the Tech 2 has no end, the 60 seconds are ours.
 */
final class LevelJob extends Job {
    static final long SPEED_MS = 29000L, SPARK_MS = 60000L;
    private static final long HANGS_MS = 1500L, FIND_MS = 3000L, ANSWER_MS = 1500L, SILENT_MS = 1500L, FOLLOW_MS = 2500L;
    private static final int RUNS_RPM = 400, IDLE_MOST = 1500, OVER_RPM = 600, SPARK_RPM = 2000;
    static final int FIND = 0, READY = 1, ON = 2;
    /** in rpm, inside the range of all four years; in degrees */
    static final int SPEED_LEAST = 700, SPEED_MOST = 1900, SPEED_STEP = 100, SPARK_MOST = 10;
    private final boolean spark;
    private int phase = FIND, level;
    private double rpm = Double.NaN;
    private long rpmAt, sentAt, changedAt, overAt;
    /** the engine computer has said yes to what is wanted now; and once at least */
    private boolean answered, begun;
    private Asks.Sub speed;
    private Held.Op op;

    private LevelJob(boolean spark) {
        super(spark ? "Take out timing" : "Hold the engine speed");
        this.spark = spark;
        steps = 2;
        level = spark ? 1 : 1000;
    }

    static LevelJob speed() {
        return new LevelJob(false);
    }

    /** Only the engine of 2006 and 2007 has it. */
    static LevelJob spark() {
        return new LevelJob(true);
    }

    /** What is wanted now, in rpm or in degrees. */
    int level() {
        return level;
    }

    /** What the engine does, in rpm, not a number while nobody knows it. */
    double rpm() {
        return SystemClock.elapsedRealtime() - rpmAt > SILENT_MS ? Double.NaN : rpm;
    }

    @Override
    int at() {
        return phase == ON && !begun ? FIND : phase;
    }

    /** It turns by itself, as far as anybody has heard. */
    boolean runs() {
        return rpm() >= RUNS_RPM;
    }

    @Override
    void first() {
        Engine.want(SystemClock.elapsedRealtime() + FIND_MS);
        works("Looking which engine this is.", "", FIND_MS);
    }

    private void ready(String note) {
        phase = READY;
        waitsStill(note, "Set the parking brake and block the wheels that drive. Out of gear. Start the engine, warm, and let it idle.",
                spark ? "The spark comes 1 degree later, then up to 10. The engine gets a little rougher and slower." : "The engine computer holds the engine at 1,000 rpm. Then faster or slower, 30 seconds in all.", GO, STOP);
    }

    @Override
    void chosen(int i) {
        if (phase == ON) {
            int to = level + (i == 0 ? 1 : -1) * (spark ? 1 : SPEED_STEP);
            if (to < (spark ? 1 : SPEED_LEAST) || to > (spark ? SPARK_MOST : SPEED_MOST)) {
                note = "It does not go further.";
                return;
            }
            long left = left();
            if (!Sender.turnEngine(op, frame(to), Math.max(1, left))) return;
            level = to;
            changedAt = SystemClock.elapsedRealtime();
            answered = false;
            sentAt = 0;
            shows(left);
            return;
        }
        long now = SystemClock.elapsedRealtime();
        CarState car = CarLink.state();
        String no = spark ? null : Rest.SPEED.not(now);
        if (no == null && Sender.rolls()) no = Trial.MOVES;
        if (no == null && (car == null || !car.standsForSure(now))) no = "The car hasn't said yet that it stands still. Wait a moment.";
        if (no == null && !(rpm() >= RUNS_RPM)) no = "The engine has to run for this. Start it, and let it idle.";
        if (no == null && rpm() > IDLE_MOST) no = "Let the engine idle first.";
        if (no != null) {
            ready(no);
            return;
        }
        op = Sender.holdEngine(frame(level), off(), spark ? SPARK_MS : SPEED_MS, HANGS_MS, "the launcher hangs", true);
        keeps(op);
        if (op == null) {
            no = Sender.engineNot();
            ready(no != null ? no : Sender.NOT_READY);
            return;
        }
        phase = ON;
        step = 2;
        changedAt = now;
        answered = false;
        sentAt = 0;
        shows(spark ? SPARK_MS : SPEED_MS);
    }

    private String frame(int level) {
        return spark ? JobList.spark(level) : JobList.speed(level, Engine.way() == Engine.CAN);
    }

    private String off() {
        return spark ? JobList.CRANK_OFF : Engine.way() == Engine.CAN ? JobList.SPEED_OFF : JobList.SPEED_LS6_OFF;
    }

    /** The buttons stay while it runs: a choice is not a step here. */
    private void shows(long left) {
        works(spark ? "The spark comes " + level + (level == 1 ? " degree" : " degrees") + " later." : String.format(Locale.US, "The engine computer holds the engine at %,d rpm.", level), "It ends by itself.", left);
        state = WAITS;
        choices = spark ? new String[]{"1 degree more", "1 degree less", STOP} : new String[]{"Faster", "Slower", STOP};
        tell();
    }

    @Override
    void tick(long now) {
        if (phase == FIND) {
            if (Engine.asking() && !timeIsUp()) return;
            String no = Engine.not();
            if (no == null && spark && Engine.way() != Engine.CAN) no = "The engine of 2004 and 2005 does not have this.";
            if (no != null) {
                over(no);
                return;
            }
            speed = Asks.job(new String[]{Engine.ASK}, 200, new Asks.Heard() {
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
            ready("");
            return;
        }
        if (phase != ON) return;
        if (!spark && Sender.heldOut(op)) Rest.SPEED.on(now);
        if (!Sender.on(op)) {
            String why = op.why();
            // "by itself again" is only true once the engine computer has said so
            if (why.isEmpty() && Sender.given(op) != Held.GIVEN) {
                if (overAt == 0) overAt = now;
                if (now - overAt < SILENT_MS) return;
                why = "the engine computer does not answer";
            }
            ended();
            if (why.isEmpty()) done(spark ? "The spark is the engine computer's own again." : "The engine idles by itself again. The engine computer allows this once a minute.");
            else over("Stopped: " + why + ".");
            return;
        }
        Sender.heldAlive(op);
        if (Sender.engineSent(op)) {
            if (sentAt == 0) sentAt = now;
            // on its own network it only counts as sent once it was answered
            answered |= Engine.way() == Engine.CAN;
        }
        begun |= answered;
        String no = null;
        if (!answered && sentAt > 0 && now - sentAt >= ANSWER_MS) no = "the engine computer did not answer";
        else if (Double.isNaN(rpm())) no = "the engine does not say its speed any more";
        else if (rpm < RUNS_RPM) no = "the engine does not run any more";
        else if (rpm > (spark ? SPARK_RPM : SPEED_MOST + OVER_RPM)) no = "the engine turns too fast";
        else if (!spark && now - changedAt >= FOLLOW_MS && rpm > level + OVER_RPM) no = "the engine is faster than it was told";
        if (no != null) stop(no);
    }

    @Override
    void heard(String b) {
        if (phase != ON || !Sender.engineSent(op)) return;
        if (b.startsWith("6C F1 10 EE 02")) answered = true;
        else if (b.startsWith("6C F1 10 7F AE")) stop("the engine computer said no (" + AskList.why(Integer.parseInt(b.substring(b.length() - 2), 16)) + ")");
    }

    @Override
    void ended() {
        if (!spark && op != null && Sender.heldOut(op)) Rest.SPEED.on(SystemClock.elapsedRealtime());
        Sender.letGoEngine(op, "");
        op = null;
        if (speed != null) speed.stop();
        speed = null;
    }
}
