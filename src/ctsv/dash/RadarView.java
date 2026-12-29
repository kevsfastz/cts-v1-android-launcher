package ctsv.dash;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The map around the car with the rain on it: the newest pictures one after the other, half a second each, the newest one longer.
 *
 * It has to run on a radio with 1 GB and four slow cores. So what is unpacked is kept small: a radar picture as a RainFrame with a byte a
 * point, all lines of the map as one picture with a byte a point. Only two are pictures as Android wants them, the one on the glass and
 * the one that is made ready for the next turn. That is 5 MB with all six, and at most 7 while a picture is read. All of it goes when the
 * page is left. Nothing here is read or made ready on the main thread, and all of it one after the other.
 */
final class RadarView extends View {
    private static final long STEP_MS = 500L, HOLD_MS = 1500L;
    private static final double NEAREST = 6;
    /** the lines of the map where they are brightest. What is seen of them on the ground is 4.6 to 1, what a road in a car needs, and more in the middle of an interstate */
    private static final int ROAD = 0xffbbcce2;

    /** What was unpacked of one piece of the map. */
    private static final class Layer {
        final RainMap.Box box;
        final Map<Long, RainFrame> rain = new HashMap<Long, RainFrame>();
        /** the roads and the coast in one, only how bright they are; and which of them are in it */
        Bitmap lines;
        final boolean[] in = new boolean[2];

        Layer(RainMap.Box box) {
            this.box = box;
        }
    }

    /** One for all of these views: they are never on the glass at the same time. before: another step or piece, shown until the new one is there */
    private static Layer now, before;
    /** the picture on the glass, and the one for the next turn */
    private static Bitmap front, back;
    /** what is on the glass: of which piece, of what time, and whether it is only clear sky */
    private static Layer of;
    private static long shown;
    private static boolean clear;
    /** the time the loop is at */
    private static long want;
    private static boolean busy;
    /** counts up when all is let go: what is still being unpacked is not kept then */
    private static int turn;
    /** Android is short of memory: only the newest one, until the page is opened again */
    private static boolean few;
    /** there was no memory for something: until then nothing is unpacked or made ready. At once it would only fail again, and so on without end */
    private static final long POOR_MS = 30000L;
    private static long poorUntil;
    private static RadarView runner;

    private final float w, h;
    private final Paint ground = new Paint(), pic = new Paint(), road = new Paint(Paint.FILTER_BITMAP_FLAG), ring = Ui.stroke(1f, 0x29ffffff), disc = new Paint(Paint.ANTI_ALIAS_FLAG), band = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(2f, Ui.WHITE),
            frame = Ui.stroke(1f, 0x2effffff), area = new Paint(Paint.ANTI_ALIAS_FLAG), line = Ui.stroke(2f, 0), words = Ui.paint(24f, 300, 106, 0xffc9d0d8, Paint.Align.CENTER), sign = Ui.stroke(3f, Ui.WHITE);
    private final RectF all = new RectF(), to = new RectF();
    private final Path clip = new Path(), arrow = new Path(), shape = new Path();
    private List<Long> times = new ArrayList<Long>();
    private boolean runs, still, paused;
    /** where the car was drawn */
    private double lat = Double.NaN, lng = Double.NaN;
    /** the outline of a warning, and its color */
    private double[] outline;
    private int color;
    /** Another picture is on the glass. */
    Runnable turned;

    RadarView(Context c, float w, float h) {
        super(c);
        this.w = w;
        this.h = h;
        ground.setColor(GROUND);
        band.setColor(BAND);
        road.setColor(ROAD);
        sign.setStrokeCap(Paint.Cap.ROUND);
        disc.setColor(0xff000000);
        arrow.moveTo(0f, -8f);
        arrow.lineTo(7f, 8f);
        arrow.lineTo(0f, 4.5f);
        arrow.lineTo(-7f, 8f);
        arrow.close();
        all.set(0f, 0f, w, h);
        clip.addRoundRect(all, 10f, 10f, Path.Direction.CW);
    }

    static final int GROUND = 0xff0b1014, BAND = 0xd00b1014;

    void outline(double[] shape, int color) {
        outline = shape;
        this.color = color;
        invalidate();
    }

    /** A flooded brook is smaller than the sign of the car on this map: then it comes closer, until its outline can be seen. */
    private float near(RainMap.Box box, double lat, double lng) {
        if (outline == null) return 1f;
        double far = 0;
        for (int i = 0; i < outline.length; i += 2)
            far = Math.max(far, Math.max(Math.abs(box.x(outline[i + 1]) - box.x(lng)) / (w / 2f), Math.abs(box.y(outline[i]) - box.y(lat)) / (h / 2f)));
        return far <= 0 ? 1f : (float) Math.max(1.0, Math.min(NEAREST, 0.6 / far));
    }

    /** The page is in front. standing: no internet, so the newest one stands there and is paler. */
    void run(boolean on, boolean standing) {
        boolean other = still != standing;
        still = standing;
        if (on == runs) {
            if (on && other) go();
            return;
        }
        runs = on;
        if (on) runner = this;
        else if (runner == this) runner = null;
        removeCallbacks(next);
        if (on) {
            look();
            go();
        }
    }

    /** The finger stops it: then it stays on the newest one. */
    void pause(boolean on) {
        if (on == paused) return;
        paused = on;
        go();
    }

    boolean paused() {
        return paused;
    }

    /** On to the next one, from now on. */
    private void go() {
        removeCallbacks(next);
        if (runs) next.run();
    }

    private final Runnable next = new Runnable() {
        @Override
        public void run() {
            if (!runs) return;
            int n = times.size();
            boolean stands = stands();
            if (n > 0) want = times.get(stands ? n - 1 : (times.indexOf(want) + 1) % n);
            work();
            // another picture draws itself. Else only when the car has moved, or while words may come that something is late
            if (Weather.lat() != lat || Weather.lng() != lng || Weather.rain.pictures().isEmpty() || Weather.rain.under(0) == null) invalidate();
            postDelayed(this, stands || want == times.get(n - 1) ? HOLD_MS : STEP_MS);
        }
    };

    /** There are older ones to run through, and it may: one answer for the pictures, the words beside them and the button. */
    boolean plays() {
        return !still && !few && Weather.rain.pictures().size() > 1;
    }

    /** It stays on the newest one. With the key off nobody looks. */
    private boolean stands() {
        return !plays() || paused || CarLink.parked || times.size() < 2;
    }

    /** "1:40 to 1:51 PM, moving", "from 1:10 PM", or "". */
    String when() {
        List<RainMap.Picture> l = Weather.rain.pictures();
        if (l.isEmpty()) return "";
        String b = clock(l.get(l.size() - 1).at);
        if (!plays()) return "from " + day(l.get(l.size() - 1).at) + b;
        String a = clock(l.get(0).at);
        return (a.substring(a.length() - 2).equals(b.substring(b.length() - 2)) ? a.substring(0, a.length() - 3) : a) + " to " + b + ", moving";
    }

    /** The time of the picture on the glass, or "". */
    static String at() {
        return of == null ? "" : day(shown) + clock(shown);
    }

    /** "" for today, "Thu " for another day: old weather says how old. */
    static String day(long t) {
        java.text.SimpleDateFormat d = new java.text.SimpleDateFormat("yyyyMMdd", Locale.US);
        java.util.Date at = new java.util.Date(t);
        return d.format(at).equals(d.format(new java.util.Date(Weather.clock()))) ? "" : new java.text.SimpleDateFormat("EEE ", Locale.US).format(at);
    }

    static String clock(long t) {
        return new java.text.SimpleDateFormat("h:mm a", Locale.US).format(new java.util.Date(t));
    }

    /** New pictures may be there, or it is about another piece of the map. */
    void look() {
        RainMap.Box box = Weather.rain.box();
        if (box == null) {
            drop();
            return;
        }
        if (now == null || !box.key().equals(now.box.key())) {
            // what is on the glass stays until the new one is there. The rest of the old step goes at once
            if (now != null && (now.lines != null || of == now)) {
                if (before != null) free(before);
                before = now;
            }
            if (before != null) before.rain.clear();
            now = new Layer(box);
            // he has gone closer, or the car has gone on: that is worth a new try
            poorUntil = 0;
        }
        List<Long> there = new ArrayList<Long>();
        List<RainMap.Picture> l = Weather.rain.pictures();
        for (RainMap.Picture p : l) if (now.rain.containsKey(p.at)) there.add(p.at);
        now.rain.keySet().retainAll(new java.util.HashSet<Long>(there));
        times = there;
        invalidate();
        // the newest one is shown the moment it is there. Any other waits for its turn
        if (!there.isEmpty() && (!there.contains(want) || stands() && want != there.get(there.size() - 1))) go();
        else work();
    }

    /** another thread reads this one: whoever has asked for that lets go of it afterwards */
    private static Bitmap held;

    private static void free(Layer l) {
        if (l.lines != held) gone(l.lines);
        l.lines = null;
        l.rain.clear();
    }

    /** The next thing to unpack or to make ready, one at a time: the one the loop is at, then the newest one, the roads, the coast, and the older ones. */
    private static void work() {
        if (busy || runner == null || now == null || android.os.SystemClock.elapsedRealtime() < poorUntil) return;
        final Layer l = now;
        RainFrame f = l.rain.get(want);
        if (f != null && (of != l || shown != want)) {
            if (!f.clear()) {
                paint(l, f, want);
                return;
            }
            // nothing to see in it, so nothing to make ready
            shows(l, want, true);
        }
        List<RainMap.Picture> p = Weather.rain.pictures();
        int n = p.size();
        if (n > 0 && !l.rain.containsKey(p.get(n - 1).at)) {
            rain(l, p.get(n - 1));
            return;
        }
        for (int i = 0; i < 2; i++) if (!l.in[i] && Weather.rain.under(i) != null) {
            lines(l, i, Weather.rain.under(i));
            return;
        }
        for (int i = n - 2; i >= 0 && !few; i--) if (!l.rain.containsKey(p.get(i).at)) {
            rain(l, p.get(i));
            return;
        }
        // all is read
        if (spare != null) spare.recycle();
        spare = null;
    }

    private static void shows(Layer l, long at, boolean nothing) {
        of = l;
        shown = at;
        clear = nothing;
        settled();
        if (runner == null) return;
        runner.invalidate();
        if (runner.turned != null) runner.turned.run();
    }

    /** The step or piece from before goes as soon as nobody needs it. */
    private static void settled() {
        if (before == null || of != now || !now.in[0]) return;
        free(before);
        before = null;
    }

    /** What is done away from the main thread, and what comes of it on it. */
    private abstract static class Task implements Runnable {
        private final int mine = turn;
        /** there was no memory for it: that says nothing about the picture */
        boolean poor;

        /** Another thread. */
        abstract void make();

        /** Main thread; not when all was let go meanwhile. */
        abstract void done();

        /** Main thread: it was let go. */
        abstract void undo();

        void start() {
            busy = true;
            Weather.quick.execute(this);
        }

        @Override
        public void run() {
            try {
                make();
            } catch (RuntimeException e) {
                Journal.warn("weather: a picture was not made ready", e);
            } catch (OutOfMemoryError e) {
                poor = true;
            }
            main.post(new Runnable() {
                @Override
                public void run() {
                    busy = false;
                    if (mine == turn) {
                        done();
                        if (poor) poor();
                    } else undo();
                    // whichever is on the glass now goes on; when none is, nothing more is unpacked
                    if (runner != null) runner.look();
                }
            });
        }
    }

    /** All but the newest picture goes, and it is tried again after a while. */
    private static void poor() {
        poorUntil = android.os.SystemClock.elapsedRealtime() + POOR_MS;
        if (!few) Journal.warn("weather: no memory for a picture");
        gone(spare);
        spare = null;
        little();
    }

    private static final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());

    private static void gone(Bitmap b) {
        if (b != null) b.recycle();
    }

    /** Makes one ready for the glass. */
    private static void paint(final Layer l, final RainFrame f, final long at) {
        // taken out: nobody else touches it meanwhile
        final Bitmap mine = back;
        back = null;
        new Task() {
            private Bitmap b = mine;
            private boolean ready;

            @Override
            void make() {
                if (b == null) b = Bitmap.createBitmap(RainFrame.W, RainFrame.H, Bitmap.Config.ARGB_8888);
                int[] row = new int[RainFrame.W];
                for (int y = 0; y < RainFrame.H; y++) {
                    f.paint(y, row);
                    b.setPixels(row, 0, RainFrame.W, 0, y, RainFrame.W, 1);
                }
                ready = true;
            }

            @Override
            void done() {
                // whatever it was, the next try would be the same one
                if (!ready) poor = true;
                if (l != now || !ready) {
                    back = b;
                    return;
                }
                back = front;
                front = b;
                shows(l, at, false);
            }

            @Override
            void undo() {
                gone(b);
            }
        }.start();
    }

    /** what a radar picture is read into; it goes when all are read */
    private static Bitmap spare;

    private static Bitmap read(byte[] png, Bitmap into) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inMutable = true;
        o.inScaled = false;
        o.inBitmap = into;
        try {
            return BitmapFactory.decodeByteArray(png, 0, png.length, o);
        } catch (RuntimeException e) {
            Journal.debug("weather: a picture can't be read");
            return null;
        }
    }

    private static void rain(final Layer l, final RainMap.Picture p) {
        final Bitmap mine = spare;
        spare = null;
        new Task() {
            private Bitmap b;
            private RainFrame f, all;

            @Override
            void make() {
                b = read(p.png, mine);
                // it could not be read into the old one: once more, all by itself
                if (b == null && mine != null) b = read(p.png, null);
                if (b != mine) gone(mine);
                if (b == null || b.getWidth() != RainFrame.W || b.getHeight() != RainFrame.H) return;
                all = new RainFrame();
                int[] row = new int[RainFrame.W];
                for (int y = 0; y < RainFrame.H; y++) {
                    b.getPixels(row, 0, RainFrame.W, 0, y, RainFrame.W, 1);
                    all.row(y, row);
                }
                f = all;
            }

            @Override
            void done() {
                // one of another size is of no use for the next one
                if (f != null) spare = b;
                else gone(b);
                if (f == null) {
                    if (!poor) Weather.broken(l.box.key(), -1, p.at);
                } else if (l == now) {
                    if (few) l.rain.clear();
                    l.rain.put(p.at, f);
                    Weather.rain.counted(l.box.key(), p.at, f.squares);
                }
            }

            @Override
            void undo() {
                gone(b);
            }
        }.start();
    }

    private static void lines(final Layer l, final int which, final byte[] png) {
        final Bitmap old = held = l.lines;
        new Task() {
            private Bitmap made, half;

            @Override
            void make() {
                Bitmap b = read(png, null);
                if (b == null || b.getWidth() != RainMap.W || b.getHeight() != RainMap.H) {
                    gone(b);
                    return;
                }
                half = Bitmap.createBitmap(RainMap.W, RainMap.H, Bitmap.Config.ALPHA_8);
                int wide = half.getRowBytes();
                java.nio.ByteBuffer all = java.nio.ByteBuffer.allocate(wide * RainMap.H);
                if (old != null) old.copyPixelsToBuffer(all);
                byte[] to = all.array();
                int[] row = new int[RainMap.W];
                for (int y = 0; y < RainMap.H; y++) {
                    b.getPixels(row, 0, RainMap.W, 0, y, RainMap.W, 1);
                    // how bright the line is, and as much of it as covers the point
                    for (int x = 0, i = y * wide; x < RainMap.W; x++, i++) to[i] = (byte) Math.max(to[i] & 255, (row[x] >>> 24) * (row[x] >> 8 & 255) / 255);
                }
                b.recycle();
                all.rewind();
                half.copyPixelsFromBuffer(all);
                made = half;
            }

            @Override
            void done() {
                if (l != now && l != before) {
                    undo();
                    return;
                }
                held = null;
                if (made == null) {
                    gone(half);
                    if (!poor) Weather.broken(l.box.key(), which, 0);
                } else {
                    l.lines = made;
                    l.in[which] = true;
                    gone(old);
                    settled();
                }
            }

            @Override
            void undo() {
                held = null;
                gone(half);
                gone(old);
            }
        }.start();
    }

    /** One sentence a line, in the middle; y: where the first one stands. */
    private void say(Canvas c, String[] l, float y) {
        for (int i = 0; i < l.length; i++) {
            words.setTextSize(24f);
            float is = words.measureText(l[i]);
            if (is > w - 40f) words.setTextSize(24f * (w - 40f) / is);
            c.drawText(l[i], w / 2f, y + 34f * i, words);
        }
    }

    /** The page is left, or the radio sleeps: all of it goes at once, and not when Android tidies up some day. Another app may need it for its music now. */
    static void drop() {
        few = false;
        poorUntil = 0;
        if (now == null && before == null && front == null && back == null && spare == null) return;
        turn++;
        for (Layer l : new Layer[]{now, before}) if (l != null) free(l);
        gone(front);
        gone(back);
        gone(spare);
        now = before = of = null;
        front = back = spare = null;
        Room.back();
    }

    /** Android asks for memory while somebody looks: the newest picture has to do. */
    static void little() {
        if (runner == null || now == null) return;
        few = true;
        if (!runner.times.isEmpty()) now.rain.keySet().retainAll(java.util.Collections.singleton(runner.times.get(runner.times.size() - 1)));
        runner.look();
        // the words and the button say it too
        Weather.changed();
        Room.back();
    }

    /** There is a map on the glass, and be it the one from before. */
    static boolean shows() {
        return of != null || before != null || now != null && now.lines != null;
    }

    private void lines(Canvas c, Layer l, RainMap.Box box, float x, float y, float z) {
        if (l.lines == null) return;
        place(l.box, box, x, y, z);
        c.drawBitmap(l.lines, null, to, road);
    }

    /** Where another piece of the map lies in this one. */
    private void place(RainMap.Box o, RainMap.Box box, float x, float y, float z) {
        to.set(x + z * (float) box.x(o, false), y + z * (float) box.y(o, false), x + z * (float) box.x(o, true), y + z * (float) box.y(o, true));
    }

    @Override
    protected void onDraw(Canvas c) {
        c.scale(Ui.s, Ui.s);
        c.save();
        c.clipPath(clip);
        c.drawRect(all, ground);
        RainMap.Box box = Weather.rain.box();
        lat = Weather.lat();
        lng = Weather.lng();
        String none = Weather.noRadar();
        if (!none.isEmpty() && !shows()) {
            String[] l = none.split("\n");
            say(c, l, h / 2f + 7f - 17f * (l.length - 1));
            if (l[0].equals(Weather.WAIT)) works(c, w / 2f, h / 2f + 50f);
        } else if (box != null && !Double.isNaN(lat)) {
            // the car stands in the middle of the view
            float z = near(box, lat, lng), x = (float) (w / 2f - z * box.x(lng)), y = (float) (h / 2f - z * box.y(lat));
            if (before != null && !now.in[0]) lines(c, before, box, x, y, z);
            if (now != null) lines(c, now, box, x, y, z);
            if (of != null && !clear && front != null) {
                place(of.box, box, x, y, z);
                // so much of the roads has to be seen through it
                pic.setAlpha(still ? 100 : 215);
                // closer in a point is a kilometer wide: it stays a square, nobody has measured what lies between two of them
                pic.setFilterBitmap(box.step == 0);
                c.drawBitmap(front, null, to, pic);
            }
            if (outline != null) {
                shape.rewind();
                for (int i = 0; i < outline.length; i += 2) {
                    float px = x + z * (float) box.x(outline[i + 1]), py = y + z * (float) box.y(outline[i]);
                    if (i == 0) shape.moveTo(px, py);
                    else shape.lineTo(px, py);
                }
                shape.close();
                area.setColor(Ui.alpha(color, 0.1f));
                line.setColor(color);
                c.drawPath(shape, area);
                c.drawPath(shape, line);
            }
            c.drawCircle(w / 2f, h / 2f, z * (float) box.ring(), ring);
            c.drawCircle(w / 2f, h / 2f, 15f, disc);
            c.drawCircle(w / 2f, h / 2f, 15f, edge);
            c.save();
            c.translate(w / 2f, h / 2f);
            disc.setColor(Ui.WHITE);
            c.drawPath(arrow, disc);
            disc.setColor(0xff000000);
            c.restore();
            String some = Weather.onRadar(w / z, h / z, shows());
            if (!some.isEmpty()) {
                String[] l = some.split("\n");
                boolean goes = l[0].equals(Weather.WAIT);
                float top = h - 34f * l.length - 16f, half = 0f;
                words.setTextSize(24f);
                for (String s : l) half = Math.max(half, Math.min(w - 40f, words.measureText(s)) / 2f + (goes ? 52f : 14f));
                // on green and yellow it could not be read
                to.set(w / 2f - half, top, w / 2f + half, h - 8f);
                c.drawRoundRect(to, 10f, 10f, band);
                say(c, l, top + 29f);
                if (goes) works(c, w / 2f - half + 24f, top + 21f);
            }
        }
        c.restore();
        to.set(0.5f, 0.5f, w - 0.5f, h - 0.5f);
        c.drawRoundRect(to, 10f, 10f, frame);
    }

    /** A sign that it goes on: a piece of a circle that turns. Eight times a second, and only as long as a picture is on its way. */
    private void works(Canvas c, float x, float y) {
        to.set(x - 11f, y - 11f, x + 11f, y + 11f);
        c.drawArc(to, android.os.SystemClock.uptimeMillis() / 125 * 45 % 360, 100f, false, sign);
        if (runs) postInvalidateDelayed(125L);
    }
}
