package ctsv.dash;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;

/**
 * The background of a look. Each picture is 2.3 MB, so only those of the page on the glass and of the two beside it are kept, and none
 * once My gauges is left. They are read beside the screen; until one is there its page is black.
 */
final class GaugeGround extends View {
    private static final HashMap<String, Bitmap> PICS = new HashMap<String, Bitmap>();
    private static final HashSet<String> coming = new HashSet<String>(), wanted = new HashSet<String>();
    /** they have drawn black instead of a picture that was still on its way */
    private static final ArrayList<View> waiting = new ArrayList<View>();
    private static final RectF to = new RectF();
    private static Paint pen;

    private final Backdrop theme;
    private GaugeFace face;

    GaugeGround(Context c, Backdrop theme, GaugeFace face) {
        super(c);
        this.theme = theme;
        this.face = face;
    }

    void set(GaugeFace f) {
        face = f;
        invalidate();
    }

    @Override
    public boolean isOpaque() {
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        paint(c, face, theme, this);
    }

    /** Into a view as large as the screen. who: it is drawn again when the picture has come. */
    static void paint(Canvas c, GaugeFace f, Backdrop theme, View who) {
        if (f.picture == null || PICS.get(f.picture) == null) c.drawColor(Color.BLACK);
        if (f.picture == null) {
            theme.paint(c);
            return;
        }
        Bitmap b = PICS.get(f.picture);
        if (b == null) {
            if (!waiting.contains(who)) waiting.add(who);
            fetch(who.getContext(), f.picture);
            return;
        }
        // over all of the screen, also beside the page on a wide one: nothing in it has to stand at its place
        to.set(0f, 0f, Ui.W, Ui.H);
        if (pen == null) pen = new Paint(Paint.FILTER_BITMAP_FLAG);
        c.drawBitmap(b, null, to, Ui.W == 1024 && Ui.H == 600 ? null : pen);
    }

    /** These looks may be seen next: their pictures are read, and all others go. */
    static void only(Context c, Collection<GaugeFace> looks) {
        wanted.clear();
        for (GaugeFace f : looks) if (f.picture != null) wanted.add(f.picture);
        for (Iterator<String> i = PICS.keySet().iterator(); i.hasNext(); ) if (!wanted.contains(i.next())) i.remove();
        for (String p : wanted) if (!PICS.containsKey(p)) fetch(c, p);
    }

    /** Its picture is there, or it needs none. */
    static boolean here(GaugeFace f) {
        return f.picture == null || PICS.get(f.picture) != null;
    }

    static int kept() {
        return PICS.size();
    }

    private static void fetch(final Context any, final String name) {
        wanted.add(name);
        if (!coming.add(name)) return;
        final Context c = any.getApplicationContext();
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                Bitmap b = null;
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inPreferredConfig = Bitmap.Config.HARDWARE;
                for (int i = 0; i < 2 && b == null; i++) {
                    try (java.io.InputStream in = c.getAssets().open(name)) {
                        b = BitmapFactory.decodeStream(in, null, i == 0 ? o : null);
                    } catch (Exception e) {
                        Journal.warn("gauges: " + name, e);
                    }
                }
                final Bitmap got = b;
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        coming.remove(name);
                        // it may have been left meanwhile
                        if (got != null && wanted.contains(name)) {
                            PICS.put(name, got);
                            for (View v : waiting) v.invalidate();
                        }
                        if (coming.isEmpty() || got != null) waiting.clear();
                    }
                });
            }
        }, "face").start();
    }
}
