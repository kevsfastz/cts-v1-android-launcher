package ctsv.dash;

import android.graphics.*;
import android.view.View;

final class Backdrop extends View {
    Runnable onChange;
    private static Bitmap b;

    Backdrop(android.content.Context c) {
        super(c);
    }

    void paint(Canvas c) {
        if (b == null) b = BitmapFactory.decodeStream(open());
        RectF r = new RectF(0f, 0f, Ui.W, Ui.H);
        c.drawBitmap(b, null, r, null);
    }

    private java.io.InputStream open() {
        try {
            return new java.io.FileInputStream(System.getProperty("assets") + "/bg_silver.png");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    protected void onDraw(Canvas c) {
        paint(c);
    }
}
