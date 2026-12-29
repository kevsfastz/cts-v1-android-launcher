package android.graphics;

public class BitmapFactory {
    public static class Options {
        public Bitmap.Config inPreferredConfig;
        public int inSampleSize;
        public boolean inMutable, inScaled;
        public Bitmap inBitmap;
    }
    /** there is no memory to unpack one that is wider */
    public static int widest = Integer.MAX_VALUE;

    public static Bitmap decodeByteArray(byte[] b, int from, int n, Options o) {
        Bitmap p = decodeByteArray(b, from, n);
        if (p != null && p.getWidth() > widest) throw new OutOfMemoryError();
        return p;
    }

    public static Bitmap decodeByteArray(byte[] b, int from, int n) {
        return decodeStream(new java.io.ByteArrayInputStream(b, from, n));
    }

    public static Bitmap decodeStream(java.io.InputStream i) {
        return decodeStream(i, null, null);
    }

    public static Bitmap decodeStream(java.io.InputStream i, Rect r, Options o) {
        try {
            Bitmap b = new Bitmap();
            b.i = javax.imageio.ImageIO.read(i);
            // webp is nothing Java can read
            return b.i == null ? null : b;
        } catch (java.io.IOException e) {
            return null;
        }
    }
}
