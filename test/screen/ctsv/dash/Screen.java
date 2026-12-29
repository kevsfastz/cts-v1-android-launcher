package ctsv.dash;

import android.graphics.Canvas;
import android.os.*;
import android.view.MotionEvent;
import java.awt.image.BufferedImage;
import java.io.File;

/** The page on a glass of 1024 x 600: time, fingers, pictures. */
final class Screen {
    final LauncherActivity a;

    Runnable car = () -> {
    };

    static void begin() {
        CodeBook.shelve(n -> new java.io.FileInputStream(new File(System.getProperty("assets"), n)));
        ObdLinkAdapter.settleMs = 5;
        // the demo has the numbers, and no car says anything
        Rig.car = new CarState((CarState.Events) java.lang.reflect.Proxy.newProxyInstance(Screen.class.getClassLoader(), new Class<?>[]{CarState.Events.class}, (p, m, a) -> null));
    }

    static void size(int w, int h) {
        Ui.W = w;
        Ui.H = h;
        Ui.s = Math.min(w / 1024f, h / 600f);
        Ui.ox = (w - 1024 * Ui.s) / 2f;
        Ui.oy = (h - 600 * Ui.s) / 2f;
        try {
            java.lang.reflect.Field f = Ui.class.getDeclaredField("am");
            f.setAccessible(true);
            f.set(null, new android.content.res.AssetManager());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    Screen(FakePrefs p) {
        this(p, true);
    }

    /** book: it has been read already */
    Screen(FakePrefs p, boolean book) {
        Prefs.now = p;
        if (Ui.W == 1024) size(1024, 600);
        Limits.load(p);
        a = new LauncherActivity();
        if (book) read();
    }

    /** the Book is read beside the screen */
    void read() {
        a.mine.read();
        settle();
    }

    void settle() {
        for (int i = 0; i < 400; i++) {
            try {
                Thread.sleep(5);
            } catch (InterruptedException e) {
            }
            Handler.run();
            try {
                java.lang.reflect.Field f = GaugePage.class.getDeclaredField("reading");
                f.setAccessible(true);
                if (!f.getBoolean(a.mine) && i > 3) return;
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
    }
    private long fed;
    long frames, drew;

    /** so many ms go by, 60 pictures a second */
    void run(long ms) {
        long end = SystemClock.now + ms;
        while (SystemClock.now < end) {
            SystemClock.now += 16;
            car.run();
            Handler.run();
            if (SystemClock.now - fed >= (a.cur == a.mine.page ? 100 : 1000)) {
                fed = SystemClock.now;
                if (a.resumed) a.tick();
            }
            frames++;
            if (a.root.drawNow(null, false)) drew++;
        }
    }

    void open(String id) {
        a.mine.open(id);
        run(1200);
    }

    void tap(double x, double y) {
        tap((float) x, (float) y);
    }

    void tap(float x, float y) {
        x = Ui.ox + x * Ui.s;
        y = Ui.oy + y * Ui.s;
        a.root.touch(new MotionEvent(0, x, y));
        run(32);
        a.root.touch(new MotionEvent(1, x, y));
        run(wait);
    }
    /** what has just come up takes no tap yet */
    int wait = 520;

    void swipe(float x0, float x1, float y) {
        a.root.touch(new MotionEvent(0, x0, y));
        for (int i = 1; i <= 4; i++) {
            a.root.touch(new MotionEvent(2, x0 + (x1 - x0) * i / 4, y));
            run(16);
        }
        a.root.touch(new MotionEvent(1, x1, y));
        run(16);
    }

    BufferedImage picture() {
        BufferedImage i = new BufferedImage(Ui.W, Ui.H, 1);
        Canvas c = new Canvas(i.createGraphics());
        a.root.drawNow(c, true);
        return i;
    }

    void shot(String name) {
        // only for somebody who wants to look at them
        if (System.getProperty("shots") == null) return;
        try {
            File f = new File(System.getProperty("shots"), name + ".png");
            f.getParentFile().mkdirs();
            javax.imageio.ImageIO.write(picture(), "png", f);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** the texts that can be seen now */
    java.util.List<Object[]> texts() {
        Canvas.texts = new java.util.ArrayList<>();
        picture();
        java.util.List<Object[]> l = Canvas.texts;
        Canvas.texts = null;
        return l;
    }

    String says() {
        StringBuilder b = new StringBuilder();
        for (Object[] t : texts()) if ((Float) t[7] > 0.02f) b.append(b.length() == 0 ? "" : " | ").append(t[0]);
        return b.toString();
    }
}
