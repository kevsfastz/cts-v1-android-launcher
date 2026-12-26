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

/** The larger drawn controls: settings rows, the warnings list, the bus log, the door and driver cards. */
final class Controls {
    private Controls() {
    }

    static final class Form extends View {
        static final int GROUP = 0, SWITCH = 1, SEG = 2, SLIDER = 3, STEP = 4, VALUE = 5;

        interface Fmt {
            String of(int v);
        }

        interface Change {
            void on(Item it, int button);
        }

        static final class Item {
            int kind;
            String id = "", label = "", text = "";
            String[] choices, buttons;
            int value, min, max;
            Fmt fmt;

            float gap = -1f;
            int color;

            boolean marks;
            float top;

            float[] x0, x1;
        }

        final ArrayList<Item> items = new ArrayList<Item>();
        Change change;
        private final Paint lab = Ui.paint(15f, 300, 106, 0xffd5d7da, Paint.Align.LEFT), val = Ui.paint(17f, 400, 106, Ui.WHITE, Paint.Align.RIGHT),
                grp = Ui.paint(12.5f, 300, 106, 0xff8f9296, Paint.Align.LEFT), seg = Ui.paint(12.5f, 300, 106, 0xffc9cbce, Paint.Align.CENTER),
                btn = Ui.paint(12f, 300, 106, 0xffeceef0, Paint.Align.CENTER), rule = new Paint(), fill = new Paint(Paint.ANTI_ALIAS_FLAG),
                line = Ui.stroke(1f, 0x4dffffff);
        private final Typeface segOn = Ui.face(500, 106), segOff = Ui.face(300, 106);
        private final RectF r = new RectF();
        private final Path clip = new Path();
        private Item held;
        private boolean laid;

        Form(Context c) {
            super(c);
            grp.setLetterSpacing(0.04f);
            rule.setColor(0x1affffff);
        }

        Item add(int kind, String id, String label) {
            Item it = new Item();
            it.kind = kind;
            it.id = id;
            it.label = label;
            items.add(it);
            laid = false;
            return it;
        }

        void clear() {
            items.clear();
            laid = false;
            invalidate();
        }

        Item group(String label) {
            return add(GROUP, "", label);
        }

        Item sw(String id, String label) {
            return add(SWITCH, id, label);
        }

        Item seg(String id, String label, String... choices) {
            Item it = add(SEG, id, label);
            it.choices = choices;
            return it;
        }

        Item slider(String id, String label, int min, int max, Fmt fmt) {
            Item it = add(SLIDER, id, label);
            it.min = min;
            it.max = max;
            it.fmt = fmt;
            return it;
        }

        Item step(String id, String label, String... choices) {
            Item it = add(STEP, id, label);
            it.choices = choices;
            return it;
        }

        Item value(String id, String label, String... buttons) {
            Item it = add(VALUE, id, label);
            it.buttons = buttons;
            return it;
        }

        Item find(String id) {
            for (Item it : items) if (it.id.equals(id)) return it;
            return null;
        }

        void set(String id, int v) {
            Item it = find(id);
            if (it != null && it.value != v) {
                it.value = v;
                invalidate();
            }
        }

        void set(String id, boolean v) {
            set(id, v ? 1 : 0);
        }

        void text(String id, String t) {
            Item it = find(id);
            if (it != null && !t.equals(it.text)) {
                it.text = t;
                invalidate();
            }
        }

        private void lay() {
            float y = 0f;
            boolean first = true;
            for (Item it : items) {
                if (it.kind == GROUP) {
                    if (!first) y += it.gap >= 0f ? it.gap : 12f;
                    it.top = y;
                    y += 15f;
                } else {
                    it.top = y;
                    y += 38f;
                }
                first = false;
            }
            laid = true;
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        private float button(Canvas c, String t, float right, float mid) {
            float bw = btn.measureText(t) + 28f, bh = 22.4f;
            r.set(right - bw + 0.5f, mid - bh / 2f + 0.5f, right - 0.5f, mid + bh / 2f - 0.5f);
            fill.setColor(0x0affffff);
            c.drawRoundRect(r, 13f, 13f, fill);
            line.setColor(0x66ffffff);
            c.drawRoundRect(r, 13f, 13f, line);
            Paint.FontMetrics fm = btn.getFontMetrics();
            c.drawText(t, right - bw / 2f, mid - (fm.ascent + fm.descent) / 2f, btn);
            return bw;
        }

        @Override
        protected void onDraw(Canvas c) {
            if (!laid) lay();
            c.scale(Ui.s, Ui.s);
            float w = getWidth() / Ui.s;
            for (Item it : items) {
                float y = it.top;
                if (it.kind == GROUP) {
                    grp.setColor(it.color != 0 ? it.color : 0xff8f9296);
                    c.drawText(it.label, 0f, Ui.base(grp, y, 15f), grp);
                    continue;
                }
                float mid = y + 18.5f;
                c.drawText(it.label, 0f, Ui.base(lab, y + 9.5f, 18f), lab);
                c.drawRect(0f, y + 37f, w, y + 38f, rule);
                float vb = Ui.base(val, y + 8.3f, 20.4f);
                if (it.kind == SWITCH) {
                    boolean on = it.value != 0;
                    r.set(w - 41.5f, y + 8.5f, w - 0.5f, y + 28.5f);
                    if (on) {
                        fill.setColor(0xe0ffffff);
                        c.drawRoundRect(r, 10.5f, 10.5f, fill);
                    }
                    line.setColor(on ? Ui.WHITE : 0x6bffffff);
                    c.drawRoundRect(r, 10.5f, 10.5f, line);
                    fill.setColor(on ? 0xff0b0c0d : 0x8cffffff);
                    c.drawCircle(w - 42f + (on ? 24f : 3f) + 6.5f, y + 18.5f, 6.5f, fill);
                } else if (it.kind == SEG) {
                    int n = it.choices.length;
                    if (it.x0 == null) {
                        it.x0 = new float[n];
                        it.x1 = new float[n];
                    }
                    float total = 2f;
                    for (int i = 0; i < n; i++) {
                        seg.setTypeface(i == it.value ? segOn : segOff);
                        it.x1[i] = seg.measureText(it.choices[i]) + 22f + (i > 0 ? 1f : 0f);
                        total += it.x1[i];
                    }
                    float x = w - total + 1f, top = y + 6f;
                    r.set(w - total + 0.5f, top + 0.5f, w - 0.5f, top + 24.5f);
                    clip.rewind();
                    clip.addRoundRect(r, 12.5f, 12.5f, Path.Direction.CW);
                    for (int i = 0; i < n; i++) {
                        float sw = it.x1[i];
                        it.x0[i] = x;
                        it.x1[i] = x + sw;
                        boolean on = i == it.value;
                        if (on) {
                            c.save();
                            c.clipPath(clip);
                            fill.setColor(0xe0ffffff);
                            c.drawRect(x + (i > 0 ? 1f : 0f), top, x + sw, top + 25f, fill);
                            c.restore();
                        } else if (i > 0 && i - 1 != it.value) {
                            fill.setColor(0x29ffffff);
                            c.drawRect(x, top + 1f, x + 1f, top + 24f, fill);
                        }
                        seg.setColor(on ? 0xff0b0c0d : 0xffc9cbce);
                        seg.setTypeface(on ? segOn : segOff);
                        c.drawText(it.choices[i], x + (i > 0 ? 1f : 0f) + (sw - (i > 0 ? 1f : 0f)) / 2f, Ui.base(seg, top + 5f, 15f), seg);
                        x += sw;
                    }
                    line.setColor(0x4dffffff);
                    c.drawRoundRect(r, 12.5f, 12.5f, line);
                } else if (it.kind == SLIDER) {
                    float x0 = 146f, x1 = w - 78f, f = (it.value - it.min) / (float) (it.max - it.min), xf = x0 + f * (x1 - x0);
                    if (it.marks) {
                        fill.setColor(0x52ffffff);
                        for (int k = it.min; k <= it.max; k++) {
                            float xm = x0 + (k - it.min) / (float) (it.max - it.min) * (x1 - x0);
                            c.drawRect(xm - 0.5f, mid + 7f, xm + 0.5f, mid + 11f, fill);
                        }
                    }
                    fill.setColor(0x2effffff);
                    r.set(x0, mid - 1.5f, x1, mid + 1.5f);
                    c.drawRoundRect(r, 2f, 2f, fill);
                    fill.setColor(Ui.WHITE);
                    r.set(x0, mid - 1.5f, xf, mid + 1.5f);
                    c.drawRoundRect(r, 2f, 2f, fill);
                    c.drawCircle(xf + 0.5f, mid, 7.5f, fill);
                    c.drawText(it.fmt != null ? it.fmt.of(it.value) : Integer.toString(it.value), w, vb, val);
                } else if (it.kind == STEP) {
                    if (it.x0 == null) {
                        it.x0 = new float[2];
                        it.x1 = new float[2];
                    }
                    float pw = button(c, "+", w, mid);
                    it.x0[1] = w - pw;
                    it.x1[1] = w;
                    float right = w - pw - 12f;
                    String t = it.choices[Math.max(0, Math.min(it.choices.length - 1, it.value))];
                    c.drawText(t, right, vb, val);
                    right -= val.measureText(t) + 8.6f;
                    float mw = button(c, "−", right, mid);
                    it.x0[0] = right - mw;
                    it.x1[0] = right;
                } else {
                    float right = w;
                    int n = it.buttons == null ? 0 : it.buttons.length;
                    if (n > 0 && it.x0 == null) {
                        it.x0 = new float[n];
                        it.x1 = new float[n];
                    }
                    for (int i = n - 1; i >= 0; i--) {
                        float bw = button(c, it.buttons[i], right, mid);
                        it.x0[i] = right - bw;
                        it.x1[i] = right;
                        right -= bw + 12f;
                    }
                    c.drawText(it.text, right, vb, val);
                }
            }
        }

        private Item at(float y) {
            if (!laid) lay();
            for (Item it : items) if (it.kind != GROUP && y >= it.top && y < it.top + 38f) return it;
            return null;
        }

        private void slide(Item it, float x) {
            float w = getWidth() / Ui.s, x0 = 146f, x1 = w - 78f;
            int v = Math.round(it.min + Ui.clamp((x - x0) / (x1 - x0), 0f, 1f) * (it.max - it.min));
            if (v != it.value) {
                it.value = v;
                invalidate();
                if (change != null) change.on(it, 0);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX() / Ui.s, y = e.getY() / Ui.s;
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    held = at(y);
                    if (held == null) return false;
                    if (held.kind == SLIDER) {
                        if (x < 120f) {
                            held = null;
                            return false;
                        }
                        getParent().requestDisallowInterceptTouchEvent(true);
                        slide(held, x);
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (held != null && held.kind == SLIDER) slide(held, x);
                    return true;
                case MotionEvent.ACTION_UP:
                    Item it = held;
                    held = null;
                    if (it == null || it != at(y)) return true;
                    if (it.kind == SWITCH) {
                        it.value = it.value != 0 ? 0 : 1;
                        invalidate();
                        if (change != null) change.on(it, 0);
                    } else if (it.kind == SEG && it.x0 != null) {
                        for (int i = 0; i < it.x0.length; i++) {
                            if (x >= it.x0[i] - (i == 0 ? 14f : 0f) && x < it.x1[i] + (i == it.x0.length - 1 ? 14f : 0f) && i != it.value) {
                                it.value = i;
                                invalidate();
                                if (change != null) change.on(it, 0);
                                break;
                            }
                        }
                    } else if (it.kind == STEP && it.x0 != null) {
                        int d = x >= it.x0[1] - 8f ? 1 : x <= it.x1[0] + 8f && x >= it.x0[0] - 14f ? -1 : 0;
                        int v = Math.max(0, Math.min(it.choices.length - 1, it.value + d));
                        if (d != 0 && v != it.value) {
                            it.value = v;
                            invalidate();
                            if (change != null) change.on(it, d);
                        }
                    } else if (it.kind == VALUE && it.x0 != null) {
                        // the answer to a tap may give the row other buttons, so nothing of it is looked at afterwards
                        for (int i = 0; i < it.x0.length; i++) {
                            if (x < it.x0[i] - 8f || x > it.x1[i] + 8f) continue;
                            if (change != null) change.on(it, i);
                            break;
                        }
                    }
                    return true;
                default:
                    held = null;
                    return true;
            }
        }
    }

    static final class WarnList extends View {
        private final Paint txt = Ui.paint(15f, 300, 106, 0xffd5d7da, Paint.Align.LEFT), small = Ui.paint(12f, 300, 106, 0xff8f9296, Paint.Align.RIGHT),
                grp = Ui.paint(12.5f, 300, 106, 0xff8f9296, Paint.Align.LEFT), rule = new Paint(), tri = Ui.stroke(1.3f, Ui.WHITE);
        private final Path p = new Path();
        /** a tap on a warning about the brakes */
        Runnable why;

        interface Tap {
            void on(Warn.Entry e, boolean button);
        }

        /** a tap on any other: one of the weather service can be read, a low fluid can be put away with its own button, and the rest is explained */
        Tap tap;
        final WarnRows rows = new WarnRows();
        private final Paint chip = Ui.paint(12f, 300, 106, 0xffeceef0, Paint.Align.CENTER), chipLine = Ui.stroke(1f, 0x66ffffff);
        private final RectF chipAt = new RectF();

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX() / Ui.s, y = e.getY() / Ui.s;
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) return rows.down(x, y);
            if (a == MotionEvent.ACTION_MOVE) {
                if (rows.move(x, y, Warn.active, Warn.cleared, getHeight() / Ui.s)) invalidate();
            } else if (a == MotionEvent.ACTION_CANCEL) rows.cancel();
            else if (a == MotionEvent.ACTION_UP) {
                Warn.Entry on = rows.up(x, y);
                if (on == null) return true;
                if (Warn.brakes(on.text)) {
                    if (why != null) why.run();
                } else if (tap != null) tap.on(on, x >= getWidth() / Ui.s - 72f);
            }
            return true;
        }

        WarnList(Context c) {
            super(c);
            grp.setLetterSpacing(0.04f);
            rule.setColor(0x1affffff);
            tri.setStrokeJoin(Paint.Join.ROUND);
        }

        static int color(int kind) {
            return kind == Warn.STOP || kind == Warn.RED ? 0xffff3b30 : kind == Warn.AMBER ? Ui.AMBER : 0xffd5d7da;
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        private void row(Canvas c, float y, float w, Warn.Entry e, boolean gone) {
            int a = gone ? 102 : 255;

            float bx = 0f, by = Ui.base(txt, y + 9.5f, 18f);
            p.rewind();
            p.moveTo(bx + 6.1f, by - 10.6f);
            p.lineTo(bx + 11.6f, by - 0.9f);
            p.lineTo(bx + 0.6f, by - 0.9f);
            p.close();
            tri.setColor(gone ? 0xffd5d7da : color(e.kind));
            tri.setAlpha(a);
            c.drawPath(p, tri);
            txt.setAlpha(a);
            c.drawText(e.text, 20f, by, txt);
            small.setAlpha(a);
            String from = Warn.clock(e.since), to = Warn.clock(e.until), when;
            if (!gone) when = (e.detail.length() > 0 ? e.detail + "   " : "") + "since " + from;
            else if (from.endsWith(to.substring(to.length() - 2))) when = from.substring(0, from.length() - 3) + " to " + to;
            else when = from + " to " + to;
            float right = w;
            boolean fluid = Fluids.one(e.text);
            // about every one there is something to say
            if (!gone) {
                chipAt.set(w - 60f, y + 7.5f, w - 0.5f, y + 29.5f);
                c.drawRoundRect(chipAt, 11f, 11f, chipLine);
                c.drawText(e.alert != null ? "Read" : fluid ? "OK" : "Why?", chipAt.centerX(), Ui.base(chip, y + 11.3f, 14.4f), chip);
                right = w - 72f;
            }
            c.drawText(when, right, Ui.base(small, y + 11.3f, 14.4f), small);
            rule.setAlpha(gone ? 10 : 26);
            c.drawRect(0f, y + 37f, w, y + 38f, rule);
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            float w = getWidth() / Ui.s;
            rows.lay(Warn.active, Warn.cleared, getHeight() / Ui.s);
            for (WarnRows.Row r : rows.rows) row(c, r.y, w, r.e, r.gone);
            if (rows.head >= 0f) c.drawText("Cleared this drive", 0f, Ui.base(grp, rows.head, 15f), grp);
            if (rows.more > 0) c.drawText("and " + rows.more + " more", 0f, Ui.base(grp, rows.moreY + 4f, 15f), grp);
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
