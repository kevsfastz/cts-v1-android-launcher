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

/** The map around the car with the rain on it: the newest pictures one after the other, half a second each, the newest one longer. */
final class RadarView extends View {
    private static final long STEP_MS = 500L, HOLD_MS = 1500L;
    private static final double NEAREST = 6;

    /** read once and drawn by every one of these: they are never on the glass at the same time */
    private static final class Read {
        String box = "";
        final Map<Long, Bitmap> rain = new HashMap<Long, Bitmap>();
        final Bitmap[] under = new Bitmap[2];
        boolean busy;
    }

    private static final Read read = new Read();
    private static RadarView runner;

    private final float w, h;
    private final Paint ground = new Paint(), pic = new Paint(Paint.FILTER_BITMAP_FLAG), ring = Ui.stroke(1f, 0x29ffffff), disc = new Paint(Paint.ANTI_ALIAS_FLAG), edge = Ui.stroke(2f, Ui.WHITE), frame = Ui.stroke(1f, 0x2effffff),
            area = new Paint(Paint.ANTI_ALIAS_FLAG), line = Ui.stroke(2f, 0), words = Ui.paint(21f, 300, 106, 0xffc9d0d8, Paint.Align.CENTER);
    private final RectF all = new RectF(), to = new RectF();
    private final Path clip = new Path(), arrow = new Path(), shape = new Path();
    private List<Long> times = new ArrayList<Long>();
    private int at;
    private boolean runs, still;
    /** the outline of a warning, and its color */
    private double[] outline;
    private int color;

    RadarView(Context c, float w, float h) {
        super(c);
        this.w = w;
        this.h = h;
        ground.setColor(0xff0b1014);
        disc.setColor(0xff000000);
        arrow.moveTo(0f, -8f);
        arrow.lineTo(7f, 8f);
        arrow.lineTo(0f, 4.5f);
        arrow.lineTo(-7f, 8f);
        arrow.close();
        all.set(0f, 0f, w, h);
        clip.addRoundRect(all, 10f, 10f, Path.Direction.CW);
    }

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
        still = standing;
        if (on == runs) return;
        runs = on;
        if (on) runner = this;
        else if (runner == this) runner = null;
        removeCallbacks(next);
        if (on) {
            look();
            next.run();
        }
    }

    private final Runnable next = new Runnable() {
        @Override
        public void run() {
            if (!runs) return;
            if (!times.isEmpty()) at = still ? times.size() - 1 : (at + 1) % times.size();
            invalidate();
            postDelayed(this, at == times.size() - 1 ? HOLD_MS : STEP_MS);
        }
    };

    /** "1:40 to 1:51 PM, moving", "from 1:10 PM", or "". */
    String when() {
        List<RainMap.Picture> l = Weather.rain.pictures();
        if (l.isEmpty()) return "";
        String b = clock(l.get(l.size() - 1).at);
        if (still || l.size() == 1) return "from " + day(l.get(l.size() - 1).at) + b;
        String a = clock(l.get(0).at);
        return (a.substring(a.length() - 2).equals(b.substring(b.length() - 2)) ? a.substring(0, a.length() - 3) : a) + " to " + b + ", moving";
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

    /** New pictures may be there: they are unpacked on another thread. */
    void look() {
        final RainMap.Box box = Weather.rain.box();
        if (box == null || read.busy) return;
        final List<RainMap.Picture> l = Weather.rain.pictures();
        if (!box.key().equals(read.box)) {
            read.box = box.key();
            read.rain.clear();
            read.under[0] = read.under[1] = null;
        }
        List<Long> now = new ArrayList<Long>();
        RainMap.Picture need = null;
        for (int i = l.size() - 1; i >= 0; i--) {
            if (read.rain.containsKey(l.get(i).at)) now.add(0, l.get(i).at);
            else if (need == null) need = l.get(i);
        }
        read.rain.keySet().retainAll(new java.util.HashSet<Long>(now));
        if (!now.equals(times)) {
            times = now;
            at = Math.max(0, times.size() - 1);
        }
        byte[] png = need == null ? null : need.png;
        int u = -1;
        for (int i = 0; i < 2 && png == null; i++) if (read.under[i] == null && Weather.rain.under(i) != null) {
            png = Weather.rain.under(i);
            u = i;
        }
        invalidate();
        if (png == null) return;
        read.busy = true;
        final byte[] data = png;
        final int which = u;
        final long when = need == null ? 0 : need.at;
        final String mine = read.box;
        Weather.worker.execute(new Runnable() {
            @Override
            public void run() {
                Bitmap b = null;
                try {
                    b = BitmapFactory.decodeByteArray(data, 0, data.length);
                } catch (RuntimeException e) {
                    Journal.debug("weather: a picture can't be read");
                }
                final Bitmap got = b;
                post(new Runnable() {
                    @Override
                    public void run() {
                        read.busy = false;
                        // the box is "" since the page was left: then nothing is kept
                        if (mine.equals(read.box)) {
                            if (got == null) Weather.broken(which, when);
                            else if (which >= 0) read.under[which] = got;
                            else read.rain.put(when, got);
                        } else if (got != null) got.recycle();
                        // whichever is on the glass now goes on; when none is, nothing more is unpacked
                        if (runner != null) runner.look();
                    }
                });
            }
        });
    }

    /** The page is left: the unpacked ones take ten megabytes. */
    static void drop() {
        // at once, and not when Android tidies up some day: another app may need it for its music now
        for (Bitmap b : read.rain.values()) b.recycle();
        for (Bitmap b : read.under) if (b != null) b.recycle();
        read.rain.clear();
        read.under[0] = read.under[1] = null;
        read.box = "";
    }

    @Override
    protected void onDraw(Canvas c) {
        c.scale(Ui.s, Ui.s);
        c.save();
        c.clipPath(clip);
        c.drawRect(all, ground);
        RainMap.Box box = Weather.rain.box();
        double lat = Weather.lat(), lng = Weather.lng();
        String none = Weather.noRadar();
        if (!none.isEmpty()) {
            String[] l = none.split("\n");
            for (int i = 0; i < l.length; i++) {
                words.setTextSize(21f);
                float is = words.measureText(l[i]);
                if (is > w - 40f) words.setTextSize(21f * (w - 40f) / is);
                c.drawText(l[i], w / 2f, h / 2f + 7f + 34f * (i - (l.length - 1) / 2f), words);
            }
        } else if (box != null && !Double.isNaN(lat) && box.key().equals(read.box)) {
            // the car stands in the middle of the view
            float z = near(box, lat, lng), x = (float) (w / 2f - z * box.x(lng)), y = (float) (h / 2f - z * box.y(lat));
            to.set(x, y, x + z * RainMap.W, y + z * RainMap.H);
            pic.setAlpha(255);
            for (Bitmap b : read.under) if (b != null) c.drawBitmap(b, null, to, pic);
            Bitmap b = times.isEmpty() ? null : read.rain.get(times.get(Math.min(at, times.size() - 1)));
            // so much of the roads has to be seen through it
            pic.setAlpha(still ? 100 : 215);
            if (b != null) c.drawBitmap(b, null, to, pic);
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
            c.drawCircle(w / 2f, h / 2f, 96f * z, ring);
            c.drawCircle(w / 2f, h / 2f, 15f, disc);
            c.drawCircle(w / 2f, h / 2f, 15f, edge);
            c.save();
            c.translate(w / 2f, h / 2f);
            disc.setColor(Ui.WHITE);
            c.drawPath(arrow, disc);
            disc.setColor(0xff000000);
            c.restore();
        }
        c.restore();
        to.set(0.5f, 0.5f, w - 0.5f, h - 0.5f);
        c.drawRoundRect(to, 10f, 10f, frame);
    }
}
