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

    /** It is not the internet: the radio's storage is full. */
    static final class NoRoom extends IOException {
        NoRoom(String why) {
            super(why);
        }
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

    /** one small answer may take so long in all, however slowly it trickles in */
    private static final long ASK_NS = 45 * 1000000000L;

    /** One question whose answer also counts when it is a refusal. With the server's own clock, which may be the only right one. */
    static Weather.Answer ask(String url, int most) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        // the map server refuses Android's own name, and the weather server wants one. It says what this is and not whose
        c.setRequestProperty("User-Agent", "cts-v1-launcher");
        long begun = System.nanoTime();
        try {
            int code = c.getResponseCode();
            long date = c.getDate();
            InputStream in = code == 200 ? c.getInputStream() : c.getErrorStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            try {
                byte[] b = new byte[8192];
                for (int n; in != null && (n = in.read(b)) > 0; ) {
                    o.write(b, 0, n);
                    if (o.size() > most) throw new IOException("too long");
                    if (System.nanoTime() - begun > ASK_NS) throw new IOException("too slow");
                }
                // the line went away in the middle: half a list of warnings would look like fewer warnings
                if (in != null && c.getContentLength() > o.size()) throw new IOException("cut off");
            } catch (IOException e) {
                // of a refusal the number counts; its words only help when they are there
                if (code == 200) throw e;
            }
            return new Weather.Answer(code, o.toByteArray(), date);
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
            if (want > 0 && to.getAbsoluteFile().getParentFile().getUsableSpace() < 3 * want) throw new NoRoom("no room for " + want);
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
                o.getFD().sync();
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
