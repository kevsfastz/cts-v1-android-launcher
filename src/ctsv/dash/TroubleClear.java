package ctsv.dash;

import android.graphics.Canvas;

import java.util.ArrayList;
import java.util.List;

/** "Clear all" while it goes on, and what came of it: who took it, what is gone, and what is there again. Leaving the page ends it. */
final class TroubleClear extends Deck.Screen {
    private Folds list;
    private Widgets.Pill ok, stop;
    private String shown = "";
    private float at;
    private final List<CodeSort.Line> lines = new ArrayList<CodeSort.Line>();

    TroubleClear() {
        title = "Troubleshooting";
        first = tight = true;
        noteRight = 832f;
    }

    @Override
    void build() {
        ok = pill("OK", 852f, ClearOne.Y, 132f, ClearOne.H, ClearOne.SIZE, new Runnable() {
            @Override
            public void run() {
                deck.back();
            }
        });
        ok.set("OK", true);
        ok.heavy(400);
        list = new Folds(a);
        list.tap = new Folds.Tap() {
            @Override
            public void on(int id) {
                deck.push(new TroublePart(lines.get(id)));
            }
        };
        shown = "";
        v.addView(list, Ui.at(0f, Folds.TOP, 1024f, Folds.HIGH));
        stop = pill("Stop", 92f, 300f, 220f, 92f, 28f, new Runnable() {
            @Override
            public void run() {
                ClearAll.stop("You stopped it.");
                deck.look();
            }
        });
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
        boolean on = ClearAll.on();
        shown(ok, !on);
        shown(stop, on);
        String is = ClearAll.state + " " + ClearAll.at + TroublePage.past();
        if (!is.equals(shown)) {
            shown = is;
            list.set(on ? going() : over());
        }
        return on ? 100L : 500L;
    }

    /** Where it is. The bar is drawn over it. */
    private static List<Folds.Row> going() {
        List<Folds.Row> l = new ArrayList<Folds.Row>();
        l.add(Folds.gap(14f));
        boolean clears = ClearAll.state == ClearAll.CLEARS;
        l.add(Folds.done(false, clears ? "Clearing " + (ClearAll.at + 1) + " of " + ClearAll.todo.size() : "Reading the codes again", clears ? Codes.name(ClearAll.todo.get(ClearAll.at)) : "Only what is not there any more is gone."));
        return l;
    }

    private List<Folds.Row> over() {
        List<Folds.Row> l = new ArrayList<Folds.Row>();
        lines.clear();
        l.add(Folds.gap(14f));
        l.add(Folds.done(ClearAll.took().size() == ClearAll.todo.size(), ClearAll.title(), ClearAll.says()));
        // the order of the page: the engine, whatever it has, then the others
        CodeSort.Groups g = CodeSort.groups(ClearAll.left(), true, ClearAll.after == null ? ClearAll.before.keySet() : ClearAll.after.keySet());
        List<CodeSort.Line> left = new ArrayList<CodeSort.Line>(g.engine);
        left.addAll(g.now);
        left.addAll(g.before);
        left.addAll(g.quiet);
        if (left.isEmpty()) return l;
        boolean radio = TroubleWords.radioOut(ClearAll.after);
        l.add(Folds.gap(12f));
        l.add(Folds.label(left.get(0).group != CodeSort.NOW ? left.get(0).group == CodeSort.QUIET ? Folds.QUIET : Folds.BEFORE : Folds.NOW, ClearAll.back()));
        for (CodeSort.Line x : left) {
            String why = TroubleWords.why(x.reason, radio);
            // non-critical, but there: its own name says more here than what it has in common with others
            Folds.Row r = Folds.line(x.codes.size() == 1 && x.reason == CodeSort.RADIO ? CodeSort.title(x.computers.get(0), x.codes.get(0)) : TroubleWords.title(x),
                    TroubleWords.where(x.computers) + ". " + TroubleWords.group(x.group, false) + (x.now && x.group == CodeSort.QUIET && why.isEmpty() ? ", happening now" : "") + (why.isEmpty() ? "." : ": " + TroubleWords.low(why)), x.codes, "", false, null, Folds.NOTHING);
            l.add((x.group == CodeSort.NOW ? r.bar(Car.HOT_AMBER) : r).id(lines.size()));
            lines.add(x);
        }
        l.add(Folds.gap(8f));
        return l;
    }

    @Override
    void draw(Canvas c) {
        if (!ClearAll.on()) return;
        int all = ClearAll.todo.size() + 1;
        float done = ClearAll.state == ClearAll.CLEARS ? ClearAll.at : all - 1;
        Ink.box(c, 92f, 250f, 840f, 4f, Ink.TRACK);
        Ink.box(c, 92f, 250f, 840f * done / all, 4f, Theme.cur.acc);
    }

    @Override
    String now() {
        return ClearAll.state + " " + ClearAll.at;
    }

    @Override
    boolean runs() {
        return ClearAll.on();
    }

    @Override
    void left(String why) {
        ClearAll.stop(why);
    }

    @Override
    void gone() {
        at = list.getScrollY() / Ui.s;
    }
}
