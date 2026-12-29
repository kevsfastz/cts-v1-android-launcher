package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/**
 * The trouble codes: asks every module at once, collects the answers, clears one module at a time. What they mean is in CodeBook.
 *
 * The engine of 2006 and 2007 also tells its codes on its own network, all of them with their state: read there after the others when
 * the cable can go over, and cleared there. On the body network it only says those of this moment and the stored ones.
 */
final class Codes {
    private Codes() {
    }

    static final String READ_ALL = "6C FE F1 19 1A FF 00";

    static final String[][] MODULES = {
            {"10", "Engine"}, {"28", "Brakes"}, {"58", "Airbag"}, {"60", "Gauge cluster"}, {"40", "Dash"},
            {"42", "Rear body"}, {"99", "Climate"}, {"97", "OnStar"}, {"89", "Satellite radio"}, {"81", "Amplifier"},
            {"86", "Key fobs and tires"}, {"A6", "Seats"}, {"A4", "Door switches"}, {"A0", "Driver door"},
            {"A1", "Passenger door"}, {"A2", "Left rear door"}, {"A3", "Right rear door"}, {"C0", "Anti-theft"}};

    static boolean known(String code) {
        return CodeBook.known(code);
    }

    static String describe(String code) {
        return CodeBook.name(code);
    }

    static final LinkedHashMap<String, List<String>> found = new LinkedHashMap<String, List<String>>();

    static final LinkedHashMap<String, Integer> status = new LinkedHashMap<String, Integer>();
    /** the reader looks at it as well */
    static volatile boolean reading;
    static long readAt;
    /** when a computer has said last that it has cleared its codes */
    static long clearedAt;

    static final LinkedHashMap<String, String> cleared = new LinkedHashMap<String, String>();
    static Runnable onChange;
    private static final Handler H = new Handler(Looper.getMainLooper());
    /** so long they have for their answers, from the moment in which the request is on the wire; and so long it may take to get there */
    static final long HEARS_MS = 1900L;
    /** all of them have answered long before this, within 0.6 s in the recordings: then they are asked a second time */
    private static final long AGAIN_MS = 1000L;
    private static final long READ_MS = 3000L, OUT_MS = 10000L, CLEAR_MS = 3000L, ENGINE_MS = 6000L;
    private static final String ENGINE = "10";
    /** the engine's codes on its own network: not asked, being read, all there, or not all of them */
    static final int NOT = 0, READING = 1, WHOLE = 2, FAILED = 3;
    static int engine = NOT;
    /** by "10" and the code: how it fails, the second half of the code on newer cars */
    static final LinkedHashMap<String, Integer> type = new LinkedHashMap<String, Integer>();
    private static int again;
    /** it was asked which engine this is */
    private static boolean looked;
    private static final long FIND_MS = 700L;

    static boolean readAll() {
        // all of them are being cleared, and are read right after that
        if (ClearAll.clears()) return true;
        // the one that goes on is as good as a new one, but not when something was cleared while it went on
        if (reading) {
            more |= clearedAt >= readAt;
            return true;
        }
        if (!Sender.techNow()) return false;
        // the engine's list of the last time is not wanted any more
        Sender.withdraw(READ);
        found.clear();
        cleared.clear();
        status.clear();
        type.clear();
        engine = NOT;
        again = 0;
        reading = true;
        readAt = SystemClock.elapsedRealtime();
        looked = went = more = false;
        asks = outs = once = 0;
        long wait = overAt == 0 ? 0 : Math.max(0, overAt + REST_MS - readAt);
        Asks.hush(readAt, wait + READ_MS - 200);
        H.removeCallbacks(first);
        H.removeCallbacks(second);
        H.removeCallbacks(readDone);
        H.removeCallbacks(engineLate);
        H.postDelayed(readDone, wait + OUT_MS);
        if (wait > 0) H.postDelayed(first, wait);
        else first.run();
        tell();
        return true;
    }

    /**
     * One that began a second after the last one had ended heard only 15 of 18 (12/26/2026), and right after a read the doors are asked what was
     * missed meanwhile. So the last one is really over first, and nobody else asks anything until this one is out.
     */
    private static final long REST_MS = 2000L;
    private static long overAt;
    /** the computers that have answered such a request in this connection: they are there */
    private static final java.util.HashSet<String> there = new java.util.HashSet<String>();
    /** how many had answered when they were asked for the second time */
    private static int once;

    /** one of this read's own requests has left: only from then on an answer is one to it. The reader's thread sets it. */
    static volatile boolean went;
    /** how many of them are known to be on the wire */
    private static int outs;
    /** somebody wants another read after this one */
    private static boolean more;

    private static final Runnable first = new Runnable() {
        @Override
        public void run() {
            if (!reading || asks > 0) return;
            // fans that run go on: the engine computer hears that we are here right before, and then nothing goes over there for a while
            Sender.hereFirst();
            asks = 1;
            if (Sender.tech(READ_ALL)) return;
            // the key was turned off meanwhile
            H.removeCallbacks(readDone);
            readDone.run();
        }
    };

    /** how often all of them were asked for this list */
    private static int asks;

    /** Main thread: the request is on the wire, and their time begins. */
    static void out() {
        if (!reading) return;
        outs++;
        if (engine != NOT || looked) return;
        H.removeCallbacks(readDone);
        H.removeCallbacks(second);
        if (asks == 1) H.postDelayed(second, AGAIN_MS);
        long rest = asks > 1 ? READ_MS - AGAIN_MS : READ_MS;
        // nobody asks anything until it is clear whether they are asked once more
        Asks.hush(SystemClock.elapsedRealtime(), rest + 100L);
        H.postDelayed(readDone, rest);
    }

    /**
     * With so many at once a message gets lost now and then, and nobody can see that: a list has an end, but no word for how long it is. So
     * everybody is asked twice, and what was heard in either counts. A Tech 2 asks every half second for as long as its page is there.
     */
    private static final Runnable second = new Runnable() {
        @Override
        public void run() {
            if (!reading || engine != NOT || looked || asks != 1) return;
            once = found.size();
            Sender.hereFirst();
            if (!Sender.tech(READ_ALL)) return;
            asks++;
            // it may have to wait for something more important: their time begins when it is out
            H.removeCallbacks(readDone);
            H.postDelayed(readDone, OUT_MS);
        }
    };

    private static final Runnable readDone = new Runnable() {
        @Override
        public void run() {
            // not one of them, and the car is heard, or one that is there has said nothing both times: that is no answer. They are asked
            // once more before anybody says so
            if (engine == NOT && !looked && asks < 3 && (found.isEmpty() || !found.keySet().containsAll(there)) && Sender.tech(READ_ALL)) {
                H.removeCallbacks(second);
                Sender.hereFirst();
                Asks.hush(SystemClock.elapsedRealtime(), READ_MS - AGAIN_MS);
                asks = 3;
                java.util.TreeSet<String> not = new java.util.TreeSet<String>(there);
                not.removeAll(found.keySet());
                Journal.note("codes: asked a third time, " + (found.isEmpty() ? "nobody answered" : "no answer from " + not));
                H.postDelayed(this, OUT_MS);
                return;
            }
            if (engine == NOT && !looked && Engine.way() == Engine.UNKNOWN && Engine.reaches()) {
                looked = true;
                Engine.want(SystemClock.elapsedRealtime() + FIND_MS);
                H.postDelayed(this, FIND_MS);
                return;
            }
            if (engine == NOT && engineToo()) return;
            // one that is still in the line is not wanted any more: it would come in the middle of whatever is done next
            if (outs < asks) Sender.forget(READ_ALL);
            reading = false;
            overAt = SystemClock.elapsedRealtime();
            Journal.note(outs == 0 ? "codes: not read, the request did not go out" : "codes: read, " + found.size() + " modules answered, " + once + " the first time: " + summary());
            java.util.LinkedHashSet<String> now = new java.util.LinkedHashSet<String>();
            for (String m : found.keySet()) for (String c : found.get(m)) now.add(m + " " + c);
            ServiceLog.codes(now, found.keySet());
            if (airBag) airBagSaid(found.get(CodeSort.AIR_BAG));
            tell();
            if (more) readAll();
        }
    };

    // ---------- the air bag lamp, when nobody has heard whether it went out ----------

    private static boolean airBag;

    /** Its computer is only ever asked for its codes: whether one of them is there now says the same as the lamp. */
    static void airBag() {
        airBag = true;
        if (!readAll()) airBagSaid(null);
    }

    private static void airBagSaid(List<String> codes) {
        airBag = false;
        boolean now = false;
        if (codes != null) for (String c : codes) now |= current(CodeSort.AIR_BAG, c);
        CarState car = CarLink.state();
        if (car != null) car.airBagSaid(codes == null ? null : (Boolean) now);
    }

    /** The engine's own network, after the others: over there nobody hears their answers. False: this car or adapter has none. */
    private static boolean engineToo() {
        if (!Sender.engineOrder(JobList.CODES, READ)) return false;
        engine = READING;
        H.removeCallbacks(engineLate);
        H.postDelayed(engineLate, ENGINE_MS);
        return true;
    }

    private static final Runnable engineLate = new Runnable() {
        @Override
        public void run() {
            if (engine != READING) return;
            Sender.withdraw(READ);
            engine = FAILED;
            readDone.run();
        }
    };

    private static final Sender.Reply READ = new Sender.Reply() {
        @Override
        public void said(List<int[]> answers, String trouble) {
            if (engine != READING) return;
            Read r = read(answers);
            // the list has an end of its own: without that one some of them may be missing
            if (!r.whole && ++again < 3 && Sender.engineOrder(JobList.CODES, this)) return;
            if (r.whole || !r.codes.isEmpty()) {
                List<String> l = found.get(ENGINE);
                if (l == null || r.whole) found.put(ENGINE, l = new ArrayList<String>());
                for (int[] c : r.codes) {
                    String name = code(c[0] >> 8, c[0] & 255);
                    // supported and nothing more: it never failed
                    if ((c[2] & (CURRENT | STORED | SINCE_CLEAR)) == 0) continue;
                    if (!l.contains(name)) l.add(name);
                    status.put(ENGINE + name, c[2]);
                    type.put(ENGINE + name, c[1]);
                }
            }
            engine = r.whole ? WHOLE : FAILED;
            H.removeCallbacks(engineLate);
            readDone.run();
        }
    };

    /** the state of a code: failed in the last test, failed since they were cleared, stored */
    static final int CURRENT = 0x02, SINCE_CLEAR = 0x08, STORED = 0x10;

    static final class Read {
        /** {code, how it fails, state} */
        final ArrayList<int[]> codes = new ArrayList<int[]>();
        /** the end of the list came */
        boolean whole;
    }

    /** What the engine computer says to "all codes": one message for each, 81, the code, how, the state; code 0 is the end. */
    static Read read(List<int[]> answers) {
        Read r = new Read();
        for (int[] a : answers) {
            if (a.length < 6 || a[0] != ObdLinkAdapter.PACKETS || a[1] != ObdLinkAdapter.CODE) continue;
            if ((a[2] | a[3]) == 0) r.whole = true;
            else r.codes.add(new int[]{a[2] << 8 | a[3], a[4], a[5]});
        }
        return r;
    }

    /** The engine's codes are cleared where they are read: on its own network, and there with everything it stored about them. */
    private static final Sender.Reply CLEARED = new Sender.Reply() {
            @Override
            public void said(List<int[]> answers, String trouble) {
                if (!"Clearing".equals(cleared.get(ENGINE))) return;
                String how = "No answer";
                for (int[] a : answers) {
                    if (a.length > 1 && a[1] == 0x44) how = "Cleared";
                    else if (a.length > 3 && a[1] == 0x7F && a[2] == 0x04 && a[3] != 0x78) how = "Refused";
                }
                cleared.put(ENGINE, how);
                if (how.equals("Cleared")) {
                    gone(ENGINE);
                    ServiceLog.cleared(ENGINE);
                }
                Journal.note("codes: engine, " + how);
                tell();
            }
    };

    /** The computer has said so: what it had is gone. What is left, or comes back at once, is read again a moment later. */
    private static void gone(String module) {
        List<String> l = found.get(module);
        if (l != null) for (String c : l) {
            status.remove(module + c);
            type.remove(module + c);
        }
        found.put(module, new ArrayList<String>());
        clearedAt = SystemClock.elapsedRealtime();
    }

    /** Another connection may be another car, or this one after somebody has repaired it. */
    static void forget() {
        H.removeCallbacks(first);
        H.removeCallbacks(second);
        overAt = 0;
        more = false;
        there.clear();
        H.removeCallbacks(readDone);
        H.removeCallbacks(engineLate);
        found.clear();
        cleared.clear();
        status.clear();
        type.clear();
        engine = NOT;
        reading = airBag = false;
        readAt = clearedAt = 0;
        tell();
    }

    /** The car is in the middle of something a read would come into: a test, a job, or a clear that has not been answered yet. */
    static boolean taken() {
        return ClearAll.on() || cleared.containsValue("Clearing") || Job.busy() || Trial.on() || Trial.compares();
    }

    private static final LinkedHashMap<String, Object> clearing = new LinkedHashMap<String, Object>();

    static boolean clear(final String module) {
        boolean own = ENGINE.equals(module) && Engine.way() == Engine.CAN;
        // as with the others: only while the car stands
        if (own && Car.moving()) return false;
        if (!(own ? Sender.engineOrder(JobList.CLEAR, CLEARED) : Sender.tech("6C " + module + " F1 14"))) return false;
        cleared.put(module, "Clearing");
        // a second try has a time of its own
        final Object mine = new Object();
        clearing.put(module, mine);
        H.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (clearing.get(module) == mine && "Clearing".equals(cleared.get(module))) {
                    Sender.forget("6C " + module + " F1 14");
                    if (ENGINE.equals(module)) Sender.withdraw(CLEARED);
                    cleared.put(module, "No answer");
                    tell();
                }
            }
        }, CLEAR_MS);
        tell();
        return true;
    }

    static void heard(String bytes) {
        if (bytes == null || !bytes.startsWith("6C F1 ")) return;
        String[] b = bytes.split(" ");
        if (b.length < 4) return;
        String module = b[2];
        if (b[3].equals("59") && b.length >= 6) {
            // a job asks the brakes for their codes in between: that is not the list of all of them
            if (Job.busy() && !reading) return;
            // a late one to the last read, or to somebody else: what it says may be over
            if (reading && !went) return;
            if (reading) there.add(module);
            int hi = Integer.parseInt(b[4], 16), lo = Integer.parseInt(b[5], 16);
            List<String> l = found.get(module);
            if (l == null) {
                l = new ArrayList<String>();
                found.put(module, l);
            }
            if (hi != 0 || lo != 0) {
                String c = code(hi, lo);
                if (!l.contains(c)) l.add(c);
                if (b.length >= 7) status.put(module + c, Integer.parseInt(b[6], 16));
            }
            tell();
        } else if (b[3].equals("54")) {
            cleared.put(module, "Cleared");
            gone(module);
            ServiceLog.cleared(module);
            Journal.note("codes: " + name(module) + " cleared");
            tell();
        } else if (b[3].equals("7F") && b.length >= 5 && b[4].equals("14")) {
            cleared.put(module, "Refused");
            Journal.note("codes: " + name(module) + " refused the clear: " + bytes);
            tell();
        }
    }

    static String code(int hi, int lo) {
        return "PCBU".charAt(hi >> 6) + String.format(Locale.US, "%d%X%02X", (hi >> 4) & 3, hi & 15, lo);
    }

    static String name(String module) {
        for (String[] m : MODULES) if (m[0].equals(module)) return m[1];
        return "Module " + module;
    }

    static String text(String module) {
        String c = cleared.get(module);
        if (c != null) return c;
        List<String> l = found.get(module);
        if (l == null) return reading ? "..." : (readAt == 0 ? "--" : "No answer");
        if (l.isEmpty()) return "No codes";

        List<String> o = new ArrayList<String>();
        for (String x : l) if (current(module, x)) o.add(x + " now");
        for (String x : l) if (!current(module, x)) o.add(x);
        if (o.size() <= 2) return join(o, o.size());
        int now = 0;
        for (String x : l) if (current(module, x)) now++;
        return o.size() + " codes" + (now > 0 ? ", " + now + " now" : "");
    }

    static boolean current(String module, String code) {
        Integer st = status.get(module + code);
        return st != null && (st & 0x02) != 0;
    }

    static String all(String module) {
        List<String> l = found.get(module);
        return l == null ? "" : join(l, l.size());
    }

    private static String join(List<String> l, int n) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < n; i++) s.append(i == 0 ? "" : ", ").append(l.get(i));
        return s.toString();
    }

    private static String summary() {
        StringBuilder s = new StringBuilder();
        for (String m : found.keySet()) s.append(name(m)).append(' ').append(all(m).length() == 0 ? "none" : all(m)).append("; ");
        return s.toString();
    }

    private static void tell() {
        if (onChange != null) onChange.run();
    }
}
