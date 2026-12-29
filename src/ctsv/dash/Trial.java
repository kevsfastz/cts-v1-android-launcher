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
    /** The reverse lamps: the wire of the backup camera hangs on them, so the radio says "reverse" because of this test. */
    static final String REVERSE = "42 AE01000010100000";
    /** GEAR_MS: two answers in a row may be missing */
    private static final long CAMERA_MS = 3000L, GEAR_MS = 2000L;
    private static long reverseAt = -CAMERA_MS;
    /** meanwhile only the switch in the transmission knows it: asked until the radio can be believed again, and when it was last heard */
    private static Asks.Sub gear;
    private static long gearAt;
    private static boolean inReverse;

    /** What the radio says about reverse now comes from our own test, or did a moment ago, and the car has just said that it is not in reverse. */
    static boolean reverses() {
        long time = SystemClock.elapsedRealtime();
        return gear != null && !inReverse && time - gearAt < GEAR_MS && time - reverseAt < CAMERA_MS;
    }

    private static void watchGear(long time) {
        if (gear != null) gear.stop();
        inReverse = false;
        gearAt = reverseAt = time;
        // bit 08 of the rear body's first packet
        gear = Asks.job(new String[]{Again.TRUNK}, 400, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] d, long at) {
                if (d.length == 0) return;
                gearAt = at;
                inReverse = (d[0] & 0x08) != 0;
                if (inReverse && now != null && what.equals(REVERSE)) letGo("the car is in reverse");
            }

            @Override
            public void no(String ask, String why) {
            }
        });
    }
    private static String next;
    private static int nextSeconds;
    /** the one that was on last, or is on, as it was asked for */
    static String what = "";
    static int state = NOT;
    /** the computer has said yes to it */
    static boolean answered;
    /** why it ended or did not begin, in words, or "" */
    static String said = "";

    /** What the car itself says about the part that a test switches. */
    abstract static class Reading {
        /** the question for it, "42 2A0114" */
        final String ask;
        /** what switches it off while it is still in our hands, in the form of a question, or null */
        final String off;

        Reading(String ask, String off) {
            this.ask = ask;
            this.off = off;
        }

        /** ON or OFF, or UNKNOWN when it does not say it. */
        abstract int is(int[] data);
    }

    static final int UNKNOWN = -1, OFF = 0;
    private static final long READ_MS = 1000L, SETTLES_MS = 400L, COMPARE_MS = 4000L;
    /** what the car said about it before it began, and after it had it back */
    static int before = UNKNOWN, after = UNKNOWN;
    private static Reading shows;
    /** the question of before, as long as its answer counts */
    private static Asks.Sub first;
    private static boolean looked, comparing;
    private static long lookAt, compareAt, overAt;
    private static int looks;

    /** The car has it back, and is just being asked whether it is as it was. */
    static boolean compares() {
        return comparing;
    }

    static void start(String on, int seconds) {
        start(on, seconds, null);
    }

    /**
     * on: in the form of a question, "10 AE203000000000". seconds: at most, the list has a limit of its own too. reading: what the car says
     * about it, or null. It is asked before and after. What was off before is switched off first and then given back, as on a Tech 2: the
     * rear body leaves its interior lights as they were told last (12/26/2026: still "On" minutes after the test). What was on stays on.
     */
    static void start(String on, int seconds, Reading reading) {
        next = on == null ? "" : on;
        nextSeconds = seconds;
        shows = reading;
        before = after = UNKNOWN;
        looked = comparing = false;
        lookAt = 0;
        if (first != null) first.stop();
        first = null;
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

    static final String UNKNOWN_TEST = "The launcher does not know this test.";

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
        if (t == null && (!engine || Engine.not() == null)) no = UNKNOWN_TEST;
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
        if (shows != null && !looked) {
            if (lookAt == 0) {
                lookAt = time;
                first = read(shows, false);
            }
            if (time - lookAt < READ_MS) return;
            looked = true;
            // what comes from here on is about the test itself
            first.stop();
        }
        // the engine computer does with its parts what it wants, the moment it has them back
        TestList.Test off = engine || shows == null || shows.off == null || before != OFF ? null : TestList.find(shows.off, Engine.way());
        String back = off == null || !TestList.isOff(off.on) ? t.back : off.on + "|" + t.back;
        long most = Math.max(1, Math.min(nextSeconds, t.most)) * 1000L;
        // looked at once more right before it goes out, and by the reader itself all the time it is on
        int turns = !t.engineOff ? -1 : t.starter ? CATCHES_RPM - 1 : 0;
        if (engine) op = Sender.holdEngine(t.on, back, most, HANGS_MS, "the launcher hangs", t.standing, turns);
        else op = Sender.holdLong(t.on, back, TestList.HERE, TestList.HERE_MS, most, t.standing, HANGS_MS, "the launcher hangs", 0, turns);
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
        if (what.equals(REVERSE)) watchGear(time);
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
            if (comparing) compare();
            if (gear != null && SystemClock.elapsedRealtime() - reverseAt >= CAMERA_MS) {
                gear.stop();
                gear = null;
            }
            if (now != null || next != null || comparing || gear != null) h.postDelayed(this, LOOK_MS);
        }
    };

    private static Asks.Sub read(final Reading r, final boolean end) {
        return Asks.jobOnce(r.ask, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] data, long at) {
                if (r != shows) return;
                if (!end) {
                    before = r.is(data);
                    looked = true;
                    return;
                }
                after = r.is(data);
                // one that fades needs a moment more
                if (after == (before == UNKNOWN ? OFF : before) || looks >= 3) comparing = false;
                else compareAt = at;
            }

            @Override
            public void no(String ask, String why) {
                if (r != shows) return;
                looked = true;
                if (end) comparing = false;
            }
        });
    }

    /** It is over: once the car has it back it is asked what it says about it now. */
    private static void compare() {
        long time = SystemClock.elapsedRealtime();
        if (Sender.given(op) == Held.GIVING) {
            // no longer than the page waits for that
            if (time - overAt >= Given.MOST_MS) comparing = false;
            compareAt = time;
            return;
        }
        if (Sender.sendNot() != null || Sender.given(op) != Held.GIVEN || time - compareAt >= COMPARE_MS) comparing = false;
        else if (time - compareAt >= SETTLES_MS && lookAt < compareAt) {
            lookAt = time;
            looks++;
            read(shows, true);
        }
    }

    private static void look() {
        long time = SystemClock.elapsedRealtime();
        boolean sent = now.engine() ? Sender.engineSent(op) : Sender.heldSent(op);
        if (sent && sentAt == 0) sentAt = time;
        // on the engine's own network it only counts as sent once it was answered
        if (sent && Sender.onCan(now.on)) answered = true;
        // from the first one that may have got there, whether anybody has said yes to it or not
        if (now.starter && Sender.heldOut(op)) Rest.STARTER.on(time);
        if (what.equals(REVERSE)) reverseAt = time;
        if (!Sender.on(op)) {
            String why = op.why();
            if (!why.isEmpty()) said = "Stopped: " + why + ".";
            else if (!answered && said.isEmpty()) said = Same.noAnswer();
            Journal.note("test: over" + (said.isEmpty() ? "" : ", " + said));
            now = null;
            if (speed != null) speed.stop();
            speed = null;
            state = OVER;
            // also when nobody knows how it was before: one that stays on must not go unsaid
            comparing = shows != null && answered;
            compareAt = overAt = time;
            lookAt = looks = 0;
            return;
        }
        String low = battery.look(time);
        CarState car = CarLink.state();
        double rpm = car == null || !now.engineOff ? 0 : car.rpmSince(since);
        if (low != null) letGo(low);
        else if (rpm > 0 && !now.starter) letGo("the engine is being started");
        else if (rpm >= CATCHES_RPM) letGo("the engine runs");
        else if (what.equals(REVERSE) && time - gearAt >= GEAR_MS) letGo("the car does not say whether it is in reverse");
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
