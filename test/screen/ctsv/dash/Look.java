package ctsv.dash;

/** The pictures behind the colors: one empty one here. */
final class Look {
    static final int MAX = 7;
    static int step = 3, gen;

    static android.graphics.Bitmap tile(Theme th) {
        return Ui.bmp("bgt_" + th.key + ".png");
    }
}
