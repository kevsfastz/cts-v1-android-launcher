package ctsv.notify;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.LineHeightSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The look of the app: colors for dark and light, the launcher's font, and the few pieces every page is made of. */
final class Look {
    final Context c;
    final boolean dark;
    final int page, strong, text, soft, dim, line, edge, fill, press, accent, amber, main, onMain, knob, live;

    Look(Context c) {
        this.c = c;
        dark = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        page = dark ? 0xff08090a : 0xfff4f5f6;
        strong = dark ? 0xffffffff : 0xff000000;
        text = dark ? 0xffe9ebed : 0xff0e1012;
        soft = dark ? 0xffcbcdd0 : 0xff2f3338;
        dim = dark ? 0xff909396 : 0xff5b6066;
        line = dark ? 0x1fffffff : 0x24000000;
        edge = dark ? 0x33ffffff : 0x4d000000;
        fill = dark ? 0x0dffffff : 0x0a000000;
        press = dark ? 0x24ffffff : 0x1a000000;
        accent = dark ? 0xff45d2ff : 0xff0a5fc2;
        amber = dark ? 0xfff5a800 : 0xff8f5200;
        main = dark ? 0xffeceef0 : 0xff0e1012;
        onMain = dark ? 0xff0a0b0c : 0xffffffff;
        knob = dark ? 0xff08090a : 0xffffffff;
        live = dark ? 0x2445d2ff : 0x1f0a5fc2;
    }

    int dp(float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    float px(float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    /** grows with the phone's own text size */
    int sp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, c.getResources().getDisplayMetrics()));
    }

    private static Typeface light, normal, medium;

    Typeface font(int weight) {
        if (light == null) {
            light = font(c, 300);
            normal = font(c, 400);
            medium = font(c, 500);
        }
        return weight <= 300 ? light : weight <= 400 ? normal : medium;
    }

    private static Typeface font(Context c, int weight) {
        return new Typeface.Builder(c.getAssets(), "saira.ttf").setFontVariationSettings("'wght' " + weight + ", 'wdth' 100").build();
    }

    // ---------- text ----------

    /** A line is as high as the design says, with the letters in the middle of it. */
    private static final class High implements LineHeightSpan {
        private final int high;

        High(int high) {
            this.high = high;
        }

        @Override
        public void chooseHeight(CharSequence t, int from, int to, int above, int below, Paint.FontMetricsInt f) {
            int more = high - (f.descent - f.ascent), top = Math.floorDiv(more, 2);
            f.ascent -= top;
            f.descent += more - top;
            f.top = f.ascent;
            f.bottom = f.descent;
        }
    }

    static final class Text extends TextView {
        private int high;

        Text(Context c) {
            super(c);
        }

        @Override
        public void setText(CharSequence t, BufferType type) {
            if (high > 0 && t != null && t.length() > 0) {
                SpannableString s = new SpannableString(t);
                s.setSpan(new High(high), 0, t.length(), Spanned.SPAN_INCLUSIVE_INCLUSIVE);
                super.setText(s, BufferType.SPANNABLE);
            } else super.setText(t, type);
        }

        /** Only when it is another one: a page is filled again every two seconds. */
        void say(String t) {
            if (!t.contentEquals(getText())) setText(t);
        }

        void color(int color) {
            if (getCurrentTextColor() != color) setTextColor(color);
        }
    }

    Text text(String t, float size, float high, int weight, int color) {
        Text v = new Text(c);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        v.high = sp(high);
        v.setTypeface(font(weight));
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        v.setText(t);
        return v;
    }

    Text spaced(Text v, float em) {
        v.setLetterSpacing(em);
        return v;
    }

    Text title(String t) {
        return spaced(text(t, 36, 44, 300, strong), 0.011f);
    }

    // ---------- laying out ----------

    LinearLayout column() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        // the last line of a text beside a button must not pull the button down
        l.setBaselineAligned(false);
        return l;
    }

    static final int FULL = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    /** w and h in dp, or FULL or WRAP; above in dp */
    LinearLayout.LayoutParams at(float w, float h, float above) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w < 0 ? (int) w : dp(w), h < 0 ? (int) h : dp(h));
        p.topMargin = dp(above);
        return p;
    }

    LinearLayout.LayoutParams rest(float h) {
        return new LinearLayout.LayoutParams(0, h < 0 ? (int) h : dp(h), 1f);
    }

    /** A line of one pixel of the design. */
    View line() {
        View v = new View(c);
        v.setBackgroundColor(line);
        return v;
    }

    // ---------- pieces ----------

    ImageView icon(int drawable, float size, int color) {
        ImageView v = new ImageView(c);
        v.setImageResource(drawable);
        v.setColorFilter(color);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setLayoutParams(at(size, size, 0));
        return v;
    }

    Drawable shape(int color, int edge, float edgeDp, float round) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        if (edge != 0) d.setStroke(Math.max(1, dp(edgeDp)), edge);
        d.setCornerRadius(px(round));
        return d;
    }

    private Drawable pressed(Drawable up, Drawable down) {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_pressed, android.R.attr.state_enabled}, down);
        d.addState(new int[]{}, up);
        return d;
    }

    /** A button: high in dp, its word, an icon or 0. The one main button of a page is filled. */
    static final class Pill extends LinearLayout {
        final Text word;
        private final ImageView icon;
        private final Look k;

        Pill(Look k, String t, int drawable, float high, float size, float side) {
            super(k.c);
            this.k = k;
            setGravity(Gravity.CENTER);
            setPadding(k.dp(side), 0, k.dp(side), 0);
            icon = drawable == 0 ? null : k.icon(drawable, 20, k.text);
            if (icon != null) addView(icon);
            word = k.spaced(k.text(t, size, 24, 500, k.text), 0.012f);
            word.setSingleLine();
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(WRAP, WRAP);
            if (icon != null) p.leftMargin = k.dp(8);
            addView(word, p);
            setMinimumHeight(k.dp(high));
            setClickable(true);
            setFocusable(true);
            round = high / 2;
            main(false);
        }

        private final float round;

        Pill main(boolean on) {
            int c = on ? k.onMain : k.text;
            word.color(c);
            if (icon != null) icon.setColorFilter(c);
            setBackground(on ? k.pressed(k.shape(k.main, 0, 0, round), k.shape(k.main & 0xccffffff, 0, 0, round))
                    : k.pressed(k.shape(k.fill, k.edge, 1, round), k.shape(k.press, k.edge, 1, round)));
            return this;
        }

        Pill tap(final Runnable r) {
            setOnClickListener(v -> r.run());
            return this;
        }

        Pill can(boolean yes) {
            setEnabled(yes);
            setAlpha(yes ? 1f : 0.35f);
            return this;
        }
    }

    /** "Cancel": only the word. */
    Text word(String t, final Runnable r) {
        Text v = text(t, 16, 24, 500, soft);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(48));
        v.setClickable(true);
        v.setFocusable(true);
        v.setOnClickListener(x -> r.run());
        return v;
    }

    /** On or off. The whole row around it is what is touched. */
    static final class Switch extends View {
        private final Look k;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean on;

        Switch(Look k) {
            super(k.c);
            this.k = k;
            setLayoutParams(k.at(50, 28, 0));
        }

        void set(boolean on) {
            if (this.on == on) return;
            this.on = on;
            invalidate();
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float w = k.px(50), h = k.px(28), e = k.px(1), r = h / 2;
            p.setStyle(on ? Paint.Style.FILL : Paint.Style.STROKE);
            p.setStrokeWidth(e);
            p.setColor(on ? k.accent : k.edge);
            float i = on ? 0 : e / 2;
            c.drawRoundRect(i, i, w - i, h - i, r, r, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(on ? k.knob : k.dim);
            c.drawCircle(on ? k.px(37) : k.px(14), r, on ? k.px(9) : k.px(8), p);
        }
    }

    /** The line every page with the car's values begins with: connected now, or since when not. */
    static final class Line extends LinearLayout {
        private final Look k;
        private final View dot, bar;
        private final Text word, also;
        private boolean on, drawn;

        Line(Look k) {
            super(k.c);
            this.k = k;
            setGravity(Gravity.CENTER_VERTICAL);
            setBaselineAligned(false);
            dot = new View(k.c);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(k.dp(8), k.dp(8));
            p.rightMargin = k.dp(10);
            addView(dot, p);
            word = k.text("", 16, 24, 400, k.soft);
            word.setSingleLine();
            addView(word);
            bar = new View(k.c);
            bar.setBackgroundColor(k.edge);
            p = new LinearLayout.LayoutParams(Math.max(1, k.dp(1)), k.dp(12));
            p.leftMargin = p.rightMargin = k.dp(10);
            addView(bar, p);
            also = k.text("", 16, 24, 400, k.soft);
            also.setSingleLine();
            also.setEllipsize(android.text.TextUtils.TruncateAt.END);
            addView(also);
        }

        void set(boolean on, String word, String also) {
            this.word.say(word);
            this.also.say(also);
            bar.setVisibility(also.isEmpty() ? GONE : VISIBLE);
            if (drawn && this.on == on) return;
            this.on = on;
            drawn = true;
            this.word.color(on ? k.accent : k.soft);
            dot.setBackground(on ? k.shape(k.accent, 0, 0, 4) : k.shape(0, k.dim, 1.5f, 4));
        }

        /** The words every page uses. also: what is said while it is connected. */
        void set(String also) {
            if (Radio.old()) set(true, "Connected", "The radio needs the new version");
            else if (Radio.here()) set(true, "Connected", also);
            else set(false, "Not connected", Radio.last().at > 0 ? "Last seen " + Words.when(Radio.last().at, System.currentTimeMillis()) : "");
        }
    }

    /** The bar of a page that is under another one. */
    LinearLayout bar(String title, int drawable, String what, final Runnable back) {
        LinearLayout l = row();
        ImageView v = icon(drawable, 48, text);
        v.setPadding(dp(12), dp(12), dp(12), dp(12));
        v.setContentDescription(what);
        v.setClickable(true);
        v.setBackground(pressed(shape(0, 0, 0, 24), shape(press, 0, 0, 24)));
        v.setOnClickListener(x -> back.run());
        l.addView(v);
        Text t = spaced(text(title, 20, 28, 400, strong), 0.01f);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(WRAP, WRAP);
        p.leftMargin = dp(4);
        l.addView(t, p);
        return l;
    }

    /** A large tick in a circle: it is done. */
    View tick(float size, float icon) {
        android.widget.FrameLayout f = new android.widget.FrameLayout(c);
        f.setBackground(shape(0, accent, 1.5f, size / 2));
        ImageView v = icon(R.drawable.i_check_big, icon, accent);
        f.addView(v, new android.widget.FrameLayout.LayoutParams(dp(icon), dp(icon), Gravity.CENTER));
        return f;
    }
}
