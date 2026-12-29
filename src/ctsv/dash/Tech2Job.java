package ctsv.dash;

import android.graphics.Canvas;

import java.util.Locale;

/**
 * A step-by-step job: first what has to be so and "Start", then in large words what to do now and what comes next, with a bar or a
 * button. The brake bleed has the car next to it, with the wheel it is about. Leaving the page ends the job.
 */
final class Tech2Job extends Deck.Screen {
    private static final String[] WHERE = {"LEFT FRONT", "RIGHT FRONT", "LEFT REAR", "RIGHT REAR"}, ORDER = {"3", "4", "2", "1"};
    private static final int[] NONE = {TopCar.QUIET, TopCar.QUIET, TopCar.QUIET, TopCar.QUIET};

    /** each of two buttons, with 16 between them */
    private static final float WIDE = 176f;
    /** where the buttons stand while it runs: as far under the words as the bar, when that is there */
    private static final float AT = 264f;

    private final JobRun run;
    private final boolean car;
    private Widgets.Pill start, stop, other;
    private final Widgets.Pill[] button = new Widgets.Pill[4];
    private JobRun.Words words = new JobRun.Words();
    private String moves;
    private boolean moved;

    Tech2Job(JobRun.Kind kind) {
        run = new JobRun(kind);
        car = kind == JobRun.Kind.BLEED;
        title = kind.name;
    }

    @Override
    void build() {
        noteRight = 852f;
        start = pill("Start", 40f, 432f, 300f, 64f, 22f, new Runnable() {
            @Override
            public void run() {
                if (run.state() == JobRun.BEFORE) run.tap();
                else if (run.again()) run.anew();
                else deck.back();
                moved = false;
                deck.look();
            }
        });
        start.weight(400);
        other = pill("Put the old number back", 356f, 432f, 300f, 64f, 22f, new Runnable() {
            @Override
            public void run() {
                run.begin(OilJob.back());
                deck.look();
            }
        });
        stop = pill("Stop", 868f, 21f, 116f, 46f, 18f, new Runnable() {
            @Override
            public void run() {
                run.stop();
                deck.look();
            }
        });
        for (int i = 0; i < button.length; i++) {
            final int k = i;
            button[i] = pill("", 40f + i * 116f, AT, 100f, 64f, 22f, new Runnable() {
                @Override
                public void run() {
                    run.choose(k);
                    deck.look();
                }
            });
            button[i].weight(400);
        }
        // it only reads until somebody taps, so there is nothing to start first
        if (run.kind == JobRun.Kind.OIL && run.state() == JobRun.BEFORE) run.begin();
    }

    @Override
    long look() {
        run.look();
        words = run.words();
        int s = run.state();
        moves = s == JobRun.BEFORE || moved ? run.moves() : null;
        if (s == JobRun.STOPPED && run.stands() && run.said().contains("the car moves")) {
            moved = true;
            moves = run.moves();
        }
        boolean work = s == JobRun.WORK, before = s == JobRun.BEFORE;
        sub = before || (moved && moves != null) ? run.about() : "";
        note = !run.note().isEmpty() ? run.note() : work && run.steps() > 1 ? (car ? "Wheel " : run.kind == JobRun.Kind.FOBS ? "Fob " : "Step ") + run.step() + " of " + run.steps() : "";
        shown(start, !work);
        word(start, before ? run.asks() ? Care.AGAIN : "Start" : moved && moves != null ? "Start" : s == JobRun.STOPPED ? run.again() ? "Try again" : "Back" : "Finish", moves == null);
        able(start, moves == null);
        shown(stop, work);
        shown(other, run.undo());
        for (int i = 0; i < button.length; i++) {
            boolean is = work && i < words.buttons.length;
            shown(button[i], is);
            if (!is) continue;
            word(button[i], words.buttons[i], true);
            float w = words.buttons.length == 1 ? 300f : words.buttons.length == 2 ? WIDE : 100f;
            if (button[i].wide != w) button[i].at(40f + i * (w + 16f), AT, w, 64f);
        }
        return run.asks() ? 40L : 100L;
    }

    @Override
    String now() {
        return run.state() + " " + (int) (run.sure() * 100f) + words.big + '|' + words.line + '|' + words.next + '|' + words.then + '|' + (words.left < 0 ? "" : words.left / 100) + '|' + run.step() + '|' + moves + (moves == null ? "" : speed())
                + words.buttons.length;
    }

    @Override
    void left(String why) {
        run.left(why, false);
    }

    @Override
    void away(String why) {
        run.left(why, true);
    }

    @Override
    void calm(String why) {
        run.left(why, true);
    }

    @Override
    boolean runs() {
        // the oil life is only read until somebody taps
        return run.state() == JobRun.WORK && !run.soon() && !(run.kind == JobRun.Kind.OIL && run.step() < 3);
    }

    // ---------- the pictures ----------

    @Override
    void draw(Canvas c) {
        int s = run.state();
        if (moves != null) {
            moving(c, moves, moved ? "The job was stopped" : "Stop the car first", "This job only runs while you're parked.", 560f);
            if (car) TopCar.draw(c, 770f, 104f, NONE, ORDER, 0.4f);
        } else if (s == JobRun.BEFORE) before(c);
        else if (s == JobRun.WORK) work(c);
        else over(c, s == JobRun.DONE);
    }

    private void before(Canvas c) {
        before(c, run.before(), 178f, !car, car ? 540f : 944f);
        // next to the button, where he looks when he taps it
        String[] l = Ink.lines(run.care(), 21f, 400, 106, car ? 240f : 600f, 3);
        for (int i = 0; i < l.length; i++) Ink.left(c, l[i], 364f, 471f - (l.length - 1) * 13.5f + i * 27f, 21f, 400, 106, Car.HOT_AMBER);
        if (run.asks()) Ink.bar(c, 40f, 502f, 300f, 4f, run.sure());
        if (!car) return;
        TopCar.draw(c, 770f, 104f, NONE, ORDER, 1f);
        Ink.capsMid(c, "THE ORDER OF THE WHEELS", 770f, 492f, 18f, Ink.LABEL);
    }

    static void before(Canvas c, String[] lines, float y, boolean untried, float wide) {
        Ink.caps(c, "BEFORE YOU START", 40f, 138f);
        for (int i = 0; i < lines.length; i++) {
            Ink.ring(c, 49f, y + i * 44f - 8f, 5f, 1.5f, Ink.SIGN);
            Ink.fit(c, lines[i], 70f, y + i * 44f, 24f, 18f, 300, 106, Ui.TEXT, wide - 30f);
        }
        if (untried) Ink.fit(c, Tech2Job.UNTRIED, 40f, Math.min(410f, y + lines.length * 44f + 20f), 20f, 18f, 300, 100, Ink.QUIET, Math.max(600f, wide - 40f));
    }

    static final String UNTRIED = "Not done in a car with the launcher yet. If you do it, tell me how it went.";

    private void work(Canvas c) {
        float wide = car ? 560f : 944f;
        now(c, words, wide);
        if (!car) return;
        int[] state = new int[4];
        int w = Math.max(0, Math.min(3, run.step() - 1));
        for (int i = 0; i < 4; i++) state[JobRun.BLED[i]] = i < w ? TopCar.DONE : i == w ? TopCar.NOW : i == w + 1 ? TopCar.NEXT : TopCar.QUIET;
        TopCar.draw(c, 770f, 96f, state, null, 1f);
        Ink.capsMid(c, WHERE[JobRun.BLED[w]], 770f, 488f, 20f, Ui.WHITE);
    }

    /** "NOW" in large words, how, the bar, and "NEXT". */
    private static void now(Canvas c, JobRun.Words w, float wide) {
        Ink.caps(c, "NOW", 40f, 138f);
        Ink.fit(c, w.big, 38f, 200f, 48f, 30f, 300, 106, Ui.WHITE, wide);
        String[] how = Ink.wide(w.line, 17f, 300, 106) <= wide ? new String[]{w.line} : Ink.lines(w.line, 19f, 300, 106, wide, 2);
        if (how.length == 1) Ink.fit(c, how[0], 40f, 238f, 21f, 18f, 300, 106, Ink.LINE, wide);
        // two lines between the large words and the button
        else for (int i = 0; i < how.length; i++) Ink.left(c, how[i], 40f, 224f + i * 21f, 19f, 300, 106, Ink.LINE);
        boolean button = w.buttons.length > 0;
        if (!button && w.left >= 0) {
            Ink.bar(c, 40f, AT, 460f, 8f, w.left / (float) w.whole);
            Ink.left(c, (w.left + 999) / 1000 + " s", 516f, 277f, 24f, 300, 106, Ui.WHITE);
        }
        if (w.buttons.length == 2 && w.left >= 0) {
            // the time runs while the buttons are there
            float x = 40f + 2 * (WIDE + 16f) + 16f;
            Ink.bar(c, x, AT + 28f, 380f, 8f, w.left / (float) w.whole);
            Ink.left(c, (w.left + 999) / 1000 + " s", x + 396f, AT + 41f, 24f, 300, 106, Ui.WHITE);
        }
        if (w.next.isEmpty()) return;
        // the button is taller than the bar
        float y = button ? 28f : 0f;
        Ink.rule(c, 40f, 312f + y, 520f);
        Ink.caps(c, "NEXT", 40f, 354f + y);
        Ink.fit(c, w.next, 40f, 396f + y, 28f, 20f, 300, 106, Ink.VALUE, wide);
        // the name of a wheel makes it too long for one line next to the car
        String[] l = Ink.wide(w.then, 20f, 300, 106) <= wide ? new String[]{w.then} : Ink.lines(w.then, 24f, 300, 106, wide, 2);
        if (l.length == 1) Ink.fit(c, l[0], 40f, 432f + y, 28f, 20f, 300, 106, Ink.QUIET, wide);
        else for (int i = 0; i < l.length; i++) Ink.left(c, l[i], 40f, 430f + y + i * 30f, 24f, 300, 106, Ink.QUIET);
    }

    private void over(Canvas c, boolean done) {
        float x = 38f;
        if (done) {
            Ink.check(c, 56f, 152f, 1.6f, Ui.WHITE);
            x = 88f;
        }
        float wide = car ? 600f : 984f;
        Ink.fit(c, words.big, x, 168f, 52f, 30f, 250, 118, Ui.WHITE, wide - x);
        float y = 214f;
        for (String l : Ink.lines(words.line, 21f, 300, 106, wide - 40f, 6)) {
            Ink.left(c, l, 40f, y, 21f, 300, 106, Ink.LINE);
            y += 30f;
        }
        if (!car) return;
        int[] state = new int[4];
        int w = Math.max(0, Math.min(3, run.step() - 1));
        for (int i = 0; i < 4; i++) state[JobRun.BLED[i]] = done || i < w ? TopCar.DONE : TopCar.QUIET;
        TopCar.draw(c, 770f, 104f, state, null, 1f);
    }

    /** "12", in the driver's unit, or "--". */
    static String speed() {
        float v = Car.speedNow();
        return Float.isNaN(v) ? Book.NONE : String.format(Locale.US, "%.0f", Units.speed(v));
    }

    /** In place of the start while the car moves. It goes away by itself when the car stands. */
    static void moving(Canvas c, String why, String big, String line, float wide) {
        // the car has not said yet that it stands: that is no reason to stop it
        boolean wait = !why.startsWith("Only");
        Ink.disc(c, 53f, 160f, 11f, Car.HOT_AMBER);
        Ink.fit(c, wait ? "Wait a moment" : big, 78f, 182f, 60f, 40f, 250, 118, Ui.WHITE, wide - 38f);
        Ink.fit(c, wait ? "The car has not said yet that it stands still." : line, 40f, 224f, 21f, 18f, 300, 106, Ink.LINE, wide);
        // on the page of a test the button stands higher
        float up = wide < 500f ? 20f : 0f;
        Ink.caps(c, "SPEED", 40f, 290f - up);
        String v = speed();
        Ink.left(c, v, 38f, 366f - up, 76f, 250, 118, Ui.WHITE);
        Ink.caps(c, Units.speedU().toUpperCase(Locale.US), 38f + Ink.wide(v, 76f, 250, 118) + 10f, 366f - up);
    }
}
