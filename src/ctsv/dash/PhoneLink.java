package ctsv.dash;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Base64;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;

/**
 * The connection to the phone app over Wi-Fi: finds the phone (hotspot, or the same network), connects, and connects again.
 * Everything on it is encrypted with a key made from the pairing code, see Wire.
 */
final class PhoneLink {
    private PhoneLink() {
    }

    static final int TCP = 48211, UDP = 48212;

    interface Listener {
        void came(JSONObject n, Bitmap icon);

        void removed(String key);

        void said(JSONObject j);
    }

    static Listener listener;

    static volatile String status = "Off";

    static Runnable onStatus;

    private static void status(final String s) {
        if (s.equals(status)) return;
        status = s;
        main.post(new Runnable() {
            @Override
            public void run() {
                if (onStatus != null) onStatus.run();
            }
        });
    }
    // the tests play both ends of the line, so they get at these

    static volatile boolean running;

    static volatile int gen;

    /** a phone answered but could not read us: it has no code yet, or an old one */
    static volatile boolean wrong;
    /** short until we know who it is, so a stranger that says nothing does not hold us up */
    static int strangerMs = 8000;
    static volatile byte[] pairing;

    /** The code to type into the phone app. Made here, once, on the radio. */
    static String code(Context c) {
        String code = Prefs.of(c).getString("pairCode", null);
        if (code == null) {
            code = Wire.newCode();
            Prefs.of(c).edit().putString("pairCode", code).remove("pairKey").apply();
        }
        return code;
    }

    /** A new code: every phone has to be paired again. */
    static void newCode(Context c) {
        Prefs.of(c).edit().remove("pairCode").remove("pairKey").apply();
        code(c);
        boolean was = running;
        stop();
        if (was) start(c);
    }

    private static byte[] key(Context c) throws Exception {
        // the code is kept with its key, so a key can never belong to another code
        String code = code(c), kept = Prefs.of(c).getString("pairKey", null);
        if (kept != null && kept.startsWith(code + ":")) return Base64.decode(kept.substring(code.length() + 1), Base64.NO_WRAP);
        byte[] key = Wire.key(code);
        if (code.equals(code(c))) Prefs.of(c).edit().putString("pairKey", code + ":" + Base64.encodeToString(key, Base64.NO_WRAP)).apply();
        return key;
    }

    private static boolean live(int g) {
        return running && g == gen;
    }
    private static Thread thread;
    private static final HashMap<String, Bitmap> icons = new HashMap<String, Bitmap>();
    private static final Handler main = new Handler(Looper.getMainLooper());

    static void start(final Context c) {
        if (running) return;
        running = true;
        status("Looking");
        final Context app = c.getApplicationContext();
        appCtx = app;
        final int g = ++gen;
        thread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    byte[] key = key(app);
                    if (!live(g)) return;
                    pairing = key;
                    loop(app, g);
                } catch (Exception e) {
                    Journal.warn("phone: no pairing key: " + e);
                    status("Not available");
                }
            }
        }, "phone-link");
        thread.start();
    }

    static void stop() {
        running = false;
        status("Off");
        Socket s = sock;
        if (s != null) try {
            s.close();
        } catch (Exception ignored) {
        }
    }

    /** The radio slept: the phone may have hung up long ago, and nothing would tell us for a minute. */
    static void woke() {
        Socket s = sock;
        if (s != null) try {
            s.close();
        } catch (Exception ignored) {
        }
    }

    /**
     * A phone in a pocket sleeps, and its "I am here" with it: after so long without a word it is asked, which wakes it for a moment. Before,
     * the line was given up after 60 s and made anew, again and again, and what came in between was lost.
     */
    static final long ASK_MS = 45000L;
    private static volatile long heardAt;

    private static final Runnable ask = new Runnable() {
        @Override
        public void run() {
            Line o = out;
            if (o == null) return;
            long left = heardAt + ASK_MS - SystemClock.elapsedRealtime();
            if (left <= 0) {
                try {
                    write(o, new JSONObject().put("t", "ping"));
                } catch (org.json.JSONException ignored) {
                }
                left = ASK_MS;
            }
            main.postDelayed(this, left);
        }
    };

    private static volatile Socket sock;

    /** A connection to a phone app that has said who it is. Each has its own number: what belongs to an old one ends with it. */
    private static final class Line {
        final Wire wire;
        final int number;

        Line(Wire wire, int number) {
            this.wire = wire;
            this.number = number;
        }
    }

    private static final java.util.concurrent.atomic.AtomicInteger lines = new java.util.concurrent.atomic.AtomicInteger();
    private static volatile Line out;

    private static final java.util.concurrent.ExecutorService writer = java.util.concurrent.Executors.newSingleThreadExecutor();

    /** To whoever is there now. */
    static boolean send(final JSONObject j) {
        return write(out, j);
    }

    /** Only to the connection with this number: an answer to a phone that is gone is for nobody else. */
    static boolean send(JSONObject j, int number) {
        Line o = out;
        return o != null && o.number == number && write(o, j);
    }

    private static boolean write(final Line o, final JSONObject j) {
        if (o == null || j == null) return false;
        writer.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    o.wire.write(j.toString());
                } catch (Exception e) {
                    Journal.debug("phone link send: " + e);
                }
            }
        });
        return true;
    }

    /** The connection of right now, for whoever needs the same one all the way; 0 = none. */
    static int number() {
        Line o = out;
        return o == null ? 0 : o.number;
    }

    static boolean connected() {
        return out != null;
    }

    static Context appCtx;

    static Bitmap icon(String pkg) {
        synchronized (icons) {
            Bitmap b = icons.get(pkg);
            if (b != null || appCtx == null || !plain(pkg)) return b;
            File f = new File(new File(appCtx.getFilesDir(), "icons"), pkg + ".png");
            if (f.exists()) {
                b = BitmapFactory.decodeFile(f.getPath());
                if (b != null) icons.put(pkg, b);
            }
            return b;
        }
    }

    static File sound(String id) {
        if (appCtx == null || id == null || !plain(id)) return null;
        File f = new File(new File(appCtx.getFilesDir(), "snd"), id + ".bin");
        return f.length() > 0 ? f : null;
    }

    /** names come from the phone: only plain file names, nothing that leads out of the folder */
    private static boolean plain(String name) {
        return name.matches("[A-Za-z0-9._-]{1,200}") && !name.startsWith(".");
    }

    private static void keep(String dir, String name, byte[] data) {
        if (!plain(name)) return;
        try {
            File d = new File(appCtx.getFilesDir(), dir);
            if (!d.exists() && !d.mkdirs()) return;
            File f = new File(d, name), tmp = new File(d, name + ".new");
            java.io.FileOutputStream o = new java.io.FileOutputStream(tmp);
            o.write(data);
            // an empty one after a power cut would stay, and nobody asks for it again
            o.getFD().sync();
            o.close();
            if (!tmp.renameTo(f)) Journal.warn("phone link: could not keep " + name);
        } catch (Exception e) {
            Journal.warn("phone link keep " + name + ": " + e);
        }
    }

    private static void loop(Context c, int g) {
        String gwNow = null;
        long gwSince = 0, gwLast = 0;
        while (live(g)) {
            try {
                String gw = gateway(c), mine = myIp(c), saved = Prefs.of(c).getString("phoneIp", null);
                // not the radio's clock: that one may be set back by years while this runs
                long now = System.nanoTime() / 1000000L;
                if (gw == null ? gwNow != null : !gw.equals(gwNow)) {
                    gwNow = gw;
                    gwSince = now;
                }
                boolean done = false;
                if (gw != null && (now - gwSince < 60000 || now - gwLast > 300000)) {
                    gwLast = now;
                    done = session(c, g, gw, false);
                }
                if (!done && live(g) && saved != null && !saved.equals(gw) && sameNet(saved, mine)) done = session(c, g, saved, true);
                if (!done && live(g) && mine != null) {
                    String ip = discover();
                    if (ip != null && live(g)) session(c, g, ip, !ip.equals(gw));
                }
            } catch (Exception e) {
                Journal.debug("phone link: " + e);
            }
            if (live(g)) status(wrong ? "Enter the code on the phone" : "Looking");
            sleep(5000);
        }
    }

    @SuppressWarnings("deprecation")
    private static String myIp(Context c) {
        try {
            WifiManager w = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            int a = w == null || w.getConnectionInfo() == null ? 0 : w.getConnectionInfo().getIpAddress();
            return a == 0 ? null : dotted(a);
        } catch (Exception e) {
            return null;
        }
    }

    private static String dotted(int a) {
        return (a & 255) + "." + ((a >> 8) & 255) + "." + ((a >> 16) & 255) + "." + ((a >>> 24) & 255);
    }

    private static boolean sameNet(String a, String b) {
        return a != null && b != null && a.substring(0, a.lastIndexOf('.')).equals(b.substring(0, b.lastIndexOf('.')));
    }

    private static boolean session(Context c, int g, String ip, boolean remember) {
        return session(c, g, new InetSocketAddress(ip, TCP), remember);
    }

    static boolean session(Context c, int g, InetSocketAddress at, boolean remember) {
        Socket s = new Socket();
        boolean known = false, car = false;
        final int number = lines.incrementAndGet();
        try {
            s.connect(at, 3000);
            s.setTcpNoDelay(true);
            s.setSoTimeout(strangerMs);
            if (!live(g)) return false;
            sock = s;
            Wire o = new Wire(new DataInputStream(new BufferedInputStream(s.getInputStream())),
                    new DataOutputStream(new BufferedOutputStream(s.getOutputStream())), pairing, true);
            // car: this radio tells the phone about the car, see PhoneCar. A phone app of before does not look at it
            o.write("{\"t\":\"hello\",\"v\":3,\"car\":1}");
            JSONObject hi = new JSONObject(o.read());
            if (!"hi".equals(hi.optString("t"))) return false;
            known = true;
            s.setSoTimeout(60000);
            if (remember) Prefs.of(c).edit().putString("phoneIp", at.getAddress().getHostAddress()).apply();
            heardAt = SystemClock.elapsedRealtime();
            out = new Line(o, number);
            main.removeCallbacks(ask);
            main.postDelayed(ask, ASK_MS);
            status("Connected");
            Journal.note("phone: connected");
            wrong = false;
            car = hi.opt("car") instanceof Integer && hi.optInt("car") > 0;
            if (car) PhoneCar.linked(number);
            while (live(g)) {
                final JSONObject j = new JSONObject(o.read());
                heardAt = SystemClock.elapsedRealtime();
                String t = j.optString("t");
                if (t.equals("ping")) continue;
                if (t.equals("do")) {
                    // only from an app that has said it knows how: a phone app of before never does
                    if (car) PhoneCar.came(j, number);
                    continue;
                }
                if (t.equals("n")) {
                    final String pkg = j.optString("pkg");
                    String ic = j.optString("icon", "");
                    if (!ic.isEmpty()) {
                        try {
                            byte[] png = Base64.decode(ic, Base64.DEFAULT);
                            Bitmap bm = BitmapFactory.decodeByteArray(png, 0, png.length);
                            if (bm != null) {
                                synchronized (icons) {
                                    icons.put(pkg, bm);
                                }
                                keep("icons", pkg + ".png", png);
                            }
                        } catch (Exception ignored) {
                        }
                        j.remove("icon");
                    }
                    final Bitmap icon = icon(pkg);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (listener != null) listener.came(j, icon);
                        }
                    });
                } else if (t.equals("rm")) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (listener != null) listener.removed(j.optString("key"));
                        }
                    });
                } else {
                    if (t.equals("snd")) {
                        try {
                            keep("snd", j.optString("snd") + ".bin", Base64.decode(j.optString("data"), Base64.DEFAULT));
                        } catch (Exception ignored) {
                        }
                        j.remove("data");
                    }
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (listener != null) listener.said(j);
                        }
                    });
                }
            }
            return true;
        } catch (Exception e) {
            boolean was = sock == s && s.isConnected();
            // the phone hangs up at once when the codes differ. One that says nothing is only slow, or somebody else
            if (was && !known && !(e instanceof java.net.SocketTimeoutException)) wrong = true;
            if (was && known) Journal.note("phone: lost, " + e.getClass().getSimpleName());
            else if (was) Journal.debug("phone: ended: " + e);
            // somebody else's phone at this address: the other ways to find ours are still tried
            return known;
        } finally {
            try {
                s.close();
            } catch (Exception ignored) {
            }
            // a newer one may already have taken over: that one stays, but whatever this one began is over
            if (sock == s) sock = null;
            Line o = out;
            if (o != null && o.number == number) out = null;
            if (car) PhoneCar.gone(number);
        }
    }

    @SuppressWarnings("deprecation")
    private static String gateway(Context c) {
        try {
            WifiManager w = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            int g = w == null || w.getDhcpInfo() == null ? 0 : w.getDhcpInfo().gateway;
            return g == 0 ? null : dotted(g);
        } catch (Exception e) {
            return null;
        }
    }

    private static String discover() {
        DatagramSocket ds = null;
        try {
            ds = new DatagramSocket();
            ds.setBroadcast(true);
            ds.setSoTimeout(1500);
            byte[] q = "CTSVNOTIFY?".getBytes(StandardCharsets.US_ASCII);
            ds.send(new DatagramPacket(q, q.length, InetAddress.getByName("255.255.255.255"), UDP));
            byte[] buf = new byte[32];
            DatagramPacket p = new DatagramPacket(buf, buf.length);
            ds.receive(p);
            String a = new String(p.getData(), 0, p.getLength(), StandardCharsets.US_ASCII);
            return a.equals("CTSVNOTIFY!") ? p.getAddress().getHostAddress() : null;
        } catch (Exception e) {
            return null;
        } finally {
            if (ds != null) ds.close();
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }
}
