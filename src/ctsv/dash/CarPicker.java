package ctsv.dash;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.FrameLayout;

/** The year, the line under the car's name and the color: on the Vehicle settings and on the first-start screen. */
final class CarPicker extends FrameLayout {
    static final float W = 944f, H = 232f;
    private static final float TILE = 111f, STEP = 119f, TILE_H = 106f, TILE_Y = 112f;

    interface Host {
        void carChanged(boolean color);

        void editLine();
    }

    private final Host host;
    private final Controls.Form form;
    private final Tile[] tiles = new Tile[CarLook.NAME.length];

    /** full: with the line under the name, which needs the keyboard */
    CarPicker(Context c, Host h, boolean full) {
        super(c);
        host = h;
        form = new Controls.Form(c);
        form.group("Your car");
        String[] years = new String[CarLook.LAST_YEAR - CarLook.FIRST_YEAR + 1];
        for (int i = 0; i < years.length; i++) years[i] = String.valueOf(CarLook.FIRST_YEAR + i);
        form.seg("year", "Year", years);
        if (full) form.value("line", "Under the name", "Edit");
        form.change = new Controls.Form.Change() {
            @Override
            public void on(Controls.Form.Item it, int button) {
                if (it.id.equals("line")) host.editLine();
                else {
                    CarLook.setYear(getContext(), CarLook.FIRST_YEAR + it.value);
                    fill();
                    host.carChanged(false);
                }
            }
        };
        addView(form, Ui.at(0f, 0f, W, 92f));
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
            addView(tiles[i], Ui.at(i * STEP, TILE_Y, TILE, TILE_H));
        }
        fill();
    }

    private void choose(int n) {
        CarLook.setColor(getContext(), n);
        host.carChanged(true);
    }

    void fill() {
        form.set("year", CarLook.year == 0 ? -1 : CarLook.year - CarLook.FIRST_YEAR);
        form.text("line", CarLook.line);
        form.invalidate();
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
        for (Tile t : tiles) t.picture(seen);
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
        private final RectF r = new RectF(0.8f, 0.8f, TILE - 0.8f, TILE_H - 0.8f), to = new RectF(3f, 4f, TILE - 3f, 4f + (TILE - 6f) * 339f / 612f);
        private final Paint edge = Ui.stroke(1f, 0x29ffffff), bp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), fill = new Paint(),
                name = Ui.paint(13f, 300, 100, Ui.SOFT, Paint.Align.CENTER), small = Ui.paint(11f, 300, 104, Ui.DIM, Paint.Align.CENTER);

        Tile(Context c, int color) {
            super(c);
            this.color = color;
            fill.setColor(0x14ffffff);
            setClickable(true);
        }

        void picture(boolean wanted) {
            if (!wanted) pic = null;
            else if (pic == null) {
                try (java.io.InputStream in = getContext().getAssets().open("car/" + (color == 0 ? "black" : CarLook.KEY[color]) + ".webp")) {
                    pic = BitmapFactory.decodeStream(in);
                } catch (Exception e) {
                    Journal.warn("car picture " + CarLook.NAME[color], e);
                }
            }
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            boolean on = CarLook.color == color;
            c.drawRect(r, fill);
            if (pic != null) c.drawBitmap(pic, null, to, bp);
            edge.setColor(on ? Theme.cur.acc : 0x29ffffff);
            edge.setStrokeWidth(on ? 1.6f : 1f);
            c.drawRect(r, edge);
            name.setColor(on ? Ui.WHITE : Ui.SOFT);
            name.setTypeface(Ui.face(on ? 400 : 300, 100));
            int st = CarPack.state(color);
            c.drawText(CarLook.NAME[color], TILE / 2f, TILE_H - (st == CarPack.THERE ? 14f : 21f), name);
            if (st == CarPack.THERE) return;
            small.setColor(st == CarPack.FAILED ? 0xffffa800 : Ui.DIM);
            c.drawText(st == CarPack.LOADING ? CarPack.percent + " %" : st == CarPack.FAILED ? "Failed, tap again" : "Download, " + CarPack.megabytes(color) + " MB",
                    TILE / 2f, TILE_H - 7f, small);
            if (st == CarPack.LOADING) {
                fill.setColor(Theme.cur.acc);
                c.drawRect(1f, TILE_H - 3f, 1f + (TILE - 2f) * CarPack.percent / 100f, TILE_H - 1f, fill);
                fill.setColor(0x14ffffff);
            }
        }
    }
}
