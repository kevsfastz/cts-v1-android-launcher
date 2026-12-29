package ctsv.dash;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

/** "More" for a page: how many gauges it has, which background, and "Back to normal". */
final class LookSheet extends GaugeSheet {
    private final String id;
    private final Pictures looks;

    LookSheet(final GaugePage g, final String id) {
        super(g);
        this.id = id;
        final GaugePages.Page p = g.find(id);
        final boolean ready = GaugeFace.ready(id, 0) != null;
        GaugeParts.Head.in(this, p.name() + ": more", close);
        GaugeParts.pill(a, this, "Done", 18f, 868f, 21f, 116f, 46f, close).set("Done", true);
        if (!ready) {
            GaugeParts.label(this, "How many gauges", 40f, 136f, 300f);
            Seg s = GaugeParts.seg(this, 984f, 128f, 300f, new Seg.Pick() {
                @Override
                public void on(int i) {
                    g.places(g.find(id), SIZE[i]);
                }
            }, "1", "2", "4", "6", "8");
            for (int i = 0; i < SIZE.length; i++) if (SIZE[i] == GaugeSpot.size(p.places.size())) s.set(i);
            GaugeParts.rule(this, 40f, 166f, 944f);
        }
        GaugeParts.label(this, "Background", 40f, 206f, 300f);
        String[] name = new String[6], pic = new String[6];
        for (int i = 0; i < 6; i++) {
            name[i] = GaugeFace.values()[i].name;
            pic[i] = "look_" + GaugeFace.values()[i].key + ".png";
        }
        looks = new Pictures(this, 40f, 222f, 150f, 126f, 158.8f, 132f, 77f, 116f, name, pic, new Widgets.Tap() {
            @Override
            public void on(int i) {
                GaugePages.Page q = g.find(id);
                // the page of 2.2.0 keeps its gauges where they are, whatever it looks like
                q.set(GaugeFace.set(q));
                q.look(GaugeFace.values()[i].key);
                q.touch();
                g.save();
                g.look(q);
            }
        });
        looks.set(GaugeFace.of(p.look()).ordinal());
        GaugeParts.rule(this, 40f, 362f, 944f);
        GaugeParts.label(this, "Back to normal", 40f, 416f, 400f);
        GaugeParts.note(this, ready ? p.name() + " the way it came." : "Four gauges on the background of Main, as a new page starts.", 40f, 448f, 700f);
        GaugeParts.Sure.in(this, "Back to normal", 784f, 394f, 200f, 56f, null, new Runnable() {
            @Override
            public void run() {
                if (ready) g.pages().back(GaugeFace.ready(id, Tech2.year()));
                else {
                    GaugePages.Page q = g.find(id);
                    q.look(GaugeFace.MAIN.key);
                    q.set("");
                    g.places(q, 4);
                }
                g.save();
                g.reopen(LookSheet.this, new LookSheet(g, id));
            }
        });
    }

    static final int[] SIZE = {1, 2, 4, 6, 8};

    @Override
    void shown() {
        g.look(g.find(id));
    }

    /** Tiles with a small ready-made picture and a name in each; one of them is chosen. */
    static final class Pictures extends View implements Spots.Has {
        private final float w, h, step, pw, ph, line;
        private final String[] name;
        private final Bitmap[] pic;
        private final Widgets.Tap tap;
        private int on, down = -1;
        private final RectF r = new RectF();
        private final Paint pen = new Paint(Paint.FILTER_BITMAP_FLAG), off = Ui.paint(20f, 300, 100, 0xffc9cbce, Paint.Align.CENTER), bold = Ui.paint(20f, 400, 100, Ui.WHITE, Paint.Align.CENTER);

        Pictures(ViewGroup to, float x, float y, float w, float h, float step, float pw, float ph, float line, String[] name, String[] files, Widgets.Tap tap) {
            super(to.getContext());
            this.w = w;
            this.h = h;
            this.step = step;
            this.pw = pw;
            this.ph = ph;
            this.line = line;
            this.name = name;
            this.tap = tap;
            pic = new Bitmap[files.length];
            for (int i = 0; i < files.length; i++) pic[i] = Ui.bmp(files[i]);
            to.addView(this, Ui.at(x, y, step * (name.length - 1) + w, h));
        }

        void set(int i) {
            on = i;
            invalidate();
        }

        /** what lies over the pictures in a color of its own: white and clear, one for each */
        private Bitmap[] light;
        private final Paint tint = new Paint(Paint.FILTER_BITMAP_FLAG);

        /** The light in the small pictures of the Track page has the color he picked. */
        void light(int color, String... files) {
            if (light == null) {
                light = new Bitmap[files.length];
                for (int i = 0; i < files.length; i++) light[i] = Ui.bmp(files[i]);
            }
            tint.setColorFilter(new android.graphics.PorterDuffColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            for (int i = 0; i < name.length; i++) {
                float x = step * i, px = x + (w - pw) / 2f;
                if (i == down) Gauge.pens().bar(c, x, 0f, w, h, 0x14ffffff);
                GaugeParts.tile(c, x, 0f, w, h, i == on);
                r.set(px, 8f, px + pw, 8f + ph);
                c.drawBitmap(pic[i], null, r, pen);
                if (light != null) c.drawBitmap(light[i], null, r, tint);
                Paint l = Gauge.pens().line;
                l.setStrokeWidth(1f);
                l.setColor(0x38ffffff);
                c.drawRect(px + 0.5f, 8.5f, px + pw - 0.5f, 7.5f + ph, l);
                c.drawText(name[i], x + w / 2f, line, i == on ? bold : off);
            }
        }

        @Override
        public void spots(Spots to) {
            for (int i = 0; i < name.length; i++) to.add(name[i], step * i, 0f, w, h);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX() / Ui.s;
            int i = (int) Math.floor(x / step);
            if (i < 0 || i >= name.length || x - step * i > w) i = -1;
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                down = i;
                invalidate();
                return i >= 0;
            }
            if (e.getActionMasked() != MotionEvent.ACTION_UP && e.getActionMasked() != MotionEvent.ACTION_CANCEL) return true;
            boolean hit = i >= 0 && i == down && e.getActionMasked() == MotionEvent.ACTION_UP;
            down = -1;
            if (hit && i != on) {
                on = i;
                tap.on(i);
            }
            invalidate();
            return true;
        }
    }
}
