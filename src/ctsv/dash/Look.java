package ctsv.dash;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.SystemClock;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;

/** Works out the background picture for a theme and a strength, from one source picture, and keeps the last one on disk. */
final class Look {
    private Look() {
    }

    static final float[][] STEPS = {
            {1f, 0f, 0f, 0.45f, 0.25f},
            {0.050f, 0.20f, 0.35f, 0.50f, 0.30f},
            {0.045f, 0.32f, 0.40f, 0.60f, 0.40f},
            {0.035f, 0.46f, 0.45f, 0.70f, 0.55f},
            {0.025f, 0.62f, 0.55f, 0.80f, 0.70f},
            {0.015f, 0.75f, 0.70f, 0.87f, 0.80f},
            {0.008f, 0.86f, 0.85f, 0.93f, 0.90f},
            {0f, 1f, 1f, 1f, 1f},
    };
    static final int DEFAULT = 3, MAX = STEPS.length - 1;
    static final int W = 1024, H = 600;

    private static final int TILE_W = 180, TILE_H = 230;
    private static final float TILE_Y0 = 140f, TILE_STEP = 2f;

    static int step = DEFAULT;

    static int gen;
    private static Bitmap[] tiles;
    private static int tilesStep = -1;
    private static final Object FILE = new Object();

    private static int latest;

    static void load(Context c) {
        step = Math.max(0, Math.min(MAX, Prefs.of(c).getInt("bg", DEFAULT)));
        apply();
    }

    static boolean set(Context c, int s) {
        s = Math.max(0, Math.min(MAX, s));
        if (s == step) return false;
        step = s;
        Prefs.of(c).edit().putInt("bg", s).apply();
        apply();
        gen++;
        return true;
    }

    private static void apply() {
        Theme.panelK = STEPS[step][3];
        Theme.ringK = STEPS[step][4];
    }

    static void work(int[] px, int w, int h, float y0, float yStep, String key, int step, boolean noise) {
        float[] s = STEPS[step];
        float floor = s[0], gain = s[1], low = s[2];
        float[] kv = new float[256];
        for (int i = 1; i < 256; i++) {
            float v = i / 255f;
            kv[i] = Math.max(0f, v - floor) / v * gain;
        }
        int mode = key.equals("blue") ? 0 : key.equals("silver") ? 1 : 2;
        float dr = 1f, dg = 0.03f, db = 0.05f, br = 1f, bg = 0.33f, bb = 0.27f, kk = 1f;
        if (key.equals("violet")) {
            dr = 0.42f;
            dg = 0.14f;
            db = 1f;
            br = 0.58f;
            bg = 0.34f;
            bb = 1f;
            kk = 0.95f;
        } else if (key.equals("bronze")) {
            dr = 1f;
            dg = 0.46f;
            db = 0.05f;
            br = 1f;
            bg = 0.62f;
            bb = 0.20f;
            kk = 0.78f;
        }
        int seed = 5;
        for (int y = 0; y < h; y++) {
            float st = Ui.clamp((y0 + y * yStep - 400f) / 70f, 0f, 1f);
            float lowK = 1f - (1f - low) * st * st * (3f - 2f * st);
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int c = px[row + x];
                int r8 = (c >> 16) & 255, g8 = (c >> 8) & 255, b8 = c & 255;
                int v8 = r8 > g8 ? (r8 > b8 ? r8 : b8) : (g8 > b8 ? g8 : b8);
                float k = kv[v8] * lowK, r, g, b;
                if (mode == 0) {
                    r = r8 * k;
                    g = g8 * k;
                    b = b8 * k;
                } else {
                    float vv = v8 * k;

                    float ratio = b8 > 0 ? (float) g8 / b8 : g8 > 0 ? 100f : 0f;
                    float t = Ui.clamp((ratio - 0.15f) / 0.45f, 0f, 1f);
                    if (mode == 1) {
                        float gy = vv * (0.55f + 0.40f * t) * 0.80f;
                        r = gy * 0.93f;
                        g = gy * 0.96f;
                        b = gy;
                    } else {
                        float m = vv * kk, u = 1f - t;
                        r = m * (dr * u + br * t);
                        g = m * (dg * u + bg * t);
                        b = m * (db * u + bb * t);
                    }
                }
                if (noise) {
                    seed = seed * 1103515245 + 12345;
                    int n1 = (seed >>> 16) & 1023;
                    seed = seed * 1103515245 + 12345;
                    float n = (n1 - ((seed >>> 16) & 1023)) * (0.8f / 1024f);
                    r += n;
                    g += n;
                    b += n;
                }
                int ri = r <= 0f ? 0 : r >= 254.5f ? 255 : (int) (r + 0.5f), gi = g <= 0f ? 0 : g >= 254.5f ? 255 : (int) (g + 0.5f),
                        bi = b <= 0f ? 0 : b >= 254.5f ? 255 : (int) (b + 0.5f);
                px[row + x] = 0xff000000 | (ri << 16) | (gi << 8) | bi;
            }
        }
    }

    static int[] render(Context c, String key, int step) {
        long t0 = SystemClock.uptimeMillis();
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap src = BitmapFactory.decodeStream(c.getAssets().open("bg_src.png"), null, o);
            if (src == null || src.getWidth() != W || src.getHeight() != H) return null;
            int[] px = new int[W * H];
            src.getPixels(px, 0, W, 0, 0, W, H);
            src.recycle();
            long t1 = SystemClock.uptimeMillis();
            work(px, W, H, 0f, 1f, key, step, true);
            Journal.debug("backdrop: " + key + " at step " + step + " worked out in " + (SystemClock.uptimeMillis() - t0)
                    + " ms (reading the source " + (t1 - t0) + ", the maths " + (SystemClock.uptimeMillis() - t1) + ")");
            return px;
        } catch (Throwable e) {
            Journal.warn("backdrop", e);
            return null;
        }
    }

    static int ask() {
        synchronized (FILE) {
            return ++latest;
        }
    }

    private static File cache(Context c) {
        return new File(c.getApplicationContext().createDeviceProtectedStorageContext().getFilesDir(), "backdrop.raw");
    }

    private static String cacheName(Context c, String key, int step) {
        int ver = 0;
        try {
            ver = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
        } catch (Exception ignored) {
        }
        return key + "/" + step + "/" + ver;
    }

    static void keep(Context c, String key, int step, int[] px, int number) {
        synchronized (FILE) {
            if (number != latest) return;
            try {
                Prefs.of(c).edit().remove("bgCache").commit();
                ByteBuffer bb = ByteBuffer.allocate(px.length * 4);
                bb.asIntBuffer().put(px);
                File f = cache(c);
                f.getParentFile().mkdirs();
                FileOutputStream out = new FileOutputStream(f);
                out.write(bb.array());
                out.getFD().sync();
                out.close();
                Prefs.of(c).edit().putString("bgCache", cacheName(c, key, step)).commit();
            } catch (Throwable e) {
                Journal.warn("keeping the backdrop", e);
            }
        }
    }

    static int[] kept(Context c, String key, int step) {
        synchronized (FILE) {
            try {
                if (!cacheName(c, key, step).equals(Prefs.of(c).getString("bgCache", ""))) return null;
                File f = cache(c);
                if (f.length() != (long) W * H * 4) return null;
                byte[] raw = new byte[W * H * 4];
                FileInputStream in = new FileInputStream(f);
                int got = 0;
                while (got < raw.length) {
                    int n = in.read(raw, got, raw.length - got);
                    if (n < 0) break;
                    got += n;
                }
                in.close();
                if (got != raw.length) return null;
                int[] px = new int[W * H];
                ByteBuffer.wrap(raw).asIntBuffer().get(px);
                return px;
            } catch (Throwable e) {
                Journal.warn("reading the kept backdrop", e);
                return null;
            }
        }
    }

    /** The small ones for Settings are made again when it is opened. */
    static void trim() {
        tiles = null;
    }

    static Bitmap tile(Theme th) {
        if (step == DEFAULT) return Ui.bmp("bgt_" + th.key + ".png");
        if (tiles == null || tilesStep != step) {
            Bitmap src = Ui.bmp("bgt_src.png");
            Bitmap[] made = new Bitmap[Theme.ALL.length];
            if (src.getWidth() == TILE_W && src.getHeight() == TILE_H) {
                int[] from = new int[TILE_W * TILE_H], px = new int[TILE_W * TILE_H];
                src.getPixels(from, 0, TILE_W, 0, 0, TILE_W, TILE_H);
                for (int i = 0; i < made.length; i++) {
                    System.arraycopy(from, 0, px, 0, px.length);
                    work(px, TILE_W, TILE_H, TILE_Y0, TILE_STEP, Theme.ALL[i].key, step, false);
                    made[i] = Bitmap.createBitmap(px, TILE_W, TILE_H, Bitmap.Config.ARGB_8888);
                }
            }
            tiles = made;
            tilesStep = step;
        }
        for (int i = 0; i < Theme.ALL.length; i++) if (Theme.ALL[i] == th && tiles[i] != null) return tiles[i];
        return Ui.bmp("bgt_" + th.key + ".png");
    }
}
