package android.graphics;

public class Bitmap {
    public enum Config {
        ARGB_8888, HARDWARE
    }
    public static int made;
    public java.awt.image.BufferedImage i;

    public static Bitmap createBitmap(int[] px, int w, int h, Config c) {
        made++;
        Bitmap b = new Bitmap();
        b.i = new java.awt.image.BufferedImage(w, h, 2);
        b.i.setRGB(0, 0, w, h, px, 0, w);
        return b;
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
        return createBitmap(new int[w * h], w, h, c);
    }
}
