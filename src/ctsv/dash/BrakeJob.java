package ctsv.dash;

import android.os.SystemClock;

/**
 * What the two self-running tests of the brake computer have in common: what is looked at before, in the order of the Tech 2 (the wheels
 * stand, the relay of the valves is on, no trouble code of this moment), and all the time during it. Key on, engine off, and the car
 * stands: the moment one of these is not so any more it is over.
 */
abstract class BrakeJob extends Job {
    private static final long FIND_MS = 6000L;
    private long since;
    private boolean looking, looked;
    private LowBattery battery;

    BrakeJob(String name) {
        super(name);
    }

    /** After the driver has said that everything is ready. False: it is over already. */
    final boolean look() {
        long now = SystemClock.elapsedRealtime();
        String no = standsNot(), low = LowBattery.not(now);
        if (no == null && low != null) no = "Not now: " + low + ".";
        if (no == null) no = Rest.PUMP.not(now);
        // whatever is on in the body: the brake computer gives everything of its own back with the same message
        if (no == null && Sender.holding()) no = Sender.heldNot();
        if (no != null) {
            over(no);
            return false;
        }
        since = now;
        battery = new LowBattery(now);
        lookAtWheels();
        Sender.question(Sender.RPM);
        looking = true;
        works("Looking at the wheels, the relay and for trouble codes.", "", 0);
        return true;
    }

    /** All of that is as it has to be. */
    abstract void ready();

    abstract void goes(long now);

    @Override
    final void watch(long now) {
        if (!looking) return;
        CarState car = CarLink.state();
        String low = Sender.rolls() ? "the car moves" : battery.look(now);
        if (low == null && car != null && car.rpmSince(since) > 0) low = "the engine runs";
        if (low == null && looked && !wheelsKnown(now)) low = BLIND;
        if (low != null) stop(low);
    }

    @Override
    final void tick(long now) {
        if (!looking) return;
        if (looked) {
            goes(now);
            return;
        }
        if (!wheelsKnown(now)) {
            if (now - since >= FIND_MS) over("The brake computer does not say how fast the wheels turn.");
            return;
        }
        looked = true;
        codes(new Runnable() {
            @Override
            public void run() {
                relay();
            }
        }, "That has to be repaired first.");
    }

    /** then: it has none now. */
    final void codes(final Runnable then, final String else_) {
        say(JobList.BRAKE_CODES, -1, new Answer() {
            @Override
            void yes(int[] d) {
                if (d.length < 2 || (d[0] | d[1]) != 0) over("The brake computer has a trouble code now" + (d.length < 2 ? "" : ": " + Codes.code(d[0], d[1])) + ". " + else_);
                else then.run();
            }

            @Override
            void no(String why) {
                over("The brake computer did not say whether it has trouble codes. " + why);
            }
        });
    }

    private void relay() {
        packet(new Packet() {
            @Override
            public void came(int[] d) {
                CarState car = CarLink.state();
                double rpm = car == null ? Double.NaN : car.rpmSince(since);
                // wanted (80) and really on (40)
                if (d.length < 4 || (d[3] & 0xC0) != 0xC0) over("The relay of the brake valves is off. Turn the key off and on once. If it stays off it has to be repaired.");
                else if (!(rpm == 0)) over(Double.isNaN(rpm) ? Trial.NO_RPM : Trial.RUNS);
                else ready();
            }
        });
    }

    interface Packet {
        void came(int[] data);
    }

    /** What the brake computer says about its relay, its pump and the pedal. */
    final void packet(final Packet to) {
        Asks.jobOnce("28 2A0121", new Asks.Heard() {
            @Override
            public void answer(String ask, int[] d, long at) {
                if (Job.now() == BrakeJob.this && state == WORKS) to.came(d);
            }

            @Override
            public void no(String ask, String why) {
                if (Job.now() == BrakeJob.this && state == WORKS) over("The brake computer does not say what its relay and the pedal do. " + why);
            }
        });
    }
}
