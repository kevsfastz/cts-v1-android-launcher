package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.FrameLayout;

/** The five colors of the screens, as high as three rows of a list. */
final class ColorPicker extends FrameLayout {
    static final int HIGH = 3;
    private static final float TILE = 168.8f, STEP = 180.8f, TILE_H = 160f, LEFT = 26f, UP = 47f;

    interface Pick {
        void on(Theme th);
    }

    private final Tile[] tiles = new Tile[Theme.ALL.length];
    private final Paint say = Ui.paint(20f, 300, 100, Ink.LINE, Paint.Align.LEFT);

    ColorPicker(Context c, final Pick pick) {
        super(c);
        setWillNotDraw(false);
        for (int i = 0; i < tiles.length; i++) {
            final Theme th = Theme.ALL[i];
            tiles[i] = new Tile(c, th);
            tiles[i].setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    pick.on(th);
                }
            });
            addView(tiles[i], Ui.in(LEFT + i * STEP, UP, TILE, TILE_H));
        }
    }

    /** Another color, or another background. */
    void again() {
        for (Tile t : tiles) t.invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        // taken back: the tiles are drawn on the same canvas
        c.save();
        c.scale(Ui.s, Ui.s);
        c.drawText("Pick a color for the screens and gauges.", LEFT, 31f, say);
        c.restore();
    }

    private static final class Tile extends View {
        private final Theme th;
        private final Paint fill = new Paint(), edge = Ui.stroke(1f, 0x29ffffff), bp = new Paint(Paint.FILTER_BITMAP_FLAG), arc = Ui.stroke(2.4f, Ui.WHITE),
                num = Ui.paint(34f, 200, 118, Ui.WHITE, Paint.Align.CENTER), name = Ui.paint(22f, 300, 100, Ui.TEXT, Paint.Align.CENTER),
                named = Ui.paint(22f, 400, 100, Ui.WHITE, Paint.Align.CENTER), sel = Ui.paint(18f, 400, 100, Ui.WHITE, Paint.Align.CENTER);
        private static final float M = TILE / 2f;
        private final RectF r = new RectF(1f, 1f, TILE - 1f, TILE_H - 1f), oval = new RectF(M - 42f, 52f - 42f, M + 42f, 52f + 42f), all = new RectF(1f, 1f, TILE - 1f, TILE_H - 1f);

        Tile(Context c, Theme th) {
            super(c);
            this.th = th;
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
            boolean on = Theme.cur == th;
            c.drawBitmap(Look.tile(th), null, all, bp);
            fill.setColor(isPressed() ? 0x33ffffff : 0x09ffffff);
            c.drawRect(r, fill);
            edge.setColor(on ? th.acc : 0x29ffffff);
            edge.setStrokeWidth(on ? 2f : 1f);
            c.drawRect(r, edge);
            arc.setColor(Ui.WHITE);
            c.drawArc(oval, 128f, 104f, false, arc);
            arc.setColor(0x66ffffff);
            c.drawArc(oval, -52f, 104f, false, arc);
            arc.setColor(th.acc);
            c.drawArc(oval, 220f, 12f, false, arc);
            c.drawText("64", M, 64f, num);
            c.drawText(th.name, M, 122f, on ? named : name);
            if (!on) return;
            sel.setColor(th.acc);
            c.drawText("Selected", M, 146f, sel);
        }
    }
}
