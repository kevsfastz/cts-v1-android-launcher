package ctsv.dash;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import android.os.SystemClock;

import static ctsv.dash.Tests.check;
import static ctsv.dash.Tests.same;

/** Only what is wrong with the car is a warning. Every text the launcher knows is gone through here. */
final class WarnTests {
    private WarnTests() {
    }

    static void all() {
        clean();
        sorted();
        shown();
        storms();
        amplifier();
        refused();
        turned();
        clean();
    }

    /** What happened, in words: "loud", "list", "over", "gone" and the text. Over: it stands among those that are gone again. */
    static final class Log implements Warn.Listener {
        final List<String> l = new ArrayList<String>();
        private Set<Warn.Entry> on = new LinkedHashSet<Warn.Entry>();
        private final Set<Warn.Entry> came = new HashSet<Warn.Entry>();

        Log() {
            clean();
            Warn.listener = this;
        }

        @Override
        public void came(Warn.Entry e) {
            came.add(e);
            l.add("loud " + e.text);
        }

        @Override
        public void changed() {
            Set<Warn.Entry> now = new LinkedHashSet<Warn.Entry>(Warn.active);
            for (Warn.Entry e : now) if (!on.contains(e) && !came.contains(e)) l.add("list " + e.text);
            for (Warn.Entry e : on) if (!now.contains(e)) l.add((Warn.cleared.contains(e) ? "over " : "gone ") + e.text);
            on = now;
        }

        @Override
        public String toString() {
            return l.toString();
        }
    }

    static void clean() {
        Warn.listener = null;
        Warn.active.clear();
        Warn.cleared.clear();
        Warn.newKey();
    }

    /** The owner's and the coordinator's list of 12/28/2026, by hand and not taken from Warn. */
    private static final String[] WARNING = {"OIL PRESSURE LOW - STOP ENGINE", "ENGINE OVERHEATED - STOP ENGINE", "COOLANT HOT - IDLE ENGINE", "COOLANT LOW", "CHECK COOLANT LEVEL", "ENGINE HOT - A/C OFF",
            "TRANS HOT - IDLE ENGINE", "BATTERY NOT CHARGING", "BATTERY LOW", "BATTERY VOLTAGE LOW", "BATTERY VOLTAGE HIGH", "BRAKE FLUID LOW", "CHECK BRAKE FLUID", "ENGINE POWER REDUCED", "CHECK OIL LEVEL",
            "SERVICE AIR BAG", "SERVICE ABS", "SERVICE STABILITY SYS", "SERVICE STEERING SYS", "SERVICE TRANSMISSION", "SERVICE FUEL SYSTEM", "SERVICE ELECTRICAL SYS", "SERVICE IDLE CONTROL",
            "SERVICE VEHICLE SOON", "FUEL LEVEL LOW", "SERVICE THEFT SYSTEM", "STARTING DISABLED - REMOVE KEY", "STARTING DISABLED - THROTTLE", "THEFT ATTEMPTED", "NO SOUND - AMPLIFIER STUCK",
            "ENGINE MODULE WARNING 9C", "BRAKE MODULE WARNING 01"},
            QUIET = {"CHANGE ENGINE OIL", "CHANGE TRANS FLUID", "WASHER FLUID LOW", "CHECK WASHER FLUID", "CHECK GAS CAP", "SERVICE AC SYSTEM", "ICE POSSIBLE", "BATTERY SAVER ACTIVE", "VEHICLE OVERSPEED",
                    "TOP SPEED FUEL CUT OFF"},
            LINE = {"HEADLAMPS SUGGESTED", "CHECK AIR BAG LIGHT ON DASH", "TURN SIGNAL ON", "TRACTION ENGAGED", "STABILITY SYS ENGAGED"},
            NOTHING = {"TRACTION CONTROL OFF", "COMPETITIVE DRIVING MODE", "STABILITY SYS OFF", "STABILITY SYS READY"};

    private static void sorted() {
        Set<String> known = new HashSet<String>();
        for (String[] l : new String[][]{WARNING, QUIET, LINE, NOTHING}) for (String t : l) check("sorted once: " + t, known.add(t));
        for (String t : WARNING) check("a warning: " + t, Warn.warning(Warn.kind(t)));
        for (String t : QUIET) same("not critical: " + t, Warn.MINOR, Warn.kind(t));
        for (String t : LINE) same("a line for a moment: " + t, Warn.LIGHT, Warn.kind(t));
        for (String t : NOTHING) same("nothing: " + t, -1, Warn.kind(t));
        // whatever has a text anywhere stands in this list
        List<String> all = new ArrayList<String>();
        for (String[] l : Warn.TABLE) all.addAll(Arrays.asList(l));
        all.addAll(Arrays.asList(Warn.NOTHING));
        for (int id = 0; id < 256; id++) if (Warnings.text(id) != null) all.add(Warnings.text(id));
        for (Fluids.Fluid f : Fluids.Fluid.values()) all.add(f.text);
        for (String t : new String[]{Warn.COOLANT, Warn.BRAKE_FLUID, Warn.WASHER, Warn.HEADLAMPS, Warn.ICE, Warn.AIR_BAG, Warn.BATTERY_LOW, Warn.ABS, Warn.STABILITY, Warn.AMP}) all.add(t);
        for (String t : all) check("somebody has thought about it: " + t, known.contains(t));
        check("all of them: " + all.size(), all.size() > 70);
        // and there is something to say about each that is shown, but those that open the codes, the two GM's manual has no word about, and what stands in no list
        for (String[] l : new String[][]{WARNING, QUIET, LINE}) for (String t : l) if (!t.contains(Warn.MODULE_WARNING) && !Arrays.asList(Warn.ABS, Warn.STABILITY, "CHECK OIL LEVEL", "VEHICLE OVERSPEED", Warn.HEADLAMPS).contains(t)) check("a sentence: " + t, WhyWords.known(t));
        // the private folder may know a number that nobody here does: that is shown
        check("a text that nobody has sorted", Warn.warning(Warn.kind("SOMETHING NEW")));
    }

    /** Each of them comes, comes again, and goes, with one key and with the next one. */
    private static void shown() {
        for (String t : WARNING) {
            Log l = new Log();
            Warn.set(t, true, "");
            Warn.set(t, true, "");
            same("on: " + t, "[loud " + t + "] 1", l + " " + Warn.active.size());
            check("on the bell: " + t, Warn.worst() == Warn.kind(t) && WarnRows.on(Warn.active, WarnRows.CAR).size() == 1);
            Warn.set(t, false, "");
            same("over: " + t, "[loud " + t + ", over " + t + "] -1 1", l + " " + Warn.worst() + " " + Warn.cleared.size());
        }
        for (String t : QUIET) {
            Log l = new Log();
            Warn.set(t, true, "");
            same("a plain line: " + t, "[loud " + t + "]", l.toString());
            check("no dot, and in its own group: " + t, Warn.worst() == -1 && WarnRows.on(Warn.active, WarnRows.CAR).isEmpty() && WarnRows.on(Warn.active, WarnRows.MINOR).size() == 1);
            Warn.set(t, false, "");
            Warn.set(t, true, "");
            same("not said again with this key, and not among those that are over: " + t, "[loud " + t + ", gone " + t + ", list " + t + "] 0", l + " " + Warn.cleared.size());
            Warn.set(t, false, "");
            Warn.newKey();
            Warn.set(t, true, "");
            check("but with the next one: " + t, l.toString().endsWith("loud " + t + "]"));
        }
        // the large card with the car stands as long as the car suggests the headlamps, and nothing of it stays anywhere
        for (int i = 0; i < 2; i++) {
            Log l = new Log();
            Warn.set(Warn.HEADLAMPS, true, "");
            Warn.set(Warn.HEADLAMPS, true, "");
            check("the headlights are suggested, said once: " + l, Warn.lamps && l.toString().equals("[loud HEADLAMPS SUGGESTED]") && Warn.active.isEmpty() && Warn.worst() == -1);
            if (i == 0) Warn.set(Warn.HEADLAMPS, false, "");
            else Warn.clearAll();
            check("and not any more: " + l, !Warn.lamps && Warn.active.isEmpty() && Warn.cleared.isEmpty() && Warn.worst() == -1);
        }
        for (String t : LINE) {
            Log l = new Log();
            Warn.set(t, true, "");
            Warn.set(t, false, "");
            same("a line, and nowhere: " + t, "[loud " + t + "] 0 0 -1", l + " " + Warn.active.size() + " " + Warn.cleared.size() + " " + Warn.worst());
        }
        for (String t : NOTHING) {
            Log l = new Log();
            Warn.set(t, true, "");
            Warn.list(t, "was on at 4:12 pm");
            check("is it on? nobody knows: " + t, !Warn.on(t));
            Warn.set(t, false, "");
            same("nothing at all: " + t, "[] 0 0 -1", l + " " + Warn.active.size() + " " + Warn.cleared.size() + " " + Warn.worst());
        }
    }

    /** A storm alert is no fault of the car: a part of its own, and only a serious one is on the bell. */
    private static void storms() {
        Log l = new Log();
        Warn.weather("a", "HEAT ADVISORY", false, "", null);
        same("an ordinary one: no dot", -1, Warn.worst());
        Warn.weather("b", "TORNADO WARNING", true, "until 5 PM", null);
        same("a serious one", Warn.RED, Warn.worst());
        Warn.set("CHECK GAS CAP", true, "");
        Warn.set(Warn.ABS, true, "");
        same("each in its own part, the worst first", "SERVICE ABS / TORNADO WARNING, HEAT ADVISORY / CHECK GAS CAP", texts(WarnRows.CAR) + " / " + texts(WarnRows.STORM) + " / " + texts(WarnRows.MINOR));
        // "1 WARNING ON" on Performance: only what is wrong with the car, however much else is there
        same("the car's own are counted", "1 " + Warn.AMBER, Warn.count() + " " + Warn.worstOfCar());
        Warn.set("BATTERY NOT CHARGING", true, "");
        same("and the worst of them", "2 " + Warn.RED, Warn.count() + " " + Warn.worstOfCar());
        Warn.drop("BATTERY NOT CHARGING");
        Warn.drop(Warn.ABS);
        for (String t : QUIET) Warn.set(t, true, "");
        for (String t : LINE) Warn.set(t, true, "");
        same("nothing is wrong with it", "0 -1", Warn.count() + " " + Warn.worstOfCar());
        Warn.set(Warn.ABS, true, "");
        Warn.weatherLeft(new ArrayList<String>());
        same("and not among those that are gone again", "0 " + Warn.AMBER, Warn.cleared.size() + " " + Warn.worst());
    }

    private static String texts(int part) {
        StringBuilder s = new StringBuilder();
        for (Warn.Entry e : WarnRows.on(Warn.active, part)) s.append(s.length() == 0 ? "" : ", ").append(e.text);
        return s.toString();
    }

    /** 12/22/2026: the amplifier answers "off" to everything. Said once with each key, only when music plays, and gone when it is on. */
    private static void amplifier() {
        for (int kind = 0; kind < 2; kind++) {
            String w = LinkTests.KIND[kind] + "the stuck amplifier: ";
            final Rig r = LinkTests.car(kind);
            Log l = new Log();
            Amp.newKey();
            Amp.music(false);
            // 0 it says off, 1 it says nothing, 2 it turns on
            final int[] does = {0};
            r.device.module = f -> {
                if (f.equals(Amp.SOURCE_ON) && does[0] != 1) r.device.hear("AA 95 81 " + (does[0] == 0 ? "04 80 00 00 00" : "84 80 00 00 01"));
            };
            key(r);
            r.run(40000, true);
            same(w + "nobody listens to anything", "[]", l.toString());
            Amp.music(true);
            r.run(20000, true);
            same(w + "music begins", "[loud " + Warn.AMP + "] " + Warn.AMBER, l + " " + Warn.worst());
            Amp.music(false);
            Amp.music(true);
            r.run(60000, true);
            same(w + "once, and it stays there", "[loud " + Warn.AMP + "] true", l + " " + Warn.on(Warn.AMP));
            // the connection is made anew with the same key
            Amp.forget();
            check(w + "nobody hears it: nothing is claimed", !Warn.on(Warn.AMP));
            Tests.hears(r);
            r.device.hear("28 FF 40 06 07 0A 0A");
            here(r);
            r.run(40000, true);
            same(w + "only in the list then", "[loud " + Warn.AMP + ", gone " + Warn.AMP + ", list " + Warn.AMP + "]", l.toString());
            // the battery was off, and now it plays
            does[0] = 2;
            Tests.hears(r);
            r.device.hear("AA 95 81 84 80 00 00 01");
            r.run(100, true);
            check(w + "it is on: gone by itself", !Warn.on(Warn.AMP) && l.toString().endsWith("over " + Warn.AMP + "]"));
            l.l.clear();
            does[0] = 0;
            key(r);
            r.run(40000, true);
            same(w + "with the next key it is said again", "[loud " + Warn.AMP + "]", l.toString());
            for (int d = 1; d < 3; d++) {
                key(r);
                l.l.clear();
                does[0] = d;
                r.run(60000, true);
                same(w + (d == 1 ? "silence is no \"off\"" : "it turns on") + ": nothing is said", "[]", l.toString());
            }
            Amp.music(false);
            r.device.module = null;
        }
        check("what helps is short enough for a look: " + Amp.HELPS.length(), Amp.HELPS.length() <= 130 && Amp.HELPS.contains("1 minute") && WhyWords.of(Warn.AMP).words.contains(Amp.HELPS));
    }

    /** The card tells him to take the battery off: three of ours that were on the wire, and each of them with an "off" of its own. */
    private static void refused() {
        // how often it says "off" to the first, the second and the third
        int[][] says = {{1, 1, 1}, {3, 0, 0}, {3, 3, 0}, {0, 3, 3}, {2, 2, 2}};
        for (int kind = 0; kind < 2; kind++) for (int[] n : says) {
            String w = LinkTests.KIND[kind] + "\"off\" " + Arrays.toString(n) + " times: ";
            final Rig r = LinkTests.car(kind);
            Log l = new Log();
            Amp.newKey();
            Amp.music(true);
            final int[] at = {0};
            r.device.module = f -> {
                if (!f.equals(Amp.SOURCE_ON)) return;
                for (int i = 0; at[0] < 3 && i < n[at[0]]; i++) r.device.hear("AA 95 81 04 80 00 00 00");
                at[0]++;
            };
            key(r);
            r.run(40000, true);
            same(w + "told three times", 3, at[0]);
            boolean stuck = n[0] > 0 && n[1] > 0 && n[2] > 0;
            same(w + "the card", stuck, Warn.on(Warn.AMP));
            Amp.music(false);
            r.device.module = null;
        }
    }

    /** The key is turned while one of ours waits, and the cable misses that the starter is over. */
    private static void turned() {
        for (int kind = 0; kind < 2; kind++) {
            String w = LinkTests.KIND[kind] + "the amplifier and the key: ";
            final Rig r = LinkTests.car(kind);
            final boolean[] on = {false};
            r.device.module = f -> {
                if (!f.equals(Amp.SOURCE_ON)) return;
                on[0] = true;
                r.device.hear("AA 95 81 84 80 00 00 01");
            };
            Tests.key(r, "03");
            r.run(3000, true);
            Tests.key(r, "07");
            here(r);
            r.run(3000, true);
            // something is held in the car, so nothing of ours goes out, and ours for the amplifier waits
            check(w + "it can be held", Sender.hold(Traction.PRESS, Traction.LET_GO, 0, 3000, false) != null);
            r.run(2500, true);
            check(w + "not yet", !on[0]);
            r.device.hear("28 FF 40 06 08 0A 0A");
            r.run(3000, true);
            check(w + "nothing for the amplifier while the starter turns", !on[0]);
            // the word about "run" is missed, and what the car says when it is asked has the same meaning: see Again
            r.car.frame(Signals.bytes("28 FF 40 06 07 00 00"), SystemClock.now);
            r.run(9000, true);
            check(w + "and then it is told", on[0]);
            r.device.module = null;
        }
    }

    private static void key(Rig r) {
        Tests.key(r, "03");
        r.run(3000, true);
        Tests.key(r, "07");
        here(r);
    }

    /** It says every few seconds that it is there. */
    private static void here(Rig r) {
        r.run(500, true);
        Tests.hears(r);
        r.device.hear("08 FF 81 03");
    }
}
