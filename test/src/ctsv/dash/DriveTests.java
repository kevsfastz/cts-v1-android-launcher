package ctsv.dash;

import android.os.Handler;
import android.os.SystemClock;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The recorded drives once more, message by message at the time it was said, on a cable alone that goes over to the engine all the
 * time: what the launcher believes then, next to what the car has said. The tool is as slow as the one in the car.
 */
final class DriveTests {
    private DriveTests() {
    }

    /** What the car has told somebody who hears everything, or the launcher. */
    static final class Told implements CarState.Events {
        final TreeSet<String> warnings = new TreeSet<String>();
        final boolean[] open = new boolean[CarState.PARTS];
        int key = -1;
        /** what the launcher says; and what the car says, for one that has heard everything */
        int traction = Car.TC_ON;

        int mode() {
            return warnings.contains("STABILITY SYS OFF") ? Car.STABILITY_OFF : warnings.contains("COMPETITIVE DRIVING MODE") ? Car.COMPETITIVE : warnings.contains("TRACTION CONTROL OFF") ? Car.TC_OFF : Car.TC_ON;
        }

        @Override
        public void warning(String text, boolean on) {
            if (on) warnings.add(text);
            else warnings.remove(text);
        }

        @Override
        public void warningDropped(String text) {
            warnings.remove(text);
        }

        @Override
        public void open(int part, boolean isOpen) {
            open[part] = isOpen;
        }

        @Override
        public void key(int position) {
            key = position;
        }

        boolean off() {
            return key >= 0 && key != CarState.KEY_RUN && key != CarState.KEY_CRANK;
        }

        @Override
        public void driver(int number) {
        }

        @Override
        public void traction(int state) {
            traction = state;
        }

        @Override
        public void sideG(float g) {
        }

        @Override
        public void trip(double miles, double gallons) {
        }

        @Override
        public void keyTurned() {
        }

        @Override
        public void keyOn() {
        }

        @Override
        public void engine(boolean runs, boolean first) {
        }

        @Override
        public void lights(boolean night, int dimmer) {
        }

        @Override
        public void headlamps(boolean on) {
        }

        @Override
        public void satelliteTime(long utc) {
        }
    }

    /** What went wrong over all drives. */
    static final class Sum {
        int stops, keys, doors, answers, lanes;
        /** near the shift point: how long the cable was with the engine, how long the engine turned that fast, and the rpm values of then */
        long lane, fast, fastValues, gapMost, behind, slow;
        /** the tag over the pages: how long it says something else than the car at most, and in all; and how long only the kind of "traction off" is not right */
        long tagMost, tag, kindMost;
        long stuck, stuckMost, doorMost, falseMost, lateMost, drove, unheard, said;
        final ArrayList<String> keysMissed = new ArrayList<String>(), bad = new ArrayList<String>();
        /** by warning: the longest time it was shown and the car had it off */
        final TreeMap<String, Long> wrong = new TreeMap<String, Long>(), late = new TreeMap<String, Long>();

        String near() {
            return String.format("near the shift point, and rising, for %.0f s: %.1f rpm values a second, at most %d ms between two, %d times more than 60, %d rpm behind at worst; %d times with the engine, %.0f s in all", fast / 1e3, fastValues * 1e3 / Math.max(1, fast), gapMost, slow, behind, lanes, lane / 1e3);
        }

        @Override
        public String toString() {
            return String.format("%d stops, stuck for %.1f s at most, %.0f s in all, taken for standing for %d ms at most while it moves; %d times the key was turned off, never heard %s; %d doors opened or closed, wrong for %.1f s at most;"
                            + " warnings shown while they are off: %s; not shown while they are on: %s; %.1f %% of the car's messages not heard; %d engine values in %.0f s",
                    stops, stuckMost / 1e3, stuck / 1e3, falseMost, keys, keysMissed, doors, doorMost / 1e3, wrong, late, 100.0 * unheard / Math.max(1, said), answers, drove / 1e3);
        }
    }

    /** For whoever looks for the reason of something: every message of the car, and whether the cable heard it. */
    interface Listener {
        void heard(long at, String message, boolean heard, Told all, Told ours);
    }

    static Listener listener;
    /** so many ms later the first question goes out: then other messages fall into the gaps */
    static int later;
    /** the shift point of the page, 0 = there is none; and whether it says so, or only counts */
    static int shift;
    static boolean lane = true;

    /** every: how often each of them is wanted, in ms. */
    static void play(File file, String[] asks, int every, Sum sum) throws Exception {
        List<String> lines = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).lines().collect(java.util.stream.Collectors.toList());
        Rig r = LinkTests.car(LinkTests.CABLE);
        Rig.Tool t = (Rig.Tool) r.device;
        LinkTests.Got got = new LinkTests.Got();
        r.run(later, true);
        LaneTests.Hears rpm = new LaneTests.Hears();
        Asks.Sub s = Asks.watch(asks, every, got), fast = shift > 0 ? Asks.watch(RPM, 0, rpm) : null;
        Fast.shift(lane ? shift : 0);
        // the engine as it turned then, between two words of it in a straight line
        ArrayList<long[]> turned = new ArrayList<long[]>();
        for (String x : lines) {
            int sp = x.trim().indexOf(' ');
            int[] b = sp > 0 && x.trim().substring(0, sp).matches("\\d+") ? Signals.bytes(x.trim().substring(sp + 1).trim()) : null;
            if (b != null && b.length > 5 && Signals.key(b[1], b[2], b[3]) == Signals.RPM) turned.add(new long[]{Long.parseLong(x.trim().substring(0, sp)), b[4] << 8 | b[5]});
        }
        int k = 0;
        long lastRpm = SystemClock.now, nearAt = lastRpm;
        int heard = 0;
        final Told all = new Told(), ours = new Told();
        final CarState car = new CarState(all);
        CarState mine = new CarState(ours);
        Rig.car = mine;
        // the computers know what they said last, whoever heard it
        r.device.module = f -> {
            if (f.isEmpty()) return;
            String yes = f.startsWith("6C ") ? "6C F1 " + f.substring(3, 5) + " 6A " + f.substring(f.length() - 2) + " " : "";
            if (f.startsWith("6C A") && f.endsWith("2A 01 11")) r.device.hear(yes + (all.open[f.charAt(4) - '0'] ? "03" : "00") + " 00 00 00 00 00");
            else if (f.equals("6C 42 F1 2A 01 10")) r.device.hear(yes + (all.open[CarState.TRUNK] ? "80" : "00") + " 00 7B 00 00 00");
            else if (f.equals("6C 40 F1 2A 01 10") && all.key >= 0) r.device.hear(yes + "80 7B " + Signals.hex(all.key) + " 00 00 00");
            else if (f.equals(Amp.SOURCE_ON)) r.device.hear("AA 95 81 84 80 00 00 01");
            else if (f.equals("6C 40 F1 2A 01 13")) r.device.hear(yes + "00 " + (car.headlampsOn() ? "40" : "00") + " 00 00 00 00");
            else if (f.equals("6C 28 F1 2A 01 21")) r.device.hear(yes + "00 " + (all.mode() == Car.TC_ON ? "06 00" : all.mode() == Car.STABILITY_OFF ? "00 08" : "02 08") + " C0 A0 00");
            else if (f.equals("6C 28 F1 2A 01 20")) {
                double v = car.speedMph(SystemClock.now);
                String w = Signals.hex((int) (v >= 0 ? v : 0));
                r.device.hear(yes + w + " " + w + " " + w + " " + w + " " + w + " 00");
            }
        };
        // nothing of these is answered as it was on the table
        for (String q : new String[]{Sender.KEY_POSITION, Sender.HEADLAMPS, "89 1A F1 10"}) r.device.answers.remove(q);
        r.device.answers.keySet().removeIf(q -> q.contains(" F1 2A 01 "));
        r.device.answers.put(Sender.KEY_POSITION, "28 FF 40 06 07 0A 0A");
        long base = -1, start = SystemClock.now, stuck = 0, moves = 0, keyOffAt = -1, tag = 0, kinds = 0, knownAt = SystemClock.now;
        boolean stood = false, offHeard = false, over = false;
        boolean[] was = new boolean[CarState.PARTS];
        long[] door = new long[CarState.PARTS];
        TreeMap<String, Long> wrong = new TreeMap<String, Long>(), late = new TreeMap<String, Long>();
        int missed = t.missed;
        for (int i = 0; i < lines.size(); ) {
            String x = lines.get(i).trim();
            int sp = x.indexOf(' ');
            int[] b = sp > 0 && x.substring(0, sp).matches("\\d+") ? Signals.bytes(x.substring(sp + 1).trim()) : null;
            if (b == null || b.length < 3) {
                i++;
                continue;
            }
            long at = Long.parseLong(x.substring(0, sp));
            // a gap in the recording is not waited for
            if (base < 0 || at < base || at - base > SystemClock.now - start + 60000) base = at - (SystemClock.now - start);
            if (at - base <= SystemClock.now - start) {
                i++;
                // the scan tool and the radio of that day are not here
                if (b[2] == Signals.TESTER || b[2] == Signals.RADIO || b[1] == Signals.TESTER || (b.length > 3 && b[3] == Signals.TESTER)) continue;
                sum.said++;
                if (!Signals.isPrivate(b)) car.frame(b, SystemClock.now);
                if (Signals.key(b[1], b[2], b.length > 3 ? b[3] : 0) == Signals.POWER_MODE && b.length > 4) r.device.answers.put(Sender.KEY_POSITION, Signals.hex(b));
                if (Signals.key(b[1], b[2], b.length > 3 ? b[3] : 0) == Signals.BATTERY && b.length > 5) r.device.answers.put(Sender.VOLTAGE, Signals.hex(b));
                int before = t.missed;
                r.device.hear(Signals.hex(b));
                if (listener != null) listener.heard(at, Signals.hex(b), t.missed == before, all, ours);
                continue;
            }
            SystemClock.now += r.step;
            long then = base + SystemClock.now - start;
            while (k + 1 < turned.size() && (turned.get(k + 1)[0] <= then || turned.get(k + 1)[0] < turned.get(k)[0])) k++;
            double turns = 0, rises = 0;
            if (k + 1 < turned.size()) {
                long[] p = turned.get(k), q = turned.get(k + 1);
                double part = q[0] - p[0] > 2000 || q[0] <= p[0] || then < p[0] ? 0 : (then - p[0]) / (double) (q[0] - p[0]);
                turns = p[1] + part * (q[1] - p[1]);
                rises = part > 0 ? (q[1] - p[1]) / 4.0 * 1000 / (q[0] - p[0]) : 0;
                t.ecu.values.put("000C", String.format("%04X", (int) turns));
            }
            t.turn();
            String broken = Sender.turn(r.adapter, SystemClock.now, Rig.talking());
            r.adapter.poll(SystemClock.now);
            Handler.run();
            if (broken != null || r.adapter.lost() != null) {
                sum.bad.add(file.getName() + ": " + broken + " " + r.adapter.lost());
                break;
            }
            if (shift > 0) {
                boolean near = turns / 4 > shift - Lane.BEFORE_RPM && rises >= 350;
                if (near) sum.fast += r.step;
                if (Lane.in() && !over) sum.lanes++;
                if (!near) nearAt = SystemClock.now;
                over = Lane.in();
                if (over) sum.lane += r.step;
                for (; heard < rpm.at.size(); heard++) {
                    if (near) {
                        long gap = rpm.at.get(heard) - Math.max(lastRpm, nearAt);
                        sum.fastValues++;
                        sum.gapMost = Math.max(sum.gapMost, gap);
                        sum.behind = Math.max(sum.behind, (long) (gap * rises / 1000));
                        if (gap > 60) sum.slow++;
                        if (gap > 150 && listener != null) System.out.println("  " + then + " " + gap + " ms at " + (int) turns / 4 + " rpm, " + (int) rises + " more a second");
                    }
                    lastRpm = rpm.at.get(heard);
                }
            }
            // it stands, and the launcher says that it moves
            boolean stands = car.speedMph(SystemClock.now) == 0;
            if (stands && !stood) sum.stops++;
            stood = stands;
            stuck = stands && mine.rolls() ? stuck + r.step : 0;
            sum.stuckMost = Math.max(sum.stuckMost, stuck);
            if (stuck > 0) sum.stuck += r.step;
            // and the other way round: it moves, and a test that needs a car that stands could begin
            moves = car.rolls() && mine.standsForSure(SystemClock.now) ? moves + r.step : 0;
            sum.falseMost = Math.max(sum.falseMost, moves);
            // the key is off, and the launcher never hears of it
            if (all.off() && keyOffAt < 0) {
                keyOffAt = SystemClock.now;
                offHeard = false;
                sum.keys++;
            }
            offHeard |= ours.off();
            if (!all.off() && keyOffAt >= 0) {
                if (!offHeard) sum.keysMissed.add(file.getName() + " " + (SystemClock.now - keyOffAt) + " ms");
                keyOffAt = -1;
            }
            for (int d = 0; d < door.length; d++) {
                if (all.open[d] != was[d]) sum.doors++;
                was[d] = all.open[d];
                door[d] = all.open[d] != ours.open[d] ? door[d] + r.step : 0;
                sum.doorMost = Math.max(sum.doorMost, door[d]);
            }
            // a press leaves it open for a second, see Traction.shown()
            if (mine.tractionKnown()) knownAt = SystemClock.now;
            int shown = SystemClock.now - knownAt < 1000 ? ours.traction : Car.TC_ON;
            int is = all.mode();
            boolean kind = shown != is && Math.min(shown, is) == Car.TC_OFF && Math.max(shown, is) == Car.COMPETITIVE;
            tag = shown != is && !kind ? tag + r.step : 0;
            if (tag == 5000 && listener != null) System.out.println("  tag " + file.getName() + " " + then + ": shows " + shown + (mine.tractionKnown() ? "" : ", not known") + ", the car has " + is);
            kinds = kind ? kinds + r.step : 0;
            if (tag > 0) sum.tag += r.step;
            sum.tagMost = Math.max(sum.tagMost, tag);
            sum.kindMost = Math.max(sum.kindMost, kinds);
            differ(ours.warnings, all.warnings, wrong, sum.wrong, r.step);
            differ(all.warnings, ours.warnings, late, sum.late, r.step);
        }
        sum.unheard += t.missed - missed;
        for (String a : asks) sum.answers += got.n(a);
        sum.drove += SystemClock.now - start;
        s.stop();
        Fast.shift(0);
        if (fast != null) fast.stop();
        r.device.module = null;
        // whatever the last drive left on is not on in the next car
        r.run(4000, false);
        if (!t.wrong.isEmpty()) sum.bad.add(file.getName() + ": " + t.wrong);
    }

    /** How long each of these is on here and not there; only what lasts for a second counts. */
    private static void differ(TreeSet<String> here, TreeSet<String> there, TreeMap<String, Long> now, TreeMap<String, Long> most, int step) {
        if (here.isEmpty() && now.isEmpty()) return;
        for (String w : here) if (!there.contains(w)) {
            long ms = now.containsKey(w) ? now.get(w) + step : step;
            now.put(w, ms);
            if (ms >= 1000 && ms > (most.containsKey(w) ? most.get(w) : 0)) most.put(w, ms);
        }
        for (String w : new ArrayList<String>(now.keySet())) if (!here.contains(w) || there.contains(w)) now.remove(w);
    }

    static final String[] RPM = {Engine.ASK}, FOUR = {Engine.ASK, "10 220005", "10 221470", "10 220010"};

    static Sum all(File[] files, String[] asks, int every) throws Exception {
        Sum s = new Sum();
        for (File f : files) play(f, asks, every, s);
        return s;
    }

    /** a: folder, then "rpm" or "four", then ms. */
    public static void main(String[] a) throws Exception {
        CodeBook.shelf = n -> new java.io.FileInputStream(new File(System.getProperty("assets"), n));
        ObdLinkAdapter.settleMs = 5;
        File[] files = new File(a[0]).listFiles();
        Arrays.sort(files);
        later = a.length > 3 && !a[1].equals("each") ? Integer.parseInt(a[3]) : 0;
        shift = a.length > 4 ? Integer.parseInt(a[4]) : 0;
        lane = a.length < 6;
        long t = System.nanoTime();
        Sum s = a[1].equals("each") ? null : all(files, a[1].equals("rpm") ? RPM : FOUR, Integer.parseInt(a[2]));
        if (s == null) for (File f : files) {
            Sum one = new Sum();
            play(f, a[2].equals("rpm") ? RPM : FOUR, Integer.parseInt(a[3]), one);
            System.out.println(f.getName() + ": " + one);
        }
        else System.out.println(s + "\n" + s.bad + s.near());
        System.out.println((System.nanoTime() - t) / 1000000000 + " s");
        System.exit(0);
    }
}
