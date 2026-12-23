package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.regex.Pattern;

/**
 * Everything the launcher says to the car goes through here, and only what is on the lists below gets out.
 *
 * The rules:
 * - nothing is sent unless "Sending to the car" is on, the bus is awake, and the check has passed on this connection;
 * - the check: one harmless question (the key's position) must go out, come back intact and be answered;
 * - at most 40 questions and 120 amplifier settings a minute;
 * - after a real fault nothing more is sent for a while: cranking the engine pulls the voltage down, and that is over in
 *   a moment. Then the check alone is tried again, after 10 seconds, one minute and five minutes. Whatever is still
 *   wrong after that waits for the key to be turned off and on, or for the driver to switch Sending off and on. A bus
 *   that comes and goes, or a port that is opened again, does not count: that is what a loose wire looks like.
 *
 * turn() runs on the reader's thread, everything else on the main thread.
 */
final class Sender {
    private Sender() {
    }

    // ---------- what may be sent ----------

    static final String KEY_POSITION = "49 FE F1 06", VOLTAGE = "C9 72 F1 08", OIL_LIFE = "E9 4A F1 14", OUTSIDE = "89 F2 F1 10",
            HEADLAMPS = "A9 DA F1 01";

    /**
     * The car says these only when they change. Asked after connecting and after every turn of the key, so no screen
     * starts out empty; what was not answered is asked once more when the engine computer has had time to start.
     */
    private static final String[] FIRST = {
            "89 CE F1 07",      // which driver
            "A9 DE F1 11",      // dash lights and dimmer
            HEADLAMPS,
            "A9 DA F1 04",      // parking lamps
            "A9 DA F1 09",      // fog lamps
            OUTSIDE,
            "89 48 F1 10",      // coolant
            "C9 0A F1 20",      // intake air
            "A9 4A F1 11",      // oil pressure
            "89 1A F1 10",      // rpm
            "C9 82 F1 12",      // fuel level
            "A9 84 F1 03",      // side g
    };

    private static final Pattern READ = Pattern.compile("[4-9A-E]9 [0-9A-F]{2} F1 [0-9A-F]{2}");

    /** The factory radio's own messages to the amplifier, the chimes and the oil life reset, and nothing near them. */
    private static final Pattern RADIO = Pattern.compile("8A 94 80 (16 (80|A0) [0-9A-F]{2}"      // volume, navigation volume
            + "|1[78] 80 [0-9A-F]{2}"                                                           // fade, balance
            + "|19 80 F0 [0-9A-F]{2} [0-9A-F]{2} [0-9A-F]{2}"                                   // bass, mid, treble
            + "|(A1|21) 80 01 FF|24 80 00 FF|A4 80 0[1567] FF"                                  // automatic volume, sound field
            + "|(93|13) 80 00)"                                                                 // mute, unmute
            + "|88 96 80 10 FF (FF|00)|68 96 80 91 1D 01"                                       // chime volume, a chime
            + "|C8 4A 80 94 FF");                                                               // oil life reset

    static final String OIL_RESET = "C8 4A 80 94 FF", CHIME = "68 96 80 91 1D 01";

    /** What a Tech 2 asks: read codes, clear one module's codes, read and write the dash module's lamp setting. */
    private static final Pattern TECH = Pattern.compile("6C FE F1 19 1A FF 00|6C [0-9A-E][0-9A-F] F1 14|6C 40 F1 3C 80"
            + "|6C 40 F1 3B 80( [0-9A-F]{2}){6}");

    /** The factory radio's menu for locks, lights, seats and mirrors: its questions, and what it sends for a change. */
    private static final Pattern MENU_SET = Pattern.compile("A8 DA 80 (10 00|90 (0F|1E|3C|5A|78|96|B4)|33 [0-9A-F]{2})|AA C8 80 31 22 [0-9A-F]{2}"
            + "|A8 C4 80 (31 00 F0 (00|80|F0) F0 F0 F0|33|B3)|C8 CA 80 31 0[67] 07|AA C2 80 31 1E 0[01]|A8 96 80 31 (00|80)");

    static boolean isMenu(String f) {
        return f != null && (Arrays.asList(CarMenu.ASK).contains(f) || MENU_SET.matcher(f).matches());
    }

    static boolean isRead(String f) {
        return f != null && (Arrays.asList(FIRST).contains(f) || f.equals(KEY_POSITION) || f.equals(VOLTAGE) || f.equals(OIL_LIFE))
                && READ.matcher(f).matches();
    }

    static boolean isRadio(String f) {
        return f != null && RADIO.matcher(f).matches();
    }

    static boolean isTech(String f) {
        return f != null && TECH.matcher(f).matches();
    }

    // ---------- state ----------

    private static final int NOT_RUN = 0, RUNNING = 1, PASSED = 2, FAILED = 3;
    private static final long CHECK_AFTER_MS = 1500L, CHECK_WAIT_MS = 1500L, ASK_AFTER_KEY_MS = 8000L, ASK_AGAIN_MS = 5000L,
            RADIO_AFTER_KEY_MS = 1500L, OUTSIDE_EVERY_MS = 120000L, GATHER_MS = 150L, RETRY_MS = 300L, REST_MS = 4000L;
    private static final int ASK_TRIES = 3, RETRIES = 3, WRITE_FAILS = 1;

    /** Settings: Sending to the car */
    static volatile boolean allowed = true;

    private static final Handler h = new Handler(Looper.getMainLooper());
    private static final ConcurrentLinkedQueue<String> queue = new ConcurrentLinkedQueue<String>();
    private static volatile int check = NOT_RUN;
    /** set by the reader's thread the moment something went wrong, before the main thread has heard of it */
    private static volatile boolean halted;
    private static boolean faulted;
    private static final long[] AGAIN_AFTER_MS = {10000L, 60000L, 300000L};
    private static int tries;
    private static volatile String retry;
    private static volatile long retryAt;

    private static boolean connected, checkDue, checkSent, firstAsked, askWaiting;
    private static int retries, askTries;
    private static final java.util.LinkedHashSet<String> unanswered = new java.util.LinkedHashSet<String>();
    private static long askedAt;

    private static boolean may() {
        return connected && allowed && check == PASSED;
    }

    static void connected() {
        reset();
        connected = true;
    }

    static void disconnected() {
        reset();
        connected = false;
    }

    private static void reset() {
        stop();
        check = faulted ? FAILED : NOT_RUN;
        firstAsked = false;
        askTries = overrides = 0;
        askedAt = 0;
    }

    private static void stop() {
        for (Runnable r : new Runnable[]{runCheck, checkOver, outsideAgain, ask, flush, radioAll}) h.removeCallbacks(r);
        queue.clear();
        unanswered.clear();
        due.clear();
        retry = null;
        retries = 0;
        checkDue = askWaiting = correcting = false;
    }

    /** Settings: Sending to the car. */
    static void allow(boolean on) {
        allowed = on;
        Journal.note("send: switched " + (on ? "on" : "off"));
        if (on) return;     // the next frame off the bus starts the check
        h.removeCallbacks(tryAgain);
        tries = 0;
        faulted = halted = false;
        reset();
    }

    // ---------- the check ----------

    /** Every frame off the bus. */
    static void heard(int[] f, String bytes) {
        if (!connected || !allowed) return;
        if (check == RUNNING && checkSent && f.length > 4 && Signals.report(f) && Signals.key(f[1], f[2], f[3]) == Signals.POWER_MODE) passed();
        else if (check == NOT_RUN && !checkDue && CarLink.talking()) {
            checkDue = true;
            h.postDelayed(runCheck, CHECK_AFTER_MS);
        }
        answered(f);
        ampAsks(bytes);
        ampChanged(bytes);
    }

    private static final Runnable runCheck = new Runnable() {
        @Override
        public void run() {
            checkDue = false;
            if (!connected || !allowed || check == PASSED || check == RUNNING || !CarLink.talking()) return;
            check = RUNNING;
            checkSent = false;
            queue.clear();
            queue.add(KEY_POSITION);
            h.removeCallbacks(checkOver);
            h.postDelayed(checkOver, CHECK_WAIT_MS);
        }
    };

    private static final Runnable checkOver = new Runnable() {
        @Override
        public void run() {
            if (check == RUNNING) fault(checkSent ? "the car did not answer the check" : "the check did not go out");
        }
    };

    private static void passed() {
        h.removeCallbacks(checkOver);
        check = PASSED;
        Journal.note("send: the check passed");
        if (!firstAsked) {
            firstAsked = true;
            unanswered.clear();
            unanswered.addAll(Arrays.asList(FIRST));
            queue.addAll(unanswered);
            radioAll.run();
            h.removeCallbacks(outsideAgain);
            h.postDelayed(outsideAgain, OUTSIDE_EVERY_MS);
        }
        if (askWaiting) {
            askWaiting = false;
            h.post(ask);
        }
    }

    /** The answer to a question has the question's function plus one, and its item (whose top bit says on or off). */
    private static void answered(int[] f) {
        if (unanswered.isEmpty() || f.length < 4 || !Signals.report(f)) return;
        for (java.util.Iterator<String> i = unanswered.iterator(); i.hasNext(); ) {
            int[] q = Signals.bytes(i.next());
            if (q[1] + 1 == f[1] && q[3] == (f[3] & 0x7F)) i.remove();
        }
    }

    private static void fault(String why) {
        boolean was = faulted;
        stop();
        check = FAILED;
        faulted = true;
        firstAsked = false;
        if (was) return;
        boolean more = tries < AGAIN_AFTER_MS.length;
        Journal.warn("send: stopped " + (more ? "for " + AGAIN_AFTER_MS[tries] / 1000 + " s" : "until the next key-on") + ": " + why);
        h.removeCallbacks(tryAgain);
        if (more) h.postDelayed(tryAgain, AGAIN_AFTER_MS[tries++]);
    }

    private static final Runnable tryAgain = new Runnable() {
        @Override
        public void run() {
            if (!faulted) return;
            faulted = halted = false;
            if (check == FAILED) check = NOT_RUN;
            // the next frame off the bus starts the check, and only a check that passes lets the rest out
        }
    };

    // ---------- how it went ----------

    static void sent(String frame) {
        retries = 0;
        if (check == RUNNING && KEY_POSITION.equals(frame)) checkSent = true;
    }

    static void failed(String frame, String why, boolean again) {
        if (!again) {
            fault(why);
            return;
        }
        if (frame == null || frame.equals(dropped) || (check != RUNNING && check != PASSED)) return;
        if (++retries <= RETRIES) {
            retryAt = SystemClock.elapsedRealtime() + RETRY_MS;
            retry = frame;
            if (check == RUNNING) {
                h.removeCallbacks(checkOver);
                h.postDelayed(checkOver, CHECK_WAIT_MS + RETRY_MS);
            }
            return;
        }
        fault(why);
    }

    /** The bus sleeps. */
    static void quiet() {
        stop();
        // whoever wakes up is asked first
        check = faulted ? FAILED : NOT_RUN;
        // a new key-on asks for everything again
        firstAsked = false;
    }

    /** Any thread: a frame came to harm. Nothing goes out from here on; the main thread hears why through failed(). */
    static void halt() {
        halted = true;
    }

    /** The key was really turned: said by the radio, or by the car as a change of the key's position. */
    static void newKey() {
        firstAsked = false;
        h.removeCallbacks(tryAgain);
        tries = 0;
        if (!faulted && !halted) return;
        faulted = halted = false;
        if (check == FAILED) check = NOT_RUN;
        Journal.note("send: a new key-on, the check may run again");
    }

    static void keyOn() {
        if (!connected) return;
        askTries = overrides = 0;
        askedAt = 0;
        h.removeCallbacks(ask);
        h.postDelayed(ask, ASK_AFTER_KEY_MS);
        h.removeCallbacks(radioAll);
        h.postDelayed(radioAll, RADIO_AFTER_KEY_MS);
        if (check == PASSED && !firstAsked) passed();
    }

    // ---------- questions ----------

    /** Battery voltage and oil life, a few seconds after the key: the engine computer needs that long to answer. */
    private static final Runnable ask = new Runnable() {
        @Override
        public void run() {
            if (!connected || !allowed || check == FAILED) return;
            if (check != PASSED) {
                askWaiting = true;
                return;
            }
            if (!CarLink.talking()) return;
            if (askTries == 0) queue.addAll(unanswered);
            boolean volts = askedAt == 0 || CarLink.voltsAt() < askedAt, oil = askedAt == 0 || CarLink.oilLifeAt() < askedAt;
            if (!volts && !oil) return;
            if (askTries >= ASK_TRIES) {
                Journal.note("send: no answer about" + (volts ? " the battery" : "") + (oil ? " the oil life" : ""));
                return;
            }
            if (askTries++ == 0) askedAt = SystemClock.elapsedRealtime();
            if (volts) queue.add(VOLTAGE);
            if (oil) queue.add(OIL_LIFE);
            h.postDelayed(this, ASK_AGAIN_MS);
        }
    };

    private static final Runnable outsideAgain = new Runnable() {
        @Override
        public void run() {
            h.postDelayed(this, OUTSIDE_EVERY_MS);
            question(OUTSIDE);
        }
    };

    /** One question from the list. */
    static boolean question(String read) {
        if (!may() || !isRead(read) || !CarLink.talking()) return false;
        if (!queue.contains(read)) queue.add(read);
        return true;
    }

    /** One of a Tech 2's requests; false when it cannot go out now. */
    static boolean tech(String frame) {
        if (!may() || !isTech(frame) || !CarLink.talking()) return false;
        queue.add(frame);
        return true;
    }

    /** A question or a change of the factory radio's own menu; false when it cannot go out now. */
    static boolean menu(String frame) {
        if (!may() || !isMenu(frame) || !CarLink.talking()) return false;
        if (frame.equals(dropped)) dropped = null;
        if (!queue.contains(frame)) queue.add(frame);
        return true;
    }

    // ---------- the amplifier, in the radio's place ----------

    private static int overrides;
    private static boolean correcting;
    private static final int OVERRIDES_PER_KEY = 6;
    private static final long CORRECT_MS = 700L, OWN_MS = 150L;
    private static volatile long radioSentAt;
    /** by what they set, so of two values for one thing only the last goes out */
    private static final LinkedHashMap<String, String> due = new LinkedHashMap<String, String>();

    private static String about(String f) {
        if (!f.startsWith("8A 94 80 ")) return f.substring(0, 8);
        int item = Integer.parseInt(f.substring(9, 11), 16) & 0x7F;
        return item == 0x13 ? "mute" : item + " " + f.substring(12, 14);
    }

    /** Settings for the amplifier; a slider sends many, so they are gathered for a moment. */
    static void radio(String... frames) {
        for (String f : frames) {
            if (!isRadio(f)) {
                Journal.warn("send: not on the list: " + f);
                continue;
            }
            due.remove(about(f));
            due.put(about(f), f);
        }
        h.removeCallbacks(flush);
        h.postDelayed(flush, GATHER_MS);
    }

    private static final Runnable flush = new Runnable() {
        @Override
        public void run() {
            // what cannot go out now is not kept: the whole set goes out after the next check anyway
            if (may() && CarLink.talking()) queue.addAll(due.values());
            due.clear();
        }
    };

    private static final Runnable radioAll = new Runnable() {
        @Override
        public void run() {
            correcting = false;
            if (!may()) return;
            radio(Sound.all());
            Sound.sent();
        }
    };

    /** The amplifier asks the radio for its settings at every key-on, and there is no factory radio to answer. */
    private static void ampAsks(String bytes) {
        if (bytes.length() != 14 || !bytes.startsWith("CB 95 81 ") || !bytes.endsWith(" 80") || !may()) return;
        String[] answer = Sound.answer(Integer.parseInt(bytes.substring(9, 11), 16));
        if (answer != null && answer.length > 0) radio(answer);
    }

    /** The adapter in the radio's harness sets the amplifier to its own idea now and then: ours go out again. */
    private static void ampChanged(String bytes) {
        if (!bytes.startsWith("8A 94 80 ") || !may() || !isRadio(bytes)) return;
        if (SystemClock.elapsedRealtime() - radioSentAt < OWN_MS) return;
        for (String f : Sound.all()) if (f.equals(bytes)) return;
        if (overrides >= OVERRIDES_PER_KEY) return;
        if (!correcting) {
            correcting = true;
            overrides++;
            Journal.debug("send: something else set the amplifier (" + bytes + "), ours again");
        }
        h.removeCallbacks(radioAll);
        h.postDelayed(radioAll, CORRECT_MS);
    }

    static boolean oilLifeReset() {
        if (!may() || !CarLink.talking()) return false;
        radio(OIL_RESET);
        askTries = 0;
        askedAt = 0;
        h.removeCallbacks(ask);
        h.postDelayed(ask, 3000L);
        return true;
    }

    static boolean chime() {
        if (!may() || !CarLink.talking()) return false;
        radio(CHIME);
        return true;
    }

    // ---------- the reader's thread ----------

    private static final long[] questions = new long[40], settings = new long[120];
    private static int questionAt, settingAt, writeFails;
    private static long wroteAt;
    /** given up by the screen: not sent and not tried again, until somebody asks for the same again */
    private static volatile String dropped;

    /** The reader's thread: the bus sleeps or the port is a new one. What was meant for before does not go out any more. */
    static void drop() {
        queue.clear();
        retry = null;
        if (check == PASSED || check == RUNNING) check = NOT_RUN;
    }

    static void newPort() {
        drop();
        writeFails = 0;
        wroteAt = 0;
        retry = null;
        queue.clear();
    }

    /** One turn of the reader: puts at most one frame on the bus. Returns why the port has to be opened again, or null. */
    static String turn(BusAdapter a, long now, boolean talking) {
        if (halted || check == FAILED) {
            // also takes back what the box still holds in its own queue
            a.rest(now);
            return null;
        }
        if (!a.ready(now)) return null;
        String again = retry;
        if (again != null && now < retryAt) return null;
        String f = again != null ? again : queue.peek();
        if (f == null || !talking || !allowed) {
            if (!talking || !allowed || now - wroteAt > REST_MS) a.rest(now);
            return null;
        }
        String no = objection(f, now);
        if (no != null) {
            done(again, f);
            Journal.debug("send: " + f + " not sent, " + no);
            return null;
        }
        if (f.equals(dropped)) {
            done(again, f);
            return null;
        }
        int went = a.send(f, now);
        if (went == BusAdapter.LATER) return null;
        if (went == BusAdapter.BROKEN) return ++writeFails >= WRITE_FAILS ? "it takes nothing we write" : null;
        writeFails = 0;
        wroteAt = now;
        done(again, f);
        if (isRadio(f)) {
            radioSentAt = now;
            settings[settingAt] = now;
            settingAt = (settingAt + 1) % settings.length;
        } else {
            questions[questionAt] = now;
            questionAt = (questionAt + 1) % questions.length;
        }
        return null;
    }

    /** Takes out the one that was looked at: the main thread may have changed what is first since then. */
    private static void done(String again, String f) {
        if (again != null) retry = null;
        else queue.remove(f);
    }

    /** Clears codes, saves a setting or resets the oil life: only while the car stands, also when it was tapped before that. */
    private static boolean changesTheCar(String f) {
        return OIL_RESET.equals(f) || (f != null && MENU_SET.matcher(f).matches()) || (isTech(f) && (f.endsWith(" F1 14") || f.startsWith("6C 40 F1 3B")));
    }

    /** The screen has given up on this one: it does not go out later. */
    static void forget(String frame) {
        dropped = frame;
        queue.remove(frame);
        if (frame != null && frame.equals(retry)) retry = null;
    }

    /** Why a frame may not go out, or null. The last gate: whatever got into the queue passes here. */
    private static String objection(String f, long now) {
        boolean radio = isRadio(f);
        if (!radio && !isRead(f) && !isTech(f) && !isMenu(f)) return "it is not on a list";
        // the check itself is asked once for a connection or a key-on: the limit below must not stand in its way
        if (KEY_POSITION.equals(f)) return check == RUNNING ? null : "no check is running";
        if (check != PASSED) return "the check has not passed";
        if (changesTheCar(f) && Car.moving()) return "the car is moving";
        long oldest = radio ? settings[settingAt] : questions[questionAt];
        return oldest > 0 && now - oldest < 60000L ? "too many in a minute" : null;
    }
}
