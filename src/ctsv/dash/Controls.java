package ctsv.dash;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;

/** The larger drawn controls: the bus log, the door and driver cards. What is set stands in Rows. */
final class Controls {
    private Controls() {
    }

    /** The list of Rows under the name that add-ons know. */
    static final class Form extends Rows {
        Form(Context c) {
            super(c);
        }
    }

    static final class LogView extends View {
        boolean everything;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private static final float LINE = 21.875f;

        LogView(Context c) {
            super(c);
            p.setTypeface(Typeface.MONOSPACE);
            p.setTextSize(12.5f);
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            int fit = (int) Math.floor(getHeight() / Ui.s / LINE);
            ArrayList<BusLog.Line> show = new ArrayList<BusLog.Line>();
            for (java.util.Iterator<BusLog.Line> it = BusLog.lines.descendingIterator(); it.hasNext() && show.size() < fit; ) {
                BusLog.Line l = it.next();
                if (everything || !l.known) show.add(0, l);
            }
            float gap = p.measureText("   ");
            Paint.FontMetrics fm = p.getFontMetrics();
            for (int i = 0; i < show.size(); i++) {
                BusLog.Line l = show.get(i);
                float y = i * LINE + (LINE - (fm.descent - fm.ascent)) / 2f - fm.ascent, x = 0f;
                p.setColor(0xffaeb1b5);
                c.drawText(l.time, x, y, p);
                x += p.measureText(l.time) + gap;
                p.setColor(Ui.WHITE);
                c.drawText(l.bytes, x, y, p);
                x += p.measureText(l.bytes) + gap;
                p.setColor(0xffaeb1b5);
                c.drawText(l.module, x, y, p);
                x += p.measureText(l.module) + gap;
                p.setColor(l.known ? 0xffaeb1b5 : 0xfff0cf7a);
                c.drawText(l.note, x, y, p);
            }
        }
    }

    static final class OpenCard extends View {
        String title = "", sub = "";

        float glowX, glowY;
        Runnable onOk;
        private Bitmap pic;
        private String picName = "";
        static final float CX = 762f, MID = 290f, TITLE_H = 46f, LINE_H = 26f, BW = 176f, BH = 56f;
        private final Paint card = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, 0x38ffffff), bp = new Paint(Paint.FILTER_BITMAP_FLAG),
                big = Ui.paint(38f, 300, 106, 0xfff0f2f4, Paint.Align.CENTER), sm = Ui.paint(20f, 300, 106, 0xffc4c7cb, Paint.Align.CENTER),
                btn = Ui.paint(22f, 500, 106, 0xff0a0b0c, Paint.Align.CENTER), bfill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF(112f, 70f, 912f, 510f), ok = new RectF();
        private final android.graphics.Path clip = new android.graphics.Path();
        private final ArrayList<String> lines = new ArrayList<String>(), titles = new ArrayList<String>();

        OpenCard(Context c) {
            super(c);
            card.setColor(0xff0a0b0c);
            bfill.setColor(0xffeceef0);
            clip.addRoundRect(r, 8f, 8f, android.graphics.Path.Direction.CW);
        }

        void set(Context c, String name, String title, String sub, float floorX, float floorY) {
            this.title = title;
            this.sub = sub;
            glowX = floorX;
            glowY = floorY;
            String file = CarLook.KEY[CarLook.color] + "/" + name;
            if (!file.equals(picName) || pic == null) {
                drop();
                try (java.io.InputStream in = CarLook.open(c.getAssets(), "open_" + name + ".webp")) {
                    pic = BitmapFactory.decodeStream(in);
                } catch (Exception e) {
                    Journal.warn("open picture " + name, e);
                }
                picName = file;
            }

            titles.clear();
            int cut = title.lastIndexOf(' ');
            if (big.measureText(title) > 280f && cut > 0) {
                titles.add(title.substring(0, cut));
                titles.add(title.substring(cut + 1));
            } else titles.add(title);

            lines.clear();
            String cur = "";
            for (String w : sub.split(", ")) {
                if (w.length() == 0) continue;
                String next = cur.length() == 0 ? w : cur + ", " + w;
                if (sm.measureText(next) > 260f && cur.length() > 0) {
                    lines.add(cur + ",");
                    cur = w;
                } else cur = next;
            }
            if (cur.length() > 0) lines.add(cur);
            invalidate();
        }

        void drop() {
            if (pic != null) pic.recycle();
            pic = null;
        }

        @Override
        protected void onDraw(Canvas c) {
            c.drawColor(0xb8000000);
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            c.save();
            c.clipPath(clip);
            if (pic != null) c.drawBitmap(pic, null, r, bp);
            else c.drawRect(r, card);
            c.restore();
            c.drawRoundRect(r.left + 0.5f, r.top + 0.5f, r.right - 0.5f, r.bottom - 0.5f, 8f, 8f, edge);
            float block = TITLE_H * titles.size() + (lines.isEmpty() ? 0f : lines.size() * LINE_H + 6f) + 26f + BH;
            float y = MID - block / 2f;
            for (String t : titles) {
                c.drawText(t, CX, Ui.base(big, y, TITLE_H), big);
                y += TITLE_H;
            }
            y += 4f;
            for (String l : lines) {
                c.drawText(l, CX, Ui.base(sm, y, LINE_H), sm);
                y += LINE_H;
            }
            if (!lines.isEmpty()) y += 6f;
            y += 22f;
            ok.set(CX - BW / 2f, y, CX + BW / 2f, y + BH);
            c.drawRoundRect(ok, BH / 2f, BH / 2f, bfill);
            Paint.FontMetrics fm = btn.getFontMetrics();
            c.drawText("OK", ok.centerX(), ok.centerY() - (fm.ascent + fm.descent) / 2f, btn);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_UP && onOk != null) {
                float x = (e.getX() - Ui.ox) / Ui.s, y = (e.getY() - Ui.oy) / Ui.s;
                if (x > ok.left - 24f && x < ok.right + 24f && y > ok.top - 20f && y < ok.bottom + 20f) onOk.run();
            }
            return true;
        }
    }

    static final class DriverCard extends View {
        String who = "", name = "";
        private final Paint card = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, 0x38ffffff),
                a = Ui.paint(15f, 300, 106, 0xffb9bcc0, Paint.Align.CENTER), b = Ui.paint(38f, 300, 106, 0xffeceef0, Paint.Align.CENTER),
                d = Ui.paint(14f, 300, 106, 0xffb9bcc0, Paint.Align.CENTER);
        private final RectF r = new RectF(312.5f, 190.5f, 711.5f, 379.5f);

        DriverCard(Context c) {
            super(c);
            card.setColor(0xff0a0b0c);
            a.setLetterSpacing(0.04f);
            b.setLetterSpacing(2f / 38f);
        }

        @Override
        protected void onDraw(Canvas c) {
            c.drawColor(0xb8000000);
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            c.drawRoundRect(r, 6f, 6f, card);
            c.drawRoundRect(r, 6f, 6f, edge);
            c.drawText(who, 512f, Ui.base(a, 235f, 18f), a);
            String t = "Welcome, " + name;
            b.setTextSize(38f);
            if (b.measureText(t) > 372f) b.setTextSize(38f * 372f / b.measureText(t));
            c.drawText(t, 512f + 1f, Ui.base(b, 257f, 45.6f), b);
            c.drawText("Seat, mirrors and sound are set", 512f, Ui.base(d, 318.6f, 16.8f), d);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            return true;
        }
    }
}
