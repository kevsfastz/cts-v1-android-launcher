package ctsv.dash;

import android.graphics.Canvas;
import android.view.View;
import android.widget.FrameLayout;

/** On "Car controls", in the place of the car: how long the engine fans shall run, and while they do, what is left of it. */
final class FanPanel {
    static final String FOUR = "Your car stops them after 4 minutes.";

    /** Under the two buttons, before one is tapped. */
    static String line() {
        return "Then pick 1 to " + Fans.most() + " minutes.";
    }

    private static final float X = 500f, W = 484f, MID = X + W / 2f, ROUND = 72f;
    private final LauncherActivity a;
    final FanPick pick;
    final TapBox v;
    private final Sheet body;
    private final Widgets.Pill go;
    private final Widgets.Pill[] quick = new Widgets.Pill[FanPick.BUTTONS];

    FanPanel(LauncherActivity a) {
        this.a = a;
        pick = new FanPick(Prefs.of(a));
        v = new TapBox(a) {
            @Override
            public boolean dispatchTouchEvent(android.view.MotionEvent e) {
                // the windows and the locks beside it are always there
                if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN && e.getX() < Ui.ox + FanPanel.X * Ui.s) return false;
                return super.dispatchTouchEvent(e);
            }
        };
        body = new Sheet(a) {
            @Override
            void draw(Canvas c, float top, float bottom) {
                picture(c);
            }

            @Override
            void tapped(int by) {
                if (!here()) return;
                pick.minutes(pick.minutes + by);
                look();
            }
        };
        v.addView(body, Ui.at(0f, 0f, 1024f, Widgets.Dock.TOP));
        java.util.List<View> none = new java.util.ArrayList<View>();
        for (int i = 0; i < quick.length; i++) {
            final int at = i;
            quick[i] = a.pillIn(v, none, "", X + i * 99f, 296f, 88f, 52f, new Runnable() {
                @Override
                public void run() {
                    if (here() && at < FanPick.quick().length) pick.minutes(FanPick.quick()[at]);
                    look();
                }
            });
            quick[i].big(22f);
        }
        go = a.pillIn(v, none, "Start", X, 366f, W, 72f, new Runnable() {
            @Override
            public void run() {
                if (!here()) return;
                // what the button says counts: the time may have run out right before the tap
                if (go.text.equals("Stop")) pick.stop();
                else pick.start();
                look();
            }
        });
        go.big(24f);
        go.weight(400);
        v.setVisibility(View.GONE);
    }

    /** The page fades away, or another app is in front: what still can be touched does nothing. */
    private boolean here() {
        return a.resumed && a.cur == a.controls.page;
    }

    boolean open() {
        return pick.open != Fans.OFF;
    }

    /** The page has just come up: what stands there now stands there at once. */
    private boolean fresh = true, there;
    private int shown = Fans.OFF;

    void fresh() {
        fresh = true;
    }

    /** It comes and goes like a page of the launcher, and the car the other way around. When something ends with it, at once. */
    private void show(boolean is) {
        if (is == there && !fresh) return;
        boolean soft = !fresh && !cut;
        there = is;
        fresh = cut = false;
        a.carShown(!is, soft);
        v.animate().cancel();
        v.setAlpha(1f);
        v.setScaleX(1f);
        v.setScaleY(1f);
        if (is || !soft) {
            v.setVisibility(is ? View.VISIBLE : View.GONE);
            java.util.ArrayList<View> l = new java.util.ArrayList<View>();
            for (int i = 0; i < v.getChildCount(); i++) l.add(v.getChildAt(i));
            if (is) a.settleViews(l, 120);
            return;
        }
        v.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setStartDelay(0).setDuration(Ui.d(200)).withLayer().withEndAction(new Runnable() {
            @Override
            public void run() {
                v.setVisibility(View.GONE);
            }
        });
    }

    private boolean cut;

    /** The car moves: away with it. */
    void close() {
        cut = open();
        pick.open = Fans.OFF;
    }

    void look() {
        pick.look();
        boolean on = pick.on() != Fans.OFF, ends = pick.ends();
        show(open());
        if (shown != pick.open) v.anew();
        shown = pick.open;
        if (!open()) return;
        int[] may = FanPick.quick();
        for (int i = 0; i < quick.length; i++) {
            // which engine this is may be known only now
            boolean is = i < may.length;
            Deck.Screen.shown(quick[i], !on && is);
            if (!is) continue;
            float w = may.length == 4 ? 112f : 88f, x = X + i * (W - w) / (may.length - 1);
            if (quick[i].getLayoutParams().width != Ui.px(w)) quick[i].setLayoutParams(Ui.at(x, 296f, w, 52f));
            Deck.Screen.word(quick[i], String.valueOf(may[i]), may[i] == pick.minutes);
        }
        if (!go.text.equals(on ? "Stop" : "Start")) go.setLayoutParams(Ui.at(X, on ? 376f : 366f, W, 72f));
        Deck.Screen.word(go, on ? "Stop" : ends ? "Switching off..." : "Start", !on && !ends);
        Deck.Screen.able(go, !ends);
        v.stands();
        body.show(pick.open + " " + pick.runs() + ends + pick.unsaid() + " " + pick.minutes + " " + on + " " + pick.left() / 250 + " " + Fans.said + " " + volts() + Car.level(Car.BATTERY, Car.batteryV));
    }

    /** NaN = the engine runs, then it is charged, or nobody knows. */
    private static float volts() {
        return Car.demoNow() ? 12.1f : CarLink.engineOff() ? Car.batteryV : Float.NaN;
    }

    private void picture(Canvas c) {
        String name = "ENGINE FANS ON " + FanPick.NAME[pick.open].toUpperCase(java.util.Locale.US);
        if (pick.on() == Fans.OFF) {
            Ink.capsMid(c, name + " FOR", MID, 128f, 18f, Ink.LABEL);
            Ink.mid(c, String.valueOf(pick.minutes), MID, 240f, 136f, 200, 118, Ui.WHITE);
            round(c, X + 40f, -1, pick.minutes > Fans.LEAST);
            round(c, X + W - 112f, 1, pick.minutes < Fans.most());
            Ink.capsMid(c, pick.minutes == 1 ? "MINUTE" : "MINUTES", MID, 274f, 18f, Ink.LABEL);
            String line = !Fans.said.isEmpty() ? Fans.said : pick.unsaid() ? "The car has not said that they're off. It lets go by itself after 5 seconds." : Fans.most() < Fans.MOST ? FOUR : !Fans.tried() && !Car.demoNow() ? TestRun.UNTRIED : Care.FANS + " They stop by themselves.";
            float size = Ink.fits(line, 20f, 14f, 300, 100, W);
            Ink.mid(c, Ink.cut(line, size, 300, 100, W), MID, 474f, size, 300, 100, Fans.said.isEmpty() ? Ink.QUIET : Ui.WHITE);
            return;
        }
        Ink.capsMid(c, pick.runs() ? name : "SWITCHING THE FANS ON", MID, 140f, 18f, Ink.LABEL);
        String left = Ink.clock(pick.left());
        Ink.mid(c, left, MID, 272f, 150f, 200, 118, Ui.WHITE);
        Ink.bar(c, X, 294f, W, 6f, pick.share());
        float v = volts();
        if (!Float.isNaN(v)) {
            int level = Limits.level(Limits.BATTERY, v, Double.NaN);
            Ink.caps(c, "BATTERY, ENGINE OFF", X, 344f);
            Ink.capsRight(c, "V", X + W, 346f, Ink.LABEL);
            Ink.right(c, String.format(java.util.Locale.US, "%.1f", v), X + W - Ink.capsWide("V", 18f) - 8f, 346f, 36f, 250, 118, Car.tone(level, Ui.WHITE));
        }
        Ink.mid(c, "They also stop if the battery gets low.", MID, 484f, 20f, 300, 100, Ink.QUIET);
    }

    /** Minus or plus in a circle. */
    private void round(Canvas c, float x, int by, boolean can) {
        boolean down = can && body.spot(x - 6f, 152f, ROUND + 12f, ROUND + 12f, by);
        if (!can) c.saveLayerAlpha(x, 158f, x + ROUND, 158f + ROUND, 82);
        Ink.round(c, x + 0.5f, 158.5f, ROUND - 1f, ROUND - 1f, ROUND / 2f, down ? 0x24ffffff : 0x0dffffff);
        Ink.outline(c, x, 158f, ROUND, ROUND, ROUND / 2f, 1f, 0x33ffffff);
        float cx = x + ROUND / 2f, cy = 158f + ROUND / 2f, k = ROUND * 0.17f;
        Ink.line(c, 2.5f, Ui.TEXT, cx - k, cy, cx + k, cy);
        if (by > 0) Ink.line(c, 2.5f, Ui.TEXT, cx, cy - k, cx, cy + k);
        if (!can) c.restore();
    }
}
