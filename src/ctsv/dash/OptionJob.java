package ctsv.dash;

import android.os.SystemClock;

import java.util.Arrays;

/** Changes one setting of the car, see CarOptions: read, change only its bits, write, read again. back(): the block as it was once. */
final class OptionJob extends Job {
    static final String OTHER = "Not saved: the car still has something else.";
    private static final long PAUSE_MS = 400L;
    private final String block, choice;
    private int[] wrote, has;
    private boolean pause;

    /** block "40 82", choice "5:08=08" as in CarOptions.choice(). */
    OptionJob(String block, String choice) {
        super("Car option");
        this.block = block;
        this.choice = choice;
    }

    /** ask "40 3C82"; mask and bits for all bytes of the block, as Book.Option has them. */
    OptionJob(String ask, int[] mask, int[] bits) {
        this(block(ask), named(CarOptions.choice(block(ask), mask, bits)));
    }

    private static String named(String choice) {
        // null means "put it back", so what is not known gets a name nobody has
        return choice == null ? "not known" : choice;
    }

    private static String block(String ask) {
        return ask == null || ask.length() != 7 ? "" : ask.substring(0, 2) + " " + ask.substring(5);
    }

    /** ask "40 3C82": the whole block as it was before it was changed the first time. */
    static OptionJob back(String ask) {
        return new OptionJob(block(ask), null);
    }

    /** Something was changed there and can be put back. */
    static boolean canBack(String ask) {
        return CarOptions.old(block(ask)) != null;
    }

    /** The whole block as the car has said it last, in this job; null = it has not. */
    int[] has() {
        return has;
    }

    /** Something was written; not when the car had it already. */
    boolean wrote() {
        return wrote != null;
    }

    @Override
    void first() {
        steps = 3;
        if (choice != null && !CarOptions.known(block, choice)) {
            over("The launcher does not know this option.");
            return;
        }
        if (choice == null && CarOptions.old(block) == null) {
            over("Nothing was changed there, so there is nothing to put back.");
            return;
        }
        works("Reading what the car has.", "Then only this one setting is changed.", 0);
        read(new Then() {
            @Override
            void with(int[] d) {
                change(d);
            }
        }, "The car did not say what it has, so nothing was changed. ");
    }

    private abstract static class Then {
        abstract void with(int[] d);
    }

    private void read(final Then then, final String not) {
        Asks.jobOnce(CarOptions.ask(block), new Asks.Heard() {
            @Override
            public void answer(String ask, int[] d, long at) {
                CarOptions.said(block, d, at);
                has = d;
                if (Job.now() == OptionJob.this && state == WORKS) then.with(d);
            }

            @Override
            public void no(String ask, String why) {
                if (Job.now() == OptionJob.this && state == WORKS) over(not + why);
            }
        });
    }

    private void change(final int[] has) {
        final int[] want = choice == null ? CarOptions.old(block) : CarOptions.with(has, choice);
        if (want == null || want.length != has.length) {
            over("The answer of the car does not look like it should, so nothing was changed.");
            return;
        }
        if (Arrays.equals(want, has)) {
            done("The car has that already.");
            return;
        }
        if (CarOptions.old(block) != null) {
            write(want);
            return;
        }
        keep("option " + block, Signals.hex(has), new Runnable() {
            @Override
            public void run() {
                write(want);
            }
        });
    }

    private void write(int[] want) {
        step = 2;
        wrote = want;
        works("Saving it in the car.", "Then it is read again.", 0);
        say(CarOptions.frame(block, want), Integer.parseInt(block.substring(3), 16), new Answer() {
            @Override
            void yes(int[] d) {
                step = 3;
                pause = true;
                works("Reading it again.", "", PAUSE_MS);
            }

            @Override
            void no(String why) {
                over((never() ? "Not saved. " : "Not saved that we know of. ") + why);
            }
        });
    }

    @Override
    void tick(long now) {
        if (!pause || !timeIsUp()) return;
        pause = false;
        works("Reading it again.", "", 0);
        read(new Then() {
            @Override
            void with(int[] d) {
                if (Arrays.equals(d, wrote)) done(choice == null ? "It is as it was before. Turn the key off for 10 seconds, then on." : "Saved. Turn the key off for 10 seconds, then on.");
                else over(OTHER);
            }
        }, "Saved, the car says, but it could not be read again. ");
    }
}
