package ctsv.dash;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** The page "Traction": the four modes with what each one means, and what the car does by itself at every start. */
final class TractionPage {
    private static final long LOOK_MS = 200L, RUN_MS = 40L;

    private final LauncherActivity a;
    final LauncherActivity.Page page;
    private final Rows rows;
    private final Seg start;

    TractionPage(final LauncherActivity a) {
        this.a = a;
        page = a.page("Traction");
        rows = new Rows();
        page.v.addView(rows, Ui.at(0f, 0f, 1024f, 440f));
        a.title(page, "Traction");
        View label = a.textAt("When the car starts", 21f, 300, 106, 0xffd5d7da, 40f, 481f, 400f);
        page.v.addView(label);
        start = new Seg(a, 1.44f, AtStart.CHOICE);
        start.sure = AtStart.EVERYTHING_OFF;
        start.pick = new Seg.Pick() {
            @Override
            public void on(int i) {
                AtStart.traction = i;
                AtStart.picks();
                offered = false;
                Prefs.of(a).edit().putInt(Restored.START, i).remove(Restored.ASK).apply();
                Journal.note("at start: traction set to " + AtStart.CHOICE[i]);
            }
        };
        page.v.addView(start, Ui.at(300f, 438f, 684f, Spots.FINGER));
        java.util.Collections.addAll(page.pieces, rows, label, start);
    }

    void open() {
        Traction.disarm();
        Traction.said = "";
        a.go(page);
    }

    /** It comes to the front, from wherever. */
    void shown() {
        start.set(AtStart.traction);
        offered = Prefs.of(a).getBoolean(Restored.ASK, false);
        look();
    }

    /** a restored settings file had "Everything off" at the start */
    private boolean offered;

    /** The page is left, or something else came to the front: the button is let go, and a first tap does not count any more. */
    void left(String why) {
        Traction.left(why);
        start.unsure();
        a.h.removeCallbacks(look);
    }

    void look() {
        look.run();
    }

    private final Runnable look = new Runnable() {
        @Override
        public void run() {
            a.h.removeCallbacks(this);
            if (a.cur != page) return;
            if (a.stopOwed()) Traction.stop("the car has a warning");
            rows.look();
            a.h.postDelayed(this, Traction.armed() >= 0 ? RUN_MS : LOOK_MS);
        }
    };

    private final class Rows extends View implements Spots.Has {
        private static final float X = 40f, W = 944f, Y = 96f, H = 78f, STEP = 86f;

        private final Paint name = Ui.paint(30f, 300, 106, 0, Paint.Align.LEFT), nameOn = Ui.paint(30f, 400, 106, Ui.WHITE, Paint.Align.LEFT),
                means = Ui.paint(20f, 300, 100, 0, Paint.Align.LEFT), now = Ui.paint(24f, 400, 106, Ui.WHITE, Paint.Align.RIGHT),
                again = Ui.paint(26f, 500, 106, Ui.WHITE, Paint.Align.RIGHT), say = Ui.paint(21f, 300, 106, 0xffc9d0d8, Paint.Align.RIGHT),
                fill = new Paint(), edge = Ui.stroke(1f, 0);
        private final boolean[] cannot = new boolean[Traction.NAME.length];
        /** the car's mode as far as it is known, the one that waits for its second tap, the one it is on the way to; -1 = none */
        private int mode = -1, armed = -1, want = -1, pressed = -1;
        private String said = "";

        Rows() {
            super(a);
        }

        void look() {
            boolean demo = Car.demoNow(), other = false;
            int m = demo || CarLink.tractionKnown() ? Car.traction : -1, r = Traction.armed(), w = Traction.want();
            for (int i = 0; i < cannot.length; i++) {
                boolean no = !demo && w < 0 && Traction.not(i) != null;
                other |= no != cannot[i];
                cannot[i] = no;
            }
            String none = demo ? null : Traction.not(Car.TC_ON);
            String s = w == Car.STABILITY_OFF ? "Holding the button for 5 seconds. Stay parked." : w >= 0 ? "Asking the car..."
                    : start.asks() ? "Tap again for everything off at every start."
                    : r >= 0 ? "Tap again to switch to \"" + Traction.NAME[r] + "\"." : !Traction.said.isEmpty() ? Traction.said
                    : offered ? Restored.LINE : none != null && !(none.equals(Traction.UNKNOWN) && !AtStart.said.isEmpty()) ? none : AtStart.said;
            // the time that is left runs along the bottom of the row
            if (m == mode && r == armed && w == want && s.equals(said) && !other && r < 0) return;
            mode = m;
            armed = r;
            want = w;
            said = s;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            float may = 984f - 176f;
            say.setTextSize(21f);
            float is = say.measureText(said);
            if (is > may) say.setTextSize(21f * may / is);
            c.drawText(said, 984f, 48f, say);
            for (int i = 0; i < Traction.NAME.length; i++) {
                boolean now = i == mode && want < 0, waits = i == armed || i == want, dim = cannot[i] && !now && !waits;
                float y = Y + i * STEP;
                if (dim) c.saveLayerAlpha(X, y, X + W, y + H, 102);
                row(c, i, y, now, waits);
                if (dim) c.restore();
            }
        }

        private void row(Canvas c, int i, float y, boolean isNow, boolean waits) {
            int color = i == Car.TC_ON ? Theme.cur.acc : Widgets.ModeTag.COLOR[i];
            fill.setColor(isNow ? Ui.alpha(i == Car.TC_ON ? Theme.cur.glow : color, 0.22f) : waits ? 0x0dffffff : i == pressed ? 0x1affffff : 0x09ffffff);
            c.drawRect(X, y, X + W, y + H, fill);
            float e = isNow ? 2f : waits ? 1.6f : 1f;
            edge.setStrokeWidth(e);
            edge.setColor(isNow ? color : waits ? Theme.cur.acc : 0x2effffff);
            c.drawRect(X + e / 2f, y + e / 2f, X + W - e / 2f, y + H - e / 2f, edge);
            if (isNow) {
                fill.setColor(color);
                c.drawRect(X, y, X + 8f, y + H, fill);
            }
            if (i == armed) {
                fill.setColor(Theme.cur.acc);
                c.drawRect(X, y + H - 4f, X + W * Traction.sureLeft(), y + H, fill);
            }
            name.setColor(waits ? Ui.WHITE : 0xffdfe1e4);
            c.drawText(Traction.NAME[i], X + 30f, y + 34f, isNow ? nameOn : name);
            means.setColor(isNow ? 0xffe9ebed : waits ? 0xffc9cbce : 0xff9da0a4);
            c.drawText(Traction.MEANS[i], X + 30f, y + 61f, means);
            if (isNow) c.drawText("Now", X + W - 28f, y + 47f, now);
            else if (waits) c.drawText(i == armed ? "Tap again" : "Wait...", X + W - 28f, y + 48f, again);
        }

        @Override
        public void spots(Spots to) {
            for (int i = 0; i < Traction.NAME.length; i++) to.add(Traction.NAME[i], X, Y + i * STEP, W, H);
        }

        private int at(MotionEvent e) {
            float x = e.getX() / Ui.s, y = e.getY() / Ui.s - Y;
            int i = (int) Math.floor(y / STEP);
            return x < X || x > X + W || i < 0 || i >= Traction.NAME.length || y - i * STEP > H ? -1 : i;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int was = pressed;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pressed = at(e);
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (pressed >= 0 && at(e) != pressed) pressed = -1;
                    break;
                case MotionEvent.ACTION_UP:
                    pressed = -1;
                    if (was >= 0 && at(e) == was) {
                        Traction.tap(was, Car.demoNow());
                        TractionPage.this.look();
                    }
                    break;
                default:
                    pressed = -1;
            }
            if (pressed != was) invalidate();
            return was >= 0 || pressed >= 0;
        }
    }
}
