package ctsv.dash;

import android.os.SystemClock;

/**
 * Teaches the brake computer where the brake pedal is when nobody touches it, after its sensor was changed: one message, the key off
 * and on, a second one. On the engine's network of newer cars the computer says afterwards whether the pedal was moved or stood too
 * high or too low; this car has no such message, so the job can only say that both steps were taken.
 */
final class PedalJob extends Job {
    private static final long OFF_MS = 12000L, KEY_MS = 180000L, FIND_MS = 5000L;
    static final int FOOT = 0, FIRST = 1, OFF = 2, ON = 3, SECOND = 4;
    private int phase = FOOT;
    private long offAt, backAt;
    /** since when the engine is asked for its speed, right before a step; 0 = no step is about to go */
    private long askedAt;

    PedalJob() {
        super("Brake pedal position");
        steps = 3;
    }

    @Override
    void first() {
        waits("Key on, engine off. Foot off the brake pedal, and leave it alone until this is done.", "The first of two steps. Then the key goes off and on.", GO, STOP);
    }

    @Override
    void chosen(int i) {
        phase = FIRST;
        askedAt = SystemClock.elapsedRealtime();
        works("The first step.", "Then turn the key off.", 0);
    }

    /**
     * Why the step can't go now: the car moves, or the engine runs; "" = that is not known yet, null = it can. The pedal itself is not
     * looked at: what the brake computer says about it may come from the very sensor that it is about to learn.
     */
    private String not(long now) {
        double rpm = rpmSince(askedAt, now);
        String no = Sender.rolls() ? Trial.MOVES : rpm > 0 ? Trial.RUNS : Double.isNaN(rpm) ? Trial.NO_RPM : standsNot();
        return no != null && !(rpm > 0) && !Sender.rolls() && now - askedAt < FIND_MS ? "" : no;
    }

    private void first(long now) {
        String no = not(now);
        if (no != null) {
            if (!no.isEmpty()) over(no);
            return;
        }
        askedAt = 0;
        takes(JobList.BRAKE_BACK, new Runnable() {
            @Override
            public void run() {
                teach();
            }
        });
    }

    private void teach() {
        say(JobList.PEDAL_1, 2, new Answer() {
            @Override
            void yes(int[] d) {
                phase = OFF;
                step = 2;
                waits("Turn the key off, and leave it off for 10 seconds. Foot off the brake pedal.", "Then turn it on again.", STOP);
            }

            @Override
            void no(String why) {
                Sender.giveBack(JobList.BRAKE_BACK);
                over("The brake computer did not take the first step. " + why);
            }
        });
    }

    /** Between the two steps it is the key that ends what the first one took. */
    @Override
    void ended() {
        if ((phase == FIRST && askedAt == 0) || phase == OFF || phase == SECOND) Sender.giveBack(JobList.BRAKE_BACK);
    }

    @Override
    int at() {
        return phase;
    }

    @Override
    boolean waitsForKey() {
        return phase == OFF || phase == ON;
    }

    @Override
    void keyIsOff() {
        if (phase != OFF) return;
        phase = ON;
        askedAt = 0;
        Sender.notTaken();
        offAt = SystemClock.elapsedRealtime();
        backAt = 0;
        waits("Leave the key off for 10 seconds, then turn it on. Engine off, foot off the brake pedal.", "The second step goes by itself.", STOP);
    }

    @Override
    void tick(long now) {
        if (phase == FIRST && askedAt > 0) first(now);
        if (phase != ON) return;
        if (now - offAt >= KEY_MS) {
            over("The key was off for too long. Begin again.");
            return;
        }
        if (Sender.sendNot() != null) {
            backAt = askedAt = 0;
            return;
        }
        if (backAt == 0) backAt = now;
        // the message about the key comes before it is really off: only what is on again for a moment counts
        if (now - backAt < 1500) return;
        if (backAt - offAt < OFF_MS) {
            phase = OFF;
            waitsStill("The key was off for less than 10 seconds.", "The key was off for less than 10 seconds. Turn it off once more, and leave it off for 10 seconds.", "Then turn it on again.", STOP);
            return;
        }
        if (askedAt == 0) askedAt = now;
        String no = not(now);
        if (no != null) {
            if (no.isEmpty()) return;
            // it goes by itself, so not when somebody has started the engine: the key goes off once more
            phase = OFF;
            waitsStill(no, "Turn the key off, and leave it off for 10 seconds. Foot off the brake pedal.", "Then turn it on again.", STOP);
            return;
        }
        phase = SECOND;
        step = 3;
        works("The second step.", "", 0);
        takes(JobList.BRAKE_BACK, new Runnable() {
            @Override
            public void run() {
                again();
            }
        });
    }

    private void again() {
        say(JobList.PEDAL_2, 2, new Answer() {
            @Override
            void yes(int[] d) {
                Sender.giveBack(JobList.BRAKE_BACK);
                done("The brake computer took both steps. Read its trouble codes, and see that the brake lights go on and off with the pedal.");
            }

            @Override
            void no(String why) {
                Sender.giveBack(JobList.BRAKE_BACK);
                over("The brake computer did not take the second step. " + why + (why.equals(Same.NO_ANSWER) ? "" : " Begin again."));
            }
        });
    }
}
