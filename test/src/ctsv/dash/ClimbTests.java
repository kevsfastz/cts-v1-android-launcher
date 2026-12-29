package ctsv.dash;

import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.same;

/** The shift light looks ahead while the engine speed climbs: it stands on the glass when the engine is there, not when it was read. */
final class ClimbTests {
    private ClimbTests() {
    }

    /** one picture of the radio */
    private static final int PICTURE_MS = 16;

    static void all() {
        alone();
        for (int kind = 0; kind < 3; kind++) pull(kind);
    }

    /** When it looks ahead, and when it does not. */
    private static void alone() {
        Climb c = new Climb();
        long t = 1000;
        same("one reading", 3000.0, c.now(3000, t));
        c.heard(3000, t);
        c.heard(3075, t += 30);
        same("two readings say nothing", 3075.0, c.now(3075, t));
        c.heard(3150, t += 30);
        double way = Climb.READ_MS + Climb.GLASS_MS;
        check("the third one does: " + c.now(3150, t), c.climbs(t) && c.now(3150, t) > 3150 + 2.5 * (way - 14) && c.now(3150, t) <= 3150 + 2.5 * way);
        check("and it goes on with the time: " + c.now(3150, t + 60), Math.abs(c.now(3150, t + 60) - c.now(3150, t) - 2.5 * 60) < 1);
        c.heard(3220, t += 30);
        check("it climbs a little less: the newer readings count: " + c.now(3220, t), c.climbs(t) && c.now(3220, t) <= 3220 + 2.45 * way);
        c.heard(3225, t += 30);
        c.heard(3228, t += 30);
        same("he has lifted", 3228.0, c.now(3228, t));
        for (int i = 1; i < 6; i++) c.heard(3228 + 75 * i, t += 30);
        check("and is on it again", c.climbs(t));
        same("nothing comes any more", 3603.0, c.now(3603, t + 301));
        c.heard(3500, t += 100);
        same("it falls", 3500.0, c.now(3500, t));
        // ten readings a second
        for (int i = 0; i < 4; i++) c.heard(3500 + 250 * i, t += 100);
        check("few readings: it goes a part of the way: " + c.now(4250, t + 50), c.now(4250, t + 50) > 4250 + 100 && c.now(4250, t + 50) < 4250 + 0.81 * 2.5 * (50 + way));
        same("and never more than 250", 4500.0, c.now(4250, t + 290));
        c.heard(Double.NaN, t);
        check("nobody knows it", Double.isNaN(c.now(Double.NaN, t)));
        // the clutch is in and the engine flies up
        for (int i = 0; i < 6; i++) c.heard(2000 + 600 * i, t += 100);
        same("faster than in any gear: no look ahead", 5000.0, c.now(5000, t));
        // never more than 400
        c.forget();
        for (int i = 0; i < 6; i++) c.heard(2000 + 110 * i, t += 25);
        same("never more than 400 ahead", 2950.0, c.now(2550, t + 290));
        // a steady engine
        c.forget();
        for (int i = 0; i < 20; i++) c.heard(3000 + (i % 2) * 12, t += 25);
        same("an engine that only trembles", 3012.0, c.now(3012, t));
        // many readings, no memory
        for (int i = 0; i < 100000; i++) c.heard(3000 + i % 100, t += 25);
        check("it counts for a long time", c.now(3000, t) >= 3000);
    }

    static void set(Rig r, int kind, double rpm) {
        String h = String.format("%04X", (int) (rpm * 4));
        if (kind == LinkTests.OLD_BOX) ((Rig.Ls6) r.device.module).values.put("000C", h.substring(0, 2) + " " + h.substring(2));
        else LinkTests.ecu(r).values.put("000C", h);
        r.device.answers.put(Sender.RPM, Rig.RUNS);
    }

    /** The engine pulls through the shift point again and again, and the page draws 60 pictures a second. What the engine does when the light stands on the glass. */
    private static void pull(int kind) {
        String w = LinkTests.KIND[kind] + "shift light: ";
        for (int slope : new int[]{800, 1500, 2500, 3300}) {
            Rig r = LinkTests.car(kind);
            // what else the page asks for has an answer too, and takes its time
            for (String x : "11A6 115C 1470 1154 1940 0005".split(" ")) if (kind == LinkTests.OLD_BOX) ((Rig.Ls6) r.device.module).values.put(x, "80");
            else LinkTests.ecu(r).values.put(x, "80");
            GaugeValues v = new GaugeValues(Book.of(kind == LinkTests.OLD_BOX ? 2004 : 2006));
            ThisCar.load(new FakePrefs());
            ThisCar.choose(kind == LinkTests.OLD_BOX ? 2004 : 2006);
            GaugeFeed f = new GaugeFeed();
            ShiftLight.load(new FakePrefs());
            final Climb c = new Climb();
            c.body(kind == LinkTests.OLD_BOX);
            final double[] raw = {2500};
            f.fast = (x, y, at) -> {
                if (!x.id.equals(GaugeValue.RPM)) return;
                raw[0] = y;
                c.heard(y, at);
                f.near(c.climbs(at) && y > ShiftLight.at - Lane.BEFORE_RPM, at);
            };
            List<GaugeValue> l = new ArrayList<GaugeValue>();
            for (String id : new String[]{"rpm", "oil", "cool", "trans", GaugeValue.OIL_TEMP, GaugeValue.KNOCK}) if (v.find(id) != null) l.add(v.find(id));
            Random rnd = new Random(slope);
            double most = 0, least = 9999, sum = 0, was = 0;
            int n = 0;
            for (int i = 0; i < 8; i++) {
                double rpm = 2500 + rnd.nextInt(300);
                set(r, kind, rpm);
                if (i == 0) f.show(l, true);
                r.run(i == 0 ? 3000 : 1500, true);
                boolean light = false, plain = false;
                long next = SystemClock.now + rnd.nextInt(PICTURE_MS);
                while (rpm < 7000 && !(light && plain)) {
                    rpm += slope * r.step / 1000.0;
                    set(r, kind, rpm);
                    r.run(r.step, SystemClock.now % 100 < r.step);
                    if (SystemClock.now < next) continue;
                    next += PICTURE_MS;
                    double glass = rpm + slope * Climb.GLASS_MS / 1000.0;
                    if (!light && c.now(raw[0], SystemClock.now) >= ShiftLight.at) {
                        light = true;
                        most = Math.max(most, glass - ShiftLight.at);
                        least = Math.min(least, glass - ShiftLight.at);
                        sum += glass - ShiftLight.at;
                        n++;
                    }
                    if (!plain && raw[0] >= ShiftLight.at) {
                        plain = true;
                        was += glass - ShiftLight.at;
                    }
                }
            }
            f.stop();
            r.run(500, true);
            ThisCar.load(new FakePrefs());
            System.out.printf("%s%d rpm more every second: on the glass %+.0f rpm from the shift point on average, %+.0f to %+.0f; by the last reading %+.0f%n", w, slope, sum / n, least, most, was / n);
            check(w + slope + " a second, not early: " + least, least >= (kind == LinkTests.OLD_BOX ? -30 : -5));
            check(w + slope + " a second, much sooner than by the last reading", sum / n < 0.65 * was / n);
            check(w + slope + " a second, not late: " + most, most <= (kind == LinkTests.OLD_BOX ? 200 : 62));
        }
    }

    /** Every drive once more: the engine speed as it was recorded, read as often as each way to the car can, for every shift point the car came through. */
    static void drives(List<File> files) throws IOException {
        int[] every = {25, 100};
        String[] way = {"40 readings a second", "10 readings a second"};
        for (int k = 0; k < 2; k++) {
            List<Double> all = new ArrayList<Double>(), plain = new ArrayList<Double>();
            int never = 0;
            for (File file : files) {
                List<long[]> d = rpm(file);
                Climb c = new Climb();
                c.body(k == 1);
                int j = 0;
                double raw = Double.NaN, was = 0, wasRaw = 0;
                long read = 0;
                if (d.size() < 10) continue;
                boolean[] on = new boolean[70], onRaw = new boolean[70];
                int readMs = k == 1 ? Climb.READ_BODY_MS : Climb.READ_MS;
                long end = d.get(d.size() - 1)[0] - 200;
                for (long t = d.get(0)[0] + 1000; t < end; t += PICTURE_MS) {
                    while (read + every[k] <= t) {
                        read = Math.max(read + every[k], t - 1000);
                        double x = at(d, read - readMs);
                        if (Double.isNaN(x)) c.forget();
                        else c.heard(x, read);
                        raw = x;
                    }
                    double p = c.now(raw, t);
                    if (Double.isNaN(p)) continue;
                    for (int s = 25; s < 70; s++) {
                        double set = s * 100;
                        if (raw < set - ShiftLight.UNDER) on[s] = onRaw[s] = false;
                        double glass = at(d, t + Climb.GLASS_MS);
                        if (Double.isNaN(glass)) continue;
                        if (!on[s] && p >= set) {
                            on[s] = true;
                            if (climbs(d, t) >= 700) {
                                all.add(glass - set);
                                boolean came = false;
                                for (long q = t; q < t + 400 && !came; q += 20) came = at(d, q) >= set - 30;
                                if (!came) never++;
                            }
                        }
                        if (!onRaw[s] && raw >= set) {
                            onRaw[s] = true;
                            if (climbs(d, t) >= 700) plain.add(glass - set);
                        }
                    }
                }
            }
            if (all.isEmpty()) continue;
            Double[] a = all.toArray(new Double[0]), b = plain.toArray(new Double[0]);
            Arrays.sort(a);
            Arrays.sort(b);
            System.out.printf("shift light over the recorded drives, %s, %d times through a shift point at 700 rpm a second or more: half of them at %+.0f rpm or less, 5 in 100 under %+.0f, 5 in 100 over %+.0f, %d lit for one that never came; by the last reading %+.0f, %+.0f, %+.0f%n",
                    way[k], a.length, a[a.length / 2], a[a.length / 20], a[a.length * 19 / 20], never, b[b.length / 2], b[b.length / 20], b[b.length * 19 / 20]);
            // how often in a hundred: that takes all the drives together
            if (files.size() < 20) continue;
            check("drives: in the middle " + a[a.length / 2], a[a.length / 2] >= 0 && a[a.length / 2] <= 60);
            check("drives: better than by the last reading", a[a.length / 2] < b[b.length / 2] - 40 && a[a.length * 19 / 20] < b[b.length * 19 / 20]);
            check("drives: seldom early " + a[a.length / 20], a[a.length / 20] >= (k == 0 ? -5 : -50));
            check("drives: seldom for nothing: " + never + " of " + a.length, never <= a.length / (k == 0 ? 100 : 40));
        }
    }

    private static double climbs(List<long[]> d, long t) {
        return (at(d, t + 50) - at(d, t - 150)) * 5;
    }

    private static int hint;

    /** The recorded engine speed at a moment, in between on a straight line; not a number in a gap. */
    private static double at(List<long[]> d, long t) {
        int i = hint < d.size() && d.get(hint)[0] <= t ? hint : 0;
        while (i + 1 < d.size() && d.get(i + 1)[0] <= t) i++;
        hint = i;
        if (i + 1 >= d.size() || d.get(i)[0] > t) return Double.NaN;
        long[] a = d.get(i), b = d.get(i + 1);
        if (b[0] - a[0] > 1500) return Double.NaN;
        return (a[1] + (b[1] - a[1]) * (double) (t - a[0]) / (b[0] - a[0])) / 4.0;
    }

    /** Time and four times the rpm. */
    private static List<long[]> rpm(File f) throws IOException {
        List<long[]> l = new ArrayList<long[]>();
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
        try {
            for (String s = r.readLine(); s != null; s = r.readLine()) {
                int cut = s.indexOf(' ');
                if (cut <= 0 || !s.substring(0, cut).matches("\\d+")) continue;
                int[] b = Signals.bytes(s.substring(cut + 1).trim());
                if (b == null || b.length < 6 || Signals.key(b[1], b[2], b[3]) != Signals.RPM || Signals.word(b, 4) < 0) continue;
                long t = Long.parseLong(s.substring(0, cut));
                if (!l.isEmpty() && t <= l.get(l.size() - 1)[0]) continue;
                l.add(new long[]{t, Signals.word(b, 4)});
            }
        } finally {
            r.close();
        }
        hint = 0;
        return l;
    }
}
