package ctsv.dash;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;

/**
 * One of the car's tests for its page: something is switched on, stays on for a while, and is given back. Trial does it for all but the
 * valves and the pump of the brakes, those are ValveJob and need a car that stands. What the page says about it is here too. Whatever
 * ends it, it is over only when the car has it back. With demo data on nothing goes to the car. Main thread only.
 */
final class TestRun {
    static final int READY = 0, STARTS = 1, RUNS = 2, ENDS = 3, REFUSED = 4;

    Book.Test test;
    private boolean valve;
    private Job job;
    /** Trial has it: begun by this page, and he has tapped Stop */
    private boolean mine, stopping;
    private final Given given = new Given();
    private long until, whole;
    /** what can happen, "" = nothing; then one tap starts it */
    String care;
    /** one plain line about it, or "" */
    String also;
    private final Care.Twice twice = new Care.Twice();
    /** one cylinder was off, until then: the engine has to run smoothly again before the next one */
    private static long cylinderAt;
    static final long SMOOTH_MS = 5000L;
    /** how the last run went, for the message line; and why it did not work, for the large words */
    String note = "", reason = "";
    /** that note is about a test that was only played: it goes with the demo */
    private boolean played;

    TestRun(Book.Test test) {
        this.test = test;
        valve = Job.forTest(test.on) instanceof ValveJob;
        care = Care.of(test);
        also = Care.note(test);
    }

    /** The button: starts it, with a warning only at the second tap, and stops it. stops: it says "Stop", also when that is over by now. */
    void tap(boolean stops) {
        int s = state();
        if (s != READY && s != REFUSED) stop();
        else if (stops) twice.off();
        else if (stays()) off();
        else if (rest() == 0 && moves() == null && twice.tap(care)) start();
    }

    /** The first of the two taps was there. */
    boolean asks() {
        return twice.waits();
    }

    /** How long the second one still counts, 1 to 0. */
    float sure() {
        return twice.left();
    }

    private boolean cylinder() {
        return test.id.startsWith("10.do.cyl_");
    }

    /** In how many ms it can start again: a part that gets hot rests first, and between two cylinders the engine settles. */
    long rest() {
        long now = SystemClock.elapsedRealtime();
        if (cylinder()) return cylinderAt > 0 ? Math.max(0, cylinderAt + SMOOTH_MS - now) : 0;
        return Car.demoNow() ? 0 : test.id.equals("28.do.pump") ? Rest.PUMP.left(now) : test.id.equals("10.do.starter") ? Rest.STARTER.left(now) : 0;
    }

    boolean stands() {
        return valve;
    }

    boolean notHere() {
        return notHere;
    }

    /** Why it can't begin now because the car moves, or null. The valves of the brakes wait until the car has said that it stands. */
    String moves() {
        if (!stands() && !test.standing) return null;
        if (Car.demoNow()) return Car.moving() ? Trial.MOVES : null;
        return Sender.sendNot() != null ? null : stands() ? Job.standsNot() : Sender.rolls() ? Trial.MOVES : null;
    }

    int seconds() {
        return valve ? (int) (ValveJob.ON_MS / 1000) : test.most;
    }

    void start() {
        if ((state() != READY && state() != REFUSED) || rest() > 0 || notHere) return;
        note = reason = "";
        stays = offOnly = false;
        whole = seconds() * 1000L;
        if (Car.demoNow()) {
            until = SystemClock.elapsedRealtime() + whole;
            if (!test.watch.isEmpty()) Pretend.on.add(test.watch.get(0));
            return;
        }
        stopping = false;
        given.on();
        if (valve) job = Job.begin(Job.forTest(test.on));
        else {
            mine = true;
            Trial.start(test.on, test.most, reading());
        }
        look();
    }

    /** The car says that it is still on although it has it back, and it was off before: the button switches it off then. */
    boolean stays() {
        return stays && state() == READY && !Car.demoNow();
    }

    /** How it ends, before it begins. Nothing while the car says that it is still on: it has not stopped by itself then. */
    String ends() {
        return stays() ? "" : test.once ? "Happens once. Nothing to stop." : "It stops by itself after " + seconds(seconds()) + ".";
    }

    private boolean stays, offOnly;
    static final String SWITCH_OFF = "Switch it off";

    private void off() {
        note = reason = "";
        stays = stopping = false;
        offOnly = mine = true;
        whole = 1000L;
        given.on();
        Trial.start(test.off, 1, reading());
        look();
    }

    /** What the car says about the part itself: only where the test has an "off" of its own, others show something that belongs to it. */
    private Trial.Reading reading() {
        Book b = Tech2.book();
        final Book.Value v = b == null || test.off == null || test.watch.isEmpty() ? null : b.value(test.watch.get(0));
        return v == null || v.kind != Book.Kind.SWITCH ? null : new Trial.Reading(v.ask, test.off) {
            @Override
            int is(int[] data) {
                double n = v.number(data);
                return Double.isNaN(n) ? Trial.UNKNOWN : (int) n;
            }
        };
    }

    void stop() {
        end("");
    }

    void left(String why) {
        twice.off();
        if (state() == STARTS || state() == RUNS) end(why);
    }

    private void end(String why) {
        if (until > 0) {
            over(why.isEmpty() ? "Stopped." : "Stopped: " + why + ".");
            return;
        }
        if (job != null) {
            stopping = true;
            job.stop(why);
        } else if (mine) {
            stopping = true;
            Trial.stop(why);
        }
        look();
    }

    private void over(String how) {
        until = 0;
        Pretend.on.clear();
        note = how;
        played = true;
    }

    int state() {
        if (until > 0) return RUNS;
        if (job != null) return job.state >= Job.DONE ? ENDS : ((ValveJob) job).runs() ? RUNS : STARTS;
        if (mine) return stopping || Trial.state == Trial.OVER || (Trial.on() && Trial.answered && Trial.left() == 0) ? ENDS : Trial.on() && Trial.answered ? RUNS : STARTS;
        return reason.isEmpty() ? READY : REFUSED;
    }

    long left() {
        return until > 0 ? Math.max(0, until - SystemClock.elapsedRealtime()) : job != null ? Math.max(0, job.left()) : mine ? Trial.left() : 0;
    }

    /** What is left of its time, 1 to 0. */
    float share() {
        return whole == 0 ? 0f : left() / (float) whole;
    }

    private final Said.Watch told = new Said.Watch(), on = new Said.Watch();
    /** what the page held of a car of another year */
    static final String KNOWN = "Now the launcher knows which car this is. Tap Start again.";

    private Book of;
    /** the car has said its year since, and that one does not have this test */
    private boolean notHere;

    /** The book of another year has this test in another form: a page that was opened before the car had said its year takes that one. */
    private void ofThisCar() {
        Book b = Tech2.book();
        if (b == null || b == of || (state() != READY && state() != REFUSED)) return;
        of = b;
        Book.Test t = b.test(test.id);
        notHere = t == null;
        // the first of two taps was meant for what stood there
        if (t != test) twice.off();
        if (t == null || t == test) return;
        boolean other = reason.equals(Trial.UNKNOWN_TEST) && !t.on.equals(test.on);
        test = t;
        valve = Job.forTest(t.on) instanceof ValveJob;
        care = Care.of(t);
        also = Care.note(t);
        if (!other) return;
        reason = "";
        note = KNOWN;
    }

    void look() {
        ofThisCar();
        // what came of it belongs to this start of the car; only that it is still on counts until the key is turned
        if (on.otherKey(stays ? STILL : "")) stays = false;
        if (told.over(state() == READY || state() == REFUSED ? note + reason : "") && !stays) note = reason = "";
        if (notHere) reason = AskList.NOT_HERE;
        if (cylinder() && state() == RUNS) cylinderAt = SystemClock.elapsedRealtime();
        if (until > 0 && SystemClock.elapsedRealtime() >= until) over(test.once ? "Done, but only here: demo data is on." : "It ran for " + seconds(seconds()) + ". It's off again.");
        // the car is there: from here on only what is real counts
        if (until > 0 && !Car.demoNow()) over("");
        if (played && !Car.demoNow()) note = "";
        played &= Car.demoNow();
        // "off" is only true once the car has said so
        int back = job != null && job.state >= Job.DONE && job.held() ? given.now(job.given()) : Held.GIVEN;
        if (job != null && job.state >= Job.DONE && back != Held.GIVING) {
            boolean unsaid = back == Held.UNSAID;
            if (unsaid) unsaid(job.said);
            else if (job.state == Job.DONE) note = job.said;
            else ended(job.said, !((ValveJob) job).runs() && !stopping, OFF);
            stopping = false;
            job = null;
        }
        if (!mine || Trial.on()) return;
        // it waits for the engine to say which one it is, or for the one before to be given back
        if (Trial.state == Trial.NOT && Trial.said.isEmpty() && !stopping) return;
        back = Trial.state == Trial.OVER ? given.now(Trial.given()) : Held.GIVEN;
        if (back == Held.GIVING || Trial.compares()) return;
        boolean his = stopping, unsaid = Trial.answered && back == Held.UNSAID;
        mine = stopping = false;
        if (Trial.state == Trial.NOT) {
            if (!Trial.said.isEmpty()) ended(Trial.said, !his, OFF);
        } else if (unsaid) unsaid(Trial.said);
        else {
            String now = now();
            if (!Trial.said.isEmpty()) ended(Trial.said, !Trial.answered && !his, now);
            else note = test.once ? "Done. The car took it." : now;
            // why it ended stands there, and this belongs to it
            if (stays && !note.contains(STILL)) note = (note + " " + STILL).trim();
        }
        offOnly = false;
    }

    /** How it is now, and no more than the car has said. */
    private String now() {
        // when the car did not say how it was before, nobody may say that it was on
        boolean was = Trial.before == 1 && !offOnly;
        stays = Trial.after == 1 && !was;
        if (stays) return STILL;
        if (Trial.after == Trial.UNKNOWN) return BACK;
        if (Trial.after == Trial.OFF) return !was ? OFF : "It was on before the test. The car says it's off now.";
        return "It was on before the test, and it still is.";
    }

    private void unsaid(String how) {
        note = how.startsWith("Stopped: ") ? how + " " + UNSAID : UNSAID;
    }

    /** It ended before its time. never: it was not even on, and then the page says so in large words. */
    private void ended(String how, boolean never, String now) {
        if (never && !how.equals("Stopped.")) reason = how;
        else note = how.equals("Stopped.") ? now : how;
    }

    static final String OFF = "It's off again.", BACK = "The car has it back.", STILL = "The car says it's still on.", UNSAID = "The car has not said that it's off. It lets go by itself after 5 seconds.";

    /** The large words after it was not even on. */
    String refused() {
        return reason.contains("said no") ? "The car said no" : notHere ? "Not on this car" : "It did not start";
    }

    /** And the line under them. */
    String because() {
        int from = reason.indexOf('('), to = reason.lastIndexOf(')');
        if (reason.contains("said no") && from > 0 && to > from) return reason.substring(from + 1, to);
        return reason.startsWith("Stopped: ") ? Character.toUpperCase(reason.charAt(9)) + reason.substring(10) : reason;
    }

    static String seconds(int s) {
        return s == 1 ? "1 second" : s < 120 ? s + " seconds" : s / 60 + " minutes";
    }

    /** What the car has to be in, in one line, or "". Nobody is kept from anything by it. */
    String needs() {
        return ((test.engineOff ? "Key on, engine off. " : test.running ? "Engine running. " : "") + (test.standing || stands() ? Trial.MOVES : "")).trim();
    }

    /** Nobody has done this in a car with the launcher yet. */
    boolean untried() {
        return !test.tried;
    }

    static final String UNTRIED = "Not tried on a car yet. If you try it, tell me how it went.";

    /** Up to four readings that go with it: the switched part first. */
    List<Book.Value> watch(Book b) {
        List<Book.Value> l = new ArrayList<Book.Value>();
        for (String id : test.watch) add(l, b.value(id));
        for (String id : new String[]{test.computer.id.toLowerCase(java.util.Locale.US) + ".battery", "10.battery", "10.coolant"}) add(l, b.value(id));
        return l;
    }

    private static void add(List<Book.Value> l, Book.Value v) {
        if (v == null || l.size() >= 4 || l.contains(v) || AskList.not(v.ask) != null) return;
        // one battery is enough
        if (v.id.endsWith(".battery")) for (Book.Value x : l) if (x.id.endsWith(".battery")) return;
        l.add(v);
    }
}
