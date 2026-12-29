package ctsv.dash;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The page "Warnings": what is wrong with the car now, the worst one large. The storm alerts stand in a part of their own, and what is not
 * critical and what came and went again in groups that are closed every time the page opens.
 */
final class WarnPage {
    interface Tap {
        /** button: "Why?", "Read" or "OK" was touched, not the row beside it */
        void on(Warn.Entry e, boolean button);
    }

    private static final int GONE = -1, QUIET = -2;
    final Folds list;
    private final Tap tap;
    private List<Warn.Entry> on = new ArrayList<Warn.Entry>();
    private boolean open, quiet;

    WarnPage(android.content.Context c, Tap tap) {
        this.tap = tap;
        list = new Folds(c);
        list.tap = new Folds.Tap() {
            @Override
            public void on(int id) {
                tapped(id);
            }
        };
    }

    private void tapped(int id) {
        if (id == GONE || id == QUIET) {
            if (id == GONE) open = !open;
            else quiet = !quiet;
            fill();
            if (id == GONE ? open : quiet) list.reach(id);
        } else if (id / 2 < on.size()) tap.on(on.get(id / 2), id % 2 == 1);
    }

    /** It opens: from the top, and closed. */
    void home() {
        open = quiet = false;
        fill();
        list.top();
    }

    static int color(int kind) {
        return kind == Warn.STOP || kind == Warn.RED ? Car.HOT_RED : kind == Warn.AMBER ? Car.HOT_AMBER : 0xffd5d7da;
    }

    private static String button(Warn.Entry e) {
        return e.alert != null ? "Read" : Fluids.one(e.text) ? "OK" : "Why?";
    }

    /** Nobody hears the car: then nobody knows whether it has a warning either. */
    private static boolean deaf() {
        return !Car.demoNow() && !CarLink.talking();
    }

    private boolean wasDeaf;

    /** Once a second while it is in front. */
    void look() {
        if (deaf() != wasDeaf) fill();
    }

    /** Something has come or gone. */
    void fill() {
        wasDeaf = deaf();
        List<Folds.Row> l = new ArrayList<Folds.Row>();
        List<String> none = Collections.emptyList();
        List<Warn.Entry> car = WarnRows.on(Warn.active, WarnRows.CAR), storm = WarnRows.on(Warn.active, WarnRows.STORM), minor = WarnRows.on(Warn.active, WarnRows.MINOR);
        on = new ArrayList<Warn.Entry>(car);
        on.addAll(storm);
        on.addAll(minor);
        if (car.isEmpty() && wasDeaf) l.add(Folds.said(Folds.NO, "The car isn't heard now", CarLink.open() ? "The car sleeps. Turn the key on." : Same.NO_CAR));
        else if (car.isEmpty()) l.add(Folds.said(Folds.GOOD, "No warnings right now", "Check engine light on? Tap Troubleshooting."));
        else l.add(Folds.head(Folds.NOW, "On now", WarnRows.warnings(car.size())).bar(color(car.get(0).kind)));
        for (int i = 0; i < car.size(); i++) {
            Warn.Entry e = car.get(i);
            Folds.Row r = i == 0 ? Folds.big(e.text, WarnRows.since(e), "", none, e.alert == null, button(e), 1) : Folds.line(e.text, WarnRows.since(e), none, "", e.alert == null, button(e), 2 * i + 1);
            l.add(r.bar(color(e.kind)).id(2 * i));
        }
        if (!storm.isEmpty()) {
            l.add(Folds.gap(24f));
            l.add(Folds.label(Folds.NO, storm.size() == 1 ? "Storm alert" : "Storm alerts"));
            for (int i = 0; i < storm.size(); i++) {
                Warn.Entry e = storm.get(i);
                int id = 2 * (car.size() + i);
                l.add(Folds.line(e.text, WarnRows.since(e), none, "", false, button(e), id + 1).bar(color(e.kind)).id(id));
            }
        }
        // the groups stand as on Troubleshooting: from before, and then what is not critical
        if (!Warn.cleared.isEmpty() || !minor.isEmpty()) l.add(Folds.gap(24f));
        if (!Warn.cleared.isEmpty()) {
            long now = Today.now();
            l.add(Folds.group(Folds.BEFORE, WarnRows.title(Warn.cleared, now), WarnRows.warnings(Warn.cleared.size()), open, GONE));
            List<WarnRows.Gone> gone = open ? WarnRows.gone(Warn.cleared, now) : new ArrayList<WarnRows.Gone>();
            for (int i = 0; i < gone.size(); i++) l.add(Folds.line(gone.get(i).text, gone.get(i).when, none, WarnRows.times(gone.get(i).times), true, null, Folds.NOTHING).kid(i == gone.size() - 1));
        }
        if (!minor.isEmpty()) {
            l.add(Folds.group(Folds.QUIET, TroubleWords.QUIET, minor.size() == 1 ? "1 message" : minor.size() + " messages", quiet, QUIET));
            for (int i = 0; quiet && i < minor.size(); i++) {
                Warn.Entry e = minor.get(i);
                int id = 2 * (car.size() + storm.size() + i);
                // a fluid can be put away, the others only say more
                boolean ok = Fluids.one(e.text);
                l.add(Folds.line(WhyWords.title(e.text), WarnRows.since(e), none, "", false, ok ? "OK" : null, ok ? id + 1 : Folds.NOTHING).id(id).kid(i == minor.size() - 1));
            }
        }
        list.set(l);
    }
}
