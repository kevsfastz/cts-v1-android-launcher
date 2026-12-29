package ctsv.dash;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The radio loses its power, at the worst moment there is, and starts again in 2018. */
final class PowerTests {
    private PowerTests() {
    }

    private static void check(String what, boolean ok) {
        Tests.check(what, ok);
    }

    private static void same(String what, Object want, Object got) {
        Tests.same(what, String.valueOf(want), String.valueOf(got));
    }

    static void all() throws Exception {
        try {
            settingsFile();
            twoFilesInARow();
            restored();
            secondCopyAndTrips();
            recording();
            noDate();
        } finally {
            Today.pretend = 0;
        }
    }

    // ---------- a settings file ----------

    private static String xml(String name) {
        return "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <string name=\"name1\">" + name.replace("&", "&amp;") + "</string>\n    <int name=\"bg\" value=\"4\" />\n</map>\n";
    }

    private static void put(File f, byte[] b) throws Exception {
        if (b == null) f.delete();
        else Files.write(f.toPath(), b);
    }

    private static byte[] bytes(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    /** What Android 8.1 does with the two files at a start: one with ".bak" is always taken for the good one. */
    private static String android(File f) throws Exception {
        File bak = new File(f.getPath() + ".bak");
        if (bak.exists()) {
            f.delete();
            bak.renameTo(f);
        }
        String s = f.exists() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : "";
        // half a file is none for it
        return s.trim().endsWith("</map>") && s.indexOf('\0') < 0 ? s.replaceAll("(?s).*name1\">(.*?)</string>.*", "$1").replace("&amp;", "&") : "nothing";
    }

    /** What stands on the storage after the power went at one point of Android's way to write the file, and what the launcher has then. */
    private static String after(byte[] file, byte[] bak) throws Exception {
        File dir = Files.createTempDirectory("ctsv-power").toFile(), f = new File(dir, "ctsv.xml"), old = new File(dir, "ctsv.xml.bak");
        put(f, file);
        put(old, bak);
        boolean said = AfterCut.newer(f);
        String s = android(f) + (said ? ", said" : "");
        check("only one file is left", !old.exists());
        f.delete();
        dir.delete();
        return s;
    }

    private static void settingsFile() throws Exception {
        byte[] was = bytes(xml("before")), is = bytes(xml("Zo\u00eb & \ud83d\ude97"));
        same("the power goes before anything is written", "before", after(was, null));
        same("the old one is put aside", "before", after(null, was));
        same("the new one is empty", "before", after(new byte[0], was));
        // the letters of more than one byte are in there too
        for (int n = 1; n < is.length - 7; n++) if (!after(Arrays.copyOf(is, n), was).equals("before")) check("cut off after " + n + " bytes", false);
        byte[] zeros = is.clone();
        Arrays.fill(zeros, 60, 90, (byte) 0);
        same("zeros in the middle", "before", after(zeros, was));
        same("nothing but zeros", "before", after(new byte[is.length], was));
        same("zeros behind it", "before", after(Arrays.copyOf(is, is.length + 40), was));
        byte[] first = new byte[is.length + 3];
        System.arraycopy(is, 0, first, 3, is.length);
        same("and in front of it", "before", after(first, was));
        // it begins and ends as it should, and in the middle Android can't read it
        String good = xml("new"), num = "<int name=\"bg\" value=\"4\" />";
        for (String bad : new String[]{"<int name=\"bg\" value=\"4\" ", "<int name=\"bg\" value=\"4x\" />", "<int name=\"bg\" value=\"\" />", "<int name=\"bg\" />", "<int value=\"4\" />", "<int name=\"bg\" valu", "xint name=\"bg\" value=\"4\" />",
                "<ing name=\"bg\" value=\"4\" />", "<long name=\"bg\" value=\"4.5\" />", "<float name=\"bg\" value=\"1.2.3\" />", "<float name=\"bg\" />", "<boolean name=\"bg\" value=\"tru\" />", "<string name=\"x\">a & b</string>", "<string name=\"x\">a<b</string>",
                "<string name=\"x\">a", "</map><map>", "<map>", "<string name=\"x\"><int name=\"y\" value=\"4\" /></string>", num + "</map>" + num})
            same("damaged in the middle: " + bad, "before", after(bytes(good.replace(num, bad)), was));
        check("a letter that is none", after(new String(bytes(good), StandardCharsets.ISO_8859_1).replace("new", "n\u00e9w").getBytes(StandardCharsets.ISO_8859_1), was).equals("before"));
        // and everything Android writes is right
        for (String fine : new String[]{"<int name=\"bg\" value=\"-4\" />", "<long name=\"bg\" value=\"1798412345678\" />", "<float name=\"bg\" value=\"1.0E-4\" />", "<float name=\"bg\" value=\"NaN\" />", "<boolean name=\"bg\" value=\"true\" />", "<string name=\"x\"></string>",
                "<string name=\"x\">a &amp; b &lt;c&gt; &quot;d&quot; 'e'&#10;f\n&#9;g</string>", "<set name=\"x\">\n        <string>a</string>\n        <string>b</string>\n    </set>\n    " + num, "<null name=\"x\" />", ""})
            same("as Android writes it: " + fine, "new, said", after(bytes(good.replace(num, fine)), was));
        same("it is whole, and the old one is not deleted yet: that takes the storage up to five seconds", "Zo\u00eb & \ud83d\ude97, said", after(is, was));
        same("all is done", "Zo\u00eb & \ud83d\ude97", after(is, null));
        same("the old one is damaged and the new one is not", "Zo\u00eb & \ud83d\ude97, said", after(is, new byte[0]));
        same("both are damaged: the second copy is there for that", "nothing", after(new byte[7], new byte[0]));
        same("a new radio", "nothing", after(null, null));
        byte[] none = bytes("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map />\n");
        same("everything was taken out", "nothing, said", after(none, was));
    }

    /** The key goes off: the trips go into the settings first and then into the small file. Wherever the power goes in between, no mile is lost or counted twice. */
    private static void twoFilesInARow() {
        for (int cut = 0; cut <= 2; cut++) {
            FakePrefs settings = new FakePrefs(), small = new FakePrefs();
            settings.m.put("tripA", 100f);
            Counters.load(settings, small);
            Trip.load();
            Trip.add(25f, 1f);
            Counters.settle();
            FakePrefs s = new FakePrefs(settings.m), c = new FakePrefs(small.m);
            Trip.add(1f, 0f);
            Counters.toSettings(false);
            Counters.load(cut > 0 ? settings : s, cut > 1 ? small : c);
            Trip.load();
            same("cut " + cut, cut == 0 ? "125.0" : "126.0", "" + Trip.tripA);
        }
    }

    // ---------- settings that were just restored ----------

    private static void restored() {
        same("the first start with them", "b12", AfterCut.again("", "12"));
        same("it crashed, and Android starts it again: the old ones come back", null, AfterCut.again("b12", "12"));
        same("the radio was off in between: that says nothing against them", "b12 b13", AfterCut.again("b12", "13"));
        same("and then it crashes", null, AfterCut.again("b12 b13", "13"));
        same("again and again off", "b12 b13 b14", AfterCut.again("b12 b13", "14"));
        same("somebody pulls the plug because nothing comes", null, AfterCut.again("b12 b13 b14", "15"));
        same("a radio that does not count its starts", null, AfterCut.again(AfterCut.again("", "-1"), "-1"));
        same("begun with the version before", null, AfterCut.again("1", "1"));
    }

    // ---------- the settings are damaged, and the second copy is older than the trips ----------

    private static void secondCopyAndTrips() throws Exception {
        FakePrefs settings = new FakePrefs(), small = new FakePrefs();
        settings.m.put("tripA", 100f);
        settings.m.put("name1", "Kim");
        Counters.load(settings, small);
        Trip.load();
        String second = AllSettings.copy(settings.getAll(), "3.0.2", true);
        // he drives, the screen goes off, he drives on, and the radio dies
        Trip.add(30f, 1f);
        Counters.toSettings(false);
        Trip.add(7f, 1f);
        Counters.settle();
        FakePrefs back = new FakePrefs();
        Map<String, Object> all = AllSettings.back(second, back.getAll(), true);
        AllSettings.into(back.edit(), Counters.asLast(all, small.getAll())).commit();
        Counters.load(back, small);
        Trip.load();
        same("nobody has written there but the second copy", "137.0 Kim", Trip.tripA + " " + back.getString("name1", ""));
        // the small file is gone as well: what the copy has is better than nothing
        back = new FakePrefs();
        AllSettings.into(back.edit(), Counters.asLast(AllSettings.back(second, back.getAll(), true), new HashMap<String, Object>())).commit();
        Counters.load(back, new FakePrefs());
        Trip.load();
        same("without both", "100.0", "" + Trip.tripA);
        // it knows what the settings had, and has no count of its own
        HashMap<String, Object> half = new HashMap<String, Object>(small.getAll());
        half.remove("tripA");
        back = new FakePrefs();
        AllSettings.into(back.edit(), Counters.asLast(AllSettings.back(second, back.getAll(), true), half)).commit();
        same("half of the small file takes nothing from the copy", "100.0", "" + back.getFloat("tripA", 0f));
    }

    // ---------- a recording of the Tech 2 pages ----------

    private static void recording() throws Exception {
        List<Book.Value> v = Arrays.asList(Book.of(2006).value("10.rpm"));
        Reads r = new Reads();
        Tape t = new Tape(v);
        long now = 1000;
        t.take(r, now);
        check("nothing to keep before it records", !t.keep());
        t.start(now);
        int kept = 0;
        String last = "";
        for (int s = 1; s <= 150; s++) if (t.take(r, now += 1000) && t.keep()) {
            kept++;
            last = Tape.text(t.rows());
        }
        same("once a minute, and not more", 2, kept);
        same("the head and two minutes", 121, last.split("\r\n").length);
        check("it goes on", t.on());
        String all = t.stop();
        // the threads that write it have an order of their own
        Tape.Order o = new Tape.Order();
        int one = o.part();
        check("the newest part is written", !o.late("a", one));
        int two = o.part();
        check("one that comes after a newer one is not", o.late("a", one) && !o.late("a", two));
        o.end("a");
        o.end("b");
        check("nor one that comes after its end, also when another recording has ended since", o.late("a", two) && !o.late("c", o.part()));
        check("the whole one begins like the part", all.startsWith(last) && all.split("\r\n").length == 151 && !t.on() && !t.keep() && t.soFar().isEmpty());
    }

    // ---------- the radio has lost the date ----------

    private static void noDate() throws Exception {
        long right = BaseTests.noon("2027-03-14"), hour = 3600000L;
        File dir = Files.createTempDirectory("ctsv-power").toFile();
        for (long wrong : new long[]{BaseTests.noon("2018-01-01"), 1000L, BaseTests.noon("2026-11-30")}) {
            Today.pretend = wrong;
            check("not known", !Today.known());
            same("no file gets a wrong day", "no date", Today.stamp("yyyyMMdd-HHmmss"));
            same("nor what is kept of the car", "", Kept.day());
            check("muted until a time in 2027, and the radio stands in 2018: not for nine years", !Today.ahead(right + hour / 2, hour));
            same("why nothing comes from the internet", "The radio's clock is wrong. Set it and try again.", Same.noNet());
            same("a crash from then has no time", "", ReportLines.when(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", java.util.Locale.US).format(new java.util.Date(wrong)) + "  launcher: crashed"));
        }
        Today.pretend = right;
        same("known again", "2027 2027-03-14", Today.stamp("yyyy") + " " + Kept.day());
        same("the internet", "Check the radio's internet and try again.", Same.noNet());
        check("muted for half an hour", Today.ahead(right + hour / 2, hour) && Today.ahead(right + hour, hour));
        check("that is over, or was never picked", !Today.ahead(right, hour) && !Today.ahead(right - 1, hour) && !Today.ahead(0, hour) && !Today.ahead(right + 2 * hour, hour));
        String line = "2027-03-14 09:05:00.000  launcher: started, version 3.0.2";
        check("the first line behind the zeros of a power cut", !Scrub.may("\0\0\0" + line) && Scrub.may(ReportLines.whole("\0\0\0" + line)) && ReportLines.whole(line).equals(line));
        check("a crash of today has one", ReportLines.when("2027-03-14 09:05:00.000  launcher: crashed").startsWith("Mar 14"));

        // the clock begins at the same second at every start: the same name comes again, and nothing may be written over
        same("the first of that name", "bus-no date.txt", Today.free(dir, "bus-no date", ".txt"));
        put(new File(dir, "bus-no date.txt"), bytes("1"));
        same("the second", "bus-no date 2.txt", Today.free(dir, "bus-no date", ".txt"));
        put(new File(dir, "bus-no date 2.txt"), bytes("2"));
        same("the third", "bus-no date 3.txt", Today.free(dir, "bus-no date", ".txt"));
        for (File f : dir.listFiles()) f.delete();
        dir.delete();

        // the oldest recordings make room for a new one
        long none = BaseTests.noon("2018-01-01");
        same("nothing to do", "[]", room(4, right, none));
        same("what was made without a date is not the oldest", "[" + (right - 48 * hour) + "]", room(5, right, none + 5000, right - 24 * hour, none, right - 48 * hour));
        same("only without a date", "[" + none + "]", room(3, none + 10000, none, none + 5000));
        // nine from days nobody knew: they do not stay for ever, and the new ones do
        long[] all = new long[10];
        for (int i = 0; i < 9; i++) all[i] = none + i * 5000;
        all[9] = right;
        same("the first of them goes, not the one of yesterday", "[" + none + "]", room(10, all));
        for (int i = 0; i < 4; i++) all[i] = right + (i + 1) * hour;
        same("half of them may stay", "[" + right + "]", room(10, all));
        same("one more than half", "[" + (none + 4 * 5000) + ", " + right + "]", room(10, java.util.stream.LongStream.concat(Arrays.stream(all), java.util.stream.LongStream.of(none + 90000)).toArray()));
    }

    /** What goes, by its time. */
    private static String room(int most, long... at) throws Exception {
        File dir = Files.createTempDirectory("ctsv-power").toFile();
        for (int i = 0; i < at.length; i++) {
            File f = new File(dir, "bus-" + i + ".txt");
            put(f, bytes("x"));
            f.setLastModified(at[i]);
        }
        List<Long> go = new java.util.ArrayList<Long>();
        for (File f : Today.tooMany(dir.listFiles(), most)) go.add(f.lastModified());
        for (File f : dir.listFiles()) f.delete();
        dir.delete();
        return go.toString();
    }
}
