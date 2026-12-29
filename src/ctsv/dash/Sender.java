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
 * - a button that is held, or an output test, is let go again whatever happens, and nothing else goes out before that;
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
            HEADLAMPS = "A9 DA F1 01", RPM = "89 1A F1 10", DASH_LIGHTS = "A9 DE F1 11";

    /**
     * The car says these only when they change. Asked after connecting and after every turn of the key, so no screen
     * starts out empty; what was not answered is asked once more when the engine computer has had time to start.
     */
    private static final String[] FIRST = {
            "89 CE F1 07",      // which driver
            DASH_LIGHTS,        // and the dimmer
            HEADLAMPS,
            "A9 DA F1 04",      // parking lamps
            "A9 DA F1 09",      // fog lamps
            OUTSIDE,
            "89 48 F1 10",      // coolant
            "C9 0A F1 20",      // intake air
            "A9 4A F1 11",      // oil pressure
            RPM,
            "C9 82 F1 12",      // fuel level
            "A9 84 F1 03",      // side g
    };

    private static final Pattern READ = Pattern.compile("[4-9A-E]9 [0-9A-F]{2} F1 [0-9A-F]{2}");

    /** The factory radio's own messages to the amplifier, the chimes and the oil life reset, and nothing near them. */
    private static final Pattern RADIO = Pattern.compile("8A 94 80 (16 (80|A0) [0-9A-F]{2}"      // volume, navigation volume
            + "|1[78] 80 [0-9A-F]{2}"                                                           // fade, balance
            + "|19 80 F0 [0-9A-F]{2} [0-9A-F]{2} [0-9A-F]{2}"                                   // bass, mid, treble
            + "|(A1|21) 80 01 FF|24 80 00 FF|A4 80 0[1567] FF"                                  // automatic volume, sound field
            + "|(93|13) 80 00"                                                                  // mute, unmute
            + "|84 80 00 00 01)"                                                                // source on, see Amp
            + "|88 96 80 10 FF (FF|00)|68 96 80 91 1D 01"                                       // chime volume, a chime
            + "|C8 4A 80 94 FF");                                                               // oil life reset

    static final String OIL_RESET = "C8 4A 80 94 FF", CHIME = "68 96 80 91 1D 01";

    /** What a Tech 2 asks: read codes, clear one module's codes, read the dash module's lamp setting. */
    private static final Pattern TECH = Pattern.compile("6C FE F1 19 1A FF 00|6C [0-9A-E][0-9A-F] F1 14|6C 40 F1 3C 80");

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
        // the lamp setting only with exactly that changed, in the block the car has just said
        return f != null && (TECH.matcher(f).matches() || (f.startsWith("6C 40 F1 3B 80 ") && CarOptions.mayWrite(f)));
    }

    /** A message for the engine's own network begins with its address there, all others are whole frames of the body network. */
    static boolean onCan(String f) {
        return f != null && f.startsWith("7E0 ");
    }

    /**
     * Everything that may go out on the engine's own network: questions on AskList, packets on Fast, tests on TestList and the
     * engine's part of a job. Not a pattern among them that lets through something that is not on one of these lists.
     */
    static boolean isEngine(String f) {
        return onCan(f) && (AskList.isQuestion(f) || Fast.isOrder(f) || JobList.isEngine(f) || isEngineHold(f));
    }

    private static boolean isEngineHold(String f) {
        return TestList.isOn(f) || isEngineOff(f) || TestList.isHere(f) || JobList.isHold(f);
    }

    private static boolean isEngineOff(String f) {
        return TestList.isOff(f) || JobList.isOff(f);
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
    /**
     * What somebody waits for, a tap or a job: it goes before everything the launcher says by itself. After a start and after the key that
     * is up to 32 messages, and with the cable they take half a second each.
     */
    private static final ConcurrentLinkedQueue<String> first = new ConcurrentLinkedQueue<String>();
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
        CarOptions.forget();
        TireIds.forget();
    }

    static void disconnected() {
        reset();
        connected = false;
    }

    private static void reset() {
        showCut("the car is not connected any more");
        heldCut("the car is not connected any more");
        engineCut("the car is not connected any more");
        stop();
        check = faulted ? FAILED : NOT_RUN;
        firstAsked = false;
        askTries = overrides = 0;
        askedAt = 0;
    }

    private static void stop() {
        for (Runnable r : new Runnable[]{runCheck, checkOver, outsideAgain, ask, flush, radioAll}) h.removeCallbacks(r);
        queue.clear();
        first.clear();
        idle.clear();
        dropOrders();
        Asks.cut();
        unanswered.clear();
        due.clear();
        retry = null;
        retries = 0;
        checkDue = askWaiting = correcting = false;
        Amp.forget();
    }

    /** Settings: Sending to the car. What is held then, and a light show, are still taken back. */
    static void allow(boolean on) {
        allowed = on;
        Journal.note("send: switched " + (on ? "on" : "off"));
        if (on) {
            // the next frame off the bus starts the check
            if (closing) shut.run();
            return;
        }
        h.removeCallbacks(tryAgain);
        tries = 0;
        boolean owes = connected && check == PASSED && !halted && showUnfinished();
        faulted = halted = false;
        if (!owes) {
            reset();
            return;
        }
        String why = "sending to the car was switched off";
        showEnd(why);
        held.letGo(why);
        engine.letGo(why);
        stop();
        closing = true;
        h.postDelayed(shut, SHUT_MS);
    }

    /** as long as the reader goes on after the key is off, too */
    private static final long SHUT_MS = 700L;
    private static boolean closing;
    private static final Runnable shut = new Runnable() {
        @Override
        public void run() {
            h.removeCallbacks(this);
            closing = false;
            reset();
        }
    };

    // ---------- the check ----------

    /** Before the car's next frame is looked at: something of our own went out in the moment in which the air bag lamp goes out, see lampFrom. */
    static void missed(CarState car) {
        if (car != null && lampLost > 0) car.lampUnheard(lampLost);
    }

    /** Every frame off the bus. */
    static void heard(int[] f, String bytes) {
        if (!connected || !allowed) return;
        if (check == RUNNING && checkSent && f.length > 4 && Signals.report(f) && Signals.key(f[1], f[2], f[3]) == Signals.POWER_MODE) passed();
        else if (check == NOT_RUN && !checkDue && CarLink.talking()) {
            checkDue = true;
            h.postDelayed(runCheck, owes() ? SOON_MS[0] : CHECK_AFTER_MS);
        }
        long now = SystemClock.elapsedRealtime();
        // the button on the wheel: the brake computer answers it within a tenth of a second, and only once
        if (bytes.startsWith("88 2B 60")) Asks.hush(now, HUSH_MS);
        // and the end of a lamp test is said by two computers within 20 ms, and never again
        CarState car = CarLink.state();
        if (car != null && car.lampTest(now)) Asks.hush(now, HUSH_MS);
        airBagAt = car != null ? car.airBagLampAt() : 0;
        lampFrom = car != null ? car.lampOutFrom() : 0;
        lampTo = car != null ? car.lampOutTo() : 0;
        Asks.wire(f.length, now);
        Asks.heard(f, now);
        Lane.heard(f, now);
        answered(f);
        ampAsks(bytes);
        ampChanged(bytes);
        Amp.heard(bytes);
        Trace.heard(bytes);
        Traction.heard(bytes);
        CarTest.heard(bytes);
        CarDo.heard(bytes);
        if (bytes.startsWith("6C F1 ")) {
            boolean was = held.owes();
            held.heard(bytes, now);
            engine.heard(bytes, now);
            // the last word that was missing: the note of it can go
            if (was) holding();
            engineNote();
        }
        Trial.heard(bytes);
        Fans.heard(bytes);
        Job.heardAll(bytes);
        Again.mode(car, now);
        Again.round(car, now);
    }

    private static final long HUSH_MS = 300L;

    /**
     * The air bag lamp goes out by itself after the key, and the car says that once. Something of our own went out in just that moment, the
     * cable was deaf, and SERVICE AIR BAG stood there until the key was off. In the recordings it is 6.4 to 8.1 s after the lamp or the
     * key, and 4.6 s after the last word that it is on: so long none of our questions and settings goes out, and not longer than lampTo says.
     */
    private static final long LAMP_FROM_MS = 4500L, LAMP_TO_MS = 9000L;
    private static volatile long airBagAt;

    /** Only the cable alone is deaf while it asks. */
    private static boolean lampEnds(BusAdapter a, long now) {
        long at = airBagAt, to = lampTo > 0 ? lampTo : at + LAMP_TO_MS;
        return at > 0 && now - at >= LAMP_FROM_MS && now < to && check == PASSED && !own && a.carries(Engine.ON_CAN);
    }

    /**
     * The 0.7 s in which it really happens, see CarState.lampOutFrom(). On 12/28/2026 it was the button on the wheel that was let go in
     * there, by "When the car starts: Everything off". So whatever the launcher does by itself does not go out then, and what somebody has
     * tapped on a page waits for 1.1 s at most. A button that is held in the car goes at once, and whatever gives something back: when that
     * makes the cable deaf the lamp's word may be missed, and then its computer is asked, see Codes.airBag().
     */
    private static volatile long lampFrom, lampTo, lampLost;
    private static volatile boolean alone;
    /** all codes of all computers: so long the cable hears nothing else */
    private static final long LONG_MS = 400L, SHORT_MS = 50L;

    /** Only the cable: what the car says while it sends is not heard by anybody. */
    static boolean alone() {
        return alone;
    }

    /** Nothing waits to go out: not the first questions after the check, no setting, nothing that was tapped. */
    static boolean nothingWaits() {
        return first.isEmpty() && queue.isEmpty();
    }

    /** The reader's thread. before: so long before it already. */
    private static boolean lampOut(long now, long before) {
        long from = lampFrom;
        return alone && from > 0 && now >= from - before && now < lampTo;
    }

    /** Main thread: something that takes so many ms would still go on when that lamp goes out. */
    static boolean lampSoon(long now, long takes) {
        return alone && lampFrom > 0 && now + takes > lampFrom && now < lampTo;
    }

    /** when something went out last that was not one of the looks of Again */
    private static volatile long otherAt;

    static long otherAt() {
        return otherAt;
    }

    /** Something is on its way to the body network. */
    private static void wrote(long now, String f) {
        wroteAt = now;
        if (!Again.isLook(f)) otherAt = now;
        if (lampOut(now, SHORT_MS)) lampLost = lampFrom;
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
        // with a new key and the same connection it has passed long ago
        if (check != PASSED) Journal.note("send: the check passed");
        check = PASSED;
        if (!firstAsked) {
            firstAsked = true;
            unanswered.clear();
            unanswered.addAll(Arrays.asList(FIRST));
            line(unanswered);
            radioAll.run();
            h.removeCallbacks(outsideAgain);
            h.postDelayed(outsideAgain, OUTSIDE_EVERY_MS);
        }
        if (askWaiting) {
            askWaiting = false;
            h.post(ask);
        }
        if (owedBefore) {
            // a show that was cut off, by a crash or a pulled plug: the car gets its lights back first of all
            owedBefore = false;
            endAgain();
        }
        if (heldBefore != null) {
            // and whatever was still held then is let go; the note of it stays until the car has heard it
            Held.Message before = null;
            for (String off : heldBefore) {
                // whether it ever said yes to a test nobody knows any more: that one is told until it answers, but not for ever
                Held.Message m = held.owe(off, answers(off), JobList.isOff(off));
                held.owe(m, before);
                before = m;
            }
            heldBefore = null;
        }
    }

    /** The computer says so when it has heard this: the end of a test or of a step of a job. Not known of the keyless entry computer. */
    private static boolean answers(String off) {
        return (JobList.isOff(off) || TestList.isOff(off)) && !JobList.FOBS_OFF.equals(off);
    }

    /** The engine computer still has something of ours, and has to be found first: over which network it hears that. */
    static boolean engineOwes() {
        return engineBefore != null;
    }

    /** The reader's thread, once it is known which engine this is: what was on when the last connection ended is given back. */
    private static void engineOwed() {
        java.util.List<String> l = engineBefore;
        int way = Engine.way();
        if (l == null || way == Engine.UNKNOWN) return;
        engineBefore = null;
        Held.Message before = null;
        for (String off : l) {
            if (onCan(off) != (way == Engine.CAN)) continue;
            Held.Message m = engine.owe(off, true, false);
            engine.owe(m, before);
            before = m;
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
        showCut(why);
        heldCut(why);
        engineCut(why);
        boolean was = faulted;
        stop();
        check = FAILED;
        faulted = true;
        firstAsked = false;
        if (was) return;
        // as long as the car has something of ours, the check is tried on and on: it is one harmless question
        boolean owes = owes();
        // something is still on in the car: that does not wait for the usual time
        long now = SystemClock.elapsedRealtime();
        // a fault of long ago does not count any more: with it the fourth one of a whole day was the end until the next key
        if (now - faultAt >= FORGET_MS) tries = 0;
        faultAt = now;
        boolean more = tries < AGAIN_AFTER_MS.length || owes;
        long after = owes ? SOON_MS[Math.min(soon++, SOON_MS.length - 1)] : AGAIN_AFTER_MS[Math.min(tries, AGAIN_AFTER_MS.length - 1)];
        Journal.warn("send: stopped " + (more ? "for " + after / 1000 + " s" : "until the next key-on") + ": " + why);
        h.removeCallbacks(tryAgain);
        givenUp = !more;
        if (!more) return;
        if (!owes) tries++;
        h.postDelayed(tryAgain, after);
    }

    /** longer than the longest of the waits, so that one fault after the other still comes to an end */
    private static final long FORGET_MS = 600000L;
    private static long faultAt = -FORGET_MS;
    /** with something of ours still on in the car the check is tried again after these times, and it begins at once */
    private static final long[] SOON_MS = {300L, 700L, 1500L, 3000L, 5000L, 10000L, 60000L};
    private static int soon;

    private static boolean owes() {
        return owedBefore || heldBefore != null || engineBefore != null;
    }

    private static boolean givenUp;

    /** One fault after the other: nothing goes out any more until the next key. */
    static boolean untilKey() {
        return faulted && givenUp;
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

    /**
     * What the adapter was given last: a Held.Message, SHOW, or null for the rest. Some messages are the same for a test and for
     * the light show, and one that was stopped is not wanted any more: what it was is known here, not looked up afterwards.
     * The reader's thread only.
     */
    private static Object flying;
    private static final Object SHOW = new Object(), ASK = new Object(), PACKETS = new Object(), LANE = new Object();
    /** the same on the engine's own network: only one adapter is there */
    private static Object over;

    /** the brake computer's own test begins with the engine computer's words, 1,000 rpm, and we are saying them right now */
    private static boolean selfOut;

    /** The reader's thread: a box hands on our own messages like those of the car, before it says that they are out. That one is no news about the engine. */
    static boolean echo(int[] f) {
        return selfOut && JobList.SELF_TEST.equals(Signals.hex(f));
    }

    /**
     * The reader's thread, the moment the adapter says how it went, so that a let-go counts as heard also while the main thread
     * is busy. Returns what it was, for sent() and failed() on the main thread.
     */
    static Object landed(String frame, boolean out, boolean again) {
        Object what = flying;
        flying = null;
        selfOut = false;
        if (!out && !again) halted = true;
        // eighteen computers answer this one, each once
        if (out && Codes.READ_ALL.equals(frame)) Asks.still(SystemClock.elapsedRealtime(), Codes.HEARS_MS);
        if (what instanceof Held.Message) {
            Held.Message m = (Held.Message) what;
            if (out) m.home.sent(m);
            else if (again) m.home.wasBusy(m);
        } else if (what == ASK) {
            if (!out && again) Asks.busy(frame, SystemClock.elapsedRealtime());
        } else if (what == SHOW) {
            if (!out) pace.lost();
            else if (LightShow.isEnd(frame)) showHeard(frame);
        }
        return what;
    }

    static void sent(String frame, Object what) {
        retries = 0;
        if (check == RUNNING && KEY_POSITION.equals(frame)) checkSent = true;
        if (what == SHOW) {
            showBusy = 0;
            showNote();
        }
        if (what == null) Job.sentAll(frame);
        if (Amp.SOURCE_ON.equals(frame)) Amp.sent();
        // only now it is a reset, whichever page has asked for it
        if (OIL_RESET.equals(frame)) {
            ServiceLog.oilReset();
            OilReset.sent();
        }
        if (Codes.READ_ALL.equals(frame)) Codes.out();
        if (!(what instanceof Held.Message)) return;
        if (((Held.Message) what).home == engine) {
            engineNote();
            return;
        }
        Trace.sent(frame);
        CarTest.sent(frame);
        CarDo.sent(frame);
        holding();
    }

    static void failed(String frame, Object what, String why, boolean again) {
        if (!again) {
            fault(why);
            return;
        }
        if (what instanceof Held.Message) {
            // it goes out at the next turn when it is still wanted then, and never by the way below
            if (((Held.Message) what).stuck()) fault(why);
            return;
        }
        // asked again when its turn comes
        if (what == ASK) return;
        if (what == SHOW) {
            // the bus was busy. The next moment of the music has its own message: this one is not sent late
            if (++showBusy > SHOW_BUSY) fault(why);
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
        // a sleeping car has forgotten the show; at the next key-on it is told once more all the same
        showCut("the car sleeps");
        heldCut("the car sleeps");
        engineCut("the car sleeps");
        stop();
        // whoever wakes up is asked first
        check = faulted ? FAILED : NOT_RUN;
        // a new key-on asks for everything again
        firstAsked = false;
    }

    /** The key was really turned: said by the radio, or by the car as a change of the key's position. */
    static void newKey() {
        Said.newKey();
        Warn.newKey();
        Amp.newKey();
        firstAsked = false;
        h.removeCallbacks(tryAgain);
        tries = soon = 0;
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
            if (askTries == 0) line(unanswered);
            boolean volts = askedAt == 0 || CarLink.voltsAt() < askedAt, oil = askedAt == 0 || CarLink.oilLifeAt() < askedAt;
            if (!volts && !oil) return;
            if (askTries >= ASK_TRIES) {
                Journal.note("send: no answer about" + (volts ? " the battery" : "") + (oil ? " the oil life" : ""));
                return;
            }
            if (askTries++ == 0) askedAt = SystemClock.elapsedRealtime();
            if (volts) line(java.util.Collections.singletonList(VOLTAGE));
            if (oil) line(java.util.Collections.singletonList(OIL_LIFE));
            h.postDelayed(this, ASK_AGAIN_MS);
        }
    };

    private static final Runnable outsideAgain = new Runnable() {
        @Override
        public void run() {
            h.postDelayed(this, OUTSIDE_EVERY_MS);
            if (may() && CarLink.talking()) line(java.util.Collections.singletonList(OUTSIDE));
        }
    };

    /** At the end of the line, what is not in it yet. */
    private static void line(java.util.Collection<String> l) {
        for (String f : l) if (!queue.contains(f) && !first.contains(f)) queue.add(f);
    }

    /** Before the line. One that waits further back comes forward. */
    private static void ahead(String f) {
        queue.remove(f);
        if (!first.contains(f)) first.add(f);
    }

    /** One question from the list. */
    static boolean question(String read) {
        if (!may() || !isRead(read) || !CarLink.talking()) return false;
        ahead(read);
        return true;
    }

    /** The same, but only when there is really nothing else to do: it does not even keep the cable from the shift light. */
    static void idle(String read) {
        if (may() && isRead(read) && CarLink.talking() && !idle.contains(read)) idle.add(read);
    }

    private static final ConcurrentLinkedQueue<String> idle = new ConcurrentLinkedQueue<String>();

    /** One of a Tech 2's requests; false when it cannot go out now. */
    static boolean tech(String frame) {
        if (!isTech(frame) || !techNow()) return false;
        // given up once and asked for again: clearing a computer that did not answer the first time
        if (frame.equals(dropped)) dropped = null;
        // the launcher's own button, with its own rules, also when a job has said the same before
        if (frame.equals(jobFrame)) jobFrame = null;
        ahead(frame);
        return true;
    }

    /** Main thread: a message of a page can go out now. */
    static boolean techNow() {
        return may() && CarLink.talking();
    }

    /** One message of a job, see JobList.isBody(): false when it cannot go out now. */
    static boolean job(String frame) {
        if (!may() || !JobList.isBody(frame) || !CarLink.talking()) return false;
        jobFrame = frame;
        if (frame.equals(dropped)) dropped = null;
        if (!queue.contains(frame)) queue.add(frame);
        return true;
    }

    /** A question or a change of the factory radio's own menu; false when it cannot go out now. */
    static boolean menu(String frame) {
        if (!may() || !isMenu(frame) || !CarLink.talking()) return false;
        if (frame.equals(dropped)) dropped = null;
        ahead(frame);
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
            if (may() && CarLink.talking()) for (String f : due.values()) {
                // one that still waits is not the newest any more
                for (String q : queue) if (isRadio(q) && about(q).equals(about(f))) queue.remove(q);
                queue.add(f);
            }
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
        if (!bytes.startsWith("8A 94 80 ") || !may() || !isRadio(bytes) || bytes.equals(Amp.SOURCE_ON)) return;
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

    /** "Source on", as the radio says it to the amplifier. False when it cannot go out now. */
    static boolean ampOn() {
        if (!may() || !CarLink.talking()) return false;
        ahead(Amp.SOURCE_ON);
        return true;
    }

    /** Somebody else was faster, or the key was turned: what was meant for before does not go out any more. */
    static void ampNot() {
        first.remove(Amp.SOURCE_ON);
        if (Amp.SOURCE_ON.equals(retry)) retry = null;
    }

    static boolean oilLifeReset() {
        if (!may() || !CarLink.talking()) return false;
        if (OIL_RESET.equals(dropped)) dropped = null;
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

    private static final long[] questions = new long[40], settings = new long[120], jobs = new long[60];
    /** what somebody waits for has a limit of its own: the questions of a start and of the key do not use it up */
    private static final long[] taps = new long[40];
    private static int questionAt, settingAt, jobAt, tapAt, writeFails;
    /** what a job wants to say now; it says one thing at a time */
    private static volatile String jobFrame;
    private static long wroteAt;
    /** when something went out that is more than one of the launcher's questions: what came of it is known a moment later */
    private static long saidAt = -10000L;
    private static final long COMES_MS = 3000L;
    /** given up by the screen: not sent and not tried again, until somebody asks for the same again */
    private static volatile String dropped;

    /** The reader's thread: the bus sleeps or the port is a new one. What was meant for before does not go out any more. */
    static void drop() {
        queue.clear();
        first.clear();
        idle.clear();
        dropOrders();
        retry = null;
        if (check == PASSED || check == RUNNING) check = NOT_RUN;
    }

    static void newPort() {
        drop();
        writeFails = 0;
        wroteAt = 0;
        flying = null;
        if (!own) overGone();
        Lane.fresh();
    }

    /**
     * One turn of the reader: puts at most one frame on the bus. Returns why the port has to be opened again, or null.
     *
     * With the key off, or with Sending to the car switched off, only what takes something back goes out.
     */
    static String turn(BusAdapter a, long now, boolean talking) {
        if (halted || check == FAILED) {
            // also takes back what the box still holds in its own queue
            a.rest(now);
            a.live(false);
            a.home(now);
            return null;
        }
        boolean off = CarLink.parked;
        if (off || !allowed) {
            String why = off ? "the key is off" : "sending to the car was switched off";
            showEnd(why);
            held.letGo(why);
            engine.letGo(why);
        }
        alone = !own && a.carries(Engine.ON_CAN);
        a.live(showing || owed != 0 || held.quick());
        a.eager(Asks.any() || engine.busy());
        if (showing) showCheck(now);
        boolean may = talking && check == PASSED;
        // near the shift point the cable stays with the engine, but only while nobody else wants anything
        boolean lane = may && allowed && !off && !own && Engine.way() == Engine.CAN && a.carries(Engine.ON_CAN) && !showing && owed == 0 && !held.busy() && !held.owes() && !engine.owes()
                && retry == null && first.isEmpty() && queue.isEmpty() && orders.isEmpty() && !Asks.hushed(now) && !AtStart.listens(now) && Lane.wanted(now);
        if (!lane) {
            Lane.out(now);
            if (a.hearing()) {
                a.leave(now);
                return null;
            }
        }
        boolean ready = a.ready(now);
        if (ready) {
            // the lights take every free moment, and the engine's fans would stop: "we are here" goes in between when it is late
            boolean late = engine.late(now) && a.carries(Engine.way() == Engine.CAN ? TestList.HERE_CAN : TestList.HERE);
            String show = may && !late ? showNext(now) : null;
            if (show != null) {
                String no = objection(show, false, now);
                if (no != null) {
                    Journal.debug("send: " + show + " not sent, " + no);
                    return null;
                }
                int went = a.send(show, now);
                if (went == BusAdapter.LATER) return null;
                if (went == BusAdapter.BROKEN) return ++writeFails >= WRITE_FAILS ? "it takes nothing we write" : null;
                writeFails = 0;
                wrote(now, show);
                flying = SHOW;
                showWent(now, show);
                return null;
            }
            Held.Message m = may && (held.busy() || held.owes()) ? held.next(now, Car.moving(), rolls(), Ear.rpm(now)) : null;
            if (m != null && !(m.canWait() && lampOut(now, SHORT_MS))) return hand(a, m, now);
        }
        // what the engine computer holds, whatever else is held: it lets go by itself when nobody says anything for five seconds
        if (may) engineOwed();
        Held.Message e = may && (engine.busy() || engine.owes()) ? engine.next(now, Car.moving(), rolls(), Ear.rpm(now)) : null;
        // "we are here" can wait while the car says something that it says only once, but not for longer than the computer waits for it
        if (e != null && onCan(e.text) && Asks.hushed(now) && engine.canWait(e, now)) e = null;
        if (e != null && a.carries(e.text)) return a.ready(now, BRIEF_MS) ? hand(a, e, now) : null;
        // nothing else before the car has its lights back, and while a button is held: it has to be let go in time
        if (owed != 0 || held.first() || AtStart.listens(now)) {
            a.home(now);
            return null;
        }
        String again = retry;
        // what a job says goes before the questions of a start, which take ten seconds with the cable
        String job = jobFrame;
        String f = again != null ? again : job != null && queue.contains(job) ? job : front(now, a);
        // also what somebody has tapped, for a second at most
        boolean due = check == PASSED && lampOut(now, LONG_MS);
        if (due && f != null && !f.equals(job)) f = null;
        boolean his = f != null;
        // while all of the car's computers answer nothing of our own goes out: the cable would not hear them
        if (f == null && !Asks.stillNow(now)) {
            boolean ends = due || lampEnds(a, now);
            f = ends ? null : queue.peek();
            if (f == null && !lane && !ends) f = idle.peek();
        }
        if (f != null && again != null && now < retryAt) {
            a.home(now);
            return null;
        }
        if (lane && f == null) return lane(a, now);
        if (f == null || !talking || !allowed || off) {
            String broken = may && allowed && !off ? ask(a, now) : NOTHING;
            if (broken != NOTHING) return broken;
            if (!talking || !allowed || off || now - wroteAt > REST_MS) a.rest(now);
            a.home(now);
            return null;
        }
        // the driver's own buttons do not wait behind a question: until this one is out there are none, but while the adapter has
        // to listen anyway a visit to the engine has room
        if (!ready) {
            String broken = may && (a.away(now) > 0 || a.until(now) > Asks.AWAY_MS + BRIEF_MS) ? ask(a, now) : NOTHING;
            if (broken != NOTHING) return broken;
            a.home(now);
            return null;
        }
        String no = objection(f, his, now);
        if (no != null) {
            done(again, f);
            Journal.debug("send: " + f + " not sent, " + no);
            if (no.equals(MOVING)) notOut(f);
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
        wrote(now, f);
        flying = null;
        selfOut = JobList.SELF_TEST.equals(f);
        if (Codes.READ_ALL.equals(f)) Codes.went = true;
        if (!isRead(f)) saidAt = now;
        done(again, f);
        if (isRadio(f)) {
            radioSentAt = now;
            settings[settingAt] = now;
            settingAt = (settingAt + 1) % settings.length;
        } else if (f.equals(jobFrame)) {
            jobs[jobAt] = now;
            jobAt = (jobAt + 1) % jobs.length;
        } else if (his) {
            taps[tapAt] = now;
            tapAt = (tapAt + 1) % taps.length;
        } else {
            questions[questionAt] = now;
            questionAt = (questionAt + 1) % questions.length;
        }
        return null;
    }

    /** What somebody waits for. How full the battery is the launcher asks by itself, and that can wait until the car has said what it says only once. */
    private static String front(long now, BusAdapter a) {
        for (String f : first) if (!f.equals(VOLTAGE) || !(Asks.stillNow(now) || lampEnds(a, now))) return f;
        return null;
    }

    /** after a visit to the engine the body network is heard for at least this long before something of the engine's goes out again */
    private static final long BRIEF_MS = 40L;
    private static final String NOTHING = new String("nothing to ask");

    /** Near the shift point: over there, the orders for the packets, and then only listening. */
    private static String lane(BusAdapter a, long now) {
        String f = Lane.next(now);
        Object what = Engine.ON_CAN.equals(f) ? ASK : LANE;
        if (f == null && Lane.room(now)) {
            f = Asks.next(false, true, 0, true, now);
            what = ASK;
            if (f == null) Lane.asked(now);
        }
        if (f == null) {
            a.hear(now);
            return null;
        }
        if (!a.ready(now, a.over() ? 0 : BRIEF_MS)) return null;
        if (!(what == ASK ? AskList.isQuestion(f) : Fast.isOrder(f))) {
            Journal.warn("send: not on the list: " + f);
            return null;
        }
        int went = a.send(f, now);
        if (went == BusAdapter.LATER) return null;
        if (went == BusAdapter.BROKEN) return "it takes nothing we write";
        over = what;
        if (what == ASK) {
            Lane.asked(now);
            Asks.went(f, now);
        }
        return null;
    }

    /** Something that is held, or taken back: the last look, and out. */
    private static String hand(BusAdapter a, Held.Message m, long now) {
        if (!(m.home == engine ? isEngineHold(m.text) : isHold(m.text)) || !m.home.begins(m)) {
            Journal.debug("send: " + m.text + " not sent, it is not on a list or not wanted any more");
            return null;
        }
        int went = a.send(m.text, now);
        if (went == BusAdapter.LATER) {
            m.home.later(m);
            return null;
        }
        // a piece of it may be out: it stays one that has to be taken back
        if (went == BusAdapter.BROKEN) return own && onCan(m.text) ? "it takes nothing we write" : ++writeFails >= WRITE_FAILS ? "it takes nothing we write" : null;
        if (onCan(m.text)) over = m;
        else {
            writeFails = 0;
            wrote(now, m.text);
            flying = m;
        }
        m.home.went(now, m);
        return null;
    }

    /** After everything else: what the engine is told once, and the questions of all pages. NOTHING: there is nothing now. */
    private static String ask(BusAdapter a, long now) {
        Order o = orders.peek();
        boolean over = a.over();
        if (o != null && a.carries(o.frame) && !Asks.hushed(now)) {
            if (!a.ready(now, BRIEF_MS)) return null;
            return order(a, o, now);
        }
        // a visit takes longer than the time between two changes of the lights
        if (showing || !a.ready(now, Asks.listen())) return NOTHING;
        if (Lane.owesStop(now) && Engine.way() == Engine.CAN && a.carries(Lane.STOP) && !Asks.hushed(now) && (over || a.away(now) == 0 || !a.asked())) {
            int went = a.send(Lane.STOP, now);
            if (went == BusAdapter.BROKEN) return "it takes nothing we write";
            if (went == BusAdapter.TAKEN) Sender.over = LANE;
            return null;
        }
        String f = Asks.next(!over, a.carries(Engine.ON_CAN), a.away(now), !a.asked(), now);
        if (f == null) return NOTHING;
        // the last gate, whatever Asks thinks
        if (!AskList.isQuestion(f)) {
            Journal.warn("send: not on the list: " + f);
            return NOTHING;
        }
        int went = a.send(f, now);
        if (went == BusAdapter.LATER) return null;
        if (went == BusAdapter.BROKEN) return "it takes nothing we write";
        if (onCan(f)) Sender.over = ASK;
        else {
            wrote(now, f);
            flying = ASK;
        }
        Asks.went(f, now);
        return null;
    }

    // ---------- the engine computer ----------

    interface Reply {
        /** Main thread: all it said ({0x7E8, 0x44} and so on), or trouble = why nothing is known. */
        void said(java.util.List<int[]> answers, String trouble);
    }

    /** Something that is said to the engine computer once, on its own network. */
    private static final class Order {
        final String frame;
        final Reply reply;
        /** any thread: whoever wanted it has not given up */
        volatile boolean wanted = true;
        private boolean answered;

        Order(String frame, Reply reply) {
            this.frame = frame;
            this.reply = reply;
        }

        /** Main thread, once. */
        void done(java.util.List<int[]> answers, String trouble) {
            if (answered) return;
            answered = true;
            reply.said(answers, trouble);
        }
    }

    private static final ConcurrentLinkedQueue<Order> orders = new ConcurrentLinkedQueue<Order>();
    /** next to a box the cable belongs to the engine, and has a reader of its own */
    private static volatile boolean own;

    /** The engine's trouble codes, clearing them, its oil life: false when it cannot go out now. The answer comes to reply. */
    static boolean engineOrder(String frame, Reply reply) {
        if (!may() || !JobList.isEngine(frame) || Engine.way() != Engine.CAN) return false;
        orders.add(new Order(frame, reply));
        return true;
    }

    /** Whoever wanted this has given up: what is not out yet does not go out any more. */
    static void withdraw(Reply reply) {
        for (Order o : orders) if (o.reply == reply) {
            // the reader may have it in its hand already
            o.wanted = false;
            orders.remove(o);
        }
    }

    private static void dropOrders() {
        for (Order o = orders.poll(); o != null; o = orders.poll()) later(o, new java.util.ArrayList<int[]>(), GONE);
    }

    private static final String GONE = "the car is not connected any more";

    /** The adapter for the engine's network is gone, or a new one: nobody says any more what came of the last one. */
    private static void overGone() {
        Object what = over;
        over = null;
        if (what instanceof Order) later((Order) what, new java.util.ArrayList<int[]>(), GONE);
    }

    private static void later(final Order o, final java.util.List<int[]> answers, final String trouble) {
        h.post(new Runnable() {
            @Override
            public void run() {
                o.done(answers, trouble);
            }
        });
    }

    private static String order(BusAdapter a, Order o, long now) {
        // the codes are only read: everything else changes something
        String no = !JobList.isEngine(o.frame) ? "it is not on a list" : check != PASSED ? "the check has not passed" : !JobList.CODES.equals(o.frame) && Car.moving() ? MOVING : null;
        if (no != null) {
            orders.remove(o);
            later(o, new java.util.ArrayList<int[]>(), no);
            return null;
        }
        if (!o.wanted) return null;
        int went = a.send(o.frame, now);
        if (went == BusAdapter.LATER) return null;
        if (went == BusAdapter.BROKEN) return "it takes nothing we write";
        orders.remove(o);
        over = o;
        return null;
    }

    /** The cable belongs to the engine from now on, next to a box. Its reader's thread. */
    static void engineOpened() {
        overGone();
        Fast.fresh();
        own = true;
        Engine.reach(true);
    }

    static boolean ownEngine() {
        return own;
    }

    /**
     * The same thread: that cable is gone. In the same order as it came, or the end of the last connection would end the next one. What
     * it held is taken back when it is there again; the computer lets go by itself after 5 s.
     */
    static void engineClosed(String why) {
        own = false;
        overGone();
        Fast.fresh();
        Asks.cutEngine();
        Engine.reach(false);
        engineCut(why);
        dropOrders();
    }

    /** One turn of the engine's own reader. Returns why the cable has to be opened again, or null. */
    static String engineTurn(BusAdapter a, long now) {
        boolean off = CarLink.parked;
        if (off || !allowed) engine.letGo(off ? "the key is off" : "sending to the car was switched off");
        a.eager(true);
        boolean may = check == PASSED && !halted;
        if (may) engineOwed();
        Held.Message m = engine.busy() || engine.owes() ? engine.next(now, Car.moving(), rolls(), Ear.rpm(now)) : null;
        // without a good check only what gives something back
        if (m != null && !may && !m.back()) return null;
        if (m != null && a.carries(m.text)) return a.ready(now, 0) ? hand(a, m, now) : null;
        boolean go = may && allowed && !off;
        Order o = go ? orders.peek() : null;
        if (o != null) return a.ready(now, 0) ? order(a, o, now) : null;
        // while it does not give something back its packets stop as well: they would keep that on, and without a word it lets go by itself
        String f = Engine.way() == Engine.CAN ? Fast.next(go && !engine.owes(), now) : null;
        Object what = PACKETS;
        if (f == null && go && a.ready(now, a.hearing() ? HEAR_MS : 0)) {
            f = Asks.next(false, true, 0, true, now);
            what = ASK;
        }
        if (f == null) {
            if (Fast.on() && a.ready(now, 0)) a.hear(now);
            return null;
        }
        if (!a.ready(now, 0)) return null;
        if (!(what == ASK ? AskList.isQuestion(f) : Fast.isOrder(f))) {
            Journal.warn("send: not on the list: " + f);
            return null;
        }
        int went = a.send(f, now);
        if (went == BusAdapter.LATER) return null;
        if (went == BusAdapter.BROKEN) return "it takes nothing we write";
        over = what;
        if (what == ASK) Asks.went(f, now);
        return null;
    }

    /** so long the packets are listened to before a single question comes in between */
    private static final long HEAR_MS = 100L;

    /** Something still has to be given back before that cable may be let go. */
    static boolean engineUnfinished() {
        return engine.busy() || Fast.on();
    }

    /**
     * The reader's thread, whatever adapter it was: what the engine computer said on its own network. Returns what the main thread
     * has to do about it, or null.
     */
    static Runnable engineSaid(String frame, final java.util.List<int[]> answers, final String trouble, long now) {
        Object what = over;
        over = null;
        if (what == ASK) return Asks.said(frame, answers, trouble, now);
        if (what == LANE) {
            Lane.said(frame, answers, trouble, now);
            return null;
        }
        if (what == PACKETS) {
            Fast.said(frame, answers, trouble, now);
            return null;
        }
        if (what instanceof Order) {
            final Order o = (Order) what;
            return new Runnable() {
                @Override
                public void run() {
                    o.done(answers, trouble);
                }
            };
        }
        if (!(what instanceof Held.Message)) return null;
        Held.Message m = (Held.Message) what;
        // which packet it is about comes back with the yes: a late one to something else is none to this
        int service = Integer.parseInt(frame.substring(4, 6), 16), packet = service == 0xAE ? Integer.parseInt(frame.substring(7, 9), 16) : -1, no = -1;
        boolean yes = false;
        for (int[] d : answers) {
            yes |= d.length > 1 && d[1] == service + 0x40 && (packet < 0 || (d.length > 2 && d[2] == packet));
            if (d.length > 3 && d[1] == 0x7F && d[2] == service) no = d[3];
        }
        if (yes) m.home.answered(m);
        else if (no >= 0) {
            // what takes something back is said again, unless it does not know that at all. "My answer comes later" (78) is no yes
            if (isEngineOff(frame)) {
                if (AskList.forGood(no)) m.home.refused(m);
            } else if (TestList.isHere(frame) && !AskList.forGood(no)) m.home.missed(m, "");
            else m.home.failed(m, "the engine computer said no (" + AskList.why(no) + ")");
        } else m.home.unheard(m, "the engine computer does not answer");
        return new Runnable() {
            @Override
            public void run() {
                engineNote();
            }
        };
    }

    private static final Held engine = new Held();
    /** what the engine computer still has to hear, from before this connection */
    private static volatile java.util.List<String> engineBefore;
    private static boolean engineNoted;
    /** kept through a crash */
    static Note onEngine;

    /** Main thread, at the start of the launcher: the last one did not get to give this back. */
    static void engineOwed(String off) {
        java.util.List<String> l = new java.util.ArrayList<String>();
        for (String f : off.split("\\|")) if (isEngineOff(f)) l.add(f);
        if (!l.isEmpty()) engineBefore = l;
        engineNoted = true;
    }

    private static void engineCut(String why) {
        if (own) {
            // its own cable is still there, and says it
            engine.letGo(why);
            return;
        }
        java.util.List<String> off = engine.cut(why);
        if (!off.isEmpty()) engineBefore = both(engineBefore, off);
        else h.post(notes);
    }

    /** What is owed from before and what comes to it, each once and in its order: the last word of two stays the last. */
    private static java.util.List<String> both(java.util.List<String> before, java.util.List<String> more) {
        java.util.List<String> l = new java.util.ArrayList<String>();
        if (before != null) l.addAll(before);
        l.removeAll(more);
        l.addAll(more);
        return l;
    }

    private static String joined(java.util.List<String> l) {
        StringBuilder s = new StringBuilder();
        for (String t : l) if (!t.isEmpty()) s.append(s.length() > 0 ? "|" : "").append(t);
        return s.toString();
    }

    /** Main thread, before something that keeps the car's network busy for a while: who holds something in the engine computer is heard first. */
    static void hereFirst() {
        engine.hurry(SystemClock.elapsedRealtime());
    }

    /** Why nothing can be switched in the engine computer now, in words, or null. */
    static String engineNot() {
        String no = sendNot();
        if (no != null) return no;
        no = Engine.not();
        if (no != null || (!engine.busy() && engineBefore == null)) return no;
        if (engine.holds() && Fans.on() != Fans.OFF) return Fans.BUSY;
        if (engine.holds() && Trial.on()) return "A test of the engine is on. Stop it first.";
        return "Something else is still running. Stop that first.";
    }

    /** Main thread: what was on in the engine computer is on its way out: it is free in a moment. */
    static boolean engineGiving() {
        return !engine.holds() && (engine.busy() || engineBefore != null);
    }

    /**
     * Main thread. Switches one thing in the engine computer, keeps it on by saying that we are here, and gives it back after `most`
     * at the latest. It goes on next to everything else, also while a button is held in the body. within: given back, with the words
     * in alone, when heldAlive() was not called for so many ms. null when it cannot be now, and engineNot() says why.
     */
    static Held.Op holdEngine(String on, String off, long most, long within, String alone) {
        return holdEngine(on, off, most, within, alone, false);
    }

    /** still: only while the car stands, and it ends the moment anything says that it moves. */
    static Held.Op holdEngine(String on, final String off, long most, long within, String alone, boolean still) {
        return holdEngine(on, off, most, within, alone, still, -1);
    }

    /** turns: only with the engine off, see Held.Op.engineOff(). */
    static Held.Op holdEngine(String on, final String off, long most, long within, String alone, boolean still, int turns) {
        if ((still && rolls()) || engineNot() != null || onCan(on) != (Engine.way() == Engine.CAN) || !isEngineHold(on) || lingers(onCan(on))) return null;
        for (String one : off.split("\\|")) if (!isEngineOff(one)) return null;
        final Held.Op o = engine.hold(new String[]{on}, new String[]{off}, 0, most, false, true, within, alone, SystemClock.elapsedRealtime());
        if (o == null) return null;
        o.stay(onCan(on) ? TestList.HERE_CAN : TestList.HERE, TestList.HERE_MS, true);
        if (still) o.still();
        o.engineOff(turns);
        engineNoted = true;
        if (onEngine == null) engine.kept(o);
        else onEngine.note(engine.owes() ? off + "|" + engine.owed() : off, new Runnable() {
            @Override
            public void run() {
                engine.kept(o);
            }
        });
        return o;
    }

    /** The same one goes on with something else, or for another time: nothing is given back in between. False: it is over. */
    static boolean turnEngine(Held.Op o, String on, long most) {
        return Engine.way() != Engine.UNKNOWN && onCan(on) == (Engine.way() == Engine.CAN) && isEngineHold(on) && engine.turnTo(o, on) && engine.prolong(o, most, SystemClock.elapsedRealtime());
    }

    /** Something on this network may still be on that has to be off before "we are here" is said for something else. */
    private static boolean lingers(boolean can) {
        long now = SystemClock.elapsedRealtime();
        return held.lingers(can, now) || engine.lingers(can, now);
    }

    static void letGoEngine(Held.Op o, String why) {
        engine.letGo(o, why);
        h.post(notes);
    }

    /** Any thread: whatever is on in the engine computer. */
    static void letGoEngine(String why) {
        engine.letGo(why);
    }

    /** Main thread: this one is on, or the computer has not heard yet that it is not any more. */
    static boolean holdingEngine(Held.Op o) {
        engineNote();
        return engine.busy(o);
    }

    static boolean engineSent(Held.Op o) {
        return engine.sent(o);
    }

    /** Main thread: once it has heard everything, the note of it goes. */
    private static void engineNote() {
        if (!engineNoted || engine.busy() || engine.owes() || engineBefore != null) return;
        engineNoted = false;
        soon = 0;
        if (onEngine != null) onEngine.note(null, null);
    }

    /** The reader's thread: the car stands, nothing is held or owed, and nobody waits for anything: the adapter may be changed now. */
    static boolean nothingOn() {
        return SystemClock.elapsedRealtime() - saidAt >= COMES_MS && retry == null && !showing && owed == 0 && !held.busy() && !held.owes() && !engine.busy() && !engine.owes() && first.isEmpty() && orders.isEmpty() && !Job.busy() && !Codes.reading && !rolls();
    }

    /** Anything says that the car moves, however slowly: its speed, the GPS, or its wheels while a job looks at them. */
    static boolean rolls() {
        return Car.moving() || CarLink.rolls() || Job.wheelsTurn() || Ear.rolls(SystemClock.elapsedRealtime());
    }

    /** Takes out the one that was looked at: the main thread may have changed what is first since then. */
    private static void done(String again, String f) {
        if (again != null) retry = null;
        else if (!first.remove(f) && !queue.remove(f)) idle.remove(f);
    }

    /** Clears codes, saves a setting or resets the oil life: only while the car stands, also when it was tapped before that. */
    private static boolean changesTheCar(String f) {
        return OIL_RESET.equals(f) || (f != null && MENU_SET.matcher(f).matches()) || (isTech(f) && (f.endsWith(" F1 14") || f.startsWith("6C 40 F1 3B")));
    }

    // ---------- the light show ----------

    private static final int DASH = 1, REAR = 2, SHOW_BUSY = 12, SHOW_TRIES = 30;
    private static final long END_AGAIN_MS = 300L, END_SLOW_MS = 5000L, KEPT_MS = 3000L;
    /** no look at the music for so long: dark; for so long: the show is over. The thread that listens can hang inside Android */
    private static final long STALE_MS = 1000L, DEAF_MS = 5000L;
    /** not more than this many in 10 seconds, whatever asks for them */
    private static final long[] shows = new long[130];
    private static int showAt, showBusy;

    /** What belongs to a show, for the thread of the music, the reader's and the main thread: only touched while holding it. */
    private static final class ShowPace {
        private final LightShow.Pace p = new LightShow.Pace();
        private int endTries;
        private long dashEndAt, rearEndAt, since;
        /** it is noted for the next start of the launcher: only now it may go out */
        private boolean kept;

        synchronized void begin(long now) {
            p.fresh();
            kept = false;
            since = now;
        }

        synchronized void lost() {
            p.lost();
        }
    }

    private static final ShowPace pace = new ShowPace();
    /** what the music wants right now. Only the newest counts: there is no queue, or the lights would run behind the song */
    private static volatile int lights;
    private static volatile long lightsAt;
    private static volatile boolean showing;
    /** the modules that still have to hear that it is over; owedBefore: from a launcher that did not get to it */
    private static volatile int owed;
    private static boolean owedBefore, showNoted;
    /** why the last show ended by itself, or "" */
    static volatile String showOver = "";
    /** kept through a crash: a light show has begun, and the car has not confirmed the end of it */
    static Note onShow;

    /** Main thread, at the start of the launcher: the last show never ended. */
    static void showOwed() {
        owedBefore = showNoted = true;
    }

    /** Why nothing can go out now, in words for the screen, or null. */
    static String sendNot() {
        if (!connected) return Same.NO_CAR;
        if (!allowed) return OFF;
        if (CarLink.parked) return KEY_OFF;
        if (!CarLink.talking()) return SLEEPS;
        return check != PASSED ? NOT_READY : null;
    }

    static final String OFF = "Sending to the car is off. It is in Settings, System.", KEY_OFF = "The key is off.", SLEEPS = "The car sleeps. Turn the key on.";

    /** It is one of these, and not something the car has said. */
    static boolean isWhy(String s) {
        return s.equals(Same.NO_CAR) || s.equals(OFF) || s.equals(KEY_OFF) || s.equals(SLEEPS) || s.equals(NOT_READY);
    }

    /** Why it did not go out just now, in words. */
    static String why() {
        String no = sendNot();
        return no != null ? no : NOT_READY;
    }

    static final String NOT_READY = "Not ready yet. Try again in a moment.";

    /** Why there can be no show now, in words for the screen, or null. */
    static String showNot() {
        String no = sendNot();
        return no != null ? no : Car.moving() ? Same.PARKED : null;
    }

    /** Main thread. Returns false when it cannot begin; showNot() says why, or something of before is still being taken back. */
    static boolean showStart() {
        if (showNot() != null || showing || held.busy() || heldBefore != null || owed != 0 || owedBefore) return false;
        final long now = SystemClock.elapsedRealtime();
        showOver = "";
        lights = 0;
        lightsAt = now;
        showBusy = 0;
        pace.begin(now);
        showing = true;
        Runnable go = new Runnable() {
            @Override
            public void run() {
                synchronized (pace) {
                    if (pace.since == now) pace.kept = true;
                }
            }
        };
        showNoted = true;
        if (onShow == null) go.run();
        else onShow.note("on", go);
        return true;
    }

    static boolean showing() {
        return showing;
    }

    /** Any thread, as often as the music is looked at. */
    static void show(int wanted) {
        lights = wanted;
        lightsAt = SystemClock.elapsedRealtime();
    }

    /** Any thread. The car gets its own lights back, whatever ended the show. */
    static void showEnd(String why) {
        synchronized (pace) {
            if (!showing) return;
            showOver = why;
            h.post(tellShow);
            endAgain();
            showing = false;
        }
    }

    private static final Runnable showToldLong = new Runnable() {
        @Override
        public void run() {
            showOver = "";
        }
    }, tellShow = new Runnable() {
        @Override
        public void run() {
            Said.keep(showToldLong);
        }
    };

    private static void endAgain() {
        synchronized (pace) {
            pace.endTries = 0;
            pace.dashEndAt = pace.rearEndAt = 0;
            owed = DASH | REAR;
        }
    }

    /** Nothing can go out for now: the end of the show is kept for the next time the car listens. */
    private static void showCut(String why) {
        showEnd(why);
        synchronized (pace) {
            if (owed == 0) return;
            owed = 0;
        }
        owedBefore = true;
    }

    /** Something still has to go out before the port may be let go. */
    static boolean showUnfinished() {
        return showing || owed != 0 || held.busy() || engine.busy();
    }

    // on the reader's thread

    private static void showCheck(long now) {
        if (Car.moving()) showEnd("the car moves");
        else if (now - lightsAt >= DEAF_MS) showEnd("the music can't be heard any more");
        else synchronized (pace) {
            if (!pace.kept && now - pace.since >= KEPT_MS) showEnd("it did not begin");
        }
    }

    private static String showNext(long now) {
        synchronized (pace) {
            if (showing) return pace.kept ? pace.p.next(now, now - lightsAt < STALE_MS ? lights & LightShow.ALL : 0) : null;
            // what was not confirmed goes out again, for as long as it takes: until then nothing else does
            long again = pace.endTries < SHOW_TRIES ? END_AGAIN_MS : END_SLOW_MS;
            if ((owed & DASH) != 0 && (pace.dashEndAt == 0 || now - pace.dashEndAt >= again)) return LightShow.DASH_END;
            return (owed & REAR) != 0 && (pace.rearEndAt == 0 || now - pace.rearEndAt >= again) ? LightShow.REAR_END : null;
        }
    }

    /** The adapter has taken it. */
    private static void showWent(long now, String f) {
        shows[showAt] = now;
        showAt = (showAt + 1) % shows.length;
        synchronized (pace) {
            pace.p.went(now, f);
            if (!LightShow.isEnd(f)) return;
            pace.endTries++;
            if (LightShow.DASH_END.equals(f)) pace.dashEndAt = now;
            else pace.rearEndAt = now;
        }
    }

    /** The end of it is on the wire. */
    private static void showHeard(String end) {
        synchronized (pace) {
            if (!showing) owed &= ~(LightShow.DASH_END.equals(end) ? DASH : REAR);
        }
    }

    /** Main thread: once both modules have confirmed the end, the note of it goes. */
    private static void showNote() {
        if (!showNoted || showing || owed != 0 || owedBefore) return;
        showNoted = false;
        soon = 0;
        Journal.note("light show: over, the car has its lights back");
        if (onShow != null) onShow.note(null, null);
    }

    // ---------- what is held down: a button, the window switches, an output test ----------

    interface Note {
        /**
         * What the car still has to hear, should the launcher be killed now, with a | between two; null = nothing. kept is
         * called, on any thread, once it is safe on the radio's storage, and not at all when it can't be stored.
         */
        void note(String what, Runnable kept);
    }

    private static final Held held = new Held();
    /** the let-go that could not be sent any more: it is the first thing after the next check that passes */
    private static java.util.List<String> heldBefore;
    private static boolean noted;
    /** kept through a crash */
    static Note onHeld;

    private static boolean isHold(String f) {
        return isSimple(f) || (!onCan(f) && (TestList.isOn(f) || TestList.isHere(f) || JobList.isHold(f)));
    }

    /** What the launcher's own buttons hold; a test or a job has holdLong(). */
    private static boolean isSimple(String f) {
        return Traction.isOurs(f) || CarTest.isOurs(f) || CarDo.isOurs(f) || AtStart.isOurs(f) || (StayOn.here() && StayOn.isOurs(f)) || isOff(f);
    }

    /** What takes something back. */
    private static boolean isOff(String f) {
        return Traction.LET_GO.equals(f) || CarTest.isOff(f) || CarDo.isOff(f) || AtStart.SWEEP_END.equals(f) || StayOn.END.equals(f)
                || (!onCan(f) && (TestList.isOff(f) || JobList.isOff(f)));
    }

    /** Main thread, at the start of the launcher: the last one did not get to let this go. */
    static void heldOwed(String off) {
        java.util.List<String> l = new java.util.ArrayList<String>();
        for (String f : off.split("\\|")) if (isOff(f)) l.add(f);
        if (!l.isEmpty()) heldBefore = l;
        noted = true;
    }

    /**
     * Main thread. Holds one thing down, and lets it go by itself after `most`. Only one at a time, never during a light show.
     * parked: only while the car stands. What comes back is needed to end it; null when it cannot be now, and sendNot() says why.
     */
    static Held.Op hold(String on, String off, long every, long most, boolean parked) {
        return hold(new String[]{on}, new String[]{off}, every, most, parked, false, 0, "");
    }

    /**
     * Several at once. aside: it takes long, and questions go on meanwhile. within: let go, with the words in alone, as soon as
     * heldAlive() was not called for so many ms.
     */
    static Held.Op hold(String[] on, String[] off, long every, long most, boolean parked, boolean aside, long within, String alone) {
        return hold(on, off, every, most, parked, aside, within, alone, null);
    }

    private static Held.Op hold(String[] on, String[] off, long every, long most, boolean parked, boolean aside, long within, String alone, Preparing p) {
        if (p != null && ((p.still && rolls()) || !isHold(p.here) || lingers(false))) return null;
        if (sendNot() != null || showing || owed != 0 || owedBefore || heldBefore != null || (parked && Car.moving())) return null;
        StringBuilder note = new StringBuilder();
        for (int i = 0; i < on.length; i++) {
            if (!(p != null ? isHold(on[i]) : isSimple(on[i]))) return null;
            if (off[i] != null) for (String one : off[i].split("\\|")) if (!isOff(one)) return null;
            if (off[i] != null) note.append(note.length() > 0 ? "|" : "").append(off[i]);
        }
        // what the car has not heard yet stays in the note
        if (held.owes()) note.append(note.length() > 0 ? "|" : "").append(held.owed());
        if (taken != null) note.append(note.length() > 0 ? "|" : "").append(taken);
        final Held.Op o = held.hold(on, off, every, most, parked, aside, within, alone, SystemClock.elapsedRealtime());
        if (o == null) return null;
        if (p != null) {
            // whether the keyless entry computer answers the end of its learning is not known: a Tech 2 never says it
            o.stay(p.here, p.every, !JobList.isHere(p.here));
            if (p.still) o.still();
            o.engineOff(p.turns);
        }
        noted |= note.length() > 0;
        if (note.length() == 0 || onHeld == null) {
            held.kept(o);
            return o;
        }
        // noted before the first message: should the launcher be killed in the middle, its next start lets go
        onHeld.note(note.toString(), new Runnable() {
            @Override
            public void run() {
                held.kept(o);
            }
        });
        return o;
    }

    /**
     * The same for a test of a body computer or a step of a job: it goes on for a while, questions go on next to it, and "we are here"
     * keeps it on. still: it ends the moment anything says that the car moves, also a wheel.
     */
    static Held.Op holdLong(String on, String off, String here, long hereEvery, long most, boolean still, long within, String alone) {
        return holdLong(on, off, here, hereEvery, most, still, within, alone, 0);
    }

    /** every: what switches it on is said again after so many ms, where the Tech 2 does that; 0 = once. */
    static Held.Op holdLong(String on, String off, String here, long hereEvery, long most, boolean still, long within, String alone, long every) {
        return holdLong(on, off, here, hereEvery, most, still, within, alone, every, -1);
    }

    /** turns: only with the engine off, see Held.Op.engineOff(). */
    static Held.Op holdLong(String on, String off, String here, long hereEvery, long most, boolean still, long within, String alone, long every, int turns) {
        Preparing p = new Preparing(here, hereEvery, still, turns);
        return hold(new String[]{on}, new String[]{off}, every, most, still, true, within, alone, p);
    }

    private static final class Preparing {
        final String here;
        final long every;
        final boolean still;
        final int turns;

        Preparing(String here, long every, boolean still, int turns) {
            this.here = here;
            this.every = every;
            this.still = still;
            this.turns = turns;
        }
    }

    /** a single message of a job takes control, or is about to: what gives it back, as it stands in the note; null = none does */
    private static String taken;

    /**
     * Main thread, before a single message of a job takes control: what gives it back is noted for the next start of the launcher, and only
     * then `then` comes, on the main thread. After it giveBack(), or notTaken() when the computer has everything back already.
     */
    static void takes(String off, final Runnable then) {
        if (!JobList.isOff(off)) return;
        taken = off;
        noted = true;
        if (onHeld == null) h.post(then);
        else onHeld.note(allWith(off), new Runnable() {
            @Override
            public void run() {
                h.post(then);
            }
        });
    }

    /** Main thread: nothing of that is left in the car. */
    static void notTaken() {
        taken = null;
        holding();
    }

    /** What is owed from before, what is still on, and this one: everything the next start has to know. */
    private static String allWith(String off) {
        java.util.List<String> all = both(heldBefore, Arrays.asList(held.all().split("\\|")));
        return joined(both(all, java.util.Collections.singletonList(off)));
    }

    /** Main thread: gives control back that a single message of a job has taken. Noted, and said until it was heard, like the end of a hold. */
    static void giveBack(String off) {
        if (!JobList.isOff(off)) return;
        noted = true;
        taken = null;
        boolean now = may();
        if (onHeld != null) onHeld.note(allWith(off), null);
        if (now) held.owe(off, true, true);
        else heldBefore = both(heldBefore, java.util.Collections.singletonList(off));
    }

    /** The next step of the same one goes out in the place of the last: nothing is given back in between. False: it is over. */
    static boolean turnTo(Held.Op o, String on) {
        return isHold(on) && held.turnTo(o, on);
    }

    /** The i-th message of the same one goes out once more. False: it is over. */
    static boolean heldAgain(Held.Op o, int i) {
        return held.again(o, i);
    }

    /** What it holds now is on the wire. */
    static boolean heldSent(Held.Op o) {
        return held.sent(o);
    }

    /** Any thread: whoever holds it is still there. */
    static void heldAlive(Held.Op o) {
        if (o != null) o.alive(SystemClock.elapsedRealtime());
    }

    /** The first message of this one did get out. */
    static boolean heldOut(Held.Op o) {
        return held.out(o);
    }

    /** Why hold() said no, in words. */
    static String heldNot() {
        String no = sendNot();
        return no != null ? no : showing ? "Not during a light show." : held.aside() ? asideNot() : "Not ready yet. Try again in a moment.";
    }

    /** Something is switched on in the car for longer, by a job or because the radio is kept on: no button can hold anything next to it. In words, or null. */
    static String asideNot() {
        return !held.aside() ? null : StayOn.on() ? "Not while the radio is kept on. Stop that first." : "Something else is still running. Stop that first.";
    }

    /** Any thread, as often as wanted: only this one, whatever else may be held by now. */
    static void letGo(Held.Op o, String why) {
        held.letGo(o, why);
        h.post(notes);
    }

    /** What was let go before anything of it went out leaves nothing to take back: then the note of it goes at once. */
    private static final Runnable notes = new Runnable() {
        @Override
        public void run() {
            holding();
            engineNote();
        }
    };

    /** Any thread: whatever is held. For what ends everything: the key is off, the connection is gone. */
    static void letGo(String why) {
        held.letGo(why);
    }

    /** Main thread: this one is held, or the car has not been told yet that it is not any more. */
    static boolean holding(Held.Op o) {
        holding();
        return held.busy(o);
    }

    /**
     * Main thread, for the page: whether the car has it back, in the body or in the engine computer. Held.GIVING: it is on, or the
     * computer has not said yet that it is off. Held.GIVEN: it has. Held.UNSAID: it did not say anything to it, or the connection is gone;
     * it is told again as long as it takes, and lets go by itself.
     */
    static int given(Held.Op o) {
        holding();
        engineNote();
        return o == null ? Held.GIVEN : o.home.given(o);
    }

    /** Main thread: still held, in the body or in the engine computer: nothing has ended it. The end of it may still be on its way. */
    static boolean on(Held.Op o) {
        if (held.on(o) || engine.on(o)) return true;
        // it may have ended before anything of it went out: then there is nothing to take back, and the note of it goes
        holding();
        engineNote();
        return false;
    }

    /** The same for anything. */
    static boolean holding() {
        if (held.busy()) return true;
        // a let-go that still waits for the car keeps its note
        if (noted && taken == null && heldBefore == null && !held.owes()) {
            noted = false;
            soon = 0;
            if (onHeld != null) onHeld.note(null, null);
        }
        return false;
    }

    static long heldAt() {
        return held.lastAt();
    }

    private static void heldCut(String why) {
        java.util.List<String> off = held.cut(why);
        if (!off.isEmpty()) heldBefore = both(heldBefore, off);
        else h.post(notes);
    }

    /** The screen has given up on this one: it does not go out later. */
    static void forget(String frame) {
        dropped = frame;
        queue.remove(frame);
        first.remove(frame);
        if (frame != null && frame.equals(retry)) retry = null;
    }

    /** A job hears at once that its message did not go out, because the car began to move meanwhile. */
    private static void notOut(final String f) {
        h.post(new Runnable() {
            @Override
            public void run() {
                Job.notOut(f, Trial.MOVES);
                if (OIL_RESET.equals(f)) OilReset.moves();
            }
        });
    }

    /** the trouble of an order that did not go out because of that */
    static final String MOVING = "the car is moving";

    /** Why a frame may not go out, or null. The last gate: whatever got into the queue passes here. */
    private static String objection(String f, boolean his, long now) {
        if (LightShow.isShow(f)) {
            if (check != PASSED) return "the check has not passed";
            if (!LightShow.isEnd(f) && (!showing || Car.moving())) return "no show is on, or the car moves";
            return shows[showAt] > 0 && now - shows[showAt] < 10000L ? "too many in ten seconds" : null;
        }
        if (f.equals(jobFrame) && JobList.isBody(f)) {
            if (check != PASSED) return "the check has not passed";
            if (JobList.standing(f) ? rolls() : JobList.changes(f) && Car.moving()) return MOVING;
            return jobs[jobAt] > 0 && now - jobs[jobAt] < 60000L ? "too many in a minute" : null;
        }
        boolean radio = isRadio(f);
        if (!radio && !isRead(f) && !isTech(f) && !isMenu(f)) return "it is not on a list";
        // the check itself is asked once for a connection or a key-on: the limit below must not stand in its way
        if (KEY_POSITION.equals(f)) return check == RUNNING ? null : "no check is running";
        if (check != PASSED) return "the check has not passed";
        if (changesTheCar(f) && Car.moving()) return MOVING;
        long oldest = radio ? settings[settingAt] : his ? taps[tapAt] : questions[questionAt];
        return oldest > 0 && now - oldest < 60000L ? "too many in a minute" : null;
    }
}
