package ctsv.dash;

import android.graphics.Canvas;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The trouble codes of one computer: what happens now large, and what is from before and what is non-critical closed under it. */
final class Tech2Codes extends Deck.Screen {
    private static final int BEFORE = -1, QUIET = -2;
    private final String computer;
    private final ClearOne clear;
    private Folds list;
    private boolean before, quiet;
    /** why they can't be read now, or "" */
    private String not = "";
    private String shown = "";
    private float at;
    private final List<CodeSort.Line> lines = new ArrayList<CodeSort.Line>();

    Tech2Codes(String computer) {
        this.computer = computer;
        title = Tech2Computer.word(computer) + " codes";
        tight = true;
        clear = new ClearOne(this, computer);
    }

    @Override
    void build() {
        clear.build();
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

    private void open(int id) {
        if (id == BEFORE) before = !before;
        else if (id == QUIET) quiet = !quiet;
        else {
            deck.push(new TroublePart(lines.get(id)));
            return;
        }
        deck.look();
        if (id == BEFORE ? before : quiet) list.reach(id);
    }

    @Override
    boolean works() {
        return Codes.reading && !Car.demoNow();
    }

    @Override
    long look() {
        not = Tech2.readCodes(false);
        Map<String, List<Tech2.Trouble>> found = CodeSort.read();
        List<Tech2.Trouble> l = found.get(computer);
        Book b = Tech2.book();
        Book.Computer gm = b == null ? null : b.computer(computer);
        // while it reads again the ones of before stay there
        String is = System.identityHashCode(found) + " " + World.now() + before + quiet + (l == null ? Tech2.state(computer).kind + not : (TroublePage.past() ? -1 : -2) + Tech2.readAt() + Tech2.half(computer)) + (gm == null);
        if (!is.equals(shown)) {
            shown = is;
            list.set(rows(l, TroubleWords.radioOut(found), gm == null || gm.gm.equalsIgnoreCase(gm.name) ? "" : "GM calls it the " + gm.gm + "."));
        }
        return clear.look(l);
    }

    private List<Folds.Row> rows(List<Tech2.Trouble> codes, boolean radio, String gm) {
        List<Folds.Row> l = new ArrayList<Folds.Row>();
        lines.clear();
        if (codes == null) {
            Tech2.State s = Tech2.state(computer);
            boolean out = s.kind == Tech2.SILENT && s.line.equals(Tech2.OUT);
            l.add(Folds.said(Folds.NO, s.line, s.kind != Tech2.SILENT ? not.equals(Sender.NOT_READY) ? "They are read as soon as the car can be asked." : not : out ? "This radio is in its place." : "This computer does not answer. Some only do with the engine running."));
            if (!gm.isEmpty()) l.add(Folds.plain(Folds.NO, gm, "", Folds.NOTHING, "", ""));
            return l;
        }
        Map<String, List<Tech2.Trouble>> own = new java.util.LinkedHashMap<String, List<Tech2.Trouble>>();
        own.put(computer, codes);
        CodeSort.Groups g = CodeSort.groups(own, false, CodeSort.read().keySet());
        boolean past = TroublePage.past();
        if (!g.now.isEmpty()) TroublePage.nowRows(l, g.now, past, false, lines, true);
        else if (Tech2.half(computer)) l.add(Folds.said(Folds.NO, "Not all read", Tech2.HALF));
        else if (codes.isEmpty()) l.add(Folds.said(Folds.GOOD, past ? "No codes then" : "No codes", "Nothing is stored in this computer."));
        if (!g.now.isEmpty()) l.add(Folds.gap(16f));
        String of = "in " + TroubleWords.low(Tech2.called(computer)).replaceAll("\\.$", "");
        TroublePage.group(l, g.before, Folds.BEFORE, TroubleWords.BEFORE, before, BEFORE, lines, radio);
        TroublePage.group(l, g.quiet, Folds.QUIET, TroubleWords.QUIET, quiet, QUIET, lines, radio);
        l.add(Folds.foot((codes.isEmpty() ? Character.toUpperCase(of.charAt(0)) + of.substring(1) : Tech2.count(codes.size()) + " " + of) + (Tech2.readAt().isEmpty() ? "" : ", read " + Tech2.readAt()), gm));
        return l;
    }

    @Override
    String now() {
        return clear.now();
    }

    @Override
    void left(String why) {
        clear.left();
    }

    @Override
    void gone() {
        at = list.getScrollY() / Ui.s;
    }

    @Override
    void draw(Canvas c) {
        clear.draw(c);
    }

    /** One code with everything the launcher knows about it. computer "" = it was only looked up; when one has it after all, that one. */
    static final class One extends Deck.Screen {
        private final String code;
        private String computer;
        private boolean here, there;
        private Widgets.Pill all;

        One(String code, String computer) {
            this.code = code;
            this.computer = computer;
            title = code;
        }

        @Override
        void build() {
            all = pill("All its codes", 828f, 21f, 156f, 46f, 18f, new Runnable() {
                @Override
                public void run() {
                    Deck.Screen under = deck.under();
                    if (under instanceof Tech2Codes && ((Tech2Codes) under).computer.equals(computer)) deck.back();
                    else deck.swap(new Tech2Codes(computer));
                }
            });
        }

        @Override
        long look() {
            here = there = false;
            Tech2.readCodes(false);
            if (computer.isEmpty()) computer = Tech2.holds(code);
            shown(all, !computer.isEmpty());
            List<Tech2.Trouble> l = computer.isEmpty() ? null : Tech2.codes(computer);
            if (l != null) for (Tech2.Trouble t : l) if (t.code.equals(code)) {
                here = true;
                there = t.now;
            }
            sub = computer.isEmpty() ? "" : Tech2.called(computer);
            return 300L;
        }

        @Override
        String now() {
            return here + " " + there + computer + nowhere();
        }

        private String nowhere() {
            if (!Tech2.known()) return Codes.reading ? "The codes are being read" : "Codes not read yet";
            String s = Tech2.absent(code, Tech2.scan());
            return s.equals("Not stored") ? "Not stored in the car" : s.equals("No answer") ? "Its computer did not answer, so nobody knows whether it is stored" : "Not found in any computer that answered";
        }

        @Override
        void draw(Canvas c) {
            String m = computer.isEmpty() ? CodeBook.ENGINE : computer;
            CodeBook.Entry e = CodeBook.of(code, m);
            String[] big = Ink.lines(CodeBook.title(code, m), 48f, 250, 118, 944f, 2);
            float y = 160f;
            for (String s : big) {
                Ink.left(c, s, 38f, y, 48f, 250, 118, Ui.WHITE);
                y += 54f;
            }
            if (here) Ink.state(c, 49f, y - 7f, there, 7f);
            Ink.left(c, here ? there ? "Now" : TroubleWords.BEFORE : nowhere(), here ? 66f : 40f, y, 21f, 300, 106, there ? Ui.WHITE : Ink.VALUE);
            y += 44f;
            for (String s : Ink.lines(CodeBook.means(e), 24f, 300, 106, 944f, 5)) {
                Ink.left(c, s, 40f, y, 24f, 300, 106, Ui.TEXT);
                y += 33f;
            }
            if (e == null) return;
            y = Math.max(y + 16f, 420f);
            Ink.caps(c, e.general ? "ITS NAME" : "GM CALLS IT", 40f, y);
            for (String s : Ink.lines(e.name, 20f, 300, 100, 944f, 2)) Ink.left(c, s, 40f, y += 30f, 20f, 300, 100, Ink.QUIET);
        }
    }
}
