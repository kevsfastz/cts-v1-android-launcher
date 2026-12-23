package ctsv.dash;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/** Fetches a file or a text from the internet. Nothing is sent but the request itself. Never on the main thread. */
final class Download {
    private Download() {
    }

    interface Progress {
        void at(int percent);
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "cts-v1-launcher");
        int code = c.getResponseCode();
        if (code != 200) {
            c.disconnect();
            throw new IOException("answer " + code);
        }
        return c;
    }

    static String text(String url, int most) throws IOException {
        HttpURLConnection c = open(url);
        try {
            InputStream in = c.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) {
                o.write(b, 0, n);
                if (o.size() > most) throw new IOException("too long");
            }
            return o.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    /** a connection that only trickles does not hold up the screen for ever */
    private static final long LONGEST_NS = 15 * 60 * 1000000000L;

    /** The file is only there under its name when it came whole. sha256 may be null. */
    static void file(String url, File to, String sha256, long most, Progress p) throws IOException {
        File part = new File(to.getPath() + ".part");
        HttpURLConnection c = open(url);
        try {
            long want = c.getContentLength(), got = 0;
            if (want > most) throw new IOException("too big: " + want);
            if (want > 0 && to.getAbsoluteFile().getParentFile().getUsableSpace() < 3 * want) throw new IOException("no room for " + want);
            MessageDigest d;
            try {
                d = MessageDigest.getInstance("SHA-256");
            } catch (java.security.GeneralSecurityException e) {
                throw new IOException(e);
            }
            InputStream in = c.getInputStream();
            FileOutputStream o = new FileOutputStream(part);
            try {
                byte[] b = new byte[32768];
                int told = -1;
                long begun = System.nanoTime();
                for (int n; (n = in.read(b)) > 0; ) {
                    o.write(b, 0, n);
                    d.update(b, 0, n);
                    got += n;
                    if (got > most) throw new IOException("too big");
                    if (System.nanoTime() - begun > LONGEST_NS) throw new IOException("too slow");
                    int at = want > 0 ? (int) (got * 100 / want) : 0;
                    if (p != null && at != told) p.at(told = at);
                }
            } finally {
                o.close();
            }
            if (want > 0 && got != want) throw new IOException("cut off at " + got + " of " + want);
            if (sha256 != null && !sha256.equals(hex(d.digest()))) throw new IOException("not the file it should be");
            to.delete();
            if (!part.renameTo(to)) throw new IOException("cannot be put in its place");
        } finally {
            c.disconnect();
            part.delete();
        }
    }

    static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x));
        return s.toString();
    }
}
