package ctsv.dash;

import android.content.Context;
import android.os.SystemClock;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;

/**
 * Sets the radio's clock. Two time servers have to agree before it is touched; without internet the GPS time that the OnStar
 * module puts on the car's bus is used, and when the radio has lost the date, its own GPS.
 */
final class Clock {
    private Clock() {
    }

    private static final String[] HOSTS = {"time.google.com", "time.cloudflare.com"};
    private static final int TRIES = 60;
    private static final long EVERY_MS = 5000L, LATER_MS = 30000L, OFF_MS = 5000L, AGREE_MS = 2000L;

    private static final long SANE_MS = 1767225600000L;
    private static boolean running;

    private static volatile Context app;

    private static volatile long serversAt;

    private static volatile long gpsSetAt;

    private static final long SERVERS_TRUSTED_MS = 6 * 3600 * 1000L, GPS_AGAIN_MS = 10 * 60 * 1000L;

    static void check(Context c, final String why) {
        final Context app = c.getApplicationContext();
        Clock.app = app;
        synchronized (Clock.class) {
            if (running) return;
            running = true;
        }
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    look(app, why);
                } catch (Exception e) {
                    Journal.warn("clock: " + e);
                } finally {
                    synchronized (Clock.class) {
                        running = false;
                    }
                }
            }
        }, "clock");
        t.setDaemon(true);
        t.start();
    }

    private static void look(Context app, String why) throws InterruptedException {
        if (!Today.known()) Journal.note("clock: the radio has lost the date (" + why + ")");
        // as long as the date is wrong nothing comes from the internet but this: the phone's hotspot may only be on after half an hour
        for (int i = 0; i < TRIES || !Today.known(); i++) {
            long a = base(HOSTS[0]);
            if (a > 0) {
                long b = base(HOSTS[1]);
                if (b > 0) {
                    if (Math.abs(a - b) > AGREE_MS) {
                        Journal.note("clock: the two time servers do not agree, left alone");
                        return;
                    }
                    long off = System.currentTimeMillis() - (a + SystemClock.elapsedRealtime());
                    serversAt = SystemClock.elapsedRealtime();
                    if (Math.abs(off) <= OFF_MS) {
                        Journal.note("clock: right, " + off + " ms off (" + why + ")");
                        return;
                    }
                    Journal.note("clock: " + (off > 0 ? "ahead" : "behind") + " by " + Math.abs(off) / 1000 + " s, set right (" + why + ")");
                    set(app, a);
                    return;
                }
            }
            Thread.sleep(i < TRIES ? EVERY_MS : LATER_MS);
        }
        Journal.debug("clock: no time server in " + TRIES * EVERY_MS / 1000 + " s (" + why + ")");
    }

    private static long base(String host) {
        DatagramSocket s = null;
        try {
            s = new DatagramSocket();
            s.setSoTimeout(2500);
            byte[] p = new byte[48];
            p[0] = 0x1B;
            InetAddress at = InetAddress.getByName(host);
            long sent = SystemClock.elapsedRealtime();
            s.send(new DatagramPacket(p, p.length, at, 123));
            s.receive(new DatagramPacket(p, p.length));
            long got = SystemClock.elapsedRealtime();
            return base(p, sent, got);
        } catch (Exception e) {
            return 0;
        } finally {
            if (s != null) s.close();
        }
    }

    static long base(byte[] p, long sent, long got) {
        if ((p[0] & 7) != 4 || (p[1] & 0xFF) == 0 || (p[1] & 0xFF) > 15) return 0;
        long sec = 0, frac = 0;
        for (int i = 40; i < 44; i++) sec = sec << 8 | (p[i] & 0xFF);
        for (int i = 44; i < 48; i++) frac = frac << 8 | (p[i] & 0xFF);
        long ms = (sec - 2208988800L) * 1000L + (frac * 1000L >> 32);
        return ms < SANE_MS ? 0 : ms + (got - sent) / 2 - got;
    }

    static void gps(long utcMs, long heardAt) {
        Context a = app;
        long now = SystemClock.elapsedRealtime();
        if (a == null || utcMs < SANE_MS) return;
        if (serversAt != 0 && now - serversAt < SERVERS_TRUSTED_MS) return;
        if (gpsSetAt != 0 && now - gpsSetAt < GPS_AGAIN_MS) return;
        long base = utcMs - heardAt;
        long off = System.currentTimeMillis() - (base + now);
        if (Math.abs(off) <= OFF_MS) return;
        gpsSetAt = now;
        Journal.note("clock: " + (off > 0 ? "ahead" : "behind") + " by " + Math.abs(off) / 1000 + " s by GPS time, set right");
        set(a, base);
    }

    private static void set(Context app, long base) {
        String body = "read UP REST < /proc/uptime\n"
                + "S=${UP%.*}\n"
                + "date -u @$(( " + base / 1000 + " + S )) >/dev/null 2>&1\n"
                + "echo \"set $(date)\" > $STATE";
        RootJob.run(app, "clock", body, "set", "the clock was off");
    }
}
