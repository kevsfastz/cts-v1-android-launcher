package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.Arrays;

/**
 * A step-by-step job in the car, as a page shows it: what to do now, what comes next, how much time is left, and why it stopped. One
 * at a time. Whatever it holds goes through Held: noted first, and given back whatever ends it.
 *
 * The steps, messages and waits are those of the Tech 2, read from its card on 12/25/2026; the words are ours. None of these jobs
 * was done in a car by the launcher yet: tried says so. What may go out is on JobList. Main thread only.
 */
abstract class Job {
    static final int WAITS = 1, WORKS = 2, DONE = 3, STOPPED = 4;
    private static final long LOOK_MS = 50L;
    static final String GO = "Continue", STOP = "Stop";
    private static final Handler h = new Handler(Looper.getMainLooper());
    /** the reader asks whether one is going on */
    private static volatile Job now;
    static Runnable onChange;

    /** what has to outlive the launcher: what a setting was before we changed it */
    interface Shelf {
        /** null = nothing was kept under this name */
        String get(String name);

        /** kept is called, on the main thread, once it is safe on the radio's storage, and not at all when it can't be stored */
        void put(String name, String value, Runnable kept);
    }

    static Shelf shelf;

    // ---------- for the page ----------

    final String name;
    /** WAITS: for the driver, choices are his buttons. WORKS: it does something. DONE, STOPPED: over */
    int state = WORKS;
    /** what to do now, or what happens; what comes after it, or "" */
    String todo = "", next = "";
    String[] choices = {};
    /** why it asks for the same once more, or why the last tap did not lead on: a whole sentence, or "" */
    String note = "";
    /** which part it is in, 1 to steps */
    int step = 1, steps = 1;
    /** how it went, or why it stopped, or "" */
    String said = "";
    /** somebody has done this in a car with the launcher */
    boolean tried;
    private long until, whole;

    Job(String name) {
        this.name = name;
    }

    /** What is left of the time this step takes, in ms, or -1 when it has none. */
    final long left() {
        return until == 0 ? -1 : Math.max(0, until - SystemClock.elapsedRealtime());
    }

    /** what it has switched on last, so that the page can say when the car has it back */
    private Held.Op last;

    final void keeps(Held.Op o) {
        if (o != null) last = o;
    }

    /** It had something switched on. */
    final boolean held() {
        return last != null;
    }

    /** Whether the car has that back, see Sender.given(). */
    final int given() {
        return Sender.given(last);
    }

    /** Which of its steps it is in, as the job counts them: the page has words of its own for each. */
    int at() {
        return 0;
    }

    /** How long this step takes in all, in ms, 0 when it has no time. */
    final long whole() {
        return whole;
    }

    /** The one that is going on, or the last one, or null. */
    static Job now() {
        return now;
    }

    /** The job behind a test of the book that is more than one button, by what it sends ("28 AE01850100000000"); null = Trial does it. */
    static Job forTest(String on) {
        Job j = ValveJob.of(on);
        if (j != null || on == null) return j;
        if (on.equals("10 3B6DFF")) return new OilJob();
        if (on.equals("10 AE104000000000") || on.equals("10 AE01000000000800")) return new CrankJob();
        return on.equals("86 AE01020200000000") ? new LearnJob() : null;
    }

    static boolean busy() {
        return now != null && now.state < DONE;
    }

    /** Begins it, or says why not in said: state is STOPPED then. */
    static Job begin(Job j) {
        if (busy()) {
            j.state = STOPPED;
            j.said = "First end this: " + now.name + ".";
            return j;
        }
        now = j;
        turning = false;
        Journal.note("job: " + j.name);
        String no = Sender.sendNot();
        if (no != null) j.over(no);
        else {
            j.first();
            h.removeCallbacks(look);
            if (busy()) h.postDelayed(look, LOOK_MS);
        }
        tell();
        return j;
    }

    /** One of the buttons in choices. */
    final void choose(int i) {
        if (this != now || state != WAITS || i < 0 || i >= choices.length) return;
        if (choices[i].equals(STOP)) stop("");
        else chosen(i);
        tell();
    }

    /**
     * The driver ends it, or something else does. What it holds is given back. A job that has changed half of something puts that back
     * first: it goes on for a second or two with that, and ends itself.
     */
    final void stop(String why) {
        if (state >= DONE) return;
        String said = why.isEmpty() ? "Stopped." : "Stopped: " + why + ".";
        if (!before(said)) {
            ended();
            over(said + leaves());
        }
        tell();
    }

    /** The key went off. A job that needs that itself goes on, everything else ends. */
    static void keyOff(String why) {
        if (busy() && !now.waitsForKey()) now.stop(why);
        else if (busy()) now.keyIsOff();
    }

    /**
     * Something of the car comes first now, like "stop the engine": whatever a job or a test has on is given back. Not the fans: they help
     * an engine that is too hot.
     */
    static void yield(String why) {
        Trial.stop(why);
        if (busy()) now.stop(why);
    }

    // ---------- for the jobs ----------

    abstract void first();

    void chosen(int i) {
    }

    /** twenty times a second, but not while it waits for an answer or for the storage */
    void tick(long time) {
    }

    /** twenty times a second, whatever it does or waits for: what has to be so all the time. Ends it when it is not. */
    void watch(long time) {
    }

    void heard(String bytes) {
    }

    /** It ends early: give back what it holds. */
    void ended() {
    }

    /** It is stopped, with these words, but something has to be undone first: true = it does that now, and ends itself. */
    boolean before(String stopped) {
        return false;
    }

    /** What stays in the car when it ends right now, a whole sentence with a space in front, or "". */
    String leaves() {
        return "";
    }

    boolean waitsForKey() {
        return false;
    }

    void keyIsOff() {
    }

    final void waits(String todo, String next, String... choices) {
        state = WAITS;
        this.todo = todo;
        this.next = next;
        this.choices = choices;
        note = "";
        until = 0;
        tell();
    }

    /** The same after something that did not lead on. */
    final void waitsStill(String note, String todo, String next, String... choices) {
        waits(todo, next, choices);
        this.note = note;
        tell();
    }

    /** ms: how long it takes, 0 = not known. */
    final void works(String todo, String next, long ms) {
        state = WORKS;
        this.todo = todo;
        this.next = next;
        note = "";
        choices = new String[]{};
        until = ms > 0 ? SystemClock.elapsedRealtime() + ms : 0;
        whole = ms;
        tell();
    }

    final boolean timeIsUp() {
        return until > 0 && SystemClock.elapsedRealtime() >= until;
    }

    final void done(String how) {
        finish(DONE, how);
    }

    /** It can't go on, a whole sentence says why. */
    final void over(String how) {
        finish(STOPPED, how);
    }

    private void finish(int state, String how) {
        this.state = state;
        said = how;
        todo = next = note = "";
        choices = new String[]{};
        until = 0;
        // what still waits in line does not go out any more
        if (wait != null) Sender.forget(wait.frame);
        wait = null;
        if (ordered != null) Sender.withdraw(ordered);
        ordered = null;
        if (looks != null) looks.stop();
        looks = null;
        turning = false;
        Journal.note("job: " + name + (state == DONE ? ": done. " : ": ") + how);
        tell();
    }

    /** One message, and what the computer says to it. */
    abstract static class Answer {
        abstract void yes(int[] data);

        /** it said no, or nothing: a whole sentence */
        abstract void no(String why);
    }

    private static final class Wait {
        String frame, computer;
        int service, number, tries;
        long until;
        boolean out;
        Answer answer;
    }

    private Wait wait;
    private static final long OUT_MS = 6000L, ANSWER_MS = 1200L;

    /** Says one thing and waits for the answer, up to three times. number: the byte that comes back after the service, -1 = none. */
    final void say(String frame, int number, Answer answer) {
        say(frame, number, 3, false, answer);
    }

    /** out: it was on the wire before, so what comes now may be the answer to that. */
    private void say(String frame, int number, int tries, boolean out, Answer answer) {
        Wait w = new Wait();
        w.out = out;
        w.frame = frame;
        w.computer = frame.substring(3, 5);
        w.service = Integer.parseInt(frame.substring(9, 11), 16);
        w.number = number;
        w.tries = tries;
        w.answer = answer;
        w.until = SystemClock.elapsedRealtime() + OUT_MS;
        wait = w;
        never = false;
        if (!Sender.job(frame)) {
            wait = null;
            String no = Sender.sendNot();
            answer.no(no != null ? no : "It could not be sent.");
        }
    }

    private static final int NOBODY = -2;

    /** Says one thing to everybody, which no computer answers. then: it is on the wire. When that fails it is over, with the reason. */
    final void tellAll(String frame, final Runnable then) {
        say(frame, NOBODY, 3, false, new Answer() {
            @Override
            void yes(int[] data) {
                then.run();
            }

            @Override
            void no(String why) {
                ended();
                over(why);
            }
        });
    }

    private Sender.Reply ordered;
    private long orderUntil;
    private static final long ORDER_MS = 10000L;

    /** Says one thing to the engine computer on its own network, see Sender. False: it could not be sent. reply hears something within ten seconds. */
    final boolean order(String frame, final Sender.Reply reply) {
        orderUntil = SystemClock.elapsedRealtime() + ORDER_MS;
        ordered = new Sender.Reply() {
            @Override
            public void said(java.util.List<int[]> answers, String trouble) {
                if (ordered != this) return;
                ordered = null;
                reply.said(answers, trouble);
            }
        };
        return Sender.engineOrder(frame, ordered);
    }

    /** What it waits for is not wanted any more. */
    final void drop() {
        if (wait != null) Sender.forget(wait.frame);
        wait = null;
        keepUntil = 0;
    }

    static void sentAll(String frame) {
        Wait w = now == null ? null : now.wait;
        if (w == null || !w.frame.equals(frame)) return;
        if (w.number == NOBODY) {
            now.wait = null;
            w.answer.yes(new int[0]);
            tell();
            return;
        }
        w.out = true;
        w.until = SystemClock.elapsedRealtime() + ANSWER_MS;
    }

    /** Main thread: the last gate did not let it through. why: a whole sentence. */
    static void notOut(String frame, String why) {
        Wait w = busy() ? now.wait : null;
        if (w == null || !w.frame.equals(frame)) return;
        now.wait = null;
        now.never = !w.out;
        w.answer.no(why);
        tell();
    }

    /** In an Answer's no(): the message did not go out, not even once, so the car has nothing of it. */
    final boolean never() {
        return never;
    }

    private boolean never;

    static void heardAll(String bytes) {
        if (!busy()) return;
        Wait w = now.wait;
        // before it was said nobody answers it: that is a late word to somebody else's question
        if (w != null && w.out && w.number != NOBODY && bytes.startsWith("6C F1 " + w.computer + " ")) {
            int[] f = Signals.bytes(bytes);
            if (f.length > 3 && f[3] == w.service + 0x40 && (w.number < 0 || (f.length > 4 && f[4] == w.number))) {
                now.wait = null;
                // it was said again already, and that one still waits in line
                Sender.forget(w.frame);
                w.answer.yes(Arrays.copyOfRange(f, w.number < 0 ? 4 : 5, f.length));
                tell();
                return;
            }
            if (f.length > 4 && f[3] == 0x7F && f[4] == w.service && f[f.length - 1] != 0x78) {
                now.wait = null;
                Sender.forget(w.frame);
                w.answer.no(AskList.why(f[f.length - 1]));
                tell();
                return;
            }
        }
        now.heard(bytes);
    }

    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            if (!busy()) return;
            Job j = now;
            long time = SystemClock.elapsedRealtime();
            String no = Sender.sendNot();
            // a check that is being made again is over in a moment, and what was held is over by itself
            if (no != null && !no.equals(Sender.NOT_READY) && !j.waitsForKey()) {
                j.ended();
                j.over(no + j.leaves());
                return;
            }
            // the car may begin to move, or the engine, while an answer or the storage is waited for
            j.watch(time);
            if (!busy() || j != now) return;
            Wait w = j.wait;
            if (j.keepUntil > 0) {
                if (time >= j.keepUntil) {
                    j.keepUntil = 0;
                    j.ended();
                    j.over("The radio's storage did not take what the car has now, so nothing was changed.");
                }
            } else if (w != null && time >= w.until) {
                Sender.forget(w.frame);
                j.wait = null;
                if (--w.tries > 0 && Sender.sendNot() == null) j.say(w.frame, w.number, w.tries, w.out, w.answer);
                else w.answer.no(Same.noAnswer());
            } else if (w == null) j.tick(time);
            if (busy() && j.ordered != null && time >= j.orderUntil) {
                Sender.withdraw(j.ordered);
                j.ordered.said(new java.util.ArrayList<int[]>(), "the engine computer does not answer");
            }
            if (busy()) h.postDelayed(this, LOOK_MS);
        }
    };

    static void tell() {
        if (onChange != null) onChange.run();
    }

    private static final long KEEP_MS = 5000L;
    private long keepUntil;

    /** What the car has now goes on the shelf, and only when it is safe there it goes on. */
    final void keep(String name, String value, final Runnable then) {
        if (shelf == null) {
            over("What the car has now can't be kept on the radio, so nothing was changed.");
            return;
        }
        works("Keeping what the car has now.", next, 0);
        keepUntil = SystemClock.elapsedRealtime() + KEEP_MS;
        shelf.put(name, value, new Runnable() {
            @Override
            public void run() {
                if (now != Job.this || state != WORKS || keepUntil == 0) return;
                keepUntil = 0;
                then.run();
                tell();
            }
        });
    }

    /** Before a single message of it takes control of a computer: noted for the next start of the launcher first, see Sender.takes(). */
    final void takes(String off, final Runnable then) {
        keepUntil = SystemClock.elapsedRealtime() + KEEP_MS;
        Sender.takes(off, new Runnable() {
            @Override
            public void run() {
                if (now != Job.this || state != WORKS || keepUntil == 0) return;
                keepUntil = 0;
                then.run();
                tell();
            }
        });
    }

    // ---------- does the car stand still? ----------

    private Asks.Sub looks;
    private static volatile boolean turning;
    private long wheelsAt;
    private static final long WHEELS_MS = 2000L;
    static final String BLIND = "the brake computer does not say any more how fast the wheels turn";

    /** Any thread: while a job looks at them, more than one wheel turns the way a moving car turns them. */
    static boolean wheelsTurn() {
        return turning;
    }

    /** From now on until the job is over the wheels are looked at, three times a second. */
    final void lookAtWheels() {
        if (looks != null) return;
        wheelsAt = 0;
        looks = Asks.job(new String[]{"28 2A0120"}, 300, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] data, long at) {
                if (data.length < 4) return;
                wheelsAt = at;
                turning = turns(data);
            }

            @Override
            public void no(String ask, String why) {
            }
        });
    }

    /** As the Tech 2 looks at it: both front wheels, one in front and one in the back, or any three. One alone is a wheel in the air. */
    static boolean turns(int[] w) {
        boolean lf = w[0] > 0, rf = w[1] > 0, lr = w[2] > 0, rr = w[3] > 0;
        return (lf && rf) || ((lf || rf) && (lr || rr));
    }

    /** The brake computer has said within the last two seconds how fast the wheels turn. */
    final boolean wheelsKnown(long time) {
        return wheelsAt > 0 && time - wheelsAt < WHEELS_MS;
    }

    private long rpmAskedAt;
    private static final long RPM_ASK_MS = 700L;

    /**
     * What the engine computer has said since then about its speed, not a number while it has not: with the engine off it says nothing by
     * itself, so it is asked. As often as wanted.
     */
    final double rpmSince(long then, long time) {
        CarState car = CarLink.state();
        double rpm = car == null ? Double.NaN : car.rpmSince(then);
        if (Double.isNaN(rpm) && time - rpmAskedAt >= RPM_ASK_MS && Sender.question(Sender.RPM)) rpmAskedAt = time;
        return rpm;
    }

    /** Why this can't be done with a car that may move, a whole sentence, or null: only when everybody says that it stands. */
    static String standsNot() {
        return Sender.rolls() ? Trial.MOVES : CarLink.stands() <= 0 ? "The car hasn't said yet that it stands still. Wait a moment." : null;
    }
}
