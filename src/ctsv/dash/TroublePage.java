package ctsv.dash;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The page "Troubleshooting": on top the brakes and stability, with the part to look at, and the battery; under it every
 * computer of the car with its codes in plain words. What the brake computer said last is kept, so it can still be read when
 * the car is off. Reading and clearing are up to Codes and Sender, as before.
 */
final class TroublePage {
    private static final long WAIT_MS = 3200L, SURE_MS = 4000L;
    private static final String ABS = Brakes.MODULE;
    private final LauncherActivity a;
    final LauncherActivity.Page page;
    LauncherActivity.Page from;
    private final TextView sub;
    private final ScrollView scroll;
    private final FrameLayout box;
    private final Words words;
    /** the "Clear codes" buttons, one for each computer that has some */
    private final Map<String, Widgets.Pill> clear = new HashMap<String, Widgets.Pill>();
    /** what the brake computer said last; null = it never answered */
    private List<Brakes.Code> brakes;
    private long brakesAt;
    private boolean asked, reading, silent;
    private String armed, note = "";
    private long armedAt;

    TroublePage(LauncherActivity a) {
        this.a = a;
        page = a.page("Troubleshooting");
        a.title(page, "Troubleshooting");
        sub = a.sub(page, "");
        box = new FrameLayout(a);
        words = new Words();
        box.addView(words, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setFillViewport(true);
        scroll.addView(box, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.v.addView(scroll, Ui.at(0f, TOP, 1024f, 412f));
        page.pieces.add(scroll);
        a.pillIn(page.v, page.pieces, "Read again", 828f, 21f, 156f, 46f, new Runnable() {
            @Override
            public void run() {
                note = "";
                scroll.scrollTo(0, 0);
                read();
            }
        }).big(18f);
        SharedPreferences sp = Prefs.of(a);
        brakes = Brakes.read(sp.getString(Brakes.LAST, null));
        brakesAt = sp.getLong(Brakes.LAST_AT, 0L);
        // a few thousand lines: read before somebody waits for them
        new Thread("code book") {
            @Override
            public void run() {
                CodeBook.read();
            }
        }.start();
    }

    void open(LauncherActivity.Page from) {
        // from the page itself nothing changes
        if (from != page) this.from = from;
        note = "";
        armed = null;
        a.go(page);
        scroll.scrollTo(0, 0);
        read();
    }

    /** It comes to the front: what stands there as "Now" goes on with the car. */
    void shown() {
        look.run();
    }

    private final Runnable look = new Runnable() {
        @Override
        public void run() {
            a.h.removeCallbacks(this);
            if (a.cur != page) return;
            if (!volts().equals(battery)) batteryAgain();
            a.h.postDelayed(this, 1000L);
        }
    };

    /** Asks the car. Also without the page: a warning about the brakes came on, and the codes tell most right then. */
    void read() {
        silent = false;
        if (Car.demoNow()) {
            asked = reading = false;
            fill();
            return;
        }
        asked = Codes.reading || Codes.readAll();
        reading = asked;
        fill();
        if (!asked) return;
        a.h.removeCallbacks(over);
        a.h.postDelayed(over, WAIT_MS);
    }

    private final Runnable over = new Runnable() {
        @Override
        public void run() {
            if (!reading) return;
            reading = false;
            silent = !take();
            fill();
        }
    };

    /** Something about the codes has changed: an answer, the end of the time for answers, a clear. */
    void changed() {
        if (!Codes.reading && Codes.readAt != 0) take();
        if (a.cur == page) fill();
    }

    /** Whoever asked for the codes: what the brake computer said is kept. */
    private boolean take() {
        List<String> l = Codes.found.get(ABS);
        if (l == null) return false;
        List<Brakes.Code> said = said(ABS);
        String s = Brakes.save(said);
        brakes = said;
        brakesAt = System.currentTimeMillis();
        SharedPreferences sp = Prefs.of(a);
        // the same answer comes in many times while the others still talk
        if (!s.equals(sp.getString(Brakes.LAST, null)) || Math.abs(brakesAt - sp.getLong(Brakes.LAST_AT, 0L)) > 60000L)
            sp.edit().putString(Brakes.LAST, s).putLong(Brakes.LAST_AT, brakesAt).apply();
        return true;
    }

    private static List<Brakes.Code> said(String module) {
        List<Brakes.Code> l = new ArrayList<Brakes.Code>();
        for (String c : Codes.found.get(module)) l.add(new Brakes.Code(c, Codes.current(module, c)));
        return Brakes.order(l);
    }

    private LinkedHashMap<String, List<Brakes.Code>> all() {
        if (Car.demoNow()) return TroubleWords.demo();
        LinkedHashMap<String, List<Brakes.Code>> m = new LinkedHashMap<String, List<Brakes.Code>>();
        for (String module : Codes.found.keySet()) m.put(module, said(module));
        return m;
    }

    // ---------- clearing ----------

    /** Twice within four seconds, one computer at a time, and only while the car stands. */
    private void tapClear(final String module) {
        note = "";
        long now = android.os.SystemClock.elapsedRealtime();
        if (!module.equals(armed) || now - armedAt > SURE_MS) {
            armed = module;
            armedAt = now;
            fill();
            a.h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    fill();
                }
            }, SURE_MS + 100L);
            return;
        }
        armed = null;
        if (Car.demoNow()) note = "Demo data is on: nothing goes to the car.";
        else if (Car.moving()) note = Same.PARKED;
        else if (!Codes.clear(module)) note = Sender.why();
        else a.h.postDelayed(new Runnable() {
            @Override
            public void run() {
                read();
            }
        }, 3200L);
        fill();
    }

    private Widgets.Pill clearPill(final String module) {
        Widgets.Pill p = clear.get(module);
        if (p == null) {
            p = new Widgets.Pill(a, "Clear codes");
            p.big(18f);
            p.setClickable(true);
            p.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tapClear(module);
                }
            });
            clear.put(module, p);
            box.addView(p);
        }
        boolean sure = module.equals(armed) && android.os.SystemClock.elapsedRealtime() - armedAt <= SURE_MS;
        String done = Car.demoNow() ? null : Codes.cleared.get(module);
        p.set(sure ? "Tap again to clear" : done != null ? done : "Clear codes", sure);
        return p;
    }

    // ---------- what it shows ----------

    private static final float TOP = 100f, LEFT = 40f, RIGHT = 984f, IN = 80f, SPLIT = 700f, SIDE = 740f, ROW = 700f, PILL_W = 178f, PILL_H = 46f;

    private void fill() {
        LinkedHashMap<String, List<Brakes.Code>> found = all();
        boolean demoNow = Car.demoNow(), here = demoNow || CarLink.open();
        List<Brakes.Code> abs = found.containsKey(ABS) ? found.get(ABS) : reading ? null : brakes;
        String when = brakesAt == 0L ? "" : new SimpleDateFormat("MMM d, h:mm a", Locale.US).format(new Date(brakesAt));
        String s = TroubleWords.sub(note, reading, demoNow, asked, here, found, brakes == null ? "" : when);
        if (!s.contentEquals(sub.getText())) sub.setText(s);
        words.begin();
        for (Widgets.Pill p : clear.values()) p.setVisibility(View.INVISIBLE);
        // an answer from an earlier time: what was there then may be gone, and there is nobody to clear it
        boolean past = !demoNow && !asked, old = past || !found.containsKey(ABS);
        words.split = battery();
        batteryEnd = words.what.size();
        String first = TroubleWords.first(abs, found);
        boolean brake = first.equals(ABS), oldFirst = brake ? old : past;
        List<Brakes.Code> top = brake ? abs : found.get(first);
        float y = Math.max(firstPart(first, top, here, oldFirst, when), words.split);
        words.rule(y);
        if (top != null) for (int i = 1; i < top.size(); i++) y = code(top.get(i), first, y, oldFirst);
        for (Map.Entry<String, List<Brakes.Code>> m : found.entrySet()) {
            if (m.getKey().equals(first) || m.getValue().isEmpty()) continue;
            words.text(Codes.name(m.getKey()), LEFT, y + 47f, words.computer);
            if (!past) put(clearPill(m.getKey()), RIGHT - PILL_W, y + 16f);
            y += 66f;
            for (Brakes.Code c : m.getValue()) y = code(c, m.getKey(), y, past);
        }
        y = names("NO CODES", found, y, true, first);
        y = names("NO ANSWER", found, y, false, first);
        words.end(y + 16f);
    }

    private void put(Widgets.Pill p, float x, float y) {
        p.setLayoutParams(Ui.in(x, y, PILL_W, PILL_H));
        p.setVisibility(View.VISIBLE);
        p.bringToFront();
    }

    /** The one part to look at first, large: of the brakes and stability, or of the first computer that has a code. */
    private float firstPart(String module, List<Brakes.Code> abs, boolean here, boolean old, String when) {
        words.text(module.equals(ABS) ? "BRAKES AND STABILITY" : Codes.name(module).toUpperCase(Locale.US), LEFT - 2f, 32f, words.label);
        float w = SPLIT - LEFT - 36f;
        String[] says = TroubleWords.brakes(abs, reading, here, !old ? "" : when.isEmpty() ? "earlier" : when);
        if (abs == null || abs.isEmpty()) {
            words.fit(says[0], LEFT - 2f, 86f, w);
            return Math.max(190f, words.block(says[1], LEFT, 104f, w) + 16f);
        }
        Brakes.Code c = abs.get(0);
        CodeBook.Entry e = CodeBook.of(c.code, module);
        if (!module.equals(ABS)) says = new String[]{CodeBook.title(c.code, module), CodeBook.means(c.code, module)};
        words.text(old && !when.isEmpty() ? "Read " + when + ". Look at this first" : "Look at this first", LEFT, 62f, words.soft);
        words.fit(says[0], LEFT - 2f, 112f, w);
        float y = words.block(says[1], LEFT, 126f, w);
        if (e != null && !e.part.isEmpty()) y = words.small(e.name, LEFT, y, w);
        y += 12f;
        if (!old) put(clearPill(module), SPLIT - 36f - PILL_W, y);
        String is = TroubleWords.status(c.now, old);
        words.dot(c.now && !old, 50f, y + 23f);
        words.text(is, 72f, y + 31f, words.status);
        words.text(c.code, 72f + words.status.measureText(is) + 26f, y + 31f, words.status);
        return y + PILL_H + 18f;
    }

    /** what stands there for the battery, and how much of the page it is */
    private String battery = "";
    private int batteryEnd;

    private static String volts(float v) {
        return Float.isNaN(v) ? "--" : String.format(Locale.US, "%.1f V", v);
    }

    private static float low() {
        return Car.demoNow() ? 10.4f : CarLink.startVolts();
    }

    private static String volts() {
        return volts(Car.batteryV) + " " + volts(low()) + " " + (Car.demoNow() ? 0L : CarLink.startVoltsAt());
    }

    /** The rest of the page stays as it was put together: the car says this every few seconds. */
    private void batteryAgain() {
        List<Object[]> rest = new ArrayList<Object[]>(words.what.subList(batteryEnd, words.what.size()));
        float was = words.split;
        words.begin();
        words.split = battery();
        if (words.split != was) {
            fill();
            return;
        }
        batteryEnd = words.what.size();
        words.what.addAll(rest);
        words.invalidate();
    }

    private float battery() {
        battery = volts();
        words.text("BATTERY", SIDE - 2f, 32f, words.label);
        float low = low();
        words.fit(volts(Car.batteryV), SIDE - 2f, 86f, RIGHT - SIDE);
        words.text("Now", SIDE, 112f, words.soft);
        words.text(volts(low), SIDE, 158f, words.status);
        words.text("Lowest while starting", SIDE, 184f, words.soft);
        long at = Car.demoNow() ? 0L : CarLink.startVoltsAt();
        if (at == 0L || Float.isNaN(low)) return 206f;
        words.text(new SimpleDateFormat("MMM d, h:mm a", Locale.US).format(new Date(at)), SIDE, 208f, words.gray);
        return 226f;
    }

    /** One code: what it is about, what that means, GM's name for it, and the number. */
    private float code(Brakes.Code c, String module, float y, boolean old) {
        CodeBook.Entry e = CodeBook.of(c.code, module);
        words.dot(c.now && !old, 52f, y + 33f);
        words.title(CodeBook.title(c.code, module), IN, y + 42f, ROW);
        words.right(c.code, RIGHT, y + 42f, words.number);
        words.right(TroubleWords.status(c.now, old), RIGHT, y + 70f, words.softRight);
        float at = words.block(CodeBook.means(e), IN, y + 52f, ROW);
        if (e != null && !e.part.isEmpty()) at = words.small(e.name, IN, at, ROW);
        at = Math.max(at, y + 82f) + 14f;
        words.rule(at);
        return at;
    }

    private float names(String head, Map<String, List<Brakes.Code>> found, float y, boolean answered, String first) {
        List<String> l = TroubleWords.names(found, answered, first);
        // nobody was asked yet, or they are still answering
        if (l.isEmpty() || (!answered && (found.isEmpty() || reading))) return y;
        words.text(head, LEFT - 2f, y + 36f, words.label);
        y = words.block(TextUtils.join(", ", l) + (answered ? "." : ". Some only answer with the engine running."), LEFT, y + 48f, RIGHT - LEFT);
        return y + 6f;
    }

    /** The text of the page. It is put together once when something changes, and only drawn while it scrolls. */
    private final class Words extends View {
        final Paint label = Ui.paint(18f, 400, 100, 0xff8d96a0, Paint.Align.LEFT),
                status = Ui.paint(26f, 300, 106, Ui.WHITE, Paint.Align.LEFT), soft = Ui.paint(18f, 300, 106, 0xffc9d0d8, Paint.Align.LEFT),
                softRight = Ui.paint(18f, 300, 106, 0xffc9d0d8, Paint.Align.RIGHT), number = Ui.paint(28f, 250, 118, Ui.WHITE, Paint.Align.RIGHT),
                computer = Ui.paint(28f, 250, 118, Ui.WHITE, Paint.Align.LEFT), gray = Ui.paint(18f, 300, 106, 0xff8d96a0, Paint.Align.LEFT);
        private final Paint big = Ui.paint(46f, 250, 118, Ui.WHITE, Paint.Align.LEFT), row = Ui.paint(27f, 300, 106, Ui.WHITE, Paint.Align.LEFT), line = new Paint(),
                light = new Paint(Paint.ANTI_ALIAS_FLAG), ring = Ui.stroke(2f, 0xff9aa3ad);
        private final TextPaint body = new TextPaint(Ui.paint(20f, 300, 106, 0xffc9d0d8, Paint.Align.LEFT)), fine = new TextPaint(Ui.paint(18f, 300, 100, 0xff8d96a0, Paint.Align.LEFT));
        private final ArrayList<Object[]> what = new ArrayList<Object[]>();
        private float high;
        /** how far down the battery goes */
        float split;

        Words() {
            super(a);
            label.setLetterSpacing(0.22f);
            line.setColor(0x1affffff);
            light.setColor(Ui.AMBER);
        }

        void begin() {
            what.clear();
        }

        void end(float height) {
            if (height != high) {
                high = height;
                requestLayout();
            }
            invalidate();
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), Math.max(MeasureSpec.getSize(h), Ui.px(high)));
        }

        void text(String s, float x, float base, Paint p) {
            what.add(new Object[]{'t', x, base, s, p});
        }

        void right(String s, float x, float base, Paint p) {
            text(s, x, base, p);
        }

        /** As large as it fits, down to a size that can still be read from the seat. */
        void fit(String s, float x, float base, float width) {
            text(s, x, base, small(big, 46f, 28f, s, width));
        }

        void title(String s, float x, float base, float width) {
            text(s, x, base, small(row, 27f, 20f, s, width));
        }

        private Paint small(Paint p, float size, float least, String s, float width) {
            p.setTextSize(size);
            float w = p.measureText(s);
            if (w <= width) return p;
            Paint q = new Paint(p);
            q.setTextSize(Math.max(least, size * width / w));
            return q;
        }

        float block(String s, float x, float top, float width) {
            return lines(s, x, top, width, body);
        }

        float small(String s, float x, float top, float width) {
            return lines(s, x, top + 2f, width, fine);
        }

        private float lines(String s, float x, float top, float width, TextPaint p) {
            if (s.isEmpty()) return top;
            StaticLayout l = StaticLayout.Builder.obtain(s, 0, s.length(), p, Math.round(width)).setIncludePad(false).setLineSpacing(0f, 0.84f)
                    .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY).build();
            what.add(new Object[]{'b', x, top, l});
            return top + l.getHeight();
        }

        void dot(boolean now, float x, float y) {
            what.add(new Object[]{now ? 'n' : 'o', x, y});
        }

        void rule(float y) {
            what.add(new Object[]{'r', LEFT, y});
        }

        @Override
        protected void onDraw(Canvas c) {
            c.scale(Ui.s, Ui.s);
            c.drawRect(SPLIT, 14f, SPLIT + 1f, split - 10f, line);
            for (Object[] o : what) {
                float x = (Float) o[1], y = (Float) o[2];
                switch ((Character) o[0]) {
                    case 't':
                        c.drawText((String) o[3], x, y, (Paint) o[4]);
                        break;
                    case 'b':
                        c.save();
                        c.translate(x, y);
                        ((StaticLayout) o[3]).draw(c);
                        c.restore();
                        break;
                    case 'n':
                        c.drawCircle(x, y, 9f, light);
                        break;
                    case 'o':
                        c.drawCircle(x, y, 8f, ring);
                        break;
                    default:
                        c.drawRect(LEFT, y, RIGHT, y + 1f, line);
                }
            }
        }
    }
}
