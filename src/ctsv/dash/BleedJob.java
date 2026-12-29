package ctsv.dash;

import android.os.SystemClock;

/**
 * Bleeding the brakes with the help of the brake computer: at each wheel it opens its valves and runs its pump four times over
 * while somebody pumps the pedal. Right rear, left rear, left front, right front, as the Tech 2 does it.
 *
 * Only while the car stands still: looked at before, and all the time during it (the car's speed, the GPS, the four wheels). The
 * moment one of them says that it moves everything is given back, on the reader's thread. Not in the Tech 2's program, but in
 * ours: the battery is watched, the pump has an end of its own, and it rests before it begins again (Rest).
 */
final class BleedJob extends Job {
    private static final String[] WHERE = {"right rear", "left rear", "left front", "right front"};
    private static final int ROUNDS = 4, WAIT_MS = 8000, AFTER_MS = 1000, REST_MS = 10000;
    private static final long HANGS_MS = 1500L, FIND_MS = 6000L;

    static final int INTRO = 0, CHECK = 1, SETTLE = 2, PEDAL = 3, PUMP = 4, AFTER = 5, RELEASE = 6, REST = 7, SCREWS = 8;
    private int phase = INTRO, wheel, command, missed;
    private long since, commandAt, turnedAt, began, askedAt;
    /** wants: everything is looked at but the engine, and that one has not said yet that it stands */
    private boolean answered, wants;
    private Held.Op op;
    private LowBattery battery;

    BleedJob() {
        super("Brake bleed");
        steps = WHERE.length;
    }

    @Override
    void first() {
        waits("The battery has to be full, better on a charger. Bleed the brakes the usual way first. Put the pressure bleeder on the reservoir. Key on, engine off. Foot off the pedal. Then open the "
                + WHERE[0] + " bleed screw.", "The launcher asks the brake computer whether it is ready.", GO, STOP);
    }

    @Override
    void chosen(int i) {
        long now = SystemClock.elapsedRealtime();
        if (phase == INTRO) {
            String no = standsNot(), low = LowBattery.not(now);
            if (no == null && low != null) no = "Not now: " + low + ".";
            if (no != null) {
                over(no);
                return;
            }
            battery = new LowBattery(now);
            lookAtWheels();
            phase = CHECK;
            since = began = now;
            works("Looking at the wheels and for trouble codes.", "", 0);
        } else if (phase == PEDAL) {
            askedAt = now;
            rpmSince(askedAt, now);
            codes(true);
        }
        else if (phase == RELEASE) {
            phase = REST;
            works("Wait.", wheel < 3 ? "Then on to the " + WHERE[wheel + 1] + " wheel." : "Then it is done.", REST_MS);
        } else if (phase == SCREWS) {
            wheel++;
            step = wheel + 1;
            settle();
        }
    }

    @Override
    int at() {
        return phase;
    }

    private void settle() {
        phase = SETTLE;
        works("Wait.", "Then somebody pumps the brake pedal.", Math.max(WAIT_MS, Rest.PUMP.left(SystemClock.elapsedRealtime())));
    }

    /** Before each round and after it: with a trouble code of this moment the Tech 2 does not go on, and neither do we. */
    private void codes(final boolean before) {
        works("Looking for trouble codes.", "", 0);
        say(JobList.BRAKE_CODES, -1, new Answer() {
            @Override
            void yes(int[] d) {
                if (d.length < 2 || (d[0] | d[1]) != 0) {
                    over("The brake computer has a trouble code now" + (d.length < 2 ? "" : ": " + Codes.code(d[0], d[1])) + ". That has to be repaired first.");
                    return;
                }
                if (phase == CHECK) settle();
                else if (before) pump();
                else {
                    phase = RELEASE;
                    waits("Stop pumping. Foot off the brake pedal.", "", GO, STOP);
                }
            }

            @Override
            void no(String why) {
                over("The brake computer did not say whether it has trouble codes. " + why);
            }
        });
    }

    private void pump() {
        long now = SystemClock.elapsedRealtime();
        double rpm = rpmSince(askedAt, now);
        wants = Double.isNaN(rpm) && now - askedAt < FIND_MS;
        if (wants) return;
        String no = standsNot();
        if (no == null && !wheelsKnown(now)) no = "The brake computer does not say how fast the wheels turn.";
        if (no == null && !(rpm == 0)) no = Double.isNaN(rpm) ? Trial.NO_RPM : Trial.RUNS;
        if (no == null) {
            op = Sender.holdLong(JobList.ROUND[wheel][0], JobList.BRAKE_BACK, TestList.HERE, TestList.HERE_MS, 32000L, true, HANGS_MS, "the launcher hangs", 0, 0);
            if (op == null) no = Sender.heldNot();
        }
        if (no != null) {
            over(no);
            return;
        }
        phase = PUMP;
        command = missed = 0;
        commandAt = 0;
        answered = false;
        turnedAt = now;
        works("Pump the brake pedal, again and again, all the time.", "Then foot off the pedal.", ROUNDS * 6000L);
    }

    @Override
    void watch(long now) {
        if (phase == INTRO) return;
        // held things end by themselves on the reader's thread; this is for the steps in between
        CarState car = CarLink.state();
        String low = Sender.rolls() ? "the car moves" : battery.look(now);
        if (low == null && car != null && car.rpmSince(began) > 0) low = "the engine runs";
        if (low == null && phase != CHECK && !wheelsKnown(now)) low = BLIND;
        if (low != null) stop(low);
    }

    @Override
    void tick(long now) {
        if (wants) pump();
        else if (phase == CHECK) {
            double rpm = rpmSince(began, now);
            if (wheelsKnown(now) && rpm == 0) codes(true);
            else if (now - since >= FIND_MS) over(wheelsKnown(now) ? Trial.NO_RPM : "The brake computer does not say how fast the wheels turn.");
        } else if (phase == SETTLE && timeIsUp()) {
            phase = PEDAL;
            waits("Somebody pumps the brake pedal now, again and again, and keeps on until this says stop.", "The brake computer works at the " + WHERE[wheel] + " wheel for " + ROUNDS * 6 + " seconds.", GO, STOP);
        } else if (phase == PUMP) pumping(now);
        else if (phase == AFTER && timeIsUp()) codes(false);
        else if (phase == REST && timeIsUp()) {
            if (wheel == 3) {
                done("All four wheels are done. Close the " + WHERE[3] + " bleed screw, take the bleeder off, and check the fluid and the pedal before you drive.");
                return;
            }
            phase = SCREWS;
            waits("Close the " + WHERE[wheel] + " bleed screw. Check the pressure of the bleeder and the fluid. Foot off the pedal. Then open the " + WHERE[wheel + 1] + " bleed screw.", "", GO, STOP);
        }
    }

    private void pumping(long now) {
        if (Sender.heldOut(op)) Rest.PUMP.on(now);
        if (!Sender.on(op)) {
            stop(op.why().isEmpty() ? "the brake computer did not get everything in time" : op.why());
            return;
        }
        Sender.heldAlive(op);
        if (!Sender.heldSent(op)) {
            // one step of it waits for a free wire: the times move with it
            if (commandAt > 0) commandAt = Math.max(commandAt, now - 50);
            if (now - turnedAt >= 3000) stop("it did not go out");
            return;
        }
        if (commandAt == 0) commandAt = now;
        if (now - commandAt < JobList.ROUND_MS[command % 4]) return;
        missed = answered ? 0 : missed + 1;
        if (missed >= 2) {
            stop("the brake computer does not answer");
            return;
        }
        commandAt += JobList.ROUND_MS[command % 4];
        if (++command == ROUNDS * 4) {
            Sender.letGo(op, "");
            phase = AFTER;
            works("Keep on pumping for a moment.", "Then foot off the pedal.", AFTER_MS);
            return;
        }
        answered = false;
        turnedAt = now;
        if (!Sender.turnTo(op, JobList.ROUND[wheel][command % 4])) stop(op.why());
    }

    @Override
    void heard(String b) {
        // an answer to the step before is none to this one, which is not out yet
        if (phase != PUMP || !Sender.heldSent(op)) return;
        if (b.startsWith("6C F1 28 EE 01") || b.startsWith("4C F1 28 EE 01")) answered = true;
        else if (b.startsWith("6C F1 28 7F AE") || b.startsWith("4C F1 28 7F")) stop("the brake computer said no (" + AskList.why(Integer.parseInt(b.substring(b.length() - 2), 16)) + ")");
    }

    @Override
    void ended() {
        keeps(op);
        Sender.letGo(op, "");
    }
}
