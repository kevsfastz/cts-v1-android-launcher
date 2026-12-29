package ctsv.dash;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The picked readings large, each with its last minute as a graph; and "Record", which writes them down once a second. */
final class Tech2Watch extends Deck.Screen {
    private static final int EVERY_MS = 250;
    private static final float GRAPH_X = 480f, GRAPH_W = 504f;
    private final List<Book.Value> values;
    private final Reads reads = new Reads();
    private final Tape tape;
    private final Paint line = Ui.stroke(2f, Ui.WHITE);
    private final Path path = new Path();
    private Widgets.Pill record;
    private int points;
    private String saved = "";
    /** the file of the recording that goes on */
    private String name = "";

    Tech2Watch(List<Book.Value> values) {
        this.values = new ArrayList<Book.Value>(values);
        tape = new Tape(this.values);
        title = "Watching " + values.size();
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    void build() {
        noteRight = 768f;
        record = pill("Record", 784f, 21f, 200f, 46f, 18f, new Runnable() {
            @Override
            public void run() {
                if (tape.on()) stop();
                else begin();
                deck.look();
            }
        });
    }

    /** The launcher may have to ask for the storage: that comes first, or what was recorded could not be saved in the end. */
    private void begin() {
        saved = "";
        a.storage(new Runnable() {
            @Override
            public void run() {
                if (!on || a.cur != deck.page || tape.on()) return;
                saved = "";
                name = Keep.tableName(Today.stamp("yyyy-MM-dd HH.mm.ss"));
                tape.start(SystemClock.elapsedRealtime());
                deck.look();
            }
        }, new LauncherActivity.Say() {
            @Override
            public void say(String s) {
                saved = s;
                if (on) deck.look();
            }
        });
    }

    /** What was recorded goes to the radio's storage, whatever ended it. */
    private void stop() {
        if (!tape.on()) return;
        String length = Tape.clock(tape.length(SystemClock.elapsedRealtime()));
        String no = Keep.table(name, tape.stop());
        saved = no == null ? "Saved " + length + " in Download, Tech 2" : no;
    }

    @Override
    long look() {
        reads.want(values, EVERY_MS);
        long now = SystemClock.elapsedRealtime();
        if (tape.take(reads, now)) {
            points++;
            if (tape.keep()) Keep.soFar(name, tape.rows());
        }
        if (tape.full()) stop();
        note = tape.on() ? "" : saved;
        sub = Car.demoNow() ? "" : reads.why();
        word(record, tape.on() ? "Stop recording" : "Record", tape.on());
        return 100L;
    }

    /** The numbers ten times a second at most, the graphs once. */
    @Override
    String now() {
        StringBuilder b = new StringBuilder().append(points).append(' ');
        for (Book.Value v : values) b.append(reads.text(v)).append(' ');
        return b.append(tape.on() ? Tape.clock(tape.length(SystemClock.elapsedRealtime())) : "").toString();
    }

    @Override
    void left(String why) {
        stop();
    }

    /** It only looks, and a warning is when a recording is worth most. */
    @Override
    void calm(String why) {
    }

    @Override
    boolean unseen() {
        return tape.on();
    }

    @Override
    void gone() {
        reads.stop();
    }

    @Override
    void draw(Canvas c) {
        if (tape.on()) {
            Ink.disc(c, 590f, 40.5f, 6f, Ui.WHITE);
            Ink.left(c, "Recording " + Tape.clock(tape.length(SystemClock.elapsedRealtime())), 606f, 48.3f, 21f, 300, 106, Ui.WHITE);
        }
        int n = values.size();
        float step = n > 3 ? 93f : 124f, size = n > 3 ? 48f : 60f;
        for (int i = 0; i < n; i++) {
            Book.Value v = values.get(i);
            float y = 100f + i * step, base = n > 3 ? y + 76f : y + 98f;
            String name = v.name.toUpperCase(Locale.US);
            float label = 18f, w = Ink.capsWide(name, label);
            if (w > 420f) label = Math.max(12f, 18f * 420f / w);
            Ink.caps(c, name, 40f, y + (n > 3 ? 26f : 34f), label, Ink.LABEL);
            String t = reads.text(v), unit = Reads.unit(v, t).toUpperCase(Locale.US);
            if (Ink.wide(t, 34f, 250, 118) > 420f) t = v.brief(t);
            float z = Ink.fits(t, size, 24f, 250, 118, 420f - (unit.isEmpty() ? 0f : 10f + Ink.capsWide(unit, 18f)));
            t = Ink.cut(t, z, 250, 118, 420f);
            Ink.left(c, t, 38f, base, z, 250, 118, t.equals(Book.NONE) ? 0xff7f8892 : Ui.WHITE);
            Ink.caps(c, unit, 38f + Ink.wide(t, z, 250, 118) + 10f, base);
            graph(c, i, n > 3 ? y + 12f : y + 22f, n > 3 ? 68f : 84f);
            if (i < n - 1) Ink.rule(c, 40f, y + step - 1f, 944f);
        }
        Ink.caps(c, "1 MIN AGO", GRAPH_X, 492f, 18f, 0xff6d757f);
        Ink.capsRight(c, "NOW", 984f, 492f, 0xff6d757f);
    }

    private void graph(Canvas c, int value, float y, float h) {
        Ink.box(c, GRAPH_X, y, GRAPH_W, 1f, 0x1fffffff);
        Ink.box(c, GRAPH_X, y + h, GRAPH_W, 1f, 0x1fffffff);
        double[] r = tape.range(value);
        if (r == null) return;
        if (r[0] < 0 && r[1] > 0) Ink.box(c, GRAPH_X, y + h - (float) ((0 - r[0]) / (r[1] - r[0])) * h, GRAPH_W, 1f, 0x14ffffff);
        path.rewind();
        boolean down = false;
        float x = 0f, at = 0f;
        for (int i = 0; i < Tape.POINTS; i++) {
            double p = tape.point(value, i);
            if (Double.isNaN(p)) {
                // nothing was said then: a gap, no line across it
                down = false;
                continue;
            }
            x = GRAPH_X + GRAPH_W * i / (Tape.POINTS - 1);
            at = y + h - (float) ((p - r[0]) / (r[1] - r[0])) * h;
            if (down) path.lineTo(x, at);
            else path.moveTo(x, at);
            down = true;
        }
        c.drawPath(path, line);
        if (down) Ink.disc(c, x, at, 4f, Ui.WHITE);
    }
}
