package ctsv.dash;

import android.graphics.Canvas;

/**
 * One of the car's options: its choices with the one the car has, then the question with old and new next to each other, and
 * afterwards the way back. What is written, and that the car has it, is up to OptionSet and OptionJob.
 */
final class Tech2Option extends Deck.Screen {
    private static final float STEP = 86f, H = 78f;
    private final Book.Option option;
    private OptionSet set;
    private Rows rows;
    private Widgets.Pill keep, change, back;
    /** the one the question is about; null = the choices are there */
    private OptionSet.Way wanted;
    private float at;

    Tech2Option(Book.Option option) {
        this.option = option;
        title = option.name;
    }

    @Override
    void build() {
        if (set == null) set = new OptionSet(option, Prefs.of(a));
        OptionSet.ask(option);
        rows = new Rows();
        v.addView(rows, Ui.at(0f, 96f, 1024f, 348f));
        final Rows now = rows;
        now.post(new Runnable() {
            @Override
            public void run() {
                now.to(at);
            }
        });
        keep = pill("Keep it", 40f, 400f, 300f, 64f, 22f, new Runnable() {
            @Override
            public void run() {
                ask(null);
            }
        });
        change = pill("Change it", 356f, 400f, 300f, 64f, 22f, new Runnable() {
            @Override
            public void run() {
                OptionSet.Way w = wanted;
                wanted = null;
                if (w != null) set.change(w);
                deck.look();
            }
        });
        change.set("Change it", true);
        change.weight(400);
        back = pill("Put it back", 804f, 446f, 180f, 40f, 18f, new Runnable() {
            @Override
            public void run() {
                ask(set.before());
            }
        });
    }

    /** The settings it asks about before anything is written, side by side. */
    static void question(Canvas c, Book.Option option, OptionSet.Way then) {
        Ink.left(c, "Change this setting?", 38f, 166f, 48f, 250, 118, Ui.WHITE);
        Ink.caps(c, "NOW", 40f, 226f);
        Ink.fit(c, OptionSet.word(option), 40f, 276f, 38f, 22f, 300, 106, Ink.VALUE, 366f);
        Ink.line(c, 2f, Ink.SIGN, 424f, 262f, 484f, 262f);
        Ink.line(c, 2f, Ink.SIGN, 472f, 250f, 484f, 262f, 472f, 274f);
        Ink.caps(c, "NEW", 540f, 226f);
        Ink.fit(c, then.name, 540f, 276f, 38f, 22f, 400, 106, Ui.WHITE, 444f);
        Ink.rule(c, 40f, 312f, 944f);
        String care = Care.of(option), line = then.line(care);
        boolean yellow = then.file || then.careful || (!care.isEmpty() && line.equals(care));
        // what goes back with it stands there with every name, however many there are
        int weight = yellow ? 400 : 300;
        float size = Ink.fits(line, 21f, 16f, weight, 106, 944f);
        String[] l = Ink.wide(line, size, weight, 106) <= 944f ? new String[]{line} : Ink.lines(line, size = 17f, weight, 106, 944f, 3);
        for (int i = 0; i < l.length; i++) Ink.left(c, l[i], 40f, (l.length == 1 ? 356f : 340f) + i * 22f, size, weight, 106, yellow ? Car.HOT_AMBER : Ink.LINE);
    }

    @Override
    boolean back() {
        if (wanted == null) return false;
        ask(null);
        return true;
    }

    /** The question about this choice, or back to all of them. */
    private void ask(final OptionSet.Way c) {
        if (wanted == null) at = rows.getScrollY() / Ui.s;
        deck.turn(new Runnable() {
            @Override
            public void run() {
                wanted = c;
            }
        });
    }

    @Override
    boolean runs() {
        return set.busy();
    }

    @Override
    void left(String why) {
        set.left(why);
    }

    @Override
    long look() {
        set.look();
        OptionSet.look(option);
        // the question was about another car, or about the demo
        if (wanted != null && !wanted.counts()) wanted = null;
        boolean asks = wanted != null;
        shown(rows, !asks);
        shown(keep, asks);
        shown(change, asks);
        shown(back, !asks && !set.busy() && set.before() != null);
        note = asks ? "" : set.busy() ? "Saving it in the car..." : set.said;
        sub = set.changed && !asks ? OptionSet.KEY : Tech2Computer.word(option.computer.id) + " setup. This is stored in the car.";
        rows.show(OptionSet.word(option) + set.busy());
        return 150L;
    }

    @Override
    String now() {
        OptionSet.Way b = set.before();
        return (wanted == null ? "" : wanted.name) + '|' + OptionSet.word(option) + '|' + (b == null ? "" : b.name) + set.busy() + OptionSet.why(option);
    }

    @Override
    void draw(Canvas c) {
        if (wanted != null) {
            question(c, option, wanted);
            return;
        }
        OptionSet.Way b = set.before();
        String care = Care.of(option);
        // before the first tap on one of the choices; the second tap is the one on the next page
        if (!care.isEmpty()) Ink.fit(c, care, 40f, 508f, 20f, 14f, 400, 106, Car.HOT_AMBER, 944f);
        if (b != null && !set.busy()) Ink.fit(c, "Before: " + b.name, 40f, 480f, 21f, 16f, 300, 106, Ink.SOFT, 740f);
        else if (OptionSet.now(option) == null || OptionSet.onlyLook(option)) Ink.fit(c, OptionSet.why(option), 40f, 480f, 20f, 16f, 300, 100, Ink.QUIET, 944f);
        else Ink.fit(c, option.does + (option.sure ? "" : " What each choice does was worked out, not read in GM's pages."), 40f, 480f, 20f, 15f, 300, 100, Ink.QUIET, 944f);
    }

    /** The choices; fifteen countries are longer than the page. */
    private final class Rows extends Sheet.Roll {
        Rows() {
            super(Tech2Option.this.a);
            barX = 1000f;
        }

        @Override
        float high() {
            return 8f + option.choices.size() * STEP - (option.choices.size() > 4 ? -12f : 8f);
        }

        @Override
        void draw(Canvas c, float top, float bottom) {
            Book.Choice now = OptionSet.now(option);
            for (int i = Math.max(0, (int) ((top - 8f) / STEP)); i < option.choices.size() && 8f + i * STEP < bottom; i++) {
                Book.Choice x = option.choices.get(i);
                float y = 8f + i * STEP;
                boolean is = x == now, down = !is && !OptionSet.onlyLook(option) && spot(40f, y, 944f, H, i);
                Ink.tile(c, 40f, y, 944f, H, is ? Ink.NOW : down ? Ink.DOWN : Ink.PLAIN);
                Ink.fit(c, x.name, 70f, y + 49f, 30f, 20f, is ? 400 : 300, 106, is ? Ui.WHITE : Ink.NAME, 760f);
                if (is) Ink.right(c, "Now", 956f, y + 47f, 24f, 400, 106, Ui.WHITE);
            }
        }

        @Override
        void tapped(int i) {
            // without knowing what is there now nothing is changed: there would be no way back
            if (set.busy() || OptionSet.block(option.ask, option) == null || OptionSet.onlyLook(option) || i >= option.choices.size()) return;
            set.said = "";
            set.changed = false;
            ask(OptionSet.Way.to(option.choices.get(i)));
        }
    }
}
