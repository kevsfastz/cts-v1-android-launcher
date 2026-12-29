package ctsv.dash;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;

import static ctsv.dash.LinkTests.BOX_AND_CABLE;
import static ctsv.dash.LinkTests.CABLE;
import static ctsv.dash.LinkTests.KIND;
import static ctsv.dash.LinkTests.OLD_BOX;
import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.same;

/**
 * The first half minute after a start or after the key. The launcher asks and says a lot by itself then, up to 32 messages, and with the
 * cable each takes half a second. On 12/26/2026 somebody read the trouble codes in that time: "0 modules", twice, and a minute later 18.
 */
final class StartTests {
    private StartTests() {
    }

    static void all() {
        for (int kind = 0; kind < 3; kind++) {
            for (int key = 0; key < 2; key++) codes(kind, key == 1);
            search(kind);
            again(kind);
            follows(kind);
            old(kind);
            alone(kind);
            late(kind);
            cleared(kind);
            twice(kind);
            limit(kind);
            battery(kind);
            whole(kind);
        }
    }

    private static int count(List<String> l, String s) {
        int n = 0;
        for (String x : l) if (x.equals(s)) n++;
        return n;
    }

    /** All of the car's computers but the engine's, which has its list on its own network, or says it here in an older car. */
    private static final class Computers implements java.util.function.Consumer<String> {
        final Rig r;
        final java.util.function.Consumer<String> before;
        private final ArrayList<String> later = new ArrayList<String>();
        private long at;
        /** so many requests are not answered by anybody, and so many not by this one */
        int deaf, silent;
        String who = "";
        /** when each request went out */
        final ArrayList<Long> asked = new ArrayList<Long>();

        Computers(Rig r) {
            this.r = r;
            before = r.device.module;
            r.device.module = this;
        }

        @Override
        public void accept(String f) {
            if (before != null) before.accept(f);
            if (f.equals(Codes.READ_ALL)) asked.add(SystemClock.now);
            if (f.equals(Codes.READ_ALL) && deaf-- <= 0) {
                later.clear();
                boolean quiet = silent-- > 0;
                for (String[] m : Codes.MODULES) if ((!m[0].equals("10") || r.ls6) && !(quiet && m[0].equals(who))) later.add("6C F1 " + m[0] + " 59 00 00 FF");
                // the cable waits for the first six itself
                for (int i = 0; i < 6; i++) r.device.hear(later.remove(0));
                at = SystemClock.now + 200;
            }
            // the others one after the other, over a second
            if (later.isEmpty() || SystemClock.now < at) return;
            at = SystemClock.now + 80;
            r.device.hear(later.remove(0));
        }
    }

    /** lateKey: the launcher is there first, and the key comes on nine seconds later. */
    private static Rig start(int kind, boolean lateKey) {
        return start(kind, lateKey ? 9000 : 0);
    }

    private static Rig start(int kind, long keyAfter) {
        // the limits of the last one are over
        SystemClock.now += 61000;
        Car.moves = false;
        Rig.fresh();
        Rig r = new Rig(kind == CABLE, kind == CABLE ? new Rig.Ecu() : null);
        if (kind != CABLE) ((Rig.Box) r.device).takes = 15;
        if (kind == OLD_BOX) {
            r.ls6();
            r.ls6 = true;
        }
        if (kind == BOX_AND_CABLE) r.plug(new Rig.Ecu());
        r.step = 4;
        r.off();
        if (keyAfter > 0) {
            r.device.answers.put(Sender.KEY_POSITION, "28 FF 40 06 01 0A 0A");
            r.run(keyAfter, true);
            r.device.answers.put(Sender.KEY_POSITION, "28 FF 40 06 07 0A 0A");
        }
        // the car says it until the cable listens
        for (int i = 0; i < 40 && !r.events.contains("key on"); i++) {
            r.device.hear("28 FF 40 06 07 0A 0A");
            r.run(40, true);
        }
        return r;
    }

    /** So many ms from now the air bag lamp comes on, and 6.6 s later it goes out. */
    private static void lamp(long after) {
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        for (int i = 0; i < 2; i++) {
            final String f = i == 0 ? "8A EA 58 A0 94 50" : "8A EA 58 20 94 01";
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    Rig.car.frame(Signals.bytes(f), SystemClock.now);
                }
            }, after + 6600 * i);
        }
    }

    private static long read(Rig r) {
        long t = SystemClock.now;
        for (int i = 0; i < 400 && Codes.reading; i++) r.run(100, true);
        return SystemClock.now - t;
    }

    /** Whenever somebody taps, all of them are there, and it does not take longer than later on. */
    private static void codes(int kind, boolean lateKey) {
        String w = KIND[kind] + (lateKey ? "the key comes later, " : "the key is on, ");
        for (int lamp = 0; lamp < 2; lamp++) for (int at = lateKey ? 1 : 3; at <= 25; at += 2) {
            Rig r = start(kind, lateKey);
            Computers c = new Computers(r);
            // the second time the air bag lamp tries itself meanwhile, as at every key
            if (lamp == 1) lamp(1300);
            r.run(at * 1000L, true);
            check(w + "read after " + at + " s", Codes.readAll());
            long took = read(r);
            same(w + "all of them after " + at + " s: " + Codes.found.keySet(), Codes.MODULES.length, Codes.found.size());
            // the engine's own list waits until that lamp is out
            check(w + "in " + took + " ms", took <= (lamp == 1 ? 7500 : 6500));
            same(w + "asked twice", 2, count(r.device.onBus, Codes.READ_ALL));
        }
    }

    /** Nobody goes over to the engine while they answer, also when somebody wants to know right then which engine this is. */
    private static void search(int kind) {
        String w = KIND[kind] + "the engine is looked for meanwhile: ";
        for (int wants = 0; wants < 8; wants++) {
            Rig r = start(kind, false);
            Computers c = new Computers(r);
            r.run(12000, true);
            LinkTests.Got g = new LinkTests.Got();
            Asks.Sub s = null;
            check(w + "read", Codes.readAll());
            // in one of these moments one of them answers
            if (wants > 2) r.run(700 + 16 * wants, true);
            if (wants != 1) Engine.want(SystemClock.now + 3000);
            if (wants == 2) s = Asks.watch(new String[]{Engine.ASK}, 0, g);
            read(r);
            same(w + "all of them, " + wants + ": " + Codes.found.keySet(), Codes.MODULES.length, Codes.found.size());
            if (s != null) {
                r.run(3000, true);
                check(w + "and the engine after that: " + g.no, g.n(Engine.ASK) > 5);
                s.stop();
            }
        }
    }

    /** Not one has answered to either, and the car is heard: asked once more by itself, and then never again. */
    private static void again(int kind) {
        String w = KIND[kind] + "nobody answers: ";
        for (int deaf = 1; deaf <= 3; deaf++) {
            Rig r = start(kind, false);
            Computers c = new Computers(r);
            c.deaf = deaf;
            r.run(12000, true);
            check(w + "read", Codes.readAll());
            read(r);
            int others = Codes.found.size() - (Codes.found.containsKey("10") ? 1 : 0);
            same(w + "how many are there, " + deaf, deaf < 3 ? Codes.MODULES.length - 1 : 0, others);
            r.run(15000, true);
            same(w + "asked for how often, " + deaf, deaf == 1 ? 2 : 3, count(r.device.onBus, Codes.READ_ALL));
        }
    }

    /**
     * 12/26/2026: a read that began a second after the last one had ended heard 15 of 18, and three of them said nothing both times. A new
     * one waits until the last one is really over, and who has answered before and is silent now is asked once more.
     */
    private static void follows(int kind) {
        String w = KIND[kind] + "read again: ";
        for (int gap : new int[]{0, 1000, 5000}) {
            Rig r = start(kind, false);
            Computers c = new Computers(r);
            r.run(12000, true);
            check(w + "read", Codes.readAll());
            r.run(300, true);
            check(w + "somebody taps twice", Codes.readAll());
            read(r);
            long over = SystemClock.now;
            same(w + "that is one read", 2, c.asked.size());
            r.run(gap, true);
            int bus = r.device.onBus.size();
            check(w + "again", Codes.readAll());
            check(w + "and it says so at once", Codes.reading && Codes.text("40").equals("..."));
            for (int i = 0; i < 100 && c.asked.size() == 2; i++) r.run(50, true);
            long waited = c.asked.get(2) - over;
            check(w + "it waits until the last one is over, " + gap + ": " + waited, waited >= 1890 && waited <= Math.max(2000, gap) + 400);
            int others = 0;
            for (String f : r.device.onBus.subList(bus, r.device.onBus.size())) if (f.startsWith("6C ") && !f.equals(Codes.READ_ALL) && !f.equals("6C 10 F1 3F")) others++;
            same(w + "nobody else asks anything until then: " + r.device.onBus.subList(bus, r.device.onBus.size()), 0, others);
            read(r);
            same(w + "all of them, " + gap + ": " + Codes.found.keySet(), Codes.MODULES.length, Codes.found.size());
            // one that was there says nothing: to both, to all three
            for (int n = 2; n <= 3; n++) {
                r.run(5000, true);
                c.asked.clear();
                c.who = "A1";
                c.silent = n;
                check(w + "once more", Codes.readAll());
                read(r);
                same(w + "one says nothing to the first " + n, n == 2, Codes.found.containsKey("A1"));
                same(w + "it is asked three times, and not on and on", 3, c.asked.size());
                same(w + "the others are all there", Codes.MODULES.length - (n == 2 ? 0 : 1), Codes.found.size());
            }
            // the key goes off while it waits: it ends, and does not say for ten seconds that it reads
            check(w + "and again", Codes.readAll());
            Sender.disconnected();
            read(r);
            check(w + "without the car it is over soon: " + (SystemClock.now - Codes.readAt), SystemClock.now - Codes.readAt <= 4000);
        }
        // the next car does not have it at all
        Rig r = start(kind, false);
        Computers c = new Computers(r);
        c.who = "A1";
        c.silent = 99;
        r.run(12000, true);
        check(w + "another car", Codes.readAll());
        read(r);
        same(w + "nobody waits for what the last car had", "2 " + (Codes.MODULES.length - 1), c.asked.size() + " " + Codes.found.size());
    }

    /** What comes before the new read has asked anybody is not in its list, and nobody counts as there because of it. */
    private static void old(int kind) {
        String w = KIND[kind] + "an old answer: ";
        Rig r = start(kind, false);
        Computers c = new Computers(r);
        r.run(12000, true);
        check(w + "read", Codes.readAll());
        read(r);
        c.asked.clear();
        c.who = "40";
        c.silent = 2;
        check(w + "again, right after it", Codes.readAll());
        r.run(500, true);
        r.device.hear("6C F1 40 59 04 46 11");
        r.run(500, true);
        check(w + "nothing went out yet, and nothing is in the list: " + Codes.found, c.asked.isEmpty() && Codes.found.isEmpty());
        read(r);
        same(w + "it is asked for a third time, because it has not answered this read", 3, c.asked.size());
        check(w + "and what stands there is what it said now: " + Codes.found.get("40"), Codes.found.containsKey("40") && Codes.found.get("40").isEmpty());
        same(w + "all of them", Codes.MODULES.length, Codes.found.size());
        // the key goes off before anything went out: nobody was asked, and that is no list without codes
        r.run(300, true);
        check(w + "once more", Codes.readAll());
        Sender.disconnected();
        read(r);
        check(w + "not one has answered: " + Codes.found, Codes.found.isEmpty() && Codes.text("40").equals("No answer") && c.asked.size() == 3);
    }

    /** From the first request to the last answer nobody else asks anything, whoever wants something. A button still goes out at once. */
    private static void alone(int kind) {
        String w = KIND[kind] + "nobody else: ";
        for (int button = 0; button < 2; button++) {
            Rig r = start(kind, false);
            for (String p : new String[]{"20", "31"}) r.device.answers.put("6C 28 F1 2A 01 " + p, "6C F1 28 6A " + p + " 00 00 00 00 00 00");
            Computers c = new Computers(r);
            r.run(12000, true);
            check(w + "read", Codes.readAll());
            read(r);
            r.run(6000, true);
            LinkTests.Got g = new LinkTests.Got();
            Asks.Sub s = Asks.watch(new String[]{"28 2A0120", "28 2A0131", "40 2A0110"}, 300, g);
            r.run(3000, true);
            c.asked.clear();
            c.who = "A1";
            c.silent = 2;
            check(w + "read", Codes.readAll());
            for (int i = 0; i < 100 && c.asked.isEmpty(); i++) r.run(10, true);
            int bus = r.device.onBus.size();
            for (int n = 1; n <= 3; n++) {
                for (int i = 0; i < 500 && c.asked.size() < n; i++) r.run(10, true);
                // the launcher wants to know how full the battery is, in the middle of the answers
                r.run(100, true);
                Sender.question(Sender.VOLTAGE);
                if (button == 1 && n == 1) {
                    Held.Op o = Sender.hold(Traction.PRESS, Traction.LET_GO, 0, 300, false);
                    check(w + "a button", o != null);
                    long at = SystemClock.now;
                    while (SystemClock.now - at < 3000 && !r.device.onBus.subList(bus, r.device.onBus.size()).contains(Traction.PRESS)) r.run(10, true);
                    // the cable hears the answers of its own request to the end
                    check(w + "a button does not wait: " + (SystemClock.now - at), SystemClock.now - at <= 600);
                }
            }
            r.run(1700, true);
            List<String> out = new ArrayList<String>(r.device.onBus.subList(bus, r.device.onBus.size()));
            out.removeIf(f -> f.equals(Codes.READ_ALL) || Traction.isOurs(f));
            same(w + "asked three times", 3, c.asked.size());
            // between two requests the answers are in, and the battery has its turn
            out.remove(Sender.VOLTAGE);
            out.remove(Sender.VOLTAGE);
            same(w + "nothing in between", "[]", out.toString());
            read(r);
            same(w + "all of them: " + Codes.found.keySet(), Codes.MODULES.length, Codes.found.size());
            r.run(5000, true);
            check(w + "after that they have their answers again, and the battery too", g.no.isEmpty() && g.n("28 2A0120") + g.n("40 2A0110") > 5 && r.device.onBus.contains(Sender.VOLTAGE));
            s.stop();
        }
    }

    /** Something more important holds up the second request: the read waits for it, and when it takes too long it does not go out any more. */
    private static void late(int kind) {
        String w = KIND[kind] + "held up: ";
        for (int ms : new int[]{4000, 14000}) {
            Rig r = start(kind, false);
            Computers c = new Computers(r);
            c.who = "A1";
            c.silent = 1;
            r.run(12000, true);
            check(w + "read", Codes.readAll());
            for (int i = 0; i < 200 && c.asked.isEmpty(); i++) r.run(10, true);
            r.run(800, true);
            Held.Op o = Sender.hold(Traction.PRESS, Traction.LET_GO, Traction.AGAIN_MS, ms, false);
            check(w + "a button is held", o != null);
            read(r);
            long over = SystemClock.now;
            same(w + "all of them, or without the one that was silent, " + ms + ": " + Codes.found.keySet(), ms < 10000, Codes.found.containsKey("A1"));
            r.run(9000, true);
            same(w + "asked so often", ms < 10000 ? 2 : 1, c.asked.size());
            check(w + "nothing after the end", c.asked.get(c.asked.size() - 1) < over);
        }
    }

    /** Cleared while a read goes on: what it has heard may be from before that, so another one follows, once. */
    private static void cleared(int kind) {
        String w = KIND[kind] + "cleared meanwhile: ";
        for (int clear = 0; clear < 2; clear++) {
            Rig r = start(kind, false);
            r.device.answers.put("6C 40 F1 14", "6C F1 40 54");
            Computers c = new Computers(r);
            r.run(12000, true);
            check(w + "read", Codes.readAll());
            for (int i = 0; i < 500 && c.asked.size() < 2; i++) r.run(10, true);
            r.run(1200, true);
            if (clear == 1) check(w + "cleared", Codes.clear("40"));
            r.run(300, true);
            check(w + "still reading", Codes.reading);
            check(w + "read again", Codes.readAll());
            check(w + "and again", Codes.readAll());
            for (int i = 0; i < 200; i++) r.run(100, true);
            same(w + "so many requests", clear == 1 ? 4 : 2, c.asked.size());
            check(w + "it is over", !Codes.reading && Codes.found.size() == Codes.MODULES.length);
        }
    }

    /** What is in one line already does not go into the other one as well. And the adapter is not changed while an answer is on its way. */
    private static void twice(int kind) {
        String w = KIND[kind] + "in line: ";
        Rig r = start(kind, false);
        r.run(20000, true);
        check(w + "nothing on", Sender.nothingOn());
        int bus = r.device.onBus.size();
        // the start's own questions come eight seconds after the key, and everything waits for a button
        Sender.keyOn();
        r.run(7000, true);
        Held.Op o = Sender.hold(Traction.PRESS, Traction.LET_GO, Traction.AGAIN_MS, 3000, false);
        check(w + "a button", o != null);
        r.run(500, true);
        check(w + "the battery", Sender.question(Sender.VOLTAGE));
        r.run(4000, true);
        same(w + "asked once", 1, count(r.device.onBus.subList(bus, r.device.onBus.size()), Sender.VOLTAGE));
        r.run(20000, true);
        check(w + "nothing on", Sender.nothingOn());
        check(w + "clear", Codes.clear("40"));
        for (int i = 0; i < 300 && !r.device.onBus.contains("6C 40 F1 14"); i++) r.run(2, true);
        for (int i = 0; i < 25; i++) {
            check(w + "its answer may still come", !Sender.nothingOn());
            r.run(100, true);
        }
        r.run(2000, true);
        check(w + "nothing on any more", Sender.nothingOn());
    }

    /** The launcher's own questions do not use up what somebody may ask in a minute. */
    private static void limit(int kind) {
        String w = KIND[kind] + "many questions: ";
        Rig r = start(kind, false);
        Computers c = new Computers(r);
        r.run(4000, true);
        // a loose key switch
        for (int i = 0; i < 6; i++) {
            Sender.newKey();
            Sender.keyOn();
            r.run(kind == CABLE ? 6000 : 2000, true);
        }
        check(w + "read", Codes.readAll());
        read(r);
        same(w + "all of them: " + Codes.found.keySet(), Codes.MODULES.length, Codes.found.size());
        same(w + "at the first try", 2, count(r.device.onBus, Codes.READ_ALL));
    }

    /** What each of them says, as many and as fast as in the car: 50 messages in half a second, two of them at a time, 11 ms apart. */
    private static final String[] LISTS = {"86:D0 16", "28:", "10:04 46,16 89", "40:90 04,93 27,D0 16", "42:93 27", "60:", "58:80 58,80 59,D0 00,D0 16,D0 40", "81:93 27,D0 16", "89:D0 00,D0 16", "97:A4 76",
            "99:90 04,93 27,D0 16", "A0:B8 32", "A1:B8 32", "A2:93 27", "A3:93 27", "A4:93 27", "A6:93 27,94 20,97 40,98 26,A3 65,D0 00,D1 64", "C0:D0 16"};

    /**
     * All codes of all computers, each time. On 12/26/2026 the same car had a code in the rear body, none, one again, and three times out of
     * twelve a computer was missing: the cable waited for six messages and was deaf after that. And now and then one gets lost anyway.
     */
    private static void whole(int kind) {
        String w = KIND[kind] + "all of it: ";
        for (int lost = 0; lost < 2; lost++) {
            Rig r = start(kind, false);
            final java.util.Random dice = new java.util.Random(kind + 7);
            final java.util.function.Consumer<String> before = r.device.module;
            final ArrayList<String> say = new ArrayList<String>();
            final long[] at = {0};
            final double miss = lost * 0.01;
            r.device.module = f -> {
                if (before != null && !f.equals(Codes.READ_ALL)) before.accept(f);
                if (f.equals(Codes.READ_ALL)) {
                    say.clear();
                    ArrayList<ArrayList<String>> all = new ArrayList<ArrayList<String>>();
                    for (String l : LISTS) {
                        if (l.startsWith("10:") && kind != OLD_BOX) continue;
                        ArrayList<String> one = new ArrayList<String>();
                        String head = "6C F1 " + l.substring(0, 2) + " 59 ";
                        if (l.length() > 3) for (String c : l.substring(3).split(",")) one.add(head + c + " 11");
                        one.add(head + "00 00 17");
                        all.add(one);
                    }
                    // the first three speak in turns, whoever is through makes room for the next one
                    while (!all.isEmpty()) for (int i = 0; i < Math.min(3, all.size()); i++) {
                        say.add(all.get(i).remove(0));
                        if (all.get(i).isEmpty()) all.remove(i--);
                    }
                    at[0] = SystemClock.now + 8;
                }
                if (say.isEmpty() || SystemClock.now < at[0]) return;
                at[0] = SystemClock.now + 11;
                String next = say.remove(0);
                if (dice.nextDouble() >= miss) r.device.hear(next);
            };
            r.run(15000, true);
            int right = 0, reads = 40;
            StringBuilder wrong = new StringBuilder();
            for (int n = 0; n < reads; n++) {
                check(w + "read", Codes.readAll());
                long took = read(r);
                check(w + "not longer than before: " + took, took <= 4500);
                String bad = "";
                for (String l : LISTS) {
                    String who = l.substring(0, 2), want = "";
                    if (who.equals("10") && kind != OLD_BOX) continue;
                    if (l.length() > 3) for (String c : l.substring(3).split(",")) want += (want.isEmpty() ? "" : ", ") + Codes.code(Integer.parseInt(c.substring(0, 2), 16), Integer.parseInt(c.substring(3), 16));
                    java.util.TreeSet<String> is = new java.util.TreeSet<String>(java.util.Arrays.asList(Codes.all(who).split(", "))), has = new java.util.TreeSet<String>(java.util.Arrays.asList(want.split(", ")));
                    if (!Codes.found.containsKey(who) || !is.equals(has)) bad += " " + who + ": " + is + " for " + has;
                }
                if (bad.isEmpty()) right++;
                else wrong.append(bad);
                r.run(3000, true);
            }
            check(w + (lost == 0 ? "nothing gets lost: " : "one in a hundred gets lost: ") + right + " of " + reads + wrong, right >= reads - lost);
        }
    }

    /** The battery and the oil life come at the end of the line, nothing stands in it twice, and nobody says "no answer" while they wait. */
    private static void battery(int kind) {
        String w = KIND[kind] + "the line of a start: ";
        Rig r = start(kind, true);
        r.run(24000, true);
        check(w + "the battery has answered", Rig.car.voltsAt > 0);
        same(w + "it was asked once", 1, count(r.device.onBus, Sender.VOLTAGE));
        // once for the start and once for the key
        check(w + "nothing three times: " + count(r.device.onBus, "89 CE F1 07"), count(r.device.onBus, "89 CE F1 07") <= 2);
        check(w + "nothing wrong: " + r.broken, r.broken == null);
        // the key comes on while the line of the start is still there
        r = start(kind, 3000);
        r.run(20000, true);
        if (kind == CABLE) same(w + "what still waited is not asked twice", 1, count(r.device.onBus, "C9 82 F1 12"));
    }
}
