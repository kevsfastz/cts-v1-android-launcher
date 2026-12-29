package ctsv.dash;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.View;
import android.widget.FrameLayout;

/**
 * The gauges of one page. What never moves is drawn once and kept by the graphics chip as one picture; over it every gauge has a
 * view of its own, only as large as what moves in it, so a frame costs what has changed and nothing else.
 */
final class GaugeBoard extends FrameLayout {
    final GaugeSpot[] spots;
    /** null = an empty place */
    final Gauge[] gauges;
    private final String set;
    final View still;
    private final Hand[] hands;
    private final Line[] lines;
    private long slot = -1;

    private final GaugeFace face;
    private final Backdrop theme;
    private boolean held;

    /** face: its background goes into the picture of what never moves, null = it has none. theme: the background of the theme */
    GaugeBoard(Context c, String set, GaugeSpot[] spots, Gauge[] gauges, GaugeFace face, Backdrop theme) {
        super(c);
        this.face = face;
        this.theme = theme;
        this.set = set;
        this.spots = spots;
        this.gauges = gauges;
        hands = new Hand[gauges.length];
        lines = new Line[gauges.length];
        still = new Still(c);
        addView(still, Ui.full());
        RectF r = new RectF();
        for (int i = 0; i < gauges.length; i++) {
            if (gauges[i] == null) continue;
            if (gauges[i].graph(r) && whole(r)) addView(lines[i] = new Line(c, gauges[i], r), at(r));
            gauges[i].area(r);
            whole(r);
            addView(hands[i] = new Hand(c, gauges[i], r), at(r));
        }
        keep(false);
    }

    /** On whole pixels, so what moves lies exactly on what does not. */
    private static boolean whole(RectF r) {
        r.set((float) Math.floor(r.left), (float) Math.floor(r.top), (float) Math.ceil(r.right), (float) Math.ceil(r.bottom));
        return true;
    }

    private static LayoutParams at(RectF r) {
        return Ui.at(r.left, r.top, r.width(), r.height());
    }

    /** The picture of what never moves takes memory of the graphics chip: only the page on the glass has one. */
    void keep(boolean on) {
        still.setLayerType(on ? LAYER_TYPE_HARDWARE : LAYER_TYPE_NONE, null);
    }

    /** The newest readings. */
    void feed(GaugeFeed f, double rpm, long now) {
        boolean step = now / GaugePast.EVERY_MS != slot;
        slot = now / GaugePast.EVERY_MS;
        for (int i = 0; i < gauges.length; i++) {
            Gauge g = gauges[i];
            if (g == null) continue;
            double x = f.now(g.v, now);
            GaugePast.of(g.v.id).heard(x, now);
            if (g.feed(x, rpm)) hands[i].invalidate();
            if (lines[i] != null && g.live()) lines[i].invalidate();
            if (step && lines[i] != null) {
                g.load(now);
                lines[i].invalidate();
            }
        }
    }

    /** The engine speed between two of these: its needles and bars follow it at once, the number waits for the next feed(). */
    void rpm(double rpm) {
        for (int i = 0; i < gauges.length; i++) if (gauges[i] != null && gauges[i].v.id.equals(GaugeValue.RPM) && gauges[i].follow(rpm)) hands[i].invalidate();
    }

    /** Nothing moves on it while it is moved itself. */
    void hold(boolean on) {
        held = on;
        if (!on) for (Hand h : hands) if (h != null) h.invalidate();
    }

    /** What stays under everything has changed. */
    void ground() {
        still.invalidate();
    }

    /** Which one of them is under the finger, or -1. */
    int under(float x, float y) {
        for (int i = 0; i < spots.length; i++) if (spots[i].hit(x, y)) return i;
        return -1;
    }

    /** The worst level on this page. */
    int level() {
        int l = 0;
        for (Gauge g : gauges) if (g != null) l = Math.max(l, g.level);
        return l;
    }

    /** They come up when the page does. */
    void grow(final android.animation.TimeInterpolator how) {
        final long all = 560 + 60L * gauges.length;
        ValueAnimator a = ValueAnimator.ofFloat(0f, all);
        a.setInterpolator(new android.view.animation.LinearInterpolator());
        a.setDuration(Ui.d(all));
        // the page itself comes up first
        a.setStartDelay(Ui.d(GaugePage.UP));
        for (Gauge g : gauges) if (g != null) g.grow = 0f;
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                float t = (Float) va.getAnimatedValue();
                for (int i = 0; i < gauges.length; i++) {
                    if (gauges[i] == null || gauges[i].grow == 1f) continue;
                    gauges[i].grow = t >= all ? 1f : how.getInterpolation(Ui.clamp((t - 60f * i) / 560f, 0f, 1f));
                    hands[i].invalidate();
                }
            }
        });
        a.start();
    }

    private final class Still extends View {
        Still(Context c) {
            super(c);
        }

        @Override
        public boolean isOpaque() {
            return face != null;
        }

        @Override
        protected void onDraw(Canvas c) {
            if (face != null) GaugeGround.paint(c, face, theme, this);
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            Gauge.Pens p = Gauge.pens();
            if (set.equals("daily")) for (int i = 0; i < 3; i++) p.bar(c, 540f, 192f + 102f * i, 444f, 1f, 0x1affffff);
            else if (set.equals("tuning")) {
                p.bar(c, 40f, 346f, 586f, 1f, Ui.alpha(GaugeFace.TUNING.accent(), 0.5f));
                p.bar(c, 680f, 290f, 284f, 1f, 0x1affffff);
            }
            for (Gauge g : gauges) if (g != null) g.still(c);
        }
    }

    private final class Hand extends View {
        private final Gauge g;
        private final float x, y;
        private long last;
        private final Glide next = new Glide(this);

        Hand(Context c, Gauge g, RectF r) {
            super(c);
            this.g = g;
            x = r.left;
            y = r.top;
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            long t = android.os.SystemClock.elapsedRealtimeNanos();
            float dt = last == 0L ? 0f : Math.min((t - last) / 1e9f, 0.1f);
            c.scale(Ui.s, Ui.s);
            c.translate(-x, -y);
            if (g.move(c, held ? 0f : dt) && !held) {
                last = t;
                next.in(g.rest());
            } else last = 0L;
        }
    }

    private static final class Line extends View {
        private final Gauge g;
        private final float x, y;

        Line(Context c, Gauge g, RectF r) {
            super(c);
            this.g = g;
            x = r.left;
            y = r.top;
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            c.translate(-x, -y);
            g.line(c);
        }
    }
}
