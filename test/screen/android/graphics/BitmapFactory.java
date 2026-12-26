package android.graphics;

public class BitmapFactory {
    public static class Options {
        public Bitmap.Config inPreferredConfig;
    }

    public static Bitmap decodeStream(java.io.InputStream i) {
        return decodeStream(i, null, null);
    }

    public static Bitmap decodeStream(java.io.InputStream i, Rect r, Options o) {
        try {
            Bitmap b = new Bitmap();
            b.i = javax.imageio.ImageIO.read(i);
            return b;
        } catch (java.io.IOException e) {
            return null;
        }
    }
}
