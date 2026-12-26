package ctsv.notify;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Insets;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

/** The app: four places in the bar at the bottom, and two pages that open over them. */
public class MainActivity extends Activity {
    /** One page. It is made once and filled again whenever something has changed. */
    abstract static class Page {
        final MainActivity a;
        final Look k;
        View view;

        Page(MainActivity a) {
            this.a = a;
            k = a.look;
        }

        abstract View make();

        abstract void fill();

        /** it comes to the front, and it is not there any more (another page, another app, the screen off) */
        void shown() {
        }

        void left() {
        }

        /** true when it was for the page itself */
        boolean back() {
            return false;
        }

        void answered(String[] names, int[] results) {
        }
    }

    static final String PAGE = "page";
    static final int HOME = 0, CODES = 1, MESSAGES = 2, SETUP = 3, LIGHTS = 4, CODE = 5;
    private static final int FADE_MS = 150;

    Look look;
    final Handler h = new Handler(Looper.getMainLooper());
    private final Page[] pages = new Page[6];
    private final ImageView[] icons = new ImageView[4];
    private final Look.Text[] words = new Look.Text[4];
    private final View[] marks = new View[4];
    private FrameLayout root, stage;
    private LinearLayout tabs;
    private View need;
    private int now = -1;
    private boolean front;
    private Insets bars = Insets.NONE;

    private final Runnable changed = this::fill;
    /** times and the running light show move on without a word from the radio */
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            fill();
            h.postDelayed(this, 1000);
        }
    };
    private final OnBackInvokedCallback back = this::back;
    private boolean backOurs;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Body.start(this);
        look = new Look(this);
        edges(this, look);

        root = new FrameLayout(this);
        root.setBackgroundColor(look.page);
        stage = new FrameLayout(this);
        root.addView(stage);
        makeTabs();
        root.setOnApplyWindowInsetsListener((v, i) -> {
            bars = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            Insets keys = i.getInsets(WindowInsets.Type.ime());
            place(Math.max(bars.bottom, keys.bottom));
            return WindowInsets.CONSUMED;
        });
        setContentView(root);
        int page = saved != null ? saved.getInt(PAGE, HOME) : asked(getIntent());
        go(page < 0 || page >= pages.length ? HOME : page);
    }

    /** Any app can open this one: only the two pages its own notifications lead to, and both do nothing by themselves. Codes would ask the car. */
    private static int asked(Intent i) {
        return i != null && i.getIntExtra(PAGE, HOME) == LIGHTS ? LIGHTS : HOME;
    }

    /** Draws under the system's bars, whose icons get the color that can be read. */
    static void edges(Activity a, Look k) {
        a.getWindow().setDecorFitsSystemWindows(false);
        WindowInsetsController c = a.getWindow().getDecorView().getWindowInsetsController();
        int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if (c != null) c.setSystemBarsAppearance(k.dark ? 0 : light, light);
    }

    private void place(int bottom) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Look.FULL, Look.FULL);
        boolean bar = now <= SETUP;
        p.setMargins(bars.left, bars.top, bars.right, bar ? bars.bottom + look.dp(64) : bottom);
        stage.setLayoutParams(p);
        p = new FrameLayout.LayoutParams(Look.FULL, look.dp(64) + bars.bottom, Gravity.BOTTOM);
        tabs.setPadding(bars.left, 0, bars.right, bars.bottom);
        tabs.setLayoutParams(p);
        tabs.setVisibility(bar ? View.VISIBLE : View.GONE);
    }

    private void makeTabs() {
        int[] drawable = {R.drawable.i_home, R.drawable.i_codes, R.drawable.i_bell, R.drawable.i_sliders};
        String[] name = {"Home", "Codes", "Messages", "Set up"};
        tabs = look.row();
        tabs.setBackground(new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{
                new android.graphics.drawable.ColorDrawable(look.page), new Top(look)}));
        for (int i = 0; i < 4; i++) {
            final int page = i;
            FrameLayout f = new FrameLayout(this);
            LinearLayout l = look.column();
            l.setGravity(Gravity.CENTER_HORIZONTAL);
            icons[i] = look.icon(drawable[i], 24, look.dim);
            l.addView(icons[i]);
            words[i] = look.spaced(look.text(name[i], 12, 16, 500, look.dim), 0.017f);
            words[i].setSingleLine();
            l.addView(words[i], look.at(Look.WRAP, Look.WRAP, 3));
            f.addView(l, new FrameLayout.LayoutParams(Look.WRAP, Look.WRAP, Gravity.CENTER));
            marks[i] = new View(this);
            marks[i].setBackgroundColor(look.accent);
            f.addView(marks[i], new FrameLayout.LayoutParams(look.dp(40), look.dp(2), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
            if (i == SETUP) {
                need = new View(this);
                need.setBackground(look.shape(look.amber, 0, 0, 4));
                FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(look.dp(7), look.dp(7), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
                p.topMargin = look.dp(12);
                p.leftMargin = look.dp(13.5f);
                f.addView(need, p);
            }
            f.setClickable(true);
            f.setContentDescription(name[i]);
            f.setOnClickListener(v -> go(page));
            tabs.addView(f, new LinearLayout.LayoutParams(0, look.dp(64), 1f));
        }
        root.addView(tabs);
    }

    /** the line on top of the bar */
    private static final class Top extends android.graphics.drawable.Drawable {
        private final Look k;
        private final android.graphics.Paint p = new android.graphics.Paint();

        Top(Look k) {
            this.k = k;
            p.setColor(k.line);
        }

        @Override
        public void draw(android.graphics.Canvas c) {
            c.drawRect(getBounds().left, 0, getBounds().right, k.px(1), p);
        }

        @Override
        public void setAlpha(int a) {
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter f) {
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    private Page make(int page) {
        switch (page) {
            case CODES: return new CodesPage(this);
            case MESSAGES: return new MessagesPage(this);
            case SETUP: return new SetupPage(this);
            case LIGHTS: return new LightsPage(this);
            case CODE: return new CodePage(this);
            default: return new HomePage(this);
        }
    }

    void go(int page) {
        if (page < 0 || page >= pages.length || page == now) return;
        Page old = now < 0 ? null : pages[now];
        now = page;
        // the code is in no picture of the screen, also not in the one Android keeps for its list of apps
        if (page == CODE) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if (old != null) {
            if (front) old.left();
            old.view.animate().cancel();
            old.view.setVisibility(View.GONE);
        }
        if (pages[page] == null) {
            pages[page] = make(page);
            pages[page].view = pages[page].make();
            stage.addView(pages[page].view, new FrameLayout.LayoutParams(Look.FULL, Look.FULL));
        }
        place(bars.bottom);
        fill();
        View v = pages[page].view;
        v.setVisibility(View.VISIBLE);
        if (old != null) {
            v.setAlpha(0f);
            v.animate().alpha(1f).setDuration(FADE_MS).setInterpolator(new LinearInterpolator());
        }
        if (front) pages[page].shown();
        backs();
    }

    /** Android asks whoever has said so before the gesture: on Home it closes the app by itself. */
    void backs() {
        boolean ours = now != HOME || ((HomePage) pages[HOME]).sheetUp();
        if (ours == backOurs) return;
        backOurs = ours;
        OnBackInvokedDispatcher d = getOnBackInvokedDispatcher();
        if (ours) d.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, back);
        else d.unregisterOnBackInvokedCallback(back);
    }

    void back() {
        if (pages[now].back()) return;
        go(now == CODE ? SETUP : HOME);
    }

    private void fill() {
        if (now < 0) return;
        pages[now].fill();
        for (int i = 0; i < 4; i++) {
            int c = i == now ? look.strong : look.dim;
            icons[i].setColorFilter(c);
            words[i].color(c);
            marks[i].setVisibility(i == now ? View.VISIBLE : View.INVISIBLE);
        }
        need.setVisibility(SetupPage.open(this) ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        front = Body.front = true;
        // what may be allowed or not any more since the last time
        Body.start(this);
        Words.hours24 = android.text.format.DateFormat.is24HourFormat(this);
        Radio.watch(changed);
        h.post(tick);
        pages[now].shown();
    }

    @Override
    protected void onPause() {
        front = Body.front = false;
        pages[now].left();
        Radio.unwatch(changed);
        h.removeCallbacks(tick);
        super.onPause();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (i.hasExtra(PAGE)) go(asked(i));
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt(PAGE, now);
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] names, int[] results) {
        super.onRequestPermissionsResult(request, names, results);
        pages[now].answered(names, results);
        fill();
    }

    void open(Intent i) {
        try {
            startActivity(i);
        } catch (RuntimeException e) {
            say("I can't open that page on your phone. Look in its settings.");
        }
    }

    void say(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    /** A page that is longer than the screen scrolls; a shorter one is as high as the screen. */
    static android.widget.ScrollView scroll(View inside) {
        android.widget.ScrollView s = new android.widget.ScrollView(inside.getContext());
        s.setFillViewport(true);
        s.setVerticalScrollBarEnabled(false);
        s.setClipToPadding(false);
        s.addView(inside, new ViewGroup.LayoutParams(Look.FULL, Look.WRAP));
        return s;
    }

    static void show(View v, boolean yes) {
        int to = yes ? View.VISIBLE : View.GONE;
        if (v.getVisibility() != to) v.setVisibility(to);
    }

    static void center(TextView v) {
        v.setGravity(Gravity.CENTER_HORIZONTAL);
    }
}
