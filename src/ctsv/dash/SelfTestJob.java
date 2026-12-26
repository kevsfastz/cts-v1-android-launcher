package ctsv.dash;

import android.os.SystemClock;

/**
 * The brake computer's own test of its valves and its pump, which it makes at every start of the engine. The Tech 2's "automated test"
 * lets it do that with the engine off: it takes control once with nothing switched on and gives it back, waits until nobody is on the
 * brake pedal, and then says the message with which the engine computer tells its speed, 1,000 rpm. Seven seconds later it looks for
 * trouble codes.
 *
 * How long the valves and the pump run is up to the brake computer. The other computers in the car hear the 1,000 rpm as well, so
 * afterwards the engine computer is asked for its real speed: its answer puts the needle back.
 */
final class SelfTestJob extends BrakeJob {
    private static final long TAKE_MS = 500L, GIVE_MS = 1000L, TEST_MS = 7000L, PEDAL_MS = 60000L;
    static final int TAKE = 1, GIVE = 2, PEDAL = 3, TEST = 4;
    private int phase;
    private long pedalAt;
    /** control was taken, and not given back yet; the car has heard an engine speed that is not true */
    private boolean taken, told;

    SelfTestJob() {
        super("ABS self test");
        steps = 2;
    }

    @Override
    int at() {
        return phase;
    }

    @Override
    void first() {
        waits("The car stands. Key on, engine off, foot off the brake pedal.", "The brake computer tries its valves and its pump, as at every start. You hear it for a few seconds, and the rpm needle may go up.", GO, STOP);
    }

    @Override
    void chosen(int i) {
        look();
    }

    @Override
    void ready() {
        taken = true;
        takes(JobList.BRAKE_BACK, new Runnable() {
            @Override
            public void run() {
                take();
            }
        });
    }

    private void take() {
        say(JobList.SELF_TAKE, 1, new Answer() {
            @Override
            void yes(int[] d) {
                phase = TAKE;
                works("Getting it ready.", "Then it tries its valves and its pump.", TAKE_MS);
            }

            @Override
            void no(String why) {
                ended();
                over("The brake computer does not do it now. " + why);
            }
        });
    }

    @Override
    void goes(long now) {
        if (phase == TAKE && timeIsUp()) {
            phase = 0;
            say(JobList.BRAKE_BACK, -1, new Answer() {
                @Override
                void yes(int[] d) {
                    taken = false;
                    Sender.notTaken();
                    phase = GIVE;
                    works("Getting it ready.", "Then it tries its valves and its pump.", GIVE_MS);
                }

                @Override
                void no(String why) {
                    ended();
                    over("The brake computer does not do it now. " + why);
                }
            });
        } else if (phase == GIVE && timeIsUp()) {
            phase = 0;
            pedalAt = now;
            pedal();
        } else if (phase == PEDAL && timeIsUp()) {
            phase = 0;
            if (now - pedalAt >= PEDAL_MS) over("The brake pedal was pressed all the time, or its switch is stuck.");
            else pedal();
        } else if (phase == TEST) {
            Rest.PUMP.on(now);
            if (!timeIsUp()) return;
            phase = 0;
            right();
            codes(new Runnable() {
                @Override
                public void run() {
                    done("The brake computer has tried its valves and its pump, and found nothing wrong.");
                }
            }, "It found that in its test.");
        }
    }

    private void pedal() {
        packet(new Packet() {
            @Override
            public void came(int[] d) {
                if (d.length > 1 && (d[1] & 0x01) == 0) {
                    test();
                    return;
                }
                phase = PEDAL;
                works("Take your foot off the brake pedal.", "Then it begins by itself.", 500);
            }
        });
    }

    private void test() {
        String no = standsNot();
        if (no != null) {
            over(no);
            return;
        }
        told = true;
        step = 2;
        tellAll(JobList.SELF_TEST, new Runnable() {
            @Override
            public void run() {
                phase = TEST;
                works("The brake computer tries its valves and its pump. You can hear it.", "Then it is asked for trouble codes.", TEST_MS);
            }
        });
    }

    /** The engine computer says its real speed to everybody. */
    private void right() {
        if (told) Sender.question(Sender.RPM);
        told = false;
    }

    @Override
    void ended() {
        if (taken) Sender.giveBack(JobList.BRAKE_BACK);
        taken = false;
        // the message may be out already when it is stopped before anybody has said so
        if (phase == TEST || told) Rest.PUMP.on(SystemClock.elapsedRealtime());
        right();
    }
}
