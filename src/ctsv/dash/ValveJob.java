package ctsv.dash;

import android.os.SystemClock;

/**
 * One valve of the brake computer, or its pump, on for five seconds: the Tech 2 has no end for these, ours have one. Only while the
 * car stands still and the engine is off, before and all the time during it. As on the Tech 2 there may be no trouble code of this moment, and the
 * valves' relay has to be on.
 */
final class ValveJob extends Job {
    static final long ON_MS = 5000L;
    private static final long HANGS_MS = 1500L, FIND_MS = 6000L;
    private final int which;
    private long since;
    private boolean answered, seen, checked;
    private Held.Op op;
    private LowBattery battery;
    private Asks.Sub shows;

    /** which: its place in JobList.VALVES */
    ValveJob(int which) {
        super(JobList.VALVES[which][0]);
        this.which = which;
    }

    /** For a test in the form of a question, "28 AE01850100000000", or null when it is none of these. */
    static ValveJob of(String on) {
        for (int i = 0; on != null && i < JobList.VALVES.length; i++)
            if (on.equals("28 " + JobList.valve(i).substring(9).replace(" ", ""))) return new ValveJob(i);
        return null;
    }

    @Override
    void first() {
        long now = SystemClock.elapsedRealtime();
        String no = standsNot(), low = LowBattery.not(now);
        if (no == null && low != null) no = "Not now: " + low + ".";
        if (no == null && pump()) no = Rest.PUMP.not(now);
        if (no != null) {
            over(no);
            return;
        }
        since = now;
        battery = new LowBattery(now);
        lookAtWheels();
        Sender.question(Sender.RPM);
        works("Looking at the wheels, the relay and for trouble codes.", "", 0);
    }

    /** The valve is on, or was: the brake computer has said yes to it. */
    boolean runs() {
        return answered;
    }

    /** It is the pump and not one of the valves. */
    private boolean pump() {
        return Signals.bytes(JobList.VALVES[which][1])[3] != 0;
    }

    private void codes() {
        say(JobList.BRAKE_CODES, -1, new Answer() {
            @Override
            void yes(int[] d) {
                if (d.length < 2 || (d[0] | d[1]) != 0) over("The brake computer has a trouble code now" + (d.length < 2 ? "" : ": " + Codes.code(d[0], d[1])) + ". That has to be repaired first.");
                else relay();
            }

            @Override
            void no(String why) {
                over("The brake computer did not say whether it has trouble codes. " + why);
            }
        });
    }

    private void relay() {
        Asks.jobOnce("28 2A0121", new Asks.Heard() {
            @Override
            public void answer(String ask, int[] d, long at) {
                if (Job.now() != ValveJob.this || state != WORKS) return;
                // wanted (80) and really on (40)
                if (d.length < 4 || (d[3] & 0xC0) != 0xC0) over("The relay of the brake valves is off. Turn the key off and on once. If it stays off it has to be repaired.");
                else on();
            }

            @Override
            public void no(String ask, String why) {
                if (Job.now() == ValveJob.this && state == WORKS) over("The brake computer did not say whether its relay is on. " + why);
            }
        });
    }

    private void on() {
        String no = standsNot();
        CarState car = CarLink.state();
        double rpm = car == null ? Double.NaN : car.rpmSince(since);
        // key on, engine off: the Tech 2 says so before these, and here it is looked at
        if (no == null && !(rpm == 0)) no = Double.isNaN(rpm) ? Trial.NO_RPM : Trial.RUNS;
        if (no == null) {
            op = Sender.holdLong(JobList.valve(which), JobList.VALVES_BACK, TestList.HERE, TestList.HERE_MS, ON_MS, true, HANGS_MS, "the launcher hangs", 0, 0);
            if (op == null) no = Sender.heldNot();
        }
        if (no != null) {
            over(no);
            return;
        }
        final int[] want = Signals.bytes(JobList.VALVES[which][1]);
        // the valves say in packet 60 what they do, with the same bits, and the pump in 21
        shows = Asks.job(new String[]{want[3] != 0 ? "28 2A0121" : "28 2A0160"}, 400, new Asks.Heard() {
            @Override
            public void answer(String ask, int[] d, long at) {
                if (op != null && Sender.heldSent(op)) seen |= want[3] != 0 ? d.length > 3 && (d[3] & 0x10) != 0 : d.length > 1 && (d[0] & want[0]) == want[0] && (d[1] & want[1]) == want[1];
            }

            @Override
            public void no(String ask, String why) {
            }
        });
    }

    @Override
    void watch(long now) {
        CarState car = CarLink.state();
        String low = Sender.rolls() ? "the car moves" : battery.look(now);
        if (low == null && car != null && car.rpmSince(since) > 0) low = "the engine runs";
        if (low != null) stop(low);
    }

    @Override
    void tick(long now) {
        if (op != null) {
            if (pump() && Sender.heldOut(op)) Rest.PUMP.on(now);
            if (Sender.on(op)) {
                if (wheelsKnown(now)) Sender.heldAlive(op);
                else stop(BLIND);
                return;
            }
            close();
            keeps(op);
            if (!op.why().isEmpty()) stop(op.why());
            else if (!answered) over("The brake computer did not answer.");
            else done(seen ? "It was on, and the brake computer showed it that way." : "The brake computer said yes, but did not show it as on.");
        } else if (!checked && wheelsKnown(now)) {
            checked = true;
            codes();
        } else if (!checked && now - since >= FIND_MS) over("The brake computer does not say how fast the wheels turn.");
    }

    @Override
    void heard(String b) {
        // before it is on the wire that is about something else, and once it is over about the end of it
        if (!Sender.heldSent(op) || !Sender.on(op)) return;
        if (b.startsWith("6C F1 28 EE 01")) {
            if (!answered) works("It is on. You can hear it click, or the pump run.", "It goes off by itself.", ON_MS);
            answered = true;
        }
        else if (b.startsWith("6C F1 28 7F AE")) stop("the brake computer said no (" + AskList.why(Integer.parseInt(b.substring(b.length() - 2), 16)) + ")");
    }

    private void close() {
        if (shows != null) shows.stop();
        shows = null;
    }

    @Override
    void ended() {
        if (pump() && Sender.heldOut(op)) Rest.PUMP.on(SystemClock.elapsedRealtime());
        keeps(op);
        Sender.letGo(op, "");
        close();
    }
}
