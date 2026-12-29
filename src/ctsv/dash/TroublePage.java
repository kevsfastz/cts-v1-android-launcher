package ctsv.dash;

import android.content.SharedPreferences;
import android.os.SystemClock;
import android.widget.FrameLayout;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The page "Troubleshooting", always in the same order: the engine, what happens now elsewhere, what is from before, and what is non-critical.
 * The last two are closed every time the page opens. "Clear all" with what came of it. What the brake computer said
 * last is kept, so it can still be read when the car is off. Reading and clearing are up to Codes and Sender, as before.
 */
final class TroublePage {
    private final LauncherActivity a;
    final Deck deck;
    final LauncherActivity.Page page;
    /** what the brake computer said last; null = it never answered */
    private static List<Brakes.Code> brakes;
    private static long brakesAt;
    /** when the page last wanted them read, and whether the car could be asked then */
    private static long wantedAt;
    private static boolean asked;

    TroublePage(LauncherActivity a) {
        this.a = a;
        deck = new Deck(a, "Troubleshooting");
        page = deck.page;
        SharedPreferences sp = Prefs.of(a);
        brakes = Brakes.read(sp.getString(Brakes.LAST, null));
        brakesAt = sp.getLong(Brakes.LAST_AT, 0L);
        // a few thousand lines: read before somebody waits for them
        new Thread("code book") {
            @Override
            public void run() {
                CodeBook.read();
            }
        }.start();
    }

    /** Always from the top, with everything closed. From the page itself the way back stays as it was. */
    void open(LauncherActivity.Page from) {
        if (from != page) back = from;
        read();
        deck.open(back, new All());
    }

    private LauncherActivity.Page back;

    /** Asks the car. Also without the page: a warning about the brakes came on, and the codes tell most right then. */
    void read() {
        wantedAt = SystemClock.elapsedRealtime();
        asked = !Car.demoNow() && Codes.readAll();
        changed();
    }

    /** What stands there is from an earlier answer, and nobody can ask now: then nobody says "now" about it. */
    static boolean past() {
        return !Car.demoNow() && (!asked && Codes.readAt < wantedAt || CarLink.parked || !CarLink.talking());
    }

    /** Something about the codes has changed: an answer, the end of the time for answers, a clear. */
    void changed() {
        if (!Codes.reading && Codes.readAt != 0) keep();
        if (a.cur == page) deck.look();
    }

    /** Whoever asked for the codes: what the brake computer said is kept. */
    private void keep() {
        if (!Codes.found.containsKey(Brakes.MODULE)) return;
        List<Brakes.Code> l = new ArrayList<Brakes.Code>();
        for (String c : Codes.found.get(Brakes.MODULE)) l.add(new Brakes.Code(c, Codes.current(Brakes.MODULE, c)));
        l = Brakes.order(l);
        String s = Brakes.save(l);
        brakes = l;
        // then they were read, not now: this comes in again every time the page opens
        brakesAt = Today.now() - (SystemClock.elapsedRealtime() - Codes.readAt);
        SharedPreferences sp = Prefs.of(a);
        // the same answer comes in many times while the others still talk
        if (!s.equals(sp.getString(Brakes.LAST, null)) || Math.abs(brakesAt - sp.getLong(Brakes.LAST_AT, 0L)) > 60000L)
            sp.edit().putString(Brakes.LAST, s).putLong(Brakes.LAST_AT, brakesAt).apply();
    }

    private static String clock(long ms) {
        // read while the radio's clock was wrong
        if (!Today.known(ms)) return "some time ago";
        Date d = new Date(ms);
        SimpleDateFormat day = new SimpleDateFormat("MMM d", Locale.US);
        return new SimpleDateFormat(day.format(d).equals(day.format(new Date(Today.now()))) ? "h:mm a" : "MMM d, h:mm a", Locale.US).format(d);
    }

    /** All of the car on one page. */
    static final class All extends Deck.Screen {
        private static final int BEFORE = -1, QUIET = -2, ENGINE = -3, KEPT = -4;
        private static final float GAP = 16f;
        private Folds list;
        private Widgets.Pill again, all;
        /** there is something to clear: then there are two buttons */
        private boolean two;
        private boolean engine = true, before, quiet, kept;
        private String shown = "", volts = "";
        private float at;
        /** what a tap on a row opens, and where the one with the battery is */
        private final List<CodeSort.Line> lines = new ArrayList<CodeSort.Line>();
        private int plain;
        private CodeSort.Groups groups;
        private Map<String, List<Tech2.Trouble>> found;

        All() {
            title = "Troubleshooting";
            first = tight = true;
        }

        @Override
        void build() {
            two = true;
            again = pill("Read again", 640f, ClearOne.Y, 176f, ClearOne.H, ClearOne.SIZE, new Runnable() {
                @Override
                public void run() {
                    a.trouble.read();
                    // a tap that comes to nothing says why
                    if (!Car.demoNow() && !asked) not(Sender.why());
                }
            });
            all = pill("Clear all", 832f, ClearOne.Y, 152f, ClearOne.H, ClearOne.SIZE, new Runnable() {
                @Override
                public void run() {
                    ask();
                }
            });
            list = new Folds(a);
            list.tap = new Folds.Tap() {
                @Override
                public void on(int id) {
                    open(id);
                }
            };
            shown = "";
            v.addView(list, Ui.at(0f, Folds.TOP, 1024f, Folds.HIGH));
            final Folds now = list;
            now.post(new Runnable() {
                @Override
                public void run() {
                    now.to(at);
                }
            });
        }

        private void ask() {
            final Map<String, List<Tech2.Trouble>> of = CodeSort.read();
            if (ClearAll.computers(of).isEmpty()) return;
            String[] q = ClearAll.question(of);
            a.ask(q[0], q[1], "Clear all", new Runnable() {
                @Override
                public void run() {
                    // the page may be another one by now, and the codes others than he was asked about
                    if (!on || a.cur != deck.page) return;
                    String no = CodeSort.read() != of ? "The codes have changed. Look at them again." : ClearAll.start();
                    if (no == null) deck.push(new TroubleClear());
                    else not(no);
                }
            });
        }

        /** Why nothing came of it. It would be too long for the line beside the buttons. */
        private void not(String why) {
            a.info("Not now", why, "OK, got it", null);
        }

        private void open(int id) {
            if (id == BEFORE) before = !before;
            else if (id == QUIET) quiet = !quiet;
            else if (id == ENGINE) engine = !engine;
            else if (id == KEPT) kept = !kept;
            else {
                deck.push(new TroublePart(lines.get(id)));
                return;
            }
            deck.look();
            if (id == BEFORE ? before : id == QUIET ? quiet : id == ENGINE ? engine : kept) list.reach(id);
        }

        @Override
        long look() {
            Tech2.readCodes(false);
            found = CodeSort.read();
            boolean demo = Car.demoNow(), reads = Codes.reading && !demo;
            word(again, reads ? "Reading..." : "Read again", false);
            able(again, !reads);
            boolean some = !ClearAll.computers(found).isEmpty();
            if (some != two) {
                two = some;
                again.setLayoutParams(Ui.at(some ? 640f : 808f, ClearOne.Y, 176f, ClearOne.H));
            }
            shown(all, some);
            able(all, !reads);
            // put together again only when something of it is different; the battery changes more often than all the rest
            String is = System.identityHashCode(found) + " " + World.now() + engine + before + quiet + kept + past() + (found.isEmpty() ? "" + reads + Sender.sendNot() + (Codes.readAt > 0) + brakesAt : Tech2.readAt() + Codes.engine);
            String[] b = battery();
            if (!is.equals(shown)) {
                shown = is;
                list.set(rows(b));
            } else if (!(b[0] + b[1]).equals(volts)) list.change(plain, foot(b));
            volts = b[0] + b[1];
            return 500L;
        }

        private static String volts(float v) {
            return Float.isNaN(v) ? "--" : String.format(Locale.US, "%.1f V", v);
        }

        private static String[] battery() {
            boolean demo = Car.demoNow();
            float low = demo ? 10.4f : CarLink.startVolts();
            long at = demo ? 0L : CarLink.startVoltsAt();
            return new String[]{"Battery " + volts(Car.batteryV), Float.isNaN(low) ? "" : ", lowest " + volts(low) + " while starting" + (at == 0L ? "" : ", " + clock(at))};
        }

        /** Who has answered, and the battery: quiet, at the end. */
        private Folds.Row foot(String[] battery) {
            String who = found.isEmpty() ? "" : TroubleWords.answered(found), at = Tech2.readAt();
            if (!found.isEmpty() && past()) who = "Read " + clock(Today.now() - (SystemClock.elapsedRealtime() - Codes.readAt)) + ", not now";
            // a page that stands there for a while says how old it is
            else if (!at.isEmpty() && who.endsWith(" answered")) who += " at " + at;
            return Folds.foot(who, battery[0] + battery[1]);
        }

        /** Always the first thing on the page, whatever else there is: what happens now large, and what is from before in one line each. */
        private void engine(List<Folds.Row> l) {
            int now = 0, all = CodeSort.Groups.codes(groups.engine);
            for (CodeSort.Line x : groups.engine) if (x.group == CodeSort.NOW) now += x.all.size();
            String says = found.isEmpty() ? "Not read yet" : TroubleWords.engine(found, now, all - now);
            if (all == 0) {
                l.add(Folds.fixed(says.equals("No codes") || says.startsWith("Only") ? Folds.GOOD : Folds.NO, "Engine", says));
                return;
            }
            Folds.Row head = Folds.group(now > 0 ? Folds.NOW : Folds.BEFORE, "Engine", says, engine, ENGINE);
            l.add(now > 0 ? head.bar(Car.HOT_AMBER) : head);
            if (engine) for (CodeSort.Line x : groups.engine) {
                boolean is = x.group == CodeSort.NOW;
                Folds.Row r = is && x == groups.engine.get(0) ? Folds.big(TroubleWords.title(x), TroubleWords.about(x), TroubleWords.now(past()), x.codes, false, null, Folds.NOTHING)
                        : Folds.line(TroubleWords.title(x), TroubleWords.group(x.group, past()), x.codes, "", false, null, Folds.NOTHING);
                l.add((is ? r.bar(Car.HOT_AMBER) : r).id(lines.size()));
                lines.add(x);
            }
        }

        private List<Folds.Row> rows(String[] battery) {
            List<Folds.Row> l = new ArrayList<Folds.Row>();
            lines.clear();
            groups = CodeSort.groups(found, true);
            engine(l);
            if (found.isEmpty()) {
                String[] s = TroubleWords.nobody(Codes.reading, Sender.sendNot(), Codes.readAt > 0);
                l.add(Folds.gap(GAP));
                l.add(Folds.said(Folds.NO, s[0], s[1]));
                if (!Codes.reading && brakes != null && !brakes.isEmpty()) {
                    l.add(Folds.gap(GAP));
                    keptRows(l);
                }
                plain = l.size();
                l.add(foot(battery));
                return l;
            }
            boolean radio = TroubleWords.radioOut(found);
            if (!groups.now.isEmpty()) {
                l.add(Folds.gap(GAP));
                // one large one is enough, and that is the engine's
                nowRows(l, groups.now, past(), true, lines, groups.engine.isEmpty() || groups.engine.get(0).group != CodeSort.NOW);
            }
            if (groups.now.isEmpty() || !groups.before.isEmpty() || !groups.quiet.isEmpty()) l.add(Folds.gap(GAP));
            if (groups.now.isEmpty() && groups.before.isEmpty() && groups.quiet.isEmpty()) {
                String[] s = TroubleWords.others(found);
                l.add(Folds.fixed(s[0].equals(TroubleWords.ALL) && s[1].equals("No codes") ? Folds.GOOD : Folds.NO, s[0], s[1]));
            }
            group(l, groups.before, Folds.BEFORE, TroubleWords.BEFORE, before, BEFORE, lines, radio);
            group(l, groups.quiet, Folds.QUIET, TroubleWords.QUIET, quiet, QUIET, lines, radio);
            // the brakes are silent: what they said last still stands there, with its day
            if (!Car.demoNow() && !found.containsKey(Brakes.MODULE) && brakes != null && !brakes.isEmpty()) {
                l.add(Folds.gap(GAP));
                keptRows(l);
            }
            plain = l.size();
            l.add(foot(battery));
            return l;
        }

        /** The brakes' codes of an earlier drive. */
        private void keptRows(List<Folds.Row> l) {
            l.add(Folds.group(Folds.BEFORE, TroubleWords.kept(clock(brakesAt)), Tech2.count(brakes.size()), kept, KEPT));
            if (kept) for (int i = 0; i < brakes.size(); i++) {
                Brakes.Code c = brakes.get(i);
                l.add(Folds.line(CodeBook.title(c.code, Brakes.MODULE), c.now ? TroubleWords.now(true) : TroubleWords.BEFORE, java.util.Collections.singletonList(c.code), "", false, null, Folds.NOTHING)
                        .kid(i == brakes.size() - 1));
            }
        }

        @Override
        boolean works() {
            return Codes.reading && !Car.demoNow();
        }

        @Override
        void gone() {
            at = list.getScrollY() / Ui.s;
        }
    }

    // ---------- the rows that the page of one computer has too ----------

    /** What happens now: the first one large, the others one line each. where: with the computers it is in; large: one of them may be. */
    static void nowRows(List<Folds.Row> l, List<CodeSort.Line> now, boolean past, boolean where, List<CodeSort.Line> lines, boolean large) {
        l.add(Folds.head(Folds.NOW, TroubleWords.now(past), Tech2.count(CodeSort.Groups.codes(now))).bar(Car.HOT_AMBER));
        for (int i = 0; i < now.size(); i++) {
            CodeSort.Line x = now.get(i);
            Folds.Row r = i == 0 && large ? Folds.big(TroubleWords.title(x), TroubleWords.about(x), where ? TroubleWords.where(x.computers) : "", x.codes, false, null, Folds.NOTHING)
                    : Folds.line(TroubleWords.title(x), where ? TroubleWords.under(x, false) : TroubleWords.about(x), x.codes, "", false, null, Folds.NOTHING);
            l.add(r.bar(Car.HOT_AMBER).id(lines.size()));
            lines.add(x);
        }
    }

    /** One of the closed groups; open, with a line for each. */
    static void group(List<Folds.Row> l, List<CodeSort.Line> of, int sign, String title, boolean open, int id, List<CodeSort.Line> lines, boolean radio) {
        if (of.isEmpty()) return;
        l.add(Folds.group(sign, title, Tech2.count(CodeSort.Groups.codes(of)), open, id));
        if (open) for (int i = 0; i < of.size(); i++) {
            CodeSort.Line x = of.get(i);
            boolean quiet = !CodeSort.named(x.reason) || x.whole;
            l.add(Folds.line(TroubleWords.title(x), TroubleWords.under(x, radio), quiet ? new ArrayList<String>() : x.codes, Tech2.count(x.all.size()), false, null, Folds.NOTHING)
                    .id(lines.size()).kid(i == of.size() - 1));
            lines.add(x);
        }
    }
}
