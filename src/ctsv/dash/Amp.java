package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * Whether the factory amplifier is on. At every change of the key it lets go of its source and asks the radio for it ("CB 95 81 04 80"),
 * and stays silent until somebody says "source on". GM's own radio says that at every key-on; without that radio it is up to the adapter in
 * the harness, one to four seconds after the key. On 12/20/2026 (16:31:37) that one said "off" after a quick off and on of the key, and
 * never "on" again: 77 seconds, until the engine was started. Nobody else ever told it.
 *
 * So the launcher listens for the amplifier's own word that it is on. When that does not come it says what the radio would say, byte for
 * byte, looks at the answer, and takes the mute away as the driver has it. A few times and not on and on: an amplifier that is stuck (12/22/2026)
 * answers "off" every time. Main thread only.
 */
final class Amp {
    private Amp() {
    }

    /** the radio's message for the source, with the one the adapter uses, and the amplifier's words about it */
    static final String SOURCE_ON = "8A 94 80 84 80 00 00 01";
    private static final String ASKS = "CB 95 81 04 80", ON = "AA 95 81 84 80 ", OFF = "AA 95 81 04 80 ", TOLD = "8A 94 80 84 80 ", HERE = "08 FF 81 03", KEY = "28 FF 40 06 ";
    /**
     * The adapter was never later than 3.6 s after the key, 1.9 s after the last question and 1.7 s after its own "off", in 47 starts: this long
     * it is left alone.
     */
    private static final long KEY_MS = 4500L, ASKED_MS = 3000L;
    /** for the answer, which comes within 50 ms; and when it does not even get out */
    private static final long ANSWER_MS = 2000L, OUT_MS = 12000L, LATER_MS = 1000L;
    private static final int TRIES = 3, ROUNDS = 2;

    /** One under the other, for a look from the seat. */
    static String steps() {
        return HELPS.replace(". ", ".\n").replace("1 minute", "1\u00a0minute");
    }

    private static final Handler h = new Handler(Looper.getMainLooper());
    /** it has said so since the key was turned, or somebody was heard telling it */
    private static boolean on;
    /** it is there at all: not every car has one */
    private static boolean here;
    /** as in CarState, -1 = not known */
    private static int key = -1;
    private static long notBefore;
    /** how often it was told in this round, and to how many of those it has said "off" */
    private static int tries, rounds, offs;
    /** ours is on the wire, and it has not said anything to that one yet */
    private static boolean asks;
    private static boolean over;
    /** it has said "off" every time; music plays, as far as Android knows; and the driver was told, once with each key */
    private static boolean refuses, music, told;

    /** What helps, as the owner of the first car has done it many times: a few seconds are enough. On 12/22/2026 the key alone was not. */
    static final String HELPS = "Key off. Take the negative cable off the battery for 1 minute, and any charger too. Put it back on and start again.";

    /** Another connection, or the car sleeps: nothing is known. */
    static void forget() {
        h.removeCallbacks(look);
        Sender.ampNot();
        on = here = over = refuses = asks = false;
        key = -1;
        tries = rounds = offs = 0;
        Warn.drop(Warn.AMP);
    }

    static void newKey() {
        told = false;
    }

    /** Music begins or ends. */
    static void music(boolean plays) {
        music = plays;
        if (!plays) return;
        wanted();
        show();
    }

    /** Only when he would hear something, and only when the amplifier itself has said it. */
    private static void show() {
        if (!refuses || !music || on || Warn.on(Warn.AMP)) return;
        if (told) Warn.list(Warn.AMP, "");
        else Warn.set(Warn.AMP, true, "");
        told = true;
    }

    /** With the key on accessory and on run something may be heard. */
    private static boolean plays() {
        return key == 0x06 || key == CarState.KEY_RUN;
    }

    /** The key's position, from the car's own message or from its answer: a cable that was sending has missed the message. */
    static void key(int position) {
        if (key == position) return;
        // a new connection does not know the key yet: that is not another one
        if (key >= 0) newKey();
        key = position;
        Warn.drop(Warn.AMP);
        // one that still waits to go out was meant for the key as it was
        Sender.ampNot();
        on = over = refuses = asks = false;
        tries = rounds = offs = 0;
        lookAt(SystemClock.elapsedRealtime() + KEY_MS);
    }

    /** Every message of the car. */
    static void heard(String f) {
        long now = SystemClock.elapsedRealtime();
        if (f.startsWith(KEY) && f.length() >= 14) {
            key(Integer.parseInt(f.substring(12, 14), 16));
        } else if (f.equals(HERE)) {
            if (here) return;
            here = true;
            lookAt(now);
        } else if (f.equals(ASKS)) {
            here = true;
            on = false;
            lookAt(now + ASKED_MS);
        } else if (f.startsWith(ON)) {
            boolean ours = tries > 0 && !on;
            turnedOn();
            here = true;
            if (!ours) return;
            Journal.note("car: the amplifier is on, after the launcher has told it (" + tries + (tries == 1 ? " try)" : " tries)"));
            // should somebody turn it off again there is one more round, and then it is left alone
            rounds++;
            tries = offs = 0;
            asks = false;
            // the radio takes the mute away after that, and only then
            Sender.radio(Sound.mute());
        } else if (f.startsWith(OFF)) {
            here = true;
            on = false;
            // it may say so more than once: each of ours has one answer
            if (asks) offs++;
            asks = false;
            if (tries == 0) lookAt(now + ASKED_MS);
        } else if (f.startsWith(TOLD) && tries == 0) {
            // the adapter has told it. With the cable the answer may have been missed: then this has to do. A box hands on our own as well
            turnedOn();
        }
    }

    private static void turnedOn() {
        on = true;
        refuses = false;
        Warn.set(Warn.AMP, false, "");
        h.removeCallbacks(look);
        Sender.ampNot();
    }

    /** Somebody begins to play something: another round, should it still be off. */
    private static void wanted() {
        if (!plays() || on || !over || rounds >= ROUNDS) return;
        tries = offs = 0;
        over = asks = false;
        look.run();
    }

    /** Ours is on the wire. */
    static void sent() {
        // it was on its way when the key was turned
        if (tries == 0) return;
        asks = true;
        h.removeCallbacks(look);
        h.postDelayed(look, ANSWER_MS);
    }

    private static void lookAt(long until) {
        notBefore = Math.max(notBefore, until);
        // one that is being told already has its own time
        if (!plays() || !here || on || over || tries > 0) return;
        h.removeCallbacks(look);
        h.postDelayed(look, Math.max(0, notBefore - SystemClock.elapsedRealtime()));
    }

    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            h.removeCallbacks(this);
            if (!plays() || !here || on || over || rounds >= ROUNDS) return;
            if (tries >= TRIES) {
                over = true;
                rounds++;
                refuses = offs >= TRIES;
                if (rounds == 1) stuck();
                show();
                return;
            }
            // the check has not passed yet, or sending is switched off
            if (!Sender.ampOn()) {
                h.postDelayed(this, LATER_MS);
                return;
            }
            tries++;
            h.postDelayed(this, OUT_MS);
        }
    };

    /** Once for each time the key is turned, for whoever reads the log. Nothing is asked: only what the radio says goes to the amplifier. */
    private static void stuck() {
        Journal.note(offs > 0 ? "car: the amplifier stays off: it was told to turn on " + TRIES + " times and said off " + offs + (offs == 1 ? " time" : " times")
                : "car: the amplifier did not say anything to \"source on\"");
    }
}
