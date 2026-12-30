package ctsv.dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.OverScroller;
import android.widget.TextView;

/** What several pages share: the title with its way back, a button that wants to be sure, plus and minus, a list, a field to write in. */
final class Parts {
    private Parts() {
    }

    /** Small capitals over a value. */
    static Paint label(Paint.Align align) {
        Paint p = Ui.paint(18f, 400, 100, 0xff8d96a0, align);
        p.setLetterSpacing(0.22f);
        return p;
    }

    /** With letters set apart Android counts a gap after the last one too: what is centered or on the right needs it off. */
    static void label(Canvas c, String s, float x, float y, Paint p) {
        float gap = p.getTextSize() * p.getLetterSpacing();
        c.drawText(s, p.getTextAlign() == Paint.Align.LEFT ? x : p.getTextAlign() == Paint.Align.RIGHT ? x + gap : x + gap / 2f, y, p);
    }

    /** As much of it as fits, with three dots. */
    static String fit(String s, Paint p, float w) {
        if (p.measureText(s) <= w) return s;
        int n = p.breakText(s, true, Math.max(0f, w - p.measureText("...")), null);
        return s.substring(0, n).trim() + "...";
    }

    // ---------- the top of a page ----------

    /** The title of a page that was opened from another one, the line under it, and what there is to say on the right. */
    static final class Head extends View implements Spots.Has {
        private final Runnable back;
        private String title, line = "", say = "";
        /** 0 = none: a dot in front of the line, which is white then */
        private int dot;
        private float sayTo = 984f, low = 76f;
        private boolean down;
        private final Paint tp = Ui.paint(24f, 250, 118, 0xfff2f3f4, Paint.Align.LEFT), lp = Ui.paint(21f, 300, 106, 0xffc9d0d8, Paint.Align.LEFT),
                sp = Ui.paint(21f, 300, 106, 0xffc9d0d8, Paint.Align.RIGHT), way = Ui.stroke(2f, 0xfff2f3f4), fill = new Paint(Paint.ANTI_ALIAS_FLAG);

        Head(Context c, String title, Runnable back) {
            super(c);
            this.title = title;
            this.back = back;
            way.setStrokeCap(Paint.Cap.ROUND);
        }

        /** The way back is used while driving: 92 for the finger. */
        void tall() {
            low = 92f;
        }

        void title(String s) {
            if (s.equals(title)) return;
            title = s;
            invalidate();
        }

        void line(String s) {
            line(s, 0);
        }

        void line(String s, int dotColor) {
            if (s.equals(line) && dot == dotColor) return;
            line = s;
            dot = dotColor;
            invalidate();
        }

        /** to: where it ends, 16 left of the button that stands there */
        void say(String s, float to) {
            if (s.equals(say) && to == sayTo) return;
            say = s;
            sayTo = to;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            way.setAlpha(down ? 150 : 255);
            c.drawLine(51f, 30.5f, 42f, 40f, way);
            c.drawLine(42f, 40f, 51f, 49.5f, way);
            c.drawText(title, 66f, 48.3f, tp);
            if (!say.isEmpty()) {
                float may = sayTo - 66f - tp.measureText(title) - 24f, is = sp.measureText(say);
                sp.setTextSize(21f);
                is = sp.measureText(say);
                if (is > may) sp.setTextSize(Math.max(15f, 21f * may / is));
                c.drawText(say, sayTo, 48.3f, sp);
            }
            if (line.isEmpty()) return;
            if (dot != 0) {
                fill.setColor(dot);
                c.drawCircle(49f, 77f, 6f, fill);
            }
            lp.setColor(dot != 0 ? 0xffffffff : 0xffc9d0d8);
            c.drawText(line, dot != 0 ? 66f : 40f, 85.8f, lp);
        }

        @Override
        public void spots(Spots to) {
            float w = 66f + tp.measureText(title);
            to.add("back", 42f, 28f, w - 42f, 24f, 0f, 0f, w + 24f, 76f);
        }

        private boolean on(MotionEvent e) {
            return e.getY() < low * Ui.s && e.getX() < (66f + tp.measureText(title) + 24f) * Ui.s;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            boolean was = down;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    down = on(e);
                    if (!down) return false;
                    break;
                case MotionEvent.ACTION_UP:
                    down = false;
                    if (was && on(e)) back.run();
                    break;
                case MotionEvent.ACTION_CANCEL:
                    down = false;
                    break;
                default:
                    break;
            }
            if (was != down) invalidate();
            return true;
        }
    }

    // ---------- buttons ----------

    /** A button that takes a second tap: it says so, and the time for it runs out under it. */
    static final class Sure extends View implements Spots.Has {
        interface Host {
            /** the first tap: what the second one does belongs into the message line; false = the second one came, or the time is over */
            void asks(boolean on);

            void sure();
        }

        private final Host host;
        private final String text;
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, 0x33ffffff), tp, tpOn;
        private final RectF r = new RectF();
        private long until;
        /** above it, and under it with the 8 for the time, the finger finds it too */
        private float above, below = 8f;

        Sure(Context c, String text, float size, Host host) {
            super(c);
            this.text = text;
            this.host = host;
            tp = Ui.paint(size, 300, 100, Ui.TEXT, Paint.Align.CENTER);
            tpOn = Ui.paint(size, 500, 100, Ui.WHITE, Paint.Align.CENTER);
            setClickable(true);
            setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    tapped();
                }
            });
        }

        /** Drawn there, and as high for the finger as it needs. */
        FrameLayout.LayoutParams at(float x, float y, float w, float h) {
            float[] f = Spots.finger(x, y, w, h);
            above = y - f[1];
            below = Math.max(8f, f[1] + f[3] - y - h);
            return Ui.at(x, y - above, w, above + h + below);
        }

        @Override
        public void spots(Spots to) {
            float w = getWidth() / Ui.s, h = getHeight() / Ui.s;
            to.add(text, 0f, above, w, h - above - below, 0f, 0f, w, h);
        }

        private void tapped() {
            long now = android.os.SystemClock.elapsedRealtime();
            if (until != 0 && now < until) {
                over();
                Sure.this.host.sure();
                return;
            }
            until = now + Traction.SURE_MS;
            Sure.this.host.asks(true);
            post(run);
            invalidate();
        }

        private final Runnable run = new Runnable() {
            @Override
            public void run() {
                if (until == 0) return;
                if (android.os.SystemClock.elapsedRealtime() >= until) over();
                else postDelayed(this, 250L);
                invalidate();
            }
        };

        /** The first tap does not count any more. */
        void over() {
            if (until == 0) return;
            until = 0;
            removeCallbacks(run);
            host.asks(false);
            invalidate();
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            boolean on = until != 0;
            float w = getWidth() / Ui.s, h = getHeight() / Ui.s - above - below;
            c.translate(0f, above);
            r.set(0.5f, 0.5f, w - 0.5f, h - 0.5f);
            bg.setColor(on ? Ui.alpha(Theme.cur.glow, 0.28f) : isPressed() ? 0x24ffffff : 0x0dffffff);
            edge.setColor(on ? Theme.cur.acc : 0x33ffffff);
            c.drawRoundRect(r, h / 2f, h / 2f, bg);
            c.drawRoundRect(r, h / 2f, h / 2f, edge);
            Paint p = on ? tpOn : tp;
            c.drawText(on ? "Tap again" : text, w / 2f, h / 2f + p.getTextSize() * 0.347f, p);
            if (!on) return;
            bg.setColor(Theme.cur.acc);
            float left = Ui.clamp((until - android.os.SystemClock.elapsedRealtime()) / (float) Traction.SURE_MS, 0f, 1f);
            c.drawRect(h / 2f, h + 4f, h / 2f + (w - h) * left, h + 8f, bg);
        }
    }

    /** Plus or minus in a circle. Held, it goes on five times a second. */
    static final class Round extends View implements Spots.Has {
        /** as large as it is drawn; the view around it is what takes the finger */
        private static final float ACROSS = 64f;
        private final boolean plus;
        private final Runnable step;
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(1f, 0x33ffffff), sign = Ui.stroke(2.5f, 0xffe9ebed);
        private boolean down;

        Round(Context c, boolean plus, Runnable step) {
            super(c);
            this.plus = plus;
            this.step = step;
        }

        private final Runnable again = new Runnable() {
            @Override
            public void run() {
                if (!down) return;
                step.run();
                postDelayed(this, 200L);
            }
        };

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            float m = getWidth() / Ui.s / 2f, round = ACROSS / 2f - 0.5f, l = ACROSS / 2f * 0.34f;
            bg.setColor(down ? 0x24ffffff : 0x0dffffff);
            c.drawCircle(m, m, round, bg);
            c.drawCircle(m, m, round, edge);
            c.drawLine(m - l, m, m + l, m, sign);
            if (plus) c.drawLine(m, m - l, m, m + l, sign);
        }

        @Override
        public void spots(Spots to) {
            float all = getWidth() / Ui.s, in = (all - ACROSS) / 2f;
            if (isEnabled()) to.add(plus ? "plus" : "minus", in, in, ACROSS, ACROSS, 0f, 0f, all, all);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (!isEnabled()) return false;
                    down = true;
                    step.run();
                    postDelayed(again, 500L);
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    down = false;
                    removeCallbacks(again);
                    break;
                default:
                    return true;
            }
            invalidate();
            return true;
        }
    }

    // ---------- a long list ----------

    /** Rows under the finger. At its lower end it fades out, and a bar on the right says where one is. The view is as wide as the page. */
    abstract static class Roll extends View implements Spots.Has {
        private static final float FADE = 28f;
        final float row;
        private final OverScroller s;
        private final Paint fade = new Paint(), bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        private VelocityTracker vt;
        private float y, downY, lastY;
        private int pressed = -1;
        private boolean drags;

        Roll(Context c, float row) {
            super(c);
            this.row = row;
            s = new OverScroller(c);
            bar.setColor(0x57ffffff);
            fade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        }

        abstract int count();

        /** Draws row i with its top at 0. */
        abstract void row(Canvas c, int i, boolean pressed);

        abstract void tapped(int i);

        private float high() {
            return getHeight() / Ui.s;
        }

        private float most() {
            // so the last one can come out of the fading part
            float all = count() * row;
            return all <= high() ? 0f : all - high() + FADE;
        }

        void top() {
            s.forceFinished(true);
            y = 0f;
            invalidate();
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            float to = h / Ui.s;
            fade.setShader(new LinearGradient(0f, to - FADE, 0f, to, 0xffffffff, 0x00ffffff, Shader.TileMode.CLAMP));
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            float w = getWidth() / Ui.s, h = high(), most = most();
            y = Ui.clamp(y, 0f, most);
            boolean long_ = most > 0f;
            int save = long_ ? c.saveLayer(0f, 0f, w, h, null) : c.save();
            for (int i = (int) (y / row); i < count() && i * row < y + h; i++) {
                c.save();
                c.translate(0f, i * row - y);
                row(c, i, i == pressed);
                c.restore();
            }
            if (long_) c.drawRect(0f, h - FADE, w, h, fade);
            c.restoreToCount(save);
            if (!long_) return;
            float all = count() * row + FADE, len = Math.max(30f, (h - 12f) * h / all), at = 6f + (h - 12f - len) * y / most;
            c.drawRoundRect(1000f, at, 1004f, at + len, 2f, 2f, bar);
        }

        @Override
        public void computeScroll() {
            if (!s.computeScrollOffset()) return;
            y = s.getCurrY() / 10f;
            postInvalidateOnAnimation();
        }

        /** Which of them can be tapped: all, if nobody says something else. */
        boolean taps(int i) {
            return true;
        }

        @Override
        public void spots(Spots to) {
            for (int i = 0; i < count(); i++) {
                float at = i * row - y;
                if (taps(i) && at > -0.5f && at + row < high() + 0.5f) to.add("row " + i, 40f, at, 944f, row, 30f, at, 964f, row);
            }
        }

        private int at(MotionEvent e) {
            float x = e.getX() / Ui.s;
            int i = (int) Math.floor((e.getY() / Ui.s + y) / row);
            return x < 30f || x > 994f || i < 0 || i >= count() ? -1 : i;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float ey = e.getY() / Ui.s;
            if (vt == null) vt = VelocityTracker.obtain();
            vt.addMovement(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    drags = !s.isFinished();
                    s.forceFinished(true);
                    downY = lastY = ey;
                    pressed = drags ? -1 : at(e);
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (!drags && Math.abs(ey - downY) > 10f) {
                        drags = true;
                        pressed = -1;
                    }
                    if (drags) y = Ui.clamp(y + lastY - ey, 0f, most());
                    lastY = ey;
                    break;
                case MotionEvent.ACTION_UP:
                    int hit = pressed;
                    pressed = -1;
                    if (drags) {
                        vt.computeCurrentVelocity(1000);
                        s.fling(0, Math.round(y * 10f), 0, Math.round(-vt.getYVelocity() / Ui.s * 10f), 0, 0, 0, Math.round(most() * 10f));
                    } else if (hit >= 0 && at(e) == hit) tapped(hit);
                    done();
                    break;
                case MotionEvent.ACTION_CANCEL:
                    pressed = -1;
                    done();
                    break;
                default:
                    break;
            }
            invalidate();
            return true;
        }

        private void done() {
            vt.recycle();
            vt = null;
        }
    }

    /** The small sign at the end of a row that something opens. */
    static void more(Canvas c, float x, float y, Paint p) {
        c.drawLine(x - 4.5f, y - 9f, x + 4.5f, y, p);
        c.drawLine(x + 4.5f, y, x - 4.5f, y + 9f, p);
    }

    static Paint more() {
        Paint p = Ui.stroke(2f, 0xff9da0a4);
        p.setStrokeCap(Paint.Cap.ROUND);
        return p;
    }

    // ---------- writing ----------

    /** "Your name on Facebook, if you want an answer": one line, filled in from the last time, with a cross that empties and forgets it. */
    static final class Name {
        private final Context c;
        private final Field field;

        /** at the right end of the place the field takes that much, on its left is the question */
        Name(final Context c, FrameLayout on, View moves, float x, float y, float w, float h, float field, float size) {
            this.c = c;
            TextView ask = Ui.text(c, Feedback.ASK_NAME, size, 300, 104, 0xffc9d0d8);
            ask.setSingleLine(true);
            ask.setGravity(android.view.Gravity.CENTER_VERTICAL);
            on.addView(ask, Ui.at(x, y, w - field, h));
            this.field = new Field(c, moves, y + h, "Optional", Feedback.NAME_MOST, false);
            this.field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS | InputType.TYPE_TEXT_VARIATION_PERSON_NAME | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            this.field.setTypeface(Ui.face(300, 106));
            this.field.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size + 1f) * Ui.s);
            // the words end where the cross takes the finger: a tap to correct the last of them would empty it all
            this.field.setPadding(Ui.px(16f), 0, Ui.px(Spots.FINGER), 0);
            on.addView(this.field, this.field.at(x + w - field, y, field, h));
            final float high = h;
            final View cross = new View(c) {
                private final Paint line = Ui.stroke(1.8f, 0xffc9d0d8);

                @Override
                protected void onDraw(Canvas canvas) {
                    canvas.scale(Ui.s, Ui.s);
                    // at the end of the box, and around it is what takes the finger
                    float m = getWidth() / Ui.s - high / 2f, n = getHeight() / Ui.s / 2f, r = 6.5f;
                    canvas.drawLine(m - r, n - r, m + r, n + r, line);
                    canvas.drawLine(m - r, n + r, m + r, n - r, line);
                }
            };
            cross.setContentDescription("Empty the name");
            cross.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Name.this.field.setText("");
                    keep();
                }
            });
            on.addView(cross, Ui.at(x + w - Spots.FINGER, y - (Spots.FINGER - h) / 2f, Spots.FINGER, Spots.FINGER));
            this.field.onChange = new Runnable() {
                @Override
                public void run() {
                    cross.setVisibility(Name.this.field.getText().length() == 0 ? View.INVISIBLE : View.VISIBLE);
                }
            };
            fill();
        }

        /** As it was the last time. */
        void fill() {
            field.setText(Feedback.name(Prefs.of(c)));
            field.onChange.run();
        }

        String said() {
            return field.said();
        }

        /** He sends it: the next time it stands there by itself. */
        void keep() {
            Feedback.name(Prefs.of(c), said());
        }

        void done() {
            if (field.isFocused()) field.done();
        }
    }

    /** Dark squares on white, with the white edge a camera needs, each a whole number of points of the glass. */
    static final class Code extends View {
        private boolean[][] dark;
        private final Paint white = new Paint(), black = new Paint();

        Code(Context c, String link, String says) {
            super(c);
            link(link);
            white.setColor(0xffffffff);
            black.setColor(0xff000000);
            setContentDescription(says);
        }

        void link(String to) {
            dark = to.isEmpty() ? null : Qr.of(to);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (dark == null) return;
            int all = dark.length + 8, one = Math.min(getWidth(), getHeight()) / all, x0 = (getWidth() - one * all) / 2, y0 = (getHeight() - one * all) / 2;
            c.drawRect(x0, y0, x0 + one * all, y0 + one * all, white);
            for (int y = 0; y < dark.length; y++) for (int x = 0; x < dark.length; x++) if (dark[y][x]) {
                int l = x0 + (x + 4) * one, t = y0 + (y + 4) * one;
                c.drawRect(l, t, l + one, t + one, black);
            }
        }
    }

    /** What moves up while the keyboard is there, and stays out of the title. Its places are those of the whole page. */
    static FrameLayout sheet(Context c, LauncherActivity.Page page) {
        final float top = 76f;
        FrameLayout window = new FrameLayout(c), sheet = new FrameLayout(c);
        FrameLayout.LayoutParams at = Ui.at(0f, top, 1024f, 600f - top), all = new FrameLayout.LayoutParams(Ui.W, Ui.H);
        page.v.addView(window, at);
        page.pieces.add(window);
        all.leftMargin = -at.leftMargin;
        all.topMargin = -at.topMargin;
        window.addView(sheet, all);
        return sheet;
    }

    /** A box to write in. While the radio's keyboard is up the page moves so far that it can be seen: the keyboard begins at 318. */
    static final class Field extends EditText {
        /** where the keyboard begins: every radio has its own, so it is measured as soon as it was up once */
        private static float keys = 276f;
        private final View page;
        private final float bottom;
        Runnable onChange;

        /** page: what moves; bottom: where the box ends on it */
        Field(Context c, View page, float bottom, String hint, int longest, boolean number) {
            super(c);
            this.page = page;
            this.bottom = bottom;
            // or the first field on a page would have the cursor before anybody has touched it
            page.setFocusableInTouchMode(true);
            page.setDefaultFocusHighlightEnabled(false);
            setHint(hint);
            setHintTextColor(0xff9da0a4);
            setTextColor(0xffffffff);
            setTextSize(TypedValue.COMPLEX_UNIT_PX, 22f * Ui.s);
            setTypeface(Ui.face(300, 106));
            setIncludeFontPadding(false);
            setSingleLine(true);
            setInputType(number ? InputType.TYPE_CLASS_NUMBER : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            setTypeface(Ui.face(300, 106));
            setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
            setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(longest)});
            setPadding(Ui.px(18f), 0, Ui.px(18f), 0);
            box(false);
            setOnEditorActionListener(new TextView.OnEditorActionListener() {
                @Override
                public boolean onEditorAction(TextView v, int action, KeyEvent e) {
                    done();
                    return true;
                }
            });
            addTextChangedListener(new android.text.TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int a, int b, int d) {
                }

                @Override
                public void onTextChanged(CharSequence s, int a, int b, int d) {
                }

                @Override
                public void afterTextChanged(android.text.Editable e) {
                    if (onChange != null) onChange.run();
                }
            });
        }

        private boolean plain;
        /** so much over and under the box takes the finger too */
        private float around;

        /** The box stands there. */
        FrameLayout.LayoutParams at(float x, float y, float w, float h) {
            around = Math.max(0f, (Spots.FINGER - h) / 2f);
            box(isFocused());
            return Ui.at(x, y - around, w, h + 2f * around);
        }

        /** Without a box: the number stands in the page like any other, and can be tapped. */
        void plain() {
            plain = true;
            setBackground(null);
        }

        private void box(boolean used) {
            if (plain) return;
            GradientDrawable d = new GradientDrawable();
            d.setColor(used ? 0x17ffffff : 0x0fffffff);
            d.setStroke(Math.max(1, Ui.px(used ? 1.6f : 1f)), used ? Theme.cur.acc : 0x4dffffff);
            setBackground(new android.graphics.drawable.InsetDrawable(d, 0, Ui.px(around), 0, Ui.px(around)) {
                /** or Android would take the room for the words from it */
                @Override
                public boolean getPadding(android.graphics.Rect p) {
                    return false;
                }
            });
        }

        @Override
        protected void onFocusChanged(boolean on, int direction, android.graphics.Rect from) {
            super.onFocusChanged(on, direction, from);
            box(on);
            commas(!on);
            if (on) setSelection(getText().length());
            getViewTreeObserver().removeOnGlobalLayoutListener(up);
            if (on) getViewTreeObserver().addOnGlobalLayoutListener(up);
            move(on);
        }

        private void move(boolean on) {
            page.animate().translationY(on ? -Math.max(0f, bottom - keys + 10f) * Ui.s : 0f).setDuration(Ui.d(150)).setStartDelay(0);
        }

        private final android.view.ViewTreeObserver.OnGlobalLayoutListener up = new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                android.graphics.Rect free = new android.graphics.Rect();
                getWindowVisibleDisplayFrame(free);
                float at = (free.bottom - Ui.oy) / Ui.s;
                // the whole screen free = it is not up yet
                if (!isFocused() || at < 100f || at > 480f || Math.abs(at - keys) < 1f) return;
                keys = at;
                move(true);
            }
        };

        /** The keyboard goes, and the page is where it was. */
        void done() {
            InputMethodManager m = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (m != null) m.hideSoftInputFromWindow(getWindowToken(), 0);
            clearFocus();
            page.requestFocus();
        }

        @Override
        public boolean onKeyPreIme(int key, KeyEvent e) {
            if (key == KeyEvent.KEYCODE_BACK && e.getAction() == KeyEvent.ACTION_UP && isFocused()) {
                done();
                return true;
            }
            return super.onKeyPreIme(key, e);
        }

        String said() {
            String s = getText().toString().trim();
            return plain ? s.replace(",", "") : s;
        }

        /** A number stands there with its commas, and without them while it is written. */
        private void commas(boolean on) {
            String s = said();
            if (plain && s.matches("\\d{1,9}")) setText(on ? String.format(java.util.Locale.US, "%,d", Long.parseLong(s)) : s);
        }

        void number(long n) {
            setText(n < 0 ? "" : String.valueOf(n));
            commas(!isFocused());
        }
    }
}
