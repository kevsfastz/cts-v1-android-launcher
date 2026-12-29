package android.graphics;

public class Bitmap {
    public enum Config {
        ARGB_8888, HARDWARE, ALPHA_8
    }
    public static int made;
    /** there is no memory for another one */
    public static boolean none;
    public java.awt.image.BufferedImage i;

    public static Bitmap createBitmap(int[] px, int w, int h, Config c) {
        made++;
        Bitmap b = new Bitmap();
        b.i = new java.awt.image.BufferedImage(w, h, 2);
        b.i.setRGB(0, 0, w, h, px, 0, w);
        return b;
    }

    public void setPixels(int[] px, int from, int wide, int x, int y, int w, int h) {
        i.setRGB(x, y, w, h, px, from, wide);
    }

    public void getPixels(int[] px, int from, int wide, int x, int y, int w, int h) {
        i.getRGB(x, y, w, h, px, from, wide);
    }

    /** only for a byte a point */
    public int getRowBytes() {
        return i.getWidth();
    }

    public void copyPixelsToBuffer(java.nio.Buffer b) {
        for (int k = 0, w = i.getWidth(); k < w * i.getHeight(); k++) ((java.nio.ByteBuffer) b).put((byte) (i.getRGB(k % w, k / w) >>> 24));
    }

    public void copyPixelsFromBuffer(java.nio.Buffer b) {
        for (int k = 0, w = i.getWidth(); k < w * i.getHeight(); k++) i.setRGB(k % w, k / w, ((java.nio.ByteBuffer) b).get() << 24 | 0xffffff);
    }

    public void recycle() {
    }

    public void setHasMipMap(boolean b) {
    }

    public int getWidth() {
        return i == null ? 1 : i.getWidth();
    }

    public int getHeight() {
        return i == null ? 1 : i.getHeight();
    }

    public int getByteCount() {
        return i.getWidth() * i.getHeight() * 4;
    }

    public static Bitmap createBitmap(int w, int h, Config c) {
        if (none) throw new OutOfMemoryError();
        return createBitmap(new int[w * h], w, h, c);
    }
}
