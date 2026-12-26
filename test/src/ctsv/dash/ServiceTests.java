package ctsv.dash;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/** The service log: what is due, what was done, codes, and the oil life. */
final class ServiceTests {
    private static void check(String what, boolean ok) {
        Tests.check(what, ok);
    }

    private static void same(String what, Object want, Object got) {
        Tests.same(what, want, got);
    }

    static void all() throws Exception {
        gm();
        due();
        without();
        own();
        history();
        codes();
        oil();
        damaged();
        table();
        days();
        many();
        knownLater();
        storageFull();
        fullAndLater();
        onlyTheNote();
        undated();
        Today.pretend = 0;
        Units.metric = false;
        ThisCar.load(new FakePrefs());
        Miles.load(new FakePrefs());
        ServiceLog.load(new FakePrefs());
    }

    private static FakePrefs p;

    private static void fresh(int year, double miles, String day) {
        p = new FakePrefs();
        if (year > 0) p.m.put("carYear", year);
        ThisCar.load(p);
        ServiceLog.load(p);
        Miles.load(p);
        at(miles, day);
    }

    private static void at(double miles, String day) {
        Today.pretend = BaseTests.noon(day);
        if (Double.isNaN(miles)) return;
        long v = Math.round(miles * 1.609344 * 64);
        p.m.put(Miles.KEY, v);
        Miles.load(p);
    }

    private static ServiceLog.Item i(String id) {
        return ServiceLog.item(id);
    }

    private static String says(String id) {
        return ServiceLog.status(i(id)) + " " + ServiceLog.left(i(id));
    }

    /** GM's intervals as they are printed in the manuals of the four years, read on 12/25/2026. */
    private static void gm() {
        String[] ids = {"trans", "rear", "clutch", "brake", "coolant", "plugs", "air", "tires", "battery"};
        int[][] want = {{0, 0, 0, 0, 150000, 100000, 25000, 8000, 0}, {50000, 50000, 25000, 25000, 150000, 100000, 25000, 8000, 0},
                {50000, 50000, 25000, 25000, 150000, 100000, 50000, 8000, 0}, {50000, 50000, 25000, 25000, 150000, 100000, 50000, 8000, 0}};
        for (int y = 2004; y <= 2007; y++) {
            fresh(y, 50000, "2027-01-10");
            List<ServiceLog.Item> l = ServiceLog.items();
            same("all nine", 9, l.size());
            for (int n = 0; n < 9; n++) {
                ServiceLog.Item i = l.get(n);
                same(y + " " + i.name, ids[n] + " " + want[y - 2004][n] + " " + (n == 4 ? 60 : 0), i.id + " " + i.miles + " " + i.months);
                check(y + " " + i.name + ": no number, no word; a number, and where it is from", i.gm == null ? i.miles == 0 : i.gm.source.matches("OM " + y + " page (\\d-)?\\d+") && i.gm.words.startsWith("GM: "));
                check("only when driven hard is said", i.gm == null || i.gm.hard == (n < 4) && i.gm.words.contains("hard") == (n < 4));
            }
        }
        // nobody knows the year yet: only what is the same in all four
        fresh(0, 50000, "2027-01-10");
        same("no year", "0 0 0 0 150000 100000 0 8000 0", String.join(" ", ServiceLog.items().stream().map(x -> String.valueOf(x.miles)).toArray(String[]::new)));
    }

    private static void due() {
        fresh(2006, 60000, "2027-01-10");
        same("never entered is not known, and not due", "-1 ", says("trans"));
        ServiceLog.Entry e = ServiceLog.today(i("trans"), "  Dexron III\n", "88861800", "$48");
        same("filled in by itself", "2027-01-10 60000.0 Dexron III 88861800 $48", e.day() + " " + Math.round(e.miles() * 10) / 10.0 + " " + e.note() + " " + e.part() + " " + e.cost());
        same("white", "0 50,000 mi left", says("trans"));
        at(109000, "2028-01-10");
        same("still white", "0 1,000 mi left", says("trans"));
        at(109001, "2028-01-10");
        same("yellow under a thousand miles", "1 999 mi left", says("trans"));
        at(110000, "2028-01-10");
        same("red", "2 Due now", says("trans"));
        at(111200, "2028-01-10");
        same("over", "2 1,200 mi overdue", says("trans"));
        ServiceLog.today(i("trans"), "", "", "");
        same("done again", "0 50,000 mi left", says("trans"));

        // miles or months, whichever comes first
        fresh(2006, 60000, "2027-01-10");
        ServiceLog.today(i("coolant"), "", "", "");
        same("both alike", 0, ServiceLog.status(i("coolant")));
        at(61000, "2030-01-10");
        same("the months come first", "0 24 months left", says("coolant"));
        at(200000, "2028-01-10");
        same("the miles come first", "0 10,000 mi left", says("coolant"));
        at(61000, "2031-12-11");
        same("a month before", "0 30 days left", says("coolant"));
        at(61000, "2031-12-12");
        same("less than a month", "1 29 days left", says("coolant"));
        at(209500, "2031-12-12");
        same("both yellow", 1, ServiceLog.status(i("coolant")));
        at(61000, "2032-01-10");
        same("to the day", "2 Due today", says("coolant"));
        at(61000, "2032-04-10");
        same("three months over", "2 3 months overdue", says("coolant"));

        // his own interval, and back
        fresh(2006, 60000, "2027-01-10");
        ServiceLog.today(i("tires"), "rotated", "", "");
        at(63500, "2027-03-10");
        same("tires", "0 4,500 mi left", says("tires"));
        ServiceLog.every(i("tires"), 3000, 0);
        same("his own", "3000 true 2 500 mi overdue", i("tires").miles + " " + i("tires").changed + " " + says("tires"));
        ServiceLog.load(new FakePrefs(p.m));
        same("also after a start", 3000, i("tires").miles);
        ServiceLog.back(i("tires"));
        same("back to normal", "8000 false", i("tires").miles + " " + i("tires").changed);
        ServiceLog.every(i("tires"), 0, 0);
        same("never", "-1 ", says("tires"));
        ServiceLog.every(i("tires"), 4000, 0);
        same("a short one is not yellow all the time", 1, ServiceLog.status(i("tires")));
        Units.metric = true;
        ServiceLog.every(i("tires"), 10000, 0);
        same("kilometers", "0 10,461 km left", says("tires"));
        same("in words", "Every 16,090 km", ServiceLog.every(10000, 0));
        for (int k = 1; k < 800; k++) if (ServiceLog.interval((int) Math.round(k * 1000 / 1.609344)) != k * 1000) check("a round number of kilometers stays one: " + k, false);
        Units.metric = false;
        same("in words", "Every 30,000 miles or 24 months / Every 1 month / No reminder", ServiceLog.every(30000, 24) + " / " + ServiceLog.every(0, 1) + " / " + ServiceLog.every(0, 0));

        // the order of the list
        fresh(2006, 60000, "2027-01-10");
        ServiceLog.done(i("air"), "", 10500, "", "", "");
        ServiceLog.done(i("brake"), "", 20000, "", "", "");
        ServiceLog.done(i("plugs"), "", 59000, "", "", "");
        same("red, yellow, the rest", "brake air trans rear clutch coolant plugs tires battery", String.join(" ", ServiceLog.sorted().stream().map(x -> x.id).toArray(String[]::new)));
    }

    /** No miles, no date, another cluster. */
    private static void without() {
        fresh(2006, Double.NaN, "2018-07-31");
        ServiceLog.Entry e = ServiceLog.today(i("trans"), "", "", "");
        check("neither date nor miles: neither is made up", e.day().isEmpty() && Double.isNaN(e.miles()));
        same("it was done, but nobody knows when", "-1 ", says("trans"));
        ServiceLog.today(i("coolant"), "", "", "");
        at(70000, "2027-01-10");
        same("coolant neither", "-1 ", says("coolant"));
        check("he fills it in", ServiceLog.change(ServiceLog.last("trans"), "2026-12-30", 69000.0, "", "", ""));
        same("now it is known", "0 49,000 mi left", says("trans"));
        ServiceLog.change(ServiceLog.last("coolant"), "2026-12-30", Double.NaN, "", "", "");
        same("by the date alone", "0 60 months left", says("coolant"));
        // the radio has lost the time: the miles still count
        at(119500, "2018-07-31");
        same("no clock", "2 500 mi overdue", says("trans"));
        same("no clock, coolant", "-1 ", says("coolant"));
        at(200, "2027-01-10");
        same("another cluster: it does not count backwards", "-1 ", says("trans"));
        fresh(0, 1000, "2027-01-10");
        same("no year, no interval", "-1 ", says("trans"));
    }

    /** Counted without a calendar: against the one of Java. */
    private static void days() {
        java.time.LocalDate d = java.time.LocalDate.of(1990, 1, 1);
        boolean ok = true;
        for (; d.getYear() <= 2090; d = d.plusDays(1)) ok &= Today.number(d.toString()) == d.toEpochDay() && Today.later(d.toString(), 1 + d.getDayOfMonth()).equals(d.plusMonths(1 + d.getDayOfMonth()).toString());
        check("every day for a hundred years", ok);
        for (String s : new String[]{null, "", "2027-02-29", "2027-13-01", "2027-00-10", "2027-04-31", "1989-12-31", "2091-01-01", "2027-1-10", "2027/01/10", "2027-01-1a", " 2027-01-1", "2027-01-100", "-027-01-10"}) check("no day: " + s, Today.number(s) == -1 && Today.later(s, 1).isEmpty());
        same("back", "2026-12-31", Today.later("2027-01-31", -1));
        same("leap year", "2028-02-29", Today.later("2027-11-30", 3));
        same("in words", "Feb 28, 2027", Today.words("2027-02-28"));
    }

    /** A thousand entries, in an order nobody would write them down in. Everything a page asks for is there in no time. */
    private static void many() {
        fresh(2006, 160000, "2027-01-10");
        StringBuilder b = new StringBuilder();
        String[] ids = {"trans", "rear", "clutch", "brake", "coolant", "plugs", "air", "tires", "battery"};
        for (int k = 0; k < 1000; k++) {
            int day = (k * 7919) % 3000;
            String t = k % 3 == 0 ? "\"t\":\"code\",\"module\":\"10\",\"code\":\"P0300\"" : "\"t\":\"done\",\"item\":\"" + ids[k % 9] + "\",\"name\":\"x\"";
            b.append("{").append(t).append(",\"id\":\"e").append(k).append("\",\"miles\":").append(100000 + day).append(k % 11 == 0 ? "" : ",\"day\":\"" + java.time.LocalDate.of(2018, 1, 1).plusDays(day) + "\"").append("}\n");
        }
        p.m.put("service", b.toString());
        ServiceLog.load(p);
        long at = Tests.worked();
        List<ServiceLog.Entry> l = ServiceLog.entries();
        long first = Tests.worked() - at;
        same("all there", 1000, l.size());
        for (int k = 1; k < 1000; k++) if (!l.get(k).day().isEmpty() && !l.get(k - 1).day().isEmpty() && l.get(k).day().compareTo(l.get(k - 1).day()) > 0) check("in their order: " + k, false);
        // sixty pictures of the list and of the history, and the page opened ten times
        at = Tests.worked();
        int seen = 0;
        for (int k = 0; k < 600; k++) for (ServiceLog.Item i : ServiceLog.items()) {
            ServiceLog.Entry e = ServiceLog.last(i.id);
            seen += (e == null ? 0 : 1) + ServiceLog.status(i) + ServiceLog.left(i).length();
        }
        for (int k = 0; k < 10; k++) seen += ServiceLog.sorted().size() + ServiceLog.entries().size() + ServiceLog.entries("rear").size() + (ServiceLog.empty() ? 1 : 0);
        long rest = Tests.worked() - at;
        // the old one took 2.8 seconds for one picture with 300 of them
        check("at once: sorted in " + first / 1000000 + " ms, 600 pictures in " + rest / 1000000 + " ms", first < 1500000000L && rest < 3000000000L && seen != 0);
        ServiceLog.today(i("rear"), "new", "", "");
        same("a new one is there", "new", ServiceLog.last("rear").note());
        ServiceLog.change(ServiceLog.last("rear"), "2010-01-01", 5.0, "old", "", "");
        check("one that is changed goes to its place", !ServiceLog.last("rear").note().equals("old") && ServiceLog.entries().size() == 1001);
    }

    /** The radio stood in 2018, and the car had said nothing yet. */
    private static void knownLater() {
        fresh(2006, Double.NaN, "2018-07-31");
        ServiceLog.Item a = ServiceLog.add("Wiper blades", 0, 12), b = ServiceLog.add("Supercharger oil", 30000, 0);
        read("10", "10 P0300");
        ServiceLog.today(i("trans"), "", "", "");
        ServiceLog.done(i("brake"), "", Double.NaN, "he doesn't know when", "", "");
        ServiceLog.look();
        same("nothing yet", "-1  / -1  / -1 ", says(a.id) + " / " + says(b.id) + " / " + says("trans"));
        // three hours later, over midnight, there is internet
        android.os.SystemClock.now += 3 * 3600000L;
        Today.pretend = BaseTests.noon("2027-01-10") - 10 * 3600000L;
        int w = p.writes;
        ServiceLog.look();
        same("the day it was, not the day it was known", "2027-01-09 2027-01-09", ServiceLog.last("trans").day() + " " + ServiceLog.entries().get(1).day());
        for (int k = 0; k < 100; k++) ServiceLog.look();
        same("once", w + 1, p.writes);
        at(70000, "2027-01-10");
        ServiceLog.look();
        same("and the miles, when the car says them", "0 12 months left / 0 30,000 mi left / 0 50,000 mi left", says(a.id) + " / " + says(b.id) + " / " + says("trans"));
        check("the code too", ServiceLog.entries().stream().filter(x -> x.kind().equals("code")).allMatch(x -> x.day().equals("2027-01-09") && Math.round(x.miles()) == 70000));
        check("what he doesn't know stays so", ServiceLog.last("brake").day().isEmpty() && Double.isNaN(ServiceLog.last("brake").miles()));
        ServiceLog.load(p.afterStart());
        same("written down", "0 12 months left", says(a.id));
        at(100500, "2028-01-10");
        same("and due one day", "2 1 day overdue / 2 500 mi overdue", says(a.id) + " / " + says(b.id));
        // after the next start nobody knows how long ago it was
        fresh(2006, 1000, "2018-07-31");
        ServiceLog.today(i("trans"), "", "", "");
        ServiceLog.load(p.afterStart());
        at(1000, "2027-01-10");
        ServiceLog.look();
        same("not in another run", "", ServiceLog.last("trans").day());
        // he puts it right himself before that
        fresh(2006, 1000, "2018-07-31");
        ServiceLog.today(i("trans"), "", "", "");
        ServiceLog.change(ServiceLog.last("trans"), "", 900.0, "his", "", "");
        at(1000, "2027-01-10");
        ServiceLog.look();
        same("then it is his", " 900", ServiceLog.last("trans").day() + " " + Math.round(ServiceLog.last("trans").miles()));
    }

    /** Android says that it could not write: then nothing may look as if it were saved. */
    private static void storageFull() {
        fresh(2006, 60000, "2027-01-10");
        ServiceLog.today(i("trans"), "before", "", "");
        ServiceLog.Item own = ServiceLog.add("Wiper blades", 0, 12);
        ServiceLog.Entry e = ServiceLog.last("trans");
        String was = p.getString("service", "");
        p.full = true;
        check("not done", ServiceLog.today(i("brake"), "", "", "") == null && ServiceLog.wrong().contains("storage"));
        check("not changed", !ServiceLog.change(e, "2026-01-01", 5.0, "changed", "", ""));
        check("no new one", ServiceLog.add("x", 1, 1) == null);
        check("no other interval, no other name, not away", !ServiceLog.every(i("tires"), 1, 0) && !ServiceLog.name(own, "y") && !ServiceLog.remove(e));
        check("not away with one of his own or a ready-made one", !ServiceLog.remove(own) && !ServiceLog.remove(i("battery")) && i(own.id) != null && i("battery") != null);
        p.full = false;
        ServiceLog.every(i("tires"), 3000, 0);
        p.full = true;
        check("not back to normal", !ServiceLog.back(i("tires")) && i("tires").miles == 3000);
        p.full = false;
        check("and then it is", ServiceLog.back(i("tires")) && i("tires").miles == 8000 && ServiceLog.back(i("tires")));
        was = p.getString("service", "");
        p.full = true;
        ServiceLog.cleared("10");
        same("what is shown is what was saved", "before / null / 1 / 10 / 8000 / Wiper blades", ServiceLog.last("trans").note() + " / " + ServiceLog.last("brake") + " / " + ServiceLog.entries().size() + " / " + ServiceLog.items().size()
                + " / " + i("tires").miles + " / " + i(own.id).name);
        same("in the settings too", was, p.getString("service", ""));
        same("and after a start", was, p.afterStart().getString("service", ""));
        p.full = false;
        check("room again: the same page can save now", ServiceLog.change(e, "2026-01-01", 5.0, "changed", "", ""));
        same("once", "changed 1", ServiceLog.last("trans").note() + " " + ServiceLog.entries().size());
        same("there after a start", 1, p.afterStart().getString("service", "").split("changed", -1).length - 1);
    }

    /** What comes by itself, while the storage is full: it comes again, and then it is written down. */
    private static void fullAndLater() {
        fresh(2006, 60000, "2027-01-10");
        ServiceLog.oilLife(12);
        p.full = true;
        ServiceLog.oilLife(100);
        same("reset somewhere, and not saved", "", list());
        int w = p.writes;
        for (int k = 0; k < 50; k++) {
            wait(1);
            ServiceLog.oilLife(100);
        }
        same("not tried at every word of the car", w, p.writes);
        p.full = false;
        wait(20);
        ServiceLog.oilLife(100);
        ServiceLog.oilLife(100);
        same("then it is there, once, and with where it was", "oil+ 60000 / The car was at 12%", list() + " / " + ServiceLog.more(ServiceLog.entries().get(0)));
        // the radio was off in between
        ServiceLog.oilLife(20);
        p.full = true;
        ServiceLog.oilLife(100);
        FakePrefs next = p.afterStart();
        ServiceLog.load(p = next);
        ServiceLog.oilLife(100);
        same("also at the next start", "oil+ 60000, oil+ 60000", list());
        // on the radio, and the car says nothing
        ServiceLog.oilLife(20);
        p.full = true;
        ServiceLog.oilReset();
        wait(45);
        same("not saved", 2, ServiceLog.entries().size());
        p.full = false;
        wait(60);
        same("a minute later it is", "oil? 60000", list().split(", ")[0]);
        wait(120);
        same("once", 3, ServiceLog.entries().size());
        // the car says it was not taken
        p.full = true;
        ServiceLog.oilLife(19);
        w = p.writes;
        for (int k = 0; k < 50; k++) {
            wait(1);
            ServiceLog.oilLife(19);
        }
        same("not at every word", w, p.writes);
        p.full = false;
        wait(20);
        ServiceLog.oilLife(19);
        check("then", ServiceLog.entries().get(0).not());

        // the date and the miles come, and can't be written
        fresh(2006, Double.NaN, "2018-07-31");
        ServiceLog.today(i("trans"), "", "", "");
        ServiceLog.look();
        android.os.SystemClock.now += 3 * 3600000L;
        p.full = true;
        at(70000, "2027-01-10");
        w = p.writes;
        for (int k = 0; k < 50; k++) {
            wait(1);
            ServiceLog.look();
        }
        check("tried, and not every second: " + (p.writes - w), p.writes - w == 2);
        check("nothing looks known that is not saved", ServiceLog.last("trans").day().isEmpty());
        p.full = false;
        for (int k = 0; k < 20; k++) {
            wait(1);
            ServiceLog.look();
        }
        same("room again: there", "2027-01-10 70000", ServiceLog.last("trans").day() + " " + Math.round(ServiceLog.last("trans").miles()));
        w = p.writes;
        for (int k = 0; k < 100; k++) {
            wait(1);
            ServiceLog.look();
        }
        same("and it rests", w, p.writes);
    }

    /** He opens an entry to put a note in. Meanwhile the car says the miles, and the radio learns the date. */
    private static void onlyTheNote() {
        fresh(2006, Double.NaN, "2018-07-31");
        ServiceLog.today(i("trans"), "", "", "");
        ServiceLog.Entry open = ServiceLog.last("trans");
        at(70000, "2027-01-10");
        ServiceLog.look();
        check("only the note", ServiceLog.change(open, null, null, "Dexron III", "", ""));
        same("the date and the miles stay", "2027-01-10 70000 Dexron III", ServiceLog.last("trans").day() + " " + Math.round(ServiceLog.last("trans").miles()) + " " + ServiceLog.last("trans").note());
        // the other way round: the note first
        fresh(2006, Double.NaN, "2018-07-31");
        ServiceLog.today(i("trans"), "", "", "");
        ServiceLog.change(ServiceLog.last("trans"), null, null, "Dexron III", "", "");
        at(70000, "2027-01-10");
        ServiceLog.look();
        same("they still come", "2027-01-10 70000", ServiceLog.last("trans").day() + " " + Math.round(ServiceLog.last("trans").miles()));
        // one of the two
        open = ServiceLog.last("trans");
        ServiceLog.change(open, null, 65000.0, "Dexron III", "", "");
        same("only the miles are his", "2027-01-10 65000", ServiceLog.last("trans").day() + " " + Math.round(ServiceLog.last("trans").miles()));
        ServiceLog.change(open, "2026-05-05", null, "Dexron III", "", "");
        same("only the date", "2026-05-05 65000", ServiceLog.last("trans").day() + " " + Math.round(ServiceLog.last("trans").miles()));
        ServiceLog.change(open, "", Double.NaN, "Dexron III", "", "");
        check("taken out by him", ServiceLog.last("trans").day().isEmpty() && Double.isNaN(ServiceLog.last("trans").miles()));
    }

    private static String notes(String id) {
        return String.join(" ", ServiceLog.entries(id).stream().map(ServiceLog.Entry::note).toArray(String[]::new));
    }

    /** One without a date, and one with: then the miles say which of them is the last. */
    private static void undated() {
        for (int k = 0; k < 2; k++) {
            fresh(2006, 75000, "2027-01-10");
            if (k == 0) ServiceLog.done(i("trans"), "", 60000, "undated", "", "");
            ServiceLog.done(i("trans"), "2026-06-01", 70000, "dated", "", "");
            if (k == 1) ServiceLog.done(i("trans"), "", 60000, "undated", "", "");
            same("the later one counts, whichever was written first", "dated undated / 0 45,000 mi left", notes("trans") + " / " + says("trans"));
        }
        fresh(2006, 75000, "2027-01-10");
        ServiceLog.done(i("trans"), "", 60000, "60", "", "");
        ServiceLog.done(i("trans"), "2020-01-01", 50000, "50", "", "");
        ServiceLog.done(i("trans"), "2026-01-01", 72000, "72", "", "");
        ServiceLog.done(i("trans"), "", 65000, "65", "", "");
        ServiceLog.done(i("trans"), "2023-01-01", 62000, "62", "", "");
        same("mixed", "72 65 62 60 50", notes("trans"));
        // another cluster has other miles: between two dates the dates count
        ServiceLog.done(i("trans"), "2026-06-01", 100, "new cluster", "", "");
        ServiceLog.done(i("trans"), "2026-08-01", 400, "again", "", "");
        String s = notes("trans");
        check("the dates in their order: " + s, s.replaceAll(" ?(65|60)", "").equals("again new cluster 72 62 50"));
    }

    private static void own() {
        fresh(2005, 1000, "2027-01-10");
        ServiceLog.Item a = ServiceLog.add("Supercharger oil", 30000, 0), b = ServiceLog.add("  Wiper\nblades ", 0, 12), c = ServiceLog.add("Cut the grass", 0, 0);
        check("no name", ServiceLog.add("   ", 1, 1) == null);
        same("his own at the end", "Supercharger oil, Wiper blades, Cut the grass", String.join(", ", ServiceLog.items().subList(9, 12).stream().map(x -> x.name).toArray(String[]::new)));
        at(2000, "2027-03-10");
        same("his own counts from the day he made it", "0 29,000 mi left / 0 10 months left / -1 ", says(a.id) + " / " + says(b.id) + " / " + says(c.id));
        check("and nothing was done yet", ServiceLog.empty() && ServiceLog.last(a.id) == null);
        for (ServiceLog.Item i : new ServiceLog.Item[]{a, b, c}) ServiceLog.today(i, "", "", "");
        check("another name", ServiceLog.name(i(c.id), "Mow") && i(c.id).name.equals("Mow") && !ServiceLog.name(i(c.id), " ") && !ServiceLog.name(i("trans"), "x"));
        same("by miles, by months, never", "30,000 mi left / 12 months left / ", ServiceLog.left(i(a.id)) + " / " + ServiceLog.left(i(b.id)) + " / " + ServiceLog.left(i(c.id)));
        ServiceLog.every(i(a.id), 999999999, -5);
        same("no more than can be", "500000 0", i(a.id).miles + " " + i(a.id).months);
        ServiceLog.remove(i(a.id));
        check("away, and its history is not", i(a.id) == null && ServiceLog.entries().stream().anyMatch(x -> x.name().equals("Supercharger oil")));
        ServiceLog.remove(i("battery"));
        ServiceLog.load(new FakePrefs(p.m));
        check("a ready-made one stays away too", i("battery") == null && ServiceLog.items().size() == 10);
        ServiceLog.showAll();
        check("until he wants all of them", i("battery") != null);
        // a new interval of GM's in a later version reaches everybody who has not set his own
        check("nothing about it is written down", !p.getString("service", "").contains("\"trans\""));
    }

    private static void history() {
        fresh(2006, 5000, "2027-01-10");
        ServiceLog.done(i("plugs"), "2020-05-01", 1000, "old", "", "");
        ServiceLog.today(i("plugs"), "now", "", "");
        ServiceLog.done(i("plugs"), "2023-05-01", 3000, "middle", "", "");
        ServiceLog.done(i("plugs"), "", 2000, "no date", "", "");
        ServiceLog.done(i("plugs"), "2027-02-31", -4, "nothing right", "", "");
        same("the newest first", "now, middle, no date, old, nothing right", String.join(", ", ServiceLog.entries("plugs").stream().map(ServiceLog.Entry::note).toArray(String[]::new)));
        Today.pretend = BaseTests.noon("2018-07-31");
        ServiceLog.today(i("plugs"), "the clock is wrong", "", "");
        same("just done, and no date", "the clock is wrong", ServiceLog.last("plugs").note());
        ServiceLog.remove(ServiceLog.last("plugs"));
        Today.pretend = BaseTests.noon("2027-01-10");
        same("the last one counts", "now", ServiceLog.last("plugs").note());
        check("no such day, no such miles", ServiceLog.entries().stream().filter(x -> x.note().equals("nothing right")).allMatch(x -> x.day().isEmpty() && Double.isNaN(x.miles())));
        ServiceLog.remove(ServiceLog.last("plugs"));
        same("taken back", "middle", ServiceLog.last("plugs").note());
        StringBuilder b = new StringBuilder();
        for (int n = 0; n < 1000; n++) b.append("x\n");
        check("a note has its length", ServiceLog.today(i("air"), b.toString(), b.toString(), b.toString()).note().length() >= ServiceLog.NOTE - 1);
        int n = 0;
        while (ServiceLog.today(i("air"), b.toString(), b.toString(), b.toString()) != null && n < 5000) n++;
        check("it is full some day, and says so: " + n, n > 500 && n < 5000);
        check("and nothing of it is lost by that", p.getString("service", "").length() <= AllSettings.LONGEST_LIST && ServiceLog.last("plugs") != null && ServiceLog.entries().size() > 500);
        HashSet<String> ids = new HashSet<String>();
        for (ServiceLog.Entry e : ServiceLog.entries()) check("a number of its own", ids.add(e.id()));
    }

    private static String list() {
        StringBuilder b = new StringBuilder();
        for (ServiceLog.Entry e : ServiceLog.entries()) b.append(b.length() == 0 ? "" : ", ").append(e.kind().equals("code") ? e.module() + " " + e.code() : e.kind() + (e.kind().equals("oil") ? e.sure() ? "+" : "?" : "")).append(" ").append(Math.round(e.miles()));
        return b.toString();
    }

    private static void read(String heard, String... now) {
        ServiceLog.codes(Arrays.asList(now), new HashSet<String>(Arrays.asList(heard.split(" "))));
    }

    private static void codes() {
        fresh(2006, 1000, "2027-01-10");
        read("10 28 40", "10 P0300", "28 C0035");
        same("new ones", "28 C0035 1000, 10 P0300 1000", list());
        at(1100, "2027-01-11");
        for (int k = 0; k < 5; k++) read("10 28 40", "10 P0300", "28 C0035");
        same("once each", "28 C0035 1000, 10 P0300 1000", list());
        ServiceLog.load(new FakePrefs(p.m));
        ServiceLog.load(p);
        read("10 28 40", "10 P0300", "28 C0035", "40 B0001");
        same("not again after a start; a third one", "40 B0001 1100, 28 C0035 1000, 10 P0300 1000", list());
        // missed once, or a computer that did not answer: it is not gone
        read("28 40", "28 C0035", "40 B0001");
        read("10 28 40", "28 C0035", "40 B0001");
        read("10 28 40", "10 P0300", "28 C0035", "40 B0001");
        same("missed once is nothing", 3, ServiceLog.entries().size());
        read("10 28 40", "28 C0035", "40 B0001");
        read("10 28 40", "28 C0035", "40 B0001");
        at(1500, "2027-02-11");
        read("10 28 40", "10 P0300", "28 C0035", "40 B0001");
        same("gone, and back: that is news", "10 P0300 1500, 40 B0001 1100, 28 C0035 1000, 10 P0300 1000", list());
        ServiceLog.cleared("28");
        at(1600, "2027-02-12");
        read("28", "28 C0035");
        same("cleared, and back", "28 C0035 1600, clear 1500", String.join(", ", Arrays.copyOf(list().split(", "), 2)));
        read("10", "10 <b>", "zz P0300", "");
        same("no codes at all", 6, ServiceLog.entries().size());
        // "Clear codes" on the page asks one computer after the other
        wait(120);
        for (String m : new String[]{"28", "40", "99"}) {
            ServiceLog.cleared(m);
            wait(2);
        }
        ServiceLog.Entry c = ServiceLog.entries().get(0);
        same("one line for all", "Codes cleared / Brakes, Dash, Climate, 2 codes", ServiceLog.title(c) + " / " + ServiceLog.more(c));
        wait(120);
        ServiceLog.cleared("10");
        same("a minute later it is another one", 8, ServiceLog.entries().size());
        ServiceLog.option("Daytime running lights", "Domestic", "No DRL");
        c = ServiceLog.entries().get(0);
        same("an option", "Daytime running lights / Domestic to No DRL", ServiceLog.title(c) + " / " + ServiceLog.more(c));

        // and through the page that reads them
        fresh(2006, 1000, "2027-01-10");
        Codes.found.clear();
        Rig r = new Rig(false);
        r.run(26000, true);
        r.device.answers.put(Codes.READ_ALL, "6C F1 28 59 40 35 52");
        check("asked", Codes.readAll());
        r.run(5000, true);
        same("from the car into the log", "28 C0035 1000", list());
        check("read again", Codes.readAll());
        r.run(5000, true);
        same("not twice", "28 C0035 1000", list());
        r.device.answers.put("6C 28 F1 14", "6C F1 28 54");
        check("cleared", Codes.clear("28"));
        r.run(3000, true);
        Codes.readAll();
        r.run(5000, true);
        same("cleared on the page, and it is there again", "28 C0035 1000, clear 1000, 28 C0035 1000", list());
        r.device.answers.remove(Codes.READ_ALL);
    }

    private static void wait(int seconds) {
        for (int k = 0; k < seconds * 10; k++) {
            android.os.SystemClock.now += 100;
            android.os.Handler.run();
        }
    }

    private static void oil() {
        fresh(2006, 1000, "2027-01-10");
        ServiceLog.oilLife(12);
        ServiceLog.oilReset();
        wait(2);
        ServiceLog.oilLife(100);
        ServiceLog.oilLife(100);
        wait(100);
        same("reset, and the car says so", "oil+ 1000", list());
        same("not a thing that is due", 9, ServiceLog.items().size());
        for (int k = 100; k > 30; k--) ServiceLog.oilLife(k);
        same("it goes down by itself", 1, ServiceLog.entries().size());
        ServiceLog.oilReset();
        wait(39);
        same("not yet", 1, ServiceLog.entries().size());
        wait(5);
        same("the car says nothing: written down with a word about it", "oil? 1000", list().split(", ")[0]);
        // at the next key-on it says so
        ServiceLog.oilLife(100);
        same("its answer comes late: no second line", "oil+ 1000 2", list().split(", ")[0] + " " + ServiceLog.entries().size());
        for (int k = 99; k > 30; k--) ServiceLog.oilLife(k);
        ServiceLog.oilReset();
        wait(45);
        same("in words", "Oil life reset / The car was at 31%. The car did not confirm it", ServiceLog.title(ServiceLog.entries().get(0)) + " / " + ServiceLog.more(ServiceLog.entries().get(0)));
        same("and one that is sure", "The car was at 12%", ServiceLog.more(ServiceLog.entries().get(2)));
        // on the steering wheel, with the radio off, or in a workshop
        ServiceLog.oilLife(28);
        at(4000, "2027-06-10");
        ServiceLog.load(new FakePrefs(p.m));
        ServiceLog.load(p);
        ServiceLog.oilLife(100);
        same("somebody else did it", "oil+ 4000", list().split(", ")[0]);
        fresh(2006, 1000, "2027-01-10");
        ServiceLog.oilLife(100);
        ServiceLog.oilLife(99);
        ServiceLog.oilLife(100);
        ServiceLog.oilLife(Double.NaN);
        ServiceLog.oilLife(-3);
        ServiceLog.oilLife(120);
        same("the first word of a car is no reset", "", list());
    }

    private static void damaged() {
        fresh(2006, 1000, "2027-01-10");
        ServiceLog.today(i("trans"), "good", "", "");
        String good = p.getString("service", "");
        p.m.put("service", "{\"t\":\"done\",\"it\n" + good + "\n{\"t\":\"done\",\"item\":5,\"miles\":\"x\",\"day\":7}\n{\"t\":\"race\",\"id\":\"r1\",\"lap\":3}\n[]\n{\"t\":\"item\",\"id\":\"own1\"}\n{\"t\":\"item\",\"id\":\"trans\",\"set\":true,\"miles\":-3,\"months\":1e9}");
        ServiceLog.load(p);
        same("the good one", "good", ServiceLog.last("trans").note());
        same("an interval that is none is never", "0 0", i("trans").miles + " " + i("trans").months);
        ServiceLog.today(i("rear"), "one more", "", "");
        String s = p.getString("service", "");
        check("what nobody can read, or a newer version wrote, is still there", s.contains("{\"t\":\"done\",\"it\n") && s.contains("\"lap\":3"));
        for (Object bad : new Object[]{5, "", "\n\n", "{}", "null"}) {
            p.m.put("service", bad);
            ServiceLog.load(p);
            same("empty: " + bad, "9 0", ServiceLog.items().size() + " " + ServiceLog.entries().size());
        }
    }

    private static void table() {
        fresh(2006, 60000, "2027-01-10");
        ServiceLog.today(i("trans"), "=1+1, \"quoted\", and more", "-77", "$48");
        read("10", "10 P0300");
        ServiceLog.oilLife(4);
        ServiceLog.oilReset();
        ServiceLog.oilLife(100);
        ServiceLog.done(i("plugs"), "", Double.NaN, "", "", "");
        same("a table for people", "\ufeffDate,Miles,What,More about it,Part number,Cost\r\n2027-01-10,60000,Oil life reset,The car was at 4%,,\r\n2027-01-10,60000,P0300 stored,One or more cylinders do not burn right,,\r\n"
                + "2027-01-10,60000,Transmission fluid,\"'=1+1, \"\"quoted\"\", and more\",'-77,$48\r\n,,Spark plugs,,,\r\n", ServiceLog.table());
        same("what stands in the history", "Transmission fluid / =1+1, \"quoted\", and more, part -77, $48", ServiceLog.title(ServiceLog.last("trans")) + " / " + ServiceLog.more(ServiceLog.last("trans")));
        fresh(0, Double.NaN, "2018-01-01");
        same("an empty one", 1, ServiceLog.table().split("\r\n").length);
    }
}
