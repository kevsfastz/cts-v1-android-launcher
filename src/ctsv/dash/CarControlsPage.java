package ctsv.dash;

import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/** The page "Car controls": windows, locks, trunk and engine fans next to the car. What may go out and when is up to CarDo and Fans. */
final class CarControlsPage {
    private static final long LOOK_MS = 100L;
    private static final float X = 40f, W = 412f, Y = 98f, ROW = 80f, WINDOWS = 96f;

    private final LauncherActivity a;
    final LauncherActivity.Page page;
    private final TextView sub;
    private final ViewGroup column;
    /** over the whole page while the windows move: any tap stops them */
    private final View stops;
    private final Widgets.Pill[] pill = new Widgets.Pill[CarDo.NAME.length], fan = new Widgets.Pill[3];
    private final FanPanel fans;
    private TextView then;
    private boolean can = true;
    /** with demo data on: the windows that would move now, and until when */
    private int demo = -1;
    private long demoUntil;

    CarControlsPage(LauncherActivity a) {
        this.a = a;
        page = a.page("Car controls");
        a.title(page, "Car controls");
        sub = a.sub(page, "");
        // the page fades its pieces in, up to full: what makes the column pale is one further inside
        android.widget.FrameLayout piece = new android.widget.FrameLayout(a);
        page.v.addView(piece, Ui.at(X, Y, W, 412f));
        page.pieces.add(piece);
        column = new android.widget.FrameLayout(a);
        piece.addView(column, Ui.full());
        float y = 0f;
        if (CarDo.windows()) {
            row("Windows", y + 4f);
            button(CarDo.WINDOWS_DOWN, W - 276f, y + 4f);
            button(CarDo.WINDOWS_UP, W - 132f, y + 4f);
            TextView hint = a.textAt("One tap. Tap again to stop.", 18f, 300, 100, 0xff9da0a4, W - 276f, y + 88f, 276f);
            hint.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            column.addView(Ui.in(hint));
            line(y + WINDOWS - 1f);
            y += WINDOWS;
        }
        row("Doors", y + 8f);
        button(CarDo.LOCK, W - 276f, y + 8f);
        button(CarDo.UNLOCK, W - 132f, y + 8f);
        line(y + ROW - 1f);
        y += ROW;
        row("Trunk", y + 8f);
        button(CarDo.TRUNK, W - 132f, y + 8f);
        line(y + ROW - 1f);
        y += ROW;
        row("Fans", y + 8f);
        fan(Fans.LOW, W - 276f, y + 8f);
        fan(Fans.HIGH, W - 132f, y + 8f);
        then = a.textAt(FanPanel.line(), 18f, 300, 100, 0xff9da0a4, W - 276f, y + 92f, 276f);
        column.addView(Ui.in(then));
        // on a line of its own, whatever else is said: nobody has seen yet which way they go
        if (CarDo.windows() && !CarDo.SEEN) column.addView(Ui.in(a.textAt(CarDo.UNTRIED, 15f, 300, 100, 0xffd5d7da, 0f, y + 126f, W)));
        fans = new FanPanel(a);
        page.v.addView(fans.v, Ui.full());
        stops = new View(a);
        stops.setVisibility(View.GONE);
        stops.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                // at the touch, not when the finger is up again
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    demo = -1;
                    CarDo.halt();
                    look();
                }
                return true;
            }
        });
        page.v.addView(stops, Ui.full());
    }

    private void row(String label, float y) {
        column.addView(Ui.in(a.textAt(label, 24f, 300, 106, 0xffd5d7da, 0f, y + 40f, 136f)));
    }

    private void line(float y) {
        View line = new View(a);
        line.setBackgroundColor(0x1affffff);
        column.addView(line, Ui.in(0f, y, W, 1f));
    }

    private void fan(final int level, float x, float y) {
        fan[level] = Ui.in(a.pillIn(column, new java.util.ArrayList<View>(), FanPick.NAME[level], x, y, 132f, 64f, new Runnable() {
            @Override
            public void run() {
                if (!here()) return;
                if (can) fans.pick.tap(level);
                look();
            }
        }));
        fan[level].big(20f);
    }

    private void button(final int what, float x, float y) {
        final Widgets.Pill p = new Widgets.Pill(a, CarDo.WORD[what]);
        p.big(20f);
        p.setClickable(true);
        p.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!here()) return;
                start(what);
                look();
            }
        });
        column.addView(p, Ui.in(x, y, 132f, 64f));
        pill[what] = p;
    }

    /** While it fades away, or behind another app, a tap on it does nothing: what it began would not be seen, and nothing would end it. */
    private boolean here() {
        return a.resumed && a.cur == page;
    }

    private void start(int what) {
        if (!can) return;
        if (Car.demoNow()) {
            CarDo.said = "Demo data is on: nothing goes to the car.";
            demo = CarDo.moves(what) ? what : -1;
            demoUntil = SystemClock.elapsedRealtime() + CarDo.WINDOWS_MS;
        } else CarDo.start(what);
    }

    void open() {
        CarDo.said = "";
        a.go(page);
    }

    /** The page is left, or something else came to the front: the windows stop. */
    void left(String why) {
        demo = -1;
        CarDo.stop(why);
        // the fans go on: they end with their time, the key or a low battery
        fans.pick.left(why);
        fans.fresh();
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
            if (a.stopOwed()) CarDo.stop("the car has a warning");
            else if (HeadUnit.reversing()) CarDo.stop("the car is in reverse");
            fill();
            a.h.postDelayed(this, LOOK_MS);
        }
    };

    private void fill() {
        if (demo >= 0 && (!Car.demoNow() || Car.moving() || SystemClock.elapsedRealtime() >= demoUntil)) demo = -1;
        int now = demo >= 0 ? demo : CarDo.now();
        String no = Car.demoNow() ? Car.moving() ? CarDo.PARKED : null : now >= 0 ? null : CarDo.not();
        boolean may = no == null;
        if (may != can) {
            can = may;
            column.setAlpha(may ? 1f : 0.32f);
            for (Widgets.Pill p : pill) if (p != null) p.setEnabled(may);
            for (Widgets.Pill p : fan) if (p != null) p.setEnabled(may);
        }
        for (int i = 0; i < pill.length; i++) if (pill[i] != null && pill[i].on != (i == now)) pill[i].set(i == now && CarDo.moves(i) ? "Stop" : CarDo.WORD[i], i == now);
        // what runs can be stopped, also when the car has begun to move
        if (!may && fans.pick.on() == Fans.OFF) fans.close();
        fans.look();
        for (int i = Fans.LOW; i <= Fans.HIGH; i++) Deck.Screen.word(fan[i], FanPick.NAME[i], fans.pick.open == i);
        then.setVisibility(fans.open() ? View.INVISIBLE : View.VISIBLE);
        if (!FanPanel.line().contentEquals(then.getText())) then.setText(FanPanel.line());
        stops.setVisibility(CarDo.moves(now) ? View.VISIBLE : View.GONE);
        String s = no != null ? no : now >= 0 && demo < 0 ? "" : CarDo.said;
        if (s.contentEquals(sub.getText())) return;
        sub.setText(s);
        sub.setTextColor(no != null ? Ui.WHITE : 0xffc9d0d8);
    }
}
