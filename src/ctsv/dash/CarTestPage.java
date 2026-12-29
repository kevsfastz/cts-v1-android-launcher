package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.TextView;

import java.util.ArrayList;

/** The page "Car test": a button for everything in CarTest's list, one module at a time, and what the car said to it. */
final class CarTestPage {
    private static final long LOOK_MS = 100L;
    private static final int COLS = 4, ROWS = 4;
    private static final String[] STATE = {"", "sending...", "sent", "the car answered", "no answer", "the car said no", "not sent"};
    private static final int[] COLOR = {0, 0xffc9d0d8, 0xffc9d0d8, 0xff62d08a, 0xffffb03a, 0xffffb03a, 0xffffb03a};

    private final LauncherActivity a;
    final LauncherActivity.Page page;
    private final TextView sub;
    private final Widgets.Pill stop;
    private final Widgets.Pill[] tab = new Widgets.Pill[CarTest.GROUP.length];
    private final Cell[] cell = new Cell[COLS * ROWS];
    private final ArrayList<CarTest.Item> shown = new ArrayList<CarTest.Item>();
    private int group;

    /** One command: its name, and how it went. */
    private static final class Cell extends View {
        CarTest.Item item;
        boolean on;
        private int drawn = -1;
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, 0x33ffffff), name = Ui.paint(18f, 340, 100, 0xfff2f3f4, Paint.Align.LEFT),
                said = Ui.paint(15f, 380, 104, 0xffffffff, Paint.Align.LEFT);
        private final RectF r = new RectF();

        Cell(Context c) {
            super(c);
        }

        void show(CarTest.Item i, boolean isOn) {
            if (i == item && isOn == on && drawn == i.state) return;
            item = i;
            on = isOn;
            drawn = i.state;
            invalidate();
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (item == null) return;
            c.scale(Ui.s, Ui.s);
            float w = getWidth() / Ui.s, h = getHeight() / Ui.s;
            r.set(0.5f, 0.5f, w - 0.5f, h - 0.5f);
            bg.setColor(on ? Ui.alpha(Theme.cur.glow, 0.28f) : isPressed() ? 0x24ffffff : 0x0dffffff);
            edge.setColor(on ? Theme.cur.acc : 0x33ffffff);
            c.drawRoundRect(r, 14f, 14f, bg);
            c.drawRoundRect(r, 14f, 14f, edge);
            name.setTextSize(18f);
            float is = name.measureText(item.name), may = w - 26f;
            if (is > may) name.setTextSize(18f * may / is);
            boolean quiet = item.state == CarTest.NEW;
            c.drawText(item.name, 13f, quiet ? h / 2f + 6f : 31f, name);
            if (quiet) return;
            said.setColor(COLOR[item.state]);
            c.drawText(STATE[item.state], 13f, 54f, said);
        }
    }

    CarTestPage(LauncherActivity a) {
        this.a = a;
        page = a.page("Car test");
        a.title(page, "Car test");
        sub = a.sub(page, "");
        stop = a.tab(page, "Stop", 828f, 156f, new Runnable() {
            @Override
            public void run() {
                CarTest.stop("");
                fill();
            }
        });
        for (int i = 0; i < tab.length; i++) {
            final int g = i;
            tab[i] = a.pillIn(page.v, page.pieces, CarTest.GROUP[i][0], 40f + (i % 6) * 158.4f, 102f + (i / 6) * 46f, 152f, 38f, new Runnable() {
                @Override
                public void run() {
                    pick(g);
                }
            });
        }
        for (int i = 0; i < cell.length; i++) {
            final Cell v = new Cell(a);
            v.setClickable(true);
            v.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (v.item != null) tap(v.item);
                }
            });
            cell[i] = v;
            page.v.addView(v, Ui.at(40f + (i % COLS) * 238f, 202f + (i / COLS) * 77f, 230f, 69f));
            page.pieces.add(v);
        }
        pick(0);
    }

    private void pick(int g) {
        // what is still on belongs to the page that goes
        CarTest.stop("");
        CarTest.said = "";
        group = g;
        shown.clear();
        for (CarTest.Item i : CarTest.ITEMS) if (i.group == g) shown.add(i);
        for (int i = 0; i < tab.length; i++) tab[i].set(CarTest.GROUP[i][0], i == g);
        for (int i = 0; i < cell.length; i++) cell[i].setVisibility(i < shown.size() ? View.VISIBLE : View.INVISIBLE);
        fill();
    }

    private void tap(CarTest.Item i) {
        if (Car.demoNow()) {
            CarTest.said = "";
            i.state = CarTest.NOT_SENT;
        } else if (HeadUnit.reversing()) CarTest.stop("the car is in reverse");
        else CarTest.tap(i);
        fill();
    }

    void open() {
        for (CarTest.Item i : CarTest.ITEMS) i.state = CarTest.NEW;
        CarTest.said = "";
        a.go(page);
    }

    /** The page is left, or something else came to the front: the car gets everything back. */
    void left(String why) {
        CarTest.stop(why);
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
            if (CarTest.now() != null && (HeadUnit.reversing() || a.stopOwed())) CarTest.stop(HeadUnit.reversing() ? "the car is in reverse" : "the car has a warning");
            fill();
            a.h.postDelayed(this, LOOK_MS);
        }
    };

    private void fill() {
        CarTest.Item now = CarTest.now();
        for (int i = 0; i < shown.size(); i++) cell[i].show(shown.get(i), shown.get(i) == now);
        String no = Car.demoNow() ? "Demo data is on: nothing goes to the car." : now != null ? null : CarTest.not();
        String s = !CarTest.said.isEmpty() ? CarTest.said : no != null ? no
                : CarTest.GROUP[group][1] + (now != null ? ". On now, off again by itself." : ". Tap one, it goes off again by itself.");
        if (!s.contentEquals(sub.getText())) sub.setText(s);
        if (stop.on != (now != null)) stop.set("Stop", now != null);
    }
}
