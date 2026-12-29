package ctsv.dash;

import android.graphics.Canvas;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** The page "Tires": the four pressures around the real car, and behind "Setup" what the car knows about its sensors. */
final class TirePages extends Deck.Screen {
    static final float TOP = 118f;
    private static final float CX = 512f;
    private static final int EVERY_MS = 1000;
    private final Reads reads = new Reads();
    private final Tires.Wheel[] wheel = new Tires.Wheel[4];
    private boolean none;
    private Job seen = Job.now();

    TirePages() {
        title = "Tires";
        for (int i = 0; i < 4; i++) wheel[i] = new Tires.Wheel();
    }

    @Override
    void build() {
        // each time it opens another set of made-up ones: there is something to see for every state
        if (Car.demoNow()) Pretend.tires++;
        // the wheels or the sensors have other places since: what was read before that belongs to somebody else
        if (Job.now() != seen && (Job.now() instanceof RotateJob || Job.now() instanceof LearnJob)) reads.forget();
        seen = Job.now();
        pill("Setup", 868f, 21f, 116f, 46f, 18f, new Runnable() {
            @Override
            public void run() {
                deck.push(new TireSetup());
            }
        });
    }

    @Override
    long look() {
        Book b = Tech2.book();
        if (b == null) return 200L;
        reads.want(Tires.values(b), EVERY_MS);
        none = true;
        for (int i = 0; i < 4; i++) {
            wheel[i] = Tires.wheel(b, reads, i);
            none &= wheel[i].known && wheel[i].state == Tires.QUIET;
        }
        sub = Tires.line(wheel);
        if (sub.isEmpty()) sub = reads.why();
        return 300L;
    }

    @Override
    String now() {
        StringBuilder b = new StringBuilder();
        for (Tires.Wheel w : wheel) b.append(w.state).append(w.text).append(w.note).append('|');
        return b.append(CarLook.color).toString();
    }

    @Override
    void gone() {
        reads.stop();
    }

    @Override
    void draw(Canvas c) {
        int[] state = new int[4];
        for (int i = 0; i < 4; i++) state[i] = wheel[i].state == Tires.RED ? TopCar.RED : wheel[i].state == Tires.AMBER ? TopCar.AMBER : wheel[i].state == Tires.FINE ? TopCar.FINE : TopCar.QUIET;
        TopCar.draw(c, CX, TOP, state, null, none ? 0.45f : 1f);
        String unit = Units.pressU().toUpperCase(Locale.US);
        float u = Ink.capsWide(unit, 18f);
        for (int i = 0; i < 4; i++) {
            Tires.Wheel w = wheel[i];
            boolean left = i % 2 == 0;
            float x = left ? CX - 108f : CX + 108f, y = TopCar.y(TOP, i) - 35f, n = Ink.wide(w.text, 76f, 250, 118);
            int color = w.state == Tires.RED ? Car.HOT_RED : w.state == Tires.AMBER ? Car.HOT_AMBER : w.state == Tires.QUIET ? 0xff7f8892 : Ui.WHITE;
            String name = Tires.NAME[i].toUpperCase(Locale.US);
            if (left) {
                Ink.capsRight(c, name, x, y, Ink.LABEL);
                Ink.capsRight(c, unit, x, y + 70f, Ink.LABEL);
                Ink.right(c, w.text, x - u - 10f, y + 70f, 76f, 250, 118, color);
            } else {
                Ink.caps(c, name, x, y);
                Ink.left(c, w.text, x - 4f, y + 70f, 76f, 250, 118, color);
                Ink.caps(c, unit, x - 4f + n + 10f, y + 70f);
            }
            // nobody hears any of them: that is said once, under the car
            if (w.note.isEmpty() || none) continue;
            boolean dot = w.state == Tires.RED || w.state == Tires.AMBER || (w.state == Tires.FINE && w.battery);
            float at = left ? x - Ink.wide(w.note, 20f, 300, 100) : dot ? x + 22f : x;
            if (dot) Ink.disc(c, left ? at - 14f : x + 8f, y + 93f, 6f, w.state == Tires.RED ? Car.HOT_RED : Car.HOT_AMBER);
            Ink.left(c, w.note, at, y + 100f, 20f, 300, 100, dot ? Ui.WHITE : Ink.VALUE);
        }
        if (none) Ink.mid(c, "No sensors in the wheels? The tire monitor can be switched off in Setup.", CX, 500f, 20f, 300, 100, Ink.QUIET);
    }
}

/** What the car knows about its four sensors: which wheel went where, new sensors, the monitor itself, and the numbers of before. */
final class TireSetup extends Deck.Screen {
    private static final String MONITOR = "40.set.tpm";
    private static final String[] NAME = {"I rotated my tires", "Teach new sensors"}, LINE = {"Tell the car which wheel went where", "After new sensors or new wheels, one wheel after the other"};
    private final Tires.Ids ids = new Tires.Ids();
    private Book.Option option;
    private OptionSet set;
    private Widgets.Pill old, keep, change;
    /** the question is about the monitor */
    private OptionSet.Way wanted;

    TireSetup() {
        title = "Tire setup";
    }

    @Override
    void build() {
        ids.ask();
        old = pill("Undo: old sensor numbers back", 40f, 448f, 300f, 56f, 18f, new Runnable() {
            @Override
            public void run() {
                String[] was = was();
                if (was != null) deck.push(new TireRotate.Sure(was, file()));
            }
        });
        keep = pill("Keep it", 40f, 400f, 300f, 64f, 22f, new Runnable() {
            @Override
            public void run() {
                question(null);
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
    }

    /** The numbers to go back to, or null. */
    private String[] was() {
        String[] was = TireIds.old();
        return was != null ? was : Kept.fromFile(Prefs.of(a));
    }

    private boolean file() {
        return TireIds.old() == null;
    }

    /** They are others than the car has now. */
    private boolean other() {
        String[] was = was();
        return was != null && ids.id != null && !Arrays.equals(was, ids.id);
    }

    private Job read;
    /** a rotation that goes on without its page, or did: half of it is put back first */
    private Job goes;

    @Override
    long look() {
        Book b = Tech2.book();
        if (b != null && option == null) {
            option = b.option(MONITOR);
            if (option != null) {
                set = new OptionSet(option, Prefs.of(a));
                OptionSet.ask(option);
            }
        }
        if (set != null) {
            set.look();
            OptionSet.look(option);
        }
        if (wanted != null && !wanted.counts()) wanted = null;
        boolean asks = wanted != null;
        sub = asks ? "Tire monitor. This is stored in the car." : set != null && set.changed ? OptionSet.KEY : "What the car knows about its four sensors.";
        note = set == null || asks ? "" : set.busy() ? "Saving it in the car..." : set.said;
        Job now = Job.now();
        if (now instanceof RotateJob && now.state < Job.DONE) {
            goes = now;
            sub = now.todo;
        } else if (goes != null) {
            sub = TireSwap.words(goes.said);
            if (goes != read) ids.anew();
            read = goes;
        }
        ids.look();
        shown(old, !asks);
        able(old, other());
        shown(keep, asks);
        shown(change, asks);
        return 150L;
    }

    @Override
    String now() {
        return (option == null ? "" : OptionSet.word(option)) + (wanted == null ? "" : wanted.name);
    }

    @Override
    boolean back() {
        if (wanted == null) return false;
        question(null);
        return true;
    }

    /** Whether the monitor shall really be switched, or back to the page. */
    private void question(final OptionSet.Way c) {
        deck.turn(new Runnable() {
            @Override
            public void run() {
                wanted = c;
            }
        });
    }

    @Override
    boolean runs() {
        return set != null && set.busy();
    }

    @Override
    void left(String why) {
        if (set != null) set.left(why);
    }

    @Override
    void draw(Canvas c) {
        if (wanted != null) {
            Tech2Option.question(c, option, wanted);
            return;
        }
        for (int i = 0; i < 2; i++) {
            float y = 104f + i * 86f;
            Tech2Computer.row(c, y, 78f, NAME[i], 28f, LINE[i], body.spot(40f, y, 944f, 78f, i));
        }
        float y = 276f;
        Book.Choice now = option == null ? null : OptionSet.now(option);
        boolean known = now != null && !OptionSet.onlyLook(option), on = known && now == option.choices.get(0);
        Ink.tile(c, 40f, y, 944f, 78f, known && body.spot(40f, y, 944f, 78f, 2) ? Ink.DOWN : Ink.PLAIN);
        Ink.left(c, "Tire monitor", 70f, y + 34f, 28f, 300, 106, Ink.NAME);
        Ink.left(c, "Not tested yet. If you try it, tell me how it went.", 70f, y + 61f, 20f, 300, 100, Ink.QUIET);
        Ink.right(c, option == null ? Book.NONE : OptionSet.word(option), known ? 846f : 956f, y + 47f, 24f, 300, 106, known ? Ui.WHITE : 0xff7f8892);
        if (known) sw(c, 956f, y + 39f, on);
        Ink.left(c, "The sensor numbers the car has now are saved before anything is changed,", 40f, 396f, 20f, 300, 100, Ink.QUIET);
        Ink.left(c, "so they can be put back.", 40f, 424f, 20f, 300, 100, Ink.QUIET);
    }

    /** The switch of the settings, twice as large. */
    private static void sw(Canvas c, float right, float mid, boolean on) {
        float x = right - 82f, y = mid - 20f;
        if (on) Ink.round(c, x, y, 82f, 40f, 20f, 0xe0ffffff);
        Ink.outline(c, x, y, 82f, 40f, 20f, 1f, on ? Ui.WHITE : 0x6bffffff);
        Ink.disc(c, on ? right - 20f : x + 20f, mid, 13f, on ? 0xff0b0c0d : 0x8cffffff);
    }

    @Override
    void tapped(int i) {
        if (i == 0) deck.push(new TireRotate());
        else if (i == 1) deck.push(new TireTeach());
        else if (!set.busy()) {
            set.said = "";
            set.changed = false;
            question(OptionSet.Way.to(option.choices.get(OptionSet.now(option) == option.choices.get(0) ? 1 : 0)));
        }
    }
}

/** "I rotated my tires": three usual ways as pictures, or wheel by wheel. */
final class TireRotate extends Deck.Screen {
    TireRotate() {
        title = "I rotated my tires";
        sub = "Which way did they go?";
    }

    @Override
    void build() {
        pill("Another way, wheel by wheel", 40f, 428f, 300f, 56f, 18f, new Runnable() {
            @Override
            public void run() {
                deck.push(new ByWheel());
            }
        });
    }

    @Override
    void draw(Canvas c) {
        for (int i = 0; i < Tires.WAY.length; i++) {
            float x = 40f + i * 322f;
            Ink.tile(c, x, 104f, 300f, 300f, body.spot(x, 104f, 300f, 300f, i) ? Ink.DOWN : Ink.PLAIN);
            TopCar.small(c, x + 150f, 204f, Tires.FROM[i]);
            Ink.left(c, Tires.WAY[i], x + 22f, 330f, 28f, 300, 106, Ink.NAME);
            String[] l = Ink.lines(Tires.WAY_LINE[i], 18f, 300, 100, 258f, 2);
            for (int k = 0; k < l.length; k++) Ink.left(c, l[k], x + 22f, 360f + k * 24f, 18f, 300, 100, Ink.QUIET);
        }
    }

    @Override
    void tapped(int i) {
        deck.push(new Sure(Tires.WAY[i], Tires.FROM[i]));
    }

    /** One wheel after the other: he taps the place it went to. */
    static final class ByWheel extends Deck.Screen {
        private static final float CX = 770f, TOP = 96f;
        /** by wheel, where it went; -1 = not said yet */
        private final int[] to = {-1, -1, -1, -1};
        private int asks;

        ByWheel() {
            title = "I rotated my tires";
            sub = "Wheel by wheel";
        }

        @Override
        void build() {
            // back from the question: once more from the beginning
            if (asks == 4) over();
            pill("Start over", 828f, 21f, 156f, 46f, 18f, new Runnable() {
                @Override
                public void run() {
                    over();
                    deck.look();
                }
            });
        }

        private void over() {
            Arrays.fill(to, -1);
            asks = 0;
        }

        private boolean taken(int place) {
            for (int t : to) if (t == place) return true;
            return false;
        }

        @Override
        String now() {
            return Arrays.toString(to);
        }

        @Override
        void draw(Canvas c) {
            if (asks > 3) return;
            Ink.caps(c, "NOW", 40f, 138f);
            Ink.left(c, "Where did the", 38f, 196f, 44f, 300, 106, Ui.WHITE);
            Ink.left(c, Tires.NAME[asks].toLowerCase(Locale.US) + " go?", 38f, 248f, 44f, 300, 106, Ui.WHITE);
            Ink.left(c, "Tap its new place on the car.", 40f, 286f, 21f, 300, 106, Ink.LINE);
            Ink.rule(c, 40f, 312f, 520f);
            if (asks > 0) {
                Ink.caps(c, "SO FAR", 40f, 354f);
                String is = Tires.NAME[asks - 1] + (to[asks - 1] == asks - 1 ? " stayed" : " went to the " + Tires.NAME[to[asks - 1]].toLowerCase(Locale.US));
                Ink.left(c, is, 40f, 396f, 28f, 300, 106, Ink.VALUE);
            }
            if (asks < 3) {
                Ink.caps(c, "THEN", 40f, asks > 0 ? 444f : 354f);
                StringBuilder b = new StringBuilder(Tires.NAME[asks + 1]);
                for (int i = asks + 2; i < 4; i++) b.append(i == 3 ? " and " : ", ").append(Tires.NAME[i].toLowerCase(Locale.US));
                Ink.left(c, b.toString(), 40f, asks > 0 ? 486f : 396f, 28f, 300, 106, Ink.QUIET);
            }
            int[] state = new int[4];
            for (int i = 0; i < 4; i++) {
                boolean taken = taken(i);
                state[i] = i == asks ? TopCar.NOW : taken ? TopCar.DONE : TopCar.NEXT;
                // its own place can be tapped too: then it stayed where it was
                if (!taken) body.spot(TopCar.x(CX, i) - 48f, TopCar.y(TOP, i) - 55f, 96f, 110f, i);
            }
            TopCar.draw(c, CX, TOP, state, null, 1f);
            Ink.capsMid(c, "TAP THE NEW PLACE", CX, 488f, 20f, Ui.WHITE);
        }

        @Override
        void tapped(int place) {
            if (asks > 3 || taken(place)) return;
            to[asks++] = place;
            if (asks == 4) deck.push(new Sure("Wheel by wheel", Tires.turned(to)));
            else deck.look();
        }
    }

    /** The four numbers with their new places, before anything is written; and how it went. */
    static final class Sure extends Deck.Screen {
        private final TireSwap swap;
        private final String way;
        private Widgets.Pill keep, change;

        Sure(String way, int[] from) {
            this.way = way;
            swap = new TireSwap(from, null, false);
            title = "I rotated my tires";
        }

        /** The numbers of before go back. file: they came with a saved file. */
        Sure(String[] old, boolean file) {
            way = "The old numbers go back";
            swap = new TireSwap(null, old, file);
            title = "Tire setup";
        }

        @Override
        void build() {
            swap.ids.ask();
            keep = pill("Keep it", 40f, 420f, 300f, 64f, 22f, new Runnable() {
                @Override
                public void run() {
                    // where the tires are set up, whichever way it came here
                    deck.back(Sure.class, TireRotate.class, ByWheel.class);
                }
            });
            change = pill("Change it", 356f, 420f, 300f, 64f, 22f, new Runnable() {
                @Override
                public void run() {
                    swap.write();
                    deck.look();
                }
            });
            change.weight(400);
        }

        /** What is half written is put back first; that takes a second, and goes on without the page. */
        @Override
        void left(String why) {
            swap.left(why);
        }

        @Override
        boolean runs() {
            return swap.busy();
        }

        @Override
        long look() {
            swap.look();
            boolean busy = swap.busy(), over = swap.over();
            sub = way;
            note = swap.note();
            word(keep, swap.good() ? "Done" : over ? "Back" : swap.file ? "No" : "Keep it", swap.good());
            shown(change, !swap.good());
            word(change, over ? "Try again" : swap.file ? "Yes, change it" : "Change it", !over);
            able(keep, !busy);
            able(change, !busy && swap.can());
            return 150L;
        }

        @Override
        String now() {
            return Arrays.toString(swap.shows()) + swap.big() + swap.line();
        }

        @Override
        void draw(Canvas c) {
            Ink.fit(c, swap.big(), 38f, 150f, 44f, 34f, 250, 118, Ui.WHITE, 640f);
            String[] id = swap.shows();
            for (int i = 0; i < 4; i++) {
                float y = 170f + i * 42f;
                Ink.left(c, Tires.NAME[i], 40f, y + 29f, 24f, 300, 106, Ink.NAME);
                Ink.left(c, "sensor " + (id == null ? Book.NONE : Tires.spaced(id[i])), 220f, y + 29f, 24f, 400, 106, id == null ? 0xff7f8892 : Ui.WHITE);
                Ink.left(c, swap.was(i), 440f, y + 29f, 20f, 300, 100, Ink.QUIET);
                Ink.rule(c, 40f, y + 41f, 620f);
            }
            // how it went can take three lines: the car may have some of both, and then all four numbers stand there
            float size = Math.max(18f, Ink.fits(swap.line(), 21f, 18f, 300, 106, 640f));
            String[] l = Ink.lines(swap.line(), size, 300, 106, 640f, 3);
            for (int i = 0; i < l.length; i++) Ink.left(c, l[i], 40f, (l.length == 1 ? 386f : 366f) + i * 23f, size, 300, 106, swap.file && !swap.over() ? Car.HOT_AMBER : swap.over() ? Ui.TEXT : Ink.LINE);
            TopCar.draw(c, 850f, 112f, new int[]{TopCar.FINE, TopCar.FINE, TopCar.FINE, TopCar.FINE}, null, 1f);
        }
    }
}

/** New sensors: the car listens, and one wheel after the other is woken up. It goes on by itself when the car has heard one. */
final class TireTeach extends Deck.Screen {
    private static final String[] ORDER = {"1", "2", "4", "3"};
    private static final float CX = 770f;
    private final JobRun run = new JobRun(JobRun.Kind.TEACH);
    private Widgets.Pill start, stop, next;
    /** by wheel: the car has it; and it has a new number for it */
    private final boolean[] done = new boolean[4], fresh = new boolean[4];
    private final String[] id = new String[4];
    private int wheel;
    /** he may have let air out by now */
    private boolean listened;
    private static final String AIR = "Put the air back that you let out: all four at their normal pressure.";

    TireTeach() {
        title = "Teach new sensors";
    }

    @Override
    void build() {
        noteRight = 852f;
        start = pill("Start", 40f, 432f, 300f, 64f, 22f, new Runnable() {
            @Override
            public void run() {
                if (run.state() == JobRun.BEFORE) run.begin();
                else if (run.again()) run.begin();
                else deck.back();
                deck.look();
            }
        });
        start.weight(400);
        stop = pill("Stop", 868f, 21f, 116f, 46f, 18f, new Runnable() {
            @Override
            public void run() {
                run.stop();
                deck.look();
            }
        });
        next = pill(LearnJob.NEXT, 40f, 432f, 300f, 64f, 20f, new Runnable() {
            @Override
            public void run() {
                // the wheel that stands on the page: the car may have heard it in the same moment
                if (wheel < 4) run.next(Tires.LEARNED[wheel]);
                deck.look();
            }
        });
    }

    /** At each wheel it is another button. */
    @Override
    String about(Widgets.Pill p) {
        return p == next ? " " + wheel : "";
    }

    @Override
    void left(String why) {
        run.left(why, false);
    }

    @Override
    boolean runs() {
        return run.state() == JobRun.WORK;
    }

    @Override
    long look() {
        run.look();
        int s = run.state();
        LearnJob j = run.job() instanceof LearnJob ? (LearnJob) run.job() : null;
        for (int i = 0; i < 4; i++) {
            if (j != null) {
                id[i] = j.id(i);
                done[i] = j.has(i);
                fresh[i] = j.learned(i);
            } else if (s != JobRun.BEFORE && !run.soon()) {
                boolean by = s == JobRun.DONE;
                for (int k = 0; k < run.step() - 1; k++) by |= Tires.LEARNED[k] == i;
                done[i] = fresh[i] = by;
                id[i] = Tires.Ids.PRETEND[i];
            }
        }
        wheel = 0;
        while (wheel < 4 && done[Tires.LEARNED[wheel]]) wheel++;
        boolean work = s == JobRun.WORK, listens = work && (j == null || j.listens());
        listened = s != JobRun.BEFORE && (listened || listens);
        sub = s == JobRun.BEFORE ? run.about() : s == JobRun.DONE && j != null ? TireSwap.words(run.words().line) : "";
        note = !run.note().isEmpty() ? run.note() : listens && wheel < 4 ? "Wheel " + (wheel + 1) + " of 4" : "";
        noteRight = work ? 852f : 984f;
        shown(start, !work);
        word(start, s == JobRun.BEFORE ? "Start" : s == JobRun.STOPPED ? run.again() ? "Try again" : "Back" : "Finish", true);
        shown(stop, work);
        shown(next, listens && wheel < 4);
        return 150L;
    }

    private int news() {
        int n = 0;
        for (boolean f : fresh) if (f) n++;
        return n;
    }

    private int many() {
        int n = 0;
        for (boolean d : done) if (d) n++;
        return n;
    }

    @Override
    String now() {
        return run.state() + " " + wheel + Arrays.toString(done) + Arrays.toString(id) + stop.getVisibility() + next.getVisibility() + run.said();
    }

    @Override
    void draw(Canvas c) {
        int s = run.state();
        int[] state = new int[4];
        if (s == JobRun.BEFORE) {
            Tech2Job.before(c, run.before(), 178f, false, 560f);
            Ink.left(c, "The sensor numbers the car has now are saved first.", 40f, 330f, 21f, 300, 106, Ink.LINE);
            Ink.fit(c, Tech2Job.UNTRIED, 40f, 366f, 20f, 18f, 300, 100, Ink.QUIET, 600f);
            TopCar.draw(c, CX, 104f, state, ORDER, 1f);
            Ink.capsMid(c, "THE ORDER OF THE WHEELS", CX, 492f, 18f, Ink.LABEL);
            return;
        }
        for (int i = 0; i < 4; i++) if (done[i]) state[i] = TopCar.DONE;
        if (s != JobRun.WORK) {
            boolean good = s == JobRun.DONE;
            if (good) Ink.check(c, 56f, 152f, 1.6f, Ui.WHITE);
            Ink.fit(c, good ? many() == 4 ? "The car has all four" : "The car has " + many() + " of 4" : "The learning was stopped", good ? 88f : 38f, 168f, 52f, 34f, 250, 118, Ui.WHITE, 560f);
            if (good) for (int i = 0; i < 4; i++) {
                float y = 196f + i * 44f;
                int w = Tires.LEARNED[i];
                Ink.left(c, Tires.NAME[w], 40f, y + 30f, 24f, 300, 106, Ink.NAME);
                Ink.left(c, "sensor " + Tires.spaced(id[w]), 220f, y + 30f, 24f, 400, 106, Ui.WHITE);
                Ink.left(c, fresh[w] ? "" : "as before", 440f, y + 30f, 20f, 300, 100, Ink.QUIET);
                Ink.rule(c, 40f, y + 43f, 520f);
            }
            if (good) Ink.fit(c, AIR, 40f, 405f, 21f, 18f, 400, 106, Ui.TEXT, 560f);
            else {
                float y = 214f;
                List<String> l = new ArrayList<String>(Arrays.asList(Ink.lines(TireSwap.words(run.words().line), 21f, 300, 106, 560f, 4)));
                l.add(news() == 0 ? "The car keeps the numbers it had." : "Undo is on the page before this one.");
                if (listened) l.addAll(Arrays.asList(Ink.lines(AIR, 21f, 300, 106, 560f, 2)));
                for (String x : l) {
                    Ink.left(c, x, 40f, y, 21f, 300, 106, Ink.LINE);
                    y += 30f;
                }
            }
            TopCar.draw(c, CX, 112f, state, null, 1f);
            return;
        }
        Ink.caps(c, "NOW", 40f, 138f);
        if (next.getVisibility() != android.view.View.VISIBLE) {
            Ink.left(c, wheel == 4 ? "That was the last one" : "One moment", 38f, 200f, 48f, 300, 106, Ui.WHITE);
            Ink.left(c, "The car is getting ready to learn.", 40f, 238f, 21f, 300, 106, Ink.LINE);
            TopCar.draw(c, CX, 96f, state, null, 1f);
            return;
        }
        int now = Tires.LEARNED[wheel];
        Ink.fit(c, "Wake up the " + Tires.NAME[now].toLowerCase(Locale.US), 38f, 200f, 48f, 34f, 300, 106, Ui.WHITE, 560f);
        Ink.fit(c, "Let air out for 5 seconds, or hold a sensor tool to its valve,", 40f, 238f, 21f, 18f, 300, 106, Ink.LINE, 560f);
        Ink.fit(c, "until the horn chirps once. That can take 30 seconds.", 40f, 264f, 21f, 18f, 300, 106, Ink.LINE, 560f);
        Ink.ring(c, 49f, 290f, 6f, 2f, Ui.WHITE);
        Ink.left(c, "Listening for the sensor...", 66f, 297f, 21f, 300, 106, Ui.WHITE);
        Ink.rule(c, 40f, 312f, 520f);
        float y = 350f;
        if (wheel > 0) {
            int was = Tires.LEARNED[wheel - 1];
            Ink.caps(c, "DONE", 40f, y);
            Ink.fit(c, Tires.NAME[was] + ": sensor " + Tires.spaced(id[was]) + (fresh[was] ? "" : ", as before"), 130f, y + 1f, 24f, 18f, 300, 106, Ink.VALUE, 460f);
            y += 38f;
        }
        if (wheel < 3) {
            Ink.caps(c, "NEXT", 40f, y);
            StringBuilder b = new StringBuilder(Tires.NAME[Tires.LEARNED[wheel + 1]]);
            for (int i = wheel + 2; i < 4; i++) b.append(", then ").append(Tires.NAME[Tires.LEARNED[i]].toLowerCase(Locale.US));
            Ink.fit(c, b.toString(), 130f, y + 1f, 24f, 18f, 300, 106, Ink.QUIET, 460f);
            state[Tires.LEARNED[wheel + 1]] = TopCar.NEXT;
        }
        // a sensor the car knew already gets no new number, and only the horn tells
        String[] tap = Ink.lines("It chirped, and nothing changes here? The car knew that sensor. Tap.", 18f, 300, 100, 230f, 3);
        for (int i = 0; i < tap.length; i++) Ink.left(c, tap[i], 360f, 448f + i * 23f, 18f, 300, 100, Ink.QUIET);
        state[now] = TopCar.NOW;
        TopCar.draw(c, CX, 96f, state, null, 1f);
        Ink.capsMid(c, Tires.NAME[now].toUpperCase(Locale.US), CX, 488f, 20f, Ui.WHITE);
    }
}
