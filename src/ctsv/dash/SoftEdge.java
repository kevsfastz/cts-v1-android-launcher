package ctsv.dash;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.widget.AbsListView;

/**
 * The soft upper and lower end of a list that rolls. On a black page it is a black shade, painted over it; on a colored one the
 * rows themselves fade, or the shade would be seen. The one that Android has for this copies the screen into a picture first, and
 * on Android 9 the whole launcher ended there while a list was rolled.
 */
final class SoftEdge {
    private SoftEdge() {
    }

    /** how far it reaches, in 1024 x 600 */
    static final float HIGH = 28f;
    /** from the end of the list inwards: black that goes, and what is left of the rows */
    private static final Paint shade = new Paint(), rows = new Paint();

    static {
        shade.setShader(new LinearGradient(0f, 0f, 0f, 1f, 0xff000000, 0x00000000, Shader.TileMode.CLAMP));
        rows.setShader(new LinearGradient(0f, 0f, 0f, 1f, 0x00ffffff, 0xffffffff, Shader.TileMode.CLAMP));
        rows.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
    }

    /** All in pixels. above, below: how much more of the list there is beyond that end, 0 or less = none. */
    static void draw(Canvas c, float left, float top, float right, float bottom, float above, float below) {
        float most = Math.min(HIGH * Ui.s, (bottom - top) / 2f);
        half(c, left, top, right, Ui.clamp(above, 0f, most), shade);
        half(c, left, bottom, right, -Ui.clamp(below, 0f, most), shade);
    }

    /** high: under 0 = upwards from there */
    private static void half(Canvas c, float left, float y, float right, float high, Paint p) {
        if (Math.abs(high) <= 1f) return;
        c.save();
        c.translate(left, y);
        c.scale(1f, high);
        c.drawRect(0f, 0f, right - left, 1f, p);
        c.restore();
    }

    /** Over one of Android's own lists, after its rows. top: at its upper end as well. */
    static void over(Canvas c, AbsListView l, boolean top) {
        if (l.getChildCount() == 0) return;
        float from = l.getPaddingTop(), above = l.getFirstVisiblePosition() > 0 ? HIGH * Ui.s : from - l.getChildAt(0).getTop();
        draw(c, l.getPaddingLeft(), l.getScrollY() + from, l.getWidth() - l.getPaddingRight(), l.getScrollY() + l.getHeight() - l.getPaddingBottom(), top ? above : 0f, below(l));
    }

    private static float below(AbsListView l) {
        int n = l.getChildCount();
        if (n == 0) return 0f;
        return l.getFirstVisiblePosition() + n < l.getCount() ? HIGH * Ui.s : l.getChildAt(n - 1).getBottom() - l.getHeight() + l.getPaddingBottom();
    }

    /** On a colored page, before the rows: they go into an ordinary layer, which takes nothing from the screen. 0 = there is no more below, it needs none. */
    static int layer(Canvas c, AbsListView l) {
        return below(l) <= 1f ? 0 : c.saveLayer(0f, l.getScrollY(), l.getWidth(), l.getScrollY() + l.getHeight(), null);
    }

    /** After the rows: their lower end fades. layer: what layer() has said. */
    static void fade(Canvas c, AbsListView l, int layer) {
        if (layer == 0) return;
        half(c, 0f, l.getScrollY() + l.getHeight(), l.getWidth(), -Math.min(below(l), HIGH * Ui.s), rows);
        c.restoreToCount(layer);
    }
}
