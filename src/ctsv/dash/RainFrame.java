package ctsv.dash;

/**
 * One radar picture, unpacked: a byte for each point and the colors they stand for, a quarter of what Android makes of it. Six of them run
 * one after the other, and only the one that is shown is ever a picture of Android's. A clear sky has no points at all. No Android in here.
 */
final class RainFrame {
    static final int W = RainMap.RAIN_W, H = RainMap.RAIN_H;
    /** To see whether it rains near the car the picture is cut into squares of six by six points, 8 by 8 in the launcher's own measure. */
    private static final int POINTS = 6;
    static final int ACROSS = W / POINTS, DOWN = H / POINTS;

    /** null = nothing in it but clear sky */
    private byte[] points;
    /** 0 = clear, where the map shows through */
    private final int[] colors = new int[256];
    private int n = 1;
    /** how many wet points each square has */
    final byte[] squares = new byte[ACROSS * DOWN];

    boolean clear() {
        return points == null;
    }

    /** One row of the picture, y from the top. */
    void row(int y, int[] row) {
        int last = 0, at = 0;
        for (int x = 0; x < W; x++) {
            int c = row[x];
            if (c >>> 24 == 0) continue;
            if (points == null) points = new byte[W * H];
            // most points are the color of the one before
            if (c != last || at == 0) {
                at = color(c);
                last = c;
            }
            points[y * W + x] = (byte) at;
            squares[y / POINTS * ACROSS + x / POINTS]++;
        }
    }

    /** where a color was found the last time, so nobody goes through all of them for each point */
    private final byte[] found = new byte[1024];

    /** Its number. They come with a palette of 256: should there ever be more, the closest one has to do. */
    private int color(int c) {
        int h = c * 0x9E3779B1 >>> 22, i = found[h] & 255;
        if (i != 0 && colors[i] == c) return i;
        for (i = 1; i < n && colors[i] != c; i++) ;
        if (i == n && n < 256) colors[n++] = c;
        else if (i == n) i = close(c);
        found[h] = (byte) i;
        return i;
    }

    private int close(int c) {
        int best = 1, off = Integer.MAX_VALUE;
        for (int i = 1; i < n; i++) {
            int d = colors[i], r = (d >> 16 & 255) - (c >> 16 & 255), g = (d >> 8 & 255) - (c >> 8 & 255), b = (d & 255) - (c & 255), e = r * r + g * g + b * b;
            if (e >= off) continue;
            off = e;
            best = i;
        }
        return best;
    }

    /** The other way round, for the one that is shown. */
    void paint(int y, int[] row) {
        for (int x = 0, i = y * W; x < W; x++, i++) row[x] = points == null ? 0 : colors[points[i] & 255];
    }
}
