package ctsv.dash;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.FrameLayout;

/** The color, the year and the line under the car's name, as rows of a list: on the Vehicle settings and on the first-start screen. */
final class CarPicker extends FrameLayout {
    /** the colors stand in two lines of four, as high as three rows */
    static final int HIGH = 3;
    private static final float TILE = 215.5f, STEP = 225.5f, TILE_H = 96f, STEP_H = 102f, LEFT = 26f, UP = 9f;

    interface Host {
        void carChanged(boolean color);

        void editLine();
    }

    private final Host host;
    private final Rows list;
    private final Tile[] tiles = new Tile[CarLook.NAME.length];

    /** Puts its rows at the end of the list. full: with the line under the name, which needs the keyboard, and the color first */
    CarPicker(Context c, Host h, Rows list, boolean full) {
        super(c);
        host = h;
        this.list = list;
        if (!full) year();
        list.block("cars", this, HIGH);
        if (full) {
            year();
            list.value("line", "Under the name", "Edit");
        }
        for (int i = 0; i < tiles.length; i++) {
            final int n = i;
            tiles[i] = new Tile(c, i);
            tiles[i].setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (CarLook.color == n || CarPack.busy()) return;
                    if (CarLook.have(n)) choose(n);
                    else CarPack.get(getContext().getApplicationContext(), n, new Runnable() {
                        @Override
                        public void run() {
                            choose(n);
                        }
                    });
                }
            });
            addView(tiles[i], Ui.in(LEFT + i % 4 * STEP, UP + i / 4 * STEP_H, TILE, TILE_H));
        }
        fill();
    }

    private void year() {
        String[] years = new String[CarLook.LAST_YEAR - CarLook.FIRST_YEAR + 2];
        years[0] = "Automatic";
        for (int i = 1; i < years.length; i++) years[i] = String.valueOf(CarLook.FIRST_YEAR + i - 1);
        list.seg("year", "Year", years);
    }

    /** A tap on one of its rows; false when the row is not its own. */
    boolean touched(Rows.Item it) {
        if (it.id.equals("line")) host.editLine();
        else if (it.id.equals("year")) {
            if (it.value == 0) CarLook.automatic(getContext());
            else CarLook.setYear(getContext(), CarLook.FIRST_YEAR + it.value - 1);
            fill();
            host.carChanged(false);
        } else return false;
        return true;
    }

    private void choose(int n) {
        CarLook.setColor(getContext(), n);
        host.carChanged(true);
    }

    void fill() {
        list.set("year", ThisCar.automatic() ? 0 : CarLook.year - CarLook.FIRST_YEAR + 1);
        // what the car says itself: a year that was picked wrong is seen here
        list.sub("year", ThisCar.why(), ThisCar.disagrees() ? Ui.AMBER : 0);
        list.text("line", CarLook.line);
        for (Tile t : tiles) t.invalidate();
    }

    /** The small pictures are only kept while they can be seen. */
    @Override
    protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        if (tiles[0] == null) return;
        boolean seen = isShown();
        // the picker that can be seen is the one that hears about a download
        if (seen) CarPack.onChange = redraw;
        else if (CarPack.onChange == redraw) CarPack.onChange = null;
        pictures(seen);
    }

    private boolean wanted;
    /** counts how often they were wanted or not: whoever still reads for an earlier time stops, and what it has read goes nowhere */
    private volatile int turn;

    /** They are read beside the screen, and no larger than they are drawn. */
    private void pictures(boolean seen) {
        if (seen == wanted) return;
        wanted = seen;
        final int mine = ++turn;
        if (!seen) {
            for (Tile t : tiles) t.pic = null;
            return;
        }
        final Context c = getContext().getApplicationContext();
        final Handler h = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = Ui.s > 1.35f ? 2 : 4;
                for (int i = 0; i < tiles.length && mine == turn; i++) {
                    final Tile t = tiles[i];
                    try (java.io.InputStream in = c.getAssets().open("car/" + (i == 0 ? "black" : CarLook.KEY[i]) + ".webp")) {
                        final Bitmap b = BitmapFactory.decodeStream(in, null, o);
                        h.post(new Runnable() {
                            @Override
                            public void run() {
                                if (mine != turn) return;
                                t.pic = b;
                                t.invalidate();
                            }
                        });
                    } catch (Exception e) {
                        Journal.warn("car picture " + CarLook.NAME[i], e);
                    }
                }
            }
        }, "cars").start();
    }

    private final Runnable redraw = new Runnable() {
        @Override
        public void run() {
            for (Tile t : tiles) t.invalidate();
        }
    };

    private static final class Tile extends View {
        private final int color;
        private Bitmap pic;
        private final String line1, line2;
        // the pictures are empty in their upper quarter and at their left edge
        private final RectF r = new RectF(1f, 1f, TILE - 1f, TILE_H - 1f), to = new RectF(TILE - 117f, -3f, TILE - 5f, 59f);
        private final Paint edge = Ui.stroke(1f, 0x29ffffff), bp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), fill = new Paint(),
                name = Ui.paint(21f, 300, 100, Ui.TEXT, Paint.Align.LEFT), named = Ui.paint(21f, 400, 100, Ui.WHITE, Paint.Align.LEFT), small = Ui.paint(20f, 300, 100, Ink.LINE, Paint.Align.LEFT);

        Tile(Context c, int color) {
            super(c);
            this.color = color;
            String n = CarLook.NAME[color];
            int cut = n.length() > 8 ? n.indexOf(' ') : -1;
            line1 = cut < 0 ? n : n.substring(0, cut);
            line2 = cut < 0 ? "" : n.substring(cut + 1);
            setClickable(true);
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            boolean on = CarLook.color == color;
            fill.setColor(on ? Ui.alpha(Theme.cur.glow, 0.22f) : isPressed() ? 0x33ffffff : 0x14ffffff);
            c.drawRect(r, fill);
            if (pic != null) c.drawBitmap(pic, null, to, bp);
            edge.setColor(on ? Theme.cur.acc : 0x29ffffff);
            edge.setStrokeWidth(on ? 2f : 1f);
            c.drawRect(r, edge);
            Paint p = on ? named : name;
            c.drawText(line1, 13f, 27.8f, p);
            c.drawText(line2, 13f, 52.8f, p);
            int st = CarPack.state(color);
            if (st == CarPack.THERE) return;
            small.setColor(st == CarPack.FAILED ? Ui.AMBER : Ink.LINE);
            c.drawText(st == CarPack.LOADING ? CarPack.percent + "%" : st == CarPack.FAILED ? "Failed, tap again" : "Download, " + CarPack.megabytes(color) + " MB", 13f, 83f, small);
            if (st != CarPack.LOADING) return;
            fill.setColor(Theme.cur.acc);
            c.drawRect(1f, TILE_H - 5f, 1f + (TILE - 2f) * CarPack.percent / 100f, TILE_H - 1f, fill);
        }
    }
}
