package ctsv.dash;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;

/** The smaller drawn parts: icons, the bottom bar, pills, banners, the stop-engine screen, the list of readings. */
final class Widgets {
    private Widgets() {
    }

    interface Tap {
        void on(int index);
    }

    static final class IconCell extends View {
        static final float W = 188f;
        String label;
        private Bitmap icon;
        private final Paint bp = new Paint(Paint.FILTER_BITMAP_FLAG), tp = Ui.paint(23f, 300, 100, Ui.TEXT, Paint.Align.CENTER);

        IconCell(Context c, String iconName, String label) {
            super(c);
            this.label = label;
            icon = Ui.bmp("ic_" + iconName + ".png");
            tp.setLetterSpacing(0.01f);
        }

        /** Another one in the same place. */
        void set(String iconName, String label) {
            this.label = label;
            icon = Ui.bmp("ic_" + iconName + ".png");
            invalidate();
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            bp.setAlpha(isPressed() ? 150 : 255);
            c.drawBitmap(icon, W / 2f - 38f, 0f, bp);
            c.drawText(label, W / 2f, 110f, tp);
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }
    }

    static final class Dock extends View implements Spots.Has {
        static final String[] ICONS = {"home", "apps", "music", "nav", "phone", "moon"};
        static final float TOP = 517f;

        private static final float[] P = {44f, 527f, 392f, 527f, 418f, 587f, 18f, 587f};
        private static final float ROUND = 10f;

        private static final float SIZE = 30f, FIRST = 58f, STEP = 58f, ICON_TOP = 542f;
        int active = 0;
        Tap tap;
        private final Bitmap[] bm = new Bitmap[ICONS.length];
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = Ui.stroke(1.6f, 0x29ffffff),
                bp = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final android.graphics.ColorFilter lit = Ui.tint(0xffffffff), rest = Ui.tint(0xffe6edf5);
        private final Path panel = new Path();
        private Theme built;
        private int builtLook = -1;

        Dock(Context c) {
            super(c);
            for (int i = 0; i < ICONS.length; i++) bm[i] = Ui.bmp("dk_" + ICONS[i] + ".png");
            fill.setDither(true);
            panel.moveTo(P[6], P[7]);
            corner(P[0], P[1], P[6], P[7], P[2], P[3]);
            corner(P[2], P[3], P[0], P[1], P[4], P[5]);
            panel.lineTo(P[4], P[5]);
            panel.close();
        }

        private void corner(float x, float y, float ax, float ay, float bx, float by) {
            float la = (float) Math.hypot(ax - x, ay - y), lb = (float) Math.hypot(bx - x, by - y);
            panel.lineTo(x + (ax - x) / la * ROUND, y + (ay - y) / la * ROUND);
            panel.quadTo(x, y, x + (bx - x) / lb * ROUND, y + (by - y) / lb * ROUND);
        }

        void setActive(int i) {
            active = i;
            invalidate();
        }

        /** The fourth one: the map, or the phone's screen. */
        void nav(String icon) {
            bm[3] = Ui.bmp("dk_" + icon + ".png");
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            c.translate(0f, -TOP);
            Theme th = Theme.cur;
            if (built != th || builtLook != Look.gen) {
                built = th;
                builtLook = Look.gen;

                fill.setShader(new LinearGradient(18f, 527f, 31.19f, 634.48f, Ui.dim(th.panelTop, Theme.panelK),
                        Ui.dim(th.panelBottom, Theme.panelK), Shader.TileMode.CLAMP));
                line.setColor(Ui.alpha(Ui.WHITE, 0.16f * Math.min(1f, Theme.panelK)));
            }
            c.drawPath(panel, fill);
            c.save();
            c.clipPath(panel);
            c.drawLine(18f, 528.2f, 418f, 528.2f, line);
            c.restore();
            for (int i = 0; i < bm.length; i++) {
                bp.setColorFilter(i == active ? lit : rest);
                c.drawBitmap(bm[i], FIRST + i * STEP, ICON_TOP, bp);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX() / Ui.s, y = e.getY() / Ui.s + TOP;

            if (e.getAction() == MotionEvent.ACTION_DOWN) return y >= P[1] - 6f && x >= P[6] - 4f && x <= P[4] + 4f;
            if (e.getAction() == MotionEvent.ACTION_UP && tap != null) {
                int i = (int) Math.floor((x - (FIRST + SIZE / 2f - STEP / 2f)) / STEP);
                if (i >= 0 && i < ICONS.length) tap.on(i);
            }
            return true;
        }

        /** 58 wide each: the panel has room for no more between the edge and the song. The first and the last have the panel's own edge beside them. */
        @Override
        public void spots(Spots to) {
            for (int i = 0; i < ICONS.length; i++) {
                float at = FIRST + SIZE / 2f + i * STEP;
                to.add("bar " + ICONS[i], at - SIZE / 2f, ICON_TOP - TOP, SIZE, SIZE, at - STEP / 2f, P[1] - 6f - TOP, STEP, 600f - P[1] + 6f);
            }
        }
    }

    static final class Status extends View implements Spots.Has {
        static final float K = 1.5f, W = 400f, MID = 37f;
        /** so far left of the bell it takes the finger */
        private static final float BELL = 27f;
        String time = "", temp = "--°", who = "";

        int dot = -1;
        Tap tap;
        private final Bitmap bell = Ui.bmp("st_bell.png");
        private final Paint big = Ui.paint(25f * K, 250, 118, 0xfff2f3f4, Paint.Align.RIGHT),
                small = Ui.paint(13f * K, 400, 100, Ui.TEXT, Paint.Align.CENTER), ring = Ui.stroke(1.6f, Ui.TEXT),
                bp = new Paint(Paint.FILTER_BITMAP_FLAG), dp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float bellX, tempX, timeX;
        private boolean hint;
        private final Paint word = Ui.paint(18f, 400, 100, 0xffaab1b9, Paint.Align.CENTER);

        /** The temperature can be tapped: said until he knows. */
        void hint(boolean on) {
            if (on == hint) return;
            hint = on;
            invalidate();
        }

        void setWho(String initial) {
            if (initial.equals(who)) return;
            who = initial;
            invalidate();
        }

        void setDot(int kind) {
            if (kind == dot) return;
            dot = kind;
            invalidate();
        }

        int phone;
        private final Paint num = Ui.paint(10f * K, 600, 100, 0xffffffff, Paint.Align.CENTER);

        void setPhone(int n) {
            if (n == phone) return;
            phone = n;
            invalidate();
        }

        Status(Context c) {
            super(c);
            bp.setColorFilter(Ui.tint(Ui.TEXT));
        }

        boolean set(String timeNow, String tempNow) {
            if (timeNow.equals(time) && tempNow.equals(temp)) return false;
            time = timeNow;
            temp = tempNow;
            invalidate();
            return true;
        }

        float left() {
            return W - big.measureText(time) - 14f * K - big.measureText(temp) - 16f * K - 22f * K - 27f * K - 12.4f * K - 1f;
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            float base = MID + 8.7f * K, x = W;
            c.drawText(time, x, base, big);
            timeX = x - big.measureText(time);
            x -= big.measureText(time) + 14f * K;
            c.drawText(temp, x, base, big);
            tempX = x - big.measureText(temp);
            if (hint) c.drawText("Weather", (tempX + x) / 2f, 15f, word);
            x -= big.measureText(temp) + 16f * K + 22f * K;
            bellX = x;
            c.drawBitmap(bell, x, MID - 11f * K, bp);
            if (dot >= 0) {
                float dx = x + 17.2f * K, dy = MID - 7.6f * K;
                dp.setColor(0xff06080a);
                c.drawCircle(dx, dy, 4.6f * K, dp);
                dp.setColor(dot == Warn.STOP || dot == Warn.RED ? Car.HOT_RED : dot == Warn.AMBER ? Car.HOT_AMBER : 0xffd5d7da);
                c.drawCircle(dx, dy, 3.3f * K, dp);
            }
            if (phone > 0) {
                String t = phone > 9 ? "9+" : Integer.toString(phone);
                float px = x + 1.5f * K, py = MID - 8f * K, rr = (t.length() > 1 ? 7.4f : 6.2f) * K;
                dp.setColor(0xff06080a);
                c.drawCircle(px, py, rr + 1.3f * K, dp);
                dp.setColor(0xff1a73e8);
                c.drawCircle(px, py, rr, dp);
                c.drawText(t, px, py + 3.6f * K, num);
            }
            x -= 27f * K;
            c.drawCircle(x, MID, 12.4f * K, ring);
            c.drawText(who, x, MID + 4.6f * K, small);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX() / Ui.s;

            // the driver's letter in front of it does nothing: there the song's "next" takes the finger
            if (e.getAction() == MotionEvent.ACTION_DOWN) return x > bellX - BELL;
            if (e.getAction() != MotionEvent.ACTION_UP || tap == null) return true;
            // the temperature opens the weather
            if (x >= tempX - 12f && x < timeX) tap.on(1);
            else if (x > bellX - BELL && x < tempX - 12f) tap.on(0);
            return true;
        }

        @Override
        public void spots(Spots to) {
            to.add("bell", bellX, MID - 11f * K, 22f * K, 22f * K, bellX - BELL, 0f, tempX - 12f - bellX + BELL, 2f * MID);
            to.add("weather", tempX, MID - 12f * K, timeX - 14f * K - tempX, 24f * K, tempX - 12f, 0f, timeX - tempX + 12f, 2f * MID);
        }
    }

    static final class Pill extends View implements Spots.Has {
        String text;
        boolean on;
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, 0x33ffffff),
                tp = Ui.paint(18f, 300, 100, Ui.TEXT, Paint.Align.CENTER);
        private final RectF r = new RectF();

        private static int made;
        private final int own = 1 + made++ % 63;

        /**
         * Android 8 draws all texts of the same color in one go. When one of them is clipped, like a row at the edge of a list, all of them are, to
         * the outline they have together, and that is a hair too narrow: "Troubleshooting" lost the last stem of its g. So every pill has a
         * color of its own, one that nobody can tell from the others: at most 3 of 255 beside it.
         */
        private int beside(int color) {
            return color ^ (own & 3 | (own >> 2 & 3) << 8 | (own >> 4 & 3) << 16);
        }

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

        /** so much on each side of it takes the finger too, and is not drawn */
        private float left, up, right, below;
        /** as wide as it is drawn */
        float wide;

        /** Here it stands, and so large it is drawn. What takes the finger is never smaller than a finger needs, see Spots. */
        void at(float x, float y, float w, float h) {
            float[] f = Spots.finger(x, y, w, h);
            at(x, y, w, h, x - f[0], y - f[1], f[0] + f[2] - x - w, f[1] + f[3] - y - h);
        }

        /** The same where another button is near: so much of the room on each side of it is its own. */
        void at(float x, float y, float w, float h, float left, float up, float right, float below) {
            wide = w;
            this.left = left;
            this.up = up;
            this.right = right;
            this.below = below;
            setLayoutParams(Ui.at(x - left, y - up, left + w + right, up + h + below));
            invalidate();
        }

        @Override
        public void spots(Spots to) {
            float w = getWidth() / Ui.s, h = getHeight() / Ui.s;
            if (isEnabled()) to.add(text, left, up, w - left - right, h - up - below, 0f, 0f, w, h);
        }

        boolean pale;

        /** It can't be tapped now, and looks like it. */
        void pale(boolean is) {
            if (is == pale) return;
            pale = is;
            invalidate();
        }

        private int weight = 300;

        void weight(int w) {
            if (w == weight) return;
            weight = w;
            tp.setTypeface(Ui.face(w, 100));
            invalidate();
        }

        private android.graphics.Typeface lit;

        /** While it is "on" its word is written that much heavier. */
        void heavy(int weight) {
            lit = Ui.face(weight, 100);
            invalidate();
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            float w = getWidth() / Ui.s, h = getHeight() / Ui.s;
            if (pale) c.saveLayerAlpha(0f, 0f, w, h, 82);
            r.set(left + 0.5f, up + 0.5f, w - right - 0.5f, h - below - 0.5f);
            float round = (h - up - below) / 2f;
            bg.setColor(on ? Ui.alpha(Theme.cur.glow, 0.28f) : (isPressed() ? 0x24ffffff : 0x0dffffff));
            edge.setColor(on ? Theme.cur.acc : 0x33ffffff);
            tp.setColor(beside(on ? Ui.WHITE : Ui.TEXT));
            if (lit != null) tp.setTypeface(on ? lit : Ui.face(300, 100));
            c.drawRoundRect(r, round, round, bg);
            c.drawRoundRect(r, round, round, edge);
            c.drawText(text, (left + w - right) / 2f, (up + h - below) / 2f + tp.getTextSize() * 0.347f, tp);
            if (pale) c.restore();
        }
    }

    static final class ModeTag extends View {
        static final float W = 190f, H = 40f, X = 512f - W / 2f, Y = 21f;
        /** on the gauge pages the middle belongs to the names of the pages: there it stands in the place of their title */
        private static final float TITLE_X = 40f, TITLE_W = 170f;
        private float w = W;
        static final int[] COLOR = {0, 0xffffa800, 0xffff5200, 0xffd61022};
        static final String[] NAME = {"", "Traction off", "Competitive", "Everything off"};
        int state;
        private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(2f, 0),
                tp = Ui.paint(21.5f, 400, 100, Ui.WHITE, Paint.Align.CENTER);
        private final RectF r = new RectF();

        ModeTag(Context c) {
            super(c);
            base.setColor(0xff08090a);
        }

        void set(int st) {
            if (st == state) return;
            state = st;
            invalidate();
        }

        private float x = X;

        /** In the place of the title, or behind it: from there on, under 0 = in the middle. True when it was somewhere else. */
        boolean place(boolean title, float from) {
            float to = title ? TITLE_W : W, at = title ? TITLE_X : from >= 0f ? from : X;
            if (to == w && at == x) return false;
            w = to;
            x = at;
            setTranslationX((x - X) * Ui.s);
            invalidate();
            return true;
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            if (state <= 0 || state >= COLOR.length) return;
            c.scale(Ui.s, Ui.s);
            r.set(2f, 2f, w, H);
            fill.setColor(Ui.alpha(COLOR[state], 0.22f));
            edge.setColor(COLOR[state]);
            c.drawRoundRect(r, H / 2f, H / 2f, base);
            c.drawRoundRect(r, H / 2f, H / 2f, fill);
            c.drawRoundRect(r, H / 2f, H / 2f, edge);
            Paint.FontMetrics fm = tp.getFontMetrics();
            c.drawText(NAME[state], 1f + w / 2f, 1f + H / 2f + 0.5f - (fm.ascent + fm.descent) / 2f, tp);
        }
    }

    static final class AppCell extends View {
        Drawable icon;
        String label = "";

        boolean hidden;
        private boolean picked;
        private final Paint tp = Ui.paint(18f, 300, 100, Ui.TEXT, Paint.Align.CENTER),
                hp = Ui.paint(18f, 300, 100, Ui.DIM, Paint.Align.CENTER);

        AppCell(Context c) {
            super(c);
        }

        /** the one that is chosen, where one is chosen */
        void picked(boolean on) {
            if (on == picked) return;
            picked = on;
            invalidate();
        }

        void set(Drawable d, String name, boolean isHidden) {
            icon = d;
            label = name;
            hidden = isHidden;
            invalidate();
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(Ui.px(150f), Ui.px(112f));
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            if (picked) {
                Gauge.pens().fill.setColor(0x1fffffff);
                c.drawRoundRect(1f, 0f, 149f, 98f, 14f, 14f, Gauge.pens().fill);
                Gauge.pens().line.setStrokeWidth(2f);
                Gauge.pens().line.setColor(Theme.cur.acc);
                c.drawRoundRect(2f, 1f, 148f, 97f, 13f, 13f, Gauge.pens().line);
            }
            if (icon != null) {
                icon.setBounds(47, 6, 103, 62);
                icon.setAlpha(hidden ? 64 : isPressed() ? 150 : 255);
                icon.draw(c);
            }
            tp.setAlpha(hidden ? 96 : 255);
            // a long name a little smaller first, then cut
            tp.setTextSize(18f);
            float is = tp.measureText(label);
            if (is > 146f) tp.setTextSize(Math.max(15f, 18f * 146f / is));
            c.drawText(Parts.fit(label, tp, 146f), 75f, 85f, tp);
            if (hidden) c.drawText("Hidden", 75f, 106f, hp);
        }
    }

    static final class Banner extends View {
        static final int AMBER = 0, RED = 1, LIGHT = 2;
        String title = "", detail = "";
        int kind = AMBER;
        /** it stays until this is touched: then there is a button for it on the right, from OK on */
        boolean ok;
        static final float OK = 560f;
        private final Paint okText = Ui.paint(20f, 500, 100, Ui.WHITE, Paint.Align.CENTER), until = Ui.paint(18f, 400, 100, 0, Paint.Align.RIGHT);
        private final RectF okAt = new RectF(574f, 10f, 684f, 56f);
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, Ui.AMBER), halo = Ui.stroke(6f, 0x30f5a800),
                tri = Ui.stroke(2f, Ui.AMBER), dot = new Paint(Paint.ANTI_ALIAS_FLAG),
                tp = Ui.paint(22f, 400, 112, Ui.WHITE, Paint.Align.LEFT), dp = Ui.paint(15f, 400, 100, 0xfff5c04a, Paint.Align.RIGHT);
        private final RectF r = new RectF(4f, 4f, 696f, 62f);
        private final Path p = new Path();

        Banner(Context c) {
            super(c);
            bg.setColor(0xf0160f00);
            tp.setLetterSpacing(0.04f);
            tri.setStrokeJoin(Paint.Join.ROUND);
            tri.setStrokeCap(Paint.Cap.ROUND);
            dot.setColor(Ui.AMBER);
            p.moveTo(43f, 20.4f);
            p.lineTo(57.3f, 45.6f);
            p.lineTo(28.7f, 45.6f);
            p.close();
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            int main = kind == RED ? Car.HOT_RED : kind == LIGHT ? 0xccffffff : Ui.AMBER;
            bg.setColor(kind == RED ? 0xff1d0605 : kind == LIGHT ? 0xff0c0d0e : 0xf0160f00);
            halo.setColor(kind == RED ? 0x38ff3b30 : kind == LIGHT ? 0x1cffffff : 0x30f5a800);
            edge.setColor(main);
            edge.setStrokeWidth(kind == AMBER ? 1f : 1.5f);
            dp.setColor(kind == RED ? 0xffffb3ad : kind == LIGHT ? 0xffcfd1d4 : 0xfff5c04a);
            c.drawRoundRect(r, 8f, 8f, halo);
            c.drawRoundRect(r, 8f, 8f, bg);
            c.drawRoundRect(r, 8f, 8f, edge);
            if (kind != LIGHT) {
                tri.setColor(main);
                dot.setColor(main);
                tri.setStrokeWidth(2f);
                c.drawPath(p, tri);
                tri.setStrokeWidth(2.4f);
                c.drawLine(43f, 30f, 43f, 38f, tri);
                c.drawCircle(43f, 41.8f, 1.5f, dot);
            }
            tp.setTextSize(22f);
            if (!ok) {
                c.drawText(title, kind == LIGHT ? 30f : 78f, 41f, tp);
                c.drawText(detail, 674f, 38.5f, dp);
                return;
            }
            until.setColor(dp.getColor());
            c.drawText(detail, 556f, 39f, until);
            float may = 556f - until.measureText(detail) - 14f - 78f, is = tp.measureText(title);
            if (is > may) tp.setTextSize(Math.max(15f, 22f * may / is));
            c.drawText(PickSheet.fit(title, tp, may), 78f, 41f, tp);
            bg.setColor(Ui.alpha(main, 0.16f));
            c.drawRoundRect(okAt, 23f, 23f, bg);
            edge.setStrokeWidth(1f);
            c.drawRoundRect(okAt, 23f, 23f, edge);
            c.drawText("OK", okAt.centerX(), 40f, okText);
        }
    }

    static final class Stop extends View {
        String line1 = "", line2 = "", value = "", unit = "", name = "";

        float pulse = 0f;
        Runnable onAck;
        private final Paint flood = new Paint(Paint.ANTI_ALIAS_FLAG), frame = Ui.stroke(3f, 0xffff2a36),
                white = Ui.stroke(3f, Ui.WHITE), dot = new Paint(Paint.ANTI_ALIAS_FLAG),
                big = Ui.paint(44f, 300, 118, Ui.WHITE, Paint.Align.CENTER), num = Ui.paint(54f, 250, 118, 0xfff2f3f4, Paint.Align.LEFT),
                un = Ui.paint(16f, 400, 100, 0xffffd0d3, Paint.Align.LEFT), nm = Ui.paint(16f, 300, 100, 0xffffd0d3, Paint.Align.CENTER),
                btn = Ui.paint(16f, 400, 100, Ui.WHITE, Paint.Align.CENTER), black = new Paint(), edgeP = new Paint();
        private final RectF pill = new RectF(412f, 500f, 612f, 546f);
        private final Path tri = new Path();

        Stop(Context c) {
            super(c);
            black.setColor(0xff000000);
            flood.setShader(new RadialGradient(0, 0, 100f, new int[]{0x80ff1f2d, 0x598a0711, 0x00000000}, new float[]{0f, 0.6f, 1f},
                    Shader.TileMode.CLAMP));
            big.setLetterSpacing(0.04f);
            white.setStrokeJoin(Paint.Join.ROUND);
            white.setStrokeCap(Paint.Cap.ROUND);
            dot.setColor(Ui.WHITE);
            tri.moveTo(512f, 100f);
            tri.lineTo(556f, 178f);
            tri.lineTo(468f, 178f);
            tri.close();
        }

        void setPulse(float p) {
            pulse = p;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.drawRect(0, 0, getWidth(), getHeight(), black);
            c.translate(Ui.ox, Ui.oy);
            c.scale(Ui.s, Ui.s);
            flood.setAlpha(Ui.a255(0.7f + 0.3f * pulse));
            c.save();
            c.translate(512f, 300f);
            c.scale(7.68f, 4.5f);
            c.drawCircle(0, 0, 100f, flood);
            c.restore();

            float depth = 60f + 50f * pulse;
            int hotEdge = Ui.alpha(0xffff1f2d, 0.42f + 0.33f * pulse), clear = 0x00ff1f2d;
            edgeP.setShader(new LinearGradient(0, 7f, 0, 7f + depth, hotEdge, clear, Shader.TileMode.CLAMP));
            c.drawRect(7f, 7f, 1017f, 7f + depth, edgeP);
            edgeP.setShader(new LinearGradient(0, 593f, 0, 593f - depth, hotEdge, clear, Shader.TileMode.CLAMP));
            c.drawRect(7f, 593f - depth, 1017f, 593f, edgeP);
            edgeP.setShader(new LinearGradient(7f, 0, 7f + depth, 0, hotEdge, clear, Shader.TileMode.CLAMP));
            c.drawRect(7f, 7f, 7f + depth, 593f, edgeP);
            edgeP.setShader(new LinearGradient(1017f, 0, 1017f - depth, 0, hotEdge, clear, Shader.TileMode.CLAMP));
            c.drawRect(1017f - depth, 7f, 1017f, 593f, edgeP);
            c.drawRect(7f, 7f, 1017f, 593f, frame);
            white.setStrokeWidth(3f);
            c.drawPath(tri, white);
            white.setStrokeWidth(5f);
            c.drawLine(512f, 128f, 512f, 154f, white);
            c.drawCircle(512f, 165f, 3.4f, dot);
            c.drawText(line1, 512f, Ui.base(big, 222f, 44f), big);
            c.drawText(line2, 512f, Ui.base(big, 284f, 44f), big);
            float nw = num.measureText(value), uw = un.measureText(unit), x = 512f - (nw + 8f + uw) / 2f;
            float nb = Ui.base(num, 372f, 54f);
            c.drawText(value, x, nb, num);
            c.drawText(unit, x + nw + 8f, nb, un);
            c.drawText(name, 512f, Ui.base(nm, 446f, 0f), nm);
            white.setStrokeWidth(1f);
            c.drawRoundRect(pill, 23f, 23f, white);
            c.drawText("OK, got it", 512f, 528.5f, btn);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_UP && onAck != null) {
                float x = (e.getX() - Ui.ox) / Ui.s, y = (e.getY() - Ui.oy) / Ui.s;
                if (x > 392f && x < 632f && y > 484f && y < 562f) onAck.run();
            }
            return true;
        }
    }

    static final class TapRing extends View {
        private final Paint p = Ui.stroke(1.5f, Ui.WHITE);

        TapRing(Context c) {
            super(c);
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            p.setColor(Theme.cur.acc);
            c.drawCircle(56f, 56f, 54f, p);
        }
    }

    static final class Turntable extends View {
        static final float X = 390f, Y = 390f, W = 644f, H = 124f;
        private final Paint bp = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final RectF oval = new RectF(322f - 292f, 62f - 36f, 322f + 292f, 62f + 36f), dst = new RectF();
        private Bitmap pic;
        private Theme built;
        private int builtLook = -1;

        Turntable(Context c) {
            super(c);
        }

        /** The page is left: it is drawn again when it comes back. */
        void free() {
            pic = null;
        }

        private static int toWhite(int color, float k) {
            int r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
            return 0xff000000 | (Math.round(r + (255 - r) * k) << 16) | (Math.round(g + (255 - g) * k) << 8) | Math.round(b + (255 - b) * k);
        }

        private void build(Theme th) {
            if (pic != null) pic.recycle();
            pic = Bitmap.createBitmap(Math.max(1, Math.round(W * Ui.s)), Math.max(1, Math.round(H * Ui.s)), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(pic);
            c.scale(Ui.s, Ui.s);

            Paint glow = Ui.stroke(5f, Ui.alpha(toWhite(th.glow, 0.15f), 0.55f * Theme.ringK));
            glow.setMaskFilter(new android.graphics.BlurMaskFilter(11.26f, android.graphics.BlurMaskFilter.Blur.NORMAL));
            c.drawOval(oval, glow);
            c.drawOval(oval, Ui.stroke(1f, Ui.alpha(toWhite(th.glow, 0.40f), 0.25f + 0.30f * Theme.ringK)));
            built = th;
            builtLook = Look.gen;
        }

        @Override
        protected void onDraw(Canvas c) {
            if (built != Theme.cur || builtLook != Look.gen || pic == null) build(Theme.cur);
            dst.set(0f, 0f, getWidth(), getHeight());
            c.drawBitmap(pic, null, dst, bp);
        }
    }

    static final class Readings extends View {
        static final float X = 36f, Y = 158f, W = 360f, H = 370f;
        final String[] names, units, vals;

        final int[] colors;
        String note = "";

        interface Held {
            void on(int i);
        }

        Held held;

        static final long HOLD_MS = 900L, SAID_MS = 1600L;
        private boolean[] canHold;
        private int holding = -1, said = -1;
        private long holdFrom, saidAt;
        private final Paint bar = new Paint(), word = Ui.paint(12.5f, 500, 100, 0xffffffff, Paint.Align.RIGHT);
        private final Paint np = Ui.paint(14.5f, 320, 100, 0xff9aa6b4, Paint.Align.LEFT), vp = Ui.paint(26f, 300, 106, 0xfff2f3f4, Paint.Align.LEFT),
                up = Ui.paint(15f, 320, 100, 0xff9aa6b4, Paint.Align.LEFT), tp = Ui.paint(12f, 320, 100, 0xff9aa6b4, Paint.Align.LEFT),
                rule = new Paint();

        Readings(Context c, String[] names, String[] units) {
            super(c);
            this.names = names;
            this.units = units;
            vals = new String[names.length];
            colors = new int[names.length];
            for (int i = 0; i < vals.length; i++) vals[i] = "--";

            np.setLinearText(true);
            np.setLetterSpacing(0.02f);
            rule.setColor(0x1affffff);
        }

        void set(int i, String val) {
            if (!val.equals(vals[i])) {
                vals[i] = val;
                invalidate();
            }
        }

        void holdable(int... which) {
            canHold = new boolean[names.length];
            for (int i : which) canHold[i] = true;
        }

        private int at(float px, float py) {
            float x = px / Ui.s, y = py / Ui.s;
            int col = x < 178f ? 0 : 1, row = (int) (y / 58f);
            float cx = x - col * 190f, cy = y - row * 58f;
            int i = row * 2 + col;
            if (i < 0 || i >= names.length || cx < -6f || cx > 172f || cy > 56f) return -1;
            return i;
        }

        private final Runnable holdDone = new Runnable() {
            @Override
            public void run() {
                if (holding < 0) return;
                int i = holding;
                holding = -1;
                said = i;
                saidAt = android.os.SystemClock.uptimeMillis();
                if (held != null) held.on(i);
                invalidate();
            }
        };

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            if (canHold == null) return false;
            int a = e.getActionMasked();
            if (a == android.view.MotionEvent.ACTION_DOWN) {
                int i = at(e.getX(), e.getY());
                if (i < 0 || !canHold[i]) return false;
                holding = i;
                holdFrom = android.os.SystemClock.uptimeMillis();
                postDelayed(holdDone, HOLD_MS);
                invalidate();
                return true;
            }
            if (holding >= 0 && (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL
                    || (a == android.view.MotionEvent.ACTION_MOVE && at(e.getX(), e.getY()) != holding))) {
                removeCallbacks(holdDone);
                holding = -1;
                invalidate();
            }
            return true;
        }

        void setNote(String s) {
            if (!s.equals(note)) {
                note = s;
                invalidate();
            }
        }

        void color(int i, int col) {
            if (colors[i] != col) {
                colors[i] = col;
                invalidate();
            }
        }

        void unit(int i, String t) {
            if (!t.equals(units[i])) {
                units[i] = t;
                invalidate();
            }
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            long now = android.os.SystemClock.uptimeMillis();
            if (said >= 0 && now - saidAt > SAID_MS) said = -1;
            for (int i = 0; i < names.length; i++) {
                float x = (i % 2) * 190f, y = (i / 2) * 58f;
                boolean justReset = i == said;
                vp.setColor(justReset ? Theme.cur.acc : colors[i] != 0 ? colors[i] : 0xfff2f3f4);
                up.setColor(justReset ? Theme.cur.acc : colors[i] != 0 ? colors[i] : 0xff9aa6b4);
                c.drawText(names[i], x, y + 14f, np);
                c.drawText(vals[i], x, y + 43f, vp);
                c.drawText(units[i], x + vp.measureText(vals[i]) + 5f, y + 43f, up);
                c.drawRect(x, y + 52f, x + 166f, y + 53f, rule);
                if (i == holding) {
                    float k = Ui.clamp((now - holdFrom) / (float) HOLD_MS, 0f, 1f);
                    bar.setColor(Theme.cur.acc);
                    c.drawRect(x, y + 51f, x + 166f * k, y + 53f, bar);
                } else if (justReset) {
                    bar.setColor(Theme.cur.acc);
                    c.drawRect(x, y + 51f, x + 166f, y + 53f, bar);
                    word.setColor(Theme.cur.acc);
                    c.drawText("Reset", x + 166f, y + 14f, word);
                }
            }
            if (holding >= 0 || said >= 0) postInvalidateOnAnimation();
            c.drawText(note, 0f, 517f - Y, tp);
        }
    }

    static LinearGradient fade(float w, int color) {
        return new LinearGradient(0, 0, w, 0, new int[]{Ui.alpha(color, 0f), color, Ui.alpha(color, 0f)}, null, Shader.TileMode.CLAMP);
    }
}
