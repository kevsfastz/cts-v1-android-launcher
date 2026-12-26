package ctsv.dash;

import android.graphics.Canvas;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** The first page of the Tech 2: every computer of the car with its codes in a word, and one search box over everything. */
final class Tech2Start extends Deck.Screen {
    private static final float X = 40f, Y = 141f, W = 227f, H = 70f, STEP_X = 239f, STEP_Y = 76f, ROW = 58f, JOBS_Y = 445f, JOBS_H = 67f;
    private static final int WORDS_MS = 200, JOBS = 100;

    private final Tech2.State[] state = new Tech2.State[Tech2.TILES.length];
    private SearchBox search;
    private Widgets.Pill again;
    private Found found;
    private List<Tech2.Hit> hits = new ArrayList<Tech2.Hit>();
    private String words = "", asked = "";
    private boolean inUse;
    private int number;

    Tech2Start() {
        title = "Tech 2";
        first = true;
        for (int i = 0; i < state.length; i++) state[i] = new Tech2.State();
        not = Tech2.readCodes(true);
    }

    /** "Read again": also when they were read a moment ago. */
    private static String read() {
        if (Car.demoNow() || Codes.reading || Codes.readAll()) return "";
        String no = Sender.sendNot();
        return no == null ? "" : no;
    }

    private String not = "";

    @Override
    void build() {
        search = new SearchBox(deck, 944f, "Search everything, for example \"fan\"", new SearchBox.Host() {
            @Override
            public void typed(String w, boolean use) {
                boolean other = !w.equals(words);
                if (other) typedAt = android.os.SystemClock.elapsedRealtime();
                words = w;
                inUse = use;
                a.h.removeCallbacks(look);
                a.h.postDelayed(look, other ? WORDS_MS : 0);
                changed();
            }
        });
        found = new Found();
        v.addView(found, Ui.at(0f, Y - 6f, 1024f, 376f));
        v.addView(search, Ui.at(X, 84f, 944f, 46f));
        again = pill("Read again", 828f, 21f, 156f, 46f, 18f, new Runnable() {
            @Override
            public void run() {
                not = read();
                deck.look();
            }
        });
        if (!words.isEmpty()) search.set(words);
        changed();
        final Found list = found;
        list.post(new Runnable() {
            @Override
            public void run() {
                list.to(at);
            }
        });
    }

    /** where the list of what was found stood when one of it was opened */
    private float at;
    /** when the last letter was typed; and what the car had said when it searched */
    private long typedAt;
    private String knew = "";

    private void changed() {
        if (found == null) return;
        boolean list = searching();
        shown(found, list);
        shown(again, !list);
        noteRight = list ? 984f : 812f;
        deck.look();
    }

    private boolean searching() {
        return inUse || !words.isEmpty();
    }

    /** Behind the last letter, and not on the screen's thread: it goes through a few thousand names. */
    private final Runnable look = new Runnable() {
        @Override
        public void run() {
            final String w = words;
            final Book b = Tech2.book();
            final boolean other = !w.equals(asked);
            final String state = Tech2.state(b);
            if ((!other && state.equals(knew)) || b == null) return;
            asked = w;
            knew = state;
            final int mine = ++number;
            final Tech2.Scan scan = Tech2.scan();
            new Thread("search") {
                @Override
                public void run() {
                    final List<Tech2.Hit> l = w.isEmpty() ? new ArrayList<Tech2.Hit>() : Tech2.search(b, w, scan);
                    a.h.post(new Runnable() {
                        @Override
                        public void run() {
                            if (mine != number) return;
                            // a finger that is on one of them does not open what stands there from now on
                            if (found != null) found.letGo();
                            hits = l;
                            if (found == null) return;
                            if (other) found.top();
                            found.settle();
                            found.invalidate();
                            deck.look();
                        }
                    });
                }
            }.start();
        }
    };

    @Override
    void gone() {
        a.h.removeCallbacks(look);
        at = found.getScrollY() / Ui.s;
    }

    @Override
    long look() {
        for (int i = 0; i < state.length; i++) {
            String[] t = Tech2.TILES[i];
            state[i] = Tech2.state(java.util.Arrays.copyOfRange(t, 1, t.length));
        }
        word(again, Codes.reading && !Car.demoNow() ? "Reading..." : "Read again", false);
        // the cable was plugged in while the page is there, or the car has woken up; or somebody has cleared some
        if (Sender.sendNot() == null) not = Tech2.readCodes(false);
        else if (not.isEmpty() && Codes.readAt == 0) not = Sender.sendNot();
        if (Codes.reading || Car.demoNow()) not = "";
        note = !searching() ? not.isEmpty() ? Tech2.all() : not : words.isEmpty() ? "" : !words.equals(asked) ? "" : hits.isEmpty() ? "Nothing found" : hits.size() + " found";
        // not between two letters: the last one starts it itself
        if (Tech2.book() != null && (!words.equals(asked) || (!words.isEmpty() && !Tech2.state(Tech2.book()).equals(knew))) && android.os.SystemClock.elapsedRealtime() - typedAt >= WORDS_MS) look.run();
        return 300L;
    }

    @Override
    String now() {
        StringBuilder b = new StringBuilder(searching() ? "s" : "");
        for (Tech2.State s : state) b.append(s.kind).append(s.line).append('|');
        return b.toString();
    }

    @Override
    boolean back() {
        if (!searching()) return false;
        search.clear();
        return true;
    }

    @Override
    void draw(Canvas c) {
        if (searching()) return;
        for (int i = 0; i < state.length; i++) {
            float x = X + i % 4 * STEP_X, y = Y + i / 4 * STEP_Y;
            boolean down = body.spot(x, y, W, H, i);
            Tech2.State s = state[i];
            boolean codes = s.kind >= Tech2.BEFORE, now = s.kind == Tech2.NOW, silent = s.kind == Tech2.SILENT;
            if (silent) c.saveLayerAlpha(x, y, x + W, y + H, 128);
            Ink.tile(c, x, y, W, H, down ? Ink.DOWN : Ink.PLAIN);
            if (now) Ink.box(c, x, y, 6f, H, Car.HOT_AMBER);
            Ink.left(c, Tech2.TILES[i][0], x + 20f, y + 31f, 24f, codes ? 400 : 300, 106, codes ? Ui.WHITE : Ink.NAME);
            if (codes) Ink.state(c, x + 27f, y + 50.5f, now, 6.5f);
            Ink.fit(c, s.line, codes ? x + 42f : x + 20f, y + 57f, 19f, 15f, 300, 100, now ? Ui.WHITE : codes ? Ink.VALUE : Ink.QUIET, codes ? W - 50f : W - 28f);
            if (silent) c.restore();
        }
        Tech2Computer.row(c, JOBS_Y, JOBS_H, "Step by step", 25f, Tech2.jobsLine(Tech2.jobs("")), body.spot(X, JOBS_Y, 944f, JOBS_H, JOBS));
    }

    @Override
    void tapped(int i) {
        if (i == JOBS) {
            deck.push(new Tech2Setup.Steps(""));
            return;
        }
        String[] t = Tech2.TILES[i];
        deck.push(t.length > 2 ? new Doors() : new Tech2Computer(t[1]));
    }

    /** Straight to the thing itself. */
    static Deck.Screen open(Tech2.Hit h) {
        Object o = h.what;
        if (o instanceof JobRun.Kind) return Tech2Setup.job((JobRun.Kind) o);
        if (o instanceof Book.Test) return new Tech2Test((Book.Test) o);
        if (o instanceof Book.Option) return new Tech2Option((Book.Option) o);
        if (o instanceof Book.Value) return new Tech2Live(((Book.Value) o).computer.id, (Book.Value) o);
        if (o instanceof Tech2.Code) return ((Tech2.Code) o).code.isEmpty() ? new Tech2Codes(((Tech2.Code) o).computer) : new Tech2Codes.One(((Tech2.Code) o).code, ((Tech2.Code) o).computer);
        return new Tech2Computer(((Book.Computer) o).id);
    }

    /** What was found, one row for each. */
    private final class Found extends Sheet.Roll {
        Found() {
            super(Tech2Start.this.a);
            barX = 1000f;
        }

        @Override
        float high() {
            return 6f + hits.size() * ROW + 16f;
        }

        @Override
        void draw(Canvas c, float top, float bottom) {
            for (int i = Math.max(0, (int) ((top - 6f) / ROW)); i < hits.size() && 6f + i * ROW < bottom; i++) {
                Tech2.Hit h = hits.get(i);
                float y = 6f + i * ROW;
                Ink.tile(c, 40f, y, 944f, 54f, spot(40f, y, 944f, 54f, i) ? Ink.DOWN : Ink.PLAIN);
                float label = Math.min(18f, 18f * 124f / Ink.capsWide(h.kind, 18f));
                Ink.caps(c, h.kind, 60f, y + 33f, label, Ink.LABEL);
                float where = Ink.wide(h.where, 20f, 300, 100);
                Ink.fit(c, h.name, 196f, y + 34.5f, 22f, 17f, 300, 106, Ui.WHITE, 936f - where - 24f - 196f);
                Ink.right(c, h.where, 936f, y + 34f, 20f, 300, 100, Ink.QUIET);
                Ink.chevron(c, 960f, y + 27f, 16f);
            }
        }

        @Override
        void tapped(int i) {
            if (i < hits.size()) deck.push(open(hits.get(i)));
        }
    }

    /** The five computers in the doors. */
    static final class Doors extends Deck.Screen {
        private static final String[] ID = {"A0", "A1", "A2", "A3", "A4"}, NAME = {"Driver door", "Passenger door", "Left rear door", "Right rear door", "Door switches"},
                LINE = {"Window, lock and mirror", "Window, lock and mirror", "Window and lock", "Window and lock", "The buttons in the driver door"};
        private final Tech2.State[] state = new Tech2.State[ID.length];

        Doors() {
            title = "Doors";
            sub = "Each door has a computer of its own.";
        }

        @Override
        long look() {
            for (int i = 0; i < ID.length; i++) state[i] = Tech2.state(ID[i]);
            return 300L;
        }

        @Override
        String now() {
            StringBuilder b = new StringBuilder();
            for (Tech2.State s : state) b.append(s.kind).append(s.line).append('|');
            return b.toString();
        }

        @Override
        void draw(Canvas c) {
            for (int i = 0; i < ID.length; i++) {
                float y = 104f + i * 82f;
                Tech2Computer.row(c, y, 76f, NAME[i], 28f, LINE[i], body.spot(40f, y, 944f, 76f, i));
                Tech2.State s = state[i];
                boolean codes = s.kind >= Tech2.BEFORE;
                Ink.right(c, s.line, 932f, y + 46f, 20f, 300, 100, codes ? Ui.WHITE : Ink.QUIET);
                if (codes) Ink.state(c, 932f - Ink.wide(s.line, 20f, 300, 100) - 18f, y + 39f, s.kind == Tech2.NOW, 7f);
            }
        }

        @Override
        void tapped(int i) {
            deck.push(new Tech2Computer(ID[i]));
        }
    }
}
