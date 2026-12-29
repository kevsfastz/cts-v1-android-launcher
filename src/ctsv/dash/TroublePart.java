package ctsv.dash;

import android.graphics.Canvas;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** One line of the trouble codes opened: what it is, each of its codes with what it says and GM's own name for it, and where it comes from. */
final class TroublePart extends Deck.Screen {
    private final CodeSort.Line line;
    /** all of it is in one computer: then its codes can be cleared from here */
    private final ClearOne clear;
    private Folds list;
    private String shown = "";
    private float at;

    TroublePart(CodeSort.Line line) {
        this.line = line;
        boolean one = line.computers.size() == 1;
        title = one ? Codes.name(line.computers.get(0)) : line.group == CodeSort.QUIET ? TroubleWords.QUIET : TroubleWords.where(line.computers);
        tight = true;
        clear = one ? new ClearOne(this, line.computers.get(0)) : null;
    }

    @Override
    void build() {
        if (clear != null) clear.build();
        list = new Folds(a);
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

    @Override
    long look() {
        Tech2.readCodes(false);
        Map<String, List<Tech2.Trouble>> found = CodeSort.read();
        String is = state(found), radio = String.valueOf(TroubleWords.radioOut(found)), gm = gm();
        if (!(is + radio + gm).equals(shown)) {
            shown = is + radio + gm;
            list.set(rows(is, TroubleWords.radioOut(found), gm));
        }
        return clear == null ? 300L : clear.look(found.get(line.computers.get(0)));
    }

    private static final String GONE = "Not there any more", NOW = ", happening now", UNSAID = "Its computer has not answered";

    /** What the car says about it now: it may have been cleared, or it has come back. */
    private String state(Map<String, List<Tech2.Trouble>> found) {
        boolean now = false, there = false, unsaid = false;
        // what it is may be another thing by now: an old one that nobody has to care about, and now it is there
        int group = CodeSort.QUIET;
        for (String[] c : line.all) {
            List<Tech2.Trouble> l = found.get(c[0]);
            if (l == null) unsaid = true;
            else for (Tech2.Trouble t : l) if (t.code.equals(c[1])) {
                there = true;
                now |= t.now;
                group = Math.min(group, CodeSort.group(c[0], c[1], t.now, found.keySet()));
            }
        }
        if (!there) for (String c : line.computers) if (CodeSort.half(c)) return Tech2.HALF;
        return !there ? unsaid ? UNSAID : GONE : group == CodeSort.QUIET ? TroubleWords.QUIET + (now ? NOW : "") : group == CodeSort.NOW ? TroubleWords.now(TroublePage.past()) : TroubleWords.BEFORE;
    }

    /** "Memory Seat Module (MSM)", once the book was read. */
    private String gm() {
        Book b = clear == null ? null : Tech2.book();
        Book.Computer c = b == null ? null : b.computer(line.computers.get(0));
        return c == null || c.gm.equalsIgnoreCase(c.name) ? "" : c.gm;
    }

    private List<Folds.Row> rows(String is, boolean radio, String gm) {
        List<Folds.Row> l = new ArrayList<Folds.Row>();
        boolean now = is.equals(TroubleWords.now(TroublePage.past()));
        int sign = now ? Folds.NOW : is.equals(GONE) ? Folds.GOOD : is.startsWith(TroubleWords.QUIET) ? Folds.QUIET : Folds.BEFORE;
        l.add(Folds.text(sign, is, 26f, 400, Ui.WHITE, 48f));
        List<String[]> codes = TroubleWords.each(line);
        boolean many = !CodeSort.named(line.reason) || line.whole;
        List<String> says = TroubleWords.shared(codes);
        l.add(Folds.text(Folds.NO, line.whole ? is.endsWith(NOW) ? Tech2.count(line.all.size()) : Tech2.old(line.all.size()) : TroubleWords.title(line), 36f, 300, Ui.WHITE, 46f));
        // the reason why nobody has to care only counts as long as that is so
        boolean out = line.reason == CodeSort.OUT || line.reason == CodeSort.RADIO, holds = !now && !is.equals(TroubleWords.BEFORE) && (out || !is.endsWith(NOW));
        String about = many ? holds ? TroubleWords.why(line.reason, radio) : "" : codes.size() == 1 ? "" : says.get(0);
        if (!about.isEmpty()) l.add(Folds.text(Folds.NO, about, 24f, 300, Ink.SOFT, 34f));
        l.add(Folds.gap(18f));
        for (int i = 0; i < codes.size(); i++) {
            String[] c = codes.get(i);
            CodeBook.Entry e = CodeBook.of(c[1], c[0]);
            List<String> more = new ArrayList<String>();
            String first = codes.size() == 1 ? says.get(0) : says.get(i + 1);
            if (many) {
                first = CodeSort.title(c[0], c[1]);
                more.add(CodeBook.means(e));
            }
            if (e == null) first = TroubleWords.UNKNOWN;
            else if (first.isEmpty()) first = e.name;
            if (e != null && !first.equals(e.name)) more.add((e.general ? "Its name: " : "GM calls it: ") + e.name);
            if (line.computers.size() > 1) more.add("In: " + in(c[1]));
            if (i > 0) l.add(Folds.gap(8f));
            Folds.Row r = Folds.code(c[1], first, more);
            l.add(now ? r.bar(Car.HOT_AMBER) : r);
        }
        String todo = TroubleWords.todo(line);
        if (!todo.isEmpty() && !is.equals(GONE)) {
            l.add(Folds.gap(14f));
            l.add(Folds.text(Folds.NO, "What to do", 26f, 400, Ui.WHITE, 40f));
            l.add(Folds.text(Folds.NO, todo, 24f, 300, Ink.SOFT, 34f));
        }
        if (clear != null) {
            String where = Tech2.called(line.computers.get(0));
            if (!where.isEmpty()) {
                l.add(Folds.gap(20f));
                l.add(Folds.text(Folds.NO, "In " + TroubleWords.low(where) + (gm.isEmpty() ? "" : " GM calls it the " + gm + "."), 21f, 300, Ink.LINE, 30f));
            }
        }
        l.add(Folds.gap(8f));
        return l;
    }

    /** Every computer that has this one. */
    private String in(String code) {
        StringBuilder s = new StringBuilder();
        for (String[] c : line.all) if (c[1].equals(code)) s.append(s.length() == 0 ? "" : ", ").append(Codes.name(c[0]));
        return s.toString();
    }

    @Override
    String now() {
        return clear == null ? "" : clear.now();
    }

    @Override
    void draw(Canvas c) {
        if (clear != null) clear.draw(c);
    }

    @Override
    void left(String why) {
        if (clear != null) clear.left();
    }

    @Override
    void gone() {
        at = list.getScrollY() / Ui.s;
    }
}
