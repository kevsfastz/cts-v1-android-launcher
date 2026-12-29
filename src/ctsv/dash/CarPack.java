package ctsv.dash;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * The pictures in one of the other colors: a zip file on the project's GitHub page, fetched when somebody picks the color
 * and kept from then on. Its fingerprint is in here, so only the file this version was made with is taken.
 */
final class CarPack {
    private CarPack() {
    }

    static final int THERE = 0, NOT_YET = 1, LOADING = 2, FAILED = 3;

    private static final Handler H = new Handler(Looper.getMainLooper());
    private static int busy = -1, failed = -1;
    static int percent;
    /** main thread: something about a color changed */
    static Runnable onChange;

    static int state(int color) {
        if (color == 0 || CarLook.have(color)) return THERE;
        return color == busy ? LOADING : color == failed ? FAILED : NOT_YET;
    }

    static boolean busy() {
        return busy >= 0;
    }

    static int megabytes(int color) {
        return Math.max(1, Math.round(CarPacks.SIZE[color] / 1e6f));
    }

    private static void tell() {
        if (onChange != null) onChange.run();
    }

    /** then runs on the main thread, and only when the color is there */
    static void get(Context c, final int color, final Runnable then) {
        if (busy >= 0) return;
        busy = color;
        failed = -1;
        percent = 0;
        tell();
        final File dir = CarLook.dir(color), zip = new File(CarLook.home, "car.zip");
        final String url = "https://github.com/" + Config.REPO + "/releases/download/" + CarPacks.TAG + "/car-" + CarLook.KEY[color] + ".zip";
        new Thread("car color") {
            @Override
            public void run() {
                String wrong = null;
                try {
                    Download.file(url, zip, CarPacks.SHA256[color], 60000000L, new Download.Progress() {
                        @Override
                        public void at(final int p) {
                            H.post(new Runnable() {
                                @Override
                                public void run() {
                                    percent = p;
                                    tell();
                                }
                            });
                        }
                    });
                    unpack(zip, dir);
                } catch (Exception e) {
                    wrong = String.valueOf(e.getMessage() == null ? e : e.getMessage());
                }
                zip.delete();
                final String w = wrong;
                H.post(new Runnable() {
                    @Override
                    public void run() {
                        busy = -1;
                        CarLook.lookAgain(color);
                        if (w != null) failed = color;
                        Journal.note("car color " + CarLook.NAME[color] + (w == null ? ": downloaded" : ": not downloaded, " + w));
                        if (w == null) then.run();
                        tell();
                    }
                });
            }
        }.start();
    }

    private static void unpack(File zip, File dir) throws IOException {
        File fresh = new File(dir.getPath() + ".new");
        remove(fresh);
        ZipInputStream in = new ZipInputStream(new FileInputStream(zip));
        try {
            byte[] b = new byte[32768];
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                if (e.isDirectory()) continue;
                if (!e.getName().matches("([a-z0-9]+/){0,2}[a-z0-9_]+\\.[a-z0-9]+")) throw new IOException("a strange name: " + e.getName());
                File f = new File(fresh, e.getName());
                f.getParentFile().mkdirs();
                FileOutputStream o = new FileOutputStream(f);
                try {
                    for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
                    // the folder gets its name in the end, and a radio without power must not find empty pictures under it
                    o.getFD().sync();
                } finally {
                    o.close();
                }
            }
        } finally {
            in.close();
        }
        if (!new File(fresh, "spin/000.webp").exists()) throw new IOException("no pictures in it");
        remove(dir);
        if (!fresh.renameTo(dir)) throw new IOException("cannot be put in its place");
    }

    private static void remove(File f) {
        File[] in = f.listFiles();
        if (in != null) for (File x : in) remove(x);
        f.delete();
    }
}
