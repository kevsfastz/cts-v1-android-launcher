package ctsv.dash;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.Locale;

/** Edit on Track: the shift rpm, the style of the shift light and its color. The rest is behind "More". */
final class TrackSheet extends GaugeSheet {
    private final String id;
    private final GaugeParts.Stepper at;
    private final LookSheet.Pictures styles;
    private final Colors colors;

    TrackSheet(final GaugePage g, final String id) {
        super(g);
        this.id = id;
        GaugeParts.text(this, "My gauges", 24f, 250, 118, 0xfff2f3f4, 40f, 48.3f, 300f);
        GaugeParts.text(this, "Track: the shift light", 21f, 300, 106, GaugeParts.LINE, 40f, 85.8f, 500f);
        GaugeParts.pill(a, this, "More", 18f, 612f, 21f, 116f, 46f, new Runnable() {
            @Override
            public void run() {
                g.openSheet(new TrackMoreSheet(g));
            }
        });
        GaugeParts.pill(a, this, "Pages", 18f, 740f, 21f, 116f, 46f, new Runnable() {
            @Override
            public void run() {
                g.openSheet(new PagesSheet(g, id));
            }
        });
        GaugeParts.pill(a, this, "Done", 18f, 868f, 21f, 116f, 46f, close).set("Done", true);
        GaugeParts.label(this, "Shift at", 40f, 158f, 200f);
        at = GaugeParts.Stepper.in(this, 250f, 148f, 374f, 64f, 64f, 250, 24f, new GaugeParts.Steps() {
            @Override
            public void by(int n) {
                TrackSet.rpm(Prefs.of(a), n);
                look();
            }
        });
        String[] note = {"The light comes on at this RPM.", "Set it about 100 before you", "want to shift."};
        for (int i = 0; i < 3; i++) GaugeParts.text(this, note[i], 20f, 300, 100, GaugeParts.LINE, 660f, 126f + 28f * i, 330f);
        GaugeParts.rule(this, 40f, 204f, 944f);
        GaugeParts.label(this, "Style", 40f, 288f, 200f);
        styles = new LookSheet.Pictures(this, 250f, 212f, 236f, 136f, 248f, 164f, 96f, 127f, ShiftLight.STYLES, new String[]{"shift_edges.png", "shift_bar.png", "shift_ring.png"}, new Widgets.Tap() {
            @Override
            public void on(int i) {
                TrackSet.style(Prefs.of(a), i);
            }
        });
        GaugeParts.rule(this, 40f, 356f, 944f);
        GaugeParts.label(this, "Color", 40f, 410f, 200f);
        addView(colors = new Colors(), Ui.at(240f, 362f, 750f, 120f));
        GaugeParts.pill(a, this, "Try it", 18f, 804f, 377f, 180f, 46f, new Runnable() {
            @Override
            public void run() {
                g.tryIt(TrackSheet.this);
            }
        });
    }

    @Override
    boolean edits(String id) {
        return id.equals(this.id);
    }

    @Override
    void shown() {
        g.look(g.find(id));
        look();
    }

    @Override
    void left() {
        g.forget();
    }

    private void look() {
        at.set(String.format(Locale.US, "%,d", ShiftLight.at), "RPM");
        styles.set(ShiftLight.style);
        styles.light(ShiftLight.color(), "shift_edges_light.png", "shift_bar_light.png", "shift_ring_light.png");
        colors.invalidate();
    }

    /** from one color to the next */
    private static final float STEP = 78f;

    private final class Colors extends View implements Spots.Has {
        private final Paint name = Ui.paint(20f, 300, 100, GaugeParts.LINE, Paint.Align.CENTER);

        Colors() {
            super(TrackSheet.this.getContext());
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            c.translate(-240f, -362f);
            Gauge.Pens p = Gauge.pens();
            for (int i = 0; i < ShiftLight.COLOR.length; i++) {
                float x = 250f + STEP * i, y = 372f;
                p.bar(c, x, y, 56f, 56f, ShiftLight.COLOR[i]);
                if (i != ShiftLight.col) continue;
                p.line.setStrokeWidth(2f);
                p.line.setColor(Theme.cur.acc);
                c.drawRect(x - 5f, y - 5f, x + 61f, y + 61f, p.line);
                p.round.setStrokeWidth(3.5f);
                p.round.setColor(ShiftLight.MARK[i]);
                c.drawLine(x + 17f, y + 29f, x + 25f, y + 37f, p.round);
                c.drawLine(x + 25f, y + 37f, x + 40f, y + 20f, p.round);
                boolean red = i == ShiftLight.RED;
                name.setTextAlign(red ? Paint.Align.LEFT : Paint.Align.CENTER);
                c.drawText(red ? "Red is also the color for trouble. Trouble stays on and says what is wrong." : ShiftLight.NAME[i], red ? 250f : x + 28f, 462f, name);
            }
        }

        @Override
        public void spots(Spots to) {
            for (int i = 0; i < ShiftLight.COLOR.length; i++) to.add(ShiftLight.NAME[i], 10f + STEP * i, 10f, 56f, 56f, STEP * i - 1f, 0f, STEP, 76f);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int i = (int) Math.floor((e.getX() / Ui.s + 1f) / STEP);
            if (e.getActionMasked() == MotionEvent.ACTION_UP && i >= 0 && i < ShiftLight.COLOR.length && e.getY() < 76f * Ui.s) {
                TrackSet.color(Prefs.of(a), i);
                TrackSheet.this.look();
            }
            return true;
        }
    }
}
