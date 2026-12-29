package ctsv.dash;

import android.graphics.Canvas;

import java.util.ArrayList;
import java.util.List;

/**
 * One test: what it does in one line, Start, how long it still runs, and what the car says about it. Everybody decides himself what he
 * does with his car; only the valves of the brakes need a car that stands. Leaving the page ends it.
 */
final class Tech2Test extends Deck.Screen {
    private static final int EVERY_MS = 500;
    private static final String RESET = "Reset and relearn";
    private final TestRun run;
    private final Reads reads = new Reads();
    private List<Book.Value> watch = new ArrayList<Book.Value>();
    private Widgets.Pill go;
    private String moves;
    private Book.Test of;

    Tech2Test(Book.Test test) {
        run = new TestRun(test);
        title = test.name;
    }

    @Override
    void build() {
        sub = Tech2Computer.word(run.test.computer.id) + (run.test.once ? ", " + RESET.toLowerCase(java.util.Locale.US) : " test");
        go = pill("Start", 40f, 376f, 420f, 72f, 24f, new Runnable() {
            @Override
            public void run() {
                run.tap(go.text.equals("Stop"));
                deck.look();
            }
        });
        go.weight(400);
        Book b = Tech2.book();
        if (b != null) watch = run.watch(b);
        of = b == null ? null : run.test;
    }

    @Override
    long look() {
        run.look();
        // the car has said its year since: its book has other readings
        if (of != run.test && Tech2.book() != null) watch = run.watch(Tech2.book());
        of = run.test;
        int s = run.state();
        moves = s == TestRun.READY || s == TestRun.REFUSED ? run.moves() : null;
        reads.want(watch, EVERY_MS);
        boolean on = s == TestRun.STARTS || s == TestRun.RUNS;
        long rest = on || s == TestRun.ENDS ? 0 : run.rest();
        word(go, on || s == TestRun.ENDS ? "Stop" : rest > 0 ? "Ready again in " + (rest + 999) / 1000 + " s" : run.stays() ? TestRun.SWITCH_OFF : run.asks() ? Care.AGAIN : s == TestRun.REFUSED ? "Try again" : "Start",
                !on && s != TestRun.ENDS && moves == null && rest == 0 && !run.notHere());
        able(go, moves == null && s != TestRun.ENDS && rest == 0 && !run.notHere());
        note = on ? "" : run.note;
        return run.asks() ? 40L : 100L;
    }

    @Override
    String now() {
        StringBuilder b = new StringBuilder().append(run.state()).append(moves).append(run.reason).append((int) (run.sure() * 100f));
        if (run.state() == TestRun.RUNS) b.append(run.left() / 100);
        if (moves != null) b.append(Tech2Job.speed());
        for (Book.Value v : watch) b.append(' ').append(reads.text(v));
        return b.append(reads.why()).toString();
    }

    @Override
    void left(String why) {
        run.left(why);
    }

    @Override
    boolean runs() {
        int s = run.state();
        return s == TestRun.STARTS || s == TestRun.RUNS || s == TestRun.ENDS;
    }

    @Override
    void gone() {
        reads.stop();
    }

    @Override
    void draw(Canvas c) {
        int s = run.state();
        if (run.asks()) Ink.bar(c, 40f, 454f, 420f, 4f, run.sure());
        if (moves != null) Tech2Job.moving(c, moves, "Stop the car first", "This test only runs while you're parked.", 440f);
        else if (s == TestRun.READY) ready(c);
        else if (s == TestRun.REFUSED) {
            Ink.caps(c, "NOW", 40f, 138f);
            Ink.fit(c, run.refused(), 38f, 204f, 60f, 40f, 250, 118, Ui.WHITE, 450f);
            float y = 242f;
            for (String l : Ink.lines(run.because(), 21f, 300, 106, 440f, 3)) {
                Ink.left(c, l, 40f, y, 21f, 300, 106, Ink.LINE);
                y += 29f;
            }
            care(c);
        } else {
            Ink.caps(c, "NOW", 40f, 138f);
            boolean reset = run.test.once && s == TestRun.RUNS;
            Ink.fit(c, reset ? "Resetting..." : s == TestRun.RUNS ? "Running" : s == TestRun.ENDS ? "Switching off" : "Asking the car", 38f, 204f, 60f, 40f, 250, 118, Ui.WHITE, 450f);
            String[] l = Ink.lines(run.test.does, 21f, 300, 106, 440f, 3);
            // two lines go a little higher, so that the bar stays where it is; three push it down
            for (int i = 0; i < l.length; i++) Ink.left(c, l[i], 40f, (l.length == 1 ? 242f : 236f) + i * 25f, 21f, 300, 106, Ink.LINE);
            float bar = l.length < 3 ? 272f : 304f;
            if (!run.test.once) Ink.bar(c, 40f, bar, 420f, 6f, s == TestRun.RUNS ? run.share() : s == TestRun.STARTS ? 1f : 0f);
            if (s == TestRun.RUNS && !reset) Ink.left(c, "Stops by itself in " + Ink.clock(run.left()), 40f, bar + 38f, 21f, 300, 106, Ink.LINE);
            if (!reset) Ink.mid(c, "It also stops when you leave this page.", 250f, 484f, 20f, 300, 100, Ink.QUIET);
        }
        reports(c);
    }

    private void ready(Canvas c) {
        Ink.caps(c, "WHAT IT DOES", 40f, 138f);
        float size = 44f;
        boolean careful = !run.care.isEmpty();
        // with a warning under it the first sentence is enough: what follows says the same
        String does = careful && run.test.does.indexOf(". ") > 0 ? run.test.does.substring(0, run.test.does.indexOf(". ") + 1) : run.test.does;
        String[] l = Ink.lines(sentence(does), size, 250, 118, 424f, 9);
        // a longer one gets smaller letters, down to a size that can still be read from the seat
        while (l.length * size * 1.23f > (careful ? 92f : 118f) && size > 24f) l = Ink.lines(sentence(does), size -= 2f, 250, 118, 424f, 9);
        float y = 152f + size;
        for (String x : l) {
            Ink.left(c, x, 38f, y, size, 250, 118, Ui.WHITE);
            y += size * 1.23f;
        }
        String ends = run.ends();
        if (careful) {
            care(c);
            under(c, (run.needs() + " " + ends).trim());
            if (run.untried()) Ink.fit(c, TestRun.UNTRIED, 540f, 484f, 20f, 18f, 300, 100, Ink.QUIET, 444f);
            return;
        }
        Ink.left(c, ends, 40f, Math.max(310f, y + 4f), 21f, 300, 106, Ink.LINE);
        if (!run.also.isEmpty()) Ink.fit(c, run.also, 40f, 344f, 21f, 18f, 400, 106, Ui.TEXT, 460f);
        if (run.untried()) Ink.fit(c, TestRun.UNTRIED, run.also.isEmpty() ? 40f : 540f, run.also.isEmpty() ? 344f : 484f, 20f, 18f, 300, 100, Ink.QUIET, run.also.isEmpty() ? 460f : 444f);
        under(c, run.needs());
    }

    /** Under the button, no wider than it: what does not fit in one line that can be read stands in two. */
    private static void under(Canvas c, String s) {
        float size = Ink.fits(s, 20f, 18f, 300, 100, 420f);
        String[] l = Ink.wide(s, size, 300, 100) <= 420f ? new String[]{s} : Ink.lines(s, 18f, 300, 100, 420f, 2);
        for (int i = 0; i < l.length; i++) Ink.mid(c, l[i], 250f, l.length == 1 ? 484f : 478f + i * 23f, l.length == 1 ? size : 18f, 300, 100, Ink.QUIET);
    }

    /** What can happen, right above the button. */
    private void care(Canvas c) {
        if (run.care.isEmpty()) return;
        String[] l = Ink.lines(run.care, 21f, 400, 106, 420f, 3);
        for (int i = 0; i < l.length; i++) Ink.left(c, l[i], 40f, 352f - (l.length - 1 - i) * 27f, 21f, 400, 106, Car.HOT_AMBER);
    }

    /** One sentence alone stands without its point when it is this large. */
    private static String sentence(String s) {
        return s.endsWith(".") && s.indexOf(". ") < 0 ? s.substring(0, s.length() - 1) : s;
    }

    private void reports(Canvas c) {
        if (watch.isEmpty()) return;
        Ink.caps(c, "THE CAR REPORTS", 540f, 138f);
        for (int i = 0; i < watch.size(); i++) {
            Book.Value v = watch.get(i);
            float y = 156f + i * 64f;
            String t = reads.text(v);
            float at = Ink.reading(c, t, Reads.unit(v, t), 984f, y + 42f, 30f, t.equals(Book.NONE) ? 0xff7f8892 : Ui.WHITE);
            Ink.two(c, v.name, 540f, y + 40f, 22f, 18f, 300, 106, Ink.SOFT, at - 16f - 540f);
            Ink.rule(c, 540f, y + 63f, 444f);
        }
        // not one of them comes: then it stands there why
        String[] why = Ink.lines(reads.why(), 20f, 300, 100, 444f, 2);
        for (int i = 0; i < why.length; i++) Ink.left(c, why[i], 540f, 156f + watch.size() * 64f + 28f + i * 25f, 20f, 300, 100, Ink.LINE);
    }

    /** The small mark on what only GM can do anything with. */
    static void forGm(Canvas c, float right, float base) {
        Ink.caps(c, "FOR GM", right - Ink.capsWide("FOR GM", 18f), base, 18f, 0xff7f8892);
    }

    /** All tests of one computer. Nothing starts here. */
    static final class All extends Deck.Screen {
        private static final float STEP = 86f, H = 78f;
        private final String computer;
        private java.util.List<Book.Test> tests = new ArrayList<Book.Test>();
        private Book book;
        private float at;
        private Rows list;

        All(String computer) {
            this.computer = computer;
            sub = "Tap one to see what it does. Nothing starts yet.";
        }

        private java.util.List<Book.Test> found() {
            Book b = Tech2.book();
            return b == null ? new ArrayList<Book.Test>() : Tech2.tests(b, computer);
        }

        @Override
        void build() {
            title = Tech2Computer.word(computer) + " tests";
            book = Tech2.book();
            tests = found();
            list = new Rows();
            v.addView(list, Ui.at(0f, 96f, 1024f, 416f));
            list.post(new Runnable() {
                @Override
                public void run() {
                    if (list != null) list.to(at);
                }
            });
        }

        @Override
        void gone() {
            at = list.getScrollY() / Ui.s;
        }

        @Override
        long look() {
            // the car has said its year since, or it is another one
            Book b = Tech2.book();
            if (b != null && b != book) {
                book = b;
                tests = found();
                list.letGo();
                list.settle();
                list.invalidate();
            }
            return 500L;
        }

        private final class Rows extends Sheet.Roll {
            Rows() {
                super(All.this.a);
                barX = 1000f;
            }

            @Override
            float high() {
                return 8f + tests.size() * STEP + 12f;
            }

            @Override
            void draw(Canvas c, float top, float bottom) {
                for (int i = Math.max(0, (int) ((top - 8f) / STEP)); i < tests.size() && 8f + i * STEP < bottom; i++) {
                    float y = 8f + i * STEP;
                    Book.Test t = tests.get(i);
                    Tech2Computer.row(c, y, H, t.name, 28f, t.fitted ? t.does : t.does + " Your car may not have it.", spot(40f, y, 944f, H, i));
                    if (t.forGm) forGm(c, 932f, y + 45f);
                }
            }

            @Override
            void tapped(int i) {
                if (i < tests.size()) deck.push(new Tech2Test(tests.get(i)));
            }
        }
    }
}
