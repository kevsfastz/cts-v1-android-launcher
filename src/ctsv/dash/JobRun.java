package ctsv.dash;

import android.os.SystemClock;

/**
 * One of the car's step-by-step jobs as its page shows it: a few large words for what to do now, one line how, what comes next, and how
 * much time is left. The steps themselves, what is sent and what ends them are up to Job and the classes under it. With demo data on it
 * is only played, and nothing goes to the car. Main thread only, no Android in here.
 */
final class JobRun {
    enum Kind {
        BLEED("28", null, "Brake bleed", "Bleeds the ABS unit too, one wheel after the other", "brakes flush fluid bleeder abs"),
        PEDAL("28", null, "Brake pedal position", "Teaches where the pedal rests, after a new pedal sensor", "bpp sensor calibration brake lights"),
        STEER("28", null, "Steering sensor check", "Shows what the sensor says from one end to the other", "steering angle wheel position sensor"),
        OIL("10", "10.do.oil_reset", "Oil life reset", "Back to 100%, after an oil change", "engine oil change"),
        CRANK("10", "10.do.crank_learn", "Crank relearn", "After a new crank sensor, crank or engine computer", "crankshaft position variation learn case ckp"),
        FOBS("86", null, "Program key fobs", "Up to four. The car forgets all others", "remote keyless entry transmitter"),
        TEACH("86", "86.do.learn", "Teach new tire sensors", "After new sensors or new wheels, one wheel after the other", "tpms tpm pressure learn"),
        ROTATE("86", null, "I rotated my tires", "Tell the car which wheel went where", "rotation tpms tpm sensor pressure"),
        TRACTION("28", null, "Traction control test", "Runs the ABS pump and the traction valves for 25 seconds", "tcs asr abs pump valves wheel spin"),
        SELF_TEST("28", null, "ABS self test", "The brake computer tries its pump and its valves, as at every start", "brakes automated test pump"),
        SPEED("10", null, "Hold the engine speed", "700 to 1,900 rpm, for up to 30 seconds", "engine rpm idle speed control"),
        TIMING("10", null, "Take out timing", "The spark comes 1 to 10 degrees later, for a minute at most", "spark retard advance knock ignition");

        /** test: the one in the book this stands for */
        final String computer, test, name, does, words;
        /** the short name in a row with the others */
        String brief = "";

        static {
            BLEED.brief = "brake bleed";
            PEDAL.brief = "brake pedal";
            STEER.brief = "steering sensor";
            OIL.brief = "oil life";
            CRANK.brief = "crank relearn";
            FOBS.brief = "key fobs";
            TEACH.brief = "new tire sensors";
            ROTATE.brief = "tire rotation";
            TRACTION.brief = "traction control";
            SELF_TEST.brief = "ABS self test";
            SPEED.brief = "engine speed";
            TIMING.brief = "timing";
        }

        Kind(String computer, String test, String name, String does, String words) {
            this.computer = computer;
            this.test = test;
            this.name = name;
            this.does = does;
            this.words = words;
        }

        /** A car of this year has it. */
        boolean here(int year) {
            return this != TIMING || year >= 2006;
        }

        /** It has a level that goes up and down while it runs. */
        boolean level() {
            return this == SPEED || this == TIMING;
        }
    }

    static final int BEFORE = 0, WORK = 1, DONE = 2, STOPPED = 3;

    /** What the page says now. */
    static final class Words {
        String big = "", line = "", next = "", then = "";
        String[] buttons = {};
        /** the bar: what is left of how much, in ms; left under 0 = there is none */
        long left = -1, whole;
    }

    final Kind kind;
    private Job job;
    private Play play;
    /** what this page has said before the start is not asked a second time */
    private boolean skipped;
    private long readyAt;
    /** it was begun on this page */
    private boolean began;
    /** the reset of the oil life stands in the service log */
    private boolean logged;

    JobRun(Kind kind) {
        this.kind = kind;
        // the radio's screen was gone in between, with the key, and the job waits for exactly that. Its second step goes by itself
        if (kind == Kind.PEDAL && Job.now() instanceof PedalJob && Job.now() != closed) job = Job.now();
    }

    /** he has seen how this one ended */
    private static Job closed;

    /** The brake pedal job goes on, or is over, after the key was off, and its page is not there: the launcher opens it again. */
    static boolean wantsBack() {
        Job j = Job.now();
        return j instanceof PedalJob && j != closed && (j.at() == PedalJob.ON || j.at() == PedalJob.SECOND);
    }

    /** What has to be so before it begins, one line each. */
    String[] before() {
        switch (kind) {
            case BLEED:
                return new String[]{"A helper to pump the brake pedal", "Battery fully charged, key on, engine off", "Brakes bled the normal way first. This does the ABS unit", "Pressure bleeder on the reservoir", "Foot off the brake pedal", "Right rear bleed screw open"};
            case PEDAL:
                return new String[]{"Key on, engine off", "Foot off the brake pedal until it is done"};
            case STEER:
                return new String[]{"Parking brake set", "Engine running"};
            case CRANK:
                return new String[]{"Wheels blocked, parking brake set", "Out of gear, foot on the brake", "Engine warm and idling", "A/C off", "No trouble codes in the engine"};
            case FOBS:
                return new String[]{"Bring every fob. Any fob you skip stops working", "Key on, engine off"};
            case TEACH:
                return new String[]{"Key on, engine off", "All four tires near their normal pressure", "A way to let air out, or a sensor tool"};
            case TRACTION:
                return new String[]{"Rear wheels off the ground, car on jack stands", "Key on, engine off", "Hands away from the wheels", "Battery fully charged"};
            case SELF_TEST:
                return new String[]{"Key on, engine off", "Foot off the brake pedal"};
            case SPEED:
            case TIMING:
                return new String[]{"Parking brake on, rear wheels blocked", "Out of gear", "Engine warm and idling", "Outside, never in a garage"};
            default:
                return new String[]{};
        }
    }

    /** The line under the title before it begins. */
    String about() {
        switch (kind) {
            case BLEED:
                return "About 4 minutes, one wheel after the other. Not done in a car with the launcher yet: tell me how it went.";
            case PEDAL:
                return "Two steps. In between the key goes off and on.";
            case STEER:
                return "It only looks. Nothing is changed.";
            case CRANK:
                return "The engine computer learns its crank sensor. You rev the engine once.";
            case FOBS:
                return "15 to 30 seconds for each fob.";
            case TEACH:
                return "One wheel after the other, starting at the left front.";
            case TRACTION:
                return "The pump and four valves run for 25 seconds. It is loud.";
            case SELF_TEST:
                return "About ten seconds. You hear the pump and the valves.";
            case SPEED:
                return "Starts at 1,000 rpm. Then faster or slower, 100 rpm each.";
            case TIMING:
                return "Starts with 1 degree. The engine gets a little rougher and slower.";
            default:
                return kind.does + ".";
        }
    }

    /** These hold something in the brakes or have the engine: they need a car that stands. So do the valve tests. */
    boolean stands() {
        return kind == Kind.BLEED || kind == Kind.TRACTION || kind == Kind.SELF_TEST || kind.level();
    }

    /** What can happen, "" = nothing; then one tap starts it. */
    String care() {
        return Care.of(kind);
    }

    private final Care.Twice twice = new Care.Twice();

    /** "Start": with a warning only at the second tap. */
    void tap() {
        if (state() == WORK || moves() != null || !twice.tap(care())) return;
        begin();
    }

    /** The first of the two taps was there. */
    boolean asks() {
        return twice.waits();
    }

    /** How long the second one still counts, 1 to 0. */
    float sure() {
        return twice.left();
    }

    /** Why it can't begin now because the car moves, or null. */
    String moves() {
        if (!stands()) return null;
        if (Car.demoNow()) return Car.moving() ? Trial.MOVES : null;
        return Sender.sendNot() != null ? null : Job.standsNot();
    }

    private Job made() {
        switch (kind) {
            case BLEED:
                return new BleedJob();
            case PEDAL:
                return new PedalJob();
            case STEER:
                return new SteerJob();
            case OIL:
                return new OilJob();
            case CRANK:
                return new CrankJob();
            case FOBS:
                return new FobJob();
            case TEACH:
                return new LearnJob();
            case TRACTION:
                return new TractionJob();
            case SELF_TEST:
                return new SelfTestJob();
            case SPEED:
                return LevelJob.speed();
            case TIMING:
                return LevelJob.spark();
            default:
                return null;
        }
    }

    void begin() {
        begin(null);
    }

    /** other: another job of the same kind, like the one that puts the oil life back. */
    void begin(Job other) {
        if (state() == WORK) return;
        skipped = logged = false;
        readyAt = 0;
        began = true;
        if (Car.demoNow()) {
            job = null;
            play = new Play(kind);
            return;
        }
        play = null;
        Job j = other != null ? other : made();
        if (j == null) return;
        // right after the key the car can't be asked for a few seconds: that is no reason to give up
        String no = Sender.sendNot();
        if (Sender.NOT_READY.equals(no) || Sender.SLEEPS.equals(no)) {
            job = null;
            soon = j;
            soonAt = SystemClock.elapsedRealtime();
        } else begins(j);
    }

    /** what begins as soon as the car can be asked; so long it waits for that */
    private Job soon;
    private long soonAt;
    static final long SOON_MS = 5000L;
    private static final long LATE_MS = 1000L;

    /** It was tapped, and only the car is not there yet. */
    boolean soon() {
        return soon != null;
    }

    private void begins(Job j) {
        soon = null;
        given.on();
        job = Job.begin(j);
        // its first page is what stood here before the start
        if (job.state == Job.WAITS && (kind == Kind.BLEED || kind == Kind.PEDAL || kind == Kind.TRACTION || kind == Kind.SELF_TEST)) job.choose(0);
    }

    int state() {
        if (play != null) return play.over ? play.ended.isEmpty() ? DONE : STOPPED : WORK;
        if (soon != null) return WORK;
        return job == null ? BEFORE : job.state == Job.DONE ? DONE : job.state == Job.STOPPED ? STOPPED : WORK;
    }

    /** Which part of it, 1 to steps(). */
    int step() {
        return play != null ? play.step() : job == null ? 1 : job.step;
    }

    int steps() {
        return play != null ? play.steps : job == null ? 1 : job.steps;
    }

    Job job() {
        return job;
    }

    private int at() {
        return play != null ? play.at() : job.at();
    }

    private boolean waits() {
        return play != null ? play.waits() : job.state == Job.WAITS;
    }

    void choose(int i) {
        if (play != null) play.choose(i);
        else if (job != null) job.choose(i);
        look();
    }

    /** The driver ends it. */
    void stop() {
        end("");
    }

    private void end(String why) {
        if (play != null) {
            if (!play.over) play.end(why.isEmpty() ? "Stopped." : "Stopped: " + why + ".");
        } else if (soon != null) soon = null;
        else if (job != null) job.stop(why);
    }

    /** the end of it stood on the screen */
    private boolean seen;

    /**
     * The page is left, or something more important came up: what it holds is given back. front: not by him, and not to another page of
     * the same kind. The radio itself goes to its home page when the key goes off.
     */
    void left(String why, boolean front) {
        twice.off();
        if (job != null && state() != WORK && seen) closed = job;
        if (state() != WORK) return;
        // the radio goes dark with the key, or goes to its home page, and this job waits for exactly that. It holds nothing meanwhile
        if (job != null && front && job instanceof PedalJob && (job.waitsForKey() || job.at() == PedalJob.SECOND)) return;
        end(why);
    }

    /** It never began, because the car could not be asked: then it can be tried once more. */
    boolean again() {
        return play == null && job != null && state() == STOPPED && Said.why(job.said);
    }

    /** Back to what stands there before the start. */
    void anew() {
        if (state() == WORK) return;
        if (job != null) closed = job;
        job = null;
        play = null;
        look();
    }

    private final Said.Watch told = new Said.Watch(), late = new Said.Watch();

    /** What came of it belongs to this start of the car. Not where he still has something to do about it: a screw to close, air to put back. */
    private boolean old() {
        boolean other = told.otherKey(play == null && soon == null && job != null && job.state >= Job.DONE ? job.said + " " : "");
        return again() ? other || Said.over(job.said) : other && kind != Kind.BLEED && kind != Kind.TEACH && (state() == DONE ? kind == Kind.CRANK || kind == Kind.OIL : left().isEmpty());
    }

    /** The car has not said that it has everything back. "After 5 seconds" is no news any more a few minutes later. */
    private String unsaid() {
        String s = job != null && job.held() && given() == Held.UNSAID ? UNSAID : "";
        return late.over(s) ? "" : s;
    }

    /** As often as wanted. */
    void look() {
        if (soon != null) {
            long waited = SystemClock.elapsedRealtime() - soonAt;
            boolean can = Sender.sendNot() == null;
            // nobody has looked here meanwhile, the radio slept or another app was in front: what was tapped before that does not begin any more
            if (Car.demoNow() || (can && waited > SOON_MS + LATE_MS)) soon = null;
            else if (can || waited >= SOON_MS) begins(soon);
        }
        if (old()) anew();
        // this one only reads until somebody taps: it begins by itself
        if (kind == Kind.OIL && state() == BEFORE && began) begin();
        seen = job != null && job.state >= Job.DONE;
        if (play != null) {
            play.look();
            // what was only played is no result of the car that is there now
            if (!Car.demoNow()) {
                if (play.over && play.ended.isEmpty()) play = null;
                else if (!play.over) play.end("Demo data went off.");
            }
        }
        if (kind == Kind.OIL && job != null) {
            // what the car has now is news for the log as well: it goes by the jump
            if (job.state == Job.WAITS) ServiceLog.oilLife(((OilJob) job).has());
            else if (job.state == Job.DONE && !logged) {
                logged = true;
                log((OilJob) job);
            }
        }
        if (job != null && state() == WORK && job.state == Job.WAITS && !skipped) {
            // what these two say here stood on the page before the start
            if (kind == Kind.FOBS && job.at() == FobJob.TEXT) skip();
            else if (kind == Kind.CRANK && job.at() == CrankJob.READY || kind.level() && job.at() == LevelJob.READY) {
                long now = SystemClock.elapsedRealtime();
                if (readyAt == 0) readyAt = now;
                // an engine that does not run yet is started first, and then he says so himself
                if (kind.level() ? ((LevelJob) job).runs() : ((CrankJob) job).runs()) skip();
                else if (now - readyAt >= RUNS_MS) skipped = true;
            }
        }
    }

    /** The engine computer has said it itself. The log hears of most resets anyway; one from 95 % and more it only believes when told. */
    private static void log(OilJob j) {
        if (j.back) return;
        if (j.has() > 94) ServiceLog.oilReset();
        ServiceLog.oilLife(100);
    }

    private static final long RUNS_MS = 2500L;

    private void skip() {
        skipped = true;
        job.choose(0);
    }

    /** Why it asks for the same once more, or why the last tap did not lead on, or "". */
    String note() {
        return job == null || state() != WORK ? "" : job.note;
    }

    /** What it had switched on is not back with the car yet; and the car has not said that it is. */
    private int given() {
        return given.now(job.given());
    }

    private final Given given = new Given();

    static final String UNSAID = "The car has not said yet that everything is off. It lets go by itself after 5 seconds.";

    /** "The car has it, next wheel". wheel: the one the page shows. The car may have heard that one itself in the same moment. */
    void next(int wheel) {
        if (play != null) {
            if (!play.over && Tires.LEARNED[play.step() - 1] == wheel) play.next();
        } else if (job instanceof LearnJob && ((LearnJob) job).wheel() == wheel) ((LearnJob) job).next();
        look();
    }

    /** The number of before the reset can go back now; once it has there is nothing more to put back. */
    boolean undo() {
        return state() == DONE && job instanceof OilJob && !((OilJob) job).back && OilJob.kept();
    }

    /** Why it stopped, or how it went. */
    String said() {
        return play != null ? play.ended : job == null ? "" : job.said;
    }

    private static final String[] WHERE = {"right rear", "left rear", "left front", "right front"};
    /** the same four as places on the car: left front, right front, left rear, right rear */
    static final int[] BLED = {3, 2, 0, 1};

    Words words() {
        Words w = new Words();
        if (state() == BEFORE) return w;
        if (soon != null) {
            w.big = "One moment";
            w.line = "The car can't be asked yet. It begins as soon as it can.";
            return w;
        }
        if (state() == DONE) {
            done(w);
            // it went well, and still the car may not have said yet that it has everything back
            int back = job != null && job.held() ? given() : Held.GIVEN;
            if (back == Held.GIVING) {
                w.big = "One moment";
                w.line = "Switching everything off...";
            } else if (back == Held.UNSAID) w.line = (unsaid() + " " + w.line).trim();
            return w;
        }
        if (state() == STOPPED) {
            w.big = "The job was stopped";
            w.line = said();
            // the word for it stands large already
            if (w.line.startsWith("Stopped: ")) w.line = Character.toUpperCase(w.line.charAt(9)) + w.line.substring(10);
            else if (w.line.equals("Stopped.")) w.line = "";
            else w.big = "It did not work";
            if (w.line.length() > 0 && !w.line.endsWith(".")) w.line += ".";
            if (job != null && job.held()) w.line = (w.line + " " + (given() == Held.GIVING ? "Switching everything off..." : given() == Held.UNSAID ? unsaid() : "Everything is off again.")).trim();
            else if (w.line.isEmpty()) w.line = half() ? "" : play != null && play.i > 0 ? "Everything is off again." : "Nothing was changed.";
            w.line = (w.line + left()).trim();
            return w;
        }
        w.left = play != null ? play.left() : job.left();
        w.whole = Math.max(1, play != null ? play.whole() : job.whole());
        switch (kind) {
            case BLEED:
                bleed(w, at(), Math.max(0, Math.min(3, step() - 1)));
                break;
            case PEDAL:
                pedal(w, at());
                break;
            case STEER:
                w.big = at() == 0 ? "Turn the wheel all the way left" : "Now slowly all the way right";
                w.line = play != null ? "2.41 V and 2.58 V, 12 degrees" : job.next.isEmpty() ? "Nothing came from the sensor yet." : job.next;
                w.next = at() == 0 ? "All the way to the right" : "Then you see both ends";
                w.buttons = new String[]{at() == 0 ? "Next" : "Done"};
                break;
            case OIL:
                oil(w);
                break;
            case CRANK:
                crank(w, at());
                break;
            case FOBS:
                fobs(w, at());
                break;
            case TRACTION:
                traction(w, at());
                break;
            case SELF_TEST:
                selfTest(w, at());
                break;
            case SPEED:
            case TIMING:
                level(w, at());
                break;
            default:
        }
        if (!waits()) w.buttons = new String[]{};
        return w;
    }

    /** Part of it is in the car already: the first step of the brake pedal, or an oil life that nobody has read again. */
    private boolean half() {
        if (kind == Kind.PEDAL) return at() == PedalJob.OFF || at() == PedalJob.ON || at() == PedalJob.SECOND;
        // "Not saved: ..." and "It was written, but ..." say themselves what is in the car
        return kind == Kind.OIL && step() == 3 && !said().startsWith("Not ") && !said().startsWith("It ");
    }

    /** What he has to do himself after it was stopped in the middle. */
    private String left() {
        if (kind == Kind.BLEED) return " Close the bleed screw that is open.";
        if (half()) return kind == Kind.OIL ? " It may be written already. Open this page again to see." : " Only the first step was done. Do both again from the start.";
        return kind == Kind.FOBS && at() >= FobJob.FOB ? " Only the fobs taught just now may work. Try every fob, or teach all of them again." : "";
    }

    private void bleed(Words w, int at, int wheel) {
        String here = WHERE[wheel], after = wheel < 3 ? WHERE[wheel + 1] : "";
        String open = after.isEmpty() ? "Then it is done" : "Then open the " + after + " bleed screw";
        switch (at) {
            case BleedJob.CHECK:
                w.big = "Checking the brakes";
                w.line = "The wheels, and whether there are trouble codes.";
                w.next = "Pump the brake pedal";
                w.then = "Then let go of the pedal";
                break;
            case BleedJob.SETTLE:
                w.big = "Get ready";
                w.line = "In a moment somebody has to pump the brake pedal.";
                w.next = "Pump the brake pedal";
                w.then = "Then let go of the pedal";
                w.left = -1;
                break;
            case BleedJob.PEDAL:
                w.big = "Pump the brake pedal";
                w.line = "Again and again, and keep on. Tap when you do.";
                w.buttons = new String[]{"I'm pumping"};
                w.next = "Let go of the pedal";
                w.then = "Then close the " + here + " bleed screw";
                break;
            case BleedJob.PUMP:
                w.big = "Pump the brake pedal";
                w.line = "Keep pumping until the bar is empty.";
                w.next = "Let go of the pedal";
                w.then = "Then close the " + here + " bleed screw";
                break;
            case BleedJob.AFTER:
                w.big = "Pump the brake pedal";
                w.line = "One moment more.";
                w.next = "Let go of the pedal";
                w.then = "Then close the " + here + " bleed screw";
                w.left = -1;
                break;
            case BleedJob.RELEASE:
                w.big = "Let go of the pedal";
                w.line = "Foot off the pedal, and leave it off.";
                w.buttons = new String[]{"Done"};
                w.next = "Close the " + here + " bleed screw";
                w.then = open;
                break;
            case BleedJob.REST:
                w.big = "Wait a moment";
                w.line = "Foot off the pedal. The brake computer finishes this wheel.";
                w.next = "Close the " + here + " bleed screw";
                w.then = open;
                break;
            default:
                w.big = "Close the " + here + " bleed screw";
                w.line = "Check bleeder and fluid. " + open + ".";
                w.buttons = new String[]{"Done"};
                w.next = "Get ready to pump again";
                w.then = "At the " + after + " wheel";
        }
    }

    private void pedal(Words w, int at) {
        if (at == PedalJob.OFF) {
            w.big = "Turn the key off";
            w.line = "Leave it off for 10 seconds. Foot off the brake pedal.";
            w.next = "Turn the key on again";
            w.then = "Engine off, foot off the pedal";
        } else if (at == PedalJob.ON) {
            w.big = "Key on after 10 seconds";
            w.line = "Engine off, foot off the brake pedal.";
            w.next = "The second step goes by itself";
        } else {
            w.big = at == PedalJob.SECOND ? "The second step" : "The first step";
            w.line = "The brake computer looks where the pedal rests.";
            w.next = at == PedalJob.SECOND ? "Then it is done" : "Turn the key off for 10 seconds";
        }
    }

    private void oil(Words w) {
        int has = play != null ? 62 : ((OilJob) job).has();
        if (!waits()) {
            w.big = "One moment";
            w.line = step() == 1 ? "Reading the oil life." : "Writing it, and reading it again.";
            w.left = -1;
            return;
        }
        w.big = "The oil life is " + has + "%";
        w.line = job != null && ((OilJob) job).back ? "This is the number of before the last reset." : "Reset it only after an oil change.";
        w.buttons = new String[]{job != null ? job.choices[0] : "Set it to 100%"};
    }

    private void crank(Words w, int at) {
        if (at == CrankJob.REV && waits()) {
            w.big = play != null ? "Now you would give full throttle" : "Full throttle, all the way down";
            // nothing holds the engine back when nothing was sent
            w.line = play != null ? "Only demo data: leave the gas pedal alone. Nothing was sent to the car." : "The engine stops revving by itself. Let go of the pedal the moment it does.";
            w.next = "The engine idles again";
            w.then = "Then it is done";
            w.buttons = new String[]{"Done"};
        } else if (at == CrankJob.READY && (play != null || skipped)) {
            w.big = "Start the engine";
            w.line = "Warm, idling, A/C off. Foot on the brake, out of gear. Then tap.";
            w.next = "Full throttle, all the way down";
            w.then = "Until the engine stops revving by itself";
            w.buttons = new String[]{"Next"};
        } else {
            w.big = "Checking the engine";
            w.line = at == CrankJob.REV ? "Switching the relearn on." : "Which one it is, and whether it has trouble codes.";
            w.next = "Full throttle, all the way down";
            w.left = -1;
        }
    }

    private void fobs(Words w, int at) {
        int n = step(), of = steps();
        switch (at) {
            case FobJob.COUNT:
                w.big = "How many key fobs?";
                w.line = "Only these fobs will work.";
                w.buttons = new String[]{"1", "2", "3", "4"};
                break;
            case FobJob.FOB:
                w.big = "Hold LOCK and UNLOCK";
                w.line = "Both together, on fob " + n + " of " + of + ", until this goes on.";
                w.next = n < of ? "Fob " + (n + 1) : "Then it is done";
                break;
            case FobJob.GOOD:
                w.big = "Fob " + n + " is learned";
                w.line = "The car has taken it.";
                w.next = n < of ? "Fob " + (n + 1) : "Then it is done";
                w.left = -1;
                break;
            case FobJob.NEXT:
                w.big = "Take fob " + (n + 1);
                w.line = "Tap, then hold LOCK and UNLOCK on it.";
                w.buttons = new String[]{"Next"};
                break;
            case FobJob.AGAIN:
                // the car says it once, and that word can get lost
                w.big = "Nothing heard from fob " + n;
                w.line = "It may be learned all the same. Hold both buttons together once more, close to the car.";
                w.buttons = new String[]{"Try again"};
                break;
            default:
                w.big = "One moment";
                w.line = "The car is getting ready.";
                w.next = "Hold LOCK and UNLOCK on fob 1";
        }
    }

    private void traction(Words w, int at) {
        w.next = "Looking for trouble codes";
        if (at == TractionJob.RUNS) {
            w.big = "The pump and the valves run";
            w.line = "Hands away from the wheels. They go off by themselves.";
        } else {
            w.left = -1;
            w.big = step() == 1 ? "Checking the brakes" : "Looking for trouble codes";
            w.line = step() == 1 ? "The wheels, the relay, and whether there are trouble codes." : "The pump and the valves are off.";
            w.next = step() == 1 ? "The pump and the valves run for 25 seconds" : "Then it is done";
        }
    }

    private void selfTest(Words w, int at) {
        w.left = at == SelfTestJob.TEST ? w.left : -1;
        w.next = step() == 1 ? "It tries its pump and its valves" : "Then it is done";
        if (at == SelfTestJob.PEDAL) {
            w.big = "Foot off the brake pedal";
            w.line = "Then it begins by itself.";
        } else if (at == SelfTestJob.TEST) {
            w.big = "It tries its pump and its valves";
            w.line = "You can hear it. The RPM needle may jump for a moment.";
            w.next = "Looking for trouble codes";
        } else {
            w.big = step() == 1 ? "Checking the brakes" : "Looking for trouble codes";
            w.line = step() == 1 ? "The wheels, the relay, and whether there are trouble codes." : "The brake computer says what it found.";
        }
    }

    private void level(Words w, int at) {
        boolean speed = kind == Kind.SPEED;
        int level = play != null ? play.level : ((LevelJob) job).level();
        if (at == LevelJob.ON) {
            double rpm = play != null ? speed ? level + 10 : 780 - 8 * level : ((LevelJob) job).rpm();
            String turns = Double.isNaN(rpm) ? "The engine speed is not known." : String.format(java.util.Locale.US, "The engine turns %,.0f rpm now.", Math.round(rpm / 10) * 10.0);
            w.big = speed ? String.format(java.util.Locale.US, "Held at %,d rpm", level) : "Spark " + level + (level == 1 ? " degree" : " degrees") + " later";
            w.line = turns;
            w.buttons = speed ? new String[]{"Faster", "Slower"} : new String[]{"1° more", "1° less"};
            w.next = speed ? "The engine idles by itself again" : "The timing is back to normal";
        } else if (at == LevelJob.READY && (play != null || skipped)) {
            w.left = -1;
            w.big = "Let the engine idle";
            w.line = "Warm, out of gear, parking brake on. Then tap.";
            w.next = speed ? "It is held at 1,000 rpm" : "The spark comes 1 degree later";
            w.buttons = new String[]{"Next"};
        } else {
            w.left = -1;
            w.big = "Checking the engine";
            w.line = "Which one it is, and whether it runs.";
            w.next = speed ? "It is held at 1,000 rpm" : "The spark comes 1 degree later";
        }
    }

    private void done(Words w) {
        String said = play != null ? "" : job.said;
        switch (kind) {
            case BLEED:
                w.big = "All four wheels are done";
                w.line = "Close the right front bleed screw and take the bleeder off. Check the fluid and the pedal before you drive.";
                break;
            case PEDAL:
                w.big = "Both steps are done";
                w.line = "Read the codes of the brakes, and see that the brake lights go on and off with the pedal.";
                break;
            case STEER:
                w.big = "From one end to the other";
                w.line = play != null ? "One voltage went from 0.42 to 4.51 V, the other from 4.55 to 0.46 V, the angle from -540 to 540 degrees." : said;
                break;
            case OIL:
                w.big = play != null ? "The oil life is 100%" : said.replace(" now.", "").replaceAll("\\.$", "");
                w.line = "The engine computer confirmed it.";
                break;
            case CRANK:
                w.big = "Now turn the key off";
                w.line = play != null ? "The engine went up to 4,900 rpm. Leave the key off for 10 seconds and start again. If code P0315 doesn't come back, it worked." : said;
                break;
            case FOBS:
                w.big = steps() == 1 ? "This fob is learned" : "All " + steps() + " fobs are learned";
                w.line = "The car knows no others now. Try each one.";
                break;
            case TRACTION:
                w.big = "It ran for 25 seconds";
                w.line = "The brake computer refused nothing, and it has no trouble code now. A Tech 2 looks at no more than that either.";
                break;
            case SELF_TEST:
                w.big = "Nothing wrong was found";
                w.line = "The brake computer has tried its pump and its valves.";
                break;
            case SPEED:
                w.big = "The engine idles by itself again";
                w.line = "The engine computer allows this once a minute.";
                break;
            case TIMING:
                w.big = "The timing is back to normal";
                w.line = "Let the engine idle for a while before you do it again.";
                break;
            default:
                w.big = "Done";
                w.line = said;
        }
    }

    // ---------- played, for demo data ----------

    /** The same steps with their real times, without a car. */
    static final class Play {
        /** step, part, how long until the next one (0 = until he taps), what the bar begins with */
        private final java.util.ArrayList<int[]> script = new java.util.ArrayList<int[]>();
        private int i;
        private long since = SystemClock.elapsedRealtime();
        int steps = 1;
        boolean over;
        String ended = "";
        /** in rpm or in degrees */
        int level;
        private final Kind kind;

        Play(Kind kind) {
            this.kind = kind;
            switch (kind) {
                case BLEED:
                    steps = 4;
                    add(BleedJob.CHECK, 1, 1500, 0);
                    for (int w = 1; w <= 4; w++) {
                        add(BleedJob.SETTLE, w, 8000, 8000);
                        add(BleedJob.PEDAL, w, 0, 0);
                        add(BleedJob.PUMP, w, 24000, 24000);
                        add(BleedJob.AFTER, w, 1000, 1000);
                        add(BleedJob.RELEASE, w, 0, 0);
                        add(BleedJob.REST, w, 10000, 10000);
                        if (w < 4) add(BleedJob.SCREWS, w, 0, 0);
                    }
                    break;
                case PEDAL:
                    steps = 3;
                    add(PedalJob.FIRST, 1, 2000, 0);
                    add(PedalJob.OFF, 2, 6000, 0);
                    add(PedalJob.ON, 2, 6000, 0);
                    add(PedalJob.SECOND, 3, 2000, 0);
                    break;
                case STEER:
                    steps = 2;
                    add(0, 1, 0, 0);
                    add(1, 2, 0, 0);
                    break;
                case OIL:
                    steps = 3;
                    add(0, 1, 800, 0);
                    add(0, 2, 0, 0);
                    add(0, 3, 1200, 0);
                    break;
                case CRANK:
                    steps = 3;
                    add(CrankJob.CODES, 1, 1500, 0);
                    add(CrankJob.READY, 2, 0, 0);
                    add(CrankJob.REV, 3, 0, 0);
                    break;
                case FOBS:
                    add(FobJob.COUNT, 1, 0, 0);
                    break;
                case TRACTION:
                    steps = 2;
                    add(0, 1, 2000, 0);
                    add(TractionJob.RUNS, 2, (int) TractionJob.ON_MS, (int) TractionJob.ON_MS);
                    add(0, 2, 800, 0);
                    break;
                case SELF_TEST:
                    steps = 2;
                    add(0, 1, 2000, 0);
                    add(SelfTestJob.PEDAL, 1, 2000, 0);
                    add(SelfTestJob.TEST, 2, 7000, 7000);
                    add(0, 2, 800, 0);
                    break;
                case SPEED:
                case TIMING:
                    steps = 2;
                    level = kind == Kind.SPEED ? 1000 : 1;
                    add(LevelJob.FIND, 1, 1500, 0);
                    int most = (int) (kind == Kind.SPEED ? LevelJob.SPEED_MS : LevelJob.SPARK_MS);
                    add(LevelJob.ON, 2, most, most);
                    break;
                default:
                    steps = 4;
                    for (int w = 1; w <= 4; w++) add(LearnJob.LISTENS, w, 7000, 0);
            }
        }

        private void add(int at, int step, int ms, int bar) {
            script.add(new int[]{at, step, ms, bar});
        }

        int at() {
            return script.get(i)[0];
        }

        int step() {
            return script.get(i)[1];
        }

        /** the buttons are there while the time runs */
        private boolean turns() {
            return kind.level() && at() == LevelJob.ON;
        }

        boolean waits() {
            return !over && (script.get(i)[2] == 0 || turns());
        }

        long left() {
            int bar = script.get(i)[3];
            return bar == 0 || over ? -1 : Math.max(0, bar - (SystemClock.elapsedRealtime() - since));
        }

        long whole() {
            return script.get(i)[3];
        }

        void next() {
            if (over) return;
            since = SystemClock.elapsedRealtime();
            if (i == script.size() - 1) over = true;
            else i++;
        }

        void choose(int c) {
            if (!waits()) return;
            if (turns()) {
                boolean speed = kind == Kind.SPEED;
                int to = level + (c == 0 ? 1 : -1) * (speed ? LevelJob.SPEED_STEP : 1);
                if (to >= (speed ? LevelJob.SPEED_LEAST : 1) && to <= (speed ? LevelJob.SPEED_MOST : LevelJob.SPARK_MOST)) level = to;
                return;
            }
            if (kind == Kind.FOBS && at() == FobJob.COUNT) {
                steps = c + 1;
                add(FobJob.READY, 1, 1500, 30000);
                for (int f = 1; f <= steps; f++) {
                    add(FobJob.FOB, f, 6000, 30000);
                    add(FobJob.GOOD, f, 3000, 0);
                    if (f < steps) add(FobJob.NEXT, f, 0, 0);
                }
            }
            next();
        }

        void look() {
            while (!over && script.get(i)[2] > 0 && SystemClock.elapsedRealtime() - since >= script.get(i)[2]) next();
        }

        void end(String why) {
            over = true;
            ended = why;
        }
    }
}
