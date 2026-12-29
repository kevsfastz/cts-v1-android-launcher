package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Track: the engine speed as large as it goes, five readings, and the shift light in the style the driver picked. The light lies under
 * the readings and follows the newest engine speed, with nothing in between that would make it late.
 */
final class TrackPage extends GaugeContent {
    private static final float TOP = 7000f;
    private final GaugePage g;
    private final int style = ShiftLight.style;
    private final Glow glow = new Glow(ShiftLight.color());
    private final ShiftLight light = new ShiftLight();
    private final Trouble trouble = new Trouble();
    private final TrackRun run = new TrackRun();
    /** oil pressure, oil temperature, coolant, transmission, knock; null = this car has none */
    private final GaugeValue[] five;
    private final double[] x;
    private final GaugeValue rpm;
    private double revs = Double.NaN;
    private boolean waits, summary;

    private final View lamp, still, bar, number;
    private final Box[] box;
    private final TroubleView over;
    private final Summary sum;

    TrackPage(Context c, GaugePage g, GaugePages.Page p) {
        super(c, p);
        this.g = g;
        GaugeValues all = g.values();
        rpm = all.find(GaugeValue.RPM);
        GaugeValue oilTemp = all.find(GaugeValue.OIL_TEMP);
        // the engine of 2004 and 2005 does not know its oil temperature
        five = new GaugeValue[]{all.find(GaugeValue.OIL), oilTemp != null ? oilTemp : all.find("intake"), all.find(GaugeValue.COOLANT), all.find(GaugeValue.TRANS), all.find(GaugeValue.KNOCK)};
        x = new double[five.length];
        Arrays.fill(x, Double.NaN);
        lamp = new Lamp(c);
        still = new Still(c);
        bar = new Bar(c);
        number = new Number(c);
        addView(new GaugeGround(c, g.a.back, GaugeFace.of(p.look())), Ui.full());
        addView(lamp, Ui.full());
        addView(still, Ui.full());
        addView(bar, style == ShiftLight.RING ? Ui.at(512f - 210f, 300f - 210f, 420f, 420f) : Ui.at(30f, 60f, 964f, 90f));
        addView(number, style == ShiftLight.RING ? Ui.at(372f, 220f, 280f, 146f) : Ui.at(150f, 190f, 724f, 200f));
        box = new Box[five.length];
        for (int i = 0; i < five.length; i++) {
            if (five[i] == null) continue;
            box[i] = new Box(c, i);
            float[] r = spot(i);
            addView(box[i], Ui.at(r[0], r[1], r[2], r[3]));
        }
        over = new TroubleView(c, five);
        over.setVisibility(INVISIBLE);
        addView(over, Ui.full());
        sum = new Summary(c);
        sum.setVisibility(INVISIBLE);
        addView(sum, Ui.full());
    }

    /** where a reading stands, and what a tap on it hits */
    private float[] spot(int i) {
        if (style != ShiftLight.RING) return new float[]{40f + 191f * i, 398f, 180f, 106f};
        return i == 4 ? new float[]{422f, 376f, 180f, 50f} : new float[]{i < 2 ? 30f : 754f, i % 2 == 0 ? 174f : 324f, 240f, 116f};
    }

    @Override
    Collection<GaugeValue> values() {
        List<GaugeValue> l = new ArrayList<GaugeValue>(Arrays.asList(five));
        l.add(rpm);
        return l;
    }

    @Override
    boolean fast() {
        return true;
    }

    // ---------- the readings ----------

    @Override
    void feed(GaugeFeed f, double revs, long now) {
        for (int i = 0; i < five.length; i++) {
            x[i] = f.now(five[i], now);
            if (five[i] != null) GaugePast.of(five[i].id).heard(x[i], now);
        }
        GaugePast.of(GaugeValue.RPM).heard(revs, now);
        if (playing >= 0) {
            for (Box b : box) if (b != null) b.look();
            return;
        }
        all[TrackRun.RPM] = revs;
        all[TrackRun.OIL] = x[0];
        all[TrackRun.KNOCK] = x[4];
        all[TrackRun.OIL_TEMP] = five[1] != null && five[1].id.equals(GaugeValue.OIL_TEMP) ? x[1] : Double.NaN;
        all[TrackRun.COOLANT] = x[2];
        all[TrackRun.TRANS] = x[3];
        for (int i = 0; i < 6; i++) {
            GaugeValue v = of(i);
            lev[i] = v == null ? 0 : GaugeScale.level(v, null, all[i], revs);
        }
        run.started(GaugePast.started(), GaugePast.rested());
        run.heard(all, lev, Car.speedNow(), now);
        boolean w = ShiftLight.waits(all[TrackRun.OIL_TEMP], x[2]);
        if (w != waits) {
            waits = w;
            line();
        }
        if (!held) set(revs, now);
        // the last number of a quick change waits for the next look
        ((Number) number).look(now);
        for (Box b : box) if (b != null) b.look();
        GaugeValue was = trouble.what;
        trouble.look(five, x, revs, now);
        if (trouble.what != was) scene();
        over.look(trouble, five, x, revs);
        // while something is in the red that stays in front
        summary(run.over() && trouble.what == null);
        // it hangs on more than the engine speed: warm now, a warning, the summary, or a look ahead that did not come true
        light(revs, now);
        if (summary) sum.look();
    }

    private final double[] all = new double[6];
    private final int[] lev = new int[6];

    /** The values of the summary, in its order; null = this car has none. */
    private GaugeValue of(int i) {
        return i == TrackRun.RPM ? rpm : i == TrackRun.OIL ? five[0] : i == TrackRun.KNOCK ? five[4] : i == TrackRun.COOLANT ? five[2] : i == TrackRun.TRANS ? five[3]
                : five[1] != null && five[1].id.equals(GaugeValue.OIL_TEMP) ? five[1] : null;
    }

    /** A reading of the engine speed the moment it comes. at: when it came */
    @Override
    void rpm(double revs, long at) {
        if (playing >= 0 || held) return;
        heard(revs, at);
        if (Double.isNaN(revs)) {
            // the question failed: what the car says by itself counts, and there is nothing to look ahead with
            set(g.feed.now(rpm, SystemClock.elapsedRealtime()), SystemClock.elapsedRealtime());
            return;
        }
        g.feed.near(climb.climbs(at) && revs > ShiftLight.at - Lane.BEFORE_RPM, at);
        set(revs, SystemClock.elapsedRealtime());
        if (climb.climbs(at) && !ahead) {
            ahead = true;
            postOnAnimation(goes);
        }
    }

    @Override
    void heard(double revs, long at) {
        climb.body(Tech2.year() < 2006);
        climb.heard(revs, at);
        // the highest one may come and go between two looks at the whole page
        run.rpm(revs, GaugeScale.level(rpm, null, revs, revs));
    }

    private final Climb climb = new Climb();
    /** the light goes on with every picture, also between two readings */
    private boolean ahead;

    private final Runnable goes = new Runnable() {
        @Override
        public void run() {
            ahead = false;
            long now = SystemClock.elapsedRealtime();
            if (!isShown() || held || playing >= 0 || !climb.climbs(now)) return;
            light(revs, now);
            // once it is lit it goes on by itself
            if (light.now()) return;
            ahead = true;
            postOnAnimation(this);
        }
    };

    /** The light follows what the engine speed is when the picture stands on the glass, see Climb; everything else shows the reading. */
    private void light(double revs, long now) {
        boolean on = light.now();
        float was = light.grown();
        light.rpm(playing >= 0 || stands() ? revs : climb.now(revs, now), revs, now, playing < 0 && (waits || trouble.what != null || summary));
        // dark before and dark now: the whole page need not be drawn for that
        if (was != light.grown() || on != light.now()) {
            lamp.invalidate();
            if (style != ShiftLight.EDGES) bar.invalidate();
        }
        if (on != light.now()) number.invalidate();
    }

    /** Revved up while the car stands: no gear is in, so there is nothing to be in time for. */
    private static boolean stands() {
        return Car.speedNow() < 3f;
    }

    private void set(double revs, long now) {
        if (revs == this.revs) return;
        this.revs = revs;
        light(revs, now);
        bar.invalidate();
        ((Number) number).look(now);
    }

    /** In trouble the page itself steps back. */
    private void scene() {
        boolean bad = trouble.what != null && !summary, big = bad && over.look == Trouble.BIG;
        over.setVisibility(bad ? VISIBLE : INVISIBLE);
        for (View v : new View[]{still, number}) v.setVisibility(big || summary ? INVISIBLE : VISIBLE);
        barSeen();
        for (Box b : box) if (b != null) b.setVisibility(big || summary ? INVISIBLE : VISIBLE);
        lamp.setVisibility(bad || summary ? INVISIBLE : VISIBLE);
        g.dim(this, bad && over.look == Trouble.CARD);
        if (bad) over.come();
        sum.setVisibility(summary ? VISIBLE : INVISIBLE);
    }

    private void summary(boolean is) {
        if (is == summary) return;
        summary = is;
        scene();
        g.button(this, is ? "New run" : null, new Runnable() {
            @Override
            public void run() {
                run.again();
                summary(false);
            }
        });
    }

    @Override
    View still() {
        return still;
    }

    @Override
    void shown(boolean grow) {
        keep(true);
        glow.ready(style);
        over.ready();
        if (grow) run.again();
        trouble.quiet();
        summary = false;
        scene();
        g.button(this, null, null);
        revs = Double.NaN;
        climb.forget();
        // the light of the last time does not come back
        light.rpm(Double.NaN, SystemClock.elapsedRealtime(), true);
        lamp.invalidate();
    }

    @Override
    void hidden() {
        glow.free();
        over.free();
        stopPlaying();
        g.button(this, null, null);
        g.dim(this, false);
    }

    @Override
    void hold(boolean on) {
        held = on;
    }

    private boolean held;

    @Override
    boolean busy() {
        return light.grown() > 0f || trouble.what != null || playing >= 0;
    }

    /** Held still by a finger, and now something comes that must not wait: the light, or a reading in the red. */
    @Override
    boolean alarm(GaugeFeed f, double revs, long now) {
        double oilTemp = five[1] != null && five[1].id.equals(GaugeValue.OIL_TEMP) ? f.now(five[1], now) : Double.NaN;
        if (revs > ShiftLight.at - ShiftLight.LEAD && !ShiftLight.waits(oilTemp, f.now(five[2], now))) return true;
        for (GaugeValue v : five) if (v != null && GaugeScale.level(v, null, f.now(v, now), revs) == 2) return true;
        return false;
    }

    @Override
    boolean trouble() {
        return trouble.what != null && !summary;
    }

    /** what stands where the light bar is: why there is nothing to see, or that the light is off while the engine is cold */
    private String line;

    @Override
    boolean why(String s) {
        if (s == null ? why == null : s.equals(why)) return true;
        why = s;
        line();
        return true;
    }

    private String why;

    private void line() {
        String s = why != null ? why : waits ? "Shift light is off until the engine is warm" : null;
        if (s == null ? line == null : s.equals(line)) return;
        line = s;
        still.invalidate();
        barSeen();
    }

    /** The bar steps back for a large warning, for the summary, and for the line that stands in its place. */
    private void barSeen() {
        boolean big = trouble.what != null && !summary && over.look == Trouble.BIG;
        bar.setVisibility(big || summary || line != null && style != ShiftLight.RING ? INVISIBLE : VISIBLE);
    }

    @Override
    int level() {
        int l = 0;
        for (int i = 0; i < five.length; i++) if (five[i] != null) l = Math.max(l, GaugeScale.level(five[i], null, x[i], revs));
        return l;
    }

    @Override
    void tap(float px, float py) {
        if (summary || trouble.what != null) return;
        for (int i = 0; i < five.length; i++) {
            float[] r = spot(i);
            r = Spots.finger(r[0], r[1], r[2], r[3]);
            if (five[i] != null && px >= r[0] && px < r[0] + r[2] && py >= r[1] && py < r[1] + r[3]) {
                g.big(p, five, i);
                return;
            }
        }
    }

    // ---------- "Try it" ----------

    private long playing = -1;
    private Runnable played;

    /** The light grows for a second, then three pulses, then back. */
    void play(Runnable then) {
        playing = SystemClock.elapsedRealtime();
        played = then;
        waits = false;
        why = line = null;
        still.invalidate();
        scene();
        post(frame);
    }

    private final Runnable frame = new Runnable() {
        @Override
        public void run() {
            if (playing < 0) return;
            if (!isShown()) {
                // the page was left in the middle of it
                stopPlaying();
                return;
            }
            long now = SystemClock.elapsedRealtime(), t = now - playing;
            set(t < 300 ? ShiftLight.at - ShiftLight.LEAD - 200 : t < 1300 ? ShiftLight.at - ShiftLight.LEAD * (1300 - t) / 1000.0 : ShiftLight.at + 20, now);
            ((Number) number).look(now);
            if (t < 1300 + 780) {
                postOnAnimation(this);
                return;
            }
            Runnable r = played;
            stopPlaying();
            if (r != null) r.run();
        }
    };

    private void stopPlaying() {
        playing = -1;
        played = null;
        removeCallbacks(frame);
    }

    // ---------- the light ----------

    private final class Lamp extends View {
        Lamp(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            float grown = light.grown(), beat = light.beat(SystemClock.elapsedRealtime());
            if (grown <= 0f) return;
            boolean now = light.now();
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            if (style == ShiftLight.EDGES) {
                glow.sides(c, now ? 430f : 80f + 360f * grown, now ? beat : 0.12f + 0.78f * grown, now);
                if (now) glow.ends(c, 240f, 240f, beat, true);
            } else if (style == ShiftLight.BAR) {
                if (now) glow.ends(c, 470f, 220f, beat, false);
                else glow.falling(c, 472f * grown, 97f, 120f + 260f * grown, 0.15f + 0.75f * grown);
            } else {
                glow.ring(c, now ? beat : 0.25f + 0.55f * grown, now ? beat : 0.34f * grown);
                shine(c, now ? 0.55f + 0.45f * beat : 0.45f + 0.4f * grown);
            }
            if (now) postInvalidateOnAnimation();
        }
    }

    /** The shine of the colored part of the ring: a few wide, weak strokes over each other fall off as blurred light does. */
    private void shine(Canvas c, float k) {
        float from = light.now() ? 135f : turn(ShiftLight.at - ShiftLight.LEAD), to = light.now() ? 405f : turn(revs);
        if (!(to > from)) return;
        Paint l = Gauge.pens().line;
        l.setColor(Ui.alpha(glow.color, 0.085f * k));
        oval.set(Glow.RX - Glow.RR, Glow.RY - Glow.RR, Glow.RX + Glow.RR, Glow.RY + Glow.RR);
        for (int i = 0; i < 10; i++) {
            l.setStrokeWidth(70f - 5f * i);
            c.drawArc(oval, from, to - from, false, l);
        }
    }

    // ---------- the rev bar, the light bar or the ring ----------

    private static final RectF oval = new RectF();
    private static SweepGradient white;

    private static float turn(double revs) {
        return 135f + 270f * Ui.clamp((float) revs / TOP, 0f, 1f);
    }

    private final class Bar extends View {
        Bar(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            Gauge.Pens p = Gauge.pens();
            boolean known = !Double.isNaN(revs);
            if (style == ShiftLight.EDGES) {
                c.translate(-30f, -60f);
                float from = x(ShiftLight.at - ShiftLight.LEAD), at = x(revs), s = x(ShiftLight.at);
                if (known) {
                    p.bar(c, 40f, 92f, Math.min(at, from) - 40f, 40f, Ui.WHITE);
                    if (at > from) p.bar(c, from, 92f, Math.min(at, s) - from, 40f, Gauge.mix(glow.color, Ui.WHITE, 0.25f));
                }
                for (int i = 500; i < 7000; i += 500) p.bar(c, x(i) - 1f, 92f, 2f, 40f, Color.BLACK);
                if (known) p.bar(c, at - 1.5f, 86f, 3f, 52f, Ui.WHITE);
                p.bar(c, s - 2f, 84f, 4f, 56f, glow.color);
            } else if (style == ShiftLight.BAR) {
                c.translate(-30f, -60f);
                float reach = 472f * light.grown();
                p.fill.setColor(Gauge.TRACK);
                c.drawRoundRect(40f, 90f, 984f, 104f, 3f, 3f, p.fill);
                if (reach > 1f) {
                    float k = 0.55f + 0.4f * (light.now() ? light.beat(SystemClock.elapsedRealtime()) : light.grown());
                    glow.around(c, 40f, 88f, reach, 18f, k);
                    glow.around(c, 984f - reach, 88f, reach, 18f, k);
                    p.fill.setColor(Gauge.mix(glow.color, Ui.WHITE, 0.36f));
                    c.drawRoundRect(40f, 90f, 40f + reach, 104f, 3f, 3f, p.fill);
                    c.drawRoundRect(984f - reach, 90f, 984f, 104f, 3f, 3f, p.fill);
                    if (!light.now()) {
                        p.bar(c, 37f + reach, 83f, 3f, 28f, Ui.WHITE);
                        p.bar(c, 984f - reach, 83f, 3f, 28f, Ui.WHITE);
                    }
                }
                p.bar(c, 511f, 83f, 2f, 6f, Gauge.MARK);
                p.bar(c, 511f, 105f, 2f, 6f, Gauge.MARK);
                if (light.now()) postInvalidateOnAnimation();
            } else ring(c, p, known);
        }

        private float x(double revs) {
            return 40f + 944f * Ui.clamp((float) revs / TOP, 0f, 1f);
        }

        private void ring(Canvas c, Gauge.Pens p, boolean known) {
            c.translate(210f, 210f);
            float lead = turn(ShiftLight.at - ShiftLight.LEAD), at = turn(known ? revs : 0), r = Glow.RR;
            int lit = Gauge.mix(glow.color, Ui.WHITE, 0.28f);
            boolean now = light.now(), grows = light.grown() > 0f;
            oval.set(-r, -r, r, r);
            p.round.setStrokeWidth(13f);
            if (now) {
                p.round.setColor(lit);
                c.drawArc(oval, 135f, 270f, false, p.round);
                postInvalidateOnAnimation();
            } else if (known) {
                if (white == null) white = new SweepGradient(0f, 0f, new int[]{0x29ffffff, Ui.WHITE, Ui.WHITE, 0x29ffffff}, new float[]{0f, 0.52f, 0.9f, 0.95f});
                float w = Math.min(at, lead) - 135f;
                c.save();
                c.rotate(135f);
                p.round.setColor(Ui.WHITE);
                p.round.setShader(white);
                if (w > 0.5f) c.drawArc(oval, 0f, w, false, p.round);
                p.round.setShader(null);
                c.restore();
                if (grows) {
                    p.line.setStrokeWidth(13f);
                    p.line.setColor(lit);
                    c.drawArc(oval, lead, at - lead, false, p.line);
                }
                c.save();
                c.rotate(at);
                Gauge.tip(c, p, r, 0f, 10f, grows ? lit : Ui.WHITE);
                c.restore();
            }
        }
    }

    // ---------- the large number ----------

    private final class Number extends View {
        private final Paint n = Ui.paint(style == ShiftLight.RING ? 96f : 164f, 200, 118, Ui.WHITE, Paint.Align.CENTER), word = Ui.paint(22f, 600, 100, glow.color, Paint.Align.CENTER);
        private final char[] text = new char[16];
        private int letters;
        private long of = Long.MIN_VALUE + 1, at;

        Number(Context c) {
            super(c);
            word.setLetterSpacing(0.3f);
        }

        /** Another number, but not more than ten times a second: nobody reads faster. */
        void look(long now) {
            if (rpm == null || rpm.step(revs) == of || now - at < 95 && !Double.isNaN(revs)) return;
            of = rpm.step(revs);
            at = now;
            letters = rpm.write(revs, text);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            boolean ring = style == ShiftLight.RING, now = light.now();
            float m = getWidth() / Ui.s / 2f, y = ring ? 132f : 22f;
            c.drawText(text, 0, letters, m, ring ? 94f : 156f, n);
            if (now) c.drawText("SHIFT", m, y, word);
            else Gauge.pens().caps(c, "RPM", m, y, 18f, Gauge.LABEL, Paint.Align.CENTER);
        }
    }

    // ---------- one of the five readings ----------

    private final class Box extends View {
        private final int i;
        private final GaugeValue v;
        private final char[] text = new char[16];
        private final String unit;
        private final float unitWide;
        private int letters, col;
        private long of = Long.MIN_VALUE + 1;
        private float wide;
        private final Paint n;

        Box(Context c, int i) {
            super(c);
            this.i = i;
            v = five[i];
            n = Ui.paint(style != ShiftLight.RING ? 54f : i == 4 ? 34f : 76f, 250, 118, Ui.WHITE, Paint.Align.LEFT);
            unit = v.unit();
            unitWide = Gauge.pens().capsWide(unit, 18f);
        }

        void look() {
            int k = Car.tone(GaugeScale.level(v, null, x[i], revs), waits && v.id.equals(GaugeValue.OIL_TEMP) ? GaugeFace.WARM.accent() : Ui.WHITE);
            long s = v.step(x[i]);
            if (s == of && k == col) return;
            of = s;
            col = k;
            letters = v.write(x[i], text);
            wide = n.measureText(text, 0, letters);
            invalidate();
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            boolean ring = style == ShiftLight.RING;
            float w = getWidth() / Ui.s, gap = unit.isEmpty() ? 0f : ring ? 10f : 8f, left = (w - wide - gap - unitWide) / 2f, y = !ring ? 86f : 100f;
            n.setColor(col);
            if (ring && i == 4) {
                // knock stands beside its name, both in the middle together
                float name = Gauge.pens().capsWide(v.face, 18f), all = name + 12f + wide;
                Gauge.pens().caps(c, v.face, (w - all) / 2f, 34f, 18f, Gauge.LABEL, Paint.Align.LEFT);
                c.drawText(text, 0, letters, (w - all) / 2f + name + 12f, 37f, n);
                return;
            }
            c.drawText(text, 0, letters, left, y, n);
            if (gap > 0f) Gauge.pens().caps(c, unit, left + wide + gap, y, 18f, Gauge.LABEL, Paint.Align.LEFT);
        }
    }

    // ---------- what never moves ----------

    private final class Still extends View {
        private final Paint tight = Ui.paint(18f, 400, 100, Gauge.LABEL, Paint.Align.CENTER), says = Ui.paint(21f, 400, 106, Ui.WHITE, Paint.Align.LEFT);

        Still(Context c) {
            super(c);
            tight.setLetterSpacing(0.14f);
        }

        @Override
        protected void onDraw(Canvas c) {
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            Gauge.Pens p = Gauge.pens();
            if (style == ShiftLight.RING) ring(c, p);
            else {
                if (style == ShiftLight.EDGES && line == null) scale(c, p);
                for (int i = 0; i < five.length; i++) {
                    if (five[i] == null) continue;
                    float x = 40f + 191f * i;
                    // a dark plate first, so it reads when the light is behind it
                    p.bar(c, x, 398f, 180f, 106f, 0x8c000000);
                    p.bar(c, x, 398f, 180f, 106f, 0x0bffffff);
                    p.line.setStrokeWidth(1f);
                    p.line.setColor(0x33ffffff);
                    c.drawRect(x + 0.5f, 398.5f, x + 179.5f, 503.5f, p.line);
                    c.drawText(five[i].face, x + 90f, 430f, tight);
                }
            }
            if (line == null) return;
            // under the ring, where nothing else stands
            float y = style == ShiftLight.RING ? 472f : 88f;
            p.bar(c, 40f, y, 944f, 40f, Gauge.TRACK);
            p.fill.setColor(why != null ? Ui.WHITE : GaugeFace.WARM.accent());
            c.drawCircle(60f, y + 20f, 7f, p.fill);
            c.drawText(line, 78f, y + 27f, says);
        }

        private void scale(Canvas c, Gauge.Pens p) {
            float k = 944f / TOP;
            p.bar(c, 40f, 92f, 944f, 40f, Gauge.TRACK);
            p.bar(c, 40f + (ShiftLight.at - ShiftLight.LEAD) * k, 92f, ShiftLight.LEAD * k, 40f, Gauge.mix(Gauge.TRACK, glow.color, 0.26f));
            p.scale.setTextSize(18f);
            p.scale.setColor(Gauge.LABEL);
            p.scale.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i <= 14; i++) {
                boolean m = i % 2 == 0;
                float x = 40f + 500f * i * k;
                p.bar(c, x - (m ? 1f : 0.5f), 140f, m ? 2f : 1f, m ? 10f : 5f, m ? Gauge.MARK : 0xff4a515a);
                if (m && i > 0) c.drawText(Gauges.num(i / 2), x, 172f, p.scale);
            }
        }

        private void ring(Canvas c, Gauge.Pens p) {
            float r = Glow.RR;
            c.save();
            c.translate(Glow.RX, Glow.RY);
            for (int i = 0; i <= 70; i++) {
                boolean m = i % 10 == 0;
                float a = (float) Math.toRadians(turn(i * 100)), ca = (float) Math.cos(a), sa = (float) Math.sin(a), out = r + (m ? 28f : i % 5 == 0 ? 21f : 19f);
                p.line.setStrokeWidth(m ? 2f : 1f);
                p.line.setColor(m ? Gauge.MARK : 0xff4a515a);
                c.drawLine(ca * (r + 15f), sa * (r + 15f), ca * out, sa * out, p.line);
                if (!m) continue;
                p.scale.setTextSize(18f);
                p.scale.setColor(Gauge.LABEL);
                p.scale.setTextAlign(Paint.Align.CENTER);
                c.drawText(Gauges.num(i / 10), ca * (r + 46f), sa * (r + 46f) + 6.5f, p.scale);
            }
            // the inside stays dark, so the numbers read whatever the light does
            p.fill.setColor(0xd1000000);
            c.drawCircle(0f, 0f, r - 5f, p.fill);
            oval.set(-r, -r, r, r);
            p.round.setStrokeWidth(13f);
            p.round.setColor(Gauge.TRACK);
            c.drawArc(oval, 135f, 270f, false, p.round);
            p.line.setStrokeWidth(13f);
            p.line.setColor(Gauge.mix(Gauge.TRACK, glow.color, 0.25f));
            float a = turn(ShiftLight.at - ShiftLight.LEAD), b = turn(ShiftLight.at);
            c.drawArc(oval, a, b - a, false, p.line);
            double t = Math.toRadians(b);
            p.line.setStrokeWidth(4f);
            p.line.setColor(glow.color);
            c.drawLine((float) Math.cos(t) * (r + 12f), (float) Math.sin(t) * (r + 12f), (float) Math.cos(t) * (r + 32f), (float) Math.sin(t) * (r + 32f), p.line);
            c.restore();
            p.bar(c, 442f, 372f, 140f, 1f, 0x29ffffff);
            for (int i = 0; i < 4; i++) if (five[i] != null) p.caps(c, five[i].face, i < 2 ? 150f : 874f, i % 2 == 0 ? 196f : 346f, 18f, Gauge.LABEL, Paint.Align.CENTER);
        }
    }

    // ---------- after a run ----------

    private final class Summary extends View {
        private final String[] name = {"HIGHEST RPM", "LOWEST OIL PRESSURE", "MOST KNOCK", "HIGHEST OIL TEMP", "HIGHEST COOLANT", "HIGHEST TRANS TEMP"};
        private final Paint n = Ui.paint(92f, 250, 118, Ui.WHITE, Paint.Align.LEFT), sub = Ui.paint(21f, 300, 106, GaugeParts.LINE, Paint.Align.LEFT);

        Summary(Context c) {
            super(c);
        }

        private long drawn;
        private String title = "";
        private final String[] says = new String[6], unit = new String[6];

        void look() {
            // nothing moves here: once is enough
            if (drawn == run.ended) return;
            drawn = run.ended;
            title = run.title();
            for (int i = 0; i < 6; i++) {
                GaugeValue v = of(i);
                says[i] = v == null ? "--" : i == TrackRun.RPM && !Double.isNaN(run.most[i]) ? String.format(java.util.Locale.US, "%,d", Math.round(run.most[i] / 10) * 10) : v.text(run.most[i]);
                unit[i] = v == null ? "" : v.unit();
            }
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            c.drawText(title, 40f, 85.8f, sub);
            Gauge.Pens p = Gauge.pens();
            for (int i = 0; i < 6; i++) {
                float m = 197.33f + 314.67f * (i % 3), y = i < 3 ? 148f : 338f;
                p.caps(c, name[i], m, y, 18f, Gauge.LABEL, Paint.Align.CENTER);
                String t = says[i], u = unit[i];
                if (t == null) continue;
                n.setColor(run.red[i] ? Car.HOT_RED : Ui.WHITE);
                float w = n.measureText(t), all = w + (u.isEmpty() ? 0f : 10f + p.capsWide(u, 18f));
                c.drawText(t, m - all / 2f, y + 92f, n);
                if (!u.isEmpty()) p.caps(c, u, m - all / 2f + w + 10f, y + 92f, 18f, Gauge.LABEL, Paint.Align.LEFT);
            }
            p.bar(c, 40f, 296f, 944f, 1f, 0x1affffff);
        }
    }
}
