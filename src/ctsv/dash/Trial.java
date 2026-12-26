package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * One of a Tech 2's tests: something is switched on, stays on for a while, and is given back. One at a time, and what is on when the
 * next one is tapped ends first. What may go out is on TestList and nowhere else; what a test does is told by the page, before it is
 * tapped.
 *
 * What could hurt somebody or the car is refused here, whatever the page says: what the list marks "engine off" goes out only after the
 * engine computer has just said 0 rpm (a starter on a running engine grinds, without its main relay the engine stalls, purge and vent
 * together pull a vacuum on the tank), and what it marks "standing" only in a car that is known to stand. Both are looked at all the
 * time while it is on. Main thread only.
 */
final class Trial {
    private Trial() {
    }

    static final int NOT = 0, ON = 1, OVER = 2;
    private static final long LOOK_MS = 100L, HANGS_MS = 3000L, FIND_MS = 3000L, ANSWER_MS = 1500L, ASK_MS = 700L;
    /** from here on the engine runs by itself: the starter turns it with about 200 */
    private static final int CATCHES_RPM = 400;
    static final String MOVES = Same.PARKED, RUNS = "Only with the engine off.",
            NO_RPM = "The engine computer does not say whether the engine runs, so this was not done. Is the key on?",
            NO_SPEED = "The car has not said that it stands still, so this was not done. Try again in a moment.";
    private static final Handler h = new Handler(Looper.getMainLooper());
    private static TestList.Test now;
    private static Held.Op op;
    private static LowBattery battery;
    private static long until, since, sentAt, askedAt;
    /** the rpm ten times a second, while the starter turns the engine */
    private static Asks.Sub speed;
    private static String next;
    private static int nextSeconds;
    /** the one that was on last, or is on, as it was asked for */
    static String what = "";
    static int state = NOT;
    /** the computer has said yes to it */
    static boolean answered;
    /** why it ended or did not begin, in words, or "" */
    static String said = "";

    /** on: in the form of a question, "10 AE203000000000". seconds: at most, the list has a limit of its own too. */
    static void start(String on, int seconds) {
        next = on == null ? "" : on;
        nextSeconds = seconds;
        since = SystemClock.elapsedRealtime();
        askedAt = 0;
        if (now != null) letGo("");
        said = "";
        state = NOT;
        if (AskList.ofEngine(on)) Engine.want(since + FIND_MS);
        h.removeCallbacks(look);
        look.run();
    }

    static boolean on() {
        return now != null;
    }

    /** Whether the car has the last one back, see Sender.given(): "off" is only true once it has said so. */
    static int given() {
        return Sender.given(op);
    }

    static long left() {
        return now == null ? 0 : Math.max(0, until - SystemClock.elapsedRealtime());
    }

    /** This was switched in a car before. */
    static boolean tried(String on) {
        TestList.Test t = TestList.find(on, Engine.way());
        return t != null && t.tried;
    }

    static void stop(String why) {
        next = null;
        if (now == null) return;
        letGo(why);
        said = why.isEmpty() ? "" : "Stopped: " + why + ".";
        look.run();
    }

    private static void letGo(String why) {
        if (now.engine()) Sender.letGoEngine(op, why);
        else Sender.letGo(op, why);
    }

    private static void not(String why) {
        next = null;
        said = why;
        state = NOT;
    }

    private static void begin() {
        long time = SystemClock.elapsedRealtime();
        boolean engine = AskList.ofEngine(next), wait = time - since < FIND_MS;
        if (engine && Sender.sendNot() == null && Engine.asking() && wait) return;
        // the one of before is still being given back
        if (wait && Sender.sendNot() == null && (engine ? Engine.not() == null && Sender.engineGiving() : Sender.holding())) return;
        String no = engine ? Sender.engineNot() : Sender.sendNot();
        TestList.Test t = TestList.find(next, Engine.way());
        String low = LowBattery.not(time);
        if (t == null && (!engine || Engine.not() == null)) no = "The launcher does not know this test.";
        else if (no == null && low != null) no = "Not now: " + low + ".";
        else if (no == null && t.starter) no = Rest.STARTER.not(time);
        CarState car = CarLink.state();
        if (no == null && t.standing) {
            if (Sender.rolls()) no = MOVES;
            else if (car == null || !car.standsForSure(time)) {
                if (wait) return;
                no = NO_SPEED;
            }
        }
        if (no == null && t.engineOff) {
            // only what it says from now on counts: with the engine off it says nothing by itself
            double rpm = car == null ? Double.NaN : car.rpmSince(since);
            if (Double.isNaN(rpm)) {
                if (time - askedAt >= ASK_MS && Sender.question(Sender.RPM)) askedAt = time;
                if (wait) return;
                no = NO_RPM;
            } else if (rpm > 0) no = RUNS;
        }
        if (no != null) {
            not(no);
            return;
        }
        long most = Math.max(1, Math.min(nextSeconds, t.most)) * 1000L;
        // looked at once more right before it goes out, and by the reader itself all the time it is on
        int turns = !t.engineOff ? -1 : t.starter ? CATCHES_RPM - 1 : 0;
        if (engine) op = Sender.holdEngine(t.on, t.back, most, HANGS_MS, "the launcher hangs", t.standing, turns);
        else op = Sender.holdLong(t.on, t.back, TestList.HERE, TestList.HERE_MS, most, t.standing, HANGS_MS, "the launcher hangs", 0, turns);
        if (op == null) {
            no = engine ? Sender.engineNot() : Sender.heldNot();
            not(no != null ? no : Sender.NOT_READY);
            return;
        }
        what = next;
        next = null;
        now = t;
        state = ON;
        answered = false;
        sentAt = 0;
        until = time + most;
        battery = new LowBattery(time);
        Journal.note("test: " + what);
        if (t.starter) speed = Asks.job(new String[]{Engine.ASK}, 100, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] d, long at) {
                if (now != null && now.starter && d.length > 1 && (d[0] << 8 | d[1]) / 4 >= CATCHES_RPM) letGo("the engine runs");
            }

            @Override
            public void no(String ask, String why) {
            }
        });
    }

    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            h.removeCallbacks(this);
            if (now != null) look();
            if (now == null && next != null) begin();
            if (now != null || next != null) h.postDelayed(this, LOOK_MS);
        }
    };

    private static void look() {
        long time = SystemClock.elapsedRealtime();
        boolean sent = now.engine() ? Sender.engineSent(op) : Sender.heldSent(op);
        if (sent && sentAt == 0) sentAt = time;
        // on the engine's own network it only counts as sent once it was answered
        if (sent && Sender.onCan(now.on)) answered = true;
        // from the first one that may have got there, whether anybody has said yes to it or not
        if (now.starter && Sender.heldOut(op)) Rest.STARTER.on(time);
        if (!Sender.on(op)) {
            String why = op.why();
            if (!why.isEmpty()) said = "Stopped: " + why + ".";
            else if (!answered && said.isEmpty()) said = Same.NO_ANSWER;
            Journal.note("test: over" + (said.isEmpty() ? "" : ", " + said));
            now = null;
            if (speed != null) speed.stop();
            speed = null;
            state = OVER;
            return;
        }
        String low = battery.look(time);
        CarState car = CarLink.state();
        double rpm = car == null || !now.engineOff ? 0 : car.rpmSince(since);
        if (low != null) letGo(low);
        else if (rpm > 0 && !now.starter) letGo("the engine is being started");
        else if (rpm >= CATCHES_RPM) letGo("the engine runs");
        else if (sentAt > 0 && !answered && time - sentAt >= ANSWER_MS) letGo("the computer did not answer");
        else Sender.heldAlive(op);
    }

    /** Every message of the body network: what the computer says to it. */
    static void heard(String bytes) {
        if (now == null || Sender.onCan(now.on) || !bytes.startsWith("6C F1 " + now.computer + " ")) return;
        // before it is on the wire nobody says anything to it, and once it is over that is about the end of it
        if (!(now.engine() ? Sender.engineSent(op) : Sender.heldSent(op)) || !Sender.on(op)) return;
        String b = bytes.substring(9), id = now.on.substring(12, 14);
        if (b.startsWith("EE " + id)) answered = true;
        else if (b.startsWith("7F AE") && !answered) letGo("the computer said no (" + AskList.why(Integer.parseInt(b.substring(b.length() - 2), 16)) + ")");
    }
}
