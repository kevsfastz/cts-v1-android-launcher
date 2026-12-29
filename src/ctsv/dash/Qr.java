package ctsv.dash;

import java.nio.charset.StandardCharsets;

/**
 * Makes a QR code out of a short text, by ISO 18004: bytes, error correction M, 21 to 57 squares wide. Every phone's camera reads it. No
 * Android in here, so the tests can read one again.
 */
final class Qr {
    private Qr() {
    }

    /** by size, 1 to 10: how many correction bytes each block has, and how many blocks there are */
    private static final int[] FIX = {0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26}, BLOCKS = {0, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5};

    /** All squares that can carry something in a code of this size, in bits. */
    private static int room(int v) {
        int n = (16 * v + 128) * v + 64;
        if (v >= 2) {
            int a = v / 7 + 2;
            n -= (25 * a - 10) * a - 55;
            if (v >= 7) n -= 36;
        }
        return n;
    }

    private static int holds(int v) {
        return room(v) / 8 - FIX[v] * BLOCKS[v];
    }

    /** true = dark; [row][column]. Null when the text is too long. */
    static boolean[][] of(String text) {
        byte[] t = text.getBytes(StandardCharsets.UTF_8);
        int v = 1;
        while (v <= 10 && holds(v) * 8 < 4 + (v < 10 ? 8 : 16) + 8 * t.length) v++;
        if (v > 10) return null;
        return new Made(v, t).best();
    }

    private static final class Made {
        final int v, size;
        final boolean[][] dark, fixed;

        Made(int v, byte[] t) {
            this.v = v;
            size = 17 + 4 * v;
            dark = new boolean[size][size];
            fixed = new boolean[size][size];
            patterns();
            lay(blocks(bytes(t)));
        }

        private void set(int x, int y, boolean on) {
            dark[y][x] = on;
            fixed[y][x] = true;
        }

        private void patterns() {
            for (int i = 0; i < size; i++) {
                set(6, i, i % 2 == 0);
                set(i, 6, i % 2 == 0);
            }
            for (int[] at : new int[][]{{3, 3}, {size - 4, 3}, {3, size - 4}}) for (int dy = -4; dy <= 4; dy++) for (int dx = -4; dx <= 4; dx++) {
                int far = Math.max(Math.abs(dx), Math.abs(dy)), x = at[0] + dx, y = at[1] + dy;
                if (x >= 0 && x < size && y >= 0 && y < size) set(x, y, far != 2 && far != 4);
            }
            int[] a = marks();
            for (int i = 0; i < a.length; i++) for (int j = 0; j < a.length; j++) {
                if (i == 0 && j == 0 || i == 0 && j == a.length - 1 || i == a.length - 1 && j == 0) continue;
                for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) set(a[i] + dx, a[j] + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
            }
            format(0);
            if (v < 7) return;
            int rest = v;
            for (int i = 0; i < 12; i++) rest = rest << 1 ^ (rest >>> 11) * 0x1F25;
            int bits = v << 12 | rest;
            for (int i = 0; i < 18; i++) {
                boolean on = (bits >>> i & 1) != 0;
                set(size - 11 + i % 3, i / 3, on);
                set(i / 3, size - 11 + i % 3, on);
            }
        }

        private int[] marks() {
            if (v == 1) return new int[0];
            int n = v / 7 + 2, step = (v * 8 + n * 3 + 5) / (n * 4 - 4) * 2;
            int[] a = new int[n];
            for (int i = n - 1, p = size - 7; i >= 1; i--, p -= step) a[i] = p;
            a[0] = 6;
            return a;
        }

        /** Error correction M and the mask, twice, and the square that is always dark. */
        private void format(int mask) {
            int rest = mask;
            for (int i = 0; i < 10; i++) rest = rest << 1 ^ (rest >>> 9) * 0x537;
            int bits = (mask << 10 | rest) ^ 0x5412;
            for (int i = 0; i <= 5; i++) set(8, i, bit(bits, i));
            set(8, 7, bit(bits, 6));
            set(8, 8, bit(bits, 7));
            set(7, 8, bit(bits, 8));
            for (int i = 9; i < 15; i++) set(14 - i, 8, bit(bits, i));
            for (int i = 0; i < 8; i++) set(size - 1 - i, 8, bit(bits, i));
            for (int i = 8; i < 15; i++) set(8, size - 15 + i, bit(bits, i));
            set(8, size - 8, true);
        }

        private static boolean bit(int x, int i) {
            return (x >>> i & 1) != 0;
        }

        private byte[] bytes(byte[] t) {
            byte[] out = new byte[holds(v)];
            int at = put(out, 0, 4, 4);
            at = put(out, at, t.length, v < 10 ? 8 : 16);
            for (byte b : t) at = put(out, at, b & 255, 8);
            // up to four zeros, to the end of the byte, and then two bytes in turn
            at = Math.min(at + 4, out.length * 8);
            for (int i = (at + 7) / 8, k = 0; i < out.length; i++, k++) out[i] = (byte) (k % 2 == 0 ? 0xEC : 0x11);
            return out;
        }

        private static int put(byte[] to, int at, int x, int n) {
            for (int i = n - 1; i >= 0; i--, at++) to[at >>> 3] |= (x >>> i & 1) << 7 - (at & 7);
            return at;
        }

        /** Each block with its correction bytes, and then one byte of each in turn. */
        private byte[] blocks(byte[] data) {
            int n = BLOCKS[v], fix = FIX[v], all = room(v) / 8, less = n - all % n, high = all / n;
            byte[] by = divisor(fix);
            byte[][] b = new byte[n][];
            for (int i = 0, k = 0; i < n; i++) {
                int own = high - fix + (i < less ? 0 : 1);
                byte[] d = java.util.Arrays.copyOfRange(data, k, k += own), rest = rest(d, by);
                b[i] = new byte[high + 1];
                System.arraycopy(d, 0, b[i], 0, own);
                System.arraycopy(rest, 0, b[i], high + 1 - fix, fix);
            }
            byte[] out = new byte[all];
            for (int i = 0, k = 0; i <= high; i++) for (int j = 0; j < n; j++) if (i != high - fix || j >= less) out[k++] = b[j][i];
            return out;
        }

        private static byte[] divisor(int degree) {
            byte[] r = new byte[degree];
            r[degree - 1] = 1;
            int root = 1;
            for (int i = 0; i < degree; i++) {
                for (int j = 0; j < degree; j++) {
                    r[j] = (byte) times(r[j] & 255, root);
                    if (j + 1 < degree) r[j] ^= r[j + 1];
                }
                root = times(root, 2);
            }
            return r;
        }

        private static byte[] rest(byte[] d, byte[] by) {
            byte[] r = new byte[by.length];
            for (byte b : d) {
                int f = (b ^ r[0]) & 255;
                System.arraycopy(r, 1, r, 0, r.length - 1);
                r[r.length - 1] = 0;
                for (int i = 0; i < r.length; i++) r[i] ^= (byte) times(by[i] & 255, f);
            }
            return r;
        }

        /** in the field of 256 that these codes count in */
        private static int times(int x, int y) {
            int z = 0;
            for (int i = 7; i >= 0; i--) {
                z = z << 1 ^ (z >>> 7) * 0x11D;
                z ^= (y >>> i & 1) * x;
            }
            return z;
        }

        /** Up and down in columns of two, from the right. */
        private void lay(byte[] b) {
            int i = 0;
            for (int right = size - 1; right >= 1; right -= 2) {
                if (right == 6) right = 5;
                for (int up = 0; up < size; up++) for (int j = 0; j < 2; j++) {
                    int x = right - j, y = (right + 1 & 2) == 0 ? size - 1 - up : up;
                    if (!fixed[y][x] && i < b.length * 8) {
                        dark[y][x] = bit(b[i >>> 3], 7 - (i & 7));
                        i++;
                    }
                }
            }
        }

        private void mask(int m) {
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) if (!fixed[y][x]) dark[y][x] ^= on(m, x, y);
        }

        private static boolean on(int m, int x, int y) {
            switch (m) {
                case 0:
                    return (x + y) % 2 == 0;
                case 1:
                    return y % 2 == 0;
                case 2:
                    return x % 3 == 0;
                case 3:
                    return (x + y) % 3 == 0;
                case 4:
                    return (x / 3 + y / 2) % 2 == 0;
                case 5:
                    return x * y % 2 + x * y % 3 == 0;
                case 6:
                    return (x * y % 2 + x * y % 3) % 2 == 0;
                default:
                    return ((x + y) % 2 + x * y % 3) % 2 == 0;
            }
        }

        /** The mask with the fewest large areas and the least that looks like a corner. */
        boolean[][] best() {
            int least = Integer.MAX_VALUE, with = 0;
            for (int m = 0; m < 8; m++) {
                mask(m);
                format(m);
                int p = penalty();
                if (p < least) {
                    least = p;
                    with = m;
                }
                mask(m);
            }
            mask(with);
            format(with);
            return dark;
        }

        private int penalty() {
            int p = 0, all = 0;
            for (int turn = 0; turn < 2; turn++) for (int y = 0; y < size; y++) {
                int run = 0, last = 0;
                for (int x = 0; x < size; x++) {
                    boolean d = turn == 0 ? dark[y][x] : dark[x][y];
                    if (x > 0 && d == bit(last, 0)) {
                        if (++run == 5) p += 3;
                        else if (run > 5) p++;
                    } else run = 1;
                    last = last << 1 | (d ? 1 : 0);
                    if (x >= 10 && ((last & 0x7FF) == 0x5D0 || (last & 0x7FF) == 0x05D)) p += 40;
                    if (turn == 0 && d) all++;
                }
            }
            for (int y = 0; y + 1 < size; y++) for (int x = 0; x + 1 < size; x++) if (dark[y][x] == dark[y][x + 1] && dark[y][x] == dark[y + 1][x] && dark[y][x] == dark[y + 1][x + 1]) p += 3;
            return p + Math.abs(all * 20 - size * size * 10) / (size * size) * 10;
        }
    }
}
