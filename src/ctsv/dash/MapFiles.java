package ctsv.dash;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.zip.CRC32;

/**
 * The roads and coasts under the radar, kept on the radio: they never change, and so the map is there at once, also without internet. Only the
 * last ones, two megabytes at most; the one that was not looked at for the longest time goes first. Each is checked when it is read, and a
 * broken one is as if it had never been there. Never on the main thread.
 */
final class MapFiles {
    static final int MOST = 2000000;
    private static final int MARK = 0x524F4144, ONE = 400000;
    private static final String END = ".map";

    private final File dir;

    MapFiles(File dir) {
        this.dir = dir;
    }

    /** Which piece it is stands inside: the name of the file says nothing. */
    private File file(String key) {
        CRC32 c = new CRC32();
        c.update(bytes(key));
        return new File(dir, Long.toHexString(c.getValue()) + END);
    }

    private static byte[] bytes(String s) {
        return s.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private static long sum(byte[] key, byte[] png) {
        CRC32 c = new CRC32();
        c.update(key);
        c.update(png);
        return c.getValue();
    }

    /** null = not there. */
    synchronized byte[] read(String key) {
        File f = file(key);
        if (!f.isFile()) return null;
        byte[] png = null;
        if (f.length() <= ONE + 1000) try {
            DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(new FileInputStream(f)));
            try {
                if (in.readInt() == MARK) {
                    long sum = in.readLong();
                    byte[] k = new byte[in.readUnsignedShort()];
                    in.readFully(k);
                    ByteArrayOutputStream o = new ByteArrayOutputStream((int) f.length());
                    byte[] b = new byte[8192];
                    for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
                    if (sum == sum(k, o.toByteArray()) && Arrays.equals(k, bytes(key))) png = o.toByteArray();
                }
            } finally {
                in.close();
            }
        } catch (IOException e) {
            png = null;
        }
        // it was looked at just now: it goes last
        if (png == null) f.delete();
        else f.setLastModified(System.currentTimeMillis());
        return png;
    }

    /** It could not be read as a picture. */
    synchronized void drop(String key) {
        file(key).delete();
    }

    /** False when it could not be kept: then it is fetched again some day. */
    synchronized boolean write(String key, byte[] png) {
        if (png.length > ONE || !dir.isDirectory() && !dir.mkdirs()) return false;
        byte[] k = bytes(key);
        File to = file(key), part = new File(dir, "new.part");
        room(png.length + k.length + 14);
        try {
            java.io.DataOutputStream o = new java.io.DataOutputStream(new java.io.BufferedOutputStream(new FileOutputStream(part)));
            try {
                o.writeInt(MARK);
                o.writeLong(sum(k, png));
                o.writeShort(k.length);
                o.write(k);
                o.write(png);
            } finally {
                o.close();
            }
        } catch (IOException e) {
            part.delete();
            return false;
        }
        if (part.renameTo(to)) return true;
        part.delete();
        return false;
    }

    /** The oldest go until there is room for so much more. */
    private void room(int more) {
        File[] l = dir.listFiles();
        if (l == null) return;
        final java.util.Map<File, Long> at = new java.util.HashMap<File, Long>();
        long all = more;
        for (File f : l) {
            at.put(f, f.lastModified());
            all += f.length();
        }
        Arrays.sort(l, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(at.get(a), at.get(b));
            }
        });
        for (int i = 0; i < l.length && all > MOST; i++) {
            long n = l[i].length();
            if (l[i].delete()) all -= n;
        }
    }
}
