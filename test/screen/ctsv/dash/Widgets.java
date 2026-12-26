package ctsv.dash;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class Widgets {
    interface Tap {
        void on(int i);
    }

    static final class Dock {
        static final float TOP = 517f;
    }

    static final class Pill extends View {
        boolean pale;

        void weight(int w) {
        }

        void pale(boolean is) {
            pale = is;
            invalidate();
        }

        String text;
        boolean on;
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, 0x33ffffff), tp = Ui.paint(15f, 300, 100, Ui.TEXT, Paint.Align.CENTER);
        private final RectF r = new RectF();
        Pill(Context c, String text) {
            super(c);
            this.text = text;
        }
        void set(String t, boolean isOn) {
            text = t;
            on = isOn;
            invalidate();
        }
        void big(float size) {
            tp.setTextSize(size);
            invalidate();
        }
        private android.graphics.Typeface lit;
        /** While it is "on" its word is written that much heavier. */
        void heavy(int weight) {
            lit = Ui.face(weight, 100);
            invalidate();
        }
        @Override public boolean hasOverlappingRendering() {
            return false;
        }
        @Override protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }
        @Override protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            float w = getWidth() / Ui.s, h = getHeight() / Ui.s;
            r.set(0.5f, 0.5f, w - 0.5f, h - 0.5f);
            bg.setColor(on ? Ui.alpha(Theme.cur.glow, 0.28f) : (isPressed() ? 0x24ffffff : 0x0dffffff));
            edge.setColor(on ? Theme.cur.acc : 0x33ffffff);
            tp.setColor(on ? Ui.WHITE : Ui.TEXT);
            if (lit != null) tp.setTypeface(on ? lit : Ui.face(300, 100));
            c.drawRoundRect(r, h / 2f, h / 2f, bg);
            c.drawRoundRect(r, h / 2f, h / 2f, edge);
            c.drawText(text, w / 2f, h / 2f + tp.getTextSize() * 0.347f, tp);
        }
    }
}
