package ctsv.dash;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * All questions for values, of all pages, in one place: "10 22000C" to the engine, "28 2A0121" to the brakes. Whoever looks at a
 * value says how often he wants it, and gets it, or in words why not. Nobody asks for the same thing twice, and nothing is asked
 * any more once nobody looks.
 *
 * Main thread in, main thread out. What goes out next is picked on the reader's thread (next()), after what is held, what has to
 * be given back and the driver's own buttons, see Sender.
 *
 * With the cable alone the engine's own network is visited: over, one to three questions, and back within about 50 ms, and then the
 * body network is listened to for 150 ms, or 75 while something is wanted as fast as it goes. Why these: played over the 26
 * recorded drives, a visit of 26 ms every 75 ms loses a tenth of the car's own news that is said only once, every 150 ms a
 * twentieth, and every 30 ms a fifth.
 */
final class Asks {
    private Asks() {
    }

    interface Heard {
        /** the data alone, without header, service, number and checksum. at: elapsedRealtime of its arrival */
        void answer(String ask, int[] data, long at);

        /** once each time it begins not to come, in words */
        void no(String ask, String why);
    }

    static final class Sub {
        private final String[] asks;
        private final long[] given;
        /** what it has heard last about why each of them does not come, "" = it comes */
        private final String[] told;
        private final int every, rank;
        private final Heard h;
        private final boolean once;
        /** see again() */
        private boolean apart;
        private final long since;
        private volatile boolean over;

        private Sub(String[] asks, int every, int rank, boolean once, Heard h) {
            this.asks = asks.clone();
            this.every = every;
            this.rank = rank;
            this.once = once;
            this.h = h;
            given = new long[asks.length];
            told = new String[asks.length];
            java.util.Arrays.fill(told, "");
            since = SystemClock.elapsedRealtime();
        }

        private int index(String ask) {
            for (int i = 0; i < asks.length; i++) if (asks[i].equals(ask)) return i;
            return 0;
        }

        /** Nobody looks any more. Nothing is called after this. */
        void stop() {
            end(this);
        }
    }

    /** One question, whoever wants it. */
    private static final class One {
        final String ask;
        final ArrayList<Sub> subs = new ArrayList<Sub>();
        long askedAt = -1, notBefore;
        /** so often in a row nothing came, and why */
        int silent;
        String why = "";
        /** the car has said that it does not have it: not asked again on this connection */
        boolean never;
        /** comes in a packet the engine computer sends by itself */
        boolean packet;

        One(String ask) {
            this.ask = ask;
        }

        int every() {
            int e = Integer.MAX_VALUE;
            for (Sub s : subs) e = Math.min(e, s.every);
            return e;
        }

        /** Somebody wants it as fast as it goes. */
        boolean fast() {
            for (Sub s : subs) if (!s.once && s.every <= FAST_MS) return true;
            return false;
        }

        /** nobody else wants it: somebody who looks at it does not wait for the others */
        boolean apart() {
            for (Sub s : subs) if (!s.apart) return false;
            return true;
        }

        int rank() {
            int r = WATCH;
            for (Sub s : subs) r = Math.min(r, s.rank);
            return r;
        }
    }

    /** what is being done in the car right now goes first */
    private static final int JOB = 0, ONCE = 1, WATCH = 2;
    /** wanted at least this often counts as "as fast as it goes" */
    static final int FAST_MS = 100;
    /** how long the body network is heard between two visits, and for how long at most not */
    static final long LISTEN_MS = 150L, LISTEN_FAST_MS = 75L, AWAY_MS = 50L;
    /** what one more question over there takes, and the way back: most of them, in the car */
    private static final long QUESTION_MS = 12L, BACK_MS = 5L;
    /** on the body network: not more often than this, and only while the wire is not fuller than this with it */
    private static final int BODY_MOST = 10;
    private static final double WIRE_MOST = 0.6, QUESTION_WIRE = 0.016;
    private static final long ANSWER_MS = 400L, LOOK_MS = 250L, ONCE_MS = 4000L, FLOOR_MS = 100L, SAME_MS = 40L, SOON_MS = 150L, BUSY_MS = 400L;
    private static final long[] AGAIN_MS = {200L, 1000L, 2000L, 5000L};
    static final String NO_ANSWER = Same.NO_ANSWER;

    private static final Object lock = new Object();
    private static final LinkedHashMap<String, One> all = new LinkedHashMap<String, One>();
    /** out and not answered yet, on the body network (0) and the engine's own (1). PROBE: the question which engine this is */
    private static final One[] flying = new One[2];
    private static final String[] frame = new String[2];
    private static final long[] flyingAt = new long[2];
    private static final One PROBE = new One(Engine.ASK);
    private static final Handler h = new Handler(Looper.getMainLooper());
    private static final long[] bodyAt = new long[BODY_MOST];
    private static int bodyN;
    /** how full the body network is, 0 to 1, as it was heard in the last seconds */
    private static double wire, wireNow;
    private static long wireAt;
    /** the body network has something to say that comes only once: no visits and no questions until then */
    private static volatile long hushUntil, stillUntil;
    private static boolean looking;
    /** the body network was left for the engine last, by the only adapter there is */
    private static volatile long visitAt = -10000L;
    private static final long VISITS_MS = 3000L;
    /** somebody waits for something; for something of the engine, as fast as it goes */
    private static volatile boolean any, anyFast;

    // ---------- the main thread's side ----------

    /** Again and again while somebody looks; every = as often as wanted in ms, 0 = as fast as it goes. */
    static Sub watch(String[] asks, int every, Heard heard) {
        return add(new Sub(asks, Math.max(0, every), WATCH, false, heard));
    }

    /**
     * With the cable alone nothing else is heard until a door has answered, for up to 164 ms. With all of them right after one another a car
     * that begins to roll was taken for one that stands for 1032 ms; with so much between two of them it was 650 at most, over the 26
     * recorded drives and 19 different moments for the first question. The brake computer says the speed about every 112 ms: three times.
     */
    static final long APART_MS = 350L;
    private static long apartAt = -10000L;

    /** For a second look at something that can wait a moment: the cable listens for a while before the next one of these. */
    static Sub again(String ask, int every, Heard heard) {
        Sub s = new Sub(new String[]{ask}, every, WATCH, false, heard);
        s.apart = true;
        return add(s);
    }

    /** The same for one answer. */
    static void again(String ask, Heard heard) {
        Sub s = new Sub(new String[]{ask}, 0, ONCE, true, heard);
        s.apart = true;
        add(s);
    }

    static void once(String ask, Heard heard) {
        add(new Sub(new String[]{ask}, 0, ONCE, true, heard));
    }

    /** For what is being done in the car: before all pages. */
    static Sub job(String[] asks, int every, Heard heard) {
        return add(new Sub(asks, Math.max(0, every), JOB, false, heard));
    }

    static Sub jobOnce(String ask, Heard heard) {
        return add(new Sub(new String[]{ask}, 0, JOB, true, heard));
    }

    private static Sub add(final Sub s) {
        synchronized (lock) {
            for (final String a : s.asks) {
                final String no = AskList.not(a);
                if (no != null) {
                    h.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!s.over) say(s, a, no);
                            if (s.once) s.over = true;
                        }
                    });
                    continue;
                }
                One o = all.get(a);
                if (o == null) {
                    o = new One(a);
                    all.put(a, o);
                }
                o.subs.add(s);
                if (o.subs.size() == 1 || s.once) o.notBefore = Math.min(o.notBefore, SystemClock.elapsedRealtime());
            }
            count();
        }
        if (!looking) {
            looking = true;
            h.postDelayed(look, 1);
        }
        return s;
    }

    private static void end(Sub s) {
        s.over = true;
        synchronized (lock) {
            for (String a : s.asks) {
                One o = all.get(a);
                if (o == null) continue;
                o.subs.remove(s);
                if (o.subs.isEmpty()) all.remove(a);
            }
            count();
        }
    }

    private static void count() {
        boolean fast = false;
        for (One o : all.values()) fast |= AskList.ofEngine(o.ask) && o.fast();
        any = !all.isEmpty();
        anyFast = fast;
    }

    /** Somebody waits for something. */
    static boolean any() {
        return any;
    }

    /** The body network was left for the engine in the last moments. */
    static boolean visits(long now) {
        return now - visitAt < VISITS_MS;
    }

    /** Nobody waits for one answer, and nothing is being done in the car: only values that are looked at, if at all. */
    static boolean free() {
        synchronized (lock) {
            for (One o : all.values()) if (o.rank() != WATCH) return false;
        }
        return true;
    }

    /** Somebody waits for something of the engine, as fast as it goes. */
    static boolean fast() {
        return anyFast;
    }

    private static void say(Sub s, String ask, String no) {
        try {
            s.h.no(ask, no);
        } catch (RuntimeException e) {
            Journal.warn("asks: " + ask, e);
        }
    }

    /** Why nothing can be asked at all now, or this one not, in words; null = it can. */
    private static String not(One o) {
        String no = Sender.sendNot();
        if (no != null) return no;
        if (!AskList.ofEngine(o.ask)) return null;
        if (Engine.asking()) return null;
        no = Engine.not();
        return no != null ? no : AskList.frame(o.ask, Engine.way()) == null ? AskList.NOT_THIS : null;
    }

    /** A few times a second while anybody waits: who has to hear that nothing comes, and why. */
    private static final Runnable look = new Runnable() {
        @Override
        public void run() {
            long now = SystemClock.elapsedRealtime();
            ArrayList<Object[]> tell = new ArrayList<Object[]>();
            synchronized (lock) {
                expire(now);
                for (One o : all.values()) {
                    String no = not(o);
                    boolean soon = Sender.NOT_READY.equals(no);
                    if (no == null && (o.never || o.silent >= 2)) no = o.why;
                    for (Sub s : o.subs) {
                        int i = s.index(o.ask);
                        boolean late = now - s.since >= ONCE_MS;
                        // right after a start the check has not passed yet: that is no news for somebody who can wait a moment
                        boolean news = no != null && !no.equals(s.told[i]) && (!soon || late);
                        if (news || (s.once && late)) {
                            s.told[i] = no != null ? no : Same.noAnswer();
                            tell.add(new Object[]{s, o.ask, s.told[i]});
                        }
                    }
                }
            }
            for (Object[] t : tell) {
                Sub s = (Sub) t[0];
                if (s.over) continue;
                if (s.once) end(s);
                say(s, (String) t[1], (String) t[2]);
            }
            Again.look(now, visits(now) && !Sender.ownEngine());
            looking = any;
            if (looking) h.postDelayed(this, LOOK_MS);
        }
    };

    private static void deliver(String ask, int[] data, long at) {
        ArrayList<Sub> to = new ArrayList<Sub>();
        synchronized (lock) {
            One o = all.get(ask);
            if (o == null) return;
            for (Sub s : new ArrayList<Sub>(o.subs)) {
                int i = s.index(ask);
                // a job reads what it is about to change: only an answer to a question that went out after it began counts
                if (s.rank == JOB && s.given[i] == 0 && o.askedAt < s.since) continue;
                s.told[i] = "";
                // somebody else wants it more often than this one
                if (s.given[i] > 0 && at - s.given[i] < s.every - s.every / 8 - 5) continue;
                s.given[i] = at;
                to.add(s);
            }
        }
        for (Sub s : to) {
            if (s.over) continue;
            if (s.once) end(s);
            try {
                s.h.answer(ask, data.clone(), at);
            } catch (RuntimeException e) {
                Journal.warn("asks: " + ask, e);
            }
        }
    }

    // ---------- the reader's side: what to ask next ----------

    /** So long the body network is heard before the next visit. */
    static long listen() {
        return anyFast ? LISTEN_FAST_MS : LISTEN_MS;
    }

    /** The car says something now that it says only once. */
    static void hush(long now, long ms) {
        hushUntil = Math.max(hushUntil, now + ms);
    }

    /** Many of the car's computers answer now, each once: nothing at all is asked, and nobody goes over to the engine, whoever wants it. */
    static void still(long now, long ms) {
        hush(now, ms);
        stillUntil = now + ms;
    }

    static boolean stillNow(long now) {
        return now < stillUntil;
    }

    static boolean hushed(long now) {
        return now < hushUntil;
    }

    /**
     * What to ask now, as it goes out; null = nothing is due, or it does not fit any more. body, can: which networks this adapter
     * reaches from where it is. away: how long the body network has not been heard already, 0 = it is heard, or somebody else hears it.
     * first: nothing was asked yet since then. However long the way was, one question is worth it.
     */
    static String next(boolean body, boolean can, long away, boolean first, long now) {
        boolean wanted = Engine.wanted(now) || Sender.engineOwes();
        if (!any && !wanted) return null;
        // next to a box the engine's own cable goes on: nobody stops listening for that
        if (stillNow(now) && (body || away > 0)) return null;
        if (!first && away > 0 && away + QUESTION_MS + BACK_MS > AWAY_MS) return null;
        synchronized (lock) {
            expire(now);
            // next to a box nobody stops listening
            boolean hushed = now < hushUntil && (body || away > 0), full = full(now);
            One best = null;
            String bestFrame = null;
            boolean probe = wanted && Engine.way() == Engine.UNKNOWN;
            double most = 0;
            for (One o : all.values()) {
                if (o.never || o.packet || o.subs.isEmpty() || o == flying[0] || o == flying[1]) continue;
                int rank = o.rank();
                if (hushed && rank != JOB) continue;
                String f = null;
                if (AskList.ofEngine(o.ask)) {
                    int way = Engine.way();
                    if (way == Engine.UNKNOWN) {
                        probe = true;
                        continue;
                    }
                    f = AskList.frame(o.ask, way);
                } else f = AskList.frame(o.ask, 0);
                if (f == null || !(Sender.onCan(f) ? can && flying[1] == null : body && !full && flying[0] == null)) continue;
                // the same one twice in one visit tells nothing new
                int every = Math.max((int) SAME_MS, o.every());
                // over there already: what is due in a moment goes along
                long due = o.askedAt < 0 ? 0 : o.askedAt + every - (away > 0 ? Math.min(every / 4, SOON_MS) : 0);
                if (now < Math.max(due, o.notBefore) || (now - apartAt < APART_MS && o.apart())) continue;
                double late = (o.askedAt < 0 ? 1000 : (now - o.askedAt) / (double) Math.max(every, FLOOR_MS)) + (WATCH - rank) * 100000.0;
                if (best != null && late <= most) continue;
                best = o;
                bestFrame = f;
                most = late;
            }
            if (probe && (!hushed || wanted) && flying[0] != PROBE && flying[1] != PROBE) {
                String p = Engine.probe(body && !full, can, now);
                if (p != null && flying[Sender.onCan(p) ? 1 : 0] == null) return p;
            }
            return bestFrame;
        }
    }

    /** The body network has had enough of our questions for the moment. */
    private static boolean full(long now) {
        double left = Math.max(0.03, WIRE_MOST - load(now));
        long gap = (long) Math.max(1000.0 / BODY_MOST, 1000.0 * QUESTION_WIRE / left);
        long last = bodyAt[(bodyN + BODY_MOST - 1) % BODY_MOST], oldest = bodyAt[bodyN];
        return (last > 0 && now - last < gap * 19 / 20) || (oldest > 0 && now - oldest < gap * BODY_MOST);
    }

    /** Every message of the body network that was heard: how full it is. A bit is about 100 us long, and there is a gap after each. */
    static void wire(int bytes, long now) {
        synchronized (lock) {
            load(now);
            wireNow += (bytes + 1) * 0.00077 + 0.0005;
        }
    }

    private static double load(long now) {
        if (now - wireAt >= 1000) {
            wire = now - wireAt < 3000 ? wireNow * 1000 / (now - wireAt) : 0;
            wireNow = 0;
            wireAt = now;
        }
        return wire;
    }

    private static One who(String f) {
        if (f.equals(Engine.ON_CAN) || f.equals(Engine.ON_BODY)) if (Engine.way() == Engine.UNKNOWN) return PROBE;
        for (One o : all.values()) if (f.equals(AskList.frame(o.ask, AskList.ofEngine(o.ask) ? Engine.way() : 0))) return o;
        return null;
    }

    /** The adapter has taken it. */
    static void went(String f, long now) {
        synchronized (lock) {
            int lane = Sender.onCan(f) ? 1 : 0;
            One o = who(f);
            flying[lane] = o;
            frame[lane] = f;
            flyingAt[lane] = now;
            if (o != null) o.askedAt = now;
            if (lane == 1) {
                visitAt = now;
                return;
            }
            if (o != null && o.apart()) apartAt = now;
            bodyAt[bodyN] = now;
            bodyN = (bodyN + 1) % BODY_MOST;
        }
    }

    /** The body network was busy, so it is not out: a moment later again. */
    static void busy(String f, long now) {
        synchronized (lock) {
            if (!f.equals(frame[0]) || flying[0] == null) return;
            if (flying[0] != PROBE) nothing(flying[0], "The car's network is busy.", now);
            flying[0] = null;
        }
    }

    /** Nobody answered in time. On the engine's network the adapter says so itself, see said(). */
    private static void expire(long now) {
        if (flying[0] == null || now - flyingAt[0] < ANSWER_MS) return;
        One o = flying[0];
        flying[0] = null;
        if (o == PROBE) found(false, false, false, now);
        else {
            if (AskList.ofEngine(o.ask) && o.silent >= 3) Engine.doubt();
            nothing(o, Same.noAnswer(), now);
        }
    }

    /** It did not come. The first time it is asked again at once, then more and more seldom, and those who wait hear why. */
    private static void nothing(One o, String why, long now) {
        // what is being done in the car waits for it: that one is asked on and on
        o.notBefore = now + (o.rank() == JOB ? AGAIN_MS[0] : AGAIN_MS[Math.min(o.silent, AGAIN_MS.length - 1)]);
        o.silent++;
        o.why = why;
    }

    private static void refused(One o, int code, long now) {
        nothing(o, AskList.why(code), now);
        o.never = AskList.forGood(code);
        // it is there and talks: it may be able to in a moment
        if (!o.never) o.notBefore = now + BUSY_MS;
    }

    /** The engine has said which one it is, or not: what waited for that may be asked at once. */
    private static void found(boolean onCan, boolean yes, boolean no, long now) {
        Engine.heard(onCan, yes, no, now);
        if (Engine.way() == Engine.UNKNOWN) return;
        for (One o : all.values()) if (AskList.ofEngine(o.ask)) o.notBefore = o.silent = 0;
    }

    private static void answered(One o) {
        o.silent = 0;
        o.notBefore = 0;
    }

    /** Main thread: every message off the body network. */
    static void heard(int[] f, long now) {
        if (f.length < 5 || f[0] != 0x6C || f[1] != Signals.TESTER) return;
        String ask;
        int[] data;
        synchronized (lock) {
            One o = flying[0];
            // also an answer that comes late, or to somebody else's question
            if (o == PROBE && f[2] == Signals.ENGINE) {
                boolean yes = AskList.data(Engine.ASK, f, 3) != null, no = AskList.refused(Engine.ASK, f, 3) >= 0;
                if (yes || no) {
                    flying[0] = null;
                    found(false, yes, no, now);
                }
                return;
            }
            String who = Signals.hex(f[2]) + " ";
            One match = null;
            data = null;
            for (One x : all.values()) {
                if (!x.ask.startsWith(who) || (f[2] == Signals.ENGINE && Engine.way() == Engine.CAN)) continue;
                data = AskList.data(x.ask, f, 3);
                int no = data == null ? AskList.refused(x.ask, f, 3) : -1;
                if (data == null && no < 0) continue;
                if (x == flying[0]) flying[0] = null;
                if (no >= 0) {
                    refused(x, no, now);
                    return;
                }
                match = x;
                break;
            }
            if (match == null) return;
            answered(match);
            ask = match.ask;
        }
        deliver(ask, data, now);
    }

    /**
     * The reader's thread: what the engine computer said to this one on its own network. Returns what the main thread has to do
     * about it, or null.
     */
    static Runnable said(String f, List<int[]> answers, String trouble, final long at) {
        synchronized (lock) {
            final One o = flying[1];
            flying[1] = null;
            if (o == null) return null;
            int[] yes = null;
            int no = -1;
            for (int[] a : answers) {
                int[] d = AskList.data(o.ask, a, 1);
                if (d != null) yes = d;
                else if (no < 0) no = AskList.refused(o.ask, a, 1);
            }
            if (o == PROBE) {
                found(true, yes != null, no >= 0, at);
                return null;
            }
            if (yes == null) {
                if (no >= 0) refused(o, no, at);
                else {
                    if (o.silent >= 3) Engine.doubt();
                    nothing(o, trouble != null ? Engine.SILENT : Same.noAnswer(), at);
                }
                return null;
            }
            answered(o);
            final int[] data = yes;
            if (o.ask.equals(Engine.ASK) && yes.length > 1) {
                Lane.rpm((yes[0] << 8 | yes[1]) / 4, at);
                Ear.rpm((yes[0] << 8 | yes[1]) / 4, at);
            }
            return new Runnable() {
                @Override
                public void run() {
                    deliver(o.ask, data, at);
                }
            };
        }
    }

    // ---------- values that come by themselves ----------

    /** What is wanted so often that the engine computer should send it by itself: numbers of the 2006 engine with a known length. */
    static List<String> forPackets(int most) {
        ArrayList<String> l = new ArrayList<String>();
        synchronized (lock) {
            for (One o : all.values())
                if (l.size() < most && AskList.length(o.ask) > 0 && !o.never && o.fast()) l.add(o.ask);
        }
        return l;
    }

    /** These come by themselves now, and are not asked for as long as they do. */
    static void byThemselves(List<String> asks) {
        synchronized (lock) {
            for (One o : all.values()) o.packet = asks.contains(o.ask);
        }
    }

    /** The reader's thread: one of them came. */
    static Runnable came(final String ask, final int[] data, final long at) {
        synchronized (lock) {
            One o = all.get(ask);
            if (o == null) return null;
            o.askedAt = at;
            answered(o);
        }
        return new Runnable() {
            @Override
            public void run() {
                deliver(ask, data, at);
            }
        };
    }

    // ---------- the connection ----------

    /** Nothing is on its way any more: the connection is gone, or the car sleeps. What the car refused may be another car's no. */
    static void cut() {
        synchronized (lock) {
            flying[0] = flying[1] = null;
            for (One o : all.values()) {
                o.askedAt = -1;
                o.notBefore = 0;
                o.silent = 0;
                o.never = o.packet = false;
            }
            wire = wireNow = 0;
        }
    }

    /** Only the engine's own adapter is gone. */
    static void cutEngine() {
        synchronized (lock) {
            flying[1] = null;
            for (One o : all.values()) if (AskList.ofEngine(o.ask)) o.packet = false;
        }
    }
}
