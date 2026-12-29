package ctsv.dash;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** The book: every value, test and option of all four years, against what a real car answered. */
final class BookTests {
    private BookTests() {
    }

    private static final int[] YEARS = {2004, 2005, 2006, 2007};

    private static void check(String what, boolean ok) {
        Tests.check("book: " + what, ok);
    }

    private static void same(String what, Object want, Object got) {
        Tests.same("book: " + what, want, got);
    }

    static void all() throws Exception {
        years();
        size();
        words();
        numbers();
        scans();
        nothingKnown();
        tests();
        options();
        limits();
        ids();
        search();
        wideband();
        codes();
        broken();
    }

    private static int[] hex(String s) {
        s = s.replace(" ", "");
        int[] d = new int[s.length() / 2];
        for (int i = 0; i < d.length; i++) d[i] = Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        return d;
    }

    private static List<String> data(String name) throws IOException {
        List<String> l = new ArrayList<String>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(new File(new File(System.getProperty("assets")).getParentFile(), "test/data/" + name)), "UTF-8"))) {
            for (String s = r.readLine(); s != null; s = r.readLine()) if (!s.startsWith("#")) l.add(s);
        }
        return l;
    }

    private static void years() {
        for (int y : YEARS) {
            Book b = Book.of(y);
            same("year", y, b.year);
            check(y + " has its values, " + b.values().size(), b.values().size() > 700);
            check(y + " has its tests, " + b.tests().size(), b.tests().size() > 130);
            check(y + " has its options, " + b.options().size(), b.options().size() >= 35);
            same(y + " computers", 20, b.computers().size());
            int most = b.mostUsed().size();
            check(y + " most used, " + most, most >= 25 && most <= 35);
            // the same thing has the same id in both engines
            for (String id : "10.rpm 10.speed 10.coolant 10.oil_press 10.trans_temp 10.intake 10.battery 10.spark 10.knock 10.maf 10.map 10.throttle 10.pedal 10.trim_short_1 10.trim_long_2 10.oil_life 10.o2_1f 99.outside 86.tire_lf 28.side_g".split(" "))
                check(y + " has " + id, b.value(id) != null && b.value(id).most);
        }
        // the 5.7 liter engine has its own list
        same("oil life 2004", "10 22119F", Book.of(2004).value("10.oil_life").ask);
        same("oil life 2006", "10 1A6D", Book.of(2006).value("10.oil_life").ask);
        check("three gas pedal sensors only up to 2005", Book.of(2005).value("10.pedal_3") != null && Book.of(2006).value("10.pedal_3") == null);
        check("only 2007", Book.of(2007).value("10.maf_test") != null && Book.of(2006).value("10.maf_test") == null);
        check("not in 2007 any more", Book.of(2007).value("99.low_coolant") == null && Book.of(2004).value("99.low_coolant") != null);
        check("tap shift from 2006", Book.of(2005).option("42.set.tap") == null && Book.of(2006).option("42.set.tap") != null);
        check("heater tests 2006", Book.of(2006).test("10.do.heat_1f") != null && Book.of(2007).test("10.do.heat_1f") == null && Book.of(2007).test("10.do.heat_learn") != null);
        for (int y : new int[]{0, 2003, 2008}) {
            Book b = Book.of(y);
            check("nothing for " + y, b.values().isEmpty() && b.tests().isEmpty() && b.options().isEmpty() && b.computers().isEmpty() && b.search("fan").isEmpty() && b.mostUsed().isEmpty() && b.wideband(Wideband.ALL[0], false) == null);
        }
        check("kept", Book.of(2006) == Book.of(2006));
    }

    private static void size() {
        long n = new File(System.getProperty("assets"), Book.FILE).length();
        check("under 200 KB, " + n, n > 50000 && n < 200000);
        long best = Long.MAX_VALUE;
        for (int i = 0; i < 12; i++) {
            long t = Tests.worked();
            Book.of(YEARS[i % 4]);
            best = Math.min(best, Tests.worked() - t);
        }
        // on this computer; a radio is some 20 times slower
        check("read in " + best / 1000 + " us", best < 40000000L);
    }

    private static final String[] NOT_OURS = {"\u2013", "\u2014", "gearbox", "Gearbox", "VIN", "This parameter", "The scan tool", "Tech 2", "DTC", "Cmd", "Sw.", "Dr. ", "Psgr", "Drvr"};

    private static void ours(String where, String s) {
        check(where + " has words", s != null && !s.trim().isEmpty() && s.equals(s.trim()));
        for (String n : NOT_OURS) check(where + " says " + n + ": " + s, !s.contains(n));
        check(where + " has two blanks: " + s, !s.contains("  ") && !s.contains(" ,") && !s.contains("#") && !s.contains("$") && !s.contains("_"));
    }

    private static void words() {
        for (int y : YEARS) {
            Book b = Book.of(y);
            Set<String> names = new HashSet<String>(), ids = new HashSet<String>(), places = new HashSet<String>();
            for (Book.Computer c : b.computers()) {
                ours(c.id, c.name);
                ours(c.id, c.does);
                check(c.id + " has GM's name", !c.gm.isEmpty());
            }
            for (Book.Value v : b.values()) {
                ours(v.id, v.name);
                check(v.id + " is too long: " + v.name, v.name.length() <= 60);
                check(v.id + " begins large: " + v.name, !Character.isLowerCase(v.name.charAt(0)));
                check(y + ": two are called " + v.name, names.add(v.name));
                check(y + ": twice " + v.id, ids.add(v.id));
                check(v.id + " has a group", v.group != null && !v.group.isEmpty());
                check(v.id + " has a kind", v.kind != null);
                check(v.id + " has only a short name of GM: " + v.gm, !v.gm.isEmpty() && v.gm.split(" ").length <= 8 && !v.gm.contains("display"));
                check(v.id + " id", v.id.matches("[0-9a-f]{2}\\.[a-zA-Z0-9_]+") && v.id.startsWith(v.computer.id.toLowerCase() + "."));
                // the question: only reading, and in one of these forms
                check(v.id + " asks " + v.ask, v.ask.startsWith(v.computer.id + " ") && (v.computer.id.equals("10") ? v.ask.matches("10 (22[0-9A-F]{4}|1A6D)") : v.ask.matches("[0-9A-F]{2} 2A01[0-9A-F]{2}")));
                if (y < 2006 && v.computer.id.equals("10")) check(v.id + " asks the 5.7 liter engine", v.ask.matches("10 22[0-9A-F]{4}"));
                if (v.kind == Book.Kind.SWITCH || v.kind == Book.Kind.WORD) {
                    Set<String> brief = new HashSet<String>();
                    for (String w : v.says()) {
                        ours(v.id, w);
                        ours(v.id, v.brief(w));
                        check(v.id + " is short in a list: " + v.brief(w), v.brief(w).length() <= 20 && !v.brief(w).contains("~") && !w.contains("~"));
                        check(v.id + " says two things in the same short word: " + v.brief(w), brief.add(v.brief(w)));
                    }
                    if (v.kind == Book.Kind.SWITCH) same(v.id + " is one or the other", 2, v.says().size());
                    if (v.unit.isEmpty() && !v.says().isEmpty()) check(v.id + " has no unit", v.unit(true).isEmpty());
                } else {
                    check(v.id + " has a scale", v.lo < v.hi);
                    if (v.kind == Book.Kind.MIDDLE_BAR) check(v.id + " has its zero inside", v.lo < 0 && v.hi > 0);
                    if (v.normal != null) check(v.id + " normal " + v.normal.lo + " to " + v.normal.hi, !(v.normal.lo > v.normal.hi) && v.normal.when.matches("idle|warm|run|always"));
                }
                if (v.face != null) check(v.id + " on a gauge: " + v.face, v.face.length() <= 16 && v.face.equals(v.face.toUpperCase()));
                if (v.most) check(v.id + " is used, so it is fitted and certain", v.fitted && v.sure && v.face != null);
                if (!v.note.isEmpty()) {
                    ours(v.id, v.note);
                    check(v.id + " note is a sentence", v.note.endsWith("."));
                }
                // nobody reads the same thing twice from the same place
                if (!v.says().isEmpty() || v.kind != Book.Kind.WORD) check(y + ": the same twice, " + v.id, places.add(v.ask + "/" + v.gm + "/" + v.unit + "/" + v.name));
            }
            check(y + ": groups " + b.groups().size(), b.groups().size() >= 20);
            // what is only for GM stands last, in the list of a computer and in a group
            for (String g : b.groups()) {
                boolean last = false;
                for (Book.Value v : b.group(g)) {
                    check(y + ": " + v.id + " stands before what is for GM", v.forGm || !last);
                    last |= v.forGm;
                }
            }
            for (Book.Computer c : b.computers()) {
                boolean last = false;
                for (Book.Value v : b.values()) if (v.computer == c) {
                    check(y + ": " + v.id + " stands before what is for GM", v.forGm || !last);
                    last |= v.forGm;
                }
            }
            for (Book.Value v : b.values()) check(v.id + " is used, so it is not only for GM", !v.most || !v.forGm);
            for (String id : "c0.dash_mode c0.factory 87.id_phase 60.display 40.control 40.id_prom".split(" ")) check(id + " is for GM", b.value(id).forGm);
            for (String id : "10.coolant 40.id_part 28.fluid 42.trunk".split(" ")) check(id + " is for everybody", !b.value(id).forGm);
            int n = 0;
            for (String g : b.groups()) n += b.group(g).size();
            int fitted = 0;
            for (Book.Value v : b.values()) if (v.fitted) fitted++;
            same(y + ": every value in one group", fitted, n);
            check("no factory radio, no TV", !b.computer("80").fitted && !b.computer("87").fitted && !b.value("80.hours").fitted && !b.value("87.tuner").fitted);
        }
    }

    private static void number(String id, int year, String bytes, double want, String text, String metric) {
        Book.Value v = Book.of(year).value(id);
        double got = v.number(hex(bytes));
        check(year + " " + id + " " + bytes + ": wanted " + want + ", got " + got, Math.abs(got - want) <= 0.0006 * Math.abs(want) + 0.0005);
        same(year + " " + id, text, v.text(hex(bytes), false) + (v.unit.isEmpty() ? "" : " " + v.unit));
        same(year + " " + id + " metric", metric, v.text(hex(bytes), true) + (v.unit.isEmpty() ? "" : " " + v.unit(true)));
    }

    /** Some of every kind, worked out by hand. */
    private static void numbers() {
        number("10.rpm", 2006, "0D19", 838.25, "838 rpm", "838 rpm");
        number("10.coolant", 2006, "7E", 186.8, "187 °F", "86 °C");
        number("10.coolant", 2004, "7E", 186.8, "187 °F", "86 °C");
        number("10.oil_press", 2006, "54", 48.733, "49 psi", "336 kPa");
        // the 5.7 liter engine only has the volts of the sensor
        number("10.oil_press", 2005, "66", (102 * 1106 / 255.0 - 104) / 6.894757, "49 psi", "338 kPa");
        number("10.trim_short_1", 2006, "75", -8.59375, "-8.6 %", "-8.6 %");
        number("10.trim_long_1", 2006, "82", 1.5625, "1.6 %", "1.6 %");
        number("10.spark", 2006, "99", 12.5, "12.5 °", "12.5 °");
        number("10.maf", 2006, "065D", 16.29, "16.3 g/s", "16.3 g/s");
        number("10.map", 2006, "3F", 63 * 0.2952998, "18.6 inHg", "63 kPa");
        number("10.map", 2004, "3F", 63 * 0.2952998, "18.6 inHg", "63 kPa");
        number("10.vacuum", 2006, "28", 40 * 0.2952998, "11.8 inHg", "40 kPa");
        number("10.baro", 2006, "66", 102 * 0.2952998, "30.1 inHg", "102 kPa");
        // GM: -32.7 to 14.0 mm of mercury is -17.5 to 7.5 inches of water
        number("10.tank_press", 2006, "18BD", 6333 * 0.0018 * 0.5352402, "6.1 inH2O", "1.52 kPa");
        number("10.tank_press", 2004, "00", 13.995 * 0.5352402, "7.5 inH2O", "1.87 kPa");
        number("10.tank_press", 2004, "FF", (13.995 - 255 * 0.18315) * 0.5352402, "-17.5 inH2O", "-4.36 kPa");
        number("10.battery", 2006, "92", 14.6, "14.6 V", "14.6 V");
        number("10.o2_1f", 2006, "BB", 187 * 1106 / 255.0, "811 mV", "811 mV");
        number("10.oil_life", 2006, "F1", 94.51, "95 %", "95 %");
        number("10.fuel_left", 2004, "0400", 64 / 4.0 / 3.785412, "4.2 gal", "16.0 L");
        number("10.torque", 2004, "FF00", -256 * 0.0264 / 1.355818, "-5 lb-ft", "-7 Nm");
        number("10.miles_clear", 2006, "0009", 45 / 1.609344, "28 mi", "45 km");
        number("10.cat_1", 2006, "0A8C", 446, "446 °F", "230 °C");
        number("10.run_time", 2006, "0E3D", 3645, "1:00:45", "1:00:45");
        number("99.outside", 2006, "CDCE80395A83", (131 * 80 / 255.0 - 30) * 1.8 + 32, "52 °F", "11 °C");
        number("99.inside", 2006, "CDCE80395A83", 16 * 1.8 + 32, "61 °F", "16 °C");
        number("28.wheel", 2006, "5327FF880000", -30, "-30.0 °", "-30.0 °");
        number("28.side_g", 2006, "7C02800000", 0.0188, "0.02 g", "0.02 g");
        number("28.press", 2006, "00000000190A", 117.6078, "118 psi", "811 kPa");
        number("28.ves_ask", 2006, "E4E3", 0.8941, "0.9 A", "0.9 A");
        number("86.tire_lf", 2006, "20212223", 32 * 7 / 6.894757, "32 psi", "224 kPa");
        number("86.tire_rr", 2006, "20212223", 34 * 7 / 6.894757, "35 psi", "238 kPa");
        number("86.tire_lr", 2006, "20212223", 35 * 7 / 6.894757, "36 psi", "245 kPa");
        number("c0.learn_time", 2006, "000600000000", 540, "9:00", "9:00");
        Book b = Book.of(2006);
        same("a kept pressure", "14.8/50/kPa", b.value("10.map").show(14.765, false) + "/" + b.value("10.map").show(14.765, true) + "/" + b.value("10.map").unit(true));
        check("a time", b.value("10.run_time").time() && !b.value("10.rpm").time());
        same("no -0", "0", b.value("10.coolant").show(-0.2, false));
        same("a kept number", "82", b.value("10.coolant").show(180, true));
        same("a kept switch", "On", b.value("10.fan_1").show(1, true));
        same("part number", "12345678", b.value("40.id_part").text(hex("00BC614E"), false));
        same("letters", "K1234", b.value("40.id_serial").text(hex("004B31323334"), false));
        same("as the bytes are", "1A2B", b.value("40.id_cal").text(hex("1A2B"), false));
        same("year built", "2005", b.value("a0.id_year").text(hex("000035"), false));
        // the long one for the big view, the short one for a list
        Book.Value coil = b.value("10.wire_coil_1");
        same("wiring", "Shorted to ground or open/Ground or open/Shorted to power/OK/--", coil.text(hex("01"), false) + "/" + coil.brief(coil.text(hex("01"), false)) + "/" + coil.brief(coil.text(hex("14"), false)) + "/" + coil.brief(coil.text(hex("3F"), false)) + "/" + coil.brief(Book.NONE));
        same("a number stays", "187", b.value("10.coolant").brief("187"));
        // a bit that is 0 when the thing is so
        same("driver door", "Open", b.value("a0.open").text(hex("021002"), false));
        same("coolant OK", "OK", b.value("99.low_coolant").text(hex("50"), false));
        same("coolant low", "Low", b.value("99.low_coolant").text(hex("70"), false));
        same("coolant low lights up", 1.0, b.value("99.low_coolant").number(hex("70")));
        same("parking brake", "On/Off", b.value("60.park_brake").text(hex("8C"), false) + "/" + b.value("60.park_brake").text(hex("88"), false));
        same("both bytes", "Unlock/Lock/Not turned", b.value("a0.key_lock").text(hex("0400"), false) + "/" + b.value("a0.key_lock").text(hex("0008"), false) + "/" + b.value("a0.key_lock").text(hex("0000"), false));
        same("self-test", "Yes/No", b.value("10.done_cat").text(hex("00000000"), false) + "/" + b.value("10.done_cat").text(hex("00000001"), false));
        same("knock in cylinder 1 and 8", "Yes/Yes/No", b.value("10.knock_c1").text(hex("8100"), false) + "/" + b.value("10.knock_c8").text(hex("8100"), false) + "/" + b.value("10.knock_c4").text(hex("8100"), false));
        for (int y : new int[]{2004, 2006, 2007}) same(y + " with the theft system", "No/Yes", Book.of(y).value("10.theft_alone").text(hex("01"), false) + "/" + Book.of(y).value("10.theft_alone").text(hex("11"), false));
    }

    /** Everything a 2006 answered, against a second decoder. */
    private static void scans() throws IOException {
        Book b = Book.of(2006);
        Set<String> seen = new HashSet<String>();
        for (String l : data("book-scans.txt")) {
            String[] p = l.split("\t");
            Book.Value v = b.value(p[2]);
            check("scan: no " + p[2], v != null);
            if (v == null) continue;
            seen.add(v.id);
            same("scan: " + v.id + " is asked by", p[0], v.ask);
            int[] d = hex(p[1]);
            check("scan: " + v.id + " needs " + v.needs() + " bytes", d.length >= v.needs());
            if (p[3].startsWith("=")) same("scan: " + v.id + " " + p[1], p[3].substring(1), v.text(d, false));
            else {
                double want = Double.parseDouble(p[3]), got = v.number(d);
                // the other one rounds to two places and has shorter factors, and 40.16 instead of 40 for the converters
                check("scan: " + v.id + " " + p[1] + ", wanted " + want + ", got " + got, Math.abs(got - want) <= 0.006 * Math.abs(want) + (v.id.startsWith("10.cat_") ? 0.4 : 0.02));
            }
        }
        check("scan: " + seen.size() + " values", seen.size() > 590);
        // every value the car has answered says so, and is in the scan or in the short list of what the other decoder can't do
        int other = 0;
        for (Book.Value v : b.values()) if (v.tried && !seen.contains(v.id)) other++;
        check("scan: " + other + " were only heard", other < 60);
        for (String id : seen) check("scan: " + id + " was tried", b.value(id).tried);
        for (Book.Value v : Book.of(2004).values()) if (v.computer.id.equals("10")) check("2004: nobody has tried " + v.id, !v.tried);
        // the readings two computers agree on
        double engine = b.value("10.coolant").number(hex("36")), climate = b.value("99.coolant").number(hex("000036932200"));
        same("coolant, two computers", engine, climate);
    }

    private static void nothingKnown() {
        Random r = new Random(5);
        for (int y : YEARS) for (Book.Value v : Book.of(y).values()) {
            for (int[] d : new int[][]{null, new int[0], new int[v.needs() - 1]}) {
                check(v.id + " without its bytes", Double.isNaN(v.number(d)));
                same(v.id + " without its bytes", "--", v.text(d, true));
            }
            for (int k = 0; k < 8; k++) {
                int[] d = new int[v.needs() + k % 3];
                for (int i = 0; i < d.length; i++) d[i] = k == 0 ? 0 : k == 1 ? 255 : r.nextInt(256);
                double n = v.number(d);
                String t = v.text(d, k % 2 == 0);
                check(v.id + " says something: " + t, !t.isEmpty() && (v.says().isEmpty() || !t.contains("*")) && !t.contains("null") && !t.contains("NaN"));
                if (v.kind == Book.Kind.SWITCH) check(v.id + " is 0 or 1", Double.isNaN(n) || n == 0 || n == 1);
                if (v.kind != Book.Kind.WORD) same(v.id + " not known in both", Double.isNaN(n), t.equals("--"));
            }
        }
        Book b = Book.of(2006);
        // four sensors that do not answer, as on the car: not known, never 0
        for (String w : new String[]{"lf", "rf", "lr", "rr"}) {
            same("tire " + w, "--", b.value("86.tire_" + w).text(hex("808080800000"), false));
            check("tire " + w, Double.isNaN(b.value("86.tire_" + w).number(hex("808080800000"))));
            same("tire sensor " + w, "Fault", b.value("86.sensor_" + w).text(hex("808080800000"), false));
            same("tire sensor mode " + w, "--", b.value("86.mode_" + w).text(hex("FFFFFFFFFF"), false));
        }
        same("engine off time", "--", b.value("10.engine_off_time").text(hex("FFFF"), false));
        same("a word nobody has", "--", b.value("10.cruise_why_1").text(hex("77"), false));
        same("year", "--", b.value("40.id_year").text(hex("000000"), false));
        same("letters", "--", b.value("40.id_serial").text(hex("000000000000"), false));
    }

    private static void tests() {
        Set<String> rows = new HashSet<String>();
        for (String[] t : BookSends.TESTS) {
            check("sends: twice " + t[1] + t[2], rows.add(t[0] + t[1] + t[2]));
            for (int i = 3; i < t.length; i++) if (i != 4 || !t[i].isEmpty()) check("sends: " + t[2] + " " + t[i], t[i].matches("AE([0-9A-F]{2}){6,7}|3B6DFF|20"));
        }
        for (int y : YEARS) {
            Book b = Book.of(y);
            int n = 0;
            for (String[] t : BookSends.TESTS) if (t[0].indexOf((char) ('0' + y % 10)) >= 0) n++;
            same(y + ": every row of the code has its words", n, b.tests().size());
            Set<String> names = new HashSet<String>();
            for (Book.Test t : b.tests()) {
                ours(t.id, t.name);
                ours(t.id, t.does);
                check(t.id + " says what happens in a sentence: " + t.does, t.does.endsWith(".") && t.does.length() <= 130 && Character.isUpperCase(t.does.charAt(0)));
                check(y + ": two tests are called " + t.name, names.add(t.computer.id + t.name));
                check(t.id + " goes to its own computer", t.on.startsWith(t.computer.id + " ") && (t.off == null || t.off.startsWith(t.computer.id + " ")));
                // 7 bytes fit into one message on the engine's network, 8 with the service on the body network
                int bytes = (t.on.length() - 3) / 2;
                check(t.id + " fits: " + t.on, bytes <= (t.computer.id.equals("10") && y >= 2006 ? 7 : 8));
                check(t.id + " has a time", t.most >= 1 && t.most <= 120);
                check(t.id + " off and running", !(t.engineOff && t.running));
                check(t.id + " off is not on", !t.on.equals(t.off));
                if (!t.once) {
                    check(t.id + " is given back", !t.back.isEmpty());
                    // what was taken in one packet has to be let go in the same one
                    String packet = t.on.substring(0, 7);
                    boolean let = false;
                    for (String k : t.back) let |= k.startsWith(packet) || k.equals(t.computer.id + " 20");
                    check(t.id + " lets go what it took: " + t.on + " " + t.back, let);
                    for (String k : t.back) check(t.id + " is not held by what gives it back", !k.equals(t.on));
                }
                for (String w : t.watch) check(y + ": " + t.id + " watches " + w, b.value(w) != null && b.value(w).fitted | !t.fitted);
                if (t.fitted && !t.once) check(t.id + " can be seen", !t.watch.isEmpty() || t.computer.id.equals("97"));
            }
            for (String id : new String[]{"10.do.throttle", "10.do.fuel_pump", "10.do.starter"}) if (b.test(id) != null) check(id + " only with the engine off", b.test(id).engineOff && b.test(id).standing);
            for (Book.Test t : b.tests()) if (t.id.contains(".do.cyl_")) check(t.id + " only standing with the engine running", t.running && t.standing);
        }
        careful();
        // the ones that were done in a car
        Book b = Book.of(2006);
        same("fans low", "10 AE20000000C000/10 AE200000008000/[10 AE200000000000]", b.test("10.do.fans_low").on + "/" + b.test("10.do.fans_low").off + "/" + b.test("10.do.fans_low").back);
        same("fans high", "10 AE20000000F000", b.test("10.do.fans_high").on);
        same("fuel pump", "10 AE18000008 00FF/3".replace(" 00", "00"), b.test("10.do.fuel_pump").on + "/" + b.test("10.do.fuel_pump").most);
        same("skip shift", "10 AE20000C000000", b.test("10.do.skip").on);
        same("A/C", "10 AE203000000000", b.test("10.do.ac").on);
        for (String id : new String[]{"10.do.fans_low", "10.do.fans_high", "10.do.fuel_pump", "10.do.skip", "10.do.ac", "42.do.trunk", "60.do.sweep"}) check(id + " was tried", b.test(id).tried);
        check("not tried", !b.test("10.do.throttle").tried && !Book.of(2004).test("10.do.fans_low").tried);
        same("trunk", "42 AE01040400000000", b.test("42.do.trunk").on);
        same("window down", "A0 AE02101000000000/[A0 AE02000000000000, A0 AE01000000000000]", b.test("a0.do.win_down").on + "/" + b.test("a0.do.win_down").back);
        same("fans 2004", "10 AE010000C0C00000", Book.of(2004).test("10.do.fans_high").on);
        same("the A/C clutch of 2004 has no message of its own to switch it off", null + "", Book.of(2004).test("10.do.ac").off + "");
        same("oil life", "10 3B6DFF", b.test("10.do.oil_reset").on);
        same("bleeder valve", "28 AE0185C000000000/[28 20]", b.test("28.do.valve_rr_out").on + "/" + b.test("28.do.valve_rr_out").back);
        // the cylinders sit in the bits in firing order, like the knock and the injector bits do not
        String[] bits = {"80", "10", "01", "02", "04", "08", "20", "40"};
        for (int c = 1; c <= 8; c++) same("cylinder " + c, "10 AE1880" + bits[c - 1] + "000000", b.test("10.do.cyl_" + c).on);
        // the 5.7 has the same bits in the last byte of its own message, and its pump runs shorter
        for (int y = 2004; y <= 2005; y++) {
            Book old = Book.of(y);
            for (int c = 1; c <= 8; c++) {
                Book.Test t = old.test("10.do.cyl_" + c);
                same(y + ": cylinder " + c, "10 AE020000E00000" + bits[c - 1] + "/null/[10 AE02000000000000]/10", t.on + "/" + t.off + "/" + t.back + "/" + t.most);
            }
            same(y + ": fuel pump", "10 AE01000004040000/2", old.test("10.do.fuel_pump").on + "/" + old.test("10.do.fuel_pump").most);
        }
        for (int y : YEARS) check(y + ": what nobody knows the meaning of is not there", Book.of(y).test("10.do.spark") == null && Book.of(y).test("10.do.idle_spark") == null);
    }

    /** What can hurt somebody or the car, by name: a new test is on this list, or somebody has thought about it and it is not. */
    private static void careful() {
        String all = " 10.do.fans_low 10.do.fans_high 10.do.fans_23 10.do.ac 10.do.fuel_pump 10.do.rev_lock 10.do.seal 10.do.heat_1f 10.do.heat_2f 10.do.heat_1r 10.do.heat_2r 10.do.heat 10.do.throttle 10.do.starter"
                + " 10.do.main_relay 10.do.cyl_1 10.do.cyl_2 10.do.cyl_3 10.do.cyl_4 10.do.cyl_5 10.do.cyl_6 10.do.cyl_7 10.do.cyl_8 10.do.oil_reset 10.do.crank_learn"
                + " 28.do.valve_lf_in 28.do.valve_lf_out 28.do.valve_rf_in 28.do.valve_rf_out 28.do.valve_lr_in 28.do.valve_lr_out 28.do.valve_rr_in 28.do.valve_rr_out 28.do.valve_iso_f 28.do.valve_iso_r"
                + " 28.do.valve_prime_f 28.do.valve_prime_r 28.do.pump 28.do.ves_firm 28.do.ves_light 42.do.trunk 42.do.shift_lock a0.do.win_up a1.do.win_up a2.do.win_up a3.do.win_up"
                + " a6.do.forward a6.do.back a6.do.front_up a6.do.front_down a6.do.rear_up a6.do.rear_down a6.do.back_forward a6.do.back_back a6.do.memory_1 a6.do.memory_2 a6.do.exit_1 a6.do.exit_2 ";
        String set = " 40.set.hid 40.set.tpm 40.set.ves 40.set.alarm 40.set.country 40.set.rhd a0.set.car a1.set.car ";
        Set<String> seen = new HashSet<String>();
        for (int y : YEARS) {
            for (Book.Test t : Book.of(y).tests()) {
                same(y + ": " + t.id + " only with a warning", all.contains(" " + t.id + " "), t.careful);
                if (t.careful) seen.add(t.id);
                // whatever touches the brakes, the steering or a seat somebody sits in
                if (t.computer.id.equals("28") || t.computer.id.equals("A6") && !t.id.contains("lumbar")) check(t.id + " only with a warning", t.careful);
                check(t.id + " is not careful and for GM alone", !t.careful || !t.forGm);
            }
            for (Book.Option o : Book.of(y).options()) {
                same(y + ": " + o.id + " only with a warning", set.contains(" " + o.id + " "), o.careful);
                if (o.careful) seen.add(o.id);
            }
        }
        same("all of them are there", all.trim().split(" ").length + set.trim().split(" ").length, seen.size());
    }

    private static void options() {
        for (String[] o : BookSends.OPTIONS) check("sends: " + o[1], o[2].matches("3B[0-9A-F]{2}") && o[3].length() == 12);
        for (int y : YEARS) {
            Book b = Book.of(y);
            Set<String> names = new HashSet<String>();
            for (Book.Option o : b.options()) {
                ours(o.id, o.name);
                ours(o.id, o.does);
                check(o.id + " says what it changes in a sentence", o.does.endsWith("."));
                check(y + ": two options are called " + o.name, names.add(o.name));
                check(o.id + " reads " + o.ask + " and writes " + o.write, o.ask.matches("[0-9A-F]{2} 3C[0-9A-F]{2}") && o.write.equals(o.ask.replace(" 3C", " 3B")) && o.ask.startsWith(o.computer.id));
                check(o.id + " has choices", o.choices.size() >= 2);
                same(o.id + " six bytes", 6, o.mask.length);
                Random r = new Random(3);
                for (Book.Choice c : o.choices) {
                    ours(o.id, c.name);
                    int any = 0;
                    for (int i = 0; i < 6; i++) {
                        check(o.id + " stays in its own bits", (c.bits[i] & ~o.mask[i]) == 0);
                        any |= o.mask[i];
                    }
                    check(o.id + " has bits", any != 0);
                    int[] block = new int[6];
                    for (int i = 0; i < 6; i++) block[i] = r.nextInt(256);
                    int[] made = o.with(block, c);
                    for (int i = 0; i < 6; i++) check(o.id + " leaves the others alone", ((made[i] ^ block[i]) & ~o.mask[i]) == 0);
                    same(o.id + " is then set", c.name, o.now(made).name);
                }
                check(o.id + " never without the whole block", o.with(new int[5], o.choices.get(0)) == null && o.with(null, o.choices.get(0)) == null && o.now(null) == null);
                // some computers have a shorter one: what lies in it can be read, and what does not is not made up
                for (int n = 0; n < 6; n++) {
                    boolean all = true;
                    for (int i = n; i < 6; i++) all &= o.mask[i] == 0;
                    check(o.id + " in a block of " + n, o.in(new int[n]) == all && (all || o.now(new int[n]) == null) && o.with(new int[n], o.choices.get(0)) == null);
                }
            }
        }
        // recorded on a car: read, one bit changed, written back
        Book b = Book.of(2006);
        int[] was = hex("FFFF010E9300");
        Book.Option drl = b.option("40.set.drl");
        same("daytime running lights", "On, United States", drl.now(was).name);
        for (String[] p : new String[][]{{"Off", "FFFF010E8300"}, {"On, Canada", "FFFF010EA300"}, {"On, United States", "FFFF010E9300"}})
            for (Book.Choice c : drl.choices) if (c.name.equals(p[0])) same("daytime running lights " + p[0], Arrays.toString(hex(p[1])), Arrays.toString(drl.with(was, c)));
        same("written with", "40 3B80", drl.write);
        String[][] rest = {{"hid", "Xenon"}, {"fog", "United States"}, {"twilight", "On"}, {"reverse_unlock", "On"}, {"memory", "Has it"}, {"country", "United States"}};
        for (String[] p : rest) same("in the same block: " + p[0], p[1], b.option("40.set." + p[0]).now(was).name);
        // three bytes at once
        Book.Option locks = b.option("42.set.locks_1");
        for (Book.Choice c : locks.choices) if (c.name.startsWith("Lock, driver door unlocks at key off")) same("door locks", Arrays.toString(hex("0F0F8F0FFF0F")), Arrays.toString(locks.with(hex("0F0F0F0F0F0F"), c)));
    }

    private static void limits() {
        for (int y : YEARS) {
            Book b = Book.of(y);
            Book.Value oil = b.value("10.oil_press");
            for (double rpm = 400; rpm < 7000; rpm += 50) check("oil at " + rpm, Math.abs(oil.limits.redUnder(rpm) - OilWatch.least((float) rpm)) < 0.001);
            same(y + " oil", "0 1 2 2 0 1 0", oil.level(30, 800) + " " + oil.level(19, 800) + " " + oil.level(5.9, 800) + " " + oil.level(23.9, 5000) + " " + oil.level(24.1, 5000) + " " + oil.level(81, 5000) + " " + oil.level(0, 0));
            same(y + " oil, nobody knows the engine speed", 0, oil.level(3, Double.NaN));
            same(y + " coolant", "0 1 2 0", b.value("10.coolant").level(243, 0) + " " + b.value("10.coolant").level(243.5, 0) + " " + b.value("10.coolant").level(253.5, 0) + " " + b.value("10.coolant").level(Double.NaN, 0));
            same(y + " transmission", "0 1 2", b.value("10.trans_temp").level(265, 0) + " " + b.value("10.trans_temp").level(266, 0) + " " + b.value("10.trans_temp").level(291, 0));
            same(y + " battery", "2 1 0 0 2", b.value("10.battery").level(10.9, 0) + " " + b.value("10.battery").level(11.2, 0) + " " + b.value("10.battery").level(12.5, 0) + " " + b.value("10.battery").level(14.9, 0) + " " + b.value("10.battery").level(16.1, 0));
            same(y + " tires", "2 1 0 1", b.value("86.tire_lf").level(4, 0) + " " + b.value("86.tire_lf").level(24, 0) + " " + b.value("86.tire_lf").level(30, 0) + " " + b.value("86.tire_lf").level(43, 0));
            // no number from GM, no color
            Set<String> with = new HashSet<String>();
            for (Book.Value v : b.values()) {
                if (v.limits != null) {
                    with.add(v.id);
                    check(v.id + " has its source", v.limits.from.startsWith("GM "));
                    ours(v.id, v.limits.from);
                } else same(v.id + " has no color", 0, v.level(1e9, 3000) + v.level(-1e9, 3000));
            }
            same(y + " values with colors", 11, with.size());
            check(y + " none for these", b.value("10.oil_temp") == null || b.value("10.oil_temp").limits == null && b.value("10.knock").limits == null && b.value("10.trim_long_1").limits == null);
        }
        check("fuel by its unit", Book.of(2006).value("10.fuel").level(13, 0) == 1 && Book.of(2004).value("10.fuel_left").level(2.4, 0) == 1 && Book.of(2004).value("10.fuel_left").level(2.6, 0) == 0);
        Book.Range r = Book.of(2006).value("10.coolant").normal;
        same("normal", "190.0 221.0 idle", r.lo + " " + r.hi + " " + r.when);
        check("no lower end", Double.isNaN(Book.of(2006).value("10.trans_temp").normal.lo));
    }

    /** People have these in their settings. */
    private static void ids() throws IOException {
        List<String> l = data("book-ids.txt");
        check("ids: " + l.size(), l.size() > 1000);
        for (int y : YEARS) {
            Book b = Book.of(y);
            for (String s : l) {
                String[] p = s.split(" ");
                if (p[1].indexOf((char) ('0' + y % 10)) >= 0) check(y + ": " + p[0] + " is gone", b.value(p[0]) != null || b.test(p[0]) != null || b.option(p[0]) != null);
            }
        }
    }

    private static String name(Object o) {
        return o instanceof Book.Value ? ((Book.Value) o).name : o instanceof Book.Test ? "test " + ((Book.Test) o).name : o instanceof Book.Option ? "option " + ((Book.Option) o).name : ((Book.Computer) o).name;
    }

    private static void finds(int year, String words, String... first) {
        List<Object> l = Book.of(year).search(words);
        List<String> names = new ArrayList<String>();
        for (Object o : l) names.add(name(o));
        for (String f : first) {
            int at = names.indexOf(f);
            check(year + ": \"" + words + "\" finds " + f + ", but " + names.subList(0, Math.min(8, names.size())), at >= 0 && at < 12);
        }
    }

    private static void search() {
        for (int y : YEARS) {
            finds(y, "fan", "test Engine fans, low speed", "test Engine fans, high speed", "test Blower motor, full speed", "Fan relay 1");
            finds(y, "fans", "test Engine fans, low speed", "Fan relay 1");
            finds(y, "oil", "test Reset the oil life", "Oil pressure", "Oil life left");
            finds(y, "Trans temp", "Transmission temperature");
            finds(y, "transmision", "Transmission temperature");
            finds(y, "knock", "Knock retard");
            finds(y, "window", "test Window down, driver door", "test Window up, driver door");
            finds(y, "windows", "test Window down, driver door");
            finds(y, "tire", "Tire pressure, left front", "option Tire pressure monitor");
            finds(y, "tires", "Tire pressure, left front");
            finds(y, "tyre pressure", "Tire pressure, left front");
            finds(y, "oil presure", "Oil pressure");
            finds(y, "collant", "Coolant temperature");
            finds(y, "ect", "Coolant temperature");
            finds(y, "water temp", "Coolant temperature");
            finds(y, "volts", "Battery voltage");
            finds(y, "battery", "Battery voltage");
            finds(y, "check engine", "test Check engine light", "Check engine light");
            finds(y, "o2", "Oxygen sensor, bank 1, front");
            finds(y, "headlights", "option Automatic headlights");
            finds(y, "horn", "test Horn");
            finds(y, "trunk", "test Trunk", "Trunk");
            finds(y, "EBCM", "Brakes");
            check(y + ": GM's short name of a computer", Book.of(y).search("DIM").contains(Book.of(y).computer("40")));
            finds(y, "blower", "test Blower motor, full speed");
            finds(y, "tach", "RPM");
            finds(y, "headlight type", "option Headlight type");
            finds(y, "baro", "Barometric pressure");
            finds(y, "timing", "Spark timing");
            finds(y, "gas pedal", "Gas pedal");
            finds(y, "a/c", "test A/C compressor");
            finds(y, "evap", "test EVAP vent valve", "EVAP purge valve");
            finds(y, "daytime", "option Daytime running lights");
            finds(y, "misfire", "Misfires now, cylinder 1");
        }
        finds(2006, "oil temp", "Oil temperature");
        Book b = Book.of(2006);
        same("first for trans temp", "Transmission temperature", name(b.search("trans temp").get(0)));
        same("tests stand first", true, b.search("fan").get(0) instanceof Book.Test);
        for (String no : new String[]{null, "", "  ", "?!", "xqzwv", "fan xqzwv"}) check("nothing for " + no, b.search(no).isEmpty());
        // what this car does not have only when it is asked for
        for (Object o : b.search("antenna")) check("not in this car: " + name(o), o instanceof Book.Value ? ((Book.Value) o).fitted : !(o instanceof Book.Test) || ((Book.Test) o).fitted);
        check("all of it", b.search("antenna", true).size() > b.search("antenna").size() + 5);
        // while somebody types
        for (String s = "transmission temperature"; !s.isEmpty(); s = s.substring(0, s.length() - 1))
            if (s.length() >= 2) check("typed so far: " + s, b.search(s, false).contains(b.value("10.trans_temp")));
        long t = Tests.worked();
        for (int i = 0; i < 20; i++) b.search("oxigen sensr");
        t = Tests.worked() - t;
        check("quick enough, " + t / 20000 + " us", t < 20 * 60000000L);
        same("one letter", "switch", Find.singular("switch"));
        same("plural", "battery", Find.singular("batteries"));
    }

    private static void wideband() {
        Wideband.Gauge aem = Wideband.find("aem");
        check("AEM", Math.abs(aem.afr(2.5) - 13.25) < 1e-9 && Math.abs(aem.afr(0.5) - 8.5) < 1e-9 && Math.abs(aem.afr(4.5) - 18) < 1e-9);
        same("AEM not ready", "Not ready", aem.says(0.22));
        same("AEM error", "Sensor error", aem.says(4.6));
        same("AEM fine", "", aem.says(3));
        // in plain air it stands at 4.50, and what the engine computer reads there is a hair more or less: no page may call that an error, hunt 17
        for (double v = 4.49; v <= 4.51; v += 0.001)
            check("the top of the scale on both pages: " + v, aem.says(v).isEmpty() && Math.abs(aem.afr(v) - 18) < 0.03 && aem.afr(v) == WidebandSet.afr(aem, v) && new WidebandSet.State().look(aem, v, true, 1000) == WidebandSet.READING);
        check("and where the maker says error, both say so", aem.says(4.53).equals("Sensor error") && Double.isNaN(WidebandSet.afr(aem, 4.53)));
        Book wired = Book.of(2006);
        Book.Value w = wired.wideband(aem, false);
        same("a word has no unit behind it", "|:1|", Reads.unit(w, "Sensor error") + "|" + Reads.unit(w, "18.0") + "|" + Reads.unit(w, Book.NONE));
        wired.wideband(null, false);
        check("no number then", Double.isNaN(aem.afr(0.22)) && Double.isNaN(aem.afr(4.6)) && Double.isNaN(aem.afr(Double.NaN)));
        Set<String> ids = new HashSet<String>(), names = new HashSet<String>();
        for (Wideband.Gauge g : Wideband.ALL) {
            check("gauge " + g.id, ids.add(g.id) && names.add(g.name) && g.id.matches("[a-z0-9_]+") && !g.id.equals(Wideband.OWN));
            ours(g.id, g.name);
            if (!g.note.isEmpty()) ours(g.id, g.note);
            check(g.id + " gives a ratio that can be", g.k > 1 && g.k < 4 && g.afr(g.lo) >= 7 && g.afr(g.lo) <= 10.5 && g.afr(g.hi) >= 15.9 && g.afr(g.hi) <= 22.5);
            check(g.id + " is found", Wideband.find(g.id) == g);
        }
        check("the points of the makers", Math.abs(Wideband.find("innovate").afr(5) - 22.39) < 1e-9 && Math.abs(Wideband.find("zeitronix").afr(5) - 19.6) < 1e-9 && Math.abs(Wideband.find("ballenger").afr(5) - 16) < 1e-9
                && Math.abs(Wideband.find("aem_old").afr(4.25) - 18.5) < 1e-9 && Math.abs(Wideband.find("autometer_street").afr(4) - 17) < 1e-9 && Math.abs(Wideband.find("dynojet").afr(5) - 18) < 1e-9);
        check("nobody has that", Wideband.find("nobody") == null);
        Wideband.Gauge own = Wideband.own(1, 11, 4, 17);
        check("own points", Math.abs(own.afr(2.5) - 14) < 1e-9 && own.id.equals(Wideband.OWN));
        check("own points the other way round", Math.abs(Wideband.own(4, 17, 1, 11).afr(0) - 9) < 1e-9);
        for (double[] p : new double[][]{{1, 11, 1, 17}, {1, 11, 1.2, 12}, {-1, 11, 4, 17}, {0, 11, 6, 17}, {0, 0, 5, 20}, {0, 14, 5, 14}, {Double.NaN, 11, 4, 17}, {0, 10, 5, 99}}) check("no line: " + Arrays.toString(p), Wideband.own(p[0], p[1], p[2], p[3]) == null);
        // what the car said: engine off in plain air, and 15 seconds after the start, when the gauge was not ready
        String fine = Wideband.ask(2006, false), coarse = Wideband.ask(2004, false);
        same("asks", "10 220032 10 220032 10 22114E 10 22114E 10 221144 10 221144", fine + " " + Wideband.ask(2007, false) + " " + coarse + " " + Wideband.ask(2005, false) + " " + Wideband.ask(2004, true) + " " + Wideband.ask(2006, true));
        double off = Wideband.volts(fine, hex("C5B6")), idle = Wideband.volts(fine, hex("18BD"));
        check("engine off " + off, Math.abs(off - Wideband.volts(coarse, hex("E5"))) < 0.02 && Math.abs(aem.afr(off) - 18) < 0.05);
        check("idle " + idle, Math.abs(idle - Wideband.volts(coarse, hex("0B"))) < 0.02 && aem.says(idle).equals("Not ready"));
        check("no bytes", Double.isNaN(Wideband.volts(fine, null)) && Double.isNaN(Wideband.volts(fine, hex("C5"))) && Double.isNaN(Wideband.volts(coarse, new int[0])));
        for (int y : YEARS) {
            Book b = Book.of(y);
            int n = b.values().size();
            check(y + ": none before", b.value(Book.WIDEBAND) == null && b.search("wideband").isEmpty());
            Book.Value v = b.wideband(aem, false);
            same(y + ": one more", n + 1, b.values().size());
            check(y + ": like all others", b.value(Book.WIDEBAND) == v && b.mostUsed().contains(v) && b.group("Fuel").contains(v) && b.search("wideband").get(0) == v && b.search("afr").get(0) == v);
            same(y + ": its question", Wideband.ask(y, false), v.ask);
            int[] air = hex(y < 2006 ? "80" : "EC82");
            check(y + ": " + v.number(air), Math.abs(v.number(air) - 13.27) < 0.25);
            same(y + ": its unit", "13 :1", v.text(air, true).substring(0, 2) + " " + v.unit);
            same(y + ": not ready", "Not ready", v.text(hex(y < 2006 ? "0B" : "18BD"), false));
            same(y + ": no answer", "--", v.text(null, false));
            same(y + ": no color of its own", 0, v.level(20, 3000));
            v = b.wideband(own, true);
            same(y + ": the other input", "10 221144", v.ask);
            same(y + ": still one", n + 1, b.values().size());
            check(y + ": gone again", b.wideband(null, false) == null && b.value(Book.WIDEBAND) == null && b.values().size() == n && b.search("wideband").isEmpty());
        }
    }

    /** The title of a trouble code names the part GM's name is about, whichever computer sends it. */
    private static void codes() {
        String[][] parts = {{"Engine Coolant Temperature (ECT) Sensor", "Coolant temperature sensor"}, {"Transmission Fluid Temperature (TFT) Sensor", "Transmission temperature sensor"},
                {"Intake Air Temperature (IAT) Sensor", "Intake air temperature sensor"}, {"Mass Air Flow (MAF) Sensor", "Air flow sensor (MAF)"}, {"Engine Oil Pressure (EOP) Sensor", "Oil pressure sensor"},
                {"Throttle Position (TP) Sensor 1 ", "Throttle position sensor 1"}, {"Fuel Tank Pressure (FTP) Sensor", "Fuel tank pressure sensor"}, {"Manifold Absolute Pressure (MAP) Sensor", "Intake pressure sensor (MAP)"}};
        int n = 0;
        for (String code : CodeBook.codes()) {
            CodeBook.Entry e = CodeBook.of(code);
            if (e.general) continue;
            check(code + " has GM's name: " + e.name, !e.name.contains("Description"));
            check(code + " says airbag", !(e.part + e.means).toLowerCase().contains("air bag"));
            for (String[] p : parts) if (e.name.startsWith(p[0])) {
                same(code + " is about", p[1], e.part);
                n++;
            }
        }
        check("codes looked at: " + n, n > 25);
        same("P0115", "Coolant temperature sensor", CodeBook.title("P0115"));
    }

    /** The file can't be read, or breaks off: nothing is made up, and it is there as soon as it can be read. */
    private static void broken() {
        CodeBook.Shelf real = CodeBook.shelf;
        for (int from : new int[]{0, 5000, 100000}) {
            Book.of(2007);
            CodeBook.shelve(name -> {
                if (from == 0) throw new IOException("gone");
                InputStream in = real.open(name);
                return new InputStream() {
                    private int left = from;

                    @Override
                    public int read() throws IOException {
                        if (left-- <= 0) throw new IOException("broke off");
                        return in.read();
                    }
                };
            });
            check("breaks off at " + from, Book.of(2005).values().isEmpty() && Book.of(2005).tests().isEmpty() && Book.of(2005).computers().isEmpty());
            CodeBook.shelve(real);
            check("can be read again", Book.of(2005).values().size() > 700);
        }
        CodeBook.shelve(null);
        check("no shelf yet", Book.of(2006).values().isEmpty());
        CodeBook.shelve(real);
        check("and then there is one", Book.of(2006).values().size() > 700);
    }
}
